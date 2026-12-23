package io.legado.app.ui.book.readaloud.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import io.legado.app.R
import io.legado.app.help.coil.CoverFileCache
import io.legado.app.constant.ReadAloudBgMode
import io.legado.app.core.ui.player.PlayerMorphAppearance
import io.legado.app.core.ui.player.PlayerMorphCover
import io.legado.app.core.ui.player.TrackPlayerMorphCoverPage
import io.legado.app.domain.model.settings.ReadAloudTimerMode
import io.legado.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.legado.app.ui.book.readaloud.ReadAloudTimerConfig
import io.legado.app.ui.book.readaloud.ReadAloudTimerSheet
import io.legado.app.ui.book.readaloud.ReadAloudVoiceSheet
import io.legado.app.ui.book.readaloud.morph.LocalReadAloudMorph
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.theme.hazeStyle.HazeLegado
import io.legado.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.legado.app.ui.util.rememberBlurBackdrop
import io.legado.app.ui.widget.components.AppScaffold
import io.legado.app.ui.widget.components.button.series.MediumPlainButton
import io.legado.app.ui.widget.components.button.series.MediumTonalButton
import io.legado.app.ui.widget.components.button.series.SmallAnimatedButton
import io.legado.app.ui.widget.components.card.TextCard
import io.legado.app.ui.widget.components.image.cover.cachedCoverAspectRatio
import io.legado.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.legado.app.ui.widget.components.player.AnimatedPlayPauseButton
import io.legado.app.ui.widget.components.player.PlayerAdjustmentSlider
import io.legado.app.ui.widget.components.player.PlayerBackground
import io.legado.app.ui.widget.components.player.PlayerCoverBadge
import io.legado.app.ui.widget.components.player.PlayerProgressSlider
import io.legado.app.ui.widget.components.player.PlayerTocPage
import io.legado.app.ui.widget.components.player.playerBgModeLabel
import io.legado.app.ui.widget.components.text.AppText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode

@Composable
fun ReadAloudPlayerScreenContent(
    state: ReadAloudPlayerUiState,
    onIntent: (ReadAloudPlayerIntent) -> Unit,
    onBack: () -> Unit,
    onOpenConfig: () -> Unit,
) {
    val horizontalPagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    TrackPlayerMorphCoverPage(horizontalPagerState)
    var isTextPageUserScrolling by remember { mutableStateOf(false) }
    val pagerHazeState = remember { HazeState() }
    val morph = LocalReadAloudMorph.current
    val morphSettled by remember(morph) {
        derivedStateOf { morph == null || (morph.expanded && !morph.dragging) }
    }
    // 只在正文页静止时开启实时毛玻璃：切目录/翻页过程中不采样，避免目录首帧卡顿。
    val textPageAtRest by remember(horizontalPagerState) {
        derivedStateOf {
            horizontalPagerState.currentPage == 2 &&
                !horizontalPagerState.isScrollInProgress &&
                abs(horizontalPagerState.currentPageOffsetFraction) < 0.001f
        }
    }
    val hazeEnabled = morphSettled && textPageAtRest
    LaunchedEffect(horizontalPagerState.currentPage) {
        if (horizontalPagerState.currentPage != 2) isTextPageUserScrolling = false
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pageContentPadding = PaddingValues(
        top = statusTop + 88.dp,
        bottom = navBottom + 196.dp,
    )
    val overlayHazeStyle = HazeLegado.ultraThinPlus(
        containerColor = LegadoTheme.colorScheme.surface,
    )
    AppScaffold(
        modifier = Modifier.fillMaxSize(),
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
                    // 只挡点击；纵向拖动留给 morph 宿主统一接管（见 ReadAloudPlayerMorphHost）。
                    .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        AppText(
                            text = state.bookName,
                            style = LegadoTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = state.chapterTitle,
                            style = LegadoTheme.typography.labelSmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MediumTonalButton(
                        onClick = onOpenConfig,
                        icon = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.setting),
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !isTextPageUserScrolling,
                enter = fadeIn(tween(240)) + slideInVertically(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 5 },
                ),
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 5 },
                ),
            ) {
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
                        value = state.chapterPosition.coerceIn(0, state.chapterLength).toFloat(),
                        onValueChange = { onIntent(ReadAloudPlayerIntent.SeekTo(it.toInt())) },
                        valueRange = 0f..state.chapterLength.coerceAtLeast(1).toFloat(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            formatPosition(state.chapterPosition),
                            style = LegadoTheme.typography.labelSmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                        AppText(
                            "${(state.chapterPosition * 100 / state.chapterLength.coerceAtLeast(1))}%",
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
                            onClick = { onIntent(ReadAloudPlayerIntent.PreviousChapter) },
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = stringResource(R.string.previous_chapter),
                        )
                        MediumPlainButton(
                            onClick = { onIntent(ReadAloudPlayerIntent.PreviousParagraph) },
                            icon = Icons.Default.FastRewind,
                            contentDescription = stringResource(R.string.player_prev_paragraph),
                            modifier = Modifier.size(48.dp),
                        )
                        AnimatedPlayPauseButton(
                            isPlaying = !state.isPaused,
                            onClick = { onIntent(ReadAloudPlayerIntent.TogglePause) },
                            contentDescription = stringResource(
                                if (state.isPaused) R.string.resume else R.string.pause
                            ),
                            fixedCircle = true,
                        )
                        MediumPlainButton(
                            onClick = { onIntent(ReadAloudPlayerIntent.NextParagraph) },
                            icon = Icons.Default.FastForward,
                            contentDescription = stringResource(R.string.player_next_paragraph),
                            modifier = Modifier.size(48.dp),
                        )
                        MediumPlainButton(
                            onClick = { onIntent(ReadAloudPlayerIntent.NextChapter) },
                            icon = Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.next_chapter),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallAnimatedButton(
                            containerColor = Color.Transparent,
                            checked = false,
                            icon = Icons.Default.Tune,
                            text = stringResource(R.string.switch_to_classic_read_aloud),
                            contentDescription = stringResource(R.string.switch_to_classic_read_aloud),
                            onCheckedChange = { onIntent(ReadAloudPlayerIntent.SwitchToClassic) },
                        )
                        SmallAnimatedButton(
                            containerColor = Color.Transparent,
                            checked = false,
                            icon = Icons.Default.WbTwilight,
                            text = playerBgModeLabel(state.bgMode),
                            contentDescription = playerBgModeLabel(state.bgMode),
                            onCheckedChange = { onIntent(ReadAloudPlayerIntent.CycleBgMode) },
                        )
                        SmallAnimatedButton(
                            containerColor = Color.Transparent,
                            checked = false,
                            icon = Icons.Default.RecordVoiceOver,
                            text = stringResource(R.string.cloud_tts_step_voice),
                            contentDescription = stringResource(R.string.cloud_tts_step_voice),
                            onCheckedChange = {
                                onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Voice))
                            },
                        )
                        SmallAnimatedButton(
                            containerColor = Color.Transparent,
                            checked = false,
                            icon = Icons.Outlined.Speed,
                            text = stringResource(R.string.read_aloud_adjust_speed),
                            contentDescription = stringResource(R.string.read_aloud_adjust_speed),
                            onCheckedChange = {
                                onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Speed))
                            },
                        )
                        SmallAnimatedButton(
                            containerColor = Color.Transparent,
                            checked = false,
                            icon = Icons.Outlined.Timer,
                            text = stringResource(R.string.set_timer),
                            contentDescription = stringResource(R.string.set_timer),
                            onCheckedChange = {
                                onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Timer))
                            },
                        )
                    }
                }
            }
        },
    ) {
        Box(Modifier
            .fillMaxSize()
            .then(if (hazeEnabled) Modifier.hazeSource(pagerHazeState) else Modifier)
        ) {
            PlayerBackground(
                name = state.bookName,
                author = state.author,
                path = state.coverPath,
                sourceOrigin = state.sourceOrigin,
                bgMode = state.bgMode,
                bookUrl = state.bookUrl,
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
                            isPaused = state.isPaused,
                            onSelect = { onIntent(ReadAloudPlayerIntent.SelectChapter(it)) },
                            contentPadding = PaddingValues(0.dp),
                        )
                    }

                    1 -> CoverPage(
                        state = state,
                        contentPadding = pageContentPadding,
                        onIntent = onIntent,
                    )
                    else -> ChapterTextPage(
                        state = state,
                        contentPadding = pageContentPadding,
                        onIntent = onIntent,
                        onUserScrollChanged = { isTextPageUserScrolling = it },
                    )
                }
            }
        }
    }

    ReadAloudSpeedSheet(
        show = state.activeSheet == ReadAloudPlayerSheet.Speed,
        state = state,
        onDismissRequest = { onIntent(ReadAloudPlayerIntent.DismissSheet) },
        onIntent = onIntent,
    )
    ReadAloudVoiceSheet(
        show = state.activeSheet == ReadAloudPlayerSheet.Voice,
        voices = state.voices,
        onDismissRequest = { onIntent(ReadAloudPlayerIntent.DismissSheet) },
        onSelectVoice = { onIntent(ReadAloudPlayerIntent.SelectVoice(it)) },
    )
    ReadAloudTimerSheet(
        show = state.activeSheet == ReadAloudPlayerSheet.Timer,
        config = ReadAloudTimerConfig(
            mode = ReadAloudTimerMode.fromStorage(state.timerMode),
            minutes = state.timerMinutes,
            chapters = state.timerChapters,
            finishCurrentChapterAfterTimer = state.finishCurrentChapterAfterTimer,
        ),
        onDismissRequest = { onIntent(ReadAloudPlayerIntent.DismissSheet) },
        onSetMode = { mode ->
            onIntent(ReadAloudPlayerIntent.SetTimerMode(mode.storageValue))
        },
        onSetMinutes = { onIntent(ReadAloudPlayerIntent.SetTimer(it)) },
        onSetChapters = { onIntent(ReadAloudPlayerIntent.SetTimerChapters(it)) },
        onSetFinishCurrentChapterAfterTimer = {
            onIntent(ReadAloudPlayerIntent.SetFinishCurrentChapterAfterTimer(it))
        },
    )
}



@Composable
private fun CoverPage(
    state: ReadAloudPlayerUiState,
    contentPadding: PaddingValues,
    onIntent: (ReadAloudPlayerIntent) -> Unit,
) {
    val coverPath = remember(state.coverPath, state.bookUrl) {
        CoverFileCache.localCoverPath(state.coverPath, state.bookUrl) ?: state.coverPath
    }
    var aspectRatio by remember(coverPath, state.bookUrl) {
        mutableFloatStateOf(
            cachedCoverAspectRatio(coverPath, state.bookUrl)?.takeIf { it.isFinite() && it > 0f } ?: (3f / 4f)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = (contentPadding.calculateBottomPadding() - 12.dp).coerceAtLeast(0.dp),
            )
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            contentAlignment = Alignment.Center,
        ) {
            val maxH = minOf(maxHeight, 360.dp)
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
                        bookUrl = state.bookUrl,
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
                val speedRatio = (state.speed + 10) / 20f
                if (!state.ttsFollowSys && abs(speedRatio - 1f) > 0.001f) {
                    val speedMax = ReadAloudSpeedLimit.sliderMax(state.maxPlaybackSpeed)
                    PlayerCoverBadge(
                        text = "${formatReadAloudSpeedLabel(state.speed.coerceAtMost(speedMax))}X",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(badgePadding),
                    )
                }
                val timerBadgeText = when {
                    state.timerMode == ReadAloudTimerMode.Chapter.storageValue &&
                        state.timerChapters > 0 ->
                        stringResource(R.string.timer_chapters_remaining, state.timerChapters)

                    state.timerMode == ReadAloudTimerMode.Minute.storageValue &&
                        state.timerMinutes > 0 ->
                        stringResource(R.string.timer_m, state.timerMinutes)

                    else -> null
                }
                if (timerBadgeText != null) {
                    PlayerCoverBadge(
                        text = timerBadgeText,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(badgePadding),
                    )
                }
            }
        }
        AnimatedContent(
            targetState = state.currentText to state.nextText,
            transitionSpec = {
                (
                        fadeIn(
                            tween(400, easing = FastOutSlowInEasing)
                        ) + slideInVertically { it / 3 }
                        ).togetherWith(
                        fadeOut(
                            tween(400, easing = FastOutSlowInEasing)
                        ) + slideOutVertically { -it / 3 }
                    )
            },
            contentAlignment = Alignment.BottomStart,
            label = "cover_text_transition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { (current, next) ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.Bottom,
            ) {
                AppText(
                    text = current.ifBlank {
                        stringResource(R.string.read_aloud_preparing_content)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    style = LegadoTheme.typography.bodyLargeEmphasized,
                    color = LegadoTheme.colorScheme.onSurface,
                    minLines = 1,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )

                if (next.isNotBlank()) {
                    AppText(
                        text = next,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        style = LegadoTheme.typography.bodyMedium,
                        color = LegadoTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        minLines = 1,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextCard(
                text = stringResource(
                    R.string.read_aloud_speaker_engine,
                    state.speakerName.ifBlank { stringResource(R.string.voice_role_narrator) },
                    state.engineName.ifBlank { stringResource(R.string.read_aloud_default_tts) },
                ),
                onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Voice)) },
            )
        }
    }
}

@Composable
private fun ChapterTextPage(
    state: ReadAloudPlayerUiState,
    contentPadding: PaddingValues,
    onIntent: (ReadAloudPlayerIntent) -> Unit,
    onUserScrollChanged: (Boolean) -> Unit,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val userScrollGeneration = remember { mutableIntStateOf(0) }
    val currentOnUserScrollChanged by rememberUpdatedState(onUserScrollChanged)
    val userScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    userScrollGeneration.intValue++
                    currentOnUserScrollChanged(true)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val releaseGeneration = userScrollGeneration.intValue
                coroutineScope.launch {
                    delay(BOTTOM_BAR_RESTORE_DELAY_MILLIS.milliseconds)
                    if (userScrollGeneration.intValue == releaseGeneration) {
                        currentOnUserScrollChanged(false)
                    }
                }
                return Velocity.Zero
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            userScrollGeneration.intValue++
            currentOnUserScrollChanged(false)
        }
    }

    LaunchedEffect(state.chapterIndex, state.activeTextLine, state.textLines.size) {
        val targetIndex = state.activeTextLine
        if (targetIndex !in state.textLines.indices) return@LaunchedEffect

        snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        val targetDistance = viewportHeight * 0.32f
        val targetOffset = layoutInfo.viewportStartOffset + targetDistance
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }

        val scrollDistance = if (visibleItem != null) {
            visibleItem.offset - targetOffset
        } else {
            // Do not animate through the whole chapter. Start close to the target and reveal it
            // with one short movement instead.
            val approachDistance = (viewportHeight * 0.08f).coerceAtLeast(1f)
            listState.scrollToItem(
                index = targetIndex,
                scrollOffset = -(targetDistance + approachDistance).roundToInt(),
            )
            approachDistance
        }
        if (abs(scrollDistance) > 1f) {
            listState.animateScrollBy(
                value = scrollDistance,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (state.textLines.isEmpty()) {
            AppText(
                text = stringResource(R.string.read_aloud_preparing_content),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(contentPadding),
                style = LegadoTheme.typography.bodyLarge,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(userScrollConnection),
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = state.textLines,
                    key = { _, line -> line.chapterPosition },
                    contentType = { _, _ -> "read_aloud_text_line" },
                ) { index, line ->
                    val active = index == state.activeTextLine
                    AppText(
                        text = line.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onIntent(ReadAloudPlayerIntent.SeekTo(line.chapterPosition)) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        style = LegadoTheme.typography.titleLargeEmphasized,
                        color = if (active) LegadoTheme.colorScheme.onSurface
                        else LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadAloudSpeedSheet(
    show: Boolean,
    state: ReadAloudPlayerUiState,
    onDismissRequest: () -> Unit,
    onIntent: (ReadAloudPlayerIntent) -> Unit,
) {
    val speedMax = ReadAloudSpeedLimit.sliderMax(state.maxPlaybackSpeed)
    val speedValue = state.speed.coerceIn(READ_ALOUD_SPEED_MIN, speedMax)
    var speedPreview by remember(speedValue, speedMax) {
        mutableFloatStateOf(speedValue.toFloat())
    }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.read_aloud_adjust_speed),
    ) {
        TinySwitchSettingItem(
            title = stringResource(R.string.flow_sys),
            checked = state.ttsFollowSys,
            onCheckedChange = {
                onIntent(ReadAloudPlayerIntent.SetTtsFollowSys(it))
            },
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            READ_ALOUD_SPEED_PRESETS.forEach { presetSpeed ->
                if (presetSpeed <= speedMax) {
                    val selected = speedPreview.roundToInt() == presetSpeed
                    TextCard(
                        text = "${formatReadAloudSpeedLabel(presetSpeed)}X",
                        onClick = {
                            speedPreview = presetSpeed.toFloat()
                            onIntent(ReadAloudPlayerIntent.SetSpeed(presetSpeed))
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
        }
        PlayerAdjustmentSlider(
            title = stringResource(R.string.read_aloud_adjust_speed),
            value = speedPreview.coerceIn(
                READ_ALOUD_SPEED_MIN.toFloat(),
                speedMax.toFloat(),
            ),
            valueLabel = "${formatReadAloudSpeedLabel(speedPreview.roundToInt().coerceAtMost(speedMax))}X",
            startLabel = stringResource(R.string.fast_rewind),
            endLabel = stringResource(R.string.fast_forward),
            onValueChange = { speedPreview = it.roundToInt().toFloat() },
            onValueChangeFinished = {
                onIntent(
                    ReadAloudPlayerIntent.SetSpeed(
                        speedPreview.roundToInt().coerceAtMost(speedMax)
                    )
                )
            },
            valueRange = READ_ALOUD_SPEED_MIN.toFloat()..speedMax.toFloat(),
            steps = speedMax - READ_ALOUD_SPEED_MIN - 1,
            enabled = !state.ttsFollowSys,
        )
    }
}

private val READ_ALOUD_SPEED_PRESETS = listOf(5, 10, 15, 20, 25, 30, 40)

@Composable
private fun formatPosition(value: Int): String = if (value < 1000) {
    stringResource(R.string.read_aloud_position_chars, value)
} else {
    stringResource(R.string.read_aloud_position_kchars, value / 1000f)
}

private const val BOTTOM_BAR_RESTORE_DELAY_MILLIS = 650L

