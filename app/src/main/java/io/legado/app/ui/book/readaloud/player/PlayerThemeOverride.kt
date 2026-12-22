package io.legado.app.ui.book.readaloud.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import coil3.ImageLoader
import io.legado.app.constant.ReadAloudBgMode
import io.legado.app.domain.gateway.CoverSettingsGateway
import io.legado.app.help.coil.CoverExtras
import io.legado.app.ui.theme.LegadoTheme
import io.legado.app.ui.theme.rememberImageSeedColor
import io.legado.app.ui.theme.LocalAppUiConfiguration
import io.legado.app.ui.theme.ThemeOverrideState
import io.legado.app.ui.theme.ThemeResolver
import io.legado.app.ui.theme.buildThemeOverrideState
import io.legado.app.ui.widget.components.image.cover.usesDefaultBookCover
import org.koin.compose.koinInject
import io.legado.app.model.BookCover as BookCoverModel

/**
 * 听书播放界面的封面取色主题。
 *
 * 与阅读器内播放页同源：按显示封面（含默认封面日夜选择）取种子色，再派生主题覆盖。
 */
@Composable
internal fun rememberPlayerThemeOverride(state: ReadAloudPlayerUiState) =
    rememberPlayerThemeOverride(
        state.bookName,
        state.author,
        state.coverPath,
        state.sourceOrigin,
        state.bgMode,
    )

/**
 * 解析播放器背景模式的深浅。背景遮罩和播放页配色必须共用这一份结果：
 * 否则选了深色/浅色只会改蒙版，文字和按钮还停在原主题色上。
 */
internal fun resolvePlayerIsDark(
    bgMode: Int,
    appIsDark: Boolean,
    seedColor: Color?,
): Boolean = when (bgMode) {
    ReadAloudBgMode.Dark -> true
    ReadAloudBgMode.Light -> false
    ReadAloudBgMode.Follow -> appIsDark
    ReadAloudBgMode.Auto -> seedColor?.let { it.luminance() <= AUTO_LIGHT_LUMINANCE } ?: appIsDark
    else -> appIsDark
}

private const val AUTO_LIGHT_LUMINANCE = 0.55f

@Composable
internal fun rememberPlayerThemeOverride(
    bookName: String,
    author: String,
    coverPath: String?,
    sourceOrigin: String?,
    bgMode: Int = ReadAloudBgMode.Follow,
) = run {
    val seedColor = rememberPlayerCoverSeedColor(bookName, author, coverPath, sourceOrigin)
    val appIsDark = LegadoTheme.isDark
    val resolvedIsDark = resolvePlayerIsDark(bgMode, appIsDark, seedColor)
    rememberThemeOverride(seedColor, resolvedIsDark)
}

/**
 * 与播放页配色同源的封面种子色；背景「自动」遮罩复用它，避免再解码一次封面。
 */
@Composable
internal fun rememberPlayerCoverSeedColor(
    bookName: String?,
    author: String?,
    coverPath: String?,
    sourceOrigin: String?,
): Color? {
    val imageLoader: ImageLoader = koinInject()
    val coverSettings = koinInject<CoverSettingsGateway>().currentSettings
    val isNight = LegadoTheme.isDark
    val useDefaultCover = usesDefaultBookCover(coverPath)
    val defaultCoverPaths =
        if (isNight) coverSettings.defaultCoverDark else coverSettings.defaultCover
    val resolvedCoverPath = remember(
        bookName,
        author,
        coverPath,
        useDefaultCover,
        isNight,
        defaultCoverPaths,
    ) {
        if (useDefaultCover) {
            BookCoverModel.getRandomDefaultPath(
                seed = bookName ?: author ?: coverPath ?: "",
                isNight = isNight,
            )
        } else {
            coverPath
        }
    }
    val resolvedSourceOrigin = if (useDefaultCover) null else sourceOrigin
    val loadOnlyWifi = !useDefaultCover && coverSettings.loadOnlyOnWifi
    val requestKey = remember(resolvedCoverPath, resolvedSourceOrigin, loadOnlyWifi) {
        listOf(resolvedCoverPath, resolvedSourceOrigin, loadOnlyWifi)
    }
    return rememberImageSeedColor(
        imageLoader = imageLoader,
        data = resolvedCoverPath,
        requestKey = requestKey,
    ) {
        extras[CoverExtras.SourceOrigin] = resolvedSourceOrigin
        extras[CoverExtras.LoadOnlyWifi] = loadOnlyWifi
    }
}

@Composable
internal fun rememberThemeOverride(
    seedColor: Color?,
    isDark: Boolean,
): ThemeOverrideState? {
    val paletteStyle = LegadoTheme.paletteStyle
    val themeSettings = LocalAppUiConfiguration.current.theme
    val colorSpec = ThemeResolver.resolveColorSpecFromMaterialVersion(themeSettings.materialVersion)
    val usePureBlack = themeSettings.isPureBlack
    val contrastLevel = ThemeResolver.resolveContrastLevel(themeSettings.customContrast)

    return remember(seedColor, isDark, paletteStyle, colorSpec, usePureBlack, contrastLevel) {
        seedColor?.let { color ->
            buildThemeOverrideState(
                seedColor = color,
                isDark = isDark,
                paletteStyle = paletteStyle,
                colorSpec = colorSpec,
                usePureBlack = usePureBlack,
                contrastLevel = contrastLevel,
            )
        }
    }
}
