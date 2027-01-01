package com.classical.clone.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable Apple Music design tokens shared across Artist, Album, and Player screens.
 * Keeps proportions, corner radii, row density, and adaptive poster sizing uniform everywhere.
 */
object AppleMusicTokens {
    // Top bar & floating controls
    val TopBarHeight: Dp = 60.dp
    val TopBarHorizontalPadding: Dp = 12.dp
    val TopBarCircleSize: Dp = 40.dp
    val TopBarCircleIconSize: Dp = 19.dp
    val TopBarCircleBg: Color = Color(0xFF222226).copy(alpha = 0.78f)
    val TopBarPinnedSecondarySize: Dp = 38.dp
    val TopBarPinnedPrimarySize: Dp = 46.dp
    val TopBarSolidBg: Color = Color(0xFF0A0A0C)

    // Action row controls
    val ActionCircleSize: Dp = 46.dp
    val ActionPlayPillWidth: Dp = 166.dp
    val ActionPlayPillHeight: Dp = 46.dp
    val ActionRowSpacing: Dp = 14.dp
    val ActionCircleBg: Color = Color.White.copy(alpha = 0.14f)

    // Artist Hero & Album Poster adaptive sizing
    val AlbumPosterCornerRadius: Dp = 14.dp
    val AlbumPosterElevation: Dp = 20.dp
    val AlbumHeaderTopPadding: Dp = 56.dp
    val ArtistHeroWordmarkSize = 36.sp
    val ArtistHeroWordmarkLineHeight = 40.sp
    val ArtistHeroPlayCircleSize: Dp = 64.dp
    val ArtistHeroSideCircleSize: Dp = 44.dp

    // Compact Apple Music album tracklist rhythm (matches 1000150797)
    val TrackRowHorizontalStart: Dp = 20.dp
    val TrackRowHorizontalEnd: Dp = 6.dp
    val TrackRowVerticalPad: Dp = 4.dp
    val TrackRowMinHeight: Dp = 46.dp
    val TrackNumberWidth: Dp = 26.dp
    val TrackOverflowSize: Dp = 36.dp
    val TrackDividerIndent: Dp = 46.dp
    val HairlineDivider: Color = Color.White.copy(alpha = 0.12f)
    val HairlineThickness: Dp = 0.5.dp

    // Adaptive helpers
    fun albumPosterSize(screenWidthDp: Int): Dp =
        (screenWidthDp * 0.68f).dp.coerceIn(264.dp, 296.dp)

    fun artistHeroHeight(screenHeightDp: Int): Dp =
        (screenHeightDp * 0.56f).dp.coerceIn(460.dp, 540.dp)

    fun artistWordmarkTopPadding(heroHeightDp: Dp): Dp =
        (heroHeightDp * 0.58f).coerceAtLeast(270.dp)
}
