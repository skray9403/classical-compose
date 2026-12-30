package com.classical.clone

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.AudioTrait
import com.classical.clone.data.ClassicalDemoCatalog
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.Composer
import com.classical.clone.data.LibraryCategory
import com.classical.clone.data.LibraryFilter
import com.classical.clone.data.LibrarySort
import com.classical.clone.data.LocalAudioRepository
import com.classical.clone.data.LocalLibrarySnapshot
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.PlayerTabMode
import com.classical.clone.data.Recording
import com.classical.clone.data.ThemeMode
import com.classical.clone.data.Work
import com.classical.clone.playback.ClassicalPlaybackController
import com.classical.clone.playback.PlaybackUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RootTab(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    SEARCH("Search"),
}

sealed interface ClassicalRoute {
    data object Root : ClassicalRoute
    data class ComposerDetail(val composerId: String) : ClassicalRoute
    data class WorkDetail(val workId: String) : ClassicalRoute
    data class RecordingDetail(val recordingId: String) : ClassicalRoute
    data class PlaylistDetail(val playlistId: String) : ClassicalRoute
    data class LibraryCategoryList(val category: LibraryCategory) : ClassicalRoute
    data class BrowseCategoryList(val categoryId: String, val title: String) : ClassicalRoute
    data class SeeAllRecordings(val title: String) : ClassicalRoute
    data object Settings : ClassicalRoute
    data object AudioQualitySettings : ClassicalRoute
    data class BookletViewer(val booklet: AlbumBooklet) : ClassicalRoute
}

data class EditorialSheetData(val title: String, val body: String)

data class AppUiState(
    val activeTab: RootTab = RootTab.HOME,
    val homeStack: List<ClassicalRoute> = listOf(ClassicalRoute.Root),
    val libraryStack: List<ClassicalRoute> = listOf(ClassicalRoute.Root),
    val searchStack: List<ClassicalRoute> = listOf(ClassicalRoute.Root),
    val localLibrary: LocalLibrarySnapshot = LocalLibrarySnapshot(),
    val hasAudioPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isPlayerExpanded: Boolean = false,
    val playerTabMode: PlayerTabMode = PlayerTabMode.ARTWORK,
    val favoriteTrackIds: Set<String> = setOf("trk_goldberg_aria", "trk_chaminade_op107"),
    val libraryRecordingIds: Set<String> = setOf("rec_goldberg_yunchan", "rec_chaminade_bezaly"),
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val librarySort: LibrarySort = LibrarySort.RECENTLY_ADDED,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val animatedArtEnabled: Boolean = true,
    val losslessAudioEnabled: Boolean = true,
    val cellularStreamingQuality: String = "High Efficiency",
    val diagnosticsAutoSend: Boolean = false,
    val showCastDialog: Boolean = false,
    val editorialSheet: EditorialSheetData? = null,
    val audioTraitSheet: AudioTrait? = null,
    val snackbarMessage: String? = null,
) {
    val currentStack: List<ClassicalRoute>
        get() = when (activeTab) {
            RootTab.HOME -> homeStack
            RootTab.LIBRARY -> libraryStack
            RootTab.SEARCH -> searchStack
        }

    val currentRoute: ClassicalRoute
        get() = currentStack.lastOrNull() ?: ClassicalRoute.Root

    val allRecordings: List<Recording>
        get() = localLibrary.recordings + ClassicalDemoCatalog.recordings

    val allTracks: List<MovementTrack>
        get() = localLibrary.tracks + ClassicalDemoCatalog.allDemoTracks

    val allComposers: List<Composer>
        get() = ClassicalDemoCatalog.composers + localLibrary.composers
}

class ClassicalAppViewModel(application: Application) : AndroidViewModel(application) {
    private val localRepo = LocalAudioRepository(application.applicationContext)
    val playbackController = ClassicalPlaybackController(application.applicationContext, viewModelScope)

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        playbackController.primeDefault(
            listOfNotNull(
                ClassicalDemoCatalog.allDemoTracks.find { it.id == "trk_chaminade_op107" },
                ClassicalDemoCatalog.allDemoTracks.find { it.id == "trk_goldberg_aria" },
                ClassicalDemoCatalog.allDemoTracks.find { it.id == "trk_debussy_flaxen" },
                ClassicalDemoCatalog.allDemoTracks.find { it.id == "trk_beeth5_1" },
            ),
        )
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (granted) scanLocalAudio()
    }

    fun scanLocalAudio() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            val snap = localRepo.scanLocalAudio()
            _uiState.update {
                it.copy(
                    localLibrary = snap,
                    isScanningLocal = false,
                    snackbarMessage = if (snap.tracks.isNotEmpty()) {
                        "Loaded ${snap.tracks.size} local audio tracks"
                    } else {
                        "No local audio found — using curated Classical catalog"
                    },
                )
            }
        }
    }

    fun selectTab(tab: RootTab) {
        _uiState.update { state ->
            if (state.activeTab == tab) {
                // Re-tapping active tab pops to root just like iOS/Apple Music Classical
                when (tab) {
                    RootTab.HOME -> state.copy(homeStack = listOf(ClassicalRoute.Root))
                    RootTab.LIBRARY -> state.copy(libraryStack = listOf(ClassicalRoute.Root))
                    RootTab.SEARCH -> state.copy(searchStack = listOf(ClassicalRoute.Root), isSearchActive = false, searchQuery = "")
                }
            } else {
                state.copy(activeTab = tab)
            }
        }
    }

    fun navigate(route: ClassicalRoute) {
        _uiState.update { state ->
            when (state.activeTab) {
                RootTab.HOME -> state.copy(homeStack = state.homeStack + route)
                RootTab.LIBRARY -> state.copy(libraryStack = state.libraryStack + route)
                RootTab.SEARCH -> state.copy(searchStack = state.searchStack + route)
            }
        }
    }

    fun popBack(): Boolean {
        val state = _uiState.value
        if (state.isPlayerExpanded) {
            if (state.playerTabMode != PlayerTabMode.ARTWORK) {
                _uiState.update { it.copy(playerTabMode = PlayerTabMode.ARTWORK) }
            } else {
                _uiState.update { it.copy(isPlayerExpanded = false) }
            }
            return true
        }
        if (state.currentStack.size > 1) {
            _uiState.update { s ->
                when (s.activeTab) {
                    RootTab.HOME -> s.copy(homeStack = s.homeStack.dropLast(1))
                    RootTab.LIBRARY -> s.copy(libraryStack = s.libraryStack.dropLast(1))
                    RootTab.SEARCH -> s.copy(searchStack = s.searchStack.dropLast(1))
                }
            }
            return true
        }
        if (state.activeTab == RootTab.SEARCH && state.isSearchActive) {
            _uiState.update { it.copy(isSearchActive = false, searchQuery = "") }
            return true
        }
        return false
    }

    fun openPlayer(mode: PlayerTabMode = PlayerTabMode.ARTWORK) {
        _uiState.update { it.copy(isPlayerExpanded = true, playerTabMode = mode) }
    }

    fun closePlayer() {
        _uiState.update { it.copy(isPlayerExpanded = false) }
    }

    fun togglePlayerMode(mode: PlayerTabMode) {
        _uiState.update {
            it.copy(playerTabMode = if (it.playerTabMode == mode) PlayerTabMode.ARTWORK else mode)
        }
    }

    fun openBooklet(booklet: AlbumBooklet) {
        _uiState.update { it.copy(isPlayerExpanded = false) }
        navigate(ClassicalRoute.BookletViewer(booklet))
    }

    fun playTracks(tracks: List<MovementTrack>, startIndex: Int = 0) {
        playbackController.playQueue(tracks, startIndex)
    }

    fun playRecording(recording: Recording, startIndex: Int = 0) {
        playbackController.playQueue(recording.tracks, startIndex)
    }

    fun playPlaylist(playlist: ClassicalPlaylist) {
        val tracks = playlist.trackIds.mapNotNull { id -> _uiState.value.allTracks.find { it.id == id } }
        if (tracks.isNotEmpty()) playbackController.playQueue(tracks, 0)
    }

    fun toggleFavoriteTrack(trackId: String) {
        _uiState.update { state ->
            val updated = state.favoriteTrackIds.toMutableSet()
            val added = if (updated.contains(trackId)) {
                updated.remove(trackId); false
            } else {
                updated.add(trackId); true
            }
            state.copy(
                favoriteTrackIds = updated,
                snackbarMessage = if (added) "Added to Favorites" else "Removed from Favorites",
            )
        }
    }

    fun toggleLibraryRecording(recordingId: String) {
        _uiState.update { state ->
            val updated = state.libraryRecordingIds.toMutableSet()
            val added = if (updated.contains(recordingId)) {
                updated.remove(recordingId); false
            } else {
                updated.add(recordingId); true
            }
            state.copy(
                libraryRecordingIds = updated,
                snackbarMessage = if (added) "Added to Library" else "Removed from Library",
            )
        }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q, isSearchActive = true) }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update { it.copy(isSearchActive = active, searchQuery = if (!active) "" else it.searchQuery) }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun setLibrarySort(sort: LibrarySort) {
        _uiState.update { it.copy(librarySort = sort) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setAnimatedArt(enabled: Boolean) {
        _uiState.update { it.copy(animatedArtEnabled = enabled) }
    }

    fun setLosslessAudio(enabled: Boolean) {
        _uiState.update { it.copy(losslessAudioEnabled = enabled) }
    }

    fun setCellularStreamingQuality(quality: String) {
        _uiState.update { it.copy(cellularStreamingQuality = quality) }
    }

    fun setDiagnosticsAutoSend(enabled: Boolean) {
        _uiState.update { it.copy(diagnosticsAutoSend = enabled) }
    }

    fun setShowCastDialog(show: Boolean) {
        _uiState.update { it.copy(showCastDialog = show) }
    }

    fun showEditorialSheet(title: String, body: String) {
        _uiState.update { it.copy(editorialSheet = EditorialSheetData(title, body)) }
    }

    fun dismissEditorialSheet() {
        _uiState.update { it.copy(editorialSheet = null) }
    }

    fun showAudioTraitSheet(trait: AudioTrait) {
        _uiState.update { it.copy(audioTraitSheet = trait) }
    }

    fun dismissAudioTraitSheet() {
        _uiState.update { it.copy(audioTraitSheet = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun findComposer(id: String): Composer? = _uiState.value.allComposers.find { it.id == id }
    fun findWork(id: String): Work? = ClassicalDemoCatalog.works.find { it.id == id }
    fun findRecording(id: String): Recording? = _uiState.value.allRecordings.find { it.id == id }
    fun findPlaylist(id: String): ClassicalPlaylist? = ClassicalDemoCatalog.playlists.find { it.id == id }

    override fun onCleared() {
        super.onCleared()
        playbackController.release()
    }
}
