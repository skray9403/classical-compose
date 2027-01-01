package com.classical.clone.data.remote

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.AudioTrait
import com.classical.clone.data.ClassicalPlaylist
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.Recording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
data class LiveHomeShelf(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<MovementTrack>,
)

@Immutable
data class LiveHomeFeed(
    val heroPlaylists: List<ClassicalPlaylist> = emptyList(),
    val topSongs: List<MovementTrack> = emptyList(),
    val topAlbums: List<Recording> = emptyList(),
    val ytShelves: List<LiveHomeShelf> = emptyList(),
    val allTracks: List<MovementTrack> = emptyList(),
)

/**
 * Fetches 100% live Home screen recommendations blending:
 * - Apple Music Top Songs & Top Albums RSS Charts (1000x1000 artwork priority)
 * - YouTube Music live Home shelves (FEmusic_home) enriched with verified Apple Music artwork
 * Zero hardcoded demo tracks.
 */
class HomeFeedRepository(
    private val appleClient: AppleMusicMetadataClient,
) {
    private val palettePairs = listOf(
        Color(0xFF3B1D2A) to Color(0xFF6B2D45),
        Color(0xFF1A2A44) to Color(0xFF2D4B7A),
        Color(0xFF2A2138) to Color(0xFF4D3A69),
        Color(0xFF1B332C) to Color(0xFF2D5B4E),
        Color(0xFF3D2719) to Color(0xFF6E472D),
        Color(0xFF282832) to Color(0xFF444454),
    )

    private fun paletteFor(seed: String, uri: String?): ArtworkPalette {
        val pair = palettePairs[abs(seed.hashCode()) % palettePairs.size]
        return ArtworkPalette(
            primary = pair.first,
            secondary = pair.second,
            accent = Color(0xFFFA2D48),
            monogram = seed.take(2).uppercase(),
            uri = uri,
        )
    }

    suspend fun fetchLiveHome(): LiveHomeFeed = withContext(Dispatchers.IO) {
        coroutineScope {
            val appleSongsDeferred = async { appleClient.fetchTopSongs(limit = 25) }
            val appleAlbumsDeferred = async { appleClient.fetchTopAlbums(limit = 20) }
            val ytHomeDeferred = async { InnerTubeClient.getHomeRecommendations(maxShelves = 5) }

            val appleSongs = appleSongsDeferred.await()
            val appleAlbums = appleAlbumsDeferred.await()
            val ytShelvesRaw = ytHomeDeferred.await()

            val topSongTracks = appleSongs.map { s ->
                MovementTrack(
                    id = "am_song_${s.id}",
                    recordingId = "am_rec_${s.id}",
                    workId = "am_work_${s.id}",
                    workTitle = s.album,
                    composerName = s.artist,
                    composerShort = s.artist.uppercase().take(18),
                    catalogNumber = "",
                    title = s.title,
                    artists = s.artist,
                    durationMs = 210_000L,
                    artwork = paletteFor(s.title, s.artworkUrl),
                    youtubeVideoId = null,
                    traits = listOf(AudioTrait.LOSSLESS),
                    recordLabel = "Apple Music",
                )
            }

            // Enrich first 6 items of each YT Music shelf with verified Apple Music 1000x1000 art
            val ytShelves = ytShelvesRaw.mapIndexed { sIdx, shelf ->
                val tracks = shelf.tracks.mapIndexed { idx, t ->
                    async {
                        val apple = if (idx < 6) appleClient.enrich(t.title, t.artist) else null
                        val artUrl = apple?.artworkUrl ?: t.youtubeThumbnailUrl
                        MovementTrack(
                            id = "yt_${t.videoId}",
                            recordingId = "yt_rec_${t.videoId}",
                            workId = "yt_work_${t.videoId}",
                            workTitle = apple?.albumName ?: t.album,
                            composerName = apple?.canonicalArtist ?: t.artist,
                            composerShort = (apple?.canonicalArtist ?: t.artist).uppercase().take(18),
                            catalogNumber = "",
                            title = apple?.canonicalTitle ?: t.title,
                            artists = apple?.canonicalArtist ?: t.artist,
                            durationMs = t.durationMs,
                            artwork = paletteFor(t.title, artUrl),
                            youtubeVideoId = t.videoId,
                            traits = listOf(AudioTrait.LOSSLESS),
                            recordLabel = if (apple != null) "Apple Music · YouTube" else "YouTube Music",
                        )
                    }
                }.awaitAll()
                LiveHomeShelf(
                    id = "yt_shelf_$sIdx",
                    title = shelf.title,
                    subtitle = "YouTube Music",
                    tracks = tracks,
                )
            }.filter { it.tracks.isNotEmpty() }

            val topAlbums = appleAlbums.map { alb ->
                Recording(
                    id = "am_alb_${alb.id}",
                    workId = "am_alb_${alb.id}",
                    composerId = alb.artist,
                    composerName = alb.artist,
                    composerShort = alb.artist.uppercase().take(18),
                    title = alb.title,
                    catalogNumber = "",
                    artists = alb.artist,
                    year = alb.releaseYear,
                    recordLabel = alb.genre,
                    artwork = paletteFor(alb.title, alb.artworkUrl),
                    traits = listOf(AudioTrait.LOSSLESS),
                    tracks = emptyList(),
                )
            }

            // Build Hero Carousel playlists from live Apple Music Top Songs + live YT Music shelves
            val heroPlaylists = buildList {
                if (topSongTracks.isNotEmpty()) {
                    add(
                        ClassicalPlaylist(
                            id = "live_pl_apple_top",
                            eyebrow = "APPLE MUSIC CHARTS",
                            title = "Top Songs Right Now",
                            curator = "Apple Music · Updated Live",
                            updatedLabel = "TOP ${topSongTracks.size}",
                            editorialNotes = "Live top-played tracks from Apple Music Charts, streamed directly via YouTube Music.",
                            artwork = topSongTracks.first().artwork,
                            trackIds = topSongTracks.map { it.id },
                        ),
                    )
                }
                ytShelves.take(4).forEachIndexed { idx, shelf ->
                    val firstTrack = shelf.tracks.firstOrNull() ?: return@forEachIndexed
                    add(
                        ClassicalPlaylist(
                            id = "live_pl_yt_$idx",
                            eyebrow = "YOUTUBE MUSIC",
                            title = shelf.title,
                            curator = "Recommended For You",
                            updatedLabel = "${shelf.tracks.size} TRACKS",
                            editorialNotes = "Live YouTube Music home recommendations enriched with Apple Music high-resolution artwork.",
                            artwork = firstTrack.artwork,
                            trackIds = shelf.tracks.map { it.id },
                        ),
                    )
                }
            }

            val allTracks = (topSongTracks + ytShelves.flatMap { it.tracks }).distinctBy { it.id }

            LiveHomeFeed(
                heroPlaylists = heroPlaylists,
                topSongs = topSongTracks,
                topAlbums = topAlbums,
                ytShelves = ytShelves,
                allTracks = allTracks,
            )
        }
    }

    data class LoadedAlbumBundle(
        val tracks: List<MovementTrack> = emptyList(),
        val canonicalArtworkUrl: String? = null,
        val genre: String? = null,
        val releaseDateLabel: String? = null,
        val copyright: String? = null,
        val editorialNotes: String? = null,
        val isExplicit: Boolean = false,
    )

    suspend fun loadAlbumBundle(album: Recording): LoadedAlbumBundle = withContext(Dispatchers.IO) {
        val rawId = Regex("(\\d{5,})$").find(album.id)?.groupValues?.getOrNull(1)
            ?: return@withContext LoadedAlbumBundle(tracks = album.tracks)
        val ampBundle = runCatching {
            AppleMotionPosterClient.fetchAlbumBundleFromAmp(rawId, album.title, album.artists)
        }.getOrNull()
        val fetched = if (ampBundle != null && ampBundle.tracks.isNotEmpty()) {
            ampBundle.tracks
        } else {
            appleClient.fetchAlbumTracks(rawId, album.title, album.artists)
        }
        val effectiveArt = ampBundle?.canonicalArtworkUrl ?: album.artwork.uri
        val tracks = fetched.map { t ->
            MovementTrack(
                id = "am_trk_${t.id}",
                recordingId = album.id,
                workId = album.id,
                workTitle = album.title.ifBlank { t.album },
                composerName = t.artist,
                composerShort = t.artist.uppercase().take(18),
                catalogNumber = ampBundle?.genre.orEmpty(),
                title = t.title,
                artists = t.artist,
                durationMs = t.durationMs,
                artwork = paletteFor(t.title, t.artworkUrl ?: effectiveArt),
                youtubeVideoId = null,
                traits = listOf(AudioTrait.LOSSLESS),
                recordLabel = ampBundle?.copyright ?: album.recordLabel,
                isExplicit = t.isExplicit,
                discNumber = t.discNumber,
            )
        }
        LoadedAlbumBundle(
            tracks = tracks,
            canonicalArtworkUrl = ampBundle?.canonicalArtworkUrl,
            genre = ampBundle?.genre,
            releaseDateLabel = ampBundle?.releaseDateLabel,
            copyright = ampBundle?.copyright,
            editorialNotes = ampBundle?.editorialNotes,
            isExplicit = ampBundle?.isExplicit ?: false,
        )
    }

    suspend fun loadAlbumTracks(album: Recording): List<MovementTrack> = loadAlbumBundle(album).tracks
}
