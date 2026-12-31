package com.classical.clone

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.AudioTrait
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
import com.classical.clone.data.db.ClassicalDatabase
import com.classical.clone.data.db.FavoriteTrackEntity
import com.classical.clone.data.db.SearchHistoryEntity
import com.classical.clone.data.prefs.ClassicalPreferences
import com.classical.clone.data.remote.AppleMusicMetadataClient
import com.classical.clone.data.remote.HomeFeedRepository
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.data.remote.LiveHomeFeed
import com.classical.clone.playback.ClassicalPlaybackController
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.service.AudioOutputRouteState
import com.classical.clone.service.LosslessOutputMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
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
    val homeFeed: LiveHomeFeed = LiveHomeFeed(),
    val isLoadingHome: Boolean = true,
    val homeError: String? = null,
    val recentTracks: List<MovementTrack> = emptyList(),
    val loadedAlbumTracks: Map<String, List<MovementTrack>> = emptyMap(),
    val hasAudioPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSearchingOnline: Boolean = false,
    val onlineSearchResults: List<MovementTrack> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val isPlayerExpanded: Boolean = false,
    val playerTabMode: PlayerTabMode = PlayerTabMode.ARTWORK,
    val favoriteTrackIds: Set<String> = emptySet(),
    val libraryRecordingIds: Set<String> = emptySet(),
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val librarySort: LibrarySort = LibrarySort.RECENTLY_ADDED,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val animatedArtEnabled: Boolean = true,
    val losslessAudioEnabled: Boolean = true,
    val bitPerfectUsbDacEnabled: Boolean = false,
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
        get() = (localLibrary.recordings + homeFeed.topAlbums).map { rec ->
            val fetched = loadedAlbumTracks[rec.id]
            if (!fetched.isNullOrEmpty() && rec.tracks.isEmpty()) rec.copy(tracks = fetched) else rec
        }

    val allTracks: List<MovementTrack>
        get() = (recentTracks + homeFeed.allTracks + onlineSearchResults + localLibrary.tracks + loadedAlbumTracks.values.flatten())
            .distinctBy { it.id }

    val allPlaylists: List<ClassicalPlaylist>
        get() = homeFeed.heroPlaylists

    val allComposers: List<Composer>
        get() = localLibrary.composers
}

class ClassicalAppViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ClassicalDatabase.getInstance(application.applicationContext)
    private val dao = db.dao()
    private val prefs = ClassicalPreferences(application.applicationContext)
    private val appleClient = AppleMusicMetadataClient(dao)
    private val homeRepo = HomeFeedRepository(appleClient)
    private val localRepo = LocalAudioRepository(application.applicationContext)
    val playbackController = ClassicalPlaybackController(
        application.applicationContext,
        viewModelScope,
        dao,
        appleClient,
        isLosslessEnabled = { _uiState.value.losslessAudioEnabled },
    )

    val outputRoute: StateFlow<AudioOutputRouteState> = LosslessOutputMonitor.state

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var onlineSearchJob: Job? = null
    private var homeLoadJob: Job? = null
    private var restoredInitialPlayer = false

    init {
        LosslessOutputMonitor.init(application.applicationContext)
        observePersistence()
        refreshHomeFeed()
    }

    fun refreshHomeFeed() {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingHome = true, homeError = null) }
            val feed = runCatching { homeRepo.fetchLiveHome() }.getOrNull()
            if (feed == null || (feed.topSongs.isEmpty() && feed.topAlbums.isEmpty() && feed.ytShelves.isEmpty())) {
                _uiState.update {
                    it.copy(
                        isLoadingHome = false,
                        homeError = "Couldn't load live recommendations. Check your connection and retry.",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        homeFeed = feed,
                        isLoadingHome = false,
                        homeError = null,
                    )
                }
            }
        }
    }

    fun ensureAlbumTracksLoaded(recording: Recording) {
        if (recording.tracks.isNotEmpty() || _uiState.value.loadedAlbumTracks.containsKey(recording.id)) return
        viewModelScope.launch(Dispatchers.IO) {
            val tracks = homeRepo.loadAlbumTracks(recording)
            if (tracks.isNotEmpty()) {
                _uiState.update { cur ->
                    cur.copy(loadedAlbumTracks = cur.loadedAlbumTracks + (recording.id to tracks))
                }
            }
        }
    }

    private fun observePersistence() {
        viewModelScope.launch {
            prefs.settingsFlow.collect { snap ->
                _uiState.update {
                    it.copy(
                        themeMode = snap.themeMode,
                        animatedArtEnabled = snap.animatedArtEnabled,
                        losslessAudioEnabled = snap.losslessAudioEnabled,
                        bitPerfectUsbDacEnabled = snap.bitPerfectUsbDacEnabled,
                        cellularStreamingQuality = snap.cellularStreamingQuality,
                    )
                }
            }
        }
        viewModelScope.launch {
            dao.observeRecentTracks().collect { recents ->
                val tracks = recents.map { r ->
                    MovementTrack(
                        id = r.trackId,
                        recordingId = "rec_${r.trackId}",
                        workId = "work_${r.trackId}",
                        workTitle = r.album,
                        composerName = r.artist,
                        composerShort = r.artist.uppercase().take(18),
                        catalogNumber = "",
                        title = r.title,
                        artists = r.artist,
                        durationMs = r.durationMs,
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = r.title.take(2).uppercase(),
                            uri = r.artworkUri,
                        ),
                        youtubeVideoId = r.videoId,
                        recordLabel = if (!r.videoId.isNullOrBlank()) "Apple Music · YouTube" else "Music",
                    )
                }
                _uiState.update { it.copy(recentTracks = tracks) }
                if (!restoredInitialPlayer && tracks.isNotEmpty()) {
                    restoredInitialPlayer = true
                    playbackController.restoreLastTracks(tracks)
                }
            }
        }
        viewModelScope.launch {
            dao.observeFavoriteIds().collect { ids ->
                _uiState.update { it.copy(favoriteTrackIds = ids.toSet()) }
            }
        }
        viewModelScope.launch {
            dao.observeSearchHistory().collect { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }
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
                        "No local audio found on device"
                    },
                )
            }
        }
    }

    fun selectTab(tab: RootTab) {
        _uiState.update { state ->
            if (state.activeTab == tab) {
                when (tab) {
                    RootTab.HOME -> state.copy(homeStack = listOf(ClassicalRoute.Root))
                    RootTab.LIBRARY -> state.copy(libraryStack = listOf(ClassicalRoute.Root))
                    RootTab.SEARCH -> state.copy(searchStack = listOf(ClassicalRoute.Root), isSearchActive = false, searchQuery = "", onlineSearchResults = emptyList())
                }
            } else {
                state.copy(activeTab = tab)
            }
        }
    }

    fun navigate(route: ClassicalRoute) {
        if (route is ClassicalRoute.RecordingDetail) {
            findRecording(route.recordingId)?.let { ensureAlbumTracksLoaded(it) }
        }
        if (route is ClassicalRoute.BrowseCategoryList) {
            _uiState.update { it.copy(activeTab = RootTab.SEARCH) }
            setSearchQuery(route.title)
            return
        }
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
            _uiState.update { it.copy(isSearchActive = false, searchQuery = "", onlineSearchResults = emptyList()) }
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
        val loaded = _uiState.value.loadedAlbumTracks[recording.id]
        val tracks = if (recording.tracks.isNotEmpty()) recording.tracks else loaded.orEmpty()
        if (tracks.isNotEmpty()) {
            playbackController.playQueue(tracks, startIndex)
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val fetched = homeRepo.loadAlbumTracks(recording)
                if (fetched.isNotEmpty()) {
                    _uiState.update { cur -> cur.copy(loadedAlbumTracks = cur.loadedAlbumTracks + (recording.id to fetched)) }
                    playbackController.playQueue(fetched, startIndex)
                }
            }
        }
    }

    fun playPlaylist(playlist: ClassicalPlaylist) {
        val tracks = playlist.trackIds.mapNotNull { id -> _uiState.value.allTracks.find { it.id == id } }
        if (tracks.isNotEmpty()) playbackController.playQueue(tracks, 0)
    }

    fun toggleFavoriteTrack(trackId: String) {
        val cur = _uiState.value
        val track = cur.allTracks.find { it.id == trackId }
            ?: cur.onlineSearchResults.find { it.id == trackId }
            ?: playbackState.value.currentTrack?.takeIf { it.id == trackId }
        val wasFav = cur.favoriteTrackIds.contains(trackId)
        val updated = cur.favoriteTrackIds.toMutableSet().apply {
            if (wasFav) remove(trackId) else add(trackId)
        }
        _uiState.update {
            it.copy(
                favoriteTrackIds = updated,
                snackbarMessage = if (!wasFav) "Added to Favorites" else "Removed from Favorites",
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (wasFav) {
                dao.deleteFavorite(trackId)
            } else {
                dao.upsertFavorite(
                    FavoriteTrackEntity(
                        trackId = trackId,
                        title = track?.title ?: trackId,
                        artist = track?.artists.orEmpty(),
                        artworkUri = track?.artwork?.uri,
                    ),
                )
            }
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
        onlineSearchJob?.cancel()
        val trimmed = q.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(isSearchingOnline = false, onlineSearchResults = emptyList()) }
            return
        }
        onlineSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(320L)
            _uiState.update { it.copy(isSearchingOnline = true) }
            val ytResults = InnerTubeClient.searchSongs(trimmed, limit = 16)
            if (ytResults.isNotEmpty()) {
                dao.upsertSearchQuery(SearchHistoryEntity(query = trimmed))
            }
            val enriched = ytResults.mapIndexed { idx, item ->
                async {
                    val apple = if (idx < 8) appleClient.enrich(item.title, item.artist) else null
                    val artUrl = apple?.artworkUrl ?: item.youtubeThumbnailUrl
                    MovementTrack(
                        id = "yt_${item.videoId}",
                        recordingId = "yt_rec_${item.videoId}",
                        workId = "yt_work_${item.videoId}",
                        workTitle = apple?.albumName ?: item.album,
                        composerName = apple?.canonicalArtist ?: item.artist,
                        composerShort = (apple?.canonicalArtist ?: item.artist).uppercase().take(18),
                        catalogNumber = "",
                        title = apple?.canonicalTitle ?: item.title,
                        artists = apple?.canonicalArtist ?: item.artist,
                        durationMs = item.durationMs,
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = item.title.take(2).uppercase(),
                            uri = artUrl,
                        ),
                        youtubeVideoId = item.videoId,
                        recordLabel = if (apple != null) "Apple Music · YouTube" else "YouTube Music",
                    )
                }
            }.awaitAll()
            _uiState.update { it.copy(isSearchingOnline = false, onlineSearchResults = enriched) }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) { dao.clearSearchHistory() }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery,
                onlineSearchResults = if (!active) emptyList() else it.onlineSearchResults,
            )
        }
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun setLibrarySort(sort: LibrarySort) {
        _uiState.update { it.copy(librarySort = sort) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAnimatedArt(enabled: Boolean) {
        _uiState.update { it.copy(animatedArtEnabled = enabled) }
        viewModelScope.launch { prefs.setAnimatedArt(enabled) }
    }

    fun setLosslessAudio(enabled: Boolean) {
        _uiState.update { it.copy(losslessAudioEnabled = enabled) }
        viewModelScope.launch { prefs.setLosslessAudio(enabled) }
    }

    fun setBitPerfectUsbDac(enabled: Boolean) {
        _uiState.update { it.copy(bitPerfectUsbDacEnabled = enabled) }
        viewModelScope.launch { prefs.setBitPerfectUsbDac(enabled) }
    }

    fun setCellularStreamingQuality(quality: String) {
        _uiState.update { it.copy(cellularStreamingQuality = quality) }
        viewModelScope.launch { prefs.setCellularQuality(quality) }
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
    fun findWork(id: String): Work? = null
    fun findRecording(id: String): Recording? = _uiState.value.allRecordings.find { it.id == id }
    fun findPlaylist(id: String): ClassicalPlaylist? = _uiState.value.allPlaylists.find { it.id == id }

    override fun onCleared() {
        super.onCleared()
        onlineSearchJob?.cancel()
        homeLoadJob?.cancel()
        playbackController.release()
    }
}
