package io.legado.app.core.ui.player

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.legado.app.ui.book.readaloud.morph.LocalReadAloudMorph
import io.legado.app.ui.book.readaloud.morph.PlayerPanelCornerRadii
import io.legado.app.ui.book.readaloud.morph.ReadAloudMorphState
import io.legado.app.ui.main.SimplePageFadeMillis
import io.legado.app.ui.theme.ProvideThemeOverride
import io.legado.app.ui.theme.ThemeOverrideState

/** 听书播放页外观数据，供覆盖层与主题覆写使用。 */
@Stable
data class PlayerMorphAppearance(
    val bookName: String,
    val author: String,
    val coverPath: String?,
    val sourceOrigin: String?,
    val bgMode: Int,
    val bookUrl: String? = null,
)

/**
 * 听书播放页独立覆盖层：只保留最简整页淡入淡出，不再做胶囊到全屏的几何形变。
 *
 * 听书播放页和普通 NavDisplay 页面分开：这里仍由 Activity 顶层覆盖层承载，
 * 后台播放胶囊与前台播放页的切换状态继续由同一个 [ReadAloudMorphState] 协调。
 */
@Composable
fun PlayerMorphHost(
    appearance: PlayerMorphAppearance,
    playerTheme: ThemeOverrideState?,
    morph: ReadAloudMorphState,
    visible: Boolean,
    awaitCapsuleAnchor: Boolean = false,
    backEnabled: Boolean = true,
    predictiveBackEnabled: Boolean = true,
    onBeforeCollapse: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onExitSettled: (() -> Unit)? = null,
    content: @Composable (onCollapse: () -> Unit) -> Unit,
) {
    val view = LocalView.current
    val currentVisible by rememberUpdatedState(visible)
    val currentBeforeCollapse by rememberUpdatedState(onBeforeCollapse)
    val currentDismiss by rememberUpdatedState(onDismiss)
    val currentExitSettled by rememberUpdatedState(onExitSettled)
    val currentBackEnabled by rememberUpdatedState(backEnabled)
    val visibilityState = remember { MutableTransitionState(false) }
    var closeStarted by remember { mutableStateOf(false) }

    val hostPresent by remember(visible) {
        derivedStateOf { visible || morph.progress.value > 0.001f }
    }

    LaunchedEffect(visible) {
        if (visible) {
            closeStarted = false
            morph.dragging = false
            morph.useFadeOnlyOpening()
            // 打开直接到位；淡入期间不启全屏模糊，落稳后再由 PlayerBackground 恢复。
            morph.transitionRunning = true
            morph.progress.snapTo(1f)
            visibilityState.targetState = true
        } else {
            // 退出先关模糊，整页淡出结束后再归零状态、显示后台胶囊。
            morph.transitionRunning = true
            visibilityState.targetState = false
        }
    }

    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState) {
        if (visibilityState.isIdle) {
            morph.transitionRunning = false
            if (!visibilityState.currentState && morph.progress.value > 0f) {
                morph.dragging = false
                morph.progress.snapTo(0f)
                currentExitSettled?.invoke()
            }
        }
    }

    val requestClose: () -> Unit = {
        if (!closeStarted) {
            closeStarted = true
            currentBeforeCollapse?.invoke()
            currentDismiss()
        }
    }

    key(hostPresent) {
        PredictiveBackHandler(enabled = hostPresent && backEnabled) { events ->
            if (!currentVisible || !currentBackEnabled) {
                events.collect { }
                return@PredictiveBackHandler
            }
            events.collect { }
            if (closeStarted) return@PredictiveBackHandler
            requestClose()
        }
    }

    if (!hostPresent) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                morph.reportScreenBounds(coordinates.boundsInRoot())
                val windowBounds = coordinates.boundsInWindow()
                val insets = view.rootWindowInsets
                fun radius(position: Int, horizontalInset: Float, verticalInset: Float): Float {
                    if (Build.VERSION.SDK_INT < 31) return 0f
                    val corner = insets?.getRoundedCorner(position) ?: return 0f
                    return (corner.radius - maxOf(
                        horizontalInset,
                        verticalInset
                    )).coerceAtLeast(0f)
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    val rightInset =
                        (view.rootView.width - windowBounds.right).coerceAtLeast(0f)
                    val bottomInset =
                        (view.rootView.height - windowBounds.bottom).coerceAtLeast(0f)
                    morph.reportScreenCorners(
                        PlayerPanelCornerRadii(
                            radius(
                                RoundedCorner.POSITION_TOP_LEFT,
                                windowBounds.left,
                                windowBounds.top
                            ),
                            radius(
                                RoundedCorner.POSITION_TOP_RIGHT,
                                rightInset,
                                windowBounds.top
                            ),
                            radius(
                                RoundedCorner.POSITION_BOTTOM_RIGHT,
                                rightInset,
                                bottomInset
                            ),
                            radius(
                                RoundedCorner.POSITION_BOTTOM_LEFT,
                                windowBounds.left,
                                bottomInset
                            ),
                        )
                    )
                } else {
                    morph.reportScreenCorners(PlayerPanelCornerRadii.Zero)
                }
            }
    ) {
        AnimatedVisibility(
            visibleState = visibilityState,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(SimplePageFadeMillis, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(SimplePageFadeMillis, easing = FastOutSlowInEasing)),
        ) {
            CompositionLocalProvider(LocalReadAloudMorph provides morph) {
                ProvideThemeOverride(playerTheme) {
                    content { requestClose() }
                }
            }
        }
    }
}

/** 保留下层布局用于覆盖层背景，但模态播放浮层存在时不向辅助服务暴露下层控件。 */
internal fun Modifier.playerUnderlaySemantics(playerPresent: Boolean): Modifier =
    if (playerPresent) clearAndSetSemantics {} else this
