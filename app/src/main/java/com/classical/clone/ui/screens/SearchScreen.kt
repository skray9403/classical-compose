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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.data.BrowseCategory
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.MovementTrack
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager

@Composable
fun SearchScreen(
    uiState: AppUiState,
    onQueryChange: (String) -> Unit,
    onSetActive: (Boolean) -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayTrack: (MovementTrack) -> Unit,
    onOpenCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val browseListState = rememberLazyListState()
    val collapseFraction by remember {
        derivedStateOf {
            if (browseListState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (browseListState.firstVisibleItemScrollOffset / 100f).coerceIn(0f, 1f)
            }
        }
    }
    val focusManager = LocalFocusManager.current
    val recentComposerIds = remember {
        mutableStateListOf("comp_bach", "comp_beethoven", "comp_debussy", "comp_chaminade")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        // Collapsing Search header (1000150152.mp4 0.67s -> 0.83s): glides smoothly up & out on focus
        AnimatedVisibility(
            visible = !uiState.isSearchActive,
            enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(140)),
        ) {
            Column {
                ClassicalCollapsingTopBar(
                    title = "Search",
                    collapseFraction = collapseFraction,
                    onOpenCast = onOpenCast,
                    onOpenSettings = { onNavigate(ClassicalRoute.Settings) },
                )
                Text(
                    text = "Search",
                    style = typo.largeTitleSerif,
                    color = colors.labelPrimary,
                    modifier = Modifier
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 2.dp)
                        .graphicsLayer { alpha = (1f - collapseFraction).coerceIn(0f, 1f) },
                )
            }
        }

        // Exact 46dp Search pill (1000150152.mp4): narrows from right as red "Cancel" slides in
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.groupedFill)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Composers, Works & More",
                            style = typo.body,
                            color = colors.labelSecondary,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = typo.body.copy(color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.systemBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                if (state.isFocused && !uiState.isSearchActive) {
                                    onSetActive(true)
                                }
                            },
                    )
                }
                AnimatedVisibility(
                    visible = uiState.searchQuery.isNotEmpty(),
                    enter = fadeIn(tween(130)),
                    exit = fadeOut(tween(100)),
                ) {
                    ClassicalPressIconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_clear),
                            contentDescription = "Clear",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = uiState.isSearchActive,
                enter = expandHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
                exit = shrinkHorizontally(tween(180, easing = FastOutSlowInEasing)) + fadeOut(tween(120)),
            ) {
                Text(
                    text = "Cancel",
                    style = typo.body,
                    color = colors.accentPink,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .classicalPressScale(targetScale = 0.95f, haptic = true) {
                            focusManager.clearFocus()
                            onQueryChange("")
                            onSetActive(false)
                        }
                        .padding(vertical = 8.dp),
                )
            }
        }

        val searchBodyMode = when {
            uiState.isSearchActive && uiState.searchQuery.isBlank() -> 1
            uiState.searchQuery.isNotBlank() -> 2
            else -> 0
        }
        AnimatedContent(
            targetState = searchBodyMode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier.weight(1f),
            label = "searchBodyCrossfade",
        ) { bodyMode ->
        if (bodyMode == 1) {
            // Recently Searched view matching 1000149594 (replaces Browse grid when search bar is active)
            val recentComposers = recentComposerIds.mapNotNull { id ->
                uiState.allComposers.find { it.id == id }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                if (recentComposers.isNotEmpty()) {
                    item(key = "recent_hdr") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recently Searched",
                                style = typo.title2BoldSerif,
                                color = colors.labelPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "Clear",
                                style = typo.callout,
                                color = colors.accentPink,
                                modifier = Modifier
                                    .classicalRowPress { recentComposerIds.clear() }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                            )
                        }
                    }
                    items(recentComposers, key = { "rec_srch_${it.id}" }) { comp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .classicalRowPress { onNavigate(ClassicalRoute.ComposerDetail(comp.id)) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClassicalArtwork(
                                palette = comp.artwork,
                                modifier = Modifier.size(52.dp),
                                shape = CircleShape,
                                monogramSizeSp = 17,
                                isPerson = true,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(comp.name, style = typo.headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(comp.role, style = typo.footnote, color = colors.labelSecondary, maxLines = 1)
                            }
                            Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                        }
                        ClassicalDivider(startIndent = 80.dp)
                    }
                } else {
                    item(key = "recent_empty") {
                        Text(
                            text = "Search for composers, works, conductors, instruments, or catalog numbers.",
                            style = typo.subhead,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 20.dp),
                        )
                    }
                }
            }
        } else if (bodyMode == 2) {
            val q = uiState.searchQuery.trim().lowercase()
            val matchedComposers = uiState.allComposers.filter {
                it.name.lowercase().contains(q) || it.period.lowercase().contains(q)
            }
            val matchedWorks = ClassicalDemoCatalog.works.filter {
                it.title.lowercase().contains(q) || it.catalogNumber.lowercase().contains(q) || it.composerName.lowercase().contains(q)
            }
            val matchedTracks = uiState.allTracks.filter {
                it.title.lowercase().contains(q) || it.workTitle.lowercase().contains(q) || it.artists.lowercase().contains(q) || it.composerName.lowercase().contains(q)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
            ) {
                if (uiState.isSearchingOnline && uiState.onlineSearchResults.isEmpty()) {
                    item(key = "srch_online_loading") {
                        Text(
                            text = "Searching YouTube Music & Apple Music artwork…",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                        )
                    }
                }
                if (uiState.onlineSearchResults.isNotEmpty()) {
                    item(key = "srch_online_hdr") { ClassicalSectionHeading("Top Streaming Results", showChevron = false) }
                    items(uiState.onlineSearchResults, key = { "so_${it.id}" }) { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .classicalRowPress(haptic = true) { onPlayTrack(track) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClassicalArtwork(
                                palette = track.artwork,
                                modifier = Modifier.size(50.dp),
                                shape = RoundedCornerShape(6.dp),
                                monogramSizeSp = 15,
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
                                Text(
                                    text = "${track.artists} · ${track.workTitle}",
                                    style = typo.footnote,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        ClassicalDivider(startIndent = 78.dp)
                    }
                }
                if (matchedComposers.isNotEmpty()) {
                    item(key = "srch_comp_hdr") { ClassicalSectionHeading("Composers", showChevron = false) }
                    items(matchedComposers, key = { "sc_${it.id}" }) { comp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(76.dp)
                                .classicalRowPress {
                                    if (!recentComposerIds.contains(comp.id)) recentComposerIds.add(0, comp.id)
                                    onNavigate(ClassicalRoute.ComposerDetail(comp.id))
                                }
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
                if (matchedWorks.isNotEmpty()) {
                    item(key = "srch_work_hdr") { ClassicalSectionHeading("Works", showChevron = false) }
                    items(matchedWorks, key = { "sw_${it.id}" }) { work ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress { onNavigate(ClassicalRoute.WorkDetail(work.id)) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(work.composerShort, style = typo.caption2Bold, color = colors.labelSecondary)
                                Text(work.title, style = typo.headline, color = colors.labelPrimary)
                                Text(work.catalogNumber, style = typo.footnote, color = colors.labelSecondary)
                            }
                            Text(work.recordingsCount.toString(), style = typo.footnote, color = colors.labelSecondary)
                            Spacer(Modifier.width(6.dp))
                            Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                        }
                        ClassicalDivider()
                    }
                }
                if (matchedTracks.isNotEmpty()) {
                    item(key = "srch_trk_hdr") { ClassicalSectionHeading("Recordings & Movements", showChevron = false) }
                    items(matchedTracks.take(20), key = { "st_${it.id}" }) { trk ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress { onPlayTrack(trk) }
                                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClassicalArtwork(trk.artwork, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 15)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(trk.title, style = typo.subhead, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${trk.composerName} · ${trk.artists}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        ClassicalDivider(startIndent = 76.dp)
                    }
                }
                if (matchedComposers.isEmpty() && matchedWorks.isEmpty() && matchedTracks.isEmpty()) {
                    item(key = "srch_empty") {
                        Text(
                            text = "No results for \"${uiState.searchQuery}\"",
                            style = typo.body,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            }
        } else {
            // Exact 2-column Browse Catalog Grid with minimalist dark gradient + sculptural vector emblems (A2)
            val rows = ClassicalDemoCatalog.browseCategories.chunked(2)
            LazyColumn(
                state = browseListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ClassicalDimens.ScreenSideMargin,
                    end = ClassicalDimens.ScreenSideMargin,
                    top = 6.dp,
                    bottom = 160.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(ClassicalDimens.BrowseGridGutter),
            ) {
                items(rows, key = { it.first().id }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ClassicalDimens.BrowseGridGutter),
                    ) {
                        pair.forEach { cat ->
                            BrowseCategoryCard(
                                category = cat,
                                onClick = { onNavigate(ClassicalRoute.BrowseCategoryList(cat.id, cat.title)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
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
    val basePrimary = category.palette.primary
    val baseSecondary = category.palette.secondary
    val emblemIcon = when (category.id) {
        "composers" -> R.drawable.ic_composers_small
        "periods" -> R.drawable.ic_works_small
        "genres" -> R.drawable.ic_recordings_small
        "conductors" -> R.drawable.ic_artists_small
        "ensembles" -> R.drawable.ic_people_group_placeholder
        "instruments" -> R.drawable.ic_tracks_small
        "playlists" -> R.drawable.ic_playlists_small
        else -> R.drawable.ic_albums_small
    }

    Box(
        modifier = modifier
            .height(106.dp)
            .classicalPressScale(ClassicalMotion.PressScaleCard, onClick = onClick)
            .clip(RoundedCornerShape(ClassicalDimens.CornerRadiusL))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(
                            red = basePrimary.red * 0.42f + 0.06f,
                            green = basePrimary.green * 0.42f + 0.06f,
                            blue = basePrimary.blue * 0.42f + 0.07f,
                            alpha = 1f,
                        ),
                        Color(
                            red = baseSecondary.red * 0.30f + 0.04f,
                            green = baseSecondary.green * 0.30f + 0.04f,
                            blue = baseSecondary.blue * 0.30f + 0.05f,
                            alpha = 1f,
                        ),
                    ),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.82f
            val cy = size.height * 0.36f
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = size.height * 0.56f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.height * 0.36f,
                center = Offset(cx, cy),
            )
        }
        Icon(
            painter = painterResource(emblemIcon),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.28f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
                .size(36.dp),
        )
        Text(
            text = category.title,
            style = typo.headlineBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
            Text(title, style = typo.title3, color = colors.labelPrimary)
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            if (categoryId == "composers") {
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
                            Text(comp.name, style = typo.headline, color = colors.labelPrimary)
                            Text(comp.role, style = typo.footnote, color = colors.labelSecondary)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 82.dp)
                }
            } else {
                items(uiState.allRecordings, key = { it.id }) { rec ->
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
                            Text("${rec.composerName} · ${rec.artists}", style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = colors.labelTertiary)
                    }
                    ClassicalDivider(startIndent = 82.dp)
                }
            }
        }
    }
}
