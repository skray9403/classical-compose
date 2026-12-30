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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.classical.clone.ui.components.AudioTraitInfoSheet
import com.classical.clone.ui.components.CastDeviceDialog
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.EditorialNotesModalSheet
import com.classical.clone.ui.screens.AlbumBookletScreen
import com.classical.clone.ui.screens.AudioQualitySettingsScreen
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
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.ui.res.painterResource
import com.classical.clone.R
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween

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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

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

    ClassicalTheme(themeMode = uiState.themeMode) {
        val colors = LocalClassicalColors.current
        val typo = LocalClassicalTypography.current
        val route = uiState.currentRoute
        val hideChrome = route is ClassicalRoute.BookletViewer || route is ClassicalRoute.Settings || route is ClassicalRoute.AudioQualitySettings

        Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
            when (route) {
                ClassicalRoute.Root -> {
                    when (uiState.activeTab) {
                        RootTab.HOME -> HomeScreen(
                            uiState = uiState,
                            onNavigate = vm::navigate,
                            onOpenCast = { vm.setShowCastDialog(true) },
                        )
                        RootTab.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            onNavigate = vm::navigate,
                            onOpenCast = { vm.setShowCastDialog(true) },
                            onRequestLocalScan = requestLocalScan,
                        )
                        RootTab.SEARCH -> SearchScreen(
                            uiState = uiState,
                            onQueryChange = vm::setSearchQuery,
                            onSetActive = vm::setSearchActive,
                            onNavigate = vm::navigate,
                            onPlayTrack = { trk -> vm.playTracks(listOf(trk), 0) },
                            onOpenCast = { vm.setShowCastDialog(true) },
                        )
                    }
                }
                is ClassicalRoute.ComposerDetail -> {
                    val comp = vm.findComposer(route.composerId)
                    if (comp != null) {
                        ComposerDetailScreen(
                            composer = comp,
                            uiState = uiState,
                            onBack = { vm.popBack() },
                            onNavigate = vm::navigate,
                            onPlayPlaylist = vm::playPlaylist,
                            onShowEditorial = vm::showEditorialSheet,
                            onMessage = vm::showMessage,
                        )
                    }
                }
                is ClassicalRoute.WorkDetail -> {
                    val work = vm.findWork(route.workId)
                    if (work != null) {
                        WorkDetailScreen(
                            work = work,
                            uiState = uiState,
                            onBack = { vm.popBack() },
                            onNavigate = vm::navigate,
                            onPlayRecording = { vm.playRecording(it, 0) },
                            onShowEditorial = vm::showEditorialSheet,
                            onMessage = vm::showMessage,
                        )
                    }
                }
                is ClassicalRoute.RecordingDetail -> {
                    val rec = vm.findRecording(route.recordingId)
                    if (rec != null) {
                        RecordingDetailScreen(
                            recording = rec,
                            uiState = uiState,
                            currentTrackId = playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onBack = { vm.popBack() },
                            onOpenCast = { vm.setShowCastDialog(true) },
                            onPlayTrackIndex = { idx -> vm.playRecording(rec, idx) },
                            onToggleLibrary = { vm.toggleLibraryRecording(rec.id) },
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                            onPlayNext = vm.playbackController::playNextInQueue,
                            onTraitClick = vm::showAudioTraitSheet,
                            onOpenBooklet = { rec.booklet?.let(vm::openBooklet) },
                            onNavigate = vm::navigate,
                            onMessage = vm::showMessage,
                        )
                    }
                }
                is ClassicalRoute.PlaylistDetail -> {
                    val pl = vm.findPlaylist(route.playlistId)
                    if (pl != null) {
                        PlaylistDetailScreen(
                            playlist = pl,
                            uiState = uiState,
                            currentTrackId = playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onBack = { vm.popBack() },
                            onOpenCast = { vm.setShowCastDialog(true) },
                            onPlayTracks = vm::playTracks,
                            onToggleFavoriteTrack = vm::toggleFavoriteTrack,
                            onPlayNext = vm.playbackController::playNextInQueue,
                            onShowEditorial = vm::showEditorialSheet,
                            onNavigate = vm::navigate,
                            onMessage = vm::showMessage,
                        )
                    }
                }
                is ClassicalRoute.LibraryCategoryList -> {
                    LibrarySubListScreen(
                        category = route.category,
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onOpenCast = { vm.setShowCastDialog(true) },
                        onSetFilter = vm::setLibraryFilter,
                        onSetSort = vm::setLibrarySort,
                        onNavigate = vm::navigate,
                        onBrowseCatalog = { vm.selectTab(RootTab.SEARCH) },
                    )
                }
                is ClassicalRoute.BrowseCategoryList -> {
                    BrowseCategoryListScreen(
                        categoryId = route.categoryId,
                        title = route.title,
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onNavigate = vm::navigate,
                    )
                }
                is ClassicalRoute.SeeAllRecordings -> {
                    SeeAllRecordingsScreen(
                        title = route.title,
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
                        onSetDiagnostics = vm::setDiagnosticsAutoSend,
                        onMessage = vm::showMessage,
                    )
                }
                ClassicalRoute.AudioQualitySettings -> {
                    AudioQualitySettingsScreen(
                        uiState = uiState,
                        onBack = { vm.popBack() },
                        onSetLossless = vm::setLosslessAudio,
                        onSetCellular = vm::setCellularStreamingQuality,
                    )
                }
                is ClassicalRoute.BookletViewer -> {
                    AlbumBookletScreen(
                        booklet = route.booklet,
                        onBack = { vm.popBack() },
                    )
                }
            }

            // Docked 64dp Mini-Player + 80dp 3-Tab Bottom Navigation Bar
            if (!hideChrome) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(colors.navBarBackground)
                        .navigationBarsPadding(),
                ) {
                    ClassicalMiniPlayer(
                        playback = playback,
                        onExpand = { vm.openPlayer() },
                        onTogglePlay = vm.playbackController::togglePlayPause,
                        onNext = vm.playbackController::skipNext,
                    )
                    ClassicalDivider(startIndent = 0.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ClassicalDimens.BottomBarHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RootTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            val tint = if (selected) colors.accentPink else colors.labelSecondary
                            val iconRes = when (tab) {
                                RootTab.HOME -> R.drawable.ic_tab_home
                                RootTab.LIBRARY -> R.drawable.ic_tab_library
                                RootTab.SEARCH -> R.drawable.ic_tab_search
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(ClassicalDimens.BottomBarHeight)
                                    .clickable { vm.selectTab(tab) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(painterResource(iconRes), contentDescription = tab.label, tint = tint, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(tab.label, style = typo.caption2, color = tint)
                            }
                        }
                    }
                }
            }

            // Full-Screen Now Playing Sheet Overlay
            AnimatedVisibility(
                visible = uiState.isPlayerExpanded,
                enter = slideInVertically(animationSpec = ClassicalMotion.bouncySpring()) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(animationSpec = ClassicalMotion.crispSpring()) { it } + fadeOut(tween(150)),
            ) {
                val curId = playback.currentTrack?.id
                ExpandedNowPlayingOverlay(
                    playback = playback,
                    tabMode = uiState.playerTabMode,
                    isFavorite = curId != null && uiState.favoriteTrackIds.contains(curId),
                    onCollapse = vm::closePlayer,
                    onToggleMode = vm::togglePlayerMode,
                    onTogglePlay = vm.playbackController::togglePlayPause,
                    onPrev = vm.playbackController::skipPrevious,
                    onNext = vm.playbackController::skipNext,
                    onSeek = vm.playbackController::seekTo,
                    onToggleFavorite = { curId?.let(vm::toggleFavoriteTrack) },
                    onCycleRepeat = vm.playbackController::cycleRepeatMode,
                    onPlayQueueIndex = { idx -> vm.playTracks(playback.queue, idx) },
                    onMoveQueueItem = vm.playbackController::moveQueueItem,
                    onOpenCast = { vm.setShowCastDialog(true) },
                    onOpenBooklet = vm::openBooklet,
                    onNavigateFromPlayer = { dest ->
                        vm.closePlayer()
                        vm.navigate(dest)
                    },
                    onMessage = vm::showMessage,
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 152.dp),
            )
        }

        if (uiState.showCastDialog) {
            CastDeviceDialog(onDismiss = { vm.setShowCastDialog(false) })
        }
        uiState.editorialSheet?.let { sheet ->
            EditorialNotesModalSheet(data = sheet, onDismiss = vm::dismissEditorialSheet)
        }
        uiState.audioTraitSheet?.let { trait ->
            AudioTraitInfoSheet(trait = trait, onDismiss = vm::dismissAudioTraitSheet)
        }
    }
}
