package io.legado.app.ui.widget.components.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.size.Size
import io.legado.app.R
import io.legado.app.constant.ReadAloudBgMode
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.image.cover.BookCoverImage
import java.io.File

/**
 * 播放器通用背景：预模糊静态封面 + 深色 / 浅色 / 跟随 / 自动 四种遮罩。
 */
@Composable
fun PlayerBackground(
    name: String?,
    author: String?,
    path: String?,
    sourceOrigin: String?,
    bgMode: Int,
    modifier: Modifier = Modifier,
) {
    val autoLight = rememberAutoCoverIsLight(path)
    val useDarkMask = when (bgMode) {
        ReadAloudBgMode.Dark -> true
        ReadAloudBgMode.Light -> false
        ReadAloudBgMode.Follow -> LegadoTheme.isDark
        ReadAloudBgMode.Auto -> !autoLight
        else -> LegadoTheme.isDark
    }
    val maskColor = if (useDarkMask) {
        Color.Black.copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    Box(modifier.fillMaxSize()) {
        BookCoverImage(
            name = name,
            author = author,
            path = path,
            sourceOrigin = sourceOrigin,
            memoryCacheKey = path?.let { "$it#player-static-blur" },
            modifier = Modifier
                .fillMaxSize()
                .blur(48.dp),
            contentScale = ContentScale.Crop,
            showLoadingPlaceholder = false,
            requestBuilder = { size(Size(512, 512)) },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(maskColor)
        )
    }
}

/**
 * 自动遮罩：读取本地封面缩略图估算平均亮度；远程/读取失败时退回跟随主题。
 */
@Composable
private fun rememberAutoCoverIsLight(path: String?): Boolean {
    val context = LocalContext.current
    val themeIsDark = LegadoTheme.isDark
    return remember(path, themeIsDark) {
        if (path.isNullOrBlank()) return@remember !themeIsDark
        runCatching {
            val file = File(path.removePrefix("file://"))
            if (!file.exists()) return@runCatching !themeIsDark
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val minSide = minOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (minSide / sample > 48) sample *= 2
            val bitmap = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return@runCatching !themeIsDark
            var sum = 0.0
            var count = 0
            val stepX = (bitmap.width / 16).coerceAtLeast(1)
            val stepY = (bitmap.height / 16).coerceAtLeast(1)
            var y = 0
            while (y < bitmap.height) {
                var x = 0
                while (x < bitmap.width) {
                    val c = bitmap.getPixel(x, y)
                    val r = ((c shr 16) and 0xFF) / 255f
                    val g = ((c shr 8) and 0xFF) / 255f
                    val b = (c and 0xFF) / 255f
                    sum += 0.299f * r + 0.587f * g + 0.114f * b
                    count++
                    x += stepX
                }
                y += stepY
            }
            bitmap.recycle()
            if (count == 0) !themeIsDark else (sum / count) > 0.55
        }.getOrElse { !themeIsDark }
    }
}

@Composable
fun playerBgModeLabel(mode: Int): String = when (mode) {
    ReadAloudBgMode.Dark -> stringResource(R.string.player_bg_dark)
    ReadAloudBgMode.Light -> stringResource(R.string.player_bg_light)
    ReadAloudBgMode.Follow -> stringResource(R.string.player_bg_follow)
    ReadAloudBgMode.Auto -> stringResource(R.string.player_bg_auto)
    else -> stringResource(R.string.player_bg_follow)
}
