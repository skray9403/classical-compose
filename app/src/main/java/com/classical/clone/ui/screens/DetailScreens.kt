package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.lerp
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
import com.classical.clone.ui.components.classicalPressScale
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import com.classical.clone.ui.components.rememberExtractedBackdropPalette
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.ui.components.ClassicalSurfaceCard
import com.classical.clone.ui.theme.AppleMusicTokens
import com.classical.clone.data.ScrollTopBarMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.defaultMinSize
import com.classical.clone.data.AudioTrait
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.Composer
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import com.classical.clone.data.Work
import com.classical.clone.ui.components.AudioTraitsInlineRow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.LaunchedEffect
import com.classical.clone.data.remote.AppleMotionPosterClient
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.decode.DataSource
import coil.request.ImageRequest
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalContextMenu
import com.classical.clone.ui.components.ClassicalContextMenuDivider
import com.classical.clone.ui.components.ClassicalContextMenuItem
import com.classical.clone.ui.components.ClassicalQuickAction
import com.classical.clone.ui.components.MotionPosterVideo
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
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.theme.LocalClassicalStyleTokens

@Composable
private fun ArtistHeroPortrait(
    artistId: String,
    artworkUri: String?,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(Color(0xFF2E2E33), Color(0xFF232327), Color(0xFF1A1A1E)),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_people_placeholder),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.22f),
            modifier = Modifier.fillMaxSize(0.46f),
        )
        if (!artworkUri.isNullOrBlank()) {
            var revealed by remember(artistId, artworkUri) { mutableStateOf(false) }
            var fromMemoryCache by remember(artistId, artworkUri) { mutableStateOf(false) }
            val imageAlpha by animateFloatAsState(
                targetValue = if (revealed) 1f else 0f,
                animationSpec = if (fromMemoryCache) snap() else tween(320, easing = FastOutSlowInEasing),
                label = "artistHeroPortraitAlpha",
            )
            val imageScale by animateFloatAsState(
                targetValue = if (revealed) 1f else 1.03f,
                animationSpec = if (fromMemoryCache) snap() else tween(320, easing = FastOutSlowInEasing),
                label = "artistHeroPortraitScale",
            )
            AsyncImage(
                model = remember(artworkUri) {
                    ImageRequest.Builder(ctx)
                        .data(artworkUri)
                        .crossfade(false)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { state ->
                    fromMemoryCache = state.result.dataSource == DataSource.MEMORY_CACHE
                    revealed = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = imageAlpha
                        scaleX = imageScale
                        scaleY = imageScale
                    },
            )
        }
    }
}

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
    onSetScrollTopBarMode: (ScrollTopBarMode) -> Unit = {},
    onShowEditorial: (String, String) -> Unit,
    onMessage: (String) -> Unit = {},
    onDetailChromeColorChange: (Color?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.artistPageStyle == ArtistPageStyle.APPLE_MUSIC) {
        AppleMusicArtistDetailScreen(
            composer = composer,
            uiState = uiState,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onBack = onBack,
            onNavigate = onNavigate,
            onPlayPlaylist = onPlayPlaylist,
            onPlayTracks = onPlayTracks,
            onPlayNext = onPlayNext,
            onToggleFavoriteTrack = onToggleFavoriteTrack,
            onToggleFollowArtist = onToggleFollowArtist,
            onSetArtistPageStyle = onSetArtistPageStyle,
            onSetScrollTopBarMode = onSetScrollTopBarMode,
            onShowEditorial = onShowEditorial,
            onMessage = onMessage,
            onDetailChromeColorChange = onDetailChromeColorChange,
            modifier = modifier,
        )
    } else {
        LaunchedEffect(Unit) {
            onDetailChromeColorChange(null)
        }
        ClassicalArtistDetailScreen(
            composer = composer,
            uiState = uiState,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onBack = onBack,
            onNavigate = onNavigate,
            onPlayPlaylist = onPlayPlaylist,
            onPlayTracks = onPlayTracks,
            onPlayNext = onPlayNext,
            onToggleFavoriteTrack = onToggleFavoriteTrack,
            onToggleFollowArtist = onToggleFollowArtist,
            onSetArtistPageStyle = onSetArtistPageStyle,
            onShowEditorial = onShowEditorial,
            onMessage = onMessage,
            modifier = modifier,
        )
    }
}

@Composable
private fun AppleMusicArtistDetailScreen(
    composer: Composer,
    uiState: AppUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayPlaylist: (ClassicalPlaylist) -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onToggleFollowArtist: (Composer) -> Unit,
    onSetArtistPageStyle: (ArtistPageStyle) -> Unit,
    onSetScrollTopBarMode: (ScrollTopBarMode) -> Unit = {},
    onShowEditorial: (String, String) -> Unit,
    onMessage: (String) -> Unit,
    onDetailChromeColorChange: (Color?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val detailStyleTokens = LocalClassicalStyleTokens.current
    val bodyIsLight = false
    val bodyCanvas = AppleMusicTokens.PageCanvasDark
    val bodyPrimaryText = Color.White
    val bodySecondaryText = Color.White.copy(alpha = 0.65f)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val liveTopSongs = uiState.loadedArtistTopSongs[composer.id].orEmpty()
    val liveAlbums = uiState.loadedArtistAlbums[composer.id].orEmpty()
    val isLoadingArtist = uiState.loadingArtistIds.contains(composer.id)
    val composerRecordings = (liveAlbums + uiState.allRecordings.filter {
        it.composerId == composer.id || it.composerName.equals(composer.name, ignoreCase = true)
    }).distinctBy { it.id }
    val latestRelease = remember(composerRecordings) {
        composerRecordings.maxByOrNull { it.year }
    }
    val isFollowing = uiState.followedArtists.any { it.id == composer.id }
    var showAllTopSongs by remember(composer.id) { mutableStateOf(false) }
    var showArtistMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val overscrollPx = remember { Animatable(0f) }
    val maxOverscrollPx = with(density) { 170.dp.toPx() }
    val config = LocalConfiguration.current
    // 1:1 Apple Music artist hero: matches 1:1 square editorial portrait width so arms/shoulders are never cropped
    val heroBaseHeightDp = (config.screenWidthDp * 1.04f).dp.coerceIn(370.dp, 460.dp)
    val wordmarkTopDp = (heroBaseHeightDp * 0.72f).coerceAtLeast(265.dp)
    val collapseRangePx = with(density) { (heroBaseHeightDp * 0.74f).toPx() }

    var artistMotionUrl by remember(composer.id, composer.name) { mutableStateOf<String?>(null) }
    LaunchedEffect(composer.id, composer.name, uiState.animatedArtEnabled) {
        artistMotionUrl = if (uiState.animatedArtEnabled) {
            AppleMotionPosterClient.fetchArtistMotionVideo(composer.id, composer.name)
        } else {
            null
        }
    }
    val artistHeroPalette = rememberExtractedBackdropPalette(composer.artwork)
    val artistWarmTint = artistHeroPalette.dominantDeep
    val artistChromeTint = lerp(artistWarmTint, AppleMusicTokens.PageCanvasDark, 0.58f)
    LaunchedEffect(artistChromeTint) {
        onDetailChromeColorChange(artistChromeTint)
    }

    val overscrollConnection = remember(listState, maxOverscrollPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // If user is pushing back up while stretched, shrink overscroll first
                if (available.y < 0f && overscrollPx.value > 0f) {
                    val consumed = available.y.coerceAtLeast(-overscrollPx.value)
                    scope.launch { overscrollPx.snapTo((overscrollPx.value + consumed).coerceAtLeast(0f)) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && atTop && available.y > 0f) {
                    val resistance = 0.55f * (1f - (overscrollPx.value / maxOverscrollPx) * 0.45f)
                    val delta = available.y * resistance
                    val target = (overscrollPx.value + delta).coerceIn(0f, maxOverscrollPx)
                    scope.launch { overscrollPx.snapTo(target) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (overscrollPx.value > 0f) {
                    overscrollPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (overscrollPx.value > 0f) {
                    overscrollPx.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
                return Velocity.Zero
            }
        }
    }

    val scrollPx by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                collapseRangePx * 1.4f
            } else {
                listState.firstVisibleItemScrollOffset.toFloat()
            }
        }
    }
    val collapseProgress by remember {
        derivedStateOf {
            (scrollPx / collapseRangePx).coerceIn(0f, 1f)
        }
    }
    val pinnedControlsAlpha by remember {
        derivedStateOf {
            ((collapseProgress - 0.68f) / 0.28f).coerceIn(0f, 1f)
        }
    }
    val inlineTrioAlpha by remember {
        derivedStateOf {
            ((0.76f - collapseProgress) / 0.22f).coerceIn(0f, 1f)
        }
    }
    val topBarBgAlpha by remember {
        derivedStateOf {
            ((collapseProgress - 0.60f) / 0.35f).coerceIn(0f, 1f)
        }
    }

    val playArtistAction: () -> Unit = {
        when {
            liveTopSongs.isNotEmpty() -> onPlayTracks(liveTopSongs, 0)
            composerRecordings.firstOrNull()?.tracks?.isNotEmpty() == true -> {
                onPlayTracks(composerRecordings.first().tracks, 0)
            }
            else -> onMessage("No playable tracks loaded yet")
        }
    }

    val showArtistBioAction: () -> Unit = {
        val bio = composer.bio.ifBlank {
            "${composer.name} — ${composer.eraYears.ifBlank { "Featured Artist" }}. ${liveTopSongs.size} top songs and ${composerRecordings.size} albums available."
        }
        onShowEditorial(composer.name, bio)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bodyCanvas)
            .nestedScroll(overscrollConnection),
    ) {
        // Full-bleed elastic portrait backdrop: stretches on pull-down & hold, darkens & fades smoothly on scroll (ZERO blur!)
        val extraStretchDp = with(density) { overscrollPx.value.toDp() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroBaseHeightDp + extraStretchDp)
                .graphicsLayer {
                    translationY = -scrollPx * 0.28f
                },
        ) {
            var artistVideoReady by remember(artistMotionUrl) { mutableStateOf(false) }
            val artistVeilAlpha by animateFloatAsState(
                targetValue = if (artistMotionUrl != null && artistVideoReady) 0f else 1f,
                animationSpec = tween(durationMillis = AppleMusicTokens.MotionVideoFadeInMs),
                label = "artistHeroVeilAlpha",
            )
            // Permanent neutral grey artist placeholder + non-jarring portrait materialization underneath TextureView
            ArtistHeroPortrait(
                artistId = composer.id,
                artworkUri = composer.artwork.uri,
                modifier = Modifier.fillMaxSize(),
            )
            // MotionPosterVideo on top at alpha=1f (zero HWUI deadlock); top veil fades cleanly once frame 1 is live
            if (artistMotionUrl != null) {
                MotionPosterVideo(
                    videoUrl = artistMotionUrl!!,
                    isActive = collapseProgress < 0.85f,
                    onFirstFrameRendered = { artistVideoReady = it },
                    modifier = Modifier.fillMaxSize(),
                )
                if (artistVeilAlpha > 0.005f) {
                    ArtistHeroPortrait(
                        artistId = composer.id,
                        artworkUri = composer.artwork.uri,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = artistVeilAlpha },
                    )
                }
            }
            val blendedCanvasTint = lerp(artistWarmTint, AppleMusicTokens.PageCanvasDark, 0.55f)
            // Seamless hero dissolve into either dark immersive canvas or Light Hero-to-Surface body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.20f),
                            0.36f to Color.Transparent,
                            0.62f to blendedCanvasTint.copy(alpha = 0.56f),
                            0.86f to blendedCanvasTint.copy(alpha = 0.92f),
                            1.00f to bodyCanvas,
                        ),
                    ),
            )
            // Progressive fade veil as user scrolls up
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (collapseProgress * 0.94f).coerceIn(0f, 0.96f) }
                    .background(bodyCanvas),
            )
        }

        // Main scrolling content
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            // Hero foreground spacer + centered wordmark + centered [ (i) ] [ 64dp ▶ ] [ (☆) ] trio
            item(key = "am_hero_foreground") {
                val spacerExtraDp = with(density) { (overscrollPx.value * 0.72f).toDp() }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = wordmarkTopDp + spacerExtraDp, bottom = 16.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = composer.name,
                        style = typo.largeTitle.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                            fontSize = AppleMusicTokens.ArtistHeroWordmarkSize,
                            lineHeight = AppleMusicTokens.ArtistHeroWordmarkLineHeight,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.graphicsLayer { alpha = inlineTrioAlpha },
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val styleTokens = LocalClassicalStyleTokens.current
                        val heroCircleBg = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE) styleTokens.actionCircleBg else Color.White.copy(alpha = 0.20f)
                        val heroCircleIconTint = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE && styleTokens.isLightCanvas) colors.labelPrimary else Color.White
                        AppleArtistCircleButton(
                            size = AppleMusicTokens.ArtistHeroSideCircleSize,
                            containerColor = heroCircleBg,
                            onClick = showArtistBioAction,
                        ) {
                            Text(
                                text = "i",
                                style = typo.title3.copy(
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                ),
                                color = heroCircleIconTint,
                            )
                        }
                        AppleArtistCircleButton(
                            size = AppleMusicTokens.ArtistHeroPlayCircleSize,
                            containerColor = styleTokens.artistPlayCircleBg,
                            onClick = playArtistAction,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_play),
                                contentDescription = "Play Artist",
                                tint = styleTokens.artistPlayCircleIconTint,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        AppleArtistCircleButton(
                            size = AppleMusicTokens.ArtistHeroSideCircleSize,
                            containerColor = heroCircleBg,
                            onClick = { onToggleFollowArtist(composer) },
                        ) {
                            Icon(
                                painter = painterResource(if (isFollowing) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty),
                                contentDescription = if (isFollowing) "Unfollow Artist" else "Follow Artist",
                                tint = if (isFollowing) colors.accentPink else heroCircleIconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Latest Release frosted glass card (matches Apple Music reference via AppleMusicTokens)
            if (latestRelease != null) {
                item(key = "am_latest_release") {
                    Spacer(Modifier.height(AppleMusicTokens.LatestReleaseTopGap))
                    ClassicalSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        useDarkSurface = !bodyIsLight,
                        onClick = { onNavigate(ClassicalRoute.RecordingDetail(latestRelease.id)) },
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = (uiState.allRecordings.firstOrNull { it.id == latestRelease.id } ?: latestRelease).artwork,
                            modifier = Modifier.size(AppleMusicTokens.LatestReleaseArtSize),
                            shape = RoundedCornerShape(AppleMusicTokens.LatestReleaseArtRadius),
                            monogramSizeSp = 22,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            val enrichedLatest = uiState.allRecordings.firstOrNull { it.id == latestRelease.id } ?: latestRelease
                            Text(
                                text = enrichedLatest.releaseDateLabel.ifBlank { enrichedLatest.year.toString() },
                                style = typo.caption2Bold,
                                color = bodySecondaryText,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = latestRelease.title,
                                style = typo.callout.copy(fontWeight = FontWeight.SemiBold),
                                color = bodyPrimaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            val trackCount = (uiState.allRecordings.firstOrNull { it.id == latestRelease.id } ?: latestRelease).tracks.size
                            Text(
                                text = when {
                                    trackCount == 1 -> "1 Song Available"
                                    trackCount > 1 -> "$trackCount Songs Available"
                                    else -> "Latest Release"
                                },
                                style = typo.footnote,
                                color = bodySecondaryText,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        AppleArtistCircleButton(
                            size = 36.dp,
                            containerColor = if (bodyIsLight) detailStyleTokens.actionCircleBg else Color(0xFF26262B),
                            onClick = { onNavigate(ClassicalRoute.RecordingDetail(latestRelease.id)) },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Open Release",
                                tint = bodyPrimaryText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    }
                    Spacer(Modifier.height(AppleMusicTokens.LatestReleaseBottomGap))
                }
            }

            if (isLoadingArtist && liveTopSongs.isEmpty()) {
                item(key = "am_loading") {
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

            // Top Songs >
            if (liveTopSongs.isNotEmpty()) {
                item(key = "am_top_songs_hdr") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAllTopSongs = !showAllTopSongs }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Top Songs",
                            style = typo.title2.copy(fontWeight = FontWeight.Bold),
                            color = bodyPrimaryText,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_small),
                            contentDescription = null,
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(20.dp),
                        )

                    }
                }
                val dedupedTopSongs = liveTopSongs.distinctBy { it.title.trim().lowercase() }
                val visibleSongs = if (showAllTopSongs) dedupedTopSongs else dedupedTopSongs.take(5)
                itemsIndexed(visibleSongs, key = { _, t -> "am_song_${t.id}" }) { idx, track ->
                    val isActive = track.id == currentTrackId
                    var showTrackMenu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(dedupedTopSongs, idx) }
                            .padding(
                                start = ClassicalDimens.ScreenSideMargin,
                                end = AppleMusicTokens.TrackRowHorizontalEnd,
                                top = AppleMusicTokens.ArtistTopSongRowPadV,
                                bottom = AppleMusicTokens.ArtistTopSongRowPadV,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = track.artwork,
                            modifier = Modifier.size(AppleMusicTokens.ArtistTopSongArtSize),
                            shape = RoundedCornerShape(AppleMusicTokens.ArtistTopSongArtRadius),
                            monogramSizeSp = 15,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = typo.callout,
                                color = if (isActive) colors.accentPink else bodyPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = track.workTitle.ifBlank { track.artists },
                                style = typo.footnote,
                                color = bodySecondaryText,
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
                            val isFav = uiState.favoriteTrackIds.contains(track.id)
                            ClassicalContextMenu(
                                expanded = showTrackMenu,
                                onDismissRequest = { showTrackMenu = false },
                                forceDark = true,
                            ) {
                                ClassicalContextMenuItem(
                                    label = if (isFav) "Undo Favorite" else "Favorite",
                                    iconRes = if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
                                    forceDark = true,
                                    accentTint = if (isFav) colors.accentPink else null,
                                    onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                                )
                                ClassicalContextMenuDivider(forceDark = true)
                                ClassicalContextMenuItem(
                                    label = "Play Next",
                                    iconRes = R.drawable.ic_play_next,
                                    forceDark = true,
                                    onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                                )
                            }
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }

            // Essential Albums
            if (composerRecordings.isNotEmpty()) {
                item(key = "am_essential_albums_hdr") {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Essential Albums",
                        style = typo.title2.copy(fontWeight = FontWeight.Bold),
                        color = bodyPrimaryText,
                        modifier = Modifier.padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp),
                    )
                }
                items(composerRecordings, key = { "am_ess_alb_${it.id}" }) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onNavigate(ClassicalRoute.RecordingDetail(rec.id)) }
                            .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalArtwork(
                            palette = rec.artwork,
                            modifier = Modifier.size(96.dp),
                            shape = RoundedCornerShape(10.dp),
                            monogramSizeSp = 22,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.title,
                                style = typo.callout.copy(fontWeight = FontWeight.Medium),
                                color = bodyPrimaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${rec.year}",
                                style = typo.footnote,
                                color = bodySecondaryText,
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_small),
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    ClassicalDivider(startIndent = 126.dp)
                }
            }
        }

        // Floating / Pinned Apple Music Top Bar:
        // At rest: [ ← ] ... [ Share ] [ ⋮ ]
        // Collapsed: [ ← ]  [ (i) ] [ ▶ ] [ (☆) ]  [ Share ] [ ⋮ ] over solid black fade
        val effectivePinnedAlpha = if (uiState.scrollTopBarMode == ScrollTopBarMode.PINNED_CONTROLS) pinnedControlsAlpha else 0f
        val shareButtonAlpha = (1f - effectivePinnedAlpha * 1.4f).coerceIn(0f, 1f)

        val artistTopBarBgColor = when (uiState.scrollTopBarMode) {
            ScrollTopBarMode.FLOATING_ONLY -> Color.Transparent
            ScrollTopBarMode.SOLID_BAR -> if (collapseProgress >= 0.72f) bodyCanvas else Color.Transparent
            ScrollTopBarMode.PINNED_CONTROLS -> if (collapseProgress >= 0.72f) {
                if (bodyIsLight) bodyCanvas else AppleMusicTokens.TopBarSolidBg
            } else {
                Color.Transparent
            }
        }
        if (collapseProgress > 0.25f && uiState.scrollTopBarMode == ScrollTopBarMode.FLOATING_ONLY) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(24.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to bodyCanvas.copy(alpha = 0.92f),
                            1.0f to Color.Transparent,
                        ),
                    ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(artistTopBarBgColor)
                .statusBarsPadding()
                .height(AppleMusicTokens.TopBarHeight)
                .padding(horizontal = AppleMusicTokens.TopBarHorizontalPadding),
        ) {
            // Left: Back button
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                AppleArtistCircleButton(
                    size = 40.dp,
                    containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                    onClick = onBack,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Dead-Center: Pinned compact [ (i) ] [ ▶ ] [ (☆) ] trio when scrolled (optional via Pinned Scroll Top Bar)
            if (effectivePinnedAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            alpha = effectivePinnedAlpha
                            val s = 0.88f + 0.12f * effectivePinnedAlpha
                            scaleX = s
                            scaleY = s
                        },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pinnedStyleTokens = LocalClassicalStyleTokens.current
                    val pinnedIconTint = if (pinnedStyleTokens.isLightCanvas) colors.labelPrimary else Color.White
                    AppleArtistCircleButton(
                        size = AppleMusicTokens.TopBarPinnedSecondarySize,
                        containerColor = pinnedStyleTokens.topBarCircleBg,
                        onClick = showArtistBioAction,
                    ) {
                        Text(
                            text = "i",
                            style = typo.callout.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                            ),
                            color = pinnedIconTint,
                        )
                    }
                    AppleArtistCircleButton(
                        size = AppleMusicTokens.TopBarPinnedPrimarySize,
                        containerColor = pinnedStyleTokens.artistPlayCircleBg,
                        onClick = playArtistAction,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = "Play Artist",
                            tint = pinnedStyleTokens.artistPlayCircleIconTint,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    AppleArtistCircleButton(
                        size = 38.dp,
                        containerColor = pinnedStyleTokens.topBarCircleBg,
                        onClick = { onToggleFollowArtist(composer) },
                    ) {
                        Icon(
                            painter = painterResource(if (isFollowing) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty),
                            contentDescription = if (isFollowing) "Unfollow Artist" else "Follow Artist",
                            tint = if (isFollowing) colors.accentPink else pinnedIconTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Right: Share (fades out & removed when scrolled) + ⋮ button
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (shareButtonAlpha > 0.02f) {
                    Box(modifier = Modifier.graphicsLayer { alpha = shareButtonAlpha }) {
                        AppleArtistCircleButton(
                            size = 40.dp,
                            containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                            onClick = { onMessage("Shared ${composer.name}") },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = "Share Artist",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Box {
                        AppleArtistCircleButton(
                            size = 40.dp,
                            containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                            onClick = { showArtistMenu = true },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more),
                                contentDescription = "Artist Options",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        val menuTokens = LocalClassicalStyleTokens.current
                        DropdownMenu(
                            expanded = showArtistMenu,
                            onDismissRequest = { showArtistMenu = false },
                            containerColor = colors.darkMenuSurface,
                            shape = RoundedCornerShape(menuTokens.sheetCornerRadius.coerceAtMost(20.dp)),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Switch to Classical Style", style = typo.body, color = Color.White) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                                },
                                onClick = {
                                    showArtistMenu = false
                                    onSetArtistPageStyle(ArtistPageStyle.CLASSICAL)
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Top Bar: ${uiState.scrollTopBarMode.label}",
                                        style = typo.body,
                                        color = Color.White,
                                    )
                                },
                                trailingIcon = {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                                },
                                onClick = {
                                    showArtistMenu = false
                                    val modes = ScrollTopBarMode.entries
                                    val next = modes[(modes.indexOf(uiState.scrollTopBarMode) + 1) % modes.size]
                                    onSetScrollTopBarMode(next)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (isFollowing) "Unfollow Artist" else "Follow Artist", style = typo.body, color = Color.White) },
                                trailingIcon = {
                                    ClassicalMenuIcon(
                                        if (isFollowing) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
                                        tint = if (isFollowing) colors.accentPink else Color.White,
                                    )
                                },
                                onClick = {
                                    showArtistMenu = false
                                    onToggleFollowArtist(composer)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Artist Info", style = typo.body, color = Color.White) },
                                trailingIcon = { ClassicalMenuIcon(R.drawable.ic_player_info, tint = Color.White) },
                                onClick = {
                                    showArtistMenu = false
                                    showArtistBioAction()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

@Composable
private fun AppleArtistCircleButton(
    size: androidx.compose.ui.unit.Dp,
    containerColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ClassicalArtistDetailScreen(
    composer: Composer,
    uiState: AppUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onPlayPlaylist: (ClassicalPlaylist) -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onToggleFollowArtist: (Composer) -> Unit,
    onSetArtistPageStyle: (ArtistPageStyle) -> Unit,
    onShowEditorial: (String, String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val liveTopSongs = uiState.loadedArtistTopSongs[composer.id].orEmpty()
    val liveAlbums = uiState.loadedArtistAlbums[composer.id].orEmpty()
    val isLoadingArtist = uiState.loadingArtistIds.contains(composer.id)
    val composerRecordings = (liveAlbums + uiState.allRecordings.filter {
        it.composerId == composer.id || it.composerName.equals(composer.name, ignoreCase = true)
    }).distinctBy { it.id }
    val featuredPl = composer.featuredPlaylistId?.let { id -> uiState.allPlaylists.find { it.id == id } }
    val isFollowing = uiState.followedArtists.any { it.id == composer.id }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "cl_comp_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(390.dp),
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
                                style = typo.largeTitleSerif,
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
                        if (liveTopSongs.isNotEmpty()) {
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
                item(key = "cl_play_bar") {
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
                item(key = "cl_loading") {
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
                item(key = "cl_top_songs_hdr") {
                    Spacer(Modifier.height(8.dp))
                    ClassicalSectionHeading("Top Songs", showChevron = false)
                }
                itemsIndexed(liveTopSongs, key = { _, t -> "cl_song_${t.id}" }) { idx, track ->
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
                item(key = "cl_editors_choice") {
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

            if (composerRecordings.isNotEmpty()) {
                item(key = "cl_recs_hdr") {
                    Spacer(Modifier.height(12.dp))
                    ClassicalSectionHeading(title = "Recordings", showChevron = false)
                }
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

        // Translucent overlay top bar (Back + Style Switcher pill)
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
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable { onSetArtistPageStyle(ArtistPageStyle.APPLE_MUSIC) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Classical Style ⇄",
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
    onPlayTracks: (List<MovementTrack>, Int) -> Unit = { _, idx -> onPlayTrackIndex(idx) },
    onToggleLibrary: () -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onTraitClick: (AudioTrait) -> Unit,
    onOpenBooklet: () -> Unit,
    onShowEditorial: (String, String) -> Unit = { _, _ -> },
    onNavigate: (ClassicalRoute) -> Unit,
    onSetAlbumPageStyle: (AlbumPageStyle) -> Unit = {},
    onSetScrollTopBarMode: (ScrollTopBarMode) -> Unit = {},
    onMessage: (String) -> Unit,
    onDetailChromeColorChange: (Color?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.albumPageStyle == AlbumPageStyle.APPLE_MUSIC) {
        AppleMusicAlbumDetailScreen(
            recording = recording,
            uiState = uiState,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onBack = onBack,
            onPlayTrackIndex = onPlayTrackIndex,
            onPlayTracks = onPlayTracks,
            onToggleLibrary = onToggleLibrary,
            onToggleFavoriteTrack = onToggleFavoriteTrack,
            onPlayNext = onPlayNext,
            onTraitClick = onTraitClick,
            onOpenBooklet = onOpenBooklet,
            onShowEditorial = onShowEditorial,
            onNavigate = onNavigate,
            onSetAlbumPageStyle = onSetAlbumPageStyle,
            onSetScrollTopBarMode = onSetScrollTopBarMode,
            onMessage = onMessage,
            onDetailChromeColorChange = onDetailChromeColorChange,
            modifier = modifier,
        )
    } else {
        LaunchedEffect(Unit) {
            onDetailChromeColorChange(null)
        }
        ClassicalAlbumDetailScreen(
            recording = recording,
            uiState = uiState,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            onBack = onBack,
            onPlayTrackIndex = onPlayTrackIndex,
            onToggleLibrary = onToggleLibrary,
            onToggleFavoriteTrack = onToggleFavoriteTrack,
            onPlayNext = onPlayNext,
            onTraitClick = onTraitClick,
            onOpenBooklet = onOpenBooklet,
            onNavigate = onNavigate,
            onSetAlbumPageStyle = onSetAlbumPageStyle,
            onMessage = onMessage,
            modifier = modifier,
        )
    }
}

@Composable
private fun ShuffleVectorIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p1 = Path().apply {
            moveTo(w * 0.14f, h * 0.28f)
            lineTo(w * 0.34f, h * 0.28f)
            lineTo(w * 0.66f, h * 0.72f)
            lineTo(w * 0.86f, h * 0.72f)
        }
        val p2 = Path().apply {
            moveTo(w * 0.14f, h * 0.72f)
            lineTo(w * 0.34f, h * 0.72f)
            lineTo(w * 0.66f, h * 0.28f)
            lineTo(w * 0.86f, h * 0.28f)
        }
        val arrowTop = Path().apply {
            moveTo(w * 0.74f, h * 0.16f)
            lineTo(w * 0.88f, h * 0.28f)
            lineTo(w * 0.74f, h * 0.40f)
        }
        val arrowBottom = Path().apply {
            moveTo(w * 0.74f, h * 0.60f)
            lineTo(w * 0.88f, h * 0.72f)
            lineTo(w * 0.74f, h * 0.84f)
        }
        drawPath(p1, color = tint, style = stroke)
        drawPath(p2, color = tint, style = stroke)
        drawPath(arrowTop, color = tint, style = stroke)
        drawPath(arrowBottom, color = tint, style = stroke)
    }
}

@Composable
private fun AppleMusicAlbumDetailScreen(
    recording: Recording,
    uiState: AppUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayTrackIndex: (Int) -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleFavoriteTrack: (String) -> Unit,
    onPlayNext: (MovementTrack) -> Unit,
    onTraitClick: (AudioTrait) -> Unit,
    onOpenBooklet: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onShowEditorial: (String, String) -> Unit,
    onSetAlbumPageStyle: (AlbumPageStyle) -> Unit,
    onSetScrollTopBarMode: (ScrollTopBarMode) -> Unit,
    onMessage: (String) -> Unit,
    onDetailChromeColorChange: (Color?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val albumPageStyleTokens = LocalClassicalStyleTokens.current
    val bodyIsLight = false
    val bodyPrimaryText = Color.White
    val bodySecondaryText = Color.White.copy(alpha = 0.58f)
    val bodyNumberText = Color.White.copy(alpha = 0.50f)
    val bodyDividerColor = Color.White.copy(alpha = 0.12f)
    val inLibrary = uiState.libraryRecordingIds.contains(recording.id)
    var showTopMore by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val posterSize = AppleMusicTokens.albumPosterSize(config.screenWidthDp)
    var albumMotionPoster by remember(recording.id, uiState.animatedArtEnabled) {
        mutableStateOf(
            if (uiState.animatedArtEnabled) {
                AppleMotionPosterClient.peekCached(
                    title = recording.tracks.firstOrNull()?.title ?: recording.title,
                    artist = recording.artists,
                    album = recording.title,
                    albumId = recording.id,
                )
            } else null,
        )
    }
    LaunchedEffect(recording.id, recording.tracks.size, uiState.animatedArtEnabled) {
        albumMotionPoster = if (uiState.animatedArtEnabled) {
            AppleMotionPosterClient.resolve(
                title = recording.tracks.firstOrNull()?.title ?: recording.title,
                artist = recording.artists,
                album = recording.title,
                albumId = recording.id,
            )
        } else null
    }
    val albumMotionUrl = albumMotionPoster?.tallMp4Url ?: albumMotionPoster?.squareMp4Url
    val useFullBleedAlbumMotion = uiState.animatedArtEnabled && !albumMotionUrl.isNullOrBlank()
    val albumMotionHeroHeightDp = (config.screenWidthDp * 1.44f).dp.coerceIn(520.dp, 620.dp)
    val effectiveAlbumArt = remember(recording.artwork, albumMotionPoster?.canonicalArtworkUrl) {
        val canonical = albumMotionPoster?.canonicalArtworkUrl
        if (!canonical.isNullOrBlank()) recording.artwork.copy(uri = canonical) else recording.artwork
    }
    val extracted = rememberExtractedBackdropPalette(effectiveAlbumArt)
    val albumChromeTint = lerp(extracted.scrimBottom, Color.Black, 0.24f)
    LaunchedEffect(albumChromeTint) {
        onDetailChromeColorChange(albumChromeTint)
    }
    val coverPastPx = with(density) { (AppleMusicTokens.AlbumHeaderTopPadding + posterSize + 36.dp).toPx() }
    val actionRowPastPx = with(density) { (AppleMusicTokens.AlbumHeaderTopPadding + posterSize + 185.dp).toPx() }

    val scrollPx by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) actionRowPastPx * 1.5f
            else listState.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val isPastCover by remember { derivedStateOf { scrollPx >= coverPastPx } }
    val isPastActions by remember { derivedStateOf { scrollPx >= actionRowPastPx } }
    val pinnedControlsAlpha by remember {
        derivedStateOf {
            if (uiState.scrollTopBarMode != ScrollTopBarMode.PINNED_CONTROLS) 0f
            else if (isPastActions) 1f
            else 0f
        }
    }
    val shareAlpha = if (pinnedControlsAlpha > 0.5f) 0f else 1f

    val albumScrolledBarColor = if (bodyIsLight) albumPageStyleTokens.pageCanvas else extracted.scrimBottom
    val albumTopBarBgColor = when (uiState.scrollTopBarMode) {
        ScrollTopBarMode.FLOATING_ONLY -> Color.Transparent
        ScrollTopBarMode.SOLID_BAR -> if (isPastCover) albumScrolledBarColor else Color.Transparent
        ScrollTopBarMode.PINNED_CONTROLS -> if (isPastActions) albumScrolledBarColor else Color.Transparent
    }

    val totalDurationMs = remember(recording.tracks) { recording.tracks.sumOf { it.durationMs } }
    val totalMinutes = ((totalDurationMs + 30_000L) / 60_000L).coerceAtLeast(1L)
    val genreLabel = remember(recording) {
        recording.catalogNumber.takeIf { it.isNotBlank() && it.length <= 24 } ?: "Music"
    }
    val shuffleAction = {
        if (recording.tracks.isNotEmpty()) {
            onPlayTracks(recording.tracks.shuffled(), 0)
        } else {
            onPlayTrackIndex(0)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (bodyIsLight) {
                    Modifier.background(albumPageStyleTokens.pageCanvas)
                } else {
                    Modifier.background(
                        if (useFullBleedAlbumMotion) {
                            // 1:1 Apple Music tinted deep album canvas below motion hero (zero horizontal cutoff seam)
                            Brush.verticalGradient(
                                0.00f to extracted.scrimBottom,
                                0.68f to extracted.scrimBottom,
                                1.00f to lerp(extracted.scrimBottom, Color.Black, 0.32f),
                            )
                        } else {
                            Brush.verticalGradient(
                                0.00f to extracted.dominantDeep,
                                0.46f to extracted.scrimBottom,
                                0.78f to Color(0xFF0A0A0C),
                                1.00f to Color.Black,
                            )
                        },
                    )
                },
            ),
    ) {
        // 1:1 Apple Music full-bleed motion hero for albums with editorialVideo (e.g. folklore)
        if (useFullBleedAlbumMotion) {
            val heroCollapsePx = with(density) { (albumMotionHeroHeightDp * 0.78f).toPx() }
            val heroFade = (1f - (scrollPx / heroCollapsePx)).coerceIn(0f, 1f)
            var albumVideoReady by remember(albumMotionUrl) { mutableStateOf(false) }
            val albumVeilAlpha by animateFloatAsState(
                targetValue = if (albumVideoReady) 0f else 1f,
                animationSpec = tween(durationMillis = AppleMusicTokens.MotionVideoFadeInMs),
                label = "albumMotionVeilAlpha",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(albumMotionHeroHeightDp)
                    .graphicsLayer {
                        translationY = -scrollPx * 0.30f
                        alpha = heroFade
                    },
            ) {
                val motionPreviewPalette = remember(effectiveAlbumArt, albumMotionPoster?.previewFrameUrl) {
                    val preview = albumMotionPoster?.previewFrameUrl
                    if (!preview.isNullOrBlank()) effectiveAlbumArt.copy(uri = preview) else effectiveAlbumArt
                }
                // Permanent static cover base + 3:4 previewFrame underneath so TextureView can never expose a black void or 1:1->3:4 jump
                ClassicalArtwork(
                    palette = effectiveAlbumArt,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                    monogramSizeSp = 64,
                )
                if (motionPreviewPalette.uri != effectiveAlbumArt.uri) {
                    ClassicalArtwork(
                        palette = motionPreviewPalette,
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(0.dp),
                        showMonogram = false,
                    )
                }
                MotionPosterVideo(
                    videoUrl = albumMotionUrl!!,
                    isActive = heroFade > 0.12f,
                    onFirstFrameRendered = { albumVideoReady = it },
                    modifier = Modifier.fillMaxSize(),
                )
                if (albumVeilAlpha > 0.005f) {
                    ClassicalArtwork(
                        palette = motionPreviewPalette,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = albumVeilAlpha },
                        shape = RoundedCornerShape(0.dp),
                        showMonogram = false,
                    )
                }
                // 6-stop chroma-preserving ease-out scrim (smooth on light pastel covers like Lover)
                val albumMidHue = lerp(extracted.vibrantTop, extracted.scrimBottom, 0.56f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color.Black.copy(alpha = 0.18f),
                                0.30f to Color.Transparent,
                                0.46f to albumMidHue.copy(alpha = 0.18f),
                                0.62f to albumMidHue.copy(alpha = 0.48f),
                                0.78f to extracted.scrimBottom.copy(alpha = 0.80f),
                                0.92f to extracted.scrimBottom.copy(alpha = 0.96f),
                                1.00f to extracted.scrimBottom,
                            ),
                        ),
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 170.dp),
        ) {
            item(key = "am_album_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (bodyIsLight) {
                                Modifier.background(
                                    Brush.verticalGradient(
                                        0.00f to extracted.dominantDeep,
                                        0.78f to extracted.scrimBottom,
                                        1.00f to extracted.scrimBottom,
                                    ),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .statusBarsPadding()
                        .padding(
                            top = if (useFullBleedAlbumMotion) (albumMotionHeroHeightDp * 0.64f) else AppleMusicTokens.AlbumHeaderTopPadding,
                            start = 20.dp,
                            end = 20.dp,
                            bottom = 14.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!useFullBleedAlbumMotion) {
                        ClassicalArtwork(
                            palette = effectiveAlbumArt,
                            modifier = Modifier
                                .size(posterSize)
                                .shadow(AppleMusicTokens.AlbumPosterElevation, RoundedCornerShape(AppleMusicTokens.AlbumPosterCornerRadius)),
                            shape = RoundedCornerShape(AppleMusicTokens.AlbumPosterCornerRadius),
                            monogramSizeSp = 52,
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                    val albumTitleAnnotated = remember(recording.title, recording.isExplicit) {
                        buildAnnotatedString {
                            append(recording.title)
                            if (recording.isExplicit) {
                                append(" ")
                                appendInlineContent("explicit", "[E]")
                            }
                        }
                    }
                    val albumExplicitInline = remember {
                        mapOf(
                            "explicit" to InlineTextContent(
                                Placeholder(
                                    width = 17.sp,
                                    height = 17.sp,
                                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                                )
                            ) {
                                ExplicitBadge(sizeDp = 16.dp, fontSizeSp = 10f)
                            }
                        )
                    }
                    Text(
                        text = albumTitleAnnotated,
                        inlineContent = if (recording.isExplicit) albumExplicitInline else emptyMap(),
                        style = typo.title2BoldSerif.copy(
                            fontFamily = typo.title2.fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            lineHeight = 27.sp,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = recording.artists,
                        style = typo.title3.copy(fontSize = 18.sp, fontWeight = FontWeight.Normal),
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.classicalRowPress {
                            onNavigate(ClassicalRoute.ComposerDetail(recording.composerId))
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.classicalRowPress {
                            onTraitClick(recording.traits.firstOrNull() ?: AudioTrait.LOSSLESS)
                        },
                    ) {
                        Text(
                            text = "$genreLabel · ${recording.year}",
                            style = typo.footnote.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.62f),
                        )
                        if (recording.traits.contains(AudioTrait.LOSSLESS) || recording.traits.contains(AudioTrait.HI_RES_LOSSLESS)) {
                            Text(
                                text = " · ",
                                style = typo.footnote.copy(fontSize = 12.sp),
                                color = Color.White.copy(alpha = 0.62f),
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_audio_trait_lossless),
                                contentDescription = "Lossless",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Lossless",
                                style = typo.footnote.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.62f),
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    // Exact Apple Music 3-button action row: [ Shuffle ] [ White ▶ Play ] [ + ]
                    val albumStyleTokens = LocalClassicalStyleTokens.current
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppleArtistCircleButton(
                            size = 46.dp,
                            containerColor = albumStyleTokens.albumSideButtonBg,
                            onClick = shuffleAction,
                        ) {
                            ShuffleVectorIcon(
                                tint = albumStyleTokens.albumSideButtonTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (albumStyleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE) {
                            FilledTonalButton(
                                onClick = { onPlayTrackIndex(0) },
                                modifier = Modifier
                                    .width(164.dp)
                                    .height(46.dp),
                                shape = RoundedCornerShape(albumStyleTokens.albumPlayButtonCornerRadius),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = albumStyleTokens.albumPlayButtonBg,
                                    contentColor = albumStyleTokens.albumPlayButtonContentColor,
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_play),
                                    contentDescription = "Play",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Play",
                                    style = typo.headlineBold.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(164.dp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(albumStyleTokens.albumPlayButtonCornerRadius))
                                    .background(albumStyleTokens.albumPlayButtonBg)
                                    .classicalPressScale(targetScale = 0.95f, haptic = true, onClick = { onPlayTrackIndex(0) }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_play),
                                        contentDescription = "Play",
                                        tint = albumStyleTokens.albumPlayButtonContentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Play",
                                        style = typo.headlineBold.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                        color = albumStyleTokens.albumPlayButtonContentColor,
                                    )
                                }
                            }
                        }
                        AppleArtistCircleButton(
                            size = 46.dp,
                            containerColor = albumStyleTokens.albumSideButtonBg,
                            onClick = onToggleLibrary,
                        ) {
                            Icon(
                                painter = painterResource(if (inLibrary) R.drawable.ic_added_to_library else R.drawable.ic_add),
                                contentDescription = if (inLibrary) "In Library" else "Add to Library",
                                tint = if (inLibrary) colors.accentPink else albumStyleTokens.albumSideButtonTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (recording.editorialNotes.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        val blurbFadeBg = if (useFullBleedAlbumMotion) extracted.scrimBottom else lerp(extracted.scrimBottom, Color(0xFF0A0A0C), 0.38f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress { onShowEditorial(recording.title, recording.editorialNotes) },
                        ) {
                            Text(
                                text = recording.editorialNotes,
                                style = typo.subhead.copy(fontSize = 14.sp, lineHeight = 19.sp),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .background(
                                        Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.32f to blurbFadeBg.copy(alpha = 0.94f),
                                                1.0f to blurbFadeBg,
                                            )
                                        )
                                    )
                                    .padding(start = 26.dp),
                            ) {
                                Text(
                                    text = "MORE",
                                    style = typo.footnote.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.14f),
                )
            }

            if (recording.tracks.isEmpty() && uiState.loadingRecordingIds.contains(recording.id)) {
                item(key = "am_rec_loading") {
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
                        Text("Loading tracks…", style = typo.subhead, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }

            val hasMultipleDiscs = recording.tracks.map { it.discNumber }.distinct().size > 1
            val perDiscTrackNumbers = buildList {
                var currentDisc = -1
                var count = 0
                for (t in recording.tracks) {
                    if (t.discNumber != currentDisc) {
                        currentDisc = t.discNumber
                        count = 1
                    } else {
                        count++
                    }
                    add(count)
                }
            }
            itemsIndexed(recording.tracks, key = { _, t -> "am_${t.id}" }) { idx, track ->
                val isActive = track.id == currentTrackId
                var showTrackMenu by remember { mutableStateOf(false) }
                val showArtistSubtitle = track.artists.isNotBlank() &&
                    !track.artists.equals(recording.artists, ignoreCase = true)
                val showDiscHeader = hasMultipleDiscs && (idx == 0 || recording.tracks[idx - 1].discNumber != track.discNumber)
                if (showDiscHeader) {
                    Text(
                        text = "Disc ${track.discNumber}",
                        style = typo.headlineBold.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = bodyPrimaryText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = if (idx == 0) 14.dp else 22.dp,
                                bottom = 6.dp,
                            ),
                    )
                }
                val displayNumber = if (hasMultipleDiscs) perDiscTrackNumbers.getOrElse(idx) { idx + 1 } else idx + 1
                val trackTitleAnnotated = remember(track.title, track.isExplicit) {
                    buildAnnotatedString {
                        append(track.title)
                        if (track.isExplicit) {
                            append(" ")
                            appendInlineContent("explicit", "[E]")
                        }
                    }
                }
                val trackExplicitInline = remember {
                    mapOf(
                        "explicit" to InlineTextContent(
                            Placeholder(
                                width = 15.sp,
                                height = 15.sp,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                            )
                        ) {
                            ExplicitBadge(sizeDp = 14.dp, fontSizeSp = 9f)
                        }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AppleMusicTokens.TrackRowMinHeight)
                        .classicalRowPress { onPlayTrackIndex(idx) }
                        .padding(
                            start = AppleMusicTokens.TrackRowHorizontalStart,
                            end = AppleMusicTokens.TrackRowHorizontalEnd,
                            top = AppleMusicTokens.TrackRowVerticalPad,
                            bottom = AppleMusicTokens.TrackRowVerticalPad,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.width(AppleMusicTokens.TrackNumberWidth), contentAlignment = Alignment.CenterStart) {
                        if (isActive) {
                            DancingEqualizerBars(isPlaying = isPlaying, tint = colors.accentPink)
                        } else {
                            Text(
                                text = "$displayNumber",
                                style = typo.subhead.copy(fontSize = 15.sp),
                                color = bodyNumberText,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trackTitleAnnotated,
                            inlineContent = if (track.isExplicit) trackExplicitInline else emptyMap(),
                            style = typo.callout.copy(fontSize = 16.sp, fontWeight = FontWeight.Normal),
                            color = if (isActive) colors.accentPink else bodyPrimaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showArtistSubtitle) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = track.artists,
                                style = typo.footnote.copy(fontSize = 13.sp),
                                color = bodySecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box {
                        ClassicalPressIconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(AppleMusicTokens.TrackOverflowSize)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more),
                                contentDescription = "Track options",
                                tint = bodySecondaryText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        val isFav = uiState.favoriteTrackIds.contains(track.id)
                        ClassicalContextMenu(
                            expanded = showTrackMenu,
                            onDismissRequest = { showTrackMenu = false },
                            forceDark = true,
                        ) {
                            ClassicalContextMenuItem(
                                label = if (isFav) "Undo Favorite" else "Favorite",
                                iconRes = if (isFav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
                                forceDark = true,
                                accentTint = if (isFav) colors.accentPink else null,
                                onClick = { showTrackMenu = false; onToggleFavoriteTrack(track.id) },
                            )
                            ClassicalContextMenuDivider(forceDark = true)
                            ClassicalContextMenuItem(
                                label = "Play Next",
                                iconRes = R.drawable.ic_play_next,
                                forceDark = true,
                                onClick = { showTrackMenu = false; onPlayNext(track); onMessage("Playing next") },
                            )
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 46.dp, end = 20.dp),
                    thickness = 0.5.dp,
                    color = bodyDividerColor,
                )
            }

            if (recording.tracks.isNotEmpty()) {
                item(key = "am_album_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_audio_trait_apple_digital_master),
                                contentDescription = "Apple Digital Master",
                                tint = bodySecondaryText,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Apple Digital Master",
                                style = typo.footnote.copy(fontSize = 14.sp),
                                color = bodySecondaryText,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        val copyrightLine = recording.recordLabel
                            .takeIf { it.isNotBlank() && !it.equals("Apple Music", ignoreCase = true) }
                            ?.let { if (it.startsWith("℗")) it else "℗ ${recording.year} $it" }
                            ?: "℗ ${recording.year} ${recording.artists}"
                        Text(
                            text = recording.releaseDateLabel.ifBlank { "${recording.year}" },
                            style = typo.footnote.copy(fontSize = 13.sp),
                            color = bodySecondaryText,
                        )
                        Text(
                            text = "${recording.tracks.size} ${if (recording.tracks.size == 1) "song" else "songs"}, $totalMinutes ${if (totalMinutes == 1L) "minute" else "minutes"}",
                            style = typo.footnote.copy(fontSize = 13.sp),
                            color = bodySecondaryText,
                        )
                        Text(
                            text = copyrightLine,
                            style = typo.footnote.copy(fontSize = 13.sp),
                            color = bodySecondaryText,
                        )
                    }
                }
            }
        }

        // Top Bar (Pinned Controls / Solid Bar / Floating Only — zero muddy half-fade!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(albumTopBarBgColor)
                .statusBarsPadding()
                .height(AppleMusicTokens.TopBarHeight)
                .padding(horizontal = AppleMusicTokens.TopBarHorizontalPadding),
        ) {
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                AppleArtistCircleButton(
                    size = 40.dp,
                    containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                    onClick = onBack,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (pinnedControlsAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            alpha = pinnedControlsAlpha
                            val s = 0.88f + 0.12f * pinnedControlsAlpha
                            scaleX = s
                            scaleY = s
                        },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppleArtistCircleButton(
                        size = 38.dp,
                        containerColor = Color(0xFF28282D).copy(alpha = 0.90f),
                        onClick = shuffleAction,
                    ) {
                        ShuffleVectorIcon(tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    AppleArtistCircleButton(
                        size = 46.dp,
                        containerColor = Color.White,
                        onClick = { onPlayTrackIndex(0) },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play),
                            contentDescription = "Play",
                            tint = Color(0xFF0A0A0C),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    AppleArtistCircleButton(
                        size = 38.dp,
                        containerColor = Color(0xFF28282D).copy(alpha = 0.90f),
                        onClick = onToggleLibrary,
                    ) {
                        Icon(
                            painter = painterResource(if (inLibrary) R.drawable.ic_added_to_library else R.drawable.ic_add),
                            contentDescription = "Library",
                            tint = if (inLibrary) colors.accentPink else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (shareAlpha > 0.02f) {
                    Box(modifier = Modifier.graphicsLayer { alpha = shareAlpha }) {
                        AppleArtistCircleButton(
                            size = 40.dp,
                            containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                            onClick = { onMessage("Shared ${recording.title}") },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = "Share Album",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Box {
                    AppleArtistCircleButton(
                        size = 40.dp,
                        containerColor = Color(0xFF222226).copy(alpha = 0.78f),
                        onClick = { showTopMore = true },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more),
                            contentDescription = "Album Options",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    val albumMenuTokens = LocalClassicalStyleTokens.current
                    DropdownMenu(
                        expanded = showTopMore,
                        onDismissRequest = { showTopMore = false },
                        containerColor = colors.darkMenuSurface,
                        shape = RoundedCornerShape(albumMenuTokens.sheetCornerRadius.coerceAtMost(20.dp)),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Switch to Classical Style", style = typo.body, color = Color.White) },
                            trailingIcon = {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                            },
                            onClick = {
                                showTopMore = false
                                onSetAlbumPageStyle(AlbumPageStyle.CLASSICAL)
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Top Bar: ${uiState.scrollTopBarMode.label}",
                                    style = typo.body,
                                    color = Color.White,
                                )
                            },
                            trailingIcon = {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                            },
                            onClick = {
                                showTopMore = false
                                val modes = ScrollTopBarMode.entries
                                val next = modes[(modes.indexOf(uiState.scrollTopBarMode) + 1) % modes.size]
                                onSetScrollTopBarMode(next)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (inLibrary) "Remove from Library" else "Add to Library", style = typo.body, color = Color.White) },
                            trailingIcon = { ClassicalMenuIcon(if (inLibrary) R.drawable.ic_menu_checkmark else R.drawable.ic_add, tint = Color.White) },
                            onClick = { showTopMore = false; onToggleLibrary() },
                        )
                        if (recording.booklet != null) {
                            DropdownMenuItem(
                                text = { Text("View Album Booklet", style = typo.body, color = Color.White) },
                                trailingIcon = { ClassicalMenuIcon(R.drawable.ic_booklet_menu, tint = Color.White) },
                                onClick = { showTopMore = false; onOpenBooklet() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Go to Artist", style = typo.body, color = Color.White) },
                            trailingIcon = { ClassicalMenuIcon(R.drawable.ic_composers_small, tint = Color.White) },
                            onClick = { showTopMore = false; onNavigate(ClassicalRoute.ComposerDetail(recording.composerId)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassicalAlbumDetailScreen(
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
    onSetAlbumPageStyle: (AlbumPageStyle) -> Unit = {},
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
                        text = { Text("Switch to Apple Music Style ⇄", style = typo.body, color = colors.labelPrimary) },
                        onClick = {
                            showTopMore = false
                            onSetAlbumPageStyle(AlbumPageStyle.APPLE_MUSIC)
                        },
                    )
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
                        .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
                        if (isActive) {
                            DancingEqualizerBars(isPlaying = isPlaying, tint = colors.accentPink)
                        } else {
                            Text(
                                text = "${idx + 1}",
                                style = typo.footnote,
                                color = colors.labelTertiary,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = typo.callout,
                            color = if (isActive) colors.accentPink else colors.labelPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(1.dp))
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
                        ClassicalPressIconButton(onClick = { showTrackMenu = true }, modifier = Modifier.size(40.dp)) {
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


@Composable
private fun ExplicitBadge(
    sizeDp: Dp = 15.dp,
    fontSizeSp: Float = 9.5f,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.56f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "E",
            color = Color(0xFF141016),
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = fontSizeSp.sp,
            maxLines = 1,
        )
    }
}
