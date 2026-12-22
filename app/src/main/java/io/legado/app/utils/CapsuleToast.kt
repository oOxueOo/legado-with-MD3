package io.legado.app.utils

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.theme.LegadoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest

/** 应用内胶囊提示：不走系统 Toast，避免 Android 12+ 自动加应用图标或自定义视图不显示。 */
object CapsuleToastBus {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    @Volatile
    var hostActive: Boolean = false

    fun show(message: CharSequence?) {
        val text = message?.toString().orEmpty()
        if (text.isBlank() || !hostActive) return
        _messages.tryEmit(text)
    }
}

@Composable
fun CapsuleToastHost(modifier: Modifier = Modifier) {
    var message by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        CapsuleToastBus.hostActive = true
        onDispose { CapsuleToastBus.hostActive = false }
    }
    LaunchedEffect(Unit) {
        CapsuleToastBus.messages.collectLatest { text ->
            message = text
            visible = true
            delay(1800)
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible && message != null,
        modifier = modifier,
        enter = fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
    ) {
        Surface(
            shape = RoundedCornerShape(percent = 50),
            color = LegadoTheme.colorScheme.inverseSurface,
            contentColor = LegadoTheme.colorScheme.inverseOnSurface,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
        ) {
            Text(
                text = message.orEmpty(),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                color = LegadoTheme.colorScheme.inverseOnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
