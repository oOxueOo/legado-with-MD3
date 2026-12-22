package io.legado.app.domain.usecase

import android.content.Context
import android.net.Uri
import io.legado.app.R
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.repository.BookRepository
import io.legado.app.data.repository.BookSourceRepository
import io.legado.app.domain.gateway.DownloadCacheSettingsGateway
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.http.decompressed
import io.legado.app.help.http.newCallResponseBody
import io.legado.app.help.http.okHttpClient
import io.legado.app.help.http.text
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.isJsonArray
import io.legado.app.utils.readText
import io.legado.app.utils.toastOnUi
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class ImportBookshelfUseCase(
    private val context: Context,
    private val bookRepository: BookRepository,
    private val bookSourceRepository: BookSourceRepository,
    private val downloadCacheSettingsGateway: DownloadCacheSettingsGateway,
) {
    private val matchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeMatches = ConcurrentHashMap.newKeySet<String>()

    suspend fun import(
        str: String,
        groupId: Long,
        onProgress: suspend (String) -> Unit = {}
    ): Result<Int> = kotlin.runCatching {
        val text = str.trim()
        when {
            text.isAbsUrl() -> {
                val downloadedText = okHttpClient.newCallResponseBody {
                    url(text)
                }.decompressed().text()
                import(downloadedText, groupId, onProgress).getOrThrow()
            }

            text.isJsonArray() -> {
                importByJson(text, groupId, onProgress)
            }

            else -> {
                throw NoStackTraceException("格式不对")
            }
        }
    }

    suspend fun import(
        uri: Uri,
        groupId: Long,
        onProgress: suspend (String) -> Unit = {}
    ): Result<Int> = kotlin.runCatching {
        val text = uri.readText(context)
        import(text, groupId, onProgress).getOrThrow()
    }

    /**
     * 解析书单后先全部上架占位书，再在后台逐本匹配书源。
     * 导入调用立即返回，书架上先能看到条目和「匹配中」状态。
     */
    private suspend fun importByJson(
        json: String,
        groupId: Long,
        onProgress: suspend (String) -> Unit
    ): Int {
        onProgress("导入中...")
        val entries = GSON.fromJsonArray<Map<String, String?>>(json).getOrThrow()
        if (entries.isEmpty()) {
            throw NoStackTraceException("书单为空")
        }
        val first = entries.first()
        if (first.containsKey("bookSourceName") || first.containsKey("bookSourceUrl")) {
            throw NoStackTraceException(context.getString(R.string.import_source_json_error))
        }
        val targetGroup = if (groupId > 0) groupId else 0L
        val created = mutableListOf<Book>()
        val seen = HashSet<Pair<String, String>>()
        withContext(Dispatchers.IO) {
            for (bookInfo in entries) {
                val name = bookInfo["name"]?.trim().orEmpty()
                val author = bookInfo["author"]?.trim().orEmpty()
                if (name.isEmpty()) continue
                if (!seen.add(name to author)) continue
                val existing = bookRepository.getBook(name, author)
                if (existing != null && !existing.isImportPending) continue
                if (existing != null) continue
                val placeholder = Book(
                    bookUrl = Book.IMPORT_PENDING_PREFIX + UUID.randomUUID(),
                    name = name,
                    author = author,
                    intro = bookInfo["intro"],
                    origin = "",
                    originName = Book.ORIGIN_NAME_MATCHING,
                    type = BookType.text,
                    group = targetGroup,
                    canUpdate = false,
                    // 占位书还没有真实阅读进度，不能抢占“最近阅读”
                    durChapterTime = 0L,
                )
                bookRepository.insert(placeholder)
                created += placeholder
            }
        }
        if (created.isNotEmpty()) {
            onProgress("已添加 ${created.size} 本，正在匹配书源...")
            startMatching(created)
        }
        return created.size
    }

    private fun startMatching(placeholders: List<Book>) {
        matchScope.launch {
            val sourceParts = bookSourceRepository.getAllEnabledPart()
            val concurrency = downloadCacheSettingsGateway.currentSettings.threadCount
                .coerceAtLeast(1)
            val semaphore = Semaphore(concurrency)
            val successCount = AtomicInteger(0)
            val failureCount = AtomicInteger(0)
            coroutineScope {
                placeholders.forEach { placeholder ->
                    launch {
                        semaphore.withPermit {
                            activeMatches.add(placeholder.bookUrl)
                            try {
                                val matched = matchPlaceholder(placeholder, sourceParts)
                                if (matched) {
                                    successCount.incrementAndGet()
                                } else {
                                    failureCount.incrementAndGet()
                                }
                            } catch (e: Throwable) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                failureCount.incrementAndGet()
                                bookRepository.getBook(placeholder.bookUrl)?.let { current ->
                                    if (current.isImportPending) {
                                        bookRepository.update(
                                            current.copy(originName = Book.ORIGIN_NAME_UNMATCHED)
                                        )
                                    }
                                }
                            } finally {
                                activeMatches.remove(placeholder.bookUrl)
                            }
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) {
                context.toastOnUi(
                    context.getString(
                        R.string.import_placeholder_match_summary,
                        successCount.get(),
                        failureCount.get(),
                    )
                )
            }
        }
    }

    private fun retry(bookUrl: String) {
        matchScope.launch {
            val placeholder = bookRepository.getBook(bookUrl) ?: return@launch
            if (!placeholder.isImportPending) return@launch
            if (!activeMatches.add(bookUrl)) return@launch
            try {
                val matching = placeholder.copy(originName = Book.ORIGIN_NAME_MATCHING)
                bookRepository.update(matching)
                val sourceParts = bookSourceRepository.getAllEnabledPart()
                val matched = matchPlaceholder(matching, sourceParts)
                if (!matched) {
                    bookRepository.getBook(bookUrl)?.let { current ->
                        if (current.isImportPending) {
                            bookRepository.update(
                                current.copy(originName = Book.ORIGIN_NAME_UNMATCHED)
                            )
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    context.toastOnUi(
                        context.getString(
                            if (matched) R.string.import_placeholder_retry_success
                            else R.string.import_placeholder_unmatched_toast
                        )
                    )
                }
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                bookRepository.getBook(bookUrl)?.let { current ->
                    if (current.isImportPending) {
                        bookRepository.update(
                            current.copy(originName = Book.ORIGIN_NAME_UNMATCHED)
                        )
                    }
                }
                withContext(Dispatchers.Main) {
                    context.toastOnUi(
                        context.getString(R.string.import_placeholder_retry_failed)
                    )
                }
            } finally {
                activeMatches.remove(bookUrl)
            }
        }
    }

    /** 用户点击未匹配的占位书后重新走一遍匹配，不阻塞调用方。 */
    fun retryPlaceholder(bookUrl: String) {
        retry(bookUrl)
    }

    /**
     * 进程被杀后残留的「匹配中」占位书无法继续，转为可重试的「未匹配」。
     * 跳过当前进程仍在匹配中的条目，避免误伤后台任务。
     */
    suspend fun recoverInterruptedPlaceholders() = withContext(Dispatchers.IO) {
        bookRepository.getAll().forEach { book ->
            if (book.isImportPendingMatching && book.bookUrl !in activeMatches) {
                bookRepository.update(book.copy(originName = Book.ORIGIN_NAME_UNMATCHED))
            }
        }
    }

    private suspend fun matchPlaceholder(
        placeholder: Book,
        sourceParts: List<BookSourcePart>,
    ): Boolean {
        var foundBook: Book? = null
        for (part in sourceParts) {
            currentCoroutineContext().ensureActive()
            val source = part.getBookSource() ?: continue
            foundBook = WebBook.preciseSearchAwait(
                source,
                placeholder.name,
                placeholder.author,
            ).getOrNull()
            if (foundBook != null) break
        }
        if (foundBook == null) {
            bookRepository.getBook(placeholder.bookUrl)?.let { current ->
                if (current.isImportPending) {
                    bookRepository.update(
                        current.copy(originName = Book.ORIGIN_NAME_UNMATCHED)
                    )
                }
            }
            return false
        }
        val book = foundBook
        if (placeholder.group > 0) {
            book.group = placeholder.group
        }
        if (book.intro.isNullOrBlank() && !placeholder.intro.isNullOrBlank()) {
            book.intro = placeholder.intro
        }
        withContext(Dispatchers.IO) {
            val currentPlaceholder = bookRepository.getBook(placeholder.bookUrl)
            if (currentPlaceholder == null || !currentPlaceholder.isImportPending) {
                return@withContext
            }
            // 同名同作者已有正式书（并发导入/用户在书架已有）时只移除占位，保留已有正式书。
            val existingByName = bookRepository.getBook(book.name, book.author)
                ?.takeIf { it.bookUrl != currentPlaceholder.bookUrl && !it.isImportPending }
            if (existingByName != null && existingByName.bookUrl != book.bookUrl) {
                bookRepository.delete(currentPlaceholder)
                return@withContext
            }
            val existingByUrl = bookRepository.getBook(book.bookUrl)
            if (existingByUrl != null && existingByUrl.bookUrl != currentPlaceholder.bookUrl) {
                bookRepository.delete(currentPlaceholder)
                return@withContext
            }
            // 占位书与正式书 bookUrl 不同：同一事务内先删占位再插正式书，避免主键/唯一键冲突。
            bookRepository.replace(currentPlaceholder, book)
        }
        return true
    }
}
