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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.data.ArtistPageStyle
import com.classical.clone.data.AudioTrait
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.Composer
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import com.classical.clone.data.Work
import com.classical.clone.ui.components.AudioTraitsInlineRow
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalMenuIcon
import com.classical.clone.ui.components.ClassicalPlayPill
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.DancingEqualizerBars
import com.classical.clone.ui.components.formatTimecode
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.classicalRowPress

@Composable
fun ComposerDetailScreen(
    composer: Composer,
    uiState: AppUiState,
    currentTrackId: String? = null,
    isPlaying: Boolean = false,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayPlaylist: (ClassicalPlaylist) -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit = { _, _ -> },
    onPlayNext: (MovementTrack) -> Unit = {},
    onToggleFavoriteTrack: (String) -> Unit = {},
    onToggleFollowArtist: (Composer) -> Unit = {},
    onSetArtistPageStyle: (ArtistPageStyle) -> Unit = {},
    onShowEditorial: (String, String) -> Unit,
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val composerWorks = emptyList<com.classical.clone.data.Work>()
    val liveTopSongs = uiState.loadedArtistTopSongs[composer.id].orEmpty()
    val liveAlbums = uiState.loadedArtistAlbums[composer.id].orEmpty()
    val isLoadingArtist = uiState.loadingArtistIds.contains(composer.id)
    val composerRecordings = (liveAlbums + uiState.allRecordings.filter {
        it.composerId == composer.id || it.composerName.equals(composer.name, ignoreCase = true)
    }).distinctBy { it.id }
    val featuredPl = composer.featuredPlaylistId?.let { id -> uiState.allPlaylists.find { it.id == id } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            val isAppleStyle = uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC
            val isFollowing = uiState.followedArtists.any { it.id == composer.id }
            item(key = if (isAppleStyle) "am_comp_header" else "cl_comp_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isAppleStyle) 390.dp else ClassicalDimens.ComposerHeaderHeight + 70.dp),
                ) {
                    ClassicalArtwork(
                        palette = composer.artwork,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(0.dp),
                        monogramSizeSp = 84,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.30f),
                                    0.50f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.86f),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 18.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = composer.eraYears.ifBlank { "Artist" },
                                style = typo.caption2Bold,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = composer.name,
                                style = if (isAppleStyle) typo.largeTitle else typo.largeTitleSerif,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (isFollowing) colors.accentPink else Color.White.copy(alpha = 0.22f))
                                    .clickable { onToggleFollowArtist(composer) }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isFollowing) "Following" else "Follow",
                                    style = typo.caption2Bold,
                                    color = Color.White,
                                )
                            }
                        }
                        if (isAppleStyle && liveTopSongs.isNotEmpty()) {
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentPink)
                                    .clickable { onPlayTracks(liveTopSongs, 0) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_play),
                                    contentDescription = "Play Top Songs",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (liveTopSongs.isNotEmpty()) {
                item(key = "comp_play_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalPlayPill(width = 132.dp, onClick = { onPlayTracks(liveTopSongs, 0) })
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "${liveTopSongs.size} top songs",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    ClassicalDivider()
                }
            } else if (isLoadingArtist) {
                item(key = "comp_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = colors.accentPink,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Loading artist catalog…", style = typo.subhead, color = colors.labelSecondary)
                    }
                }
            }

            if (liveTopSongs.isNotEmpty()) {
                item(key = "comp_top_songs_hdr") {
                    Spacer(Modifier.height(8.dp))
                    ClassicalSectionHeading("Top Songs", showChevron = false)
                }
                itemsIndexed(liveTopSongs, key = { _, t -> t.id }) { idx, track ->
                    val isActive = track.id == currentTrackId
                    var showTrackMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(liveTopSongs, idx) }
                            .padding(start = ClassicalDimens.ScreenSideMargin, end = 4.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = track.artwork,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(6.dp),
                            monogramSizeSp = 15,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = typo.callout,
                                color = if (isActive) colors.accentPink else colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = track.workTitle.ifBlank { track.artists },
                                style = typo.footnote,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isActive) {
                            Spacer(Modifier.width(6.dp))
                            DancingEqualizerBars(isPlaying = isPlaying, tint = colors.accentPink)
                        }
                        Box {
                            ClassicalPressIconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(44.dp)) {
                                Icon(painterResource(R.drawable.ic_more), contentDescription = "Options", tint = colors.labelSecondary)
                            }
                            DropdownMenu(
                                expanded = showTrackMenu,
                                onDismissRequest = { showTrackMenu = false },
                                containerColor = colors.surfaceElevated,
                            ) {
                                val isFav = uiState.favoriteTrackIds.contains(track.id)
                                DropdownMenuItem(
                                    text = { Text(if (isFav) "Undo Favorite" else "Favorite", style = typo.body, color = colors.labelPrimary) },
                                    trailingIcon = { ClassicalMenuIcon(if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty, tint = if (isFav) colors.accentPink else colors.labelPrimary) },
                                    onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                                    onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                                )
                            }
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            if (featuredPl != null) {
                item(key = "comp_editors_choice") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.PlaylistDetail(featuredPl.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = featuredPl.artwork,
                            modifier = Modifier.size(ClassicalDimens.PlayableArtSize),
                            shape = RoundedCornerShape(ClassicalDimens.CornerRadiusM),
                            monogramSizeSp = 28,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EDITOR’S CHOICE", style = typo.caption2Bold, color = colors.labelSecondary)
                            Text(featuredPl.title, style = typo.headline, color = colors.labelPrimary, maxLines = 2)
                            Spacer(Modifier.height(10.dp))
                            ClassicalPlayPill(width = 104.dp, onClick = { onPlayPlaylist(featuredPl) })
                        }
                    }
                    ClassicalDivider()
                }
            }

            if (composerWorks.isNotEmpty()) {
                item(key = "comp_works_hdr") {
                    Spacer(Modifier.height(8.dp))
                    ClassicalSectionHeading("Well-Known Works", showChevron = false)
                }
                items(composerWorks, key = { it.id }) { work ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(75.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.WorkDetail(work.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(work.composerShort, style = typo.caption2Bold, color = colors.labelSecondary)
                            Text(work.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(work.catalogNumber, style = typo.footnote, color = colors.labelSecondary)
                        }
                        Text(work.recordingsCount.toString(), style = typo.subhead, color = colors.labelSecondary)
                        Spacer(Modifier.width(6.dp))
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                    }
                    ClassicalDivider()
                }
            }

            if (composerRecordings.isNotEmpty()) {
                item(key = "comp_recs_hdr") {
                    Spacer(Modifier.height(12.dp))
                    ClassicalSectionHeading(
                        title = if (uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC) "Albums" else "Recordings",
                        showChevron = false,
                    )
                }
                if (uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC) {
                    item(key = "am_albums_carousel") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(composerRecordings, key = { "am_alb_${it.id}" }) { rec ->
                                Column(
                                    modifier = Modifier
                                        .width(156.dp)
                                        .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) },
                                ) {
                                    ClassicalArtwork(
                                        palette = rec.artwork,
                                        modifier = Modifier.size(156.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        monogramSizeSp = 26,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = rec.title,
                                        style = typo.subhead.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${rec.year}",
                                        style = typo.footnote,
                                        color = colors.labelSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(composerRecordings, key = { "cl_alb_${it.id}" }) { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClassicalArtwork(rec.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(7.dp), monogramSizeSp = 18)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${rec.artists} · ${rec.year}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                        }
                        ClassicalDivider(startIndent = 84.dp)
                    }
                }
            }
        }

        // Translucent overlay top bar (Back + Share)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
            }
            Row(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable {
                        val next = if (uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC) {
                            ArtistPageStyle.CLASSICAL
                        } else {
                            ArtistPageStyle.APPLE_MUSIC
                        }
                        onSetArtistPageStyle(next)
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC) "Apple Style ⇄" else "Classical Style ⇄",
                    style = typo.caption2Bold,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
fun WorkDetailScreen(
    work: Work,
    uiState: AppUiState,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayRecording: (Recording) -> Unit,
    onShowEditorial: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val recordings = uiState.allRecordings.filter { it.workId == work.id }
    val editorsChoice = recordings.find { it.id == work.editorsChoiceRecordingId } ?: recordings.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.labelPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "work_hdr") {
                Column(modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin)) {
                    Row(
                        modifier = Modifier.classicalRowPress { onNavigate(ClassicalRoute.ComposerDetail(work.composerId)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(work.composerName, style = typo.title3, color = colors.labelPrimary)
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelSecondary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(work.title, style = typo.largeTitleSerif, color = colors.labelPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(work.catalogNumber, style = typo.title3, color = colors.labelSecondary)
                    Spacer(Modifier.height(14.dp))
                    Column(modifier = Modifier.classicalRowPress { onShowEditorial(work.title, work.editorialNotes) }) {
                        Text(
                            text = work.editorialNotes,
                            style = typo.subhead,
                            color = colors.labelSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("MORE", style = typo.caption2Bold, color = colors.labelPrimary, modifier = Modifier.align(Alignment.End))
                    }
                }
            }

            if (editorsChoice != null) {
                item(key = "work_editors_choice") {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(editorsChoice.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = editorsChoice.artwork,
                            modifier = Modifier.size(ClassicalDimens.PlayableArtSize),
                            shape = RoundedCornerShape(ClassicalDimens.CornerRadiusM),
                            monogramSizeSp = 28,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EDITOR’S CHOICE", style = typo.caption2Bold, color = colors.labelSecondary)
                            Text(editorsChoice.artists, style = typo.headline, color = colors.labelPrimary, maxLines = 1)
                            if (editorsChoice.traits.contains(AudioTrait.LISTENING_GUIDE)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_booklet_player_metadata), contentDescription = null, tint = colors.labelSecondary, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Listening Guides", style = typo.caption1, color = colors.labelSecondary)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            ClassicalPlayPill(width = 104.dp, onClick = { onPlayRecording(editorsChoice) })
                        }
                    }
                    ClassicalDivider()
                }
            }

            item(key = "work_pop_hdr") {
                Spacer(Modifier.height(8.dp))
                ClassicalSectionHeading("Popular Recordings", showChevron = false)
            }

            items(recordings, key = { it.id }) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClassicalArtwork(rec.artwork, modifier = Modifier.size(ClassicalDimens.RecordingRowArtSize), shape = RoundedCornerShape(7.dp), monogramSizeSp = 18)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.artists, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${rec.year} · ${rec.tracks.size} track${if (rec.tracks.size == 1) "" else "s"}", style = typo.footnote, color = colors.labelSecondary)
                    }
                    Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                }
                ClassicalDivider(startIndent = 82.dp)
            }
        }
    }
}

@Composable
fun RecordingDetailScreen(
    recording: Recording,
    uiState: AppUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayTrackIndex: (Int) -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onTraitClick: (AudioTrait) -> Unit,
    onOpenBooklet: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val inLibrary = uiState.libraryRecordingIds.contains(recording.id)
    var showTopMore by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Exact Recording Detail top bar (1000149585): Black Back, Cast, Add, More icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.labelPrimary)
            }
            Spacer(Modifier.weight(1f))
            ClassicalPressIconButton(onClick = onToggleLibrary, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(if (inLibrary) R.drawable.ic_added_to_library else R.drawable.ic_add),
                    contentDescription = if (inLibrary) "Remove from library" else "Add to library",
                    tint = colors.labelPrimary,
                )
            }
            Box {
                ClassicalPressIconButton(onClick = { showTopMore = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = colors.labelPrimary)
                }
                DropdownMenu(
                    expanded = showTopMore,
                    onDismissRequest = { showTopMore = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text(if (inLibrary) "Remove from Library" else "Add to Library", style = typo.body, color = colors.labelPrimary) },
                        trailingIcon = { ClassicalMenuIcon(if (inLibrary) R.drawable.ic_menu_checkmark else R.drawable.ic_add) },
                        onClick = { showTopMore = false; onToggleLibrary() },
                    )
                    if (recording.booklet != null) {
                        DropdownMenuItem(
                            text = { Text("View Album Booklet", style = typo.body, color = colors.labelPrimary) },
                            trailingIcon = { ClassicalMenuIcon(R.drawable.ic_booklet_menu) },
                            onClick = { showTopMore = false; onOpenBooklet() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Go to Composer", style = typo.body, color = colors.labelPrimary) },
                        trailingIcon = { ClassicalMenuIcon(R.drawable.ic_composers_small) },
                        onClick = { showTopMore = false; onNavigate(ClassicalRoute.ComposerDetail(recording.composerId)) },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Exact centered headerRecording (1000149585): New York Serif title, black artist name, full-pill black Play button
            item(key = "rec_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ClassicalArtwork(
                        palette = recording.artwork,
                        modifier = Modifier
                            .size(ClassicalDimens.RecordingArtSize)
                            .shadow(15.dp, RoundedCornerShape(ClassicalDimens.CornerRadiusL)),
                        shape = RoundedCornerShape(ClassicalDimens.CornerRadiusL),
                        monogramSizeSp = 44,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = recording.composerShort,
                        style = typo.caption2Bold,
                        color = colors.labelSecondary,
                        modifier = Modifier.classicalRowPress { onNavigate(ClassicalRoute.ComposerDetail(recording.composerId)) },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = recording.title,
                        style = typo.title2BoldSerif,
                        color = colors.labelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = recording.artists,
                        style = typo.title3,
                        color = colors.labelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    AudioTraitsInlineRow(
                        year = recording.year,
                        traits = recording.traits,
                        onTraitClick = onTraitClick,
                    )
                    Spacer(Modifier.height(16.dp))
                    ClassicalPlayPill(onClick = { onPlayTrackIndex(0) })
                    Spacer(Modifier.height(14.dp))
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            // Bold composer/work group heading above tracklist (1000149585)
            item(key = "rec_work_group_hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .classicalRowPress { onNavigate(ClassicalRoute.WorkDetail(recording.workId)) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${recording.composerShort}: ${recording.title}",
                        style = typo.subhead.copy(fontWeight = FontWeight.Bold),
                        color = colors.labelPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_small),
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (recording.tracks.isEmpty() && uiState.loadingRecordingIds.contains(recording.id)) {
                item(key = "rec_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = colors.accentPink,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Loading tracks…", style = typo.subhead, color = colors.labelSecondary)
                    }
                }
            }

            // Movement tracklist
            itemsIndexed(recording.tracks, key = { _, t -> t.id }) { idx, track ->
                val isActive = track.id == currentTrackId
                var showTrackMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .classicalRowPress { onPlayTrackIndex(idx) }
                        .padding(start = 16.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.width(19.dp), contentAlignment = Alignment.CenterStart) {
                        if (isActive) {
                            DancingEqualizerBars(isPlaying = isPlaying, tint = colors.accentPink)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = typo.callout,
                            color = if (isActive) colors.accentPink else colors.labelPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.artists,
                            style = typo.footnote,
                            color = colors.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatTimecode(track.durationMs),
                        style = typo.timecode,
                        color = colors.labelSecondary,
                    )
                    Box {
                        ClassicalPressIconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_more), contentDescription = "Track options", tint = colors.labelSecondary)
                        }
                        DropdownMenu(
                            expanded = showTrackMenu,
                            onDismissRequest = { showTrackMenu = false },
                            containerColor = colors.surfaceElevated,
                        ) {
                            val isFav = uiState.favoriteTrackIds.contains(track.id)
                            DropdownMenuItem(
                                text = { Text(if (isFav) "Undo Favorite" else "Favorite", style = typo.body, color = colors.labelPrimary) },
                                trailingIcon = { ClassicalMenuIcon(if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty, tint = if (isFav) colors.accentPink else colors.labelPrimary) },
                                onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                            )
                            DropdownMenuItem(
                                text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                                trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                                onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                            )
                        }
                    }
                }
                ClassicalDivider(startIndent = 35.dp)
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlist: ClassicalPlaylist,
    uiState: AppUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onShowEditorial: (String, String) -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val tracks = playlist.trackIds.mapNotNull { id -> uiState.allTracks.find { it.id == id } }
    var showTopMore by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "pl_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.85f),
                ) {
                    ClassicalArtwork(
                        palette = playlist.artwork,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(0.dp),
                        monogramSizeSp = 76,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.25f),
                                    0.45f to Color.Transparent,
                                    1.0f to colors.background,
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(playlist.title, style = typo.title2BoldSerif, color = colors.labelPrimary, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(2.dp))
                        Text(playlist.curator, style = typo.title3, color = colors.labelPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(playlist.updatedLabel, style = typo.caption2Bold, color = colors.labelSecondary)
                        Spacer(Modifier.height(14.dp))
                        ClassicalPlayPill(onClick = { onPlayTracks(tracks, 0) })
                    }
                }
            }

            item(key = "pl_notes") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .classicalRowPress { onShowEditorial(playlist.title, playlist.editorialNotes) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                ) {
                    Text(playlist.editorialNotes, style = typo.subhead, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("MORE", style = typo.caption2Bold, color = colors.labelPrimary, modifier = Modifier.align(Alignment.End))
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            itemsIndexed(tracks, key = { _, t -> "pl_${t.id}" }) { idx, track ->
                val isActive = track.id == currentTrackId
                var showTrackMenu by remember { mutableStateOf(false) }
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.WorkDetail(track.workId)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${track.composerShort}: ${track.workTitle}",
                            style = typo.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(16.dp))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(tracks, idx) }
                            .padding(start = ClassicalDimens.ScreenSideMargin, end = 4.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            ClassicalArtwork(track.artwork, modifier = Modifier.size(ClassicalDimens.TrackRowArtSize), shape = RoundedCornerShape(6.dp), monogramSizeSp = 15)
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .size(ClassicalDimens.TrackRowArtSize)
                                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    DancingEqualizerBars(isPlaying = isPlaying, tint = Color.White)
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = typo.subhead, color = if (isActive) colors.accentPink else colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(track.artists, style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(formatTimecode(track.durationMs), style = typo.timecode, color = colors.labelSecondary)
                        Box {
                            ClassicalPressIconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(48.dp)) {
                                Icon(painterResource(R.drawable.ic_more), contentDescription = "Track options", tint = colors.labelSecondary)
                            }
                            DropdownMenu(
                                expanded = showTrackMenu,
                                onDismissRequest = { showTrackMenu = false },
                                containerColor = colors.surfaceElevated,
                            ) {
                                val isFav = uiState.favoriteTrackIds.contains(track.id)
                                DropdownMenuItem(
                                    text = { Text(if (isFav) "Undo Favorite" else "Favorite", style = typo.body, color = colors.labelPrimary) },
                                    trailingIcon = { ClassicalMenuIcon(if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty, tint = if (isFav) colors.accentPink else colors.labelPrimary) },
                                    onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                                    onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Go to Recording", style = typo.body, color = colors.labelPrimary) },
                                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_recordings_small) },
                                    onClick = { showTrackMenu = false; onNavigate(ClassicalRoute.RecordingDetail(track.recordingId)) },
                                )
                            }
                        }
                    }
                    ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                }
            }
        }

        // Floating top bar (Back, Cast, More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            if (tracks.isNotEmpty()) {
                Box {
                    ClassicalPressIconButton(onClick = { showTopMore = true }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = Color.White)
                    }
                    DropdownMenu(
                        expanded = showTopMore,
                        onDismissRequest = { showTopMore = false },
                        containerColor = colors.surfaceElevated,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                            trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                            onClick = { showTopMore = false; tracks.firstOrNull()?.let(onPlayNext); onMessage("Queued next") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SeeAllRecordingsScreen(
    title: String,
    uiState: AppUiState,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val isPlaylists = title == "Updated Playlists"
    var filterQuery by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.labelPrimary)
            }
            Text(title, style = typo.title3, color = colors.labelPrimary)
        }
        ClassicalDivider(startIndent = 0.dp)

        // Search pill inside Updated Playlists (matching 1000149584)
        if (isPlaylists) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.groupedFill)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (filterQuery.isEmpty()) {
                        Text("Search in $title", style = typo.body, color = colors.labelSecondary, maxLines = 1)
                    }
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        singleLine = true,
                        textStyle = typo.body.copy(color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.systemBlue),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (filterQuery.isNotEmpty()) {
                    ClassicalPressIconButton(onClick = { filterQuery = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(painterResource(R.drawable.ic_clear), contentDescription = "Clear", tint = colors.labelSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (isPlaylists) {
            val q = filterQuery.trim().lowercase()
            val playlists = if (q.isBlank()) {
                uiState.allPlaylists
            } else {
                uiState.allPlaylists.filter {
                    it.title.lowercase().contains(q) || it.curator.lowercase().contains(q)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                items(playlists, key = { it.id }) { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.PlaylistDetail(pl.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(pl.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp), monogramSizeSp = 18)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pl.curator} · ${pl.updatedLabel}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 84.dp)
                }
            }
        } else {
            val list = if (title == "On This Device") uiState.localLibrary.recordings else uiState.allRecordings
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                items(list, key = { it.id }) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(rec.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp), monogramSizeSp = 18)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${rec.composerName} · ${rec.artists}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 84.dp)
                }
            }
        }
    }
}
