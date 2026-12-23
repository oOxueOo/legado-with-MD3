package io.legado.app.ui.widget.components.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.size.Size
import io.legado.app.R
import io.legado.app.constant.ReadAloudBgMode
import io.legado.app.help.coil.CoverFileCache
import io.legado.app.ui.book.readaloud.morph.LocalReadAloudMorph
import io.legado.app.ui.book.readaloud.player.rememberPlayerCoverSeedColor
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.image.cover.BookCoverImage

private const val PLAYER_BG_MASK_ALPHA = 0.56f
private val PLAYER_BG_BLUR_RADIUS = 10.dp
private val PLAYER_BG_DECODE_SIZE = Size(720, 1280)
private const val PLAYER_BG_BLUR_FADE_IN_MS = 420
private const val PLAYER_BG_BLUR_FADE_OUT_MS = 160

/**
 * 播放器通用背景：封面铺满 + 轻模糊 + 深色 / 浅色 / 跟随 / 自动 四种遮罩。
 *
 * 模糊只在播放页完全展开并静止后淡入；打开/关闭形变期间先画清晰封面 + 遮罩，
 * 避免在每帧缩放里执行全屏实时模糊。宿主形变层传 [blurFadeEnabled] = false。
 *
 * 遮罩深浅与播放页的 rememberPlayerThemeOverride 共用同一套 bgMode 结果。
 */
@Composable
fun PlayerBackground(
    name: String?,
    author: String?,
    path: String?,
    sourceOrigin: String?,
    bgMode: Int,
    modifier: Modifier = Modifier,
    blurFadeEnabled: Boolean = true,
    bookUrl: String? = null,
) {
    val localCoverPath = remember(path, bookUrl) {
        CoverFileCache.localCoverPath(path, bookUrl)
    }
    val displayCoverPath = localCoverPath ?: path
    val morph = LocalReadAloudMorph.current
    val morphSettled by remember(morph) {
        derivedStateOf {
            morph == null || (morph.expanded && !morph.dragging && !morph.transitionRunning)
        }
    }
    val blurTarget = if (blurFadeEnabled && morphSettled) 1f else 0f
    val blurAlpha = animateFloatAsState(
        targetValue = blurTarget,
        // 播放页转场期间直接开关静态模糊，不再叠 420ms 模糊渐入/160ms 渐出。
        animationSpec = if (morph != null) {
            snap()
        } else {
            tween(
                durationMillis = if (blurTarget > 0f) {
                    PLAYER_BG_BLUR_FADE_IN_MS
                } else {
                    PLAYER_BG_BLUR_FADE_OUT_MS
                }
            )
        },
        label = "player-bg-blur-alpha",
    )
    val showSharpLayer by remember(blurAlpha) {
        derivedStateOf { blurAlpha.value < 0.999f }
    }
    val showBlurLayer by remember(blurAlpha) {
        derivedStateOf { blurAlpha.value > 0.001f }
    }

    val useDarkMask = when (bgMode) {
        ReadAloudBgMode.Dark -> true
        ReadAloudBgMode.Light -> false
        // Follow 跟随 App 主题；Auto 的文字明暗已由外层 rememberPlayerThemeOverride 解析。
        else -> LegadoTheme.isDark
    }
    val autoSeed = if (bgMode == ReadAloudBgMode.Auto) {
        rememberPlayerCoverSeedColor(name, author, displayCoverPath, sourceOrigin)
    } else {
        null
    }
    val maskColor = when {
        bgMode == ReadAloudBgMode.Auto -> {
            val base = autoSeed ?: if (useDarkMask) Color.Black else Color.White
            base.copy(alpha = PLAYER_BG_MASK_ALPHA)
        }

        useDarkMask -> Color.Black.copy(alpha = PLAYER_BG_MASK_ALPHA)
        else -> Color.White.copy(alpha = PLAYER_BG_MASK_ALPHA)
    }
    val coverCacheKey = displayCoverPath?.let { "$it#player-static-bg" }

    Box(modifier.fillMaxSize()) {
        if (showSharpLayer) {
            BookCoverImage(
                name = name,
                author = author,
                path = displayCoverPath,
                sourceOrigin = sourceOrigin,
                bookUrl = bookUrl,
                preferCache = localCoverPath != null,
                memoryCacheKey = coverCacheKey,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                showLoadingPlaceholder = false,
                requestBuilder = { size(PLAYER_BG_DECODE_SIZE) },
            )
        }
        if (showBlurLayer) {
            BookCoverImage(
                name = name,
                author = author,
                path = displayCoverPath,
                sourceOrigin = sourceOrigin,
                bookUrl = bookUrl,
                preferCache = localCoverPath != null,
                memoryCacheKey = coverCacheKey,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = blurAlpha.value }
                    .blur(PLAYER_BG_BLUR_RADIUS),
                contentScale = ContentScale.Crop,
                showLoadingPlaceholder = false,
                requestBuilder = { size(PLAYER_BG_DECODE_SIZE) },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(maskColor)
        )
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