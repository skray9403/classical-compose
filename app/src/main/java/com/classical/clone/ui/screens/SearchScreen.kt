package com.classical.clone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.SearchResultFilter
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
import com.classical.clone.ui.theme.LocalClassicalStyleTokens
import com.classical.clone.ui.theme.LocalClassicalTypography
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import com.classical.clone.ui.components.ClassicalSurfaceCard

@Composable
fun SearchScreen(
    uiState: AppUiState,
    onQueryChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit = {},
    onScopeChange: (SearchScope) -> Unit = {},
    onFilterChange: (SearchResultFilter) -> Unit = {},
    onSetActive: (Boolean) -> Unit,
    onRemoveHistoryItem: (String) -> Unit = {},
    onClearHistoryWithUndo: () -> List<String> = { emptyList() },
    onRestoreHistory: (List<String>) -> Unit = {},
    onRetrySearch: () -> Unit = {},
    onNavigate: (ClassicalRoute) -> Unit,
    onOpenArtistByName: (String, String?) -> Unit = { _, _ -> },
    onPlayTrack: (MovementTrack) -> Unit,
    onPlayNext: (MovementTrack) -> Unit = {},
    onAddToPlaylist: (MovementTrack) -> Unit = {},
    onStartTrackRadio: (MovementTrack) -> Unit = {},
    onStartArtistRadio: (String) -> Unit = {},
    onToggleFavoriteTrack: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val styleTokens = LocalClassicalStyleTokens.current
    val typo = LocalClassicalTypography.current
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70
        }
    }

    // Dismiss IME when user scrolls search results
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                keyboardController?.hide()
                focusManager.clearFocus()
            }
    }

    val isAppleMusic = uiState.searchScope == SearchScope.APPLE_MUSIC
    val query = uiState.searchQuery.trim()
    val showResults = uiState.isSearchActive || query.isNotBlank()
    val activeFilter = uiState.searchResultFilter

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

    val activeArtists = if (isAppleMusic) uiState.onlineSearchArtists else localArtists
    val activeAlbums = if (isAppleMusic) uiState.onlineSearchAlbums else localAlbums
    val activeSongs = if (isAppleMusic) uiState.onlineSearchResults else localTracks

    val filteredCount = when (activeFilter) {
        SearchResultFilter.TOP -> activeArtists.size + activeAlbums.size + activeSongs.size
        SearchResultFilter.SONGS -> activeSongs.size
        SearchResultFilter.ALBUMS -> activeAlbums.size
        SearchResultFilter.ARTISTS -> activeArtists.size
    }

    val triggerClearRecents: () -> Unit = {
        val snapshot = onClearHistoryWithUndo()
        if (snapshot.isNotEmpty()) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val res = snackbarHostState.showSnackbar(
                    message = "Cleared recent searches",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onRestoreHistory(snapshot)
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                        .height(styleTokens.searchBarHeight)
                        .clip(RoundedCornerShape(styleTokens.searchBarCornerRadius))
                        .background(styleTokens.searchBarContainerColor)
                        .then(
                            if (styleTokens.useGlassCard) {
                                Modifier.border(styleTokens.cardBorderWidth, styleTokens.cardBorderColor, RoundedCornerShape(styleTokens.searchBarCornerRadius))
                            } else {
                                Modifier
                            },
                        )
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
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clickable(role = Role.Button) {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onSetActive(false)
                                },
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onCommitSearch(uiState.searchQuery)
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        Icon(
                            painter = painterResource(R.drawable.ic_clear),
                            contentDescription = "Clear search",
                            tint = colors.labelSecondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(20.dp)
                                .clickable(role = Role.Button) { onQueryChange("") },
                        )
                    }
                }
            }

            // Apple Music | Your Library segmented tab bar
            if (showResults) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 2.dp),
                ) {
                    SearchScope.entries.forEach { sc ->
                        val selected = uiState.searchScope == sc
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(role = Role.Tab) { onScopeChange(sc) }
                                .padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = sc.label,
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

            // Instant client-side Filter Chips (Top Results / Songs / Albums / Artists)
            if (showResults && query.length >= 2) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchResultFilter.entries, key = { it.name }) { filter ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onFilterChange(filter)
                                scope.launch { listState.scrollToItem(0) }
                            },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = typo.footnote.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = LocalClassicalStyleTokens.current.chipUnselectedContainer,
                                labelColor = colors.labelPrimary,
                                selectedContainerColor = LocalClassicalStyleTokens.current.chipSelectedContainer,
                                selectedLabelColor = LocalClassicalStyleTokens.current.chipSelectedLabel,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = LocalClassicalStyleTokens.current.chipBorderColor,
                                selectedBorderColor = LocalClassicalStyleTokens.current.chipSelectedContainer,
                                borderWidth = if (LocalClassicalStyleTokens.current.chipBorderColor == Color.Transparent) 0.dp else 1.dp,
                                selectedBorderWidth = if (LocalClassicalStyleTokens.current.chipBorderColor == Color.Transparent) 0.dp else 1.dp,
                            ),
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(bottom = 176.dp),
            ) {
                if (!showResults) {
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
                            RecentSearchesHeader(onClear = triggerClearRecents)
                        }
                        items(uiState.searchHistory.take(6), key = { "hist_$it" }) { hist ->
                            RecentSearchRow(
                                queryText = hist,
                                onClick = {
                                    onQueryChange(hist)
                                    onCommitSearch(hist)
                                },
                                onRemove = { onRemoveHistoryItem(hist) },
                            )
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
                                    onClick = {
                                        onQueryChange(cat.title)
                                        onCommitSearch(cat.title)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else if (query.length < 2) {
                    if (uiState.searchHistory.isNotEmpty()) {
                        item(key = "active_recent_hdr") {
                            Spacer(Modifier.height(4.dp))
                            RecentSearchesHeader(onClear = triggerClearRecents)
                        }
                        items(uiState.searchHistory.take(15), key = { "act_hist_$it" }) { hist ->
                            RecentSearchRow(
                                queryText = hist,
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onQueryChange(hist)
                                    onCommitSearch(hist)
                                },
                                onRemove = { onRemoveHistoryItem(hist) },
                            )
                            ClassicalDivider(startIndent = 44.dp)
                        }
                    } else {
                        item(key = "active_empty_hint") {
                            Text(
                                text = "Search artists, songs, albums, or tap a Browse category to discover.",
                                style = typo.subhead,
                                color = colors.labelSecondary,
                                modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 24.dp),
                            )
                        }
                    }
                } else {
                    // Accessible live region summary of current filtered result count
                    if (!uiState.isSearchingOnline && uiState.searchError == null) {
                        item(key = "result_count_live") {
                            Box(
                                modifier = Modifier
                                    .size(1.dp)
                                    .semantics {
                                        liveRegion = LiveRegionMode.Polite
                                        contentDescription = "$filteredCount results in ${activeFilter.label}"
                                    },
                            )
                        }
                    }

                    // Offline / network error state (Apple Music tab)
                    if (isAppleMusic && uiState.searchError != null && filteredCount == 0 && !uiState.isSearchingOnline) {
                        item(key = "search_error_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = uiState.searchError,
                                    style = typo.callout,
                                    color = colors.labelSecondary,
                                )
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(colors.accentPink)
                                        .clickable(role = Role.Button) { onRetrySearch() }
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("Retry", style = typo.subhead.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                                }
                            }
                        }
                    }

                    // Suggestions on TOP tab
                    if (isAppleMusic && activeFilter == SearchResultFilter.TOP && uiState.searchSuggestions.isNotEmpty()) {
                        items(uiState.searchSuggestions, key = { "sug_$it" }) { suggestion ->
                            SearchSuggestionRow(
                                query = query,
                                suggestion = suggestion,
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onQueryChange(suggestion)
                                    onCommitSearch(suggestion)
                                },
                            )
                            ClassicalDivider(startIndent = 50.dp)
                        }
                    }

                    // Cold loading spinner
                    if (isAppleMusic && uiState.isSearchingOnline &&
                        activeArtists.isEmpty() && activeAlbums.isEmpty() && activeSongs.isEmpty()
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

                    // Top Result Hero Card (TOP tab only)
                    if (activeFilter == SearchResultFilter.TOP) {
                        val heroArtist = activeArtists.firstOrNull()
                        val heroSong = activeSongs.firstOrNull()
                        if (heroArtist != null) {
                            item(key = "top_hero_artist_${heroArtist.id}") {
                                TopResultHeroCard(
                                    title = heroArtist.name,
                                    subtitle = "Artist · ${heroArtist.period.ifBlank { "Apple Music" }}",
                                    artwork = heroArtist.artwork,
                                    isArtist = true,
                                    onClick = { onNavigate(ClassicalRoute.ComposerDetail(heroArtist.id)) },
                                    onStartRadio = { onStartArtistRadio(heroArtist.name) },
                                )
                            }
                        } else if (heroSong != null) {
                            item(key = "top_hero_song_${heroSong.id}") {
                                TopResultHeroCard(
                                    title = heroSong.title,
                                    subtitle = "Song · ${heroSong.artists}",
                                    artwork = heroSong.artwork,
                                    isArtist = false,
                                    onClick = { onPlayTrack(heroSong) },
                                    onStartRadio = { onStartTrackRadio(heroSong) },
                                )
                            }
                        }
                    }

                    // Artists section
                    val showArtists = activeFilter == SearchResultFilter.TOP || activeFilter == SearchResultFilter.ARTISTS
                    if (showArtists && activeArtists.isNotEmpty()) {
                        val artistSlice = if (activeFilter == SearchResultFilter.TOP) activeArtists.drop(1).take(3) else activeArtists
                        if (artistSlice.isNotEmpty()) {
                            item(key = "hdr_artists") {
                                ClassicalSectionHeading("Artists", showChevron = false)
                            }
                            items(artistSlice, key = { "art_${it.id}" }) { artist ->
                                AppleSearchArtistRow(
                                    artist = artist,
                                    onClick = { onNavigate(ClassicalRoute.ComposerDetail(artist.id)) },
                                    onStartRadio = { onStartArtistRadio(artist.name) },
                                )
                                ClassicalDivider(startIndent = 80.dp)
                            }
                        }
                    }

                    // Songs section
                    val showSongs = activeFilter == SearchResultFilter.TOP || activeFilter == SearchResultFilter.SONGS
                    if (showSongs && activeSongs.isNotEmpty()) {
                        val songSlice = if (activeFilter == SearchResultFilter.TOP) activeSongs.take(6) else activeSongs
                        item(key = "hdr_songs") {
                            ClassicalSectionHeading("Songs", showChevron = false)
                        }
                        items(songSlice, key = { "song_${it.id}" }) { track ->
                            AppleSearchSongRow(
                                track = track,
                                isFavorite = uiState.favoriteTrackIds.contains(track.id),
                                onClick = { onPlayTrack(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onStartRadio = { onStartTrackRadio(track) },
                                onToggleFavorite = { onToggleFavoriteTrack(track.id) },
                                onGoToArtist = { onOpenArtistByName(track.artists, track.artwork.uri) },
                            )
                            ClassicalDivider(startIndent = 80.dp)
                        }
                    }

                    // Albums section
                    val showAlbums = activeFilter == SearchResultFilter.TOP || activeFilter == SearchResultFilter.ALBUMS
                    if (showAlbums && activeAlbums.isNotEmpty()) {
                        val albumSlice = if (activeFilter == SearchResultFilter.TOP) activeAlbums.take(4) else activeAlbums
                        item(key = "hdr_albums") {
                            ClassicalSectionHeading("Albums", showChevron = false)
                        }
                        items(albumSlice, key = { "alb_${it.id}" }) { album ->
                            AppleSearchAlbumRow(
                                album = album,
                                onClick = { onNavigate(ClassicalRoute.RecordingDetail(album.id)) },
                            )
                            ClassicalDivider(startIndent = 80.dp)
                        }
                    }

                    // Empty filtered / no-match state
                    if (!uiState.isSearchingOnline && uiState.searchError == null && filteredCount == 0) {
                        item(key = "no_results_filtered") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (activeFilter == SearchResultFilter.TOP) {
                                        "No matches for \"$query\""
                                    } else {
                                        "No ${activeFilter.label.lowercase()} for \"$query\""
                                    },
                                    style = typo.callout,
                                    color = colors.labelSecondary,
                                )
                                Spacer(Modifier.height(12.dp))
                                if (activeFilter != SearchResultFilter.TOP) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(colors.surfaceElevated)
                                            .clickable(role = Role.Button) { onFilterChange(SearchResultFilter.TOP) }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("Show Top Results", style = typo.footnote.copy(fontWeight = FontWeight.SemiBold), color = colors.accentPink)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 148.dp, start = 16.dp, end = 16.dp),
        )
    }
}

@Composable
private fun RecentSearchesHeader(onClear: () -> Unit) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ClassicalDimens.ScreenSideMargin, end = 12.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Recent Searches",
            style = typo.title3.copy(fontWeight = FontWeight.Bold),
            color = colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button) { onClear() }
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val searchStyleTokens = LocalClassicalStyleTokens.current
            Text(
                text = "Clear",
                style = typo.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = searchStyleTokens.settingsAccentColor,
            )
        }
    }
}

@Composable
private fun RecentSearchRow(
    queryText: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ClassicalDimens.ScreenSideMargin, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .classicalRowPress { onClick() }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tab_search),
                contentDescription = null,
                tint = colors.labelSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = queryText,
                style = typo.callout,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ClassicalPressIconButton(
            onClick = onRemove,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_clear),
                contentDescription = "Remove $queryText from recent searches",
                tint = colors.labelTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun TopResultHeroCard(
    title: String,
    subtitle: String,
    artwork: com.classical.clone.data.ArtworkPalette,
    isArtist: Boolean,
    onClick: () -> Unit,
    onStartRadio: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    ClassicalSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalArtwork(
                palette = artwork,
                modifier = Modifier.size(60.dp),
                shape = if (isArtist) CircleShape else RoundedCornerShape(styleTokens.artworkCornerRadius),
            monogramSizeSp = 18,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "TOP RESULT",
                style = typo.caption2.copy(fontWeight = FontWeight.Bold),
                color = colors.accentPink,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = typo.headlineBold,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = typo.footnote,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
            Spacer(Modifier.width(8.dp))
            RadioActionPill(onClick = onStartRadio)
        }
    }
}

@Composable
private fun RadioActionPill(onClick: () -> Unit) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.accentPink.copy(alpha = 0.16f))
            .border(1.dp, colors.accentPink.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button) { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Radio",
            style = typo.caption1.copy(fontWeight = FontWeight.Bold),
            color = colors.accentPink,
            maxLines = 1,
        )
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
    onStartRadio: () -> Unit = {},
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .classicalRowPress { onClick() }
            .padding(start = ClassicalDimens.ScreenSideMargin, end = 12.dp, top = 10.dp, bottom = 10.dp),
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
        Spacer(Modifier.width(8.dp))
        RadioActionPill(onClick = onStartRadio)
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
    onAddToPlaylist: () -> Unit = {},
    onStartRadio: () -> Unit = {},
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
            ClassicalPressIconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = "More options for ${track.title}",
                    tint = colors.labelSecondary,
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = colors.surfaceElevated,
            ) {
                DropdownMenuItem(
                    text = { Text("Start Radio", style = typo.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accentPink) },
                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_tab_search, tint = colors.accentPink) },
                    onClick = { showMenu = false; onStartRadio() },
                )
                DropdownMenuItem(
                    text = { Text("Play Next", style = typo.body, color = colors.labelPrimary) },
                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_play_next) },
                    onClick = { showMenu = false; onPlayNext() },
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist", style = typo.body, color = colors.labelPrimary) },
                    trailingIcon = { ClassicalMenuIcon(R.drawable.ic_playlists_small) },
                    onClick = { showMenu = false; onAddToPlaylist() },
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
    val styleTokens = LocalClassicalStyleTokens.current
    Box(
        modifier = modifier
            .aspectRatio(1.4f)
            .clip(RoundedCornerShape(styleTokens.cardCornerRadius))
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
