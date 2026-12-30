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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.data.AudioTrait
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.Composer
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import com.classical.clone.data.Work
import com.classical.clone.ui.components.AudioTraitsInlineRow
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalPlayPill
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.DancingEqualizerBars
import com.classical.clone.ui.components.formatTimecode
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.ui.res.painterResource
import com.classical.clone.R
import com.classical.clone.ui.components.ClassicalMenuIcon

@Composable
fun ComposerDetailScreen(
    composer: Composer,
    uiState: AppUiState,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayPlaylist: (ClassicalPlaylist) -> Unit,
    onShowEditorial: (String, String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val composerWorks = ClassicalDemoCatalog.works.filter { it.composerId == composer.id }
    val composerRecordings = uiState.allRecordings.filter { it.composerId == composer.id || it.composerName == composer.name }
    val featuredPl = composer.featuredPlaylistId?.let { id -> ClassicalDemoCatalog.playlists.find { it.id == id } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Exact 301dp portrait header (artistHeaderUberArtwork) with feathered scrim
            item(key = "comp_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ClassicalDimens.ComposerHeaderHeight + 70.dp),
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
                                    0.0f to Color.Black.copy(alpha = 0.25f),
                                    0.55f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.80f),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 18.dp),
                    ) {
                        Text(
                            text = composer.eraYears,
                            style = typo.caption2Bold,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = composer.name,
                            style = typo.largeTitleSerif,
                            color = Color.White,
                        )
                    }
                }
            }

            // Bio preview + MORE
            item(key = "comp_bio") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onShowEditorial(composer.name, composer.bio) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                ) {
                    Text(composer.bio, style = typo.subhead, color = colors.labelSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("MORE", style = typo.caption2Bold, color = colors.accentPink, modifier = Modifier.align(Alignment.End))
                }
            }

            // Editor's Choice (listItemPlayable: 102dp art + Play pill)
            if (featuredPl != null) {
                item(key = "comp_editors_choice") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .clickable { onNavigate(ClassicalRoute.PlaylistDetail(featuredPl.id)) }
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
                            .clickable { onNavigate(ClassicalRoute.WorkDetail(work.id)) }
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
                    ClassicalSectionHeading("Recordings", showChevron = false)
                }
                items(composerRecordings, key = { it.id }) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .clickable { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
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
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
            }
            IconButton(onClick = { onMessage("Shared ${composer.name}") }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = "Share", tint = Color.White, modifier = Modifier.size(22.dp))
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
    onMessage: (String) -> Unit,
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
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.accentPink)
            }
            IconButton(onClick = { onMessage("Shared ${work.title}") }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = "Share", tint = colors.accentPink, modifier = Modifier.size(22.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "work_hdr") {
                Column(modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin)) {
                    Row(
                        modifier = Modifier.clickable { onNavigate(ClassicalRoute.ComposerDetail(work.composerId)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(work.composerName, style = typo.title3, color = colors.accentPink)
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(work.title, style = typo.largeTitleSerif, color = colors.labelPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(work.catalogNumber, style = typo.title3, color = colors.labelSecondary)
                    Spacer(Modifier.height(14.dp))
                    Column(modifier = Modifier.clickable { onShowEditorial(work.title, work.editorialNotes) }) {
                        Text(
                            text = work.editorialNotes,
                            style = typo.subhead,
                            color = colors.labelSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("MORE", style = typo.caption2Bold, color = colors.accentPink, modifier = Modifier.align(Alignment.End))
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
                            .clickable { onNavigate(ClassicalRoute.RecordingDetail(editorsChoice.id)) }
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
                        .clickable { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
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
    onOpenCast: () -> Unit,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.accentPink)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_cast), contentDescription = "Cast", tint = colors.accentPink, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onToggleLibrary, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(if (inLibrary) R.drawable.ic_added_to_library else R.drawable.ic_add),
                    contentDescription = if (inLibrary) "Remove from library" else "Add to library",
                    tint = colors.accentPink,
                )
            }
            Box {
                IconButton(onClick = { showTopMore = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = colors.accentPink)
                }
                DropdownMenu(
                    expanded = showTopMore,
                    onDismissRequest = { showTopMore = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text(if (inLibrary) "Remove from Library" else "Add to Library", style = typo.body, color = colors.labelPrimary) },
                        leadingIcon = { ClassicalMenuIcon(if (inLibrary) R.drawable.ic_menu_checkmark else R.drawable.ic_add) },
                        onClick = { showTopMore = false; onToggleLibrary() },
                    )
                    if (recording.booklet != null) {
                        DropdownMenuItem(
                            text = { Text("View Album Booklet", style = typo.body, color = colors.labelPrimary) },
                            leadingIcon = { ClassicalMenuIcon(R.drawable.ic_booklet_menu) },
                            onClick = { showTopMore = false; onOpenBooklet() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Go to Composer", style = typo.body, color = colors.labelPrimary) },
                        leadingIcon = { ClassicalMenuIcon(R.drawable.ic_composers_small) },
                        onClick = { showTopMore = false; onNavigate(ClassicalRoute.ComposerDetail(recording.composerId)) },
                    )
                    DropdownMenuItem(
                        text = { Text("Share", style = typo.body, color = colors.labelPrimary) },
                        leadingIcon = { ClassicalMenuIcon(R.drawable.ic_share) },
                        onClick = { showTopMore = false; onMessage("Shared ${recording.title}") },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Exact centered 375dp headerRecording (167dp square art + 15dp elevation)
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
                        modifier = Modifier.clickable { onNavigate(ClassicalRoute.ComposerDetail(recording.composerId)) },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = recording.title,
                        style = typo.title3Bold,
                        color = colors.labelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = recording.artists,
                        style = typo.title3,
                        color = colors.accentPink,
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

            // Movement tracklist (75.4dp base row, x = 35dp start, tabular duration, 48dp overflow)
            itemsIndexed(recording.tracks, key = { _, t -> t.id }) { idx, track ->
                val isActive = track.id == currentTrackId
                var showTrackMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTrackIndex(idx) }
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
                        IconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(48.dp)) {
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
                                leadingIcon = { ClassicalMenuIcon(if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty, tint = if (isFav) colors.accentPink else colors.labelPrimary) },
                                onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                            )
                            DropdownMenuItem(
                                text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                                leadingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                                onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                            )
                            DropdownMenuItem(
                                text = { Text("Add to a Playlist…", style = typo.body, color = colors.labelPrimary) },
                                leadingIcon = { ClassicalMenuIcon(R.drawable.ic_add_playlist) },
                                onClick = { showTrackMenu = false; onMessage("Added to Classical Favorites") },
                            )
                            DropdownMenuItem(
                                text = { Text("Share", style = typo.body, color = colors.labelPrimary) },
                                leadingIcon = { ClassicalMenuIcon(R.drawable.ic_share) },
                                onClick = { showTrackMenu = false; onMessage("Shared ${track.title}") },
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
    onOpenCast: () -> Unit,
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
            // Exact 3:4 full-bleed headerUberArtwork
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
                        Text(playlist.title, style = typo.title2Bold, color = colors.labelPrimary, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(2.dp))
                        Text(playlist.curator, style = typo.title3, color = colors.accentPink)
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
                        .clickable { onShowEditorial(playlist.title, playlist.editorialNotes) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                ) {
                    Text(playlist.editorialNotes, style = typo.subhead, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("MORE", style = typo.caption2Bold, color = colors.accentPink, modifier = Modifier.align(Alignment.End))
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            itemsIndexed(tracks, key = { _, t -> "pl_${t.id}" }) { idx, track ->
                val isActive = track.id == currentTrackId
                var showTrackMenu by remember { mutableStateOf(false) }
                Column {
                    // Exact listItemSubheading (42.3dp) work grouping
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clickable { onNavigate(ClassicalRoute.WorkDetail(track.workId)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${track.composerShort}: ${track.workTitle}",
                            style = typo.footnote,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(16.dp))
                    }
                    // Track row with 48dp thumb + duration + overflow menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayTracks(tracks, idx) }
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
                            IconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(48.dp)) {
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
                                    leadingIcon = { ClassicalMenuIcon(if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty, tint = if (isFav) colors.accentPink else colors.labelPrimary) },
                                    onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                                    leadingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                                    onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Go to Recording", style = typo.body, color = colors.labelPrimary) },
                                    leadingIcon = { ClassicalMenuIcon(R.drawable.ic_recordings_small) },
                                    onClick = { showTrackMenu = false; onNavigate(ClassicalRoute.RecordingDetail(track.recordingId)) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share", style = typo.body, color = colors.labelPrimary) },
                                    leadingIcon = { ClassicalMenuIcon(R.drawable.ic_share) },
                                    onClick = { showTrackMenu = false; onMessage("Shared ${track.title}") },
                                )
                            }
                        }
                    }
                    ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                }
            }
        }

        // Floating top bar (Back, Cast, Add, More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_cast), contentDescription = "Cast", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Box {
                IconButton(onClick = { showTopMore = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = Color.White)
                }
                DropdownMenu(
                    expanded = showTopMore,
                    onDismissRequest = { showTopMore = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(text = { Text("Add", style = typo.body, color = colors.labelPrimary) }, leadingIcon = { ClassicalMenuIcon(R.drawable.ic_add) }, onClick = { showTopMore = false; onMessage("Playlist added to Library") })
                    DropdownMenuItem(text = { Text("Favorite", style = typo.body, color = colors.labelPrimary) }, leadingIcon = { ClassicalMenuIcon(R.drawable.ic_favorite_empty) }, onClick = { showTopMore = false; onMessage("Playlist favorited") })
                    DropdownMenuItem(text = { Text("Share", style = typo.body, color = colors.labelPrimary) }, leadingIcon = { ClassicalMenuIcon(R.drawable.ic_share) }, onClick = { showTopMore = false; onMessage("Shared ${playlist.title}") })
                    DropdownMenuItem(text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) }, leadingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) }, onClick = { showTopMore = false; tracks.firstOrNull()?.let(onPlayNext); onMessage("Queued next") })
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
    val list = if (title == "On This Device") uiState.localLibrary.recordings else uiState.allRecordings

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
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.accentPink)
            }
            Text(title, style = typo.headlineBold, color = colors.labelPrimary)
        }
        ClassicalDivider(startIndent = 0.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            items(list, key = { it.id }) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .clickable { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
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
