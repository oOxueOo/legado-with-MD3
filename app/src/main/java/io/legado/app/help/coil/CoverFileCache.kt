package io.legado.app.help.coil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import io.legado.app.utils.MD5Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** The per-book default marker and an empty address both mean no real cover was selected. */
internal const val DefaultCoverPath = "use_default_cover"

internal fun isDefaultCoverPath(path: String?): Boolean =
    path.isNullOrBlank() || path == DefaultCoverPath

/**
 * filesDir 下的持久化封面文件缓存（不受“清除缓存”策略与系统低存储回收影响）。
 *
 * 以【书架/详情页存下的原始封面地址】的 MD5 为键保存解密后的图片字节，并为每本书
 * 维护一个 bookUrl 别名；同时落一张宽高不超过 240x360 的小预览图，供冷启动首帧直接绘制。
 * 缓存索引与封面比例在进程启动时读入内存，组合期间只读内存，不再查询文件/SharedPreferences。
 */
object CoverFileCache {

    /** 持久缓存目录：filesDir 下，不受"清除缓存"策略与系统低存储清理影响 */
    private val cacheDir: File by lazy {
        File(appCtx.filesDir, "cover_cache").apply { if (!exists()) mkdirs() }
    }

    private const val MAX_CACHE_FILE_BYTES = 20L * 1024 * 1024        // 单封面 20MB 上限
    private const val CACHE_MAX_BYTES = 100L * 1024L * 1024L          // 总量 100MB 上限
    private const val CACHE_TRIM_TO_BYTES = 80L * 1024L * 1024L       // 修剪目标 80MB
    private const val TRIM_INTERVAL_MS = 30 * 60 * 1000L              // 修剪节流 30 分钟
    private const val PREVIEW_MAX_WIDTH = 240
    private const val PREVIEW_MAX_HEIGHT = 360
    private const val PREVIEW_QUALITY = 82
    private const val PREVIEW_MEMORY_BYTES = 16 * 1024 * 1024

    private const val URL_PREFIX = "url_"
    private const val RATIO_BOOK_PREFIX = "ratio_book_"
    private const val RATIO_PATH_PREFIX = "ratio_path_"

    @Volatile
    private var lastTrimTime = 0L

    private val metaPrefs by lazy {
        appCtx.getSharedPreferences("cover_cache_meta", Context.MODE_PRIVATE)
    }

    // 内存索引：启动后只读这里，不再为了查询命中反复读文件/SharedPreferences。
    private val fileIndex = ConcurrentHashMap<String, Long>()       // 主缓存文件名 -> 字节数
    private val previewFileIndex = ConcurrentHashMap.newKeySet<String>() // 预览文件名
    private val aliasIndex = ConcurrentHashMap<String, String>()    // bk_<bookMd5>.lnk -> 主缓存文件名
    private val coverUrlIndex = ConcurrentHashMap<String, String>() // bookMd5 -> 最近一次原始封面地址
    private val ratioByBook = ConcurrentHashMap<String, Float>()    // bookMd5 -> 宽高比
    private val ratioByPath = ConcurrentHashMap<String, Float>()    // pathMd5 -> 宽高比

    @Volatile
    private var indexLoaded = false

    private val previewMemory = object : LruCache<String, Bitmap>(PREVIEW_MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private fun bookHash(bookUrl: String) = MD5Utils.md5Encode(bookUrl)


    private fun aliasFileName(bookUrl: String) = "bk_" + bookHash(bookUrl) + ".lnk"

    private fun mainFileName(keyUrl: String) = MD5Utils.md5Encode(keyUrl) + ".img"
    private fun previewNameForMain(mainName: String): String =
        mainName.removeSuffix(".img") + ".thumb"

    fun fileFor(keyUrl: String): File =
        File(cacheDir, mainFileName(keyUrl))

    /**
     * 进程启动时调用一次：扫描缓存目录与元数据到内存。只做轻量索引，不解码图片。
     * 之后 localCoverPath / readAspectRatio / readCachedUrl 等均只读内存。
     */
    @Synchronized
    fun initIndex() {
        if (indexLoaded) return
        try {
            val files = cacheDir.listFiles().orEmpty()
            for (f in files) {
                val name = f.name
                when {
                    name.endsWith(".img") -> {
                        val len = f.length()
                        if (len > 0L && len <= MAX_CACHE_FILE_BYTES) fileIndex[name] = len
                    }
                    name.endsWith(".thumb") -> {
                        if (f.length() > 0L) previewFileIndex.add(name)
                    }
                    name.startsWith("bk_") && name.endsWith(".lnk") -> {
                        val target = runCatching {
                            f.readText().lineSequence().firstOrNull()?.trim()
                        }.getOrNull()
                        if (!target.isNullOrEmpty()) aliasIndex[name] = target
                    }
                }
            }
            metaPrefs.all.forEach { (key, value) ->
                when {
                    key.startsWith(URL_PREFIX) -> {
                        (value as? String)?.let { coverUrlIndex[key.removePrefix(URL_PREFIX)] = it }
                    }
                    key.startsWith(RATIO_BOOK_PREFIX) -> {
                        (value as? Number)?.toFloat()?.takeIf { it.isFinite() && it > 0f }?.let {
                            ratioByBook[key.removePrefix(RATIO_BOOK_PREFIX)] = it
                        }
                    }
                    key.startsWith(RATIO_PATH_PREFIX) -> {
                        (value as? Number)?.toFloat()?.takeIf { it.isFinite() && it > 0f }?.let {
                            ratioByPath[key.removePrefix(RATIO_PATH_PREFIX)] = it
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // 索引读取失败时后续按未命中处理，不阻塞界面。
        }
        indexLoaded = true
    }

    private fun ensureIndexLoaded() {
        if (!indexLoaded) initIndex()
    }

    /**
     * 后台预热：补齐旧版本缓存缺失的小预览图，并把预览解码进内存缓存。
     * 在 IO 线程调用，不阻塞界面。
     */
    fun warmUpPreviews() {
        ensureIndexLoaded()
        try {
            // 先为所有主缓存文件补齐预览（包括 0.0.9 升级前已有的缓存）。
            fileIndex.keys.toList().forEach { mainName ->
                val previewName = previewNameForMain(mainName)
                if (!previewFileIndex.contains(previewName)) {
                    createPreviewFile(File(cacheDir, mainName))
                }
            }
            // 再解码所有预览到内存，冷启动后首次打开详情/播放器可首帧命中。
            previewFileIndex.toList().forEach { previewName ->
                if (previewMemory.get(previewName) == null) {
                    decodePreviewToMemory(previewName)
                }
            }
        } catch (_: Exception) {
            // 预热失败不影响正常加载；需要时会在封面显示时按需解码。
        }
    }

    /** 命中返回可读的缓存文件，未命中返回 null */
    fun read(keyUrl: String): File? {
        ensureIndexLoaded()
        val name = mainFileName(keyUrl)
        val len = fileIndex[name] ?: return null
        if (len <= 0L || len > MAX_CACHE_FILE_BYTES) return null
        return File(cacheDir, name)
    }

    /** 按书籍维度取最近一次成功缓存的封面文件；无别名/目标失效返回 null */
    fun readByBookUrl(bookUrl: String): File? {
        ensureIndexLoaded()
        val targetName = aliasIndex[aliasFileName(bookUrl)] ?: return null
        val len = fileIndex[targetName] ?: return null
        if (len <= 0L || len > MAX_CACHE_FILE_BYTES) return null
        return File(cacheDir, targetName)
    }

    /**
     * 别名回填：拦截器精确键命中时调用，把“本书→该文件”的指针补上
     * （已有且指向相同则直接返回），之后书源再轮换 URL 也能命中。
     */
    fun ensureAlias(bookUrl: String, targetFile: File) {
        ensureIndexLoaded()
        try {
            val aliasName = aliasFileName(bookUrl)
            if (aliasIndex[aliasName] == targetFile.name) return
            aliasIndex[aliasName] = targetFile.name
            File(cacheDir, aliasName).writeText(targetFile.name)
        } catch (_: Exception) {
            // 别名写失败不影响本次加载
        }
    }

    /** 最近一次写入该书的原始封面地址；用于判断别名是否仍对应当前封面。 */
    fun readCachedUrl(bookUrl: String): String? {
        ensureIndexLoaded()
        return coverUrlIndex[bookHash(bookUrl)]
    }

    /**
     * 首帧本地封面：优先精确键（当前封面地址），其次按 bookUrl 别名兜底。
     * 仅因封面 URL/token 变化不再拒绝别名；显式换封面/换源/删书时由调用方清理别名。
     * path 为空（播放页路由只有 bookUrl）时直接读别名。
     */
    fun localCoverPath(path: String?, bookUrl: String?): String? {
        if (!indexLoaded) return null
        val key = path?.takeIf { !isDefaultCoverPath(it) }
        if (key != null) {
            val directName = File(key).name
            if (directName.endsWith(".img") && (fileIndex[directName] ?: 0L) > 0L) return key
            val mainName = mainFileName(key)
            fileIndex[mainName]?.let { if (it > 0L) return File(cacheDir, mainName).absolutePath }
        }
        val url = bookUrl?.takeIf { it.isNotBlank() } ?: return null
        val targetName = aliasIndex[aliasFileName(url)] ?: return null
        if ((fileIndex[targetName] ?: 0L) > 0L) {
            return File(cacheDir, targetName).absolutePath
        }
        return null
    }

    /**
     * 首帧小预览 Bitmap（仅读内存）。优先当前封面精确键，其次 bookUrl 别名。
     * 未命中返回 null，由 UI 侧异步调用 [loadPreviewBitmap] 补齐。
     */
    fun previewBitmap(path: String?, bookUrl: String?): Bitmap? {
        val previewName = findPreviewName(path, bookUrl) ?: return null
        return previewMemory.get(previewName)
    }

    fun hasPreview(path: String?, bookUrl: String?): Boolean {
        val previewName = findPreviewName(path, bookUrl) ?: return false
        return previewMemory.get(previewName) != null || previewFileIndex.contains(previewName)
    }

    private fun findPreviewName(path: String?, bookUrl: String?): String? {
        if (!indexLoaded) return null
        val key = path?.takeIf { !isDefaultCoverPath(it) }
        if (key != null) {
            val directName = File(key).name
            if (directName.endsWith(".img")) {
                val previewName = previewNameForMain(directName)
                if (previewFileIndex.contains(previewName)) return previewName
            }
            val mainName = mainFileName(key)
            if (fileIndex.containsKey(mainName)) {
                val previewName = previewNameForMain(mainName)
                if (previewFileIndex.contains(previewName)) return previewName
            }
        }
        val url = bookUrl?.takeIf { it.isNotBlank() } ?: return null
        val targetName = aliasIndex[aliasFileName(url)] ?: return null
        val previewName = previewNameForMain(targetName)
        if (previewFileIndex.contains(previewName)) return previewName
        return null
    }

    /** 异步补齐预览 Bitmap：先读已生成的 .thumb，缺失时从主缓存生成一次。 */
    suspend fun loadPreviewBitmap(path: String?, bookUrl: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            ensureIndexLoaded()
            var previewName = findPreviewName(path, bookUrl)
            if (previewName == null) {
                val mainName = resolveMainName(path, bookUrl) ?: return@withContext null
                val previewCandidate = previewNameForMain(mainName)
                if (!previewFileIndex.contains(previewCandidate)) {
                    createPreviewFile(File(cacheDir, mainName))
                }
                previewName = previewCandidate.takeIf { previewFileIndex.contains(it) } ?: return@withContext null
            }
            previewMemory.get(previewName) ?: decodePreviewToMemory(previewName)
        }

    private fun resolveMainName(path: String?, bookUrl: String?): String? {
        val key = path?.takeIf { !isDefaultCoverPath(it) }
        if (key != null) {
            val directName = File(key).name
            if (directName.endsWith(".img") && fileIndex.containsKey(directName)) return directName
            val mainName = mainFileName(key)
            if (fileIndex.containsKey(mainName)) return mainName
        }
        val url = bookUrl?.takeIf { it.isNotBlank() } ?: return null
        return aliasIndex[aliasFileName(url)]?.takeIf { fileIndex.containsKey(it) }
    }

    fun saveAspectRatio(bookUrl: String?, path: String?, ratio: Float) {
        if (!ratio.isFinite() || ratio <= 0f) return
        ensureIndexLoaded()
        try {
            val pathHash = path?.takeIf { it.isNotBlank() }?.let { MD5Utils.md5Encode(it) }
            if (pathHash != null) ratioByPath[pathHash] = ratio
            val bookH = bookUrl?.takeIf { it.isNotBlank() }?.let { bookHash(it) }
            if (bookH != null) ratioByBook[bookH] = ratio
            val edit = metaPrefs.edit()
            if (pathHash != null) edit.putFloat(RATIO_PATH_PREFIX + pathHash, ratio)
            if (bookH != null) edit.putFloat(RATIO_BOOK_PREFIX + bookH, ratio)
            edit.apply()
        } catch (_: Exception) {
            // 比例持久化失败不影响展示
        }
    }

    fun readAspectRatio(path: String?, bookUrl: String?): Float? {
        if (!indexLoaded) return null
        if (!path.isNullOrBlank()) {
            ratioByPath[MD5Utils.md5Encode(path)]?.let { if (it.isFinite() && it > 0f) return it }
        }
        if (!bookUrl.isNullOrBlank()) {
            ratioByBook[bookHash(bookUrl)]?.let { if (it.isFinite() && it > 0f) return it }
        }
        return null
    }

    /** 删除书籍 / 移出书架 / 换源 / 换封面时清理这本书的本地封面与比例记录。 */
    fun evictByBookUrl(bookUrl: String?) {
        if (bookUrl.isNullOrBlank()) return
        ensureIndexLoaded()
        try {
            val bookH = bookHash(bookUrl)
            val aliasName = aliasFileName(bookUrl)
            val targetName = aliasIndex.remove(aliasName)
            File(cacheDir, aliasName).delete()
            if (targetName != null && aliasIndex.values.none { it == targetName }) {
                deleteMainAndPreview(targetName)
            }
            val cachedUrl = coverUrlIndex.remove(bookH)
            ratioByBook.remove(bookH)
            val edit = metaPrefs.edit()
                .remove(URL_PREFIX + bookH)
                .remove(RATIO_BOOK_PREFIX + bookH)
            if (!cachedUrl.isNullOrBlank()) {
                val urlHash = MD5Utils.md5Encode(cachedUrl)
                ratioByPath.remove(urlHash)
                edit.remove(RATIO_PATH_PREFIX + urlHash)
            }
            edit.apply()
        } catch (_: Exception) {
            // 清理失败下次重试
        }
    }

    private fun deleteMainAndPreview(mainName: String) {
        val main = File(cacheDir, mainName)
        if (main.exists()) {
            val mainPath = main.absolutePath
            val pathHash = MD5Utils.md5Encode(mainPath)
            ratioByPath.remove(pathHash)
            metaPrefs.edit().remove(RATIO_PATH_PREFIX + pathHash).apply()
        }
        fileIndex.remove(mainName)
        main.delete()
        val previewName = previewNameForMain(mainName)
        previewFileIndex.remove(previewName)
        previewMemory.remove(previewName)
        File(cacheDir, previewName).delete()
    }

    /** 原子写入：先写 tmp 再 rename；同步生成小预览并更新内存索引/别名 */
    fun write(keyUrl: String, bytes: ByteArray, bookUrl: String? = null) {
        if (bytes.isEmpty() || bytes.size.toLong() > MAX_CACHE_FILE_BYTES) return
        ensureIndexLoaded()
        val file = fileFor(keyUrl)
        try {
            val tmp = File(file.parentFile, file.name + "." + System.nanoTime() + ".tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
            fileIndex[file.name] = file.length()
        } catch (_: Exception) {
            // 写缓存失败不影响本次加载
        }
        createPreviewFile(file, bytes)
        if (bookUrl != null) {
            try {
                val bookH = bookHash(bookUrl)
                val aliasName = aliasFileName(bookUrl)
                aliasIndex[aliasName] = file.name
                File(cacheDir, aliasName).writeText(file.name)
                coverUrlIndex[bookH] = keyUrl
                metaPrefs.edit().putString(URL_PREFIX + bookH, keyUrl).apply()
            } catch (_: Exception) {
                // 别名写失败不影响主缓存
            }
        }
        maybeTrim()
    }

    /**
     * 生成 240x360 以内的小预览图并立即放入内存缓存。
     * sourceBytes 非空时从字节解码（新抓取的封面），否则从主缓存文件解码（升级补齐）。
     */
    @Suppress("DEPRECATION")
    private fun createPreviewFile(mainFile: File, sourceBytes: ByteArray? = null) {
        try {
            if (!mainFile.exists() || mainFile.length() <= 0L) return
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (sourceBytes != null) {
                BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, bounds)
            } else {
                BitmapFactory.decodeFile(mainFile.absolutePath, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight)
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = if (sourceBytes != null) {
                BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, options)
            } else {
                BitmapFactory.decodeFile(mainFile.absolutePath, options)
            } ?: return
            val preview = scaleToPreview(decoded)
            if (preview !== decoded) decoded.recycle()
            val previewName = previewNameForMain(mainFile.name)
            val previewFile = File(cacheDir, previewName)
            val tmp = File(cacheDir, previewName + "." + System.nanoTime() + ".tmp")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            tmp.outputStream().use { out ->
                if (!preview.compress(format, PREVIEW_QUALITY, out)) {
                    throw IllegalStateException("compress preview failed")
                }
            }
            if (!tmp.renameTo(previewFile)) {
                previewFile.delete()
                tmp.renameTo(previewFile)
            }
            previewFileIndex.add(previewName)
            previewMemory.put(previewName, preview)
        } catch (_: Exception) {
            // 预览失败不影响原图缓存
        }
    }

    private fun calculateInSampleSize(outWidth: Int, outHeight: Int): Int {
        var sample = 1
        while (outWidth / (sample * 2) >= PREVIEW_MAX_WIDTH &&
            outHeight / (sample * 2) >= PREVIEW_MAX_HEIGHT
        ) {
            sample *= 2
        }
        while (maxOf(outWidth / sample, outHeight / sample) >
            maxOf(PREVIEW_MAX_WIDTH, PREVIEW_MAX_HEIGHT) * 2
        ) {
            sample *= 2
        }
        return sample
    }

    private fun scaleToPreview(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= PREVIEW_MAX_WIDTH && h <= PREVIEW_MAX_HEIGHT) return source
        val scale = minOf(
            PREVIEW_MAX_WIDTH.toFloat() / w,
            PREVIEW_MAX_HEIGHT.toFloat() / h,
        )
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun decodePreviewToMemory(previewName: String): Bitmap? {
        return try {
            previewMemory.get(previewName)?.let { return it }
            val f = File(cacheDir, previewName)
            if (!f.exists()) {
                previewFileIndex.remove(previewName)
                return null
            }
            val bmp = BitmapFactory.decodeFile(f.absolutePath) ?: return null
            previewMemory.put(previewName, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    /** 设置页"清除封面缓存"调用 */
    fun clear() {
        try {
            fileIndex.clear()
            previewFileIndex.clear()
            aliasIndex.clear()
            coverUrlIndex.clear()
            ratioByBook.clear()
            ratioByPath.clear()
            previewMemory.evictAll()
            cacheDir.deleteRecursively()
            cacheDir.mkdirs()
            metaPrefs.edit().clear().apply()
            indexLoaded = true
        } catch (_: Exception) {
            // 清理失败下次重试
        }
    }

    /** 按 lastModified 对主封面做 LRU 清理，防止常年累积占满存储 */
    private fun maybeTrim() {
        val now = System.currentTimeMillis()
        if (now - lastTrimTime < TRIM_INTERVAL_MS) return
        lastTrimTime = now
        try {
            val files = cacheDir.listFiles { f -> f.name.endsWith(".img") }?.toList() ?: return
            var total = files.sumOf { it.length() }
            if (total <= CACHE_MAX_BYTES) return
            files.sortedBy { it.lastModified() }.forEach { f ->
                if (total <= CACHE_TRIM_TO_BYTES) return
                total -= f.length()
                deleteMainAndPreview(f.name)
                aliasIndex.filterValues { it == f.name }.keys.forEach { aliasIndex.remove(it) }
            }
        } catch (_: Exception) {
            // 清理失败不影响图片加载
        }
    }
}