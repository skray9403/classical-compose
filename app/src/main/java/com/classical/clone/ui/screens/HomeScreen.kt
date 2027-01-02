package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalCollapsingTopBar
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.classicalPressScale
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.theme.LocalClassicalStyleTokens

@Composable
fun HomeScreen(
    uiState: AppUiState,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit = { _, _ -> },
    onRefreshHome: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    val listState = rememberLazyListState()
    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / 110f).coerceIn(0f, 1f)
            }
        }
    }

    val feed = uiState.homeFeed
    val hasAnyLiveContent = feed.heroPlaylists.isNotEmpty() ||
        feed.topSongs.isNotEmpty() ||
        feed.topAlbums.isNotEmpty() ||
        feed.ytShelves.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        ClassicalCollapsingTopBar(
            title = "Home",
            collapseFraction = collapseFraction,
            onOpenSettings = { onNavigate(ClassicalRoute.Settings) },
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Exact New York Serif Large Title with smooth scroll-linked fade
            item(key = "home_large_title") {
                Text(
                    text = "Home",
                    style = typo.largeTitleSerif,
                    color = colors.labelPrimary,
                    modifier = Modifier
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 2.dp)
                        .graphicsLayer { alpha = (1f - collapseFraction).coerceIn(0f, 1f) },
                )
            }

            if (uiState.isLoadingHome && !hasAnyLiveContent) {
                item(key = "home_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 72.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = colors.accentPink,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Loading Apple Music & YouTube Music…",
                            style = typo.subhead,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else if (!hasAnyLiveContent && uiState.recentTracks.isEmpty() && uiState.localLibrary.recordings.isEmpty()) {
                item(key = "home_empty_retry") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No Recommendations Loaded",
                            style = typo.headline,
                            color = colors.labelPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = uiState.homeError ?: "Connect to the internet to browse live Apple Music charts and YouTube Music picks.",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        val ctaRadius = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE) 20.dp else 10.dp
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ctaRadius))
                                    .background(colors.accentPink)
                                    .classicalPressScale(0.95f, haptic = true, onClick = onRefreshHome)
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text("Retry", style = typo.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(ctaRadius))
                                    .background(colors.groupedFill)
                                    .classicalPressScale(0.95f, haptic = true, onClick = onOpenSearch)
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text("Search Music", style = typo.subhead.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                            }
                        }
                    }
                }
            }

            // Editorial Featured Hero Carousel (348dp card width + 10dp gutter -> ~35dp next-card peek)
            if (feed.heroPlaylists.isNotEmpty()) {
                item(key = "home_hero_carousel") {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
                        horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.HeroCardGutter),
                    ) {
                        items(feed.heroPlaylists, key = { it.id }) { playlist ->
                            HeroPlaylistCard(
                                playlist = playlist,
                                onClick = { onNavigate(ClassicalRoute.PlaylistDetail(playlist.id)) },
                            )
                        }
                    }
                }
            }

            // Recently Played Shelf (from Room persistence)
            if (uiState.recentTracks.isNotEmpty()) {
                item(key = "home_recently_played") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(
                        title = "Recently Played",
                        onClick = null,
                    )
                    TrackSquareShelf(
                        tracks = uiState.recentTracks.take(12),
                        onTrackClick = { idx -> onPlayTracks(uiState.recentTracks.take(12), idx) },
                    )
                }
            }

            // Apple Music Live Top Songs Shelf
            if (feed.topSongs.isNotEmpty()) {
                item(key = "home_apple_top_songs") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(
                        title = "Top Songs",
                        onClick = { onNavigate(ClassicalRoute.PlaylistDetail("live_pl_apple_top")) },
                    )
                    TrackSquareShelf(
                        tracks = feed.topSongs.take(15),
                        onTrackClick = { idx -> onPlayTracks(feed.topSongs, idx) },
                    )
                }
            }

            // Apple Music Live Top Albums Shelf
            if (feed.topAlbums.isNotEmpty()) {
                item(key = "home_apple_top_albums") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(
                        title = "Top Albums",
                        onClick = { onNavigate(ClassicalRoute.SeeAllRecordings("Top Albums")) },
                    )
                    RecordingSquareShelf(
                        recordings = feed.topAlbums.take(15),
                        onRecordingClick = { onNavigate(ClassicalRoute.RecordingDetail(it.id)) },
                    )
                }
            }

            // YouTube Music Live Recommendation Shelves (FEmusic_home)
            feed.ytShelves.forEachIndexed { sIdx, shelf ->
                item(key = shelf.id) {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(
                        title = shelf.title,
                        onClick = {
                            val plId = "live_pl_yt_$sIdx"
                            if (feed.heroPlaylists.any { it.id == plId }) {
                                onNavigate(ClassicalRoute.PlaylistDetail(plId))
                            }
                        },
                    )
                    TrackSquareShelf(
                        tracks = shelf.tracks,
                        onTrackClick = { idx -> onPlayTracks(shelf.tracks, idx) },
                    )
                }
            }

            // Local On-Device Audio Shelf (shown automatically when local files exist)
            if (uiState.localLibrary.recordings.isNotEmpty()) {
                item(key = "home_local_audio") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(
                        title = "On This Device",
                        onClick = { onNavigate(ClassicalRoute.SeeAllRecordings("On This Device")) },
                    )
                    RecordingSquareShelf(
                        recordings = uiState.localLibrary.recordings.take(8),
                        onRecordingClick = { onNavigate(ClassicalRoute.RecordingDetail(it.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPlaylistCard(
    playlist: ClassicalPlaylist,
    onClick: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Column(
        modifier = Modifier
            .width(348.dp)
            .classicalPressScale(ClassicalMotion.PressScaleCard, onClick = onClick),
    ) {
        Text(
            text = playlist.eyebrow,
            style = typo.caption2Bold,
            color = colors.labelSecondary,
            maxLines = 1,
        )
        Text(
            text = playlist.title,
            style = typo.headlineBoldSerif.copy(fontSize = 20.sp, lineHeight = 25.sp),
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = playlist.curator,
            style = typo.title3,
            color = colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.5f),
        ) {
            val styleTokens = LocalClassicalStyleTokens.current
            ClassicalArtwork(
                palette = playlist.artwork,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(styleTokens.cardCornerRadius),
                monogramSizeSp = 48,
            )
            Text(
                text = playlist.updatedLabel,
                style = typo.caption2Bold,
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            )
        }
    }
}

@Composable
private fun TrackSquareShelf(
    tracks: List<MovementTrack>,
    onTrackClick: (Int) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
        horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.ShelfCardGutter),
    ) {
        itemsIndexed(tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
            Column(
                modifier = Modifier
                    .width(ClassicalDimens.ShelfCardWidth)
                    .classicalPressScale(ClassicalMotion.PressScaleCard) { onTrackClick(idx) },
            ) {
                ClassicalArtwork(
                    palette = track.artwork,
                    modifier = Modifier.size(ClassicalDimens.ShelfCardWidth),
                    shape = RoundedCornerShape(styleTokens.artworkCornerRadius),
                    monogramSizeSp = 36,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = track.title,
                    style = typo.subhead,
                    color = colors.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artists,
                    style = typo.footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RecordingSquareShelf(
    recordings: List<Recording>,
    onRecordingClick: (Recording) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
        horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.ShelfCardGutter),
    ) {
        items(recordings, key = { it.id }) { rec ->
            Column(
                modifier = Modifier
                    .width(ClassicalDimens.ShelfCardWidth)
                    .classicalPressScale(ClassicalMotion.PressScaleCard) { onRecordingClick(rec) },
            ) {
                ClassicalArtwork(
                    palette = rec.artwork,
                    modifier = Modifier.size(ClassicalDimens.ShelfCardWidth),
                    shape = RoundedCornerShape(styleTokens.artworkCornerRadius),
                    monogramSizeSp = 36,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = rec.title,
                    style = typo.subhead,
                    color = colors.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = rec.artists,
                    style = typo.footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
