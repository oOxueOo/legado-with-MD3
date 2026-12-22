package io.legado.app.ui.widget.components.player

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.vectorResource
import io.legado.app.R
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.button.series.MediumSeriesIconButtonSize
import io.legado.app.ui.widget.components.button.series.SeriesButton
import io.legado.app.ui.widget.components.button.series.SeriesIconButtonStyle
import io.legado.app.ui.widget.components.icon.AppIcon

/**
 * 音频页中间的「快退 15 秒 / 快进 15 秒」无底色按钮。
 *
 * 图标与取色口径同「上一章 / 下一章」：实心圆角双三角、26dp、Plain 无底色、
 * 默认 onSurface，并在不可跳转时沿用 SeriesButton 的禁用态取色。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerSkipSecondsButton(
    forward: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tint = LegadoTheme.colorScheme.onSurface
    val iconRes = if (forward) {
        R.drawable.ic_audio_skip_fwd_round
    } else {
        R.drawable.ic_audio_skip_back_round
    }
    val icon = ImageVector.vectorResource(iconRes)
    SeriesButton(
        onClick = onClick,
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        enabled = enabled,
        size = MediumSeriesIconButtonSize,
        shape = IconButtonDefaults.extraSmallRoundShape,
        style = SeriesIconButtonStyle.Plain,
        contentColor = tint,
    ) { color ->
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(26.dp),
        )
    }
}
