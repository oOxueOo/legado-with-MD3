package io.legado.app.ui.book.read

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import io.legado.app.feature.reader.core.model.ReaderPageWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Minimal, atomically published state consumed by the Compose reading surface. */
@Stable
data class ReaderRenderUiState(
    val pageWindow: ReaderPageWindow = ReaderPageWindow(),
    val paginationError: String? = null,
    val background: ReaderBackgroundState = ReaderBackgroundState(),
    /** Explicit draw invalidation, independent of page identity and pagination geometry. */
    val redrawRevision: Long = 0L,
)

/** Lightweight state owner for the hot Canvas path only. */
class ReaderSessionViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ReaderRenderUiState())
    val uiState = _uiState.asStateFlow()
    private var pendingState = _uiState.value

    /**
     * 正文首屏排版完成即提交，不再等共享封面转场结束。
     * 现在由背景先铺底、正文 180ms 轻淡入衔接，避免进入时先看到空背景再突然出现整页文字。
     */
    fun submit(state: ReaderRenderUiState) {
        pendingState = state.copy(redrawRevision = _uiState.value.redrawRevision)
        _uiState.value = pendingState
    }

    /** Re-record retained drawing layers on resume, even when their page state is unchanged. */
    fun requestRedraw() {
        val revision = _uiState.value.redrawRevision + 1L
        pendingState = pendingState.copy(redrawRevision = revision)
        _uiState.value = _uiState.value.copy(redrawRevision = revision)
    }

    /** Background participates in shared-bounds rendering and must not wait for page commit. */
    fun submitBackground(background: ReaderBackgroundState) {
        pendingState = pendingState.copy(background = background)
        _uiState.value = _uiState.value.copy(background = background)
    }

    fun submitPageWindow(pageWindow: ReaderPageWindow) {
        pendingState = pendingState.copy(pageWindow = pageWindow)
        _uiState.value = _uiState.value.copy(pageWindow = pageWindow)
    }

    // 保留给菜单/工具栏的转场落定通知；正文绘制不再依赖此状态。
    fun onEntranceStateChanged(@Suppress("UNUSED_PARAMETER") settled: Boolean) = Unit
}
