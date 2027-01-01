package com.classical.clone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.SearchScope
import com.classical.clone.data.BrowseCategory
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.Composer
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalCollapsingTopBar
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalMenuIcon
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.classicalRowPress
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography

@Composable
fun SearchScreen(
    uiState: AppUiState,
    onQueryChange: (String) -> Unit,
    onScopeChange: (SearchScope) -> Unit = {},
    onSetActive: (Boolean) -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onOpenArtistByName: (String, String?) -> Unit = { _, _ -> },
    onPlayTrack: (MovementTrack) -> Unit,
    onPlayNext: (MovementTrack) -> Unit = {},
    onToggleFavoriteTrack: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val listState = rememberLazyListState()
    val isCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70
        }
    }

    val isAppleMusic = uiState.searchScope == SearchScope.APPLE_MUSIC
    val query = uiState.searchQuery.trim()
    val showResults = uiState.isSearchActive || query.isNotBlank()

    // Local library filtered matches (for "Your Library" tab)
    val localTracks = remember(query, uiState.localLibrary.tracks, uiState.recentTracks) {
        if (query.isBlank()) emptyList()
        else (uiState.localLibrary.tracks + uiState.recentTracks)
            .distinctBy { it.id }
            .filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.artists.contains(query, ignoreCase = true) ||
                    it.workTitle.contains(query, ignoreCase = true)
            }
            .take(15)
    }
    val localAlbums = remember(query, uiState.localLibrary.recordings) {
        if (query.isBlank()) emptyList()
        else uiState.localLibrary.recordings.filter {
            it.title.contains(query, ignoreCase = true) || it.artists.contains(query, ignoreCase = true)
        }.take(6)
    }
    val localArtists = remember(query, uiState.localLibrary.composers) {
        if (query.isBlank()) emptyList()
        else uiState.localLibrary.composers.filter {
            it.name.contains(query, ignoreCase = true)
        }.take(4)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        if (!showResults) {
            ClassicalCollapsingTopBar(
                title = "Search",
                collapseFraction = if (isCollapsed) 1f else 0f,
                onOpenSettings = { onNavigate(ClassicalRoute.Settings) },
            )
        } else {
            Spacer(Modifier.height(10.dp))
        }

        // Apple Music rounded search pill (← back arrow when active, search icon when idle, ✕ clear)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surfaceElevated)
                    .clickable { if (!uiState.isSearchActive) onSetActive(true) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showResults) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Close search",
                        tint = colors.labelPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onSetActive(false) },
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_tab_search),
                        contentDescription = null,
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Artists, Songs, Albums, and More",
                            style = typo.callout,
                            color = colors.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = typo.callout.copy(color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.accentPink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (uiState.searchQuery.isNotEmpty()) {
                    Icon(
                        painter = painterResource(R.drawable.ic_clear),
                        contentDescription = "Clear",
                        tint = colors.labelSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onQueryChange("") },
                    )
                }
            }
        }

        // Apple Music | Your Library segmented tab bar (1000150669.png)
        if (showResults) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 2.dp),
            ) {
                SearchScope.entries.forEach { scope ->
                    val selected = uiState.searchScope == scope
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onScopeChange(scope) }
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = scope.label,
                            style = typo.subhead.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) colors.accentPink else colors.labelSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 96.dp else 0.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (selected) colors.accentPink else Color.Transparent),
                        )
                    }
                }
            }
            ClassicalDivider(startIndent = 0.dp)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 176.dp),
        ) {
            if (!showResults) {
                // Idle state: Browse Categories 2-column grid
                item(key = "search_title_large") {
                    Text(
                        text = "Search",
                        style = typo.largeTitleSerif,
                        color = colors.labelPrimary,
                        modifier = Modifier.padding(
                            horizontal = ClassicalDimens.ScreenSideMargin,
                            vertical = 6.dp,
                        ),
                    )
                }
                if (uiState.searchHistory.isNotEmpty()) {
                    item(key = "recent_hdr") {
                        ClassicalSectionHeading("Recent Searches", showChevron = false)
                    }
                    items(uiState.searchHistory.take(5), key = { "hist_$it" }) { hist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress { onQueryChange(hist) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_search),
                                contentDescription = null,
                                tint = colors.labelSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(hist, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ClassicalDivider(startIndent = 44.dp)
                    }
                }
                item(key = "browse_hdr") {
                    Spacer(Modifier.height(10.dp))
                    ClassicalSectionHeading("Browse Categories", showChevron = false)
                }
                val rows = ClassicalDemoCatalog.browseCategories.chunked(2)
                items(rows, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { cat ->
                            BrowseCategoryCard(
                                category = cat,
                                onClick = { onQueryChange(cat.title) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else if (query.length < 2) {
                // Active search bar with empty/short query: show recent searches
                if (uiState.searchHistory.isNotEmpty()) {
                    item(key = "active_recent_hdr") {
                        Spacer(Modifier.height(8.dp))
                        ClassicalSectionHeading("Recent Searches", showChevron = false)
                    }
                    items(uiState.searchHistory.take(8), key = { "act_hist_$it" }) { hist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress { onQueryChange(hist) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_search),
                                contentDescription = null,
                                tint = colors.labelSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(hist, style = typo.callout, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ClassicalDivider(startIndent = 44.dp)
                    }
                }
            } else if (isAppleMusic) {
                // Apple Music Search Tab (1000150669.png): Suggestions -> Artists -> Albums -> Songs
                if (uiState.searchSuggestions.isNotEmpty()) {
                    items(uiState.searchSuggestions, key = { "sug_$it" }) { suggestion ->
                        SearchSuggestionRow(
                            query = query,
                            suggestion = suggestion,
                            onClick = { onQueryChange(suggestion) },
                        )
                        ClassicalDivider(startIndent = 50.dp)
                    }
                }

                if (uiState.isSearchingOnline &&
                    uiState.onlineSearchArtists.isEmpty() &&
                    uiState.onlineSearchAlbums.isEmpty() &&
                    uiState.onlineSearchResults.isEmpty()
                ) {
                    item(key = "searching_spinner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.accentPink,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Searching Apple Music…", style = typo.subhead, color = colors.labelSecondary)
                        }
                    }
                }

                // Top Artist hits (circular avatar + "Artist")
                if (uiState.onlineSearchArtists.isNotEmpty()) {
                    items(uiState.onlineSearchArtists.take(3), key = { "art_${it.id}" }) { artist ->
                        AppleSearchArtistRow(
                            artist = artist,
                            onClick = { onNavigate(ClassicalRoute.ComposerDetail(artist.id)) },
                        )
                        ClassicalDivider(startIndent = 80.dp)
                    }
                }

                // Interleaved top songs & albums just like Apple Music search
                val topSongs = uiState.onlineSearchResults.take(4)
                items(topSongs, key = { "top_song_${it.id}" }) { track ->
                    AppleSearchSongRow(
                        track = track,
                        isFavorite = uiState.favoriteTrackIds.contains(track.id),
                        onClick = { onPlayTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onToggleFavorite = { onToggleFavoriteTrack(track.id) },
                        onGoToArtist = { onOpenArtistByName(track.artists, track.artwork.uri) },
                    )
                    ClassicalDivider(startIndent = 80.dp)
                }

                if (uiState.onlineSearchAlbums.isNotEmpty()) {
                    items(uiState.onlineSearchAlbums.take(4), key = { "alb_${it.id}" }) { album ->
                        AppleSearchAlbumRow(
                            album = album,
                            onClick = { onNavigate(ClassicalRoute.RecordingDetail(album.id)) },
                        )
                        ClassicalDivider(startIndent = 80.dp)
                    }
                }

                val moreSongs = uiState.onlineSearchResults.drop(4)
                items(moreSongs, key = { "more_song_${it.id}" }) { track ->
                    AppleSearchSongRow(
                        track = track,
                        isFavorite = uiState.favoriteTrackIds.contains(track.id),
                        onClick = { onPlayTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onToggleFavorite = { onToggleFavoriteTrack(track.id) },
                        onGoToArtist = { onOpenArtistByName(track.artists, track.artwork.uri) },
                    )
                    ClassicalDivider(startIndent = 80.dp)
                }

                if (!uiState.isSearchingOnline &&
                    uiState.onlineSearchArtists.isEmpty() &&
                    uiState.onlineSearchAlbums.isEmpty() &&
                    uiState.onlineSearchResults.isEmpty()
                ) {
                    item(key = "no_results_am") {
                        Text(
                            text = "No results for \"$query\"",
                            style = typo.callout,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 28.dp),
                        )
                    }
                }
            } else {
                // Your Library Tab
                if (localArtists.isNotEmpty()) {
                    items(localArtists, key = { "loc_art_${it.id}" }) { artist ->
                        AppleSearchArtistRow(
                            artist = artist,
                            onClick = { onNavigate(ClassicalRoute.ComposerDetail(artist.id)) },
                        )
                        ClassicalDivider(startIndent = 80.dp)
                    }
                }
                if (localAlbums.isNotEmpty()) {
                    items(localAlbums, key = { "loc_alb_${it.id}" }) { album ->
                        AppleSearchAlbumRow(
                            album = album,
                            onClick = { onNavigate(ClassicalRoute.RecordingDetail(album.id)) },
                        )
                        ClassicalDivider(startIndent = 80.dp)
                    }
                }
                if (localTracks.isNotEmpty()) {
                    items(localTracks, key = { "loc_trk_${it.id}" }) { track ->
                        AppleSearchSongRow(
                            track = track,
                            isFavorite = uiState.favoriteTrackIds.contains(track.id),
                            onClick = { onPlayTrack(track) },
                            onPlayNext = { onPlayNext(track) },
                            onToggleFavorite = { onToggleFavoriteTrack(track.id) },
                            onGoToArtist = { onOpenArtistByName(track.artists, track.artwork.uri) },
                        )
                        ClassicalDivider(startIndent = 80.dp)
                    }
                }
                if (localArtists.isEmpty() && localAlbums.isEmpty() && localTracks.isEmpty()) {
                    item(key = "no_results_lib") {
                        Text(
                            text = "No matches in Your Library for \"$query\"",
                            style = typo.callout,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    query: String,
    suggestion: String,
    onClick: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styled = remember(query, suggestion) {
        buildAnnotatedString {
            val idx = suggestion.indexOf(query, ignoreCase = true)
            if (idx >= 0) {
                if (idx > 0) {
                    withStyle(SpanStyle(color = colors.labelSecondary)) {
                        append(suggestion.substring(0, idx))
                    }
                }
                withStyle(SpanStyle(color = colors.labelPrimary, fontWeight = FontWeight.SemiBold)) {
                    append(suggestion.substring(idx, idx + query.length))
                }
                if (idx + query.length < suggestion.length) {
                    withStyle(SpanStyle(color = colors.labelSecondary)) {
                        append(suggestion.substring(idx + query.length))
                    }
                }
            } else {
                withStyle(SpanStyle(color = colors.labelPrimary)) {
                    append(suggestion)
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .classicalRowPress { onClick() }
            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_search),
            contentDescription = null,
            tint = colors.labelPrimary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = styled,
            style = typo.callout,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AppleSearchArtistRow(
    artist: Composer,
    onClick: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .classicalRowPress { onClick() }
            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClassicalArtwork(
            palette = artist.artwork,
            modifier = Modifier.size(52.dp),
            shape = CircleShape,
            monogramSizeSp = 17,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = typo.headline,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Artist",
                style = typo.footnote,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_small),
            contentDescription = null,
            tint = colors.labelTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AppleSearchAlbumRow(
    album: Recording,
    onClick: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .classicalRowPress { onClick() }
            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClassicalArtwork(
            palette = album.artwork,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(7.dp),
            monogramSizeSp = 16,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = typo.headline,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Album · ${album.artists}",
                style = typo.footnote,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_small),
            contentDescription = null,
            tint = colors.labelTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AppleSearchSongRow(
    track: MovementTrack,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGoToArtist: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .classicalRowPress { onClick() }
            .padding(start = ClassicalDimens.ScreenSideMargin, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClassicalArtwork(
            palette = track.artwork,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(7.dp),
            monogramSizeSp = 16,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = typo.headline,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Song · ${track.artists}",
                style = typo.footnote,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            ClassicalPressIconButton(onClick = { showMenu = true }, modifier = Modifier.size(44.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = "More options",
                    tint = colors.labelSecondary,
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = colors.surfaceElevated,
            ) {
                DropdownMenuItem(
                    text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                    onClick = { showMenu = false; onPlayNext() },
                )
                DropdownMenuItem(
                    text = { Text("Go to Artist", style = typo.body, color = colors.labelPrimary) },
                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_composers_small) },
                    onClick = { showMenu = false; onGoToArtist() },
                )
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Undo Favorite" else "Favorite", style = typo.body, color = colors.labelPrimary) },
                    trailingIcon = {
                        ClassicalMenuIcon(
                            if (isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
                            tint = if (isFavorite) colors.accentPink else colors.labelPrimary,
                        )
                    },
                    onClick = { showMenu = false; onToggleFavorite() },
                )
            }
        }
    }
}

@Composable
private fun BrowseCategoryCard(
    category: BrowseCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typo = LocalClassicalTypography.current
    Box(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(category.palette.primary, category.palette.secondary),
                ),
            )
            .classicalRowPress(targetScale = 0.97f, onClick = onClick)
            .padding(14.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = category.palette.accent.copy(alpha = 0.16f),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.88f, size.height * 0.25f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        Text(
            text = category.title,
            style = typo.headline,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

@Composable
fun BrowseCategoryListScreen(
    categoryId: String,
    title: String,
    uiState: AppUiState,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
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
            Spacer(Modifier.width(8.dp))
            Text(title, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            items(uiState.allRecordings, key = { it.id }) { rec ->
                AppleSearchAlbumRow(
                    album = rec,
                    onClick = { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) },
                )
                ClassicalDivider(startIndent = 80.dp)
            }
        }
    }
}
