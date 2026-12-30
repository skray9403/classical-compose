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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.RootTab
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.LibraryCategory
import com.classical.clone.data.LibraryFilter
import com.classical.clone.data.LibrarySort
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.ui.res.painterResource
import com.classical.clone.R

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
    onOpenCast: () -> Unit,
    onRequestLocalScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showMoreMenu by remember { mutableStateOf(false) }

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
                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_cast), contentDescription = "Chromecast", tint = colors.accentPink, modifier = Modifier.size(24.dp))
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = colors.accentPink, modifier = Modifier.size(26.dp))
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "lib_title") {
                Text(
                    text = "Library",
                    style = typo.largeTitle,
                    color = colors.labelPrimary,
                    modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 4.dp),
                )
            }

            // Local audio permission / rescan pill
            item(key = "lib_local_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.groupedFill)
                        .clickable(onClick = onRequestLocalScan)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = colors.accentPink,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.localLibrary.tracks.isNotEmpty()) {
                                "${uiState.localLibrary.tracks.size} Local Tracks Loaded"
                            } else {
                                "Scan On-Device Audio Library"
                            },
                            style = typo.headline,
                            color = colors.labelPrimary,
                        )
                        Text(
                            text = if (uiState.isScanningLocal) "Scanning MediaStore…" else "Tap to scan local FLAC/MP3/M4A files",
                            style = typo.caption1,
                            color = colors.labelSecondary,
                        )
                    }
                    Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                }
            }

            // Exact 7 Library rows at 44dp pitch (x = 61dp text start, 20sp/24dp Title3)
            items(LibraryCategory.entries, key = { it.name }) { category ->
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ClassicalDimens.LibraryRowHeight)
                            .clickable { onNavigate(ClassicalRoute.LibraryCategoryList(category)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(iconResForCategory(category)),
                            contentDescription = null,
                            tint = colors.accentPink,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(21.dp)) // 16 + 24 + 21 = 61dp exact!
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
                                .clickable { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) },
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
    onOpenCast: () -> Unit,
    onSetFilter: (LibraryFilter) -> Unit,
    onSetSort: (LibrarySort) -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onBrowseCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showFilterMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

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
        // Exact Library sub-screen top bar: Back, Title, Cast, Filters, Sort by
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
            Text(
                text = category.title,
                style = typo.headlineBold,
                color = colors.labelPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_cast), contentDescription = "Cast", tint = colors.accentPink, modifier = Modifier.size(22.dp))
            }
            Box {
                IconButton(onClick = { showFilterMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_filter), contentDescription = "Filters", tint = colors.accentPink)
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
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentPink) }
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
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_sort), contentDescription = "Sort by", tint = colors.accentPink)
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
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accentPink) }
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

        if (baseRecordings.isEmpty()) {
            // Exact emptyScreen spec from 07a_lib_albums.xml (100dp icon, title, subtitle, 185x48dp Browse the Catalog button)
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
                        modifier = Modifier.size(100.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("No ${category.title}", style = typo.title2Bold, color = colors.labelPrimary)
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
                            .width(185.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accentPink)
                            .clickable(onClick = onBrowseCatalog),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Browse the Catalog", style = typo.headline, color = Color.White)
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
                                    .clickable { onNavigate(ClassicalRoute.ComposerDetail(comp.id)) }
                                    .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClassicalArtwork(comp.artwork, modifier = Modifier.size(56.dp), shape = RoundedCornerShape(28.dp), monogramSizeSp = 18)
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
                        items(ClassicalDemoCatalog.works, key = { it.id }) { work ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(ClassicalRoute.WorkDetail(work.id)) }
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
                        items(ClassicalDemoCatalog.playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp)
                                    .clickable { onNavigate(ClassicalRoute.PlaylistDetail(pl.id)) }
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
                                    .clickable { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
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
}
