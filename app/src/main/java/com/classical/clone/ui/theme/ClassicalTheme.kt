package com.classical.clone.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classical.clone.R
import androidx.compose.runtime.remember
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.data.AppFontStyle
import com.classical.clone.data.DetailPageSurface
import com.classical.clone.data.ThemeMode

/**
 * 100% Verbatim Compose ColorScheme extracted from ul0.smali -> Ltl0;
 * in Apple Music Classical v4.1 (com.apple.android.music.classical, 262).
 */
@Immutable
data class ClassicalColorPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val tertiaryBackground: Color,
    val elevatedBackground: Color,
    val groupedFill: Color,
    val groupedBackground: Color,
    val systemFill1: Color,
    val secondaryFill: Color,
    val tertiaryFill: Color,
    val systemFill4: Color,
    val divider: Color,
    val dividerOpaque: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val labelQuaternary: Color,
    val accentPink: Color,
    val brandRedAlt: Color,
    val accentPinkSoft: Color,
    val systemBlue: Color,
    val systemRed: Color,
    val systemYellow: Color,
    val systemIndigo: Color,
    val systemOrange: Color,
    val navBarBackground: Color,
    val miniPlayerBackground: Color,
    val darkMenuSurface: Color,
    val darkMenuDivider: Color,
    val glassCardScrim: Color,
    val overlayLight: Color,
    val whiteOverlay22: Color,
    val whiteOverlay10: Color,
    val blackOverlay08: Color,
    val blackOverlay15: Color,
    val hairlineShadow: Color,
)

val ClassicalLightPalette = ClassicalColorPalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    tertiaryBackground = Color(0xFFF2F2F2),
    elevatedBackground = Color(0xFFFFFFFF),
    groupedFill = Color(0xFFF2F2F2),
    groupedBackground = Color(0xFFF3F2F8),
    systemFill1 = Color(0x33787880),
    secondaryFill = Color(0x29787880),
    tertiaryFill = Color(0x1F767680),
    systemFill4 = Color(0x14747480),
    divider = Color(0x4A3C3C43),
    dividerOpaque = Color(0xFFC6C6C8),
    labelPrimary = Color(0xFF000000),
    labelSecondary = Color(0x993C3C43),
    labelTertiary = Color(0x4D3C3C43),
    labelQuaternary = Color(0x2E3C3C43),
    accentPink = Color(0xFFFA233B),
    brandRedAlt = Color(0xFFE00922),
    accentPinkSoft = Color(0x1FFA233B),
    systemBlue = Color(0xFF0088FF),
    systemRed = Color(0xFFFF3B30),
    systemYellow = Color(0xFFFFCC00),
    systemIndigo = Color(0xFF6155F5),
    systemOrange = Color(0xFFFF8D28),
    navBarBackground = Color(0xFFFFFFFF),
    miniPlayerBackground = Color(0xFFFBFBFD),
    darkMenuSurface = Color(0xFF1C1B1D),
    darkMenuDivider = Color(0xFF38383A),
    glassCardScrim = Color(0x4D131314),
    overlayLight = Color(0x1A3C3C43),
    whiteOverlay22 = Color.White.copy(alpha = 0.22f),
    whiteOverlay10 = Color.White.copy(alpha = 0.10f),
    blackOverlay08 = Color.Black.copy(alpha = 0.08f),
    blackOverlay15 = Color.Black.copy(alpha = 0.15f),
    hairlineShadow = Color(0x0D000000),
)

val ClassicalDarkPalette = ClassicalColorPalette(
    isDark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceElevated = Color(0xFF1C1C1E),
    tertiaryBackground = Color(0xFF2C2C2E),
    elevatedBackground = Color(0xFF3A3A3C),
    groupedFill = Color(0xFF1C1C1E),
    groupedBackground = Color(0xFF000000),
    systemFill1 = Color(0x5C787880),
    secondaryFill = Color(0x52787880),
    tertiaryFill = Color(0x3D767680),
    systemFill4 = Color(0x2E747480),
    divider = Color(0xA6545458),
    dividerOpaque = Color(0xFF38383A),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0x99EBEBF5),
    labelTertiary = Color(0x4DEBEBF5),
    labelQuaternary = Color(0x2EEBEBF5),
    accentPink = Color(0xFFFA233B),
    brandRedAlt = Color(0xFFFA2D48),
    accentPinkSoft = Color(0x26FA2D48),
    systemBlue = Color(0xFF0091FF),
    systemRed = Color(0xFFFF453A),
    systemYellow = Color(0xFFFFD600),
    systemIndigo = Color(0xFF6B5DFF),
    systemOrange = Color(0xFFFF9230),
    navBarBackground = Color(0xFF1C1C1E),
    miniPlayerBackground = Color(0xFF1C1C1E),
    darkMenuSurface = Color(0xFF1C1B1D),
    darkMenuDivider = Color(0xFF38383A),
    glassCardScrim = Color(0x4D131314),
    overlayLight = Color(0x1AFFFFFF),
    whiteOverlay22 = Color.White.copy(alpha = 0.22f),
    whiteOverlay10 = Color.White.copy(alpha = 0.10f),
    blackOverlay08 = Color.Black.copy(alpha = 0.08f),
    blackOverlay15 = Color.Black.copy(alpha = 0.15f),
    hairlineShadow = Color(0x0D000000),
)

val SfProFamily = FontFamily(
    Font(R.font.sf_pro_regular, FontWeight.Normal),
    Font(R.font.sf_pro_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_bold, FontWeight.Bold),
    Font(R.font.sf_pro_black, FontWeight.Black),
)

val NewYorkSerifFamily = FontFamily(
    Font(R.font.new_york_regular, FontWeight.Normal),
    Font(R.font.new_york_semibold, FontWeight.SemiBold),
    Font(R.font.new_york_bold, FontWeight.Bold),
)

val TabularNumbersFamily = FontFamily(
    Font(R.font.roboto_medium_numbers, FontWeight.Medium),
)

@Immutable
data class ClassicalTypeRoles(
    val largeTitle: TextStyle,
    val largeTitleSerif: TextStyle,
    val title1: TextStyle,
    val title1Bold: TextStyle,
    val title2: TextStyle,
    val title2Bold: TextStyle,
    val title2BoldSerif: TextStyle,
    val title3: TextStyle,
    val title3Bold: TextStyle,
    val headline: TextStyle,
    val headlineBold: TextStyle,
    val headlineBoldSerif: TextStyle,
    val body: TextStyle,
    val callout: TextStyle,
    val subhead: TextStyle,
    val footnote: TextStyle,
    val caption1: TextStyle,
    val caption2: TextStyle,
    val caption2Bold: TextStyle,
    val timecode: TextStyle,
)

// Exact 11-tier Dynamic Type scale decoded verbatim from wm0.smali & nn.smali
val ClassicalTypography = ClassicalTypeRoles(
    largeTitle = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp),
    largeTitleSerif = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp),
    title1 = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
    title1Bold = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    title2 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp),
    title2Bold = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    title2BoldSerif = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    title3 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 20.sp, lineHeight = 24.sp),
    title3Bold = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    headline = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    headlineBold = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    headlineBoldSerif = TextStyle(fontFamily = NewYorkSerifFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 23.sp),
    body = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
    callout = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 21.sp),
    subhead = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
    footnote = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    caption1 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    caption2 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 13.sp),
    caption2Bold = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp),
    timecode = TextStyle(fontFamily = TabularNumbersFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

// 100% Verbatim ClassicalTokens.kt dimensions, radii, and elevations
object ClassicalDimens {
    val ScreenSideMargin = 16.dp
    val PlayerSideMargin = 24.dp
    val PlayerMetaSideMargin = 32.dp
    val MiniPlayerHeight = 64.dp
    val BottomBarHeight = 64.dp
    val ListItemHeight = 66.dp
    val LibraryRowHeight = 44.dp
    val ShelfCardWidth = 170.dp
    val ShelfCardGutter = 10.dp
    val HeroCardGutter = 10.dp
    val BrowseGridGutter = 12.dp
    val ButtonMaxWidth = 265.dp
    val ComposeMenuItemWidth = 170.dp
    val ComposerHeaderHeight = 301.dp
    val HeaderArtistImageHeight = 390.dp
    val HeaderVisualImageHeight = 240.dp
    val RecordingArtSize = 167.dp
    val PlayableArtSize = 102.dp
    val RecordingRowArtSize = 56.dp
    val TrackRowArtSize = 48.dp
    val RowImageSizeExtraSmall = 40.dp
    val RowImageSizeMedium = 64.dp
    val RowImageSizeLarge = 102.dp
    val PlayerExpandedMiniArtworkSize = 60.dp
    val PlayerBottomMaskHeight = 70.dp
    val PlayerAudioMetadataIconSize = 25.dp
    val PlayerInfoTabsBottomSpacing = 30.dp
    val PlayerQueueTopSpacing = 10.dp
    val DancingProgressBarSize = 16.dp
    val DancingProgressSingleBarWidth = 4.dp
    val DancingProgressBarSpaceWidth = 1.dp
    val CornerRadiusL = 10.dp
    val CornerRadiusM = 7.dp
    val CornerRadiusS = 5.dp
    val CardPrimaryRadius = 16.dp
    val CardSecondaryRadius = 12.dp
    val BottomSheetCornerRadius = 16.dp
    val SystemDialogCornerRadius = 16.dp
    val BookletThumbnailCornerRadius = 2.dp
    val BookletThumbnailSelectedCornerRadius = 3.dp
    val SquareHeaderArtworkElevation = 15.dp
    val DefaultElevation = 4.dp
    val ImageBorderWidth = 0.5.dp
    val ListeningGuidePlatterPadding = 15.dp
    val ListeningGuideSegmentSpacing = 50.dp
    val ListeningGuideEyebrowSpacing = 8.dp
}

// Verbatim values-sw600dp/ tablet breakpoints
object ClassicalTabletDimens {
    const val GridItemsNumber = 3
    const val ShelfCircleItems = 4.0f
    const val ShelfSquareItems = 3.0f
    const val ShelfFeaturedItems = 1.5f
    val ShelfItemGutter = 12.dp
    val MarginScreenSide = 20.dp
    val SquareHeaderArtworkSize = 400.dp
    val PlayerMarginLarge = 96.dp
    val PlayerMetadataGroupBottomMargin = 60.dp
    val PlayerNowPlayingAlbumArtMarginTop = 50.dp
    val RowImageSizeLarge = 103.dp
}

/**
 * 100% Verbatim DEX MotionScheme extracted from pz1.smali, e04.smali (b..g),
 * Lsu2;->b, Lpz1;->a, t9.smali, and pa.smali.
 */
object ClassicalMotion {
    // pz1.smali:1071 bouncy scrubber/artwork spring
    fun <T> bouncySpring(): SpringSpec<T> = spring(dampingRatio = 0.63246f, stiffness = 288.0f)
    // pz1.smali:1092 crisp damped scrubber settle spring
    fun <T> crispSpring(): SpringSpec<T> = spring(dampingRatio = 0.78076f, stiffness = 500.0f)
    // All 6 e04.smali M3 Expressive MotionScheme springs (b..g)
    fun <T> spatialDefault(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 700.0f)   // e04.b
    fun <T> spatialFast(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 1400.0f)     // e04.c
    fun <T> spatialSlow(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 300.0f)      // e04.d
    fun <T> effectsDefault(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600.0f)  // e04.e
    fun <T> effectsFast(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 3800.0f)     // e04.f
    fun <T> effectsSlow(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 800.0f)      // e04.g
    // Alias for sheet transitions (e04.b)
    fun <T> sheetSpring(): SpringSpec<T> = spatialSlow()
    val StandardEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    const val PressScaleCard = 0.97f
    const val PressScaleButton = 0.95f
    // Exact DEX constants from Lsu2;->b, Lpz1;->a, t9.smali, pa.smali
    const val ArtworkPausedScale = 0.73f
    const val ScrubberDragScale = 1.05f
    const val ScrubberHeightRatio = 16f / 7f
    val SheetFlingVelocityThreshold = 125.dp
    const val SheetPositionalThreshold = 0.5f
    // of1.smali:710 dynamic BlurEffect radii
    const val BackdropBlurArtwork = 145f
    const val BackdropBlurOverlay = 185f
}

@Immutable
data class ClassicalStyleTokens(
    val designStyle: AppDesignStyle,
    val isLightCanvas: Boolean,
    val pageCanvas: Color,
    val cardContainerColor: Color,
    val cardBorderColor: Color,
    val cardBorderWidth: Dp,
    val cardCornerRadius: Dp,
    val artworkCornerRadius: Dp,
    val useGlassCard: Boolean,
    val miniPlayerContainerColor: Color,
    val miniPlayerBorderColor: Color,
    val miniPlayerCornerRadius: Dp,
    val navBarContainerColor: Color,
    val navBarDividerColor: Color,
    val navBarShowIndicatorPill: Boolean,
    val navBarIndicatorColor: Color,
    val navBarActiveContentColor: Color,
    val navBarInactiveContentColor: Color,
    val actionCircleBg: Color,
    val topBarCircleBg: Color,
    val mediaScrimColor: Color,
    val onMediaScrimColor: Color,
    val chipSelectedContainer: Color,
    val chipSelectedLabel: Color,
    val chipUnselectedContainer: Color,
    val chipBorderColor: Color,
    val settingsCanvasColor: Color,
    val settingsCardColor: Color,
    val settingsDividerColor: Color,
    val settingsAccentColor: Color,
    val searchBarCornerRadius: Dp,
    val searchBarContainerColor: Color,
    val sheetCornerRadius: Dp,
    val dialogContainerColor: Color,
    val playerPlayButtonCornerRadius: Dp,
    val playerPlayButtonContainerColor: Color,
    val playerPlayButtonContentColor: Color,
    val artistPlayCircleBg: Color,
    val artistPlayCircleIconTint: Color,
    val darkCardContainerColor: Color,
    val darkCardBorderColor: Color,
    val albumPlayButtonBg: Color,
    val albumPlayButtonContentColor: Color,
    val albumPlayButtonCornerRadius: Dp,
    val albumSideButtonBg: Color,
    val albumSideButtonTint: Color,
    val playerToggleActiveBg: Color,
    val playerToggleActiveTint: Color,
    val libraryRowHeight: Dp,
    val settingsRowMinHeight: Dp,
    val searchBarHeight: Dp,
    val miniPlayerHeight: Dp,
    val bottomBarHeight: Dp,
)

fun isFullPageDetailSurface(
    detailPageSurface: DetailPageSurface,
    designStyle: AppDesignStyle,
): Boolean = when (detailPageSurface) {
    DetailPageSurface.MATCH_STYLE -> designStyle == AppDesignStyle.APPLE_MUSIC
    DetailPageSurface.FULL_PAGE_IMMERSIVE -> true
    DetailPageSurface.HERO_TO_SURFACE -> false
}

private val M3ExpressiveCrimsonDarkFallback = darkColorScheme(
    primary = Color(0xFFFFB2B9),
    onPrimary = Color(0xFF670016),
    primaryContainer = Color(0xFF8F0023),
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = Color(0xFFE5BDC0),
    onSecondary = Color(0xFF43292C),
    secondaryContainer = Color(0xFF5C3F42),
    onSecondaryContainer = Color(0xFFFFD9DC),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE6E7EC),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE6E7EC),
    surfaceVariant = Color(0xFF282A30),
    onSurfaceVariant = Color(0xFF9FA3B0),
    surfaceContainerLowest = Color(0xFF0E0F12),
    surfaceContainerLow = Color(0xFF1A1B1F),
    surfaceContainer = Color(0xFF1E1F23),
    surfaceContainerHigh = Color(0xFF282A30),
    surfaceContainerHighest = Color(0xFF32353D),
    outline = Color(0xFF8C8F99),
    outlineVariant = Color(0xFF3E414A),
)

private val M3ExpressiveCrimsonLightFallback = lightColorScheme(
    primary = Color(0xFFC91832),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9DC),
    onPrimaryContainer = Color(0xFF40000B),
    secondary = Color(0xFF765659),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9DC),
    onSecondaryContainer = Color(0xFF2C1518),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF1A1C20),
    surface = Color(0xFFF5F6FA),
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE9ECF3),
    onSurfaceVariant = Color(0xFF5A5F6B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE7EBF4),
    surfaceContainerHighest = Color(0xFFDDE2EE),
    outline = Color(0xFF737782),
    outlineVariant = Color(0xFFC5C9D4),
)

@RequiresApi(Build.VERSION_CODES.S)
private fun resolveDynamicM3Scheme(context: Context, isDark: Boolean): ColorScheme =
    if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

private fun resolveStyleTokens(
    designStyle: AppDesignStyle,
    isDark: Boolean,
    palette: ClassicalColorPalette,
    m3Scheme: ColorScheme,
): ClassicalStyleTokens = when (designStyle) {
    AppDesignStyle.APPLE_MUSIC_CLASSICAL -> ClassicalStyleTokens(
        designStyle = designStyle,
        isLightCanvas = !isDark,
        pageCanvas = palette.background,
        cardContainerColor = palette.groupedFill,
        cardBorderColor = palette.divider.copy(alpha = 0.25f),
        cardBorderWidth = 0.5.dp,
        cardCornerRadius = 14.dp,
        artworkCornerRadius = 12.dp,
        useGlassCard = false,
        miniPlayerContainerColor = palette.miniPlayerBackground,
        miniPlayerBorderColor = palette.divider.copy(alpha = 0.35f),
        miniPlayerCornerRadius = 14.dp,
        navBarContainerColor = palette.navBarBackground,
        navBarDividerColor = palette.divider,
        navBarShowIndicatorPill = false,
        navBarIndicatorColor = Color.Transparent,
        navBarActiveContentColor = palette.systemBlue,
        navBarInactiveContentColor = palette.labelSecondary,
        actionCircleBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f),
        topBarCircleBg = if (isDark) Color(0xFF222226).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.86f),
        mediaScrimColor = Color(0x88000000),
        onMediaScrimColor = Color.White,
        chipSelectedContainer = palette.systemBlue,
        chipSelectedLabel = Color.White,
        chipUnselectedContainer = palette.groupedFill,
        chipBorderColor = palette.divider.copy(alpha = 0.35f),
        settingsCanvasColor = palette.background,
        settingsCardColor = palette.background,
        settingsDividerColor = palette.divider,
        settingsAccentColor = palette.systemBlue,
        searchBarCornerRadius = 12.dp,
        searchBarContainerColor = if (isDark) palette.surfaceElevated else Color(0xFFEFEFF4),
        sheetCornerRadius = 16.dp,
        dialogContainerColor = palette.surfaceElevated,
        playerPlayButtonCornerRadius = 36.dp,
        playerPlayButtonContainerColor = Color.Transparent,
        playerPlayButtonContentColor = Color.White,
        artistPlayCircleBg = Color(0xFFEAECEF),
        artistPlayCircleIconTint = Color(0xFF0A0A0C),
        darkCardContainerColor = Color(0xFF1C1C1E),
        darkCardBorderColor = Color.White.copy(alpha = 0.12f),
        albumPlayButtonBg = Color(0xFFEAECEF),
        albumPlayButtonContentColor = Color(0xFF0A0A0C),
        albumPlayButtonCornerRadius = 999.dp,
        albumSideButtonBg = Color.White.copy(alpha = 0.14f),
        albumSideButtonTint = Color.White,
        playerToggleActiveBg = Color.White.copy(alpha = 0.22f),
        playerToggleActiveTint = Color.White,
        libraryRowHeight = 44.dp,
        settingsRowMinHeight = 56.dp,
        searchBarHeight = 44.dp,
        miniPlayerHeight = 64.dp,
        bottomBarHeight = 64.dp,
    )

    AppDesignStyle.APPLE_MUSIC -> {
        val redAccent = if (isDark) Color(0xFFFA2D48) else Color(0xFFD70015)
        ClassicalStyleTokens(
            designStyle = designStyle,
            isLightCanvas = !isDark,
            pageCanvas = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
            cardContainerColor = if (isDark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.78f),
            cardBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
            cardBorderWidth = 1.dp,
            cardCornerRadius = 18.dp,
            artworkCornerRadius = 14.dp,
            useGlassCard = true,
            miniPlayerContainerColor = if (isDark) Color(0xFF222226) else Color(0xFFFFFFFF),
            miniPlayerBorderColor = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f),
            miniPlayerCornerRadius = 16.dp,
            navBarContainerColor = if (isDark) Color(0xFF161618) else Color(0xFFF2F2F7),
            navBarDividerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.10f),
            navBarShowIndicatorPill = false,
            navBarIndicatorColor = Color.Transparent,
            navBarActiveContentColor = redAccent,
            navBarInactiveContentColor = palette.labelSecondary,
            actionCircleBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.07f),
            topBarCircleBg = if (isDark) Color(0xFF222226).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f),
            mediaScrimColor = Color(0x88000000),
            onMediaScrimColor = Color.White,
            chipSelectedContainer = redAccent,
            chipSelectedLabel = Color.White,
            chipUnselectedContainer = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
            chipBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
            settingsCanvasColor = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
            settingsCardColor = if (isDark) Color(0xFF161618) else Color(0xFFFFFFFF),
            settingsDividerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.10f),
            settingsAccentColor = redAccent,
            searchBarCornerRadius = 12.dp,
            searchBarContainerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
            sheetCornerRadius = 18.dp,
            dialogContainerColor = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
            playerPlayButtonCornerRadius = 36.dp,
            playerPlayButtonContainerColor = Color.Transparent,
            playerPlayButtonContentColor = Color.White,
            artistPlayCircleBg = redAccent,
            artistPlayCircleIconTint = Color.White,
            darkCardContainerColor = Color(0xFF1C1C1E),
            darkCardBorderColor = Color.White.copy(alpha = 0.14f),
            albumPlayButtonBg = redAccent,
            albumPlayButtonContentColor = Color.White,
            albumPlayButtonCornerRadius = 999.dp,
            albumSideButtonBg = Color.White.copy(alpha = 0.16f),
            albumSideButtonTint = Color.White,
            playerToggleActiveBg = redAccent.copy(alpha = 0.28f),
            playerToggleActiveTint = Color.White,
            libraryRowHeight = 52.dp,
            settingsRowMinHeight = 58.dp,
            searchBarHeight = 46.dp,
            miniPlayerHeight = 60.dp,
            bottomBarHeight = 64.dp,
        )
    }

    AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> ClassicalStyleTokens(
        designStyle = designStyle,
        isLightCanvas = !isDark,
        pageCanvas = m3Scheme.background,
        cardContainerColor = m3Scheme.surfaceContainer,
        cardBorderColor = Color.Transparent,
        cardBorderWidth = 0.dp,
        cardCornerRadius = 24.dp,
        artworkCornerRadius = 16.dp,
        useGlassCard = false,
        miniPlayerContainerColor = m3Scheme.surfaceContainerHigh,
        miniPlayerBorderColor = Color.Transparent,
        miniPlayerCornerRadius = 18.dp,
        navBarContainerColor = m3Scheme.surfaceContainerLow,
        navBarDividerColor = Color.Transparent,
        navBarShowIndicatorPill = true,
        navBarIndicatorColor = m3Scheme.secondaryContainer,
        navBarActiveContentColor = m3Scheme.onSecondaryContainer,
        navBarInactiveContentColor = m3Scheme.onSurfaceVariant,
        actionCircleBg = m3Scheme.surfaceContainerHigh,
        topBarCircleBg = m3Scheme.surfaceContainerHigh.copy(alpha = 0.92f),
        mediaScrimColor = Color(0x88000000),
        onMediaScrimColor = Color.White,
        chipSelectedContainer = m3Scheme.secondaryContainer,
        chipSelectedLabel = m3Scheme.onSecondaryContainer,
        chipUnselectedContainer = m3Scheme.surfaceContainerHigh,
        chipBorderColor = Color.Transparent,
        settingsCanvasColor = m3Scheme.background,
        settingsCardColor = m3Scheme.surfaceContainer,
        settingsDividerColor = m3Scheme.outlineVariant.copy(alpha = 0.45f),
        settingsAccentColor = m3Scheme.primary,
        searchBarCornerRadius = 28.dp,
        searchBarContainerColor = m3Scheme.surfaceContainerHigh,
        sheetCornerRadius = 28.dp,
        dialogContainerColor = m3Scheme.surfaceContainerHigh,
        playerPlayButtonCornerRadius = 22.dp,
        playerPlayButtonContainerColor = m3Scheme.primaryContainer,
        playerPlayButtonContentColor = m3Scheme.onPrimaryContainer,
        artistPlayCircleBg = m3Scheme.primaryContainer,
        artistPlayCircleIconTint = m3Scheme.onPrimaryContainer,
        darkCardContainerColor = Color(0xFF1E1F23),
        darkCardBorderColor = Color.Transparent,
        albumPlayButtonBg = m3Scheme.primaryContainer,
        albumPlayButtonContentColor = m3Scheme.onPrimaryContainer,
        albumPlayButtonCornerRadius = 20.dp,
        albumSideButtonBg = m3Scheme.secondaryContainer.copy(alpha = 0.85f),
        albumSideButtonTint = m3Scheme.onSecondaryContainer,
        playerToggleActiveBg = m3Scheme.primaryContainer.copy(alpha = 0.90f),
        playerToggleActiveTint = m3Scheme.onPrimaryContainer,
        libraryRowHeight = 52.dp,
        settingsRowMinHeight = 58.dp,
        searchBarHeight = 46.dp,
        miniPlayerHeight = 60.dp,
        bottomBarHeight = 64.dp,
    )
}

val LocalClassicalColors = staticCompositionLocalOf { ClassicalLightPalette }
val LocalClassicalTypography = staticCompositionLocalOf { ClassicalTypography }
val LocalClassicalStyleTokens = staticCompositionLocalOf {
    resolveStyleTokens(
        designStyle = AppDesignStyle.APPLE_MUSIC_CLASSICAL,
        isDark = false,
        palette = ClassicalLightPalette,
        m3Scheme = M3ExpressiveCrimsonLightFallback,
    )
}

fun buildClassicalTypography(
    style: AppFontStyle,
    designStyle: AppDesignStyle = AppDesignStyle.APPLE_MUSIC_CLASSICAL,
): ClassicalTypeRoles {
    val effectiveStyle = if (style == AppFontStyle.FOLLOW_STYLE) {
        when (designStyle) {
            AppDesignStyle.APPLE_MUSIC_CLASSICAL -> AppFontStyle.CLASSICAL_SERIF
            AppDesignStyle.APPLE_MUSIC -> AppFontStyle.MODERN_SANS
            AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> AppFontStyle.MODERN_SANS
        }
    } else {
        style
    }
    val displayFamily = when (effectiveStyle) {
        AppFontStyle.FOLLOW_STYLE,
        AppFontStyle.CLASSICAL_SERIF -> NewYorkSerifFamily
        AppFontStyle.MODERN_SANS -> SfProFamily
        AppFontStyle.EDITORIAL_DISPLAY -> FontFamily.Serif
        AppFontStyle.MONOSPACE -> FontFamily.Monospace
    }
    val uiFamily = when (effectiveStyle) {
        AppFontStyle.FOLLOW_STYLE,
        AppFontStyle.CLASSICAL_SERIF -> SfProFamily
        AppFontStyle.MODERN_SANS -> SfProFamily
        AppFontStyle.EDITORIAL_DISPLAY -> FontFamily.Serif
        AppFontStyle.MONOSPACE -> SfProFamily
    }
    val letterSpacingDelta = if (effectiveStyle == AppFontStyle.MONOSPACE) (-0.3).sp else 0.sp
    return ClassicalTypeRoles(
        largeTitle = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = letterSpacingDelta),
        largeTitleSerif = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 41.sp, letterSpacing = letterSpacingDelta),
        title1 = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
        title1Bold = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
        title2 = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp),
        title2Bold = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        title2BoldSerif = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        title3 = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.Normal, fontSize = 20.sp, lineHeight = 24.sp),
        title3Bold = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
        headline = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
        headlineBold = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
        headlineBoldSerif = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 23.sp),
        body = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
        callout = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 21.sp),
        subhead = TextStyle(fontFamily = uiFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
        footnote = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
        caption1 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        caption2 = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 13.sp),
        caption2Bold = TextStyle(fontFamily = SfProFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp),
        timecode = TextStyle(fontFamily = TabularNumbersFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    )
}

@Composable
fun ClassicalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontStyle: AppFontStyle = AppFontStyle.FOLLOW_STYLE,
    designStyle: AppDesignStyle = AppDesignStyle.APPLE_MUSIC_CLASSICAL,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val resolvedTypography = remember(fontStyle, designStyle) {
        buildClassicalTypography(fontStyle, designStyle)
    }
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val m3Scheme = remember(designStyle, isDark, context) {
        when (designStyle) {
            AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    resolveDynamicM3Scheme(context, isDark)
                } else if (isDark) {
                    M3ExpressiveCrimsonDarkFallback
                } else {
                    M3ExpressiveCrimsonLightFallback
                }
            }
            AppDesignStyle.APPLE_MUSIC -> {
                val base = if (isDark) ClassicalDarkPalette else ClassicalLightPalette
                val redAccent = if (isDark) Color(0xFFFA2D48) else Color(0xFFD70015)
                if (isDark) {
                    darkColorScheme(
                        primary = redAccent,
                        onPrimary = Color.White,
                        secondary = redAccent,
                        onSecondary = Color.White,
                        error = base.systemRed,
                        background = Color(0xFF000000),
                        onBackground = Color.White,
                        surface = Color(0xFF000000),
                        onSurface = Color.White,
                        surfaceVariant = Color(0xFF161618),
                        onSurfaceVariant = base.labelSecondary,
                        surfaceContainerLow = Color(0xFF161618),
                        surfaceContainer = Color(0xFF1C1C1E),
                        surfaceContainerHigh = Color(0xFF222226),
                        outline = base.divider,
                    )
                } else {
                    lightColorScheme(
                        primary = redAccent,
                        onPrimary = Color.White,
                        secondary = redAccent,
                        onSecondary = Color.White,
                        error = base.systemRed,
                        background = Color(0xFFF2F2F7),
                        onBackground = Color.Black,
                        surface = Color(0xFFF2F2F7),
                        onSurface = Color.Black,
                        surfaceVariant = Color(0xFFFFFFFF),
                        onSurfaceVariant = base.labelSecondary,
                        surfaceContainerLow = Color(0xFFF8F8FB),
                        surfaceContainer = Color(0xFFFFFFFF),
                        surfaceContainerHigh = Color(0xFFFFFFFF),
                        outline = base.divider,
                    )
                }
            }
            AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
                val base = if (isDark) ClassicalDarkPalette else ClassicalLightPalette
                val blueAccent = if (isDark) Color(0xFF0091FF) else Color(0xFF0066CC)
                if (isDark) {
                    darkColorScheme(
                        primary = blueAccent,
                        onPrimary = Color.White,
                        secondary = base.accentPink,
                        onSecondary = Color.White,
                        error = base.systemRed,
                        background = base.background,
                        onBackground = base.labelPrimary,
                        surface = base.surface,
                        onSurface = base.labelPrimary,
                        surfaceVariant = base.groupedFill,
                        onSurfaceVariant = base.labelSecondary,
                        outline = base.divider,
                    )
                } else {
                    lightColorScheme(
                        primary = blueAccent,
                        onPrimary = Color.White,
                        secondary = base.accentPink,
                        onSecondary = Color.White,
                        error = base.systemRed,
                        background = base.background,
                        onBackground = base.labelPrimary,
                        surface = base.surface,
                        onSurface = base.labelPrimary,
                        surfaceVariant = base.groupedFill,
                        onSurfaceVariant = base.labelSecondary,
                        outline = base.divider,
                    )
                }
            }
        }
    }

    val palette = remember(designStyle, isDark, m3Scheme) {
        val base = if (isDark) ClassicalDarkPalette else ClassicalLightPalette
        when (designStyle) {
            AppDesignStyle.APPLE_MUSIC_CLASSICAL -> base.copy(
                systemBlue = if (isDark) Color(0xFF0091FF) else Color(0xFF0066CC),
            )
            AppDesignStyle.APPLE_MUSIC -> {
                val redAccent = if (isDark) Color(0xFFFA2D48) else Color(0xFFD70015)
                base.copy(
                    background = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
                    surface = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
                    surfaceElevated = if (isDark) Color(0xFF161618) else Color(0xFFFFFFFF),
                    groupedFill = if (isDark) Color(0xFF161618) else Color(0xFFFFFFFF),
                    groupedBackground = if (isDark) Color(0xFF000000) else Color(0xFFF2F2F7),
                    systemBlue = redAccent,
                    accentPink = redAccent,
                    navBarBackground = if (isDark) Color(0xFF161618) else Color(0xFFF2F2F7),
                    miniPlayerBackground = if (isDark) Color(0xFF222226) else Color(0xFFFFFFFF),
                )
            }
            AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> base.copy(
                background = m3Scheme.background,
                surface = m3Scheme.surface,
                surfaceElevated = m3Scheme.surfaceContainer,
                tertiaryBackground = m3Scheme.surfaceContainerHigh,
                elevatedBackground = m3Scheme.surfaceContainerHighest,
                groupedFill = m3Scheme.surfaceContainer,
                groupedBackground = m3Scheme.background,
                labelPrimary = m3Scheme.onSurface,
                labelSecondary = m3Scheme.onSurfaceVariant,
                systemBlue = m3Scheme.primary,
                navBarBackground = m3Scheme.surfaceContainerLow,
                miniPlayerBackground = m3Scheme.surfaceContainerHigh,
                divider = m3Scheme.outlineVariant,
            )
        }
    }

    val styleTokens = remember(designStyle, isDark, palette, m3Scheme) {
        resolveStyleTokens(designStyle, isDark, palette, m3Scheme)
    }

    CompositionLocalProvider(
        LocalClassicalColors provides palette,
        LocalClassicalTypography provides resolvedTypography,
        LocalClassicalStyleTokens provides styleTokens,
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content,
        )
    }
}
