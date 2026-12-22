package io.legado.app.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import io.legado.app.base.windowBackgroundColor
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.theme.StartupThemeCache
import io.legado.app.ui.theme.StartupWelcomeRenderer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 冷启动欢迎页：与 Activity 首个窗口帧的 StartupWelcomeDrawable 共用同一绘制器，
 * 背景静止，前景（阅己 + 书本图标 + 两行副标题）在 0.9 秒内轻微放大 1.0 → 1.04，
 * 总停留约 1.2 秒后随主界面首帧淡出。
 */
@Composable
internal fun StartupOverlayHost(
    showInitially: Boolean,
    onFinished: () -> Unit = {},
) {
    var visible by remember { mutableStateOf(showInitially) }
    if (!visible) return

    val scaleProgress = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        try {
            coroutineScope {
                launch {
                    scaleProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 900,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
                launch {
                    delay(950L)
                    alpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 250,
                            easing = LinearOutSlowInEasing,
                        ),
                    )
                }
            }
        } finally {
            visible = false
            onFinished()
        }
    }

    val context = LocalContext.current
    val isDark = LegadoTheme.isDark
    val themePrimary = LegadoTheme.colorScheme.primary
    val themeBackground = windowBackgroundColor()
    // 与 Activity 首个窗口帧读取同一份启动缓存，避免换主题冷启动时两帧颜色不一致。
    val primary = remember(isDark, themePrimary) {
        StartupThemeCache.primary(context, isDark)?.let(::Color) ?: themePrimary
    }
    val backgroundColor = remember(isDark, themeBackground) {
        StartupThemeCache.windowBackground(context, isDark)?.let(::Color) ?: themeBackground
    }
    val renderer = remember(primary) {
        StartupWelcomeRenderer(context, primary.toArgb())
    }
    val foregroundScale = 1f + 0.04f * scaleProgress.value
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .graphicsLayer { this.alpha = alpha.value }
            // 停留期间吃掉触摸，避免误触覆盖层下方的书架/底栏。
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = foregroundScale
                    scaleY = foregroundScale
                    transformOrigin = TransformOrigin(0.5f, 0.46f)
                },
        ) {
            drawIntoCanvas { canvas ->
                renderer.drawForeground(canvas.nativeCanvas, size.width, size.height)
            }
        }
    }
}
