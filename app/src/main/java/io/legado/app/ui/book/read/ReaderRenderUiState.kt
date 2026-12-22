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
    private var entranceSettled = false

    /**
     * 带封面共享转场的进入/退场期间，页面窗口等转场结束后再提交。
     *
     * 首屏正文一旦在 600ms 共享转场中途落进来，整页画布首次组合 + 大量文字绘制会正好卡在
     * 动画帧上；先让共享面板平滑长到满屏，转场落定后再一次性挂画布。无共享转场的入口
     * （通知、继续阅读等）保持立即发布。
     */
    var deferPageWindowUntilSettled: Boolean = false

    fun submit(state: ReaderRenderUiState) {
        pendingState = state.copy(redrawRevision = _uiState.value.redrawRevision)
        if (entranceSettled) _uiState.value = pendingState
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

    /** 共享封面转场期间先扣住页面窗口，转场落定后再一次性提交（见 [deferPageWindowUntilSettled]）。 */
    fun submitPageWindow(pageWindow: ReaderPageWindow) {
        pendingState = pendingState.copy(pageWindow = pageWindow)
        if (!deferPageWindowUntilSettled || entranceSettled) {
            _uiState.value = _uiState.value.copy(pageWindow = pageWindow)
        }
    }

    fun onEntranceStateChanged(settled: Boolean) {
        entranceSettled = settled
        if (settled) _uiState.value = pendingState
    }
}
