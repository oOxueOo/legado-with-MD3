package io.legado.app.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.ui.theme.LegadoTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 冷启动默认启动页：背景静止（主题 surface），前景（阅己 + 书本图标 + 两行副标题）
 * 在 0.9 秒内轻微放大 1.0 → 1.04，总停留约 1.2 秒后随主界面首帧淡出。
 * 主界面在覆盖层下方正常组合与预热，不需要额外等待联网任务。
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

    val colors = LegadoTheme.colorScheme
    val foregroundScale = 1f + 0.04f * scaleProgress.value
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .graphicsLayer { this.alpha = alpha.value }
            // 停留期间吃掉触摸，避免误触覆盖层下方的书架/底栏。
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = foregroundScale
                    scaleY = foregroundScale
                    transformOrigin = TransformOrigin(0.5f, 0.46f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.18f))
            Text(
                text = "阅己",
                color = colors.primary,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 74.sp,
                    lineHeight = 82.sp,
                    letterSpacing = 6.sp,
                ),
            )
            Spacer(modifier = Modifier.weight(0.22f))
            Icon(
                painter = painterResource(R.drawable.ic_read_book_mark),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(180.dp),
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "享受美好时光",
                color = colors.primary.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Normal,
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    letterSpacing = 3.sp,
                ),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "品读万千故事",
                color = colors.primary.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Normal,
                    fontSize = 22.sp,
                    lineHeight = 30.sp,
                    letterSpacing = 2.sp,
                ),
            )
            Spacer(modifier = Modifier.weight(0.18f))
        }
    }
}
