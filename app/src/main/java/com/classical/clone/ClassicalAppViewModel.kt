package com.classical.clone

import com.classical.clone.data.remote.AppleMotionPosterClient

import android.app.Application
import android.net.Uri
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
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.data.AppFontStyle
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.data.PlayerArtworkStyle
import com.classical.clone.data.PlayerBackgroundStyle
import com.classical.clone.data.ScrollTopBarMode
import com.classical.clone.data.ArtistPageStyle
import com.classical.clone.data.ThemeMode
import com.classical.clone.data.db.FollowedArtistEntity
import com.classical.clone.data.db.PlaylistTrackEntity
import com.classical.clone.data.db.SavedAlbumEntity
import com.classical.clone.data.db.UserPlaylistEntity
import com.classical.clone.data.offline.OfflineDownloadManager
import com.classical.clone.data.Work
import com.classical.clone.data.db.ClassicalDatabase
import com.classical.clone.data.db.FavoriteTrackEntity
import com.classical.clone.data.db.SearchHistoryEntity
import com.classical.clone.data.backup.BackupPreview
import com.classical.clone.data.backup.LibraryBackupManager
import com.classical.clone.data.backup.RestoreMode
import com.classical.clone.data.lyrics.LyricsRepository
import com.classical.clone.data.prefs.ClassicalPreferences
import com.classical.clone.data.remote.ListenBrainzClient
import com.classical.clone.data.prefs.PlaybackQueueStore
import com.classical.clone.data.remote.AppleMusicMetadataClient
import com.classical.clone.data.remote.HomeFeedRepository
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.data.remote.LiveHomeFeed
import com.classical.clone.playback.ClassicalPlaybackController
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.service.AudioOutputRouteState
import com.classical.clone.service.LosslessOutputMonitor
import com.classical.clone.service.EqPresets
import com.classical.clone.service.MediaCacheProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.launch

enum class RootTab(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    SEARCH("Search"),
}

enum class SearchScope(val label: String) {
    APPLE_MUSIC("Apple Music"),
    YOUR_LIBRARY("Your Library"),
}

enum class SearchResultFilter(val label: String) {
    TOP("Top Results"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

data class RadioUiState(
    val active: Boolean = false,
    val sessionId: Long = 0L,
    val seedLabel: String = "",
    val seedQuery: String = "",
    val seedVideoId: String? = null,
    val autoPlayInfinity: Boolean = true,
    val isRefilling: Boolean = false,
    val refillError: String? = null,
)

sealed interface ClassicalRoute {
    data object Root : ClassicalRoute
    data class ComposerDetail(val composerId: String) : ClassicalRoute
    data class WorkDetail(val workId: String) : ClassicalRoute
    data class RecordingDetail(val recordingId: String) : ClassicalRoute
    data class PlaylistDetail(val playlistId: String) : ClassicalRoute
    data class UserPlaylistDetail(val playlistId: String) : ClassicalRoute
    data class LibraryCategoryList(val category: LibraryCategory) : ClassicalRoute
    data class BrowseCategoryList(val categoryId: String, val title: String) : ClassicalRoute
    data class SeeAllRecordings(val title: String) : ClassicalRoute
    data object Settings : ClassicalRoute
    data object AudioQualitySettings : ClassicalRoute
    data object EqualizerSettings : ClassicalRoute
    data object DownloadsManager : ClassicalRoute
    data class BookletViewer(val booklet: AlbumBooklet) : ClassicalRoute
}

data class EditorialSheetData(val title: String, val body: String)

data class UserPlaylistUi(
    val id: String,
    val name: String,
    val description: String = "",
    val artworkUri: String? = null,
    val tracks: List<MovementTrack> = emptyList(),
    val updatedAtMs: Long = 0L,
)

data class MostPlayedTrackUi(
    val track: MovementTrack,
    val playCount: Int,
)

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
    val mostPlayedTracks: List<MostPlayedTrackUi> = emptyList(),
    val userPlaylists: List<UserPlaylistUi> = emptyList(),
    val addToPlaylistTarget: MovementTrack? = null,
    val loadedAlbumTracks: Map<String, List<MovementTrack>> = emptyMap(),
    val loadedAlbumMeta: Map<String, HomeFeedRepository.LoadedAlbumBundle> = emptyMap(),
    val hasAudioPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val searchQuery: String = "",
    val searchScope: SearchScope = SearchScope.APPLE_MUSIC,
    val searchResultFilter: SearchResultFilter = SearchResultFilter.TOP,
    val searchError: String? = null,
    val radioState: RadioUiState = RadioUiState(),
    val isSearchActive: Boolean = false,
    val isSearchingOnline: Boolean = false,
    val searchSuggestions: List<String> = emptyList(),
    val onlineSearchArtists: List<Composer> = emptyList(),
    val onlineSearchAlbums: List<Recording> = emptyList(),
    val onlineSearchResults: List<MovementTrack> = emptyList(),
    val cachedArtists: Map<String, Composer> = emptyMap(),
    val cachedAlbums: Map<String, Recording> = emptyMap(),
    val loadedArtistTopSongs: Map<String, List<MovementTrack>> = emptyMap(),
    val loadedArtistAlbums: Map<String, List<Recording>> = emptyMap(),
    val loadingArtistIds: Set<String> = emptySet(),
    val loadingRecordingIds: Set<String> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val isPlayerExpanded: Boolean = false,
    val playerTabMode: PlayerTabMode = PlayerTabMode.ARTWORK,
    val favoriteTrackIds: Set<String> = emptySet(),
    val libraryRecordingIds: Set<String> = emptySet(),
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val librarySort: LibrarySort = LibrarySort.RECENTLY_ADDED,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val designStyle: AppDesignStyle = AppDesignStyle.APPLE_MUSIC_CLASSICAL,
    val fontStyle: AppFontStyle = AppFontStyle.FOLLOW_STYLE,
    val artistPageStyle: ArtistPageStyle = ArtistPageStyle.APPLE_MUSIC,
    val albumPageStyle: AlbumPageStyle = AlbumPageStyle.APPLE_MUSIC,
    val playerArtworkStyle: PlayerArtworkStyle = PlayerArtworkStyle.FULL_BLEED,
    val playerBackgroundStyle: PlayerBackgroundStyle = PlayerBackgroundStyle.FLUID_ARTWORK,
    val scrollTopBarMode: ScrollTopBarMode = ScrollTopBarMode.PINNED_CONTROLS,
    val downloadedTracks: List<MovementTrack> = emptyList(),
    val downloadingTrackIds: Set<String> = emptySet(),
    val favoriteTracks: List<MovementTrack> = emptyList(),
    val followedArtists: List<Composer> = emptyList(),
    val savedAlbums: List<Recording> = emptyList(),
    val animatedArtEnabled: Boolean = true,
    val losslessAudioEnabled: Boolean = true,
    val bitPerfectUsbDacEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val mediaCacheCapMb: Int = 2048,
    val mediaCacheUsageBytes: Long = 0L,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandsDb: List<Float> = List(10) { 0f },
    val soundCheckEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val downloadWifiOnly: Boolean = false,
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String = "",
    val pendingBackupPreview: BackupPreview? = null,
    val downloadProgress: Map<String, Float> = emptyMap(),
    val activeDownloadTitles: Map<String, String> = emptyMap(),
    val offlineStorageBytes: Long = 0L,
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
        get() = (localLibrary.recordings + homeFeed.topAlbums + savedAlbums + onlineSearchAlbums + cachedAlbums.values + loadedArtistAlbums.values.flatten())
            .distinctBy { it.id }
            .map { rec ->
                val meta = loadedAlbumMeta[rec.id]
                val fetched = meta?.tracks?.takeIf { it.isNotEmpty() } ?: loadedAlbumTracks[rec.id]
                if (meta != null || (!fetched.isNullOrEmpty() && rec.tracks.isEmpty())) {
                    rec.copy(
                        tracks = if (!fetched.isNullOrEmpty()) fetched else rec.tracks,
                        artwork = if (!meta?.canonicalArtworkUrl.isNullOrBlank()) rec.artwork.copy(uri = meta!!.canonicalArtworkUrl) else rec.artwork,
                        catalogNumber = meta?.genre?.takeIf { it.isNotBlank() } ?: rec.catalogNumber,
                        recordLabel = meta?.copyright?.takeIf { it.isNotBlank() } ?: rec.recordLabel,
                        releaseDateLabel = meta?.releaseDateLabel?.takeIf { it.isNotBlank() } ?: rec.releaseDateLabel,
                        isExplicit = meta?.isExplicit == true || rec.isExplicit,
                        editorialNotes = meta?.editorialNotes?.takeIf { it.isNotBlank() } ?: rec.editorialNotes,
                    )
                } else rec
            }

    val allTracks: List<MovementTrack>
        get() = (downloadedTracks + favoriteTracks + recentTracks + homeFeed.allTracks + onlineSearchResults + localLibrary.tracks + loadedAlbumTracks.values.flatten() + loadedArtistTopSongs.values.flatten())
            .distinctBy { it.id }

    val allPlaylists: List<ClassicalPlaylist>
        get() = homeFeed.heroPlaylists

    val allComposers: List<Composer>
        get() = (followedArtists + localLibrary.composers + onlineSearchArtists + cachedArtists.values).distinctBy { it.id }
}

class ClassicalAppViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ClassicalDatabase.getInstance(application.applicationContext)
    private val dao = db.dao()
    private val prefs = ClassicalPreferences(application.applicationContext)
    private val queueStore = PlaybackQueueStore(application.applicationContext)
    private val appleClient = AppleMusicMetadataClient(dao)
    private val homeRepo = HomeFeedRepository(appleClient)
    private val localRepo = LocalAudioRepository(application.applicationContext)
    val offlineManager = OfflineDownloadManager(application.applicationContext, dao)
    val playbackController = ClassicalPlaybackController(
        application.applicationContext,
        viewModelScope,
        dao,
        appleClient,
        isLosslessEnabled = { _uiState.value.losslessAudioEnabled },
        offlineFileResolver = offlineManager::getLocalAudioFile,
        crossfadeSecondsProvider = { _uiState.value.crossfadeSeconds },
        queueStore = queueStore,
        listenBrainzProvider = { _uiState.value.listenBrainzEnabled to _uiState.value.listenBrainzToken },
    )

    val outputRoute: StateFlow<AudioOutputRouteState> = LosslessOutputMonitor.state

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var onlineSearchJob: Job? = null
    private val radioSessionCounter = AtomicLong(0L)
    private var radioJob: Job? = null
    private val radioRefillMutex = Mutex()
    private val radioSeenIds = LinkedHashSet<String>()
    private var radioZeroYieldCount = 0
    private var radioFallbackUsed = false
    private var homeLoadJob: Job? = null
    private var restoredInitialPlayer = false

    init {
        LosslessOutputMonitor.init(application.applicationContext)
        LyricsRepository.initDiskCache(application.applicationContext)
        viewModelScope.launch {
            if (playbackController.restorePersistedQueue()) {
                restoredInitialPlayer = true
            }
        }
        refreshMediaCacheUsage()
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
        if (_uiState.value.loadingRecordingIds.contains(recording.id)) return
        _uiState.update { it.copy(loadingRecordingIds = it.loadingRecordingIds + recording.id) }
        viewModelScope.launch(Dispatchers.IO) {
            val bundle = runCatching { homeRepo.loadAlbumBundle(recording) }.getOrElse { HomeFeedRepository.LoadedAlbumBundle() }
            val tracks = bundle.tracks
            _uiState.update { cur ->
                cur.copy(
                    loadingRecordingIds = cur.loadingRecordingIds - recording.id,
                    loadedAlbumTracks = if (tracks.isNotEmpty()) cur.loadedAlbumTracks + (recording.id to tracks) else cur.loadedAlbumTracks,
                    loadedAlbumMeta = if (tracks.isNotEmpty() || !bundle.canonicalArtworkUrl.isNullOrBlank() || !bundle.editorialNotes.isNullOrBlank() || bundle.isExplicit) cur.loadedAlbumMeta + (recording.id to bundle) else cur.loadedAlbumMeta,
                )
            }
        }
    }

    fun ensureArtistDetailLoaded(composer: Composer) {
        if (_uiState.value.loadedArtistTopSongs.containsKey(composer.id) ||
            _uiState.value.loadingArtistIds.contains(composer.id)
        ) return
        _uiState.update { it.copy(loadingArtistIds = it.loadingArtistIds + composer.id) }
        viewModelScope.launch(Dispatchers.IO) {
            val detail = runCatching { appleClient.fetchArtistDetail(composer.id, composer.name) }.getOrNull()
            if (detail == null) {
                _uiState.update { it.copy(loadingArtistIds = it.loadingArtistIds - composer.id) }
                return@launch
            }
            val songs = detail.topSongs.mapIndexed { idx, s ->
                MovementTrack(
                    id = "am_art_song_${composer.id}_${idx}_${s.title.hashCode()}",
                    recordingId = "am_art_rec_${composer.id}_$idx",
                    workId = "am_art_work_${composer.id}_$idx",
                    workTitle = s.album,
                    composerName = s.artist,
                    composerShort = s.artist.uppercase().take(18),
                    catalogNumber = "",
                    title = s.title,
                    artists = s.artist,
                    durationMs = s.durationMs,
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = s.title.take(2).uppercase(),
                        uri = s.artworkUrl ?: composer.artwork.uri,
                    ),
                    recordLabel = "Apple Music",
                )
            }
            val albums = detail.albums.map { a ->
                Recording(
                    id = "am_album_${a.id}",
                    workId = "am_work_${a.id}",
                    composerId = composer.id,
                    composerName = a.artistName,
                    composerShort = a.artistName.uppercase().take(18),
                    title = a.title,
                    catalogNumber = "",
                    artists = a.artistName,
                    year = a.year,
                    recordLabel = "Apple Music",
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = a.title.take(2).uppercase(),
                        uri = a.artworkUrl,
                    ),
                    traits = listOf(AudioTrait.LOSSLESS),
                    tracks = emptyList(),
                )
            }
            val updatedComposer = composer.copy(
                name = detail.name.ifBlank { composer.name },
                eraYears = detail.genre.ifBlank { composer.eraYears },
                artwork = if (!detail.artworkUrl.isNullOrBlank()) {
                    composer.artwork.copy(uri = detail.artworkUrl)
                } else composer.artwork,
            )
            _uiState.update { cur ->
                cur.copy(
                    loadingArtistIds = cur.loadingArtistIds - composer.id,
                    cachedArtists = cur.cachedArtists + (composer.id to updatedComposer),
                    cachedAlbums = cur.cachedAlbums + albums.associateBy { it.id },
                    loadedArtistTopSongs = cur.loadedArtistTopSongs + (composer.id to songs),
                    loadedArtistAlbums = cur.loadedArtistAlbums + (composer.id to albums),
                )
            }
            // Automatically upgrade the Latest Release card with canonical Apple Music artwork, release date & full track count
            albums.maxByOrNull { it.year }?.let { latest ->
                ensureAlbumTracksLoaded(latest)
            }
        }
    }

    fun openArtistByName(artistName: String, artworkUri: String? = null) {
        val clean = artistName.split(",", "&", "feat.", "Feat.").firstOrNull()?.trim().orEmpty().ifBlank { artistName.trim() }
        if (clean.isBlank()) return
        val existing = _uiState.value.allComposers.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        if (existing != null) {
            navigate(ClassicalRoute.ComposerDetail(existing.id))
            return
        }
        val syntheticId = "am_name_${clean.lowercase().hashCode()}"
        val comp = Composer(
            id = syntheticId,
            name = clean,
            shortName = clean.uppercase().take(18),
            role = "Artist",
            eraYears = "Artist",
            period = "Artist",
            bio = "Explore top songs and albums by $clean.",
            artwork = ArtworkPalette(
                primary = Color(0xFF282830),
                secondary = Color(0xFF42424E),
                accent = Color(0xFFFA2D48),
                monogram = clean.take(2).uppercase(),
                uri = artworkUri,
            ),
        )
        _uiState.update { it.copy(cachedArtists = it.cachedArtists + (syntheticId to comp)) }
        navigate(ClassicalRoute.ComposerDetail(syntheticId))
    }

    private fun observePersistence() {
        viewModelScope.launch {
            prefs.settingsFlow.collect { snap ->
                _uiState.update {
                    it.copy(
                        themeMode = snap.themeMode,
                        designStyle = snap.designStyle,
                        animatedArtEnabled = snap.animatedArtEnabled,
                        losslessAudioEnabled = snap.losslessAudioEnabled,
                        bitPerfectUsbDacEnabled = snap.bitPerfectUsbDacEnabled,
                        fontStyle = snap.fontStyle,
                        artistPageStyle = snap.artistPageStyle,
                        albumPageStyle = snap.albumPageStyle,
                        playerArtworkStyle = snap.playerArtworkStyle,
                        playerBackgroundStyle = snap.playerBackgroundStyle,
                        scrollTopBarMode = snap.scrollTopBarMode,
                        crossfadeSeconds = snap.crossfadeSeconds,
                        mediaCacheCapMb = snap.mediaCacheCapMb,
                        eqEnabled = snap.eqEnabled,
                        eqPresetName = snap.eqPresetName,
                        eqBandsDb = snap.eqBandsDb,
                        soundCheckEnabled = snap.soundCheckEnabled,
                        playbackSpeed = snap.playbackSpeed,
                        downloadWifiOnly = snap.downloadWifiOnly,
                        listenBrainzEnabled = snap.listenBrainzEnabled,
                        listenBrainzToken = snap.listenBrainzToken,
                    )
                }
                playbackController.setPlaybackSpeed(snap.playbackSpeed)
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
            dao.observeMostPlayedTracks().collect { rows ->
                val list = rows.map { r ->
                    MostPlayedTrackUi(
                        track = MovementTrack(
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
                        ),
                        playCount = r.playCount,
                    )
                }
                _uiState.update { it.copy(mostPlayedTracks = list) }
            }
        }
        viewModelScope.launch {
            combine(dao.observeUserPlaylists(), dao.observeAllPlaylistTracks()) { playlists, allTracks ->
                val grouped = allTracks.groupBy { it.playlistId }
                playlists.map { pl ->
                    val tracks = (grouped[pl.playlistId] ?: emptyList()).sortedBy { it.position }.map { pt ->
                        MovementTrack(
                            id = pt.trackId,
                            recordingId = "pl_rec_${pt.trackId}",
                            workId = "pl_work_${pt.trackId}",
                            workTitle = pt.album,
                            composerName = pt.artist,
                            composerShort = pt.artist.uppercase().take(18),
                            catalogNumber = "",
                            title = pt.title,
                            artists = pt.artist,
                            durationMs = pt.durationMs,
                            artwork = ArtworkPalette(
                                primary = Color(0xFF282830),
                                secondary = Color(0xFF42424E),
                                accent = Color(0xFFFA2D48),
                                monogram = pt.title.take(2).uppercase(),
                                uri = pt.artworkUri,
                            ),
                            audioUri = pt.audioUri,
                            youtubeVideoId = pt.youtubeVideoId,
                            recordLabel = "Playlist",
                        )
                    }
                    UserPlaylistUi(
                        id = pl.playlistId,
                        name = pl.name,
                        description = pl.description,
                        artworkUri = pl.artworkUri ?: tracks.firstOrNull()?.artwork?.uri,
                        tracks = tracks,
                        updatedAtMs = pl.updatedAtMs,
                    )
                }
            }.collect { combined ->
                _uiState.update { it.copy(userPlaylists = combined) }
            }
        }
        viewModelScope.launch {
            dao.observeFavoriteTracks().collect { favs ->
                val tracks = favs.map { f ->
                    MovementTrack(
                        id = f.trackId,
                        recordingId = "fav_rec_${f.trackId}",
                        workId = "fav_work_${f.trackId}",
                        workTitle = "",
                        composerName = f.artist,
                        composerShort = f.artist.uppercase().take(18),
                        catalogNumber = "",
                        title = f.title,
                        artists = f.artist,
                        durationMs = 210_000L,
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = f.title.take(2).uppercase(),
                            uri = f.artworkUri,
                        ),
                        recordLabel = "Favorite",
                    )
                }
                _uiState.update { it.copy(favoriteTrackIds = favs.map { f -> f.trackId }.toSet(), favoriteTracks = tracks) }
            }
        }
        viewModelScope.launch {
            dao.observeDownloadedTracks().collect { dls ->
                val tracks = dls.map { d ->
                    MovementTrack(
                        id = d.trackId,
                        recordingId = "dl_rec_${d.trackId}",
                        workId = "dl_work_${d.trackId}",
                        workTitle = d.album,
                        composerName = d.artist,
                        composerShort = d.artist.uppercase().take(18),
                        catalogNumber = "",
                        title = d.title,
                        artists = d.artist,
                        durationMs = d.durationMs,
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = d.title.take(2).uppercase(),
                            uri = d.artworkUri,
                        ),
                        recordLabel = d.codecLabel,
                    )
                }
                _uiState.update { it.copy(downloadedTracks = tracks) }
            }
        }
        viewModelScope.launch {
            offlineManager.downloadingIds.collect { ids ->
                _uiState.update { it.copy(downloadingTrackIds = ids) }
            }
        }
        viewModelScope.launch {
            offlineManager.downloadProgress.collect { prog ->
                _uiState.update { it.copy(downloadProgress = prog) }
            }
        }
        viewModelScope.launch {
            offlineManager.activeTrackTitles.collect { titles ->
                _uiState.update { it.copy(activeDownloadTitles = titles) }
            }
        }
        viewModelScope.launch {
            dao.observeFollowedArtists().collect { list ->
                val comps = list.map { a ->
                    Composer(
                        id = a.artistId,
                        name = a.name,
                        shortName = a.name.uppercase().take(18),
                        role = "Artist",
                        eraYears = a.genre,
                        period = a.genre,
                        bio = "Explore top songs and albums by ${a.name}.",
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = a.name.take(2).uppercase(),
                            uri = a.artworkUri,
                        ),
                    )
                }
                _uiState.update { it.copy(followedArtists = comps) }
            }
        }
        viewModelScope.launch {
            dao.observeSavedAlbums().collect { list ->
                val recs = list.map { a ->
                    Recording(
                        id = a.albumId,
                        workId = "saved_work_${a.albumId}",
                        composerId = a.artistId,
                        composerName = a.artistName,
                        composerShort = a.artistName.uppercase().take(18),
                        title = a.title,
                        catalogNumber = "",
                        artists = a.artistName,
                        year = a.year,
                        recordLabel = "Saved Album",
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = a.title.take(2).uppercase(),
                            uri = a.artworkUri,
                        ),
                        traits = listOf(AudioTrait.LOSSLESS),
                        tracks = emptyList(),
                    )
                }
                _uiState.update { it.copy(savedAlbums = recs, libraryRecordingIds = list.map { x -> x.albumId }.toSet()) }
            }
        }
        viewModelScope.launch {
            dao.observeSearchHistory().collect { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }
        viewModelScope.launch {
            playbackController.state
                .map { Triple(it.currentIndex, it.queue.size, it.currentTrack?.id) }
                .distinctUntilChanged()
                .collect { (curIdx, qSize, _) ->
                    val radio = _uiState.value.radioState
                    if (radio.active &&
                        radio.autoPlayInfinity &&
                        !radio.isRefilling &&
                        qSize > 0 &&
                        curIdx in 0 until qSize &&
                        (qSize - 1 - curIdx) <= 2
                    ) {
                        refillRadioIfNeeded(radio.sessionId)
                    }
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
        if (route is ClassicalRoute.ComposerDetail) {
            findComposer(route.composerId)?.let { ensureArtistDetailLoaded(it) }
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

    private fun prefetchMotionPosters(tracks: List<MovementTrack>, startIndex: Int) {
        if (!_uiState.value.animatedArtEnabled || tracks.isEmpty()) return
        val targets = listOfNotNull(
            tracks.getOrNull(startIndex),
            tracks.getOrNull(startIndex + 1),
        ).filter { !it.isLocal }
        if (targets.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            targets.forEach { t ->
                val poster = runCatching {
                    AppleMotionPosterClient.resolve(
                        title = t.title,
                        artist = t.artists.ifBlank { t.composerName },
                        album = t.workTitle,
                        albumId = t.recordingId,
                    )
                }.getOrNull()
                val canonicalArt = poster?.canonicalArtworkUrl
                val hasAppleCover = t.artwork.uri?.contains("mzstatic.com", ignoreCase = true) == true
                if (!canonicalArt.isNullOrBlank() && !hasAppleCover) {
                    playbackController.updateTrackArtwork(t.id, canonicalArt)
                }
            }
        }
    }

    fun playTracks(tracks: List<MovementTrack>, startIndex: Int = 0) {
        stopRadioInternal()
        playbackController.playQueue(tracks, startIndex)
        prefetchMotionPosters(tracks, startIndex)
    }

    fun playFromCurrentQueue(index: Int) {
        val q = playbackController.state.value.queue
        if (index !in q.indices) return
        playbackController.playQueue(q, index, suppressAutoUpNext = _uiState.value.radioState.active)
        prefetchMotionPosters(q, index)
    }

    fun playRecording(recording: Recording, startIndex: Int = 0) {
        stopRadioInternal()
        val loaded = _uiState.value.loadedAlbumTracks[recording.id]
        val tracks = if (recording.tracks.isNotEmpty()) recording.tracks else loaded.orEmpty()
        if (tracks.isNotEmpty()) {
            playbackController.playQueue(tracks, startIndex)
            prefetchMotionPosters(tracks, startIndex)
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
        stopRadioInternal()
        val tracks = playlist.trackIds.mapNotNull { id -> _uiState.value.allTracks.find { it.id == id } }
        if (tracks.isNotEmpty()) {
            playbackController.playQueue(tracks, 0)
            prefetchMotionPosters(tracks, 0)
        }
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

    fun setSearchScope(scope: SearchScope) {
        _uiState.update { it.copy(searchScope = scope) }
    }

    fun setSearchResultFilter(filter: SearchResultFilter) {
        _uiState.update { it.copy(searchResultFilter = filter) }
    }

    fun commitSearchQuery(q: String) {
        val trimmed = q.trim().take(120)
        if (trimmed.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertSearchQuery(SearchHistoryEntity(query = trimmed))
        }
        if (trimmed != _uiState.value.searchQuery.trim() ||
            (_uiState.value.onlineSearchResults.isEmpty() && !_uiState.value.isSearchingOnline)
        ) {
            setSearchQuery(trimmed)
        }
    }

    fun retrySearch() {
        val current = _uiState.value.searchQuery.trim()
        if (current.length >= 2) {
            setSearchQuery(current)
        }
    }

    fun setSearchQuery(q: String) {
        val sanitized = q.take(120)
        _uiState.update { it.copy(searchQuery = sanitized, isSearchActive = true, searchError = null) }
        onlineSearchJob?.cancel()
        val trimmed = sanitized.trim()
        if (trimmed.length < 2) {
            _uiState.update {
                it.copy(
                    isSearchingOnline = false,
                    searchError = null,
                    searchSuggestions = emptyList(),
                    onlineSearchArtists = emptyList(),
                    onlineSearchAlbums = emptyList(),
                    onlineSearchResults = emptyList(),
                )
            }
            return
        }
        onlineSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(250L)
            _uiState.update { it.copy(isSearchingOnline = true, searchError = null) }
            val catalogRes = async { runCatching { appleClient.searchCatalog(trimmed) } }
            val ytRes = async { runCatching { InnerTubeClient.searchSongs(trimmed, limit = 16) } }

            val catalogOutcome = catalogRes.await()
            val ytOutcome = ytRes.await()
            if (catalogOutcome.isFailure && ytOutcome.isFailure) {
                _uiState.update {
                    it.copy(
                        isSearchingOnline = false,
                        searchError = "Couldn't reach search servers. Check your connection and try again.",
                    )
                }
                return@launch
            }
            val catalog = catalogOutcome.getOrNull()
            val ytResults = ytOutcome.getOrElse { emptyList() }
            if (ytResults.isNotEmpty() || (catalog != null && (catalog.artists.isNotEmpty() || catalog.albums.isNotEmpty()))) {
                dao.upsertSearchQuery(SearchHistoryEntity(query = trimmed))
            }

            val artists = catalog?.artists.orEmpty().map { a ->
                Composer(
                    id = "am_artist_${a.id}",
                    name = a.name,
                    shortName = a.name.uppercase().take(18),
                    role = "Artist",
                    eraYears = a.genre,
                    period = a.genre,
                    bio = "Explore top songs and albums by ${a.name}.",
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = a.name.take(2).uppercase(),
                        uri = a.artworkUrl,
                    ),
                )
            }

            val albums = catalog?.albums.orEmpty().map { a ->
                Recording(
                    id = "am_album_${a.id}",
                    workId = "am_work_${a.id}",
                    composerId = "am_artist_${a.artistId}",
                    composerName = a.artistName,
                    composerShort = a.artistName.uppercase().take(18),
                    title = a.title,
                    catalogNumber = "",
                    artists = a.artistName,
                    year = a.year,
                    recordLabel = "Apple Music",
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = a.title.take(2).uppercase(),
                        uri = a.artworkUrl,
                    ),
                    traits = listOf(AudioTrait.LOSSLESS),
                    tracks = emptyList(),
                )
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

            val suggestions = buildList {
                catalog?.suggestions?.forEach { add(it) }
                enriched.take(3).forEach { add(it.title) }
            }
                .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .take(3)

            _uiState.update { cur ->
                cur.copy(
                    isSearchingOnline = false,
                    searchSuggestions = suggestions,
                    onlineSearchArtists = artists,
                    onlineSearchAlbums = albums,
                    onlineSearchResults = enriched,
                    cachedArtists = cur.cachedArtists + artists.associateBy { it.id },
                    cachedAlbums = cur.cachedAlbums + albums.associateBy { it.id },
                )
            }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSearchQuery(query) }
    }

    fun clearSearchHistoryWithUndo(): List<String> {
        val snapshot = _uiState.value.searchHistory.toList()
        viewModelScope.launch(Dispatchers.IO) { dao.clearSearchHistory() }
        return snapshot
    }

    fun restoreSearchHistory(items: List<String>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val base = System.currentTimeMillis()
            val entities = items.mapIndexed { idx, q ->
                SearchHistoryEntity(query = q, timestampMs = base - idx * 1000L)
            }
            dao.insertSearchQueries(entities)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch(Dispatchers.IO) { dao.clearSearchHistory() }
    }

    // ── Wave 8: Artist & Track Radio Infinite Queue Engine ──

    private fun stopRadioInternal() {
        radioSessionCounter.incrementAndGet()
        radioJob?.cancel()
        radioJob = null
        radioZeroYieldCount = 0
        radioFallbackUsed = false
        _uiState.update { cur ->
            if (cur.radioState.active) cur.copy(radioState = RadioUiState()) else cur
        }
    }

    fun stopRadio() {
        stopRadioInternal()
        showMessage("Stopped Radio station")
    }

    fun toggleRadioInfinity() {
        val updated = _uiState.value.radioState.let {
            it.copy(autoPlayInfinity = !it.autoPlayInfinity, refillError = null)
        }
        _uiState.update { it.copy(radioState = updated) }
        if (updated.active && updated.autoPlayInfinity) {
            val p = playbackController.state.value
            if (p.queue.isNotEmpty() && p.currentIndex in p.queue.indices && (p.queue.size - 1 - p.currentIndex) <= 2) {
                refillRadioIfNeeded(updated.sessionId)
            }
        }
    }

    fun retryRadioRefill() {
        val cur = _uiState.value.radioState
        if (!cur.active) return
        radioZeroYieldCount = 0
        _uiState.update { it.copy(radioState = cur.copy(refillError = null, autoPlayInfinity = true)) }
        refillRadioIfNeeded(cur.sessionId)
    }

    fun startRadioFromTrack(track: MovementTrack) {
        val sid = radioSessionCounter.incrementAndGet()
        radioJob?.cancel()
        radioZeroYieldCount = 0
        radioFallbackUsed = false
        radioSeenIds.clear()
        radioSeenIds.add(track.id)
        _uiState.value.recentTracks.take(30).forEach { radioSeenIds.add(it.id) }

        val seedLabel = track.title.ifBlank { track.artists }
        val seedQuery = listOf(track.artists, track.title).filter { it.isNotBlank() }.joinToString(" ")
        _uiState.update {
            it.copy(
                radioState = RadioUiState(
                    active = true,
                    sessionId = sid,
                    seedLabel = seedLabel,
                    seedQuery = seedQuery,
                    seedVideoId = track.youtubeVideoId,
                    autoPlayInfinity = true,
                    isRefilling = true,
                    refillError = null,
                ),
                snackbarMessage = "Started Radio · Based on $seedLabel",
            )
        }
        playbackController.playQueue(listOf(track), 0, suppressAutoUpNext = true)
        prefetchMotionPosters(listOf(track), 0)
        refillRadioIfNeeded(sid)
    }

    fun startRadioFromArtist(artistName: String) {
        val clean = artistName.trim()
        if (clean.isBlank()) return
        val sid = radioSessionCounter.incrementAndGet()
        radioJob?.cancel()
        radioZeroYieldCount = 0
        radioFallbackUsed = false
        radioSeenIds.clear()
        _uiState.value.recentTracks.take(30).forEach { radioSeenIds.add(it.id) }

        _uiState.update {
            it.copy(
                radioState = RadioUiState(
                    active = true,
                    sessionId = sid,
                    seedLabel = clean,
                    seedQuery = clean,
                    seedVideoId = null,
                    autoPlayInfinity = true,
                    isRefilling = true,
                    refillError = null,
                ),
                snackbarMessage = "Starting $clean Radio…",
            )
        }

        radioJob = viewModelScope.launch(Dispatchers.IO) {
            val batch = runCatching { fetchRadioCandidates(seedVideoId = null, seedQuery = "$clean top songs", artistFallback = clean) }
                .getOrNull()
            if (radioSessionCounter.get() != sid) return@launch
            if (batch.isNullOrEmpty()) {
                _uiState.update { cur ->
                    if (cur.radioState.sessionId != sid) cur
                    else cur.copy(
                        radioState = cur.radioState.copy(
                            isRefilling = false,
                            refillError = "Couldn't load tracks for $clean Radio.",
                        ),
                    )
                }
                return@launch
            }
            batch.forEach { radioSeenIds.add(it.id) }
            val leadVideo = batch.firstOrNull()?.youtubeVideoId
            withContext(Dispatchers.Main.immediate) {
                if (radioSessionCounter.get() != sid) return@withContext
                playbackController.playQueue(batch, 0, suppressAutoUpNext = true)
                _uiState.update { cur ->
                    if (cur.radioState.sessionId != sid) cur
                    else cur.copy(
                        radioState = cur.radioState.copy(
                            seedVideoId = leadVideo ?: cur.radioState.seedVideoId,
                            isRefilling = false,
                            refillError = null,
                        ),
                    )
                }
            }
            prefetchMotionPosters(batch, 0)
        }
    }

    private fun refillRadioIfNeeded(expectedSessionId: Long) {
        radioJob?.cancel()
        radioJob = viewModelScope.launch(Dispatchers.IO) {
            radioRefillMutex.withLock {
                if (radioSessionCounter.get() != expectedSessionId) return@withLock
                val radio = _uiState.value.radioState
                if (!radio.active || radio.sessionId != expectedSessionId || !radio.autoPlayInfinity) return@withLock

                _uiState.update { cur ->
                    if (cur.radioState.sessionId != expectedSessionId) cur
                    else cur.copy(radioState = cur.radioState.copy(isRefilling = true, refillError = null))
                }

                val pState = playbackController.state.value
                val anchorVid = pState.queue.lastOrNull()?.youtubeVideoId
                    ?: pState.currentTrack?.youtubeVideoId
                    ?: radio.seedVideoId
                val queuedIds = pState.queue.mapTo(HashSet()) { it.id }

                val result = runCatching {
                    val primary = fetchRadioCandidates(
                        seedVideoId = anchorVid,
                        seedQuery = radio.seedQuery,
                        artistFallback = radio.seedLabel,
                    )
                    var novel = primary.filter { it.id !in queuedIds && it.id !in radioSeenIds }
                    if (novel.isEmpty() && !radioFallbackUsed) {
                        radioFallbackUsed = true
                        val broader = fetchRadioCandidates(
                            seedVideoId = null,
                            seedQuery = "${radio.seedLabel} mix",
                            artistFallback = radio.seedLabel,
                        )
                        novel = broader.filter { it.id !in queuedIds && it.id !in radioSeenIds }
                    }
                    novel.take(8)
                }

                if (radioSessionCounter.get() != expectedSessionId) return@withLock

                result.onFailure {
                    _uiState.update { cur ->
                        if (cur.radioState.sessionId != expectedSessionId) cur
                        else cur.copy(
                            radioState = cur.radioState.copy(
                                isRefilling = false,
                                refillError = "Radio refill paused — tap Retry when back online.",
                            ),
                        )
                    }
                }.onSuccess { novel ->
                    if (novel.isEmpty()) {
                        radioZeroYieldCount += 1
                        val pauseAuto = radioZeroYieldCount >= 2
                        _uiState.update { cur ->
                            if (cur.radioState.sessionId != expectedSessionId) cur
                            else cur.copy(
                                radioState = cur.radioState.copy(
                                    isRefilling = false,
                                    autoPlayInfinity = if (pauseAuto) false else cur.radioState.autoPlayInfinity,
                                    refillError = if (pauseAuto) "No more unique tracks found for this station." else null,
                                ),
                            )
                        }
                        return@withLock
                    }
                    radioZeroYieldCount = 0
                    novel.forEach { radioSeenIds.add(it.id) }
                    withContext(Dispatchers.Main.immediate) {
                        if (radioSessionCounter.get() != expectedSessionId) return@withContext
                        playbackController.appendToQueue(novel)
                        _uiState.update { cur ->
                            if (cur.radioState.sessionId != expectedSessionId) cur
                            else cur.copy(
                                radioState = cur.radioState.copy(
                                    isRefilling = false,
                                    refillError = null,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun fetchRadioCandidates(
        seedVideoId: String?,
        seedQuery: String,
        artistFallback: String,
    ): List<MovementTrack> = coroutineScope {
        val raw = if (!seedVideoId.isNullOrBlank()) {
            val upNext = runCatching { InnerTubeClient.getUpNextRecommendations(seedVideoId, limit = 12) }
                .getOrElse { emptyList() }
            if (upNext.isNotEmpty()) upNext
            else InnerTubeClient.searchSongs(seedQuery.ifBlank { artistFallback }, limit = 14)
        } else {
            InnerTubeClient.searchSongs(seedQuery.ifBlank { artistFallback }, limit = 14)
        }
        raw.distinctBy { it.videoId }.take(10).mapIndexed { idx, rec ->
            async {
                val apple = if (idx < 6) runCatching { appleClient.enrich(rec.title, rec.artist) }.getOrNull() else null
                val artUrl = apple?.artworkUrl ?: rec.youtubeThumbnailUrl
                MovementTrack(
                    id = "yt_${rec.videoId}",
                    recordingId = "yt_rec_${rec.videoId}",
                    workId = "yt_work_${rec.videoId}",
                    workTitle = apple?.albumName ?: rec.album,
                    composerName = apple?.canonicalArtist ?: rec.artist,
                    composerShort = (apple?.canonicalArtist ?: rec.artist).uppercase().take(18),
                    catalogNumber = "",
                    title = apple?.canonicalTitle ?: rec.title,
                    artists = apple?.canonicalArtist ?: rec.artist,
                    durationMs = rec.durationMs,
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = rec.title.take(2).uppercase(),
                        uri = artUrl,
                    ),
                    youtubeVideoId = rec.videoId,
                    recordLabel = if (apple != null) "Apple Music · Radio" else "YouTube Music · Radio",
                )
            }
        }.awaitAll()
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


    fun setFontStyle(style: AppFontStyle) {
        _uiState.update { it.copy(fontStyle = style) }
        viewModelScope.launch { prefs.setFontStyle(style) }
    }

    fun setArtistPageStyle(style: ArtistPageStyle) {
        _uiState.update { it.copy(artistPageStyle = style) }
        viewModelScope.launch { prefs.setArtistPageStyle(style) }
    }

    fun setAlbumPageStyle(style: AlbumPageStyle) {
        _uiState.update { it.copy(albumPageStyle = style) }
        viewModelScope.launch { prefs.setAlbumPageStyle(style) }
    }

    fun setPlayerArtworkStyle(style: PlayerArtworkStyle) {
        _uiState.update { it.copy(playerArtworkStyle = style) }
        viewModelScope.launch { prefs.setPlayerArtworkStyle(style) }
    }

    fun setPlayerBackgroundStyle(style: PlayerBackgroundStyle) {
        _uiState.update { it.copy(playerBackgroundStyle = style) }
        viewModelScope.launch { prefs.setPlayerBackgroundStyle(style) }
    }

    fun setScrollTopBarMode(mode: ScrollTopBarMode) {
        _uiState.update { it.copy(scrollTopBarMode = mode) }
        viewModelScope.launch { prefs.setScrollTopBarMode(mode) }
    }

    fun toggleDownloadTrack(track: MovementTrack) {
        val alreadyDownloaded = _uiState.value.downloadedTracks.any { it.id == track.id }
        if (alreadyDownloaded) {
            viewModelScope.launch {
                offlineManager.removeDownload(track.id)
                showMessage("Removed offline download")
            }
        } else {
            showMessage("Downloading ${track.title}…")
            viewModelScope.launch {
                val res = offlineManager.downloadTrack(track, _uiState.value.losslessAudioEnabled, wifiOnly = _uiState.value.downloadWifiOnly)
                if (res.isSuccess) {
                    showMessage("Downloaded ${track.title} for offline playback")
                } else {
                    showMessage("Download failed: ${res.exceptionOrNull()?.message ?: "try again"}")
                }
            }
        }
    }

    fun toggleFollowArtist(composer: Composer) {
        val isFollowing = _uiState.value.followedArtists.any { it.id == composer.id }
        viewModelScope.launch(Dispatchers.IO) {
            if (isFollowing) {
                dao.deleteFollowedArtist(composer.id)
                showMessage("Unfollowed ${composer.name}")
            } else {
                dao.upsertFollowedArtist(
                    FollowedArtistEntity(
                        artistId = composer.id,
                        name = composer.name,
                        genre = composer.eraYears.ifBlank { "Artist" },
                        artworkUri = composer.artwork.uri,
                    ),
                )
                showMessage("Following ${composer.name}")
            }
        }
    }

    fun openAlbumForTrack(track: MovementTrack) {
        val existing = findRecording(track.recordingId)
        if (existing != null) {
            navigate(ClassicalRoute.RecordingDetail(existing.id))
            return
        }
        val query = "${track.workTitle} ${track.artists}".trim().ifBlank { track.title }
        showMessage("Opening album…")
        viewModelScope.launch(Dispatchers.IO) {
            val catalog = runCatching { appleClient.searchCatalog(query) }.getOrNull()
            val match = catalog?.albums?.firstOrNull()
            if (match != null) {
                val rec = Recording(
                    id = "am_album_${match.id}",
                    workId = "am_work_${match.id}",
                    composerId = "am_artist_${match.artistId}",
                    composerName = match.artistName,
                    composerShort = match.artistName.uppercase().take(18),
                    title = match.title,
                    catalogNumber = "",
                    artists = match.artistName,
                    year = match.year,
                    recordLabel = "Apple Music",
                    artwork = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = match.title.take(2).uppercase(),
                        uri = match.artworkUrl ?: track.artwork.uri,
                    ),
                    traits = listOf(AudioTrait.LOSSLESS),
                    tracks = emptyList(),
                )
                _uiState.update { cur -> cur.copy(cachedAlbums = cur.cachedAlbums + (rec.id to rec)) }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    navigate(ClassicalRoute.RecordingDetail(rec.id))
                }
            } else {
                showMessage("Album not found")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setDesignStyle(style: AppDesignStyle) {
        _uiState.update { it.copy(designStyle = style, fontStyle = AppFontStyle.FOLLOW_STYLE) }
        viewModelScope.launch {
            prefs.setDesignStyle(style)
            prefs.setFontStyle(AppFontStyle.FOLLOW_STYLE)
        }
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

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        _uiState.update { it.copy(crossfadeSeconds = clamped) }
        viewModelScope.launch { prefs.setCrossfadeSeconds(clamped) }
    }

    fun setMediaCacheCapMb(capMb: Int) {
        val clamped = capMb.coerceIn(256, 4096)
        _uiState.update { it.copy(mediaCacheCapMb = clamped) }
        MediaCacheProvider.saveCapMbForNextLaunch(getApplication(), clamped)
        viewModelScope.launch { prefs.setMediaCacheCapMb(clamped) }
    }

    fun refreshMediaCacheUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = MediaCacheProvider.getUsageBytes(getApplication())
            _uiState.update { it.copy(mediaCacheUsageBytes = bytes) }
        }
    }

    fun clearMediaCache() {
        LyricsRepository.clearDiskCache()
        viewModelScope.launch(Dispatchers.IO) {
            val remaining = MediaCacheProvider.clearCache(getApplication())
            _uiState.update { it.copy(mediaCacheUsageBytes = remaining) }
            showMessage("Media cache cleared")
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        _uiState.update { it.copy(eqEnabled = enabled) }
        viewModelScope.launch { prefs.setEqEnabled(enabled) }
    }

    fun selectEqPreset(presetName: String) {
        val bands = EqPresets.bandsFor(presetName)
        _uiState.update { it.copy(eqPresetName = presetName, eqBandsDb = bands) }
        viewModelScope.launch { prefs.setEqPreset(presetName, bands) }
    }

    fun setEqBand(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..9) return
        val updated = _uiState.value.eqBandsDb.toMutableList()
        if (updated.size != 10) return
        updated[bandIndex] = gainDb.coerceIn(-12f, 12f)
        _uiState.update { it.copy(eqPresetName = "Custom", eqBandsDb = updated) }
        viewModelScope.launch { prefs.setEqPreset("Custom", updated) }
    }

    fun resetEqFlat() {
        selectEqPreset("Flat")
    }

    fun setSoundCheckEnabled(enabled: Boolean) {
        _uiState.update { it.copy(soundCheckEnabled = enabled) }
        viewModelScope.launch { prefs.setSoundCheckEnabled(enabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        playbackController.setPlaybackSpeed(clamped)
        viewModelScope.launch { prefs.setPlaybackSpeed(clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        playbackController.setSleepTimerMinutes(minutes)
        if (minutes > 0) showMessage("Sleep timer set for $minutes min") else showMessage("Sleep timer off")
    }

    fun setSleepTimerEndOfTrack() {
        playbackController.setSleepTimerEndOfTrack()
        showMessage("Playback will stop at end of track")
    }


    fun openAddToPlaylist(track: MovementTrack) {
        _uiState.update { it.copy(addToPlaylistTarget = track) }
    }

    fun dismissAddToPlaylist() {
        _uiState.update { it.copy(addToPlaylistTarget = null) }
    }

    fun findUserPlaylist(playlistId: String): UserPlaylistUi? =
        _uiState.value.userPlaylists.firstOrNull { it.id == playlistId }

    fun createUserPlaylist(name: String, initialTrack: MovementTrack? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val id = "upl_${System.currentTimeMillis()}_${(1000..9999).random()}"
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            dao.upsertUserPlaylist(
                UserPlaylistEntity(
                    playlistId = id,
                    name = trimmed,
                    artworkUri = initialTrack?.artwork?.uri,
                    createdAtMs = now,
                    updatedAtMs = now,
                ),
            )
            if (initialTrack != null) {
                dao.upsertPlaylistTrack(
                    PlaylistTrackEntity(
                        playlistId = id,
                        trackId = initialTrack.id,
                        position = 0,
                        title = initialTrack.title,
                        artist = initialTrack.artists.ifBlank { initialTrack.composerName },
                        album = initialTrack.workTitle,
                        durationMs = initialTrack.durationMs,
                        artworkUri = initialTrack.artwork.uri,
                        youtubeVideoId = initialTrack.youtubeVideoId,
                        audioUri = initialTrack.audioUri,
                    ),
                )
            }
            showMessage(if (initialTrack != null) "Added to '$trimmed'" else "Created '$trimmed'")
        }
    }

    fun renameUserPlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.renameUserPlaylist(playlistId, trimmed)
            showMessage("Renamed to '$trimmed'")
        }
    }

    fun deleteUserPlaylist(playlistId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteTracksForPlaylist(playlistId)
            dao.deleteUserPlaylist(playlistId)
            showMessage("Playlist deleted")
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: MovementTrack) {
        val plName = findUserPlaylist(playlistId)?.name ?: "Playlist"
        viewModelScope.launch(Dispatchers.IO) {
            val nextPos = dao.getMaxPlaylistPosition(playlistId) + 1
            dao.upsertPlaylistTrack(
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    trackId = track.id,
                    position = nextPos,
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    durationMs = track.durationMs,
                    artworkUri = track.artwork.uri,
                    youtubeVideoId = track.youtubeVideoId,
                    audioUri = track.audioUri,
                ),
            )
            dao.touchUserPlaylist(playlistId, artworkUri = track.artwork.uri)
            showMessage("Added to '$plName'")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deletePlaylistTrack(playlistId, trackId)
            dao.touchUserPlaylist(playlistId)
            showMessage("Removed from playlist")
        }
    }

    fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) {
        if (orderedTrackIds.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.commitPlaylistOrder(playlistId, orderedTrackIds)
        }
    }

    fun createUserPlaylistWithTracks(name: String, tracks: List<MovementTrack>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val unique = tracks.distinctBy { it.id }
        val id = "upl_${System.currentTimeMillis()}_${(1000..9999).random()}"
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val plEntity = UserPlaylistEntity(
                playlistId = id,
                name = trimmed,
                artworkUri = unique.firstOrNull { !it.artwork.uri.isNullOrBlank() }?.artwork?.uri,
                createdAtMs = now,
                updatedAtMs = now,
            )
            val trackEntities = unique.mapIndexed { idx, track ->
                PlaylistTrackEntity(
                    playlistId = id,
                    trackId = track.id,
                    position = idx,
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    durationMs = track.durationMs,
                    artworkUri = track.artwork.uri,
                    youtubeVideoId = track.youtubeVideoId,
                    audioUri = track.audioUri,
                )
            }
            dao.createPlaylistWithTracks(plEntity, trackEntities)
            val countLabel = if (unique.size == 1) "1 song" else "${unique.size} songs"
            showMessage("Saved '$trimmed' ($countLabel)")
        }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        val tracks = findUserPlaylist(playlistId)?.tracks ?: return
        if (fromIndex !in tracks.indices || toIndex !in tracks.indices || fromIndex == toIndex) return
        val reorderedIds = tracks.map { it.id }.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        reorderPlaylistTracks(playlistId, reorderedIds)
    }

    fun playUserPlaylist(playlistId: String, shuffled: Boolean = false) {
        val tracks = findUserPlaylist(playlistId)?.tracks ?: return
        if (tracks.isEmpty()) return
        val list = if (shuffled) tracks.shuffled() else tracks
        playbackController.playQueue(list, 0)
    }


    fun setDownloadWifiOnly(enabled: Boolean) {
        _uiState.update { it.copy(downloadWifiOnly = enabled) }
        viewModelScope.launch { prefs.setDownloadWifiOnly(enabled) }
    }

    fun refreshOfflineStorageBytes() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = offlineManager.getTotalOfflineBytes()
            _uiState.update { it.copy(offlineStorageBytes = bytes) }
        }
    }

    fun cancelDownload(trackId: String) {
        offlineManager.cancelDownload(trackId)
        showMessage("Download cancelled")
    }

    fun removeDownloadedTrack(trackId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            offlineManager.removeDownload(trackId)
            val bytes = offlineManager.getTotalOfflineBytes()
            _uiState.update { it.copy(offlineStorageBytes = bytes) }
            showMessage("Removed download")
        }
    }

    fun clearAllDownloads() {
        val ids = _uiState.value.downloadedTracks.map { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            offlineManager.removeAllDownloads(ids)
            _uiState.update { it.copy(offlineStorageBytes = 0L) }
            showMessage("Cleared all downloads")
        }
    }

    fun downloadTrackList(tracks: List<MovementTrack>, label: String) {
        if (tracks.isEmpty()) return
        val wifiOnly = _uiState.value.downloadWifiOnly
        if (wifiOnly && !offlineManager.isWifiConnected()) {
            showMessage("Wi-Fi only downloads enabled")
            return
        }
        showMessage("Downloading $label (${tracks.size} songs)…")
        offlineManager.enqueueBatchDownload(
            tracks = tracks,
            preferLossless = _uiState.value.losslessAudioEnabled,
            wifiOnly = wifiOnly,
            scope = viewModelScope,
        ) { ok, fail, skippedWifi ->
            refreshOfflineStorageBytes()
            when {
                skippedWifi -> showMessage("Wi-Fi only downloads enabled")
                ok > 0 && fail == 0 -> showMessage("Downloaded $ok songs from $label")
                ok > 0 -> showMessage("Downloaded $ok songs ($fail failed)")
                fail > 0 -> showMessage("Download failed for $label")
                else -> showMessage("All songs already downloaded")
            }
        }
    }

    fun cancelSleepTimer() {
        playbackController.cancelSleepTimer()
        showMessage("Sleep timer cancelled")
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
    fun loadOfflineLyrics(trackId: String): com.classical.clone.data.lyrics.LyricsFetchResult? = offlineManager.readOfflineLyrics(trackId)

    fun findRecording(id: String): Recording? = _uiState.value.allRecordings.find { it.id == id }
    fun findPlaylist(id: String): ClassicalPlaylist? = _uiState.value.allPlaylists.find { it.id == id }

    override fun onCleared() {
        super.onCleared()
        onlineSearchJob?.cancel()
        homeLoadJob?.cancel()
        playbackController.release()
    }

    // Wave 4: Optional ListenBrainz Scrobbling & Library JSON Backup/Restore
    fun setListenBrainzEnabled(enabled: Boolean) {
        _uiState.update { it.copy(listenBrainzEnabled = enabled) }
        viewModelScope.launch { prefs.setListenBrainzEnabled(enabled) }
    }

    fun setListenBrainzToken(token: String) {
        val clean = token.trim()
        _uiState.update { it.copy(listenBrainzToken = clean) }
        viewModelScope.launch { prefs.setListenBrainzToken(clean) }
    }

    fun testAndSaveListenBrainzToken(token: String) {
        val clean = token.trim()
        viewModelScope.launch {
            prefs.setListenBrainzToken(clean)
            _uiState.update { it.copy(listenBrainzToken = clean) }
            if (clean.isBlank()) {
                _uiState.update { it.copy(snackbarMessage = "ListenBrainz token cleared") }
                return@launch
            }
            val user = ListenBrainzClient.validateToken(clean)
            if (user != null) {
                _uiState.update { it.copy(snackbarMessage = "ListenBrainz connected ($user)") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Token saved, but ListenBrainz validation failed") }
            }
        }
    }

    fun exportLibraryBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val json = LibraryBackupManager.exportJson(dao)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream")
                LibraryBackupManager.parsePreview(json)
            }
            val preview = res.getOrNull()
            if (preview != null) {
                _uiState.update { it.copy(snackbarMessage = "Exported ${preview.favoritesCount} favorites, ${preview.playlistsCount} playlists") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Backup export failed") }
            }
        }
    }

    fun prepareImportLibraryBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val preview = runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@runCatching null
                LibraryBackupManager.parsePreview(text)
            }.getOrNull()
            if (preview != null) {
                _uiState.update { it.copy(pendingBackupPreview = preview) }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Invalid Classical backup JSON file") }
            }
        }
    }

    fun dismissBackupPreview() {
        _uiState.update { it.copy(pendingBackupPreview = null) }
    }

    fun confirmImportLibraryBackup(mode: RestoreMode) {
        val preview = _uiState.value.pendingBackupPreview ?: return
        _uiState.update { it.copy(pendingBackupPreview = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                LibraryBackupManager.restoreJson(dao, preview.rawJson, mode)
            }
            if (res.isSuccess) {
                val modeLabel = if (mode == RestoreMode.REPLACE) "Replaced" else "Merged"
                _uiState.update { it.copy(snackbarMessage = "$modeLabel library (${preview.favoritesCount} favorites, ${preview.playlistsCount} playlists)") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Library restore failed") }
            }
        }
    }
}
