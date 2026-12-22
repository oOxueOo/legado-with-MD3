package io.legado.app.ui.widget.components.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.button.series.MediumSeriesIconButtonSize
import io.legado.app.ui.widget.components.button.series.SeriesButton
import io.legado.app.ui.widget.components.button.series.SeriesIconButtonStyle
import io.legado.app.ui.widget.components.icon.AppIcon
import io.legado.app.ui.widget.components.text.AppText

/** 音频页中间的「快退 15 秒 / 快进 15 秒」无底色按钮。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerSkipSecondsButton(
    forward: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val tint = LegadoTheme.colorScheme.onSurface
    SeriesButton(
        onClick = onClick,
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        size = MediumSeriesIconButtonSize,
        shape = IconButtonDefaults.extraSmallRoundShape,
        style = SeriesIconButtonStyle.Plain,
        contentColor = tint,
    ) { color ->
        Box(
            modifier = Modifier
                .size(24.dp)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = Icons.Default.Replay,
                contentDescription = null,
                tint = color,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = if (forward) -180f else 0f },
            )
            AppText(
                text = "15",
                fontSize = 8.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.Bold,
                color = color,
            )
        }
    }
}