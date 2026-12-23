package io.legado.app.ui.book.audio

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import io.legado.app.R
import io.legado.app.constant.ReadAloudBgMode
import io.legado.app.constant.Status
import io.legado.app.core.ui.player.PlayerMorphAppearance
import io.legado.app.core.ui.player.PlayerMorphCover
import io.legado.app.core.ui.player.TrackPlayerMorphCoverPage
import io.legado.app.domain.model.PlaybackTimer
import io.legado.app.model.AudioPlay
import io.legado.app.ui.book.readaloud.morph.LocalReadAloudMorph
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.help.coil.CoverFileCache
import io.legado.app.ui.theme.hazeStyle.HazeLegado
import io.legado.app.ui.widget.components.AppScaffold
import io.legado.app.ui.widget.components.button.series.MediumPlainButton
import io.legado.app.ui.widget.components.button.series.SmallAnimatedButton
import io.legado.app.ui.widget.components.card.TextCard
import io.legado.app.ui.widget.components.image.cover.cachedCoverAspectRatio
import io.legado.app.ui.widget.components.icon.AppIcons
import io.legado.app.ui.widget.components.log.AppLogSheet
import io.legado.app.ui.widget.components.menu.AppAction
import io.legado.app.ui.widget.components.menu.AppActionGroup
import io.legado.app.ui.widget.components.menu.AppActionMenu
import io.legado.app.ui.widget.components.menu.AppMenuAnchor
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import io.legado.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.legado.app.ui.widget.components.player.AnimatedPlayPauseButton
import io.legado.app.ui.widget.components.player.PlayerAdjustmentSlider
import io.legado.app.ui.widget.components.player.PlayerBackground
import io.legado.app.ui.widget.components.player.PlayerCoverBadge
import io.legado.app.ui.widget.components.player.PlayerProgressSlider
import io.legado.app.ui.widget.components.player.PlayerSkipSecondsButton
import io.legado.app.ui.widget.components.player.PlayerTocPage
import io.legado.app.ui.widget.components.player.playerBgModeLabel
import io.legado.app.ui.widget.components.text.AppText
import kotlinx.coroutines.flow.first
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AudioPlayScreenContent(
    state: AudioPlayUiState,
    onIntent: (AudioPlayIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackBookUrl: String = "",
) {
    val effectiveBookUrl = state.bookUrl.ifBlank { fallbackBookUrl }
    val displayCoverPath = remember(state.coverPath, effectiveBookUrl) {
        CoverFileCache.localCoverPath(state.coverPath, effectiveBookUrl) ?: state.coverPath
    }
    val horizontalPagerState = rememberPagerState(
        initialPage = 1,
        pageCount = { if (state.lyricLines.isEmpty()) 2 else 3 },
    )
    TrackPlayerMorphCoverPage(horizontalPagerState)
    val pagerHazeState = remember { HazeState() }
    val morph = LocalReadAloudMorph.current
    val morphSettled by remember(morph) {
        derivedStateOf { morph == null || (morph.expanded && !morph.dragging) }
    }
    // 只在歌词页静止时开启实时毛玻璃：切目录/翻页过程中不采样，避免目录首帧卡顿。
    val textPageAtRest by remember(horizontalPagerState) {
        derivedStateOf {
            horizontalPagerState.currentPage == 2 &&
                !horizontalPagerState.isScrollInProgress &&
                abs(horizontalPagerState.currentPageOffsetFraction) < 0.001f
        }
    }
    val hazeEnabled = morphSettled && textPageAtRest
    val overlayHazeStyle = HazeLegado.ultraThinPlus(
        containerColor = LegadoTheme.colorScheme.surface,
    )
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageContentPadding = PaddingValues(
        top = statusTop + 88.dp,
        bottom = navBottom + 196.dp,
    )
    AppScaffold(
        modifier = modifier.fillMaxSize(),
        alwaysDrawBehindBars = true,
        disableContentSampling = true,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            val hazeModifier = if (hazeEnabled) {
                Modifier.hazeBlur(
                    input = HazeInput.Sources(pagerHazeState),
                    style = overlayHazeStyle.then {
                        progressive(
                            HazeProgressive.verticalGradient(
                                startIntensity = 1f,
                                endIntensity = 0f,
                            ),
                        )
                    },
                )
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RectangleShape)
                    .then(hazeModifier)
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MediumPlainButton(
                        onClick = onBack,
                        icon = AppIcons.Back,
                        contentDescription = stringResource(R.string.back),
                    )

                    AppActionMenu(
                        groups = persistentListOf(
                            AppActionGroup(
                                id = "audio_play_actions",
                                actions = buildList {
                                    add(
                                        AppAction(
                                            id = "change_source",
                                            label = stringResource(R.string.change_origin),
                                            icon = Icons.Default.SwapHoriz,
                                        )
                                    )
                                    if (state.canLogin) {
                                        add(
                                            AppAction(
                                                id = "login",
                                                label = stringResource(R.string.login),
                                                icon = Icons.AutoMirrored.Filled.Login,
                                            )
                                        )
                                    }
                                    add(
                                        AppAction(
                                            id = "copy_play_url",
                                            label = stringResource(R.string.copy_play_url),
                                            icon = Icons.Default.ContentCopy,
                                        )
                                    )
                                    add(
                                        AppAction(
                                            id = "edit_source",
                                            label = stringResource(R.string.edit_book_source),
                                            icon = Icons.Default.Edit,
                                        )
                                    )
                                    add(
                                        AppAction(
                                            id = "skip_credits",
                                            label = stringResource(R.string.audio_play_skip_credits),
                                            icon = Icons.Default.FastForward,
                                        )
                                    )
                                    add(
                                        AppAction(
                                            id = "gain",
                                            label = stringResource(R.string.audio_play_gain),
                                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        )
                                    )
                                    // 勾选态表达开关，而不是「当前选中项」
                                    add(
                                        AppAction(
                                            id = "wake_lock",
                                            label = stringResource(R.string.audio_play_wake_lock),
                                            icon = Icons.Default.Lock,
                                            checked = state.wakeLockEnabled,
                                        )
                                    )
                                    add(
                                        AppAction(
                                            id = "media_control",
                                            label = stringResource(
                                                R.string.system_media_control_compatibility_change
                                            ),
                                            icon = Icons.Default.Headphones,
                                            checked = state.mediaControlEnabled,
                                        )
                                    )
                                    add(
                                        AppAction(
                                            id = "log",
                                            label = stringResource(R.string.log),
                                            icon = Icons.Default.Info,
                                        )
                                    )
                                }.toImmutableList(),
                            ),
                        ),
                        onAction = { id ->
                            when (id) {
                                "change_source" -> onIntent(AudioPlayIntent.ChangeSource)
                                "login" -> onIntent(AudioPlayIntent.Login)
                                "copy_play_url" -> onIntent(AudioPlayIntent.CopyPlayUrl)
                                "edit_source" -> onIntent(AudioPlayIntent.EditSource)
                                "skip_credits" ->
                                    onIntent(AudioPlayIntent.OpenSheet(AudioPlaySheet.SkipCredits))

                                "gain" -> onIntent(AudioPlayIntent.OpenSheet(AudioPlaySheet.Gain))

                                "wake_lock" -> onIntent(AudioPlayIntent.ToggleWakeLock)
                                "media_control" -> onIntent(AudioPlayIntent.ToggleMediaControl)
                                "log" -> onIntent(AudioPlayIntent.OpenSheet(AudioPlaySheet.Log))
                            }
                        },
                        anchor = AppMenuAnchor.Row,
                        title = stringResource(R.string.more),
                    ) {
                        MediumPlainButton(
                            onClick = null,
                            icon = AppIcons.MoreVert,
                            contentDescription = stringResource(R.string.more),
                        )
                    }
                }
            }
        },
        bottomBar = {
            val hazeModifier = if (hazeEnabled) {
                Modifier.hazeBlur(
                    input = HazeInput.Sources(pagerHazeState),
                    style = overlayHazeStyle.then {
                        progressive(
                            HazeProgressive.verticalGradient(
                                startIntensity = 0f,
                                endIntensity = 1f,
                            ),
                        )
                    },
                )
            } else {
                Modifier
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RectangleShape)
                    .then(hazeModifier)
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlayerProgressSlider(
                    modifier = Modifier
                        .padding(horizontal = 24.dp),
                    value = state.position.coerceIn(0, state.duration).toFloat(),
                    onValueChange = { onIntent(AudioPlayIntent.SeekTo(it.toInt())) },
                    valueRange = 0f..state.duration.coerceAtLeast(1).toFloat(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppText(
                        formatAudioTime(state.position),
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                    AppText(
                        formatAudioTime(state.duration),
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 0.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MediumPlainButton(
                        onClick = { onIntent(AudioPlayIntent.PreviousChapter) },
                        enabled = state.canPrevious,
                        icon = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.previous_chapter),
                    )
                    val maxSeek = state.duration.takeIf { it > 0 } ?: Int.MAX_VALUE
                    val canSeekBack = state.position > 0
                    val canSeekForward = state.duration <= 0 || state.position < state.duration
                    PlayerSkipSecondsButton(
                        forward = false,
                        enabled = canSeekBack,
                        onClick = {
                            onIntent(
                                AudioPlayIntent.SeekTo(
                                    (state.position - 15_000).coerceIn(0, maxSeek)
                                )
                            )
                        },
                        contentDescription = stringResource(R.string.player_rewind_15),
                    )
                    AnimatedPlayPauseButton(
                        isPlaying = state.isPlaying,
                        isLoading = state.isLoading,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.pause else R.string.audio_play
                        ),
                        onClick = { onIntent(AudioPlayIntent.TogglePlay) },
                        onLongClick = { onIntent(AudioPlayIntent.Stop) },
                        fixedCircle = true,
                    )
                    PlayerSkipSecondsButton(
                        forward = true,
                        enabled = canSeekForward,
                        onClick = {
                            onIntent(
                                AudioPlayIntent.SeekTo(
                                    (state.position + 15_000).coerceIn(0, maxSeek)
                                )
                            )
                        },
                        contentDescription = stringResource(R.string.player_forward_15),
                    )
                    MediumPlainButton(
                        onClick = { onIntent(AudioPlayIntent.NextChapter) },
                        enabled = state.canNext,
                        icon = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.next_chapter),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallAnimatedButton(
                        containerColor = Color.Transparent,
                        checked = false,
                        icon = Icons.Default.WbTwilight,
                        text = playerBgModeLabel(state.bgMode),
                        contentDescription = playerBgModeLabel(state.bgMode),
                        onCheckedChange = { onIntent(AudioPlayIntent.CycleBgMode) },
                    )
                    SmallAnimatedButton(
                        containerColor = Color.Transparent,
                        checked = false,
                        icon = playModeIcon(state.playMode),
                        text = playModeContentDescription(state.playMode),
                        contentDescription = playModeContentDescription(state.playMode),
                        onCheckedChange = { onIntent(AudioPlayIntent.ChangePlayMode) },
                    )
                    SmallAnimatedButton(
                        containerColor = Color.Transparent,
                        checked = false,
                        icon = Icons.Outlined.Speed,
                        text = stringResource(R.string.audio_play_speed),
                        contentDescription = stringResource(R.string.audio_play_speed),
                        onCheckedChange = {
                            onIntent(AudioPlayIntent.OpenSheet(AudioPlaySheet.Speed))
                        },
                    )
                    SmallAnimatedButton(
                        containerColor = Color.Transparent,
                        checked = false,
                        icon = Icons.Outlined.Timer,
                        text = stringResource(R.string.set_timer),
                        contentDescription = stringResource(R.string.set_timer),
                        onCheckedChange = {
                            onIntent(AudioPlayIntent.OpenSheet(AudioPlaySheet.Timer))
                        },
                    )
                }
            }
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (hazeEnabled) Modifier.hazeSource(pagerHazeState) else Modifier)
        ) {
            PlayerBackground(
                name = state.bookName,
                author = state.author,
                path = displayCoverPath,
                sourceOrigin = state.sourceOrigin,
                bgMode = state.bgMode,
                bookUrl = effectiveBookUrl,
            )
            HorizontalPager(
                state = horizontalPagerState,
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                beyondViewportPageCount = 1,
            ) { page ->
                when (page) {
                    0 -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = statusTop + 88.dp,
                                bottom = navBottom + 196.dp,
                            )
                            .clipToBounds()
                    ) {
                        PlayerTocPage(
                            chapters = state.chapters,
                            currentIndex = state.chapterIndex,
                            isPaused = !state.isPlaying,
                            onSelect = { onIntent(AudioPlayIntent.SelectChapter(it)) },
                            contentPadding = PaddingValues(0.dp),
                        )
                    }

                    1 -> AudioCoverPage(state, pageContentPadding, displayCoverPath, effectiveBookUrl)
                    else -> AudioLyricPage(
                        state = state,
                        contentPadding = pageContentPadding,
                        onIntent = onIntent,
                    )
                }
            }
        }
    }

    AudioSkipCreditsSheet(
        show = state.activeSheet == AudioPlaySheet.SkipCredits,
        state = state,
        onDismissRequest = { onIntent(AudioPlayIntent.DismissSheet) },
        onIntent = onIntent,
    )
    AudioGainSheet(
        show = state.activeSheet == AudioPlaySheet.Gain,
        state = state,
        onDismissRequest = { onIntent(AudioPlayIntent.DismissSheet) },
        onIntent = onIntent,
    )
    AudioSpeedSheet(
        show = state.activeSheet == AudioPlaySheet.Speed,
        state = state,
        onDismissRequest = { onIntent(AudioPlayIntent.DismissSheet) },
        onIntent = onIntent,
    )
    AudioTimerSheet(
        show = state.activeSheet == AudioPlaySheet.Timer,
        state = state,
        onDismissRequest = { onIntent(AudioPlayIntent.DismissSheet) },
        onIntent = onIntent,
    )
    AppLogSheet(
        show = state.activeSheet == AudioPlaySheet.Log,
        onDismissRequest = { onIntent(AudioPlayIntent.DismissSheet) },
    )
}

private const val AUDIO_GAIN_MIN = -6000
private const val AUDIO_GAIN_MAX = 6000
private const val CREDITS_MAX_SECONDS = 180

@Composable
private fun AudioLyricPage(
    state: AudioPlayUiState,
    contentPadding: PaddingValues,
    onIntent: (AudioPlayIntent) -> Unit,
) {
    val listState = rememberLazyListState()
    val activeLine = state.lyricLines.indexOfLast { it.timestampMs <= state.position }

    LaunchedEffect(state.lyricLines, activeLine) {
        if (activeLine !in state.lyricLines.indices) return@LaunchedEffect

        snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        val targetDistance = viewportHeight * 0.32f
        val targetOffset = layoutInfo.viewportStartOffset + targetDistance
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeLine }
        val scrollDistance = if (visibleItem != null) {
            visibleItem.offset - targetOffset
        } else {
            val approachDistance = (viewportHeight * 0.08f).coerceAtLeast(1f)
            listState.scrollToItem(
                index = activeLine,
                scrollOffset = -(targetDistance + approachDistance).roundToInt(),
            )
            approachDistance
        }
        if (abs(scrollDistance) > 1f) {
            listState.animateScrollBy(
                value = scrollDistance,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(
            items = state.lyricLines,
            key = { index, line -> "${line.timestampMs}:$index" },
            contentType = { _, _ -> "audio_lyric_line" },
        ) { index, line ->
            val active = index == activeLine
            AppText(
                text = line.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onIntent(AudioPlayIntent.SeekTo(line.timestampMs)) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                style = LegadoTheme.typography.titleLargeEmphasized,
                color = if (active) {
                    LegadoTheme.colorScheme.onSurface
                } else {
                    LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
            )
        }
    }
}

@Composable
private fun AudioSkipCreditsSheet(
    show: Boolean,
    state: AudioPlayUiState,
    onDismissRequest: () -> Unit,
    onIntent: (AudioPlayIntent) -> Unit,
) {
    var openPreview by remember(state.openCredits) {
        mutableFloatStateOf(state.openCredits.toFloat())
    }
    var closePreview by remember(state.closeCredits) {
        mutableFloatStateOf(state.closeCredits.toFloat())
    }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.audio_play_skip_credits),
    ) {
        PlayerAdjustmentSlider(
            title = stringResource(R.string.audio_play_open_credits),
            value = openPreview,
            valueLabel = stringResource(R.string.seconds_m, openPreview.roundToInt()),
            startLabel = stringResource(R.string.seconds_m, 0),
            endLabel = stringResource(R.string.seconds_m, CREDITS_MAX_SECONDS),
            onValueChange = { openPreview = it.roundToInt().toFloat() },
            onValueChangeFinished = {
                onIntent(AudioPlayIntent.SetOpenCredits(openPreview.roundToInt()))
            },
            valueRange = 0f..CREDITS_MAX_SECONDS.toFloat(),
            steps = CREDITS_MAX_SECONDS - 1,
        )
        PlayerAdjustmentSlider(
            title = stringResource(R.string.audio_play_close_credits),
            value = closePreview,
            valueLabel = stringResource(R.string.seconds_m, closePreview.roundToInt()),
            startLabel = stringResource(R.string.seconds_m, 0),
            endLabel = stringResource(R.string.seconds_m, CREDITS_MAX_SECONDS),
            onValueChange = { closePreview = it.roundToInt().toFloat() },
            onValueChangeFinished = {
                onIntent(AudioPlayIntent.SetCloseCredits(closePreview.roundToInt()))
            },
            valueRange = 0f..CREDITS_MAX_SECONDS.toFloat(),
            steps = CREDITS_MAX_SECONDS - 1,
        )
    }
}

@Composable
private fun AudioGainSheet(
    show: Boolean,
    state: AudioPlayUiState,
    onDismissRequest: () -> Unit,
    onIntent: (AudioPlayIntent) -> Unit,
) {
    var gainPreview by remember(state.audioGain) {
        mutableFloatStateOf(state.audioGain.toFloat())
    }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.audio_play_gain),
    ) {
        PlayerAdjustmentSlider(
            title = stringResource(R.string.audio_play_gain),
            value = gainPreview.coerceIn(AUDIO_GAIN_MIN.toFloat(), AUDIO_GAIN_MAX.toFloat()),
            valueLabel = formatGain(gainPreview.roundToInt()),
            startLabel = formatGain(AUDIO_GAIN_MIN),
            endLabel = formatGain(AUDIO_GAIN_MAX),
            onValueChange = { gainPreview = (it / 500f).roundToInt() * 500f },
            onValueChangeFinished = {
                onIntent(AudioPlayIntent.SetAudioGain(gainPreview.roundToInt()))
            },
            valueRange = AUDIO_GAIN_MIN.toFloat()..AUDIO_GAIN_MAX.toFloat(),
            steps = (AUDIO_GAIN_MAX - AUDIO_GAIN_MIN) / 500 - 1,
        )
    }
}

@Composable
private fun AudioSpeedSheet(
    show: Boolean,
    state: AudioPlayUiState,
    onDismissRequest: () -> Unit,
    onIntent: (AudioPlayIntent) -> Unit,
) {
    var speedPreview by remember(state.speed) { mutableFloatStateOf(state.speed) }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.audio_play_speed),
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AUDIO_SPEED_PRESETS.forEach { preset ->
                val selected = abs(speedPreview - preset) < 0.001f
                TextCard(
                    text = "${formatAudioSpeedX(preset)}X",
                    onClick = {
                        speedPreview = preset
                        onIntent(AudioPlayIntent.SetSpeed(preset))
                    },
                    backgroundColor = if (selected) {
                        LegadoTheme.colorScheme.primaryContainer
                    } else {
                        LegadoTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (selected) {
                        LegadoTheme.colorScheme.onPrimaryContainer
                    } else {
                        LegadoTheme.colorScheme.onSurface
                    },
                )
            }
        }
        PlayerAdjustmentSlider(
            title = stringResource(R.string.audio_play_speed),
            value = speedPreview.coerceIn(AUDIO_SPEED_MIN, AUDIO_SPEED_MAX),
            valueLabel = "${formatAudioSpeedX(speedPreview)}X",
            startLabel = "0.5X",
            endLabel = "5.0X",
            enabled = state.status != Status.STOP,
            // 拖动过程不吸附，滑块连续跟手；松手按当前连续值写入播放速度。
            onValueChange = { speedPreview = it.coerceIn(AUDIO_SPEED_MIN, AUDIO_SPEED_MAX) },
            onValueChangeFinished = {
                onIntent(AudioPlayIntent.SetSpeed(speedPreview.coerceIn(AUDIO_SPEED_MIN, AUDIO_SPEED_MAX)))
            },
            valueRange = AUDIO_SPEED_MIN..AUDIO_SPEED_MAX,
            // 连续滑杆：不画刻度点，拖动过程也不吸附。
            steps = 0,
        )
    }
}

@Composable
private fun AudioTimerSheet(
    show: Boolean,
    state: AudioPlayUiState,
    onDismissRequest: () -> Unit,
    onIntent: (AudioPlayIntent) -> Unit,
) {
    var timerPreview by remember(state.timerMinutes) {
        mutableFloatStateOf(state.timerMinutes.toFloat())
    }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.set_timer),
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AUDIO_TIMER_PRESETS.forEach { preset ->
                val selected = timerPreview.roundToInt() == preset
                TextCard(
                    text = if (preset == 0) {
                        stringResource(R.string.close)
                    } else {
                        stringResource(R.string.timer_m, preset)
                    },
                    onClick = {
                        timerPreview = preset.toFloat()
                        onIntent(AudioPlayIntent.SetTimer(preset))
                    },
                    backgroundColor = if (selected) {
                        LegadoTheme.colorScheme.primaryContainer
                    } else {
                        LegadoTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (selected) {
                        LegadoTheme.colorScheme.onPrimaryContainer
                    } else {
                        LegadoTheme.colorScheme.onSurface
                    },
                )
            }
        }
        PlayerAdjustmentSlider(
            title = stringResource(R.string.set_timer),
            value = timerPreview.coerceIn(
                PlaybackTimer.MIN_MINUTES.toFloat(),
                PlaybackTimer.MAX_MINUTES.toFloat(),
            ),
            valueLabel = if (timerPreview.roundToInt() == 0) {
                stringResource(R.string.close)
            } else {
                stringResource(R.string.timer_m, timerPreview.roundToInt())
            },
            startLabel = stringResource(R.string.close),
            endLabel = stringResource(R.string.timer_m, PlaybackTimer.MAX_MINUTES),
            // 拖动过程不吸附，滑块连续跟手；松手再按整数分钟写入定时。
            onValueChange = { timerPreview = it },
            onValueChangeFinished = {
                onIntent(AudioPlayIntent.SetTimer(timerPreview.roundToInt()))
            },
            valueRange = PlaybackTimer.MIN_MINUTES.toFloat()..PlaybackTimer.MAX_MINUTES.toFloat(),
            // 连续滑杆：不画刻度点，拖动过程也不吸附；松手按整数分钟保存。
            steps = 0,
        )
    }
}

private fun formatGain(gainMb: Int): String {
    val dB = gainMb / 1000f
    return if (dB == 0f) {
        "0.0 dB"
    } else {
        String.format(Locale.ROOT, "%+.1f dB", dB)
    }
}

private const val AUDIO_SPEED_MIN = 0.5f
private const val AUDIO_SPEED_MAX = 5.0f

/** 音频定时弹窗顶部的快捷胶囊档位（分钟）；0 表示关闭定时。 */
private val AUDIO_TIMER_PRESETS = listOf(0, 15, 30, 45, 60, 90, 120, 180)

@Composable
private fun AudioCoverPage(
    state: AudioPlayUiState,
    contentPadding: PaddingValues,
    displayCoverPath: String?,
    bookUrl: String,
) {
    val coverPath = displayCoverPath
    var aspectRatio by remember(coverPath, bookUrl) {
        mutableFloatStateOf(
            cachedCoverAspectRatio(coverPath, bookUrl)?.takeIf { it.isFinite() && it > 0f } ?: (3f / 4f)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val maxH = minOf(maxHeight, 456.dp)
            val ratio = aspectRatio.coerceIn(0.2f, 5f)
            val coverW = minOf(maxWidth, maxH * ratio)
            val coverH = coverW / ratio
            Box(
                modifier = Modifier.size(coverW, coverH),
                contentAlignment = Alignment.Center,
            ) {
                PlayerMorphCover(
                    appearance = PlayerMorphAppearance(
                        state.bookName, state.author, coverPath, state.sourceOrigin, state.bgMode,
                        bookUrl = bookUrl,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    onImageAspectRatio = { raw ->
                        if (raw.isFinite() && raw > 0f) {
                            val next = raw.coerceIn(0.2f, 5f)
                            if (abs(next - aspectRatio) / aspectRatio > 0.03f) aspectRatio = next
                        }
                    },
                )
                val badgePadding = maxOf(6.dp, minOf(10.dp, minOf(coverW, coverH) * 0.04f))
                if (abs(state.speed - 1f) > 0.001f) {
                    PlayerCoverBadge(
                        text = "${formatAudioSpeedX(state.speed)}X",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(badgePadding),
                    )
                }
                if (state.timerMinutes > 0) {
                    PlayerCoverBadge(
                        text = stringResource(R.string.timer_m, state.timerMinutes),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(badgePadding),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppText(
                text = state.bookName,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            AppText(
                text = state.chapterTitle,
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Normal,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val AUDIO_SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)

private fun formatAudioSpeedX(value: Float): String {
    val hundredths = (value * 100).roundToInt()
    return when {
        hundredths % 100 == 0 -> "${hundredths / 100}.0"
        hundredths % 10 == 0 -> String.format(Locale.ROOT, "%.1f", value)
        else -> String.format(Locale.ROOT, "%.2f", value)
    }
}

private fun formatAudioTime(valueMs: Int): String {
    val totalSeconds = (valueMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun playModeContentDescription(mode: AudioPlay.PlayMode): String = when (mode) {
    AudioPlay.PlayMode.LIST_END_STOP -> stringResource(R.string.audio_play_mode_sequence)
    AudioPlay.PlayMode.SINGLE_LOOP -> stringResource(R.string.audio_play_mode_single_loop)
    AudioPlay.PlayMode.RANDOM -> stringResource(R.string.audio_play_mode_random)
    AudioPlay.PlayMode.LIST_LOOP -> stringResource(R.string.audio_play_mode_loop)
}

private fun playModeIcon(mode: AudioPlay.PlayMode): ImageVector = when (mode) {
    AudioPlay.PlayMode.LIST_END_STOP -> Icons.AutoMirrored.Filled.PlaylistPlay
    AudioPlay.PlayMode.SINGLE_LOOP -> Icons.Default.RepeatOne
    AudioPlay.PlayMode.RANDOM -> Icons.Default.Shuffle
    AudioPlay.PlayMode.LIST_LOOP -> Icons.Default.Repeat
}
