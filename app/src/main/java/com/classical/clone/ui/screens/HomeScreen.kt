package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.Recording
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.ui.res.painterResource
import com.classical.clone.R

@Composable
fun HomeScreen(
    uiState: AppUiState,
    onNavigate: (ClassicalRoute) -> Unit,
    onOpenCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val listState = rememberLazyListState()
    val showCollapsedTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 90 }
    }
    var showMoreMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Exact 56dp compact bar with collapsing title + Cast + More options (Settings)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (showCollapsedTitle) "Home" else "",
                style = typo.headlineBold,
                color = colors.labelPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_cast),
                    contentDescription = "Chromecast",
                    tint = colors.accentPink,
                    modifier = Modifier.size(24.dp),
                )
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more),
                        contentDescription = "More options",
                        tint = colors.accentPink,
                        modifier = Modifier.size(26.dp),
                    )
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("Settings", style = typo.body, color = colors.labelPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onNavigate(ClassicalRoute.Settings)
                        },
                    )
                }
            }
        }
        if (showCollapsedTitle) {
            ClassicalDivider(startIndent = 0.dp)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Exact 34/41sp Large Title
            item(key = "home_large_title") {
                Text(
                    text = "Home",
                    style = typo.largeTitle,
                    color = colors.labelPrimary,
                    modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 4.dp),
                )
            }

            // Editorial Featured Hero Carousel (348dp card width + 10dp gutter -> ~35dp next-card peek)
            item(key = "home_hero_carousel") {
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
                    horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.HeroCardGutter),
                ) {
                    items(ClassicalDemoCatalog.playlists, key = { it.id }) { playlist ->
                        HeroPlaylistCard(
                            playlist = playlist,
                            onClick = { onNavigate(ClassicalRoute.PlaylistDetail(playlist.id)) },
                        )
                    }
                }
            }

            // Recently Played Shelf
            item(key = "home_recently_played") {
                Spacer(Modifier.height(18.dp))
                ClassicalSectionHeading(
                    title = "Recently Played",
                    onClick = { onNavigate(ClassicalRoute.SeeAllRecordings("Recently Played")) },
                )
                RecordingSquareShelf(
                    recordings = uiState.allRecordings.take(6),
                    onRecordingClick = { onNavigate(ClassicalRoute.RecordingDetail(it.id)) },
                )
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

            // New Releases Shelf
            item(key = "home_new_releases") {
                Spacer(Modifier.height(18.dp))
                ClassicalSectionHeading(
                    title = "New Releases",
                    onClick = { onNavigate(ClassicalRoute.SeeAllRecordings("New Releases")) },
                )
                RecordingSquareShelf(
                    recordings = ClassicalDemoCatalog.recordings,
                    onRecordingClick = { onNavigate(ClassicalRoute.RecordingDetail(it.id)) },
                )
            }

            // Updated Playlists Shelf
            item(key = "home_updated_playlists") {
                Spacer(Modifier.height(18.dp))
                ClassicalSectionHeading(
                    title = "Updated Playlists",
                    showChevron = false,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
                    horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.ShelfCardGutter),
                ) {
                    items(ClassicalDemoCatalog.playlists, key = { "pl_shelf_${it.id}" }) { pl ->
                        Column(
                            modifier = Modifier
                                .width(ClassicalDimens.ShelfCardWidth)
                                .clickable { onNavigate(ClassicalRoute.PlaylistDetail(pl.id)) },
                        ) {
                            ClassicalArtwork(
                                palette = pl.artwork,
                                modifier = Modifier
                                    .size(ClassicalDimens.ShelfCardWidth),
                                shape = RoundedCornerShape(ClassicalDimens.CornerRadiusL),
                                monogramSizeSp = 36,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = pl.title,
                                style = typo.subhead,
                                color = colors.labelPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = pl.curator,
                                style = typo.footnote,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
            .clickable(onClick = onClick),
    ) {
        Text(
            text = playlist.eyebrow,
            style = typo.caption2Bold,
            color = colors.labelSecondary,
            maxLines = 1,
        )
        Text(
            text = playlist.title,
            style = typo.title3,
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
                .aspectRatio(1.5f), // Exact 3:2 editorial ratio from kit
        ) {
            ClassicalArtwork(
                palette = playlist.artwork,
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(ClassicalDimens.CardSecondaryRadius),
                monogramSizeSp = 48,
            )
            Text(
                text = playlist.updatedLabel,
                style = typo.caption2Bold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            )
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
    LazyRow(
        contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
        horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.ShelfCardGutter),
    ) {
        items(recordings, key = { it.id }) { rec ->
            Column(
                modifier = Modifier
                    .width(ClassicalDimens.ShelfCardWidth)
                    .clickable { onRecordingClick(rec) },
            ) {
                ClassicalArtwork(
                    palette = rec.artwork,
                    modifier = Modifier.size(ClassicalDimens.ShelfCardWidth),
                    shape = RoundedCornerShape(ClassicalDimens.CornerRadiusL),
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
