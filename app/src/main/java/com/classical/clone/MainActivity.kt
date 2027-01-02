package com.classical.clone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.classical.clone.data.PlayerTabMode
import com.classical.clone.data.backup.RestoreMode
import com.classical.clone.ui.components.AudioTraitInfoSheet
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.EditorialNotesModalSheet
import com.classical.clone.ui.screens.AlbumBookletScreen
import com.classical.clone.ui.screens.AudioQualitySettingsScreen
import com.classical.clone.ui.screens.AddToPlaylistDialog
import com.classical.clone.ui.screens.DownloadsManagerScreen
import com.classical.clone.ui.screens.EqualizerSettingsScreen
import com.classical.clone.ui.screens.UserPlaylistDetailScreen
import com.classical.clone.ui.screens.BrowseCategoryListScreen
import com.classical.clone.ui.screens.ClassicalMiniPlayer
import com.classical.clone.ui.screens.ComposerDetailScreen
import com.classical.clone.ui.screens.ExpandedNowPlayingOverlay
import com.classical.clone.ui.screens.HomeScreen
import com.classical.clone.ui.screens.LibraryScreen
import com.classical.clone.ui.screens.LibrarySubListScreen
import com.classical.clone.ui.screens.PlaylistDetailScreen
import com.classical.clone.ui.screens.RecordingDetailScreen
import com.classical.clone.ui.screens.SearchScreen
import com.classical.clone.ui.screens.SeeAllRecordingsScreen
import com.classical.clone.ui.screens.SettingsScreen
import com.classical.clone.ui.screens.WorkDetailScreen
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.ClassicalTheme
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalStyleTokens
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.HorizontalDivider
import com.classical.clone.ui.theme.LocalClassicalTypography
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape

private val SheetDragRoundedShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClassicalCloneRoot()
        }
    }
}

@Composable
private fun ClassicalCloneRoot(
    vm: ClassicalAppViewModel = viewModel(),
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val playback by vm.playbackState.collectAsStateWithLifecycle()
    val outputRoute by vm.outputRoute.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) vm.exportLibraryBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) vm.prepareImportLibraryBackup(uri)
    }
    val scope = rememberCoroutineScope()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        vm.onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        vm.onPermissionResult(granted)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val requestLocalScan: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.scanLocalAudio()
        } else {
            permissionLauncher.launch(audioPermission)
        }
    }

    BackHandler(enabled = uiState.isPlayerExpanded || uiState.currentStack.size > 1 || uiState.isSearchActive) {
        vm.popBack()
    }

    ClassicalTheme(
        themeMode = uiState.themeMode,
        fontStyle = uiState.fontStyle,
        designStyle = uiState.designStyle,
    ) {
        val colors = LocalClassicalColors.current
        val styleTokens = LocalClassicalStyleTokens.current
        val view = LocalView.current
        val typo = LocalClassicalTypography.current
        val density = LocalDensity.current
        val route = uiState.currentRoute
        var activeDetailChromeColor by remember { mutableStateOf<Color?>(null) }
        var activeDetailLightStatusBar by remember { mutableStateOf(false) }
        LaunchedEffect(route) {
            if (route !is ClassicalRoute.ComposerDetail && route !is ClassicalRoute.RecordingDetail) {
                activeDetailChromeColor = null
                activeDetailLightStatusBar = false
            }
        }
        val isDarkOverlayScreen = uiState.isPlayerExpanded ||
            ((route is ClassicalRoute.ComposerDetail || route is ClassicalRoute.RecordingDetail) && !activeDetailLightStatusBar)
        LaunchedEffect(styleTokens.isLightCanvas, isDarkOverlayScreen, uiState.isPlayerExpanded, activeDetailChromeColor) {
            if (!view.isInEditMode) {
                val window = (view.context as? android.app.Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = styleTokens.isLightCanvas && !isDarkOverlayScreen
                    controller.isAppearanceLightNavigationBars = styleTokens.isLightCanvas && !uiState.isPlayerExpanded && activeDetailChromeColor == null
                }
            }
        }
        val hideChrome = route is ClassicalRoute.BookletViewer || route is ClassicalRoute.Settings || route is ClassicalRoute.AudioQualitySettings || uiState.isSearchActive

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
        ) {
            val screenHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val navBarBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
            val bottomBarPx = with(density) { styleTokens.bottomBarHeight.toPx() }
            val miniPlayerPx = with(density) { styleTokens.miniPlayerHeight.toPx() }
            // Sheet top edge travels strictly 0f (Expanded) <-> collapsedSheetY (exact Mini-Player top edge)
            val collapsedSheetY = (screenHeightPx - navBarBottomPx - bottomBarPx - miniPlayerPx).coerceAtLeast(1f)
            val flingThresholdPx = with(density) { ClassicalMotion.SheetFlingVelocityThreshold.toPx() }
            val sheetOffsetY = remember { Animatable(collapsedSheetY) }
            var isDraggingSheet by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.isPlayerExpanded, collapsedSheetY) {
                val target = if (uiState.isPlayerExpanded) 0f else collapsedSheetY
                if (!isDraggingSheet && sheetOffsetY.value != target) {
                    sheetOffsetY.animateTo(
                        targetValue = target,
                        animationSpec = ClassicalMotion.sheetSpring(),
                    )
                    if (!uiState.isPlayerExpanded) sheetOffsetY.snapTo(collapsedSheetY)
                }
            }

            // Deterministic rest-state guard: snap strictly to collapsedSheetY when collapsed & idle
            LaunchedEffect(uiState.isPlayerExpanded, isDraggingSheet, collapsedSheetY) {
                if (!uiState.isPlayerExpanded && !isDraggingSheet && !sheetOffsetY.isRunning && sheetOffsetY.value != collapsedSheetY) {
                    sheetOffsetY.snapTo(collapsedSheetY)
                }
            }

            AnimatedContent(
                targetState = route to uiState.currentStack.size,
                contentKey = { it.first },
                transitionSpec = {
                    val isPush = targetState.second >= initialState.second
                    if (isPush) {
                        (slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { it / 3 } +
                            fadeIn(animationSpec = tween(180))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { -it / 6 } +
                                fadeOut(animationSpec = tween(160)))
                    } else {
                        (slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { -it / 6 } +
                            fadeIn(animationSpec = tween(180))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { it / 3 } +
                                fadeOut(animationSpec = tween(150)))
                    }
                },
                label = "classicalRouteTransition",
            ) { (activeRoute, _) ->
            when (activeRoute) {
                ClassicalRoute.Root -> {
                    when (uiState.activeTab) {
                        RootTab.HOME -> HomeScreen(
                            uiState = uiState,
                            onNavigate = vm::navigate,
                            onPlayTracks = vm::playTracks,
                            onRefreshHome = vm::refreshHomeFeed,
                            onOpenSearch = { vm.selectTab(RootTab.SEARCH) },
                        )
                        RootTab.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            onNavigate = vm::navigate,
                            onRequestLocalScan = requestLocalScan,
                            onPlayTracks = vm::playTracks,
                        )
                        RootTab.SEARCH -> SearchScreen(
                            uiState = uiState,
                            onQueryChange = vm::setSearchQuery,
                            onCommitSearch = vm::commitSearchQuery,
                            onScopeChange = vm::setSearchScope,
                            onFilterChange = vm::setSearchResultFilter,
                            onSetActive = vm::setSearchActive,
                            onRemoveHistoryItem = vm::removeSearchHistoryItem,
                            onClearHistoryWithUndo = vm::clearSearchHistoryWithUndo,
                            onRestoreHistory = vm::restoreSearchHistory,
                            onRetrySearch = vm::retrySearch,
                            onNavigate = vm::navigate,
                            onOpenArtistByName = { name, art -> vm.openArtistByName(name, art) },
                            onPlayTrack = { trk -> vm.playTracks(listOf(trk), 0) },
                            onPlayNext = { trk ->
                                vm.playbackController.playNextInQueue(trk)
                                vm.showMessage("Playing next")
                            },
                            onAddToPlaylist = vm::openAddToPlaylist,
                            onStartTrackRadio = vm::startRadioFromTrack,
                            onStartArtistRadio = vm::startRadioFromArtist,
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                        )
                    }
                }
                is ClassicalRoute.ComposerDetail -> {
                    val comp = vm.findComposer(activeRoute.composerId)
                    if (comp != null) {
                        ComposerDetailScreen(
                            composer = comp,
                            uiState = uiState,
                            currentTrackId = playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onBack = { vm.popBack() },
                            onNavigate = vm::navigate,
                            onPlayPlaylist = vm::playPlaylist,
                            onPlayTracks = vm::playTracks,
                            onPlayNext = vm.playbackController::playNextInQueue,
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                            onToggleFollowArtist = vm::toggleFollowArtist,
                            onSetArtistPageStyle = vm::setArtistPageStyle,
                            onSetScrollTopBarMode = vm::setScrollTopBarMode,
                            onShowEditorial = vm::showEditorialSheet,
                            onMessage = vm::showMessage,
                            onDetailChromeColorChange = { activeDetailChromeColor = it },
                            onDetailLightStatusBarChange = { activeDetailLightStatusBar = it },
                        )
                    }
                }
                is ClassicalRoute.WorkDetail -> {
                    val work = vm.findWork(activeRoute.workId)
                    if (work != null) {
                        WorkDetailScreen(
                            work = work,
                            uiState = uiState,
                            onBack = { vm.popBack() },
                            onNavigate = vm::navigate,
                            onPlayRecording = { vm.playRecording(it, 0) },
                            onShowEditorial = vm::showEditorialSheet,
                        )
                    }
                }
                is ClassicalRoute.RecordingDetail -> {
                    val rec = vm.findRecording(activeRoute.recordingId)
                    if (rec != null) {
                        RecordingDetailScreen(
                            recording = rec,
                            uiState = uiState,
                            currentTrackId = playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onBack = { vm.popBack() },
                            onPlayTrackIndex = { idx -> vm.playRecording(rec, idx) },
                            onPlayTracks = vm::playTracks,
                            onSetAlbumPageStyle = vm::setAlbumPageStyle,
                            onSetScrollTopBarMode = vm::setScrollTopBarMode,
                            onToggleLibrary = { vm.toggleLibraryRecording(rec.id) },
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                            onPlayNext = vm.playbackController::playNextInQueue,
                            onTraitClick = vm::showAudioTraitSheet,
                            onOpenBooklet = { rec.booklet?.let(vm::openBooklet) },
                            onShowEditorial = vm::showEditorialSheet,
                            onNavigate = vm::navigate,
                            onMessage = vm::showMessage,
                            onDetailChromeColorChange = { activeDetailChromeColor = it },
                            onDetailLightStatusBarChange = { activeDetailLightStatusBar = it },
                        )
                    }
                }
                is ClassicalRoute.PlaylistDetail -> {
                    val pl = vm.findPlaylist(activeRoute.playlistId)
                    if (pl != null) {
                        PlaylistDetailScreen(
                            playlist = pl,
                            uiState = uiState,
                            currentTrackId = playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onBack = { vm.popBack() },
                            onPlayTracks = vm::playTracks,
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                            onPlayNext = vm.playbackController::playNextInQueue,
                            onShowEditorial = vm::showEditorialSheet,
                            onNavigate = vm::navigate,
                            onMessage = vm::showMessage,
                        )
                    }
                }
                is ClassicalRoute.UserPlaylistDetail -> {
                    val upl = vm.findUserPlaylist(activeRoute.playlistId)
                    if (upl != null) {
                        UserPlaylistDetailScreen(
                            playlist = upl,
                            currentTrackId = playback.currentTrack?.id,
                            onBack = { vm.popBack() },
                            onPlayTracks = vm::playTracks,
                            onShufflePlay = { vm.playUserPlaylist(upl.id, shuffled = true) },
                            onRename = { vm.renameUserPlaylist(upl.id, it) },
                            onDelete = { vm.deleteUserPlaylist(upl.id) },
                            onRemoveTrack = { vm.removeTrackFromPlaylist(upl.id, it) },
                            onMoveTrack = { from, to -> vm.moveTrackInPlaylist(upl.id, from, to) },
                            onReorderTracks = { ids -> vm.reorderPlaylistTracks(upl.id, ids) },
                            onDownloadPlaylist = { vm.downloadTrackList(upl.tracks, upl.name) },
                        )
                    }
                }
                is ClassicalRoute.LibraryCategoryList -> {
                    LibrarySubListScreen(
                        category = activeRoute.category,
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onSetFilter = vm::setLibraryFilter,
                        onSetSort = vm::setLibrarySort,
                        onNavigate = vm::navigate,
                        onBrowseCatalog = { vm.selectTab(RootTab.SEARCH) },
                        onCreateUserPlaylist = { vm.createUserPlaylist(it) },
                    )
                }
                is ClassicalRoute.BrowseCategoryList -> {
                    BrowseCategoryListScreen(
                        categoryId = activeRoute.categoryId,
                        title = activeRoute.title,
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onNavigate = vm::navigate,
                    )
                }
                is ClassicalRoute.SeeAllRecordings -> {
                    SeeAllRecordingsScreen(
                        title = activeRoute.title,
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onNavigate = vm::navigate,
                    )
                }
                ClassicalRoute.Settings -> {
                    SettingsScreen(
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onNavigate = vm::navigate,
                        onRequestLocalScan = requestLocalScan,
                        onSetAnimatedArt = vm::setAnimatedArt,
                        onSetThemeMode = vm::setThemeMode,
                        onSetDesignStyle = vm::setDesignStyle,
                        onSetFontStyle = vm::setFontStyle,
                        onSetArtistPageStyle = vm::setArtistPageStyle,
                        onSetAlbumPageStyle = vm::setAlbumPageStyle,
                        onSetDetailPageSurface = vm::setDetailPageSurface,
                        onSetPlayerArtworkStyle = vm::setPlayerArtworkStyle,
                        onSetScrollTopBarMode = vm::setScrollTopBarMode,
                        onSetCrossfadeSeconds = vm::setCrossfadeSeconds,
                        onSetMediaCacheCapMb = vm::setMediaCacheCapMb,
                        onClearMediaCache = vm::clearMediaCache,
                        onRefreshMediaCacheUsage = vm::refreshMediaCacheUsage,
                        playbackState = playback,
                        onSetSoundCheck = vm::setSoundCheckEnabled,
                        onSetPlaybackSpeed = vm::setPlaybackSpeed,
                        onSetSleepTimerMinutes = vm::setSleepTimerMinutes,
                        onSetSleepTimerEndOfTrack = vm::setSleepTimerEndOfTrack,
                        onCancelSleepTimer = vm::cancelSleepTimer,
                        onSetDownloadWifiOnly = vm::setDownloadWifiOnly,
                        onSetListenBrainzEnabled = vm::setListenBrainzEnabled,
                        onSaveListenBrainzToken = vm::testAndSaveListenBrainzToken,
                        onExportBackup = { exportBackupLauncher.launch("classical-library-backup.json") },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
                    )
                }
                ClassicalRoute.DownloadsManager -> {
                    DownloadsManagerScreen(
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onPlayTracks = vm::playTracks,
                        onCancelDownload = vm::cancelDownload,
                        onRemoveDownload = vm::removeDownloadedTrack,
                        onClearAllDownloads = vm::clearAllDownloads,
                        onRefreshStorage = vm::refreshOfflineStorageBytes,
                    )
                }
                ClassicalRoute.EqualizerSettings -> {
                    EqualizerSettingsScreen(
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onSetEqEnabled = vm::setEqEnabled,
                        onSelectPreset = vm::selectEqPreset,
                        onSetBand = vm::setEqBand,
                        onResetFlat = vm::resetEqFlat,
                    )
                }
                ClassicalRoute.AudioQualitySettings -> {
                    AudioQualitySettingsScreen(
                        uiState = uiState,
                        outputRoute = outputRoute,
                        onBack = { vm.popBack() },
                        onSetLossless = vm::setLosslessAudio,
                        onSetBitPerfectUsbDac = vm::setBitPerfectUsbDac,
                    )
                }
                is ClassicalRoute.BookletViewer -> {
                    AlbumBookletScreen(
                        booklet = activeRoute.booklet,
                        onBack = { vm.popBack() },
                    )
                }
            }
            }

            val expandFractionProvider = remember(collapsedSheetY) { { (1f - (sheetOffsetY.value / collapsedSheetY)).coerceIn(0f, 1f) } }

            // Docked 64dp Mini-Player sitting directly above the Bottom Navigation Bar
            if (!hideChrome) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = styleTokens.bottomBarHeight),
                ) {
                    ClassicalMiniPlayer(
                        playback = playback,
                        onExpand = { vm.openPlayer() },
                        onTogglePlay = vm.playbackController::togglePlayPause,
                        onNext = vm.playbackController::skipNext,
                        onPrev = vm.playbackController::skipPrevious,
                        overrideContainerColor = activeDetailChromeColor?.let { lerp(it, Color.White, 0.08f) },
                        overrideOnDark = activeDetailChromeColor != null,
                        onDragUpDelta = { delta ->
                            isDraggingSheet = true
                            scope.launch {
                                val next = (sheetOffsetY.value + delta).coerceIn(0f, collapsedSheetY)
                                sheetOffsetY.snapTo(next)
                            }
                        },
                        onDragUpEnd = { velY ->
                            isDraggingSheet = false
                            val shouldOpen = velY < -flingThresholdPx || sheetOffsetY.value < collapsedSheetY * 0.82f
                            if (shouldOpen) {
                                vm.openPlayer()
                                scope.launch {
                                    sheetOffsetY.animateTo(0f, animationSpec = ClassicalMotion.sheetSpring())
                                }
                            } else {
                                scope.launch {
                                    sheetOffsetY.animateTo(collapsedSheetY, animationSpec = ClassicalMotion.sheetSpring())
                                    sheetOffsetY.snapTo(collapsedSheetY)
                                }
                            }
                        },
                        onDragUpCancel = {
                            isDraggingSheet = false
                            scope.launch {
                                val target = if (uiState.isPlayerExpanded) 0f else collapsedSheetY
                                sheetOffsetY.animateTo(target, animationSpec = ClassicalMotion.sheetSpring())
                                if (!uiState.isPlayerExpanded) sheetOffsetY.snapTo(collapsedSheetY)
                            }
                        },
                    )
                }
            }

            // 1:1 Finger-Tracked Full-Screen Now Playing Sheet Overlay (zero-recomposition draw-phase morph)
            val sheetVisible by remember(uiState.isPlayerExpanded, isDraggingSheet, collapsedSheetY) {
                derivedStateOf { uiState.isPlayerExpanded || isDraggingSheet || sheetOffsetY.value < collapsedSheetY - 1.5f }
            }
            if (sheetVisible) {
                val handleSheetDragDelta: (Float) -> Unit = { dragAmount ->
                    isDraggingSheet = true
                    scope.launch {
                        val next = (sheetOffsetY.value + dragAmount).coerceIn(0f, collapsedSheetY)
                        sheetOffsetY.snapTo(next)
                    }
                }
                val handleSheetDragEnd: (Float) -> Unit = { velY ->
                    isDraggingSheet = false
                    val isOverlayTab = uiState.playerTabMode != PlayerTabMode.ARTWORK
                    val activeFlingThreshold = if (isOverlayTab) flingThresholdPx * 0.50f else flingThresholdPx
                    val activePosThreshold = if (isOverlayTab) ClassicalMotion.SheetPositionalThreshold * 0.55f else ClassicalMotion.SheetPositionalThreshold
                    val shouldDismiss = velY > activeFlingThreshold ||
                        sheetOffsetY.value > collapsedSheetY * activePosThreshold
                    if (shouldDismiss) {
                        vm.closePlayer()
                        scope.launch {
                            sheetOffsetY.animateTo(collapsedSheetY, animationSpec = ClassicalMotion.sheetSpring())
                            sheetOffsetY.snapTo(collapsedSheetY)
                        }
                    } else {
                        scope.launch {
                            sheetOffsetY.animateTo(0f, animationSpec = ClassicalMotion.sheetSpring())
                        }
                    }
                }
                val handleSheetDragCancel: () -> Unit = {
                    isDraggingSheet = false
                    scope.launch {
                        sheetOffsetY.animateTo(0f, animationSpec = ClassicalMotion.sheetSpring())
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.45f * expandFractionProvider() }
                        .background(Color.Black),
                )
                val curId = playback.currentTrack?.id
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uiState.playerTabMode, collapsedSheetY) {
                            if (uiState.playerTabMode != PlayerTabMode.ARTWORK) return@pointerInput
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isDraggingSheet = true
                                    tracker.resetTracking()
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    scope.launch {
                                        val next = (sheetOffsetY.value + dragAmount).coerceIn(0f, collapsedSheetY)
                                        sheetOffsetY.snapTo(next)
                                    }
                                },
                                onDragEnd = {
                                    isDraggingSheet = false
                                    val velY = tracker.calculateVelocity().y
                                    val shouldDismiss = velY > flingThresholdPx ||
                                        sheetOffsetY.value > collapsedSheetY * ClassicalMotion.SheetPositionalThreshold
                                    if (shouldDismiss) {
                                        vm.closePlayer()
                                        scope.launch {
                                            sheetOffsetY.animateTo(collapsedSheetY, animationSpec = ClassicalMotion.sheetSpring())
                                            sheetOffsetY.snapTo(collapsedSheetY)
                                        }
                                    } else {
                                        scope.launch {
                                            sheetOffsetY.animateTo(0f, animationSpec = ClassicalMotion.sheetSpring())
                                        }
                                    }
                                },
                                onDragCancel = {
                                    isDraggingSheet = false
                                    scope.launch {
                                        sheetOffsetY.animateTo(0f, animationSpec = ClassicalMotion.sheetSpring())
                                    }
                                },
                            )
                        },
                ) {
                val collapsePlayerOverlay: () -> Unit = {
                    vm.closePlayer()
                    scope.launch {
                        sheetOffsetY.animateTo(collapsedSheetY, animationSpec = ClassicalMotion.sheetSpring())
                        sheetOffsetY.snapTo(collapsedSheetY)
                    }
                }
                ExpandedNowPlayingOverlay(
                    playback = playback,
                    tabMode = uiState.playerTabMode,
                    isFavorite = curId != null && uiState.favoriteTrackIds.contains(curId),
                    canOpenAlbum = playback.currentTrack != null,
                    animatedArtEnabled = uiState.animatedArtEnabled,
                    playerArtworkStyle = uiState.playerArtworkStyle,
                    expandFractionProvider = expandFractionProvider,
                    onCollapse = collapsePlayerOverlay,
                    onSheetDragDelta = handleSheetDragDelta,
                    onSheetDragEnd = handleSheetDragEnd,
                    onSheetDragCancel = handleSheetDragCancel,
                    onToggleMode = vm::togglePlayerMode,
                    onTogglePlay = vm.playbackController::togglePlayPause,
                    onPrev = vm.playbackController::skipPrevious,
                    onNext = vm.playbackController::skipNext,
                    onSeek = vm.playbackController::seekTo,
                    onToggleFavorite = { curId?.let(vm::toggleFavoriteTrack) },
                    onCycleRepeat = vm.playbackController::cycleRepeatMode,
                    onPlayQueueIndex = vm::playFromCurrentQueue,
                    onMoveQueueItem = vm.playbackController::moveQueueItem,
                    onRemoveQueueItem = vm.playbackController::removeFromQueue,
                    onClearUpcomingQueue = vm.playbackController::clearUpcomingQueue,
                    onAddToPlaylist = vm::openAddToPlaylist,
                    onSaveQueueAsPlaylist = vm::createUserPlaylistWithTracks,
                    radioState = uiState.radioState,
                    onStartTrackRadio = vm::startRadioFromTrack,
                    onToggleRadioInfinity = vm::toggleRadioInfinity,
                    onRetryRadioRefill = vm::retryRadioRefill,
                    onStopRadio = vm::stopRadio,
                    isTrackDownloaded = curId != null && uiState.downloadedTracks.any { it.id == curId },
                    isTrackDownloading = curId != null && uiState.downloadingTrackIds.contains(curId),
                    offlineLyricsResolver = vm::loadOfflineLyrics,
                    onOpenArtist = { t ->
                        collapsePlayerOverlay()
                        vm.openArtistByName(t.artists.ifBlank { t.composerName }, t.artwork.uri)
                    },
                    onOpenAlbum = { t ->
                        collapsePlayerOverlay()
                        vm.openAlbumForTrack(t)
                    },
                    onToggleDownload = vm::toggleDownloadTrack,
                    onNavigateFromPlayer = { dest ->
                        collapsePlayerOverlay()
                        vm.navigate(dest)
                    },
                    onCanonicalArtworkResolved = vm.playbackController::updateTrackArtwork,
                    modifier = Modifier.graphicsLayer {
                        translationY = sheetOffsetY.value
                        val ef = expandFractionProvider()
                        val draggingShape = ef < 0.985f
                        shape = if (draggingShape) SheetDragRoundedShape else RectangleShape
                        clip = draggingShape
                    },
                )
                }
            }

            if (!hideChrome) {
                val navBarSlidePx = with(density) { 120.dp.toPx() }
                val isDetailTintedNav = activeDetailChromeColor != null
                val animatedNavBg by animateColorAsState(
                    targetValue = activeDetailChromeColor ?: styleTokens.navBarContainerColor,
                    animationSpec = tween(260),
                    label = "navBarBg",
                )
                val navDividerColor = if (isDetailTintedNav) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    styleTokens.navBarDividerColor
                }
                val navPillColor = if (isDetailTintedNav) {
                    Color.White.copy(alpha = 0.16f)
                } else {
                    styleTokens.navBarIndicatorColor
                }
                Surface(
                    color = animatedNavBg,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            // Matches Apple video (1000150148.mp4 1.12s-1.38s & 4.62s-4.75s): enters in bottom third
                            val navT = ((expandFractionProvider() - 0.04f) / 0.32f).coerceIn(0f, 1f)
                            translationY = navT * navBarSlidePx
                        },
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        if (navDividerColor != Color.Transparent) {
                            HorizontalDivider(thickness = 0.5.dp, color = navDividerColor)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(styleTokens.bottomBarHeight)
                                .selectableGroup(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val navHaptic = LocalHapticFeedback.current
                            RootTab.entries.forEach { tab ->
                                val selected = uiState.activeTab == tab
                                val activeTint = if (isDetailTintedNav) Color.White else styleTokens.navBarActiveContentColor
                                val inactiveTint = if (isDetailTintedNav) Color.White.copy(alpha = 0.62f) else styleTokens.navBarInactiveContentColor
                                val tint by animateColorAsState(
                                    targetValue = if (selected) activeTint else inactiveTint,
                                    animationSpec = tween(160),
                                    label = "navTabTint",
                                )
                                val pillProgress by animateFloatAsState(
                                    targetValue = if (selected) 1f else 0f,
                                    animationSpec = ClassicalMotion.crispSpring(),
                                    label = "navPillProgress",
                                )
                                val iconRes = when (tab) {
                                    RootTab.HOME -> R.drawable.ic_tab_home
                                    RootTab.LIBRARY -> R.drawable.ic_tab_library
                                    RootTab.SEARCH -> R.drawable.ic_tab_search
                                }
                                val interactionSource = remember { MutableInteractionSource() }
                                val isPressed by interactionSource.collectIsPressedAsState()
                                val tabScale by animateFloatAsState(
                                    targetValue = if (isPressed) 0.93f else 1f,
                                    animationSpec = ClassicalMotion.crispSpring(),
                                    label = "navTabScale",
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(ClassicalDimens.BottomBarHeight)
                                        .graphicsLayer {
                                            scaleX = tabScale
                                            scaleY = tabScale
                                        }
                                        .selectable(
                                            selected = selected,
                                            interactionSource = interactionSource,
                                            indication = null,
                                            role = Role.Tab,
                                            onClick = {
                                                if (!selected) navHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.selectTab(tab)
                                            },
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 56.dp, height = 30.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (styleTokens.navBarShowIndicatorPill) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = 0.65f + 0.35f * pillProgress
                                                        alpha = pillProgress
                                                    }
                                                    .clip(CircleShape)
                                                    .background(navPillColor),
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(iconRes),
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = typo.caption2.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = tint,
                                        maxLines = 1,
                                    )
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
                    .padding(bottom = 136.dp),
            )
        }

        uiState.editorialSheet?.let { sheet ->
            EditorialNotesModalSheet(data = sheet, onDismiss = vm::dismissEditorialSheet)
        }
        uiState.audioTraitSheet?.let { trait ->
            AudioTraitInfoSheet(trait = trait, onDismiss = vm::dismissAudioTraitSheet)
        }
        uiState.addToPlaylistTarget?.let { targetTrack ->
            AddToPlaylistDialog(
                track = targetTrack,
                playlists = uiState.userPlaylists,
                onDismiss = vm::dismissAddToPlaylist,
                onSelectPlaylist = { plId -> vm.addTrackToPlaylist(plId, targetTrack) },
                onCreatePlaylist = { name -> vm.createUserPlaylist(name, initialTrack = targetTrack) },
            )
        }
        uiState.pendingBackupPreview?.let { preview ->
            AlertDialog(
                onDismissRequest = vm::dismissBackupPreview,
                containerColor = colors.surfaceElevated,
                title = {
                    Text(
                        "Restore Library Backup",
                        style = typo.headlineBold,
                        color = colors.labelPrimary,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Found ${preview.favoritesCount} favorites, ${preview.playlistsCount} playlists (${preview.playlistTracksCount} tracks), ${preview.artistsCount} artists, ${preview.albumsCount} albums, and ${preview.recentsCount} recent tracks.",
                            style = typo.body,
                            color = colors.labelPrimary,
                        )
                        Text(
                            "Choose Merge to keep your current library and add backup items, or Replace to overwrite your current library from this file.",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.confirmImportLibraryBackup(RestoreMode.REPLACE) }) {
                            Text("Replace", color = colors.systemRed)
                        }
                        TextButton(onClick = { vm.confirmImportLibraryBackup(RestoreMode.MERGE) }) {
                            Text("Merge", color = colors.systemBlue)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = vm::dismissBackupPreview) {
                        Text("Cancel", color = colors.labelSecondary)
                    }
                },
            )
        }
    }
}
