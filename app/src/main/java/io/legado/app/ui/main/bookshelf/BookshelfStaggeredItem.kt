package io.legado.app.ui.main.bookshelf

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.domain.model.settings.BookshelfSettings
import io.legado.app.ui.config.themeConfig.TagColorPair
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.widget.components.card.GlassCard
import io.legado.app.ui.widget.components.image.cover.BookshelfCover
import io.legado.app.ui.widget.components.image.cover.cachedCoverAspectRatio
import io.legado.app.ui.widget.components.privacy.PrivateLockedCoverBlurRadius
import io.legado.app.ui.widget.components.privacy.PrivateLockedCoverOverlay
import io.legado.app.ui.widget.components.privacy.RuntimeBlurSupported
import io.legado.app.ui.widget.components.text.AppText
import kotlin.math.abs

private const val STAGGER_MIN_RATIO = 0.45f
private const val STAGGER_MAX_RATIO = 2.2f
private const val STAGGER_DEFAULT_RATIO = 3f / 4f

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun BookshelfStaggeredItem(
    settings: BookshelfSettings,
    customTagColors: List<TagColorPair> = emptyList(),
    bookUi: BookUiItem,
    selected: Boolean,
    isEditMode: Boolean,
    isUpdating: Boolean,
    locked: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val book = bookUi.book
    val coverPath = book.getDisplayCover()
    var aspectRatio by remember(coverPath) {
        mutableFloatStateOf(
            cachedCoverAspectRatio(coverPath)
                ?.coerceIn(STAGGER_MIN_RATIO, STAGGER_MAX_RATIO)
                ?: STAGGER_DEFAULT_RATIO
        )
    }
    val coverBlur by animateDpAsState(
        targetValue = if (locked && RuntimeBlurSupported) PrivateLockedCoverBlurRadius else 0.dp,
        label = "stagger-cover-blur",
    )
    val lockOverlayAlpha by animateFloatAsState(
        targetValue = if (locked) 1f else 0f,
        label = "stagger-lock-overlay",
    )
    val hiddenLabel = stringResource(R.string.private_hidden_label)
    // 错落卡定稿：封面只保留上方 R5、下方直角；书名面板上方直角紧贴封面，下方 R8。
    val cardShape = remember {
        RoundedCornerShape(
            topStart = 5.dp,
            topEnd = 5.dp,
            bottomStart = 8.dp,
            bottomEnd = 8.dp,
        )
    }
    val coverTopShape = remember {
        RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onClick,
            onLongClick = onLongClick,
            cornerRadius = 8.dp,
            shapeOverride = cardShape,
            disableGlobalBorderOverride = true,
            containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
            border = if (selected) BorderStroke(1.5.dp, LegadoTheme.colorScheme.primary) else null,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(coverTopShape)
                ) {
                    BookshelfCover(
                        name = book.name,
                        author = book.author,
                        path = coverPath,
                        radius = 5.dp,
                        modifier = Modifier.fillMaxWidth(),
                        coverModifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio.coerceIn(STAGGER_MIN_RATIO, STAGGER_MAX_RATIO)),
                        sourceOrigin = book.origin,
                        bookUrl = book.bookUrl,
                        isUpdating = isUpdating && !locked,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = sharedCoverKey,
                        contentBlur = coverBlur,
                        // 错落卡不使用全局封面阴影与内置 5:7；比例只由外层动态比例决定。
                        showShadow = false,
                        applyDefaultCoverAspectRatio = false,
                        shapeOverride = coverTopShape,
                        onImageAspectRatio = { raw ->
                            val next = raw.coerceIn(STAGGER_MIN_RATIO, STAGGER_MAX_RATIO)
                            if (abs(next - aspectRatio) / aspectRatio > 0.03f) {
                                aspectRatio = next
                            }
                        },
                        overlayContent = if (lockOverlayAlpha > 0f) {
                            { PrivateLockedCoverOverlay(modifier = Modifier.alpha(lockOverlayAlpha)) }
                        } else {
                            null
                        },
                    )

                    if (!locked) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.55f),
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (book.originName.isNotBlank()) {
                                AppText(
                                    text = book.originName,
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Box(modifier = Modifier.weight(1f))
                            }
                            if (book.totalChapterNum > 0) {
                                val episodeBg = if (book.isNew) {
                                    LegadoTheme.colorScheme.primary
                                } else {
                                    Color.Black.copy(alpha = 0.35f)
                                }
                                val episodeFg = if (book.isNew) {
                                    LegadoTheme.colorScheme.onPrimary
                                } else {
                                    Color.White
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(episodeBg)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    AppText(
                                        text = stringResource(
                                            R.string.stagger_episode_count,
                                            book.totalChapterNum,
                                        ),
                                        color = episodeFg,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (isUpdating && !locked) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(28.dp),
                            strokeWidth = 3.dp,
                            color = Color.White,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LegadoTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    AppText(
                        text = if (locked) "" else book.name,
                        color = if (locked) Color.Transparent else LegadoTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (locked) {
                        AppText(
                            text = hiddenLabel,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (isEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) LegadoTheme.colorScheme.primary
                        else LegadoTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (selected) LegadoTheme.colorScheme.primary
                        else LegadoTheme.colorScheme.outline,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = LegadoTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}
