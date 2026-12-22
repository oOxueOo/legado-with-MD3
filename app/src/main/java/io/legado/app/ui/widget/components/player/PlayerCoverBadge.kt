package io.legado.app.ui.widget.components.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.text.AppText

/** 叠在封面左上/右上角的倍速、定时胶囊，取色与页面 TextCard 胶囊同源。 */
@Composable
fun PlayerCoverBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(LegadoTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            style = LegadoTheme.typography.labelSmallEmphasized,
            color = LegadoTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}