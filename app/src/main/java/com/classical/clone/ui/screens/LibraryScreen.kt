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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import androidx.compose.ui.graphics.Color
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.LibraryCategory
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.LibraryFilter
import com.classical.clone.data.LibrarySort
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalCollapsingTopBar
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.classicalPressScale
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.classicalRowPress
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.components.ClassicalSurfaceCard
import com.classical.clone.ui.components.segmentedGroupShape
import com.classical.clone.ui.theme.LocalClassicalStyleTokens

private fun iconResForCategory(category: LibraryCategory): Int = when (category) {
    LibraryCategory.ALBUMS -> R.drawable.ic_albums_small
    LibraryCategory.PLAYLISTS -> R.drawable.ic_playlists_small
    LibraryCategory.TRACKS -> R.drawable.ic_tracks_small
    LibraryCategory.ARTISTS -> R.drawable.ic_artists_small
    LibraryCategory.RECORDINGS -> R.drawable.ic_recordings_small
    LibraryCategory.WORKS -> R.drawable.ic_works_small
    LibraryCategory.COMPOSERS -> R.drawable.ic_composers_small
}

@Composable
fun LibraryScreen(
    uiState: AppUiState,
    onNavigate: (ClassicalRoute) -> Unit,
    onRequestLocalScan: () -> Unit,
    onPlayTracks: (List<com.classical.clone.data.MovementTrack>, Int) -> Unit = { _, _ -> },
    onAddToPlaylist: (MovementTrack) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        ClassicalCollapsingTopBar(
            title = "Library",
            collapseFraction = collapseFraction,
            onOpenSettings = { onNavigate(ClassicalRoute.Settings) },
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "lib_title") {
                Text(
                    text = "Library",
                    style = typo.largeTitleSerif,
                    color = colors.labelPrimary,
                    modifier = Modifier
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 2.dp)
                        .graphicsLayer { alpha = (1f - collapseFraction).coerceIn(0f, 1f) },
                )
            }

            // Local audio permission / rescan pill
            item(key = "lib_local_banner") {
                ClassicalSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp),
                    onClick = onRequestLocalScan,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.localLibrary.tracks.isNotEmpty()) {
                                    "${uiState.localLibrary.tracks.size} Local Audio Tracks"
                                } else {
                                    "Scan Device Audio Library"
                                },
                                style = typo.subhead,
                                color = colors.labelPrimary,
                            )
                            Text(
                                text = if (uiState.hasAudioPermission) "Tap to rescan MediaStore" else "Grant audio permission to load local files",
                                style = typo.footnote,
                                color = colors.labelSecondary,
                            )
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                }
            }

            // Library category rows — adapts surface grouping per 3-style visual grammar
            item(key = "lib_categories_group") {
                val styleTokens = LocalClassicalStyleTokens.current
                val categories = remember { listOf(LibraryCategory.ALBUMS, LibraryCategory.PLAYLISTS, LibraryCategory.TRACKS, LibraryCategory.ARTISTS) }
                when (styleTokens.designStyle) {
                    AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            categories.forEach { category ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(styleTokens.libraryRowHeight)
                                        .classicalRowPress { onNavigate(ClassicalRoute.LibraryCategoryList(category)) }
                                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(iconResForCategory(category)),
                                        contentDescription = null,
                                        tint = colors.accentPink,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(21.dp)) // 16 + 24 + 21 = 61dp exact
                                    Text(
                                        text = category.title,
                                        style = typo.title3,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_small),
                                        contentDescription = null,
                                        tint = colors.labelTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                ClassicalDivider(startIndent = 61.dp)
                            }
                        }
                    }
                    AppDesignStyle.APPLE_MUSIC -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(styleTokens.settingsCardColor),
                        ) {
                            categories.forEachIndexed { idx, category ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(styleTokens.libraryRowHeight)
                                        .classicalRowPress { onNavigate(ClassicalRoute.LibraryCategoryList(category)) }
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(iconResForCategory(category)),
                                        contentDescription = null,
                                        tint = colors.accentPink,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = category.title,
                                        style = typo.title3,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_small),
                                        contentDescription = null,
                                        tint = colors.labelTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (idx < categories.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 54.dp),
                                        thickness = 0.5.dp,
                                        color = styleTokens.settingsDividerColor,
                                    )
                                }
                            }
                        }
                    }
                    AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
                        val m3Scheme = MaterialTheme.colorScheme
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 4.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = styleTokens.settingsCardColor),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            categories.forEachIndexed { idx, category ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(styleTokens.libraryRowHeight)
                                        .classicalRowPress { onNavigate(ClassicalRoute.LibraryCategoryList(category)) }
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(m3Scheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(iconResForCategory(category)),
                                            contentDescription = null,
                                            tint = m3Scheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        text = category.title,
                                        style = typo.title3,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        painter = painterResource(R.drawable.ic_chevron_small),
                                        contentDescription = null,
                                        tint = colors.labelTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                if (idx < categories.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = styleTokens.settingsDividerColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }


            // Most Played smart shelf (Wave 3A)
            if (uiState.mostPlayedTracks.isNotEmpty()) {
                item(key = "lib_most_played_hdr") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(title = "Most played", showChevron = false)
                }
                items(uiState.mostPlayedTracks.take(8), key = { "mp_${it.track.id}" }) { item ->
                    val allMp = uiState.mostPlayedTracks.map { it.track }
                    val idx = allMp.indexOfFirst { it.id == item.track.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(allMp, idx) }
                            .padding(start = ClassicalDimens.ScreenSideMargin, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(item.track.artwork, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 14)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.track.title, style = typo.body, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val plays = if (item.playCount == 1) "1 play" else "${item.playCount} plays"
                            Text("${item.track.artists} · $plays", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onAddToPlaylist(item.track) }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = colors.labelSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    ClassicalDivider(startIndent = 74.dp)
                }
            }

            // Offline Downloaded Tracks
            if (uiState.downloadedTracks.isNotEmpty()) {
                item(key = "lib_downloads_hdr") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(title = "Downloaded (${uiState.downloadedTracks.size})", showChevron = true, onClick = { onNavigate(ClassicalRoute.DownloadsManager) })
                }
                items(uiState.downloadedTracks.take(10), key = { "dl_${it.id}" }) { trk ->
                    val idx = uiState.downloadedTracks.indexOfFirst { it.id == trk.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(uiState.downloadedTracks, idx) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(trk.artwork, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 15)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(trk.title, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${trk.artists} · ${trk.recordLabel}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            // Favorited Tracks
            if (uiState.favoriteTracks.isNotEmpty()) {
                item(key = "lib_favs_hdr") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(title = "Favorites (${uiState.favoriteTracks.size})", showChevron = false)
                }
                items(uiState.favoriteTracks.take(10), key = { "fav_${it.id}" }) { trk ->
                    val idx = uiState.favoriteTracks.indexOfFirst { it.id == trk.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(uiState.favoriteTracks, idx) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(trk.artwork, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 15)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(trk.title, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(trk.artists, style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            // Followed Artists
            if (uiState.followedArtists.isNotEmpty()) {
                item(key = "lib_artists_hdr") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(title = "Followed Artists", showChevron = false)
                }
                items(uiState.followedArtists, key = { "fol_${it.id}" }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onNavigate(ClassicalRoute.ComposerDetail(artist.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(artist.artwork, modifier = Modifier.size(48.dp), shape = CircleShape, monogramSizeSp = 16)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(artist.name, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(artist.eraYears.ifBlank { "Artist" }, style = typo.footnote, color = colors.labelSecondary, maxLines = 1)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            // Saved Albums
            if (uiState.savedAlbums.isNotEmpty()) {
                item(key = "lib_saved_albums_hdr") {
                    Spacer(Modifier.height(18.dp))
                    ClassicalSectionHeading(title = "Saved Albums", showChevron = false)
                }
                items(uiState.savedAlbums, key = { "salb_${it.id}" }) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(rec.artwork, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 15)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${rec.artists} · ${rec.year}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            // Recently Added 2-column Grid
            item(key = "lib_recently_added_hdr") {
                Spacer(Modifier.height(20.dp))
                ClassicalSectionHeading(title = "Recently Added", showChevron = false)
            }

            val savedRecordings = uiState.allRecordings.filter {
                it.isLocal || uiState.libraryRecordingIds.contains(it.id)
            }
            val rows = savedRecordings.chunked(2)
            items(rows, key = { it.first().id }) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { rec ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .classicalPressScale(ClassicalMotion.PressScaleCard) { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) },
                        ) {
                            ClassicalArtwork(
                                palette = rec.artwork,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                shape = RoundedCornerShape(ClassicalDimens.CornerRadiusL),
                                monogramSizeSp = 36,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(rec.title, style = typo.subhead, color = colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(rec.artists, style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun LibrarySubListScreen(
    category: LibraryCategory,
    uiState: AppUiState,
    onBack: () -> Unit,
    onSetFilter: (LibraryFilter) -> Unit,
    onSetSort: (LibrarySort) -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onBrowseCatalog: () -> Unit,
    onCreateUserPlaylist: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }

    val baseRecordings = uiState.allRecordings.filter {
        it.isLocal || uiState.libraryRecordingIds.contains(it.id)
    }.let { list ->
        val filtered = if (uiState.libraryFilter == LibraryFilter.FAVORITED) {
            list.filter { rec -> rec.tracks.any { uiState.favoriteTrackIds.contains(it.id) } }
        } else {
            list
        }
        when (uiState.librarySort) {
            LibrarySort.TITLE -> filtered.sortedBy { it.title }
            LibrarySort.RELEASE_DATE -> filtered.sortedByDescending { it.year }
            LibrarySort.RECENTLY_ADDED -> filtered
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Exact Library sub-screen top bar (1000149582): Black Back, Title, Cast, Filters, Sort by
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
            Text(
                text = category.title,
                style = typo.title3,
                color = colors.labelPrimary,
                modifier = Modifier.weight(1f),
            )
            Box {
                ClassicalPressIconButton(onClick = { showFilterMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_filter), contentDescription = "Filters", tint = colors.labelPrimary)
                }
                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    LibraryFilter.entries.forEach { f ->
                        val label = if (f == LibraryFilter.ALL) "All ${category.title}" else f.label
                        DropdownMenuItem(
                            text = { Text(label, style = typo.body, color = colors.labelPrimary) },
                            trailingIcon = if (uiState.libraryFilter == f) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue) }
                            } else null,
                            onClick = {
                                onSetFilter(f)
                                showFilterMenu = false
                            },
                        )
                    }
                }
            }
            Box {
                ClassicalPressIconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_sort), contentDescription = "Sort by", tint = colors.labelPrimary)
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    LibrarySort.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label, style = typo.body, color = colors.labelPrimary) },
                            trailingIcon = if (uiState.librarySort == s) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue) }
                            } else null,
                            onClick = {
                                onSetSort(s)
                                showSortMenu = false
                            },
                        )
                    }
                }
            }
        }
        ClassicalDivider(startIndent = 0.dp)

        if (baseRecordings.isEmpty() && category != LibraryCategory.PLAYLISTS) {
            // Exact emptyScreen spec from 1000149582 (100dp icon, New York Serif title, full-pill light-gray Browse the Catalog button)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(iconResForCategory(category)),
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(86.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("No ${category.title}", style = typo.title2BoldSerif, color = colors.labelPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${category.title} you add will appear here.",
                        style = typo.subhead,
                        color = colors.labelSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(colors.groupedFill)
                            .classicalRowPress(onClick = onBrowseCatalog)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Browse the Catalog", style = typo.headline, color = colors.labelPrimary)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                when (category) {
                    LibraryCategory.COMPOSERS -> {
                        items(uiState.allComposers, key = { it.id }) { comp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp)
                                    .classicalRowPress { onNavigate(ClassicalRoute.ComposerDetail(comp.id)) }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClassicalArtwork(comp.artwork, modifier = Modifier.size(56.dp), shape = CircleShape, monogramSizeSp = 18, isPerson = true)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(comp.name, style = typo.headline, color = colors.labelPrimary, maxLines = 1)
                                    Text(comp.role, style = typo.footnote, color = colors.labelSecondary, maxLines = 1)
                                }
                                Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                            }
                            ClassicalDivider(startIndent = 82.dp)
                        }
                    }
                    LibraryCategory.WORKS -> {
                        items(emptyList<com.classical.clone.data.Work>(), key = { it.id }) { work ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .classicalRowPress { onNavigate(ClassicalRoute.WorkDetail(work.id)) }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                            ) {
                                Text(work.composerShort, style = typo.caption2Bold, color = colors.labelSecondary)
                                Text(work.title, style = typo.headline, color = colors.labelPrimary)
                                Text(work.catalogNumber, style = typo.footnote, color = colors.labelSecondary)
                            }
                            ClassicalDivider()
                        }
                    }
                    LibraryCategory.PLAYLISTS -> {
                        item(key = "new_user_playlist_btn") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .classicalRowPress { showNewPlaylistDialog = true }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceElevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text("New playlist", style = typo.headline, color = colors.accentPink)
                            }
                            ClassicalDivider(startIndent = 76.dp)
                        }
                        if (uiState.userPlaylists.isNotEmpty()) {
                            item(key = "your_playlists_hdr") {
                                Spacer(Modifier.height(10.dp))
                                ClassicalSectionHeading(title = "Your playlists", showChevron = false)
                            }
                            items(uiState.userPlaylists, key = { it.id }) { upl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(76.dp)
                                        .classicalRowPress { onNavigate(ClassicalRoute.UserPlaylistDetail(upl.id)) }
                                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PlaylistMosaicArtwork(playlist = upl, modifier = Modifier.size(54.dp), shape = RoundedCornerShape(8.dp), monogramSizeSp = 18)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(upl.name, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val cnt = if (upl.tracks.size == 1) "1 song" else "${upl.tracks.size} songs"
                                        Text(cnt, style = typo.footnote, color = colors.labelSecondary)
                                    }
                                    Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                                }
                                ClassicalDivider(startIndent = 82.dp)
                            }
                            item(key = "editorial_playlists_hdr") {
                                Spacer(Modifier.height(14.dp))
                                ClassicalSectionHeading(title = "Featured playlists", showChevron = false)
                            }
                        }
                        items(uiState.allPlaylists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp)
                                    .classicalRowPress { onNavigate(ClassicalRoute.PlaylistDetail(pl.id)) }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClassicalArtwork(pl.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp), monogramSizeSp = 18)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1)
                                    Text(pl.curator, style = typo.footnote, color = colors.labelSecondary, maxLines = 1)
                                }
                                Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                            }
                            ClassicalDivider(startIndent = 82.dp)
                        }
                    }
                    else -> {
                        items(baseRecordings, key = { it.id }) { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp)
                                    .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClassicalArtwork(rec.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(8.dp), monogramSizeSp = 18)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${rec.artists} · ${rec.year}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                            }
                            ClassicalDivider(startIndent = 82.dp)
                        }
                    }
                }
            }
        }
    }

    if (showNewPlaylistDialog) {
        CreateOrRenamePlaylistDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onDismiss = { showNewPlaylistDialog = false },
            onConfirm = { name ->
                onCreateUserPlaylist(name)
                showNewPlaylistDialog = false
            },
        )
    }
}
