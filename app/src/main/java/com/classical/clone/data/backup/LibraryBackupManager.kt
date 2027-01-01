package com.classical.clone.data.backup

import com.classical.clone.data.db.ClassicalDao
import com.classical.clone.data.db.FavoriteTrackEntity
import com.classical.clone.data.db.FollowedArtistEntity
import com.classical.clone.data.db.PlaylistTrackEntity
import com.classical.clone.data.db.RecentTrackEntity
import com.classical.clone.data.db.SavedAlbumEntity
import com.classical.clone.data.db.UserPlaylistEntity
import org.json.JSONArray
import org.json.JSONObject

enum class RestoreMode {
    MERGE,
    REPLACE,
}

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val favoritesCount: Int,
    val playlistsCount: Int,
    val playlistTracksCount: Int,
    val artistsCount: Int,
    val albumsCount: Int,
    val recentsCount: Int,
    val rawJson: String,
) {
    val totalItems: Int
        get() = favoritesCount + playlistsCount + artistsCount + albumsCount + recentsCount
}

/**
 * Self-contained JSON library backup/restore manager (schema v1).
 * Intentionally excludes credentials such as ListenBrainz user tokens.
 */
object LibraryBackupManager {
    private const val SCHEMA_VERSION = 1

    suspend fun exportJson(dao: ClassicalDao): String {
        val root = JSONObject()
        root.put("app", "com.classical.clone")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMs", System.currentTimeMillis())

        val favArr = JSONArray()
        dao.getAllFavoriteTracks().forEach { e ->
            favArr.put(JSONObject().apply {
                put("trackId", e.trackId)
                put("title", e.title)
                put("artist", e.artist)
                put("artworkUri", e.artworkUri ?: JSONObject.NULL)
                put("addedAtMs", e.addedAtMs)
            })
        }
        root.put("favorites", favArr)

        val plArr = JSONArray()
        dao.getAllUserPlaylists().forEach { p ->
            plArr.put(JSONObject().apply {
                put("playlistId", p.playlistId)
                put("name", p.name)
                put("description", p.description)
                put("artworkUri", p.artworkUri ?: JSONObject.NULL)
                put("createdAtMs", p.createdAtMs)
                put("updatedAtMs", p.updatedAtMs)
            })
        }
        root.put("userPlaylists", plArr)

        val ptArr = JSONArray()
        dao.getAllPlaylistTracks().forEach { pt ->
            ptArr.put(JSONObject().apply {
                put("playlistId", pt.playlistId)
                put("trackId", pt.trackId)
                put("position", pt.position)
                put("title", pt.title)
                put("artist", pt.artist)
                put("album", pt.album)
                put("durationMs", pt.durationMs)
                put("artworkUri", pt.artworkUri ?: JSONObject.NULL)
                put("youtubeVideoId", pt.youtubeVideoId ?: JSONObject.NULL)
                put("audioUri", pt.audioUri ?: JSONObject.NULL)
                put("addedAtMs", pt.addedAtMs)
            })
        }
        root.put("playlistTracks", ptArr)

        val artArr = JSONArray()
        dao.getAllFollowedArtists().forEach { a ->
            artArr.put(JSONObject().apply {
                put("artistId", a.artistId)
                put("name", a.name)
                put("genre", a.genre)
                put("artworkUri", a.artworkUri ?: JSONObject.NULL)
                put("followedAtMs", a.followedAtMs)
            })
        }
        root.put("followedArtists", artArr)

        val albArr = JSONArray()
        dao.getAllSavedAlbums().forEach { al ->
            albArr.put(JSONObject().apply {
                put("albumId", al.albumId)
                put("title", al.title)
                put("artistName", al.artistName)
                put("artistId", al.artistId)
                put("year", al.year)
                put("artworkUri", al.artworkUri ?: JSONObject.NULL)
                put("savedAtMs", al.savedAtMs)
            })
        }
        root.put("savedAlbums", albArr)

        val recArr = JSONArray()
        dao.getAllRecentTracks().forEach { r ->
            recArr.put(JSONObject().apply {
                put("trackId", r.trackId)
                put("videoId", r.videoId ?: JSONObject.NULL)
                put("title", r.title)
                put("artist", r.artist)
                put("album", r.album)
                put("durationMs", r.durationMs)
                put("artworkUri", r.artworkUri ?: JSONObject.NULL)
                put("playedAtMs", r.playedAtMs)
                put("playCount", r.playCount)
            })
        }
        root.put("recentTracks", recArr)

        return root.toString(2)
    }

    fun parsePreview(json: String): BackupPreview? = runCatching {
        val root = JSONObject(json)
        val version = root.optInt("schemaVersion", 0)
        if (version <= 0) return null
        BackupPreview(
            schemaVersion = version,
            exportedAtMs = root.optLong("exportedAtMs", 0L),
            favoritesCount = root.optJSONArray("favorites")?.length() ?: 0,
            playlistsCount = root.optJSONArray("userPlaylists")?.length() ?: 0,
            playlistTracksCount = root.optJSONArray("playlistTracks")?.length() ?: 0,
            artistsCount = root.optJSONArray("followedArtists")?.length() ?: 0,
            albumsCount = root.optJSONArray("savedAlbums")?.length() ?: 0,
            recentsCount = root.optJSONArray("recentTracks")?.length() ?: 0,
            rawJson = json,
        )
    }.getOrNull()

    suspend fun restoreJson(dao: ClassicalDao, json: String, mode: RestoreMode): BackupPreview {
        val preview = parsePreview(json) ?: error("Invalid Classical backup file")
        val root = JSONObject(json)

        if (mode == RestoreMode.REPLACE) {
            dao.clearAllFavoriteTracks()
            dao.clearAllPlaylistTracks()
            dao.clearAllUserPlaylists()
            dao.clearAllFollowedArtists()
            dao.clearAllSavedAlbums()
            dao.clearAllRecentTracks()
        }

        root.optJSONArray("favorites")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("trackId")
                if (id.isBlank()) continue
                dao.upsertFavorite(
                    FavoriteTrackEntity(
                        trackId = id,
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        artworkUri = o.optNullableString("artworkUri"),
                        addedAtMs = o.optLong("addedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
        }

        root.optJSONArray("userPlaylists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("playlistId")
                if (id.isBlank()) continue
                dao.upsertUserPlaylist(
                    UserPlaylistEntity(
                        playlistId = id,
                        name = o.optString("name").ifBlank { "Playlist" },
                        description = o.optString("description"),
                        artworkUri = o.optNullableString("artworkUri"),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
        }

        root.optJSONArray("playlistTracks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pid = o.optString("playlistId")
                if (pid.isBlank()) continue
                val tid = o.optString("trackId")
                if (tid.isBlank()) continue
                dao.upsertPlaylistTrack(
                    PlaylistTrackEntity(
                        playlistId = pid,
                        trackId = tid,
                        position = o.optInt("position", i),
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        album = o.optString("album"),
                        durationMs = o.optLong("durationMs", 0L),
                        artworkUri = o.optNullableString("artworkUri"),
                        youtubeVideoId = o.optNullableString("youtubeVideoId"),
                        audioUri = o.optNullableString("audioUri"),
                        addedAtMs = o.optLong("addedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
        }

        root.optJSONArray("followedArtists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("artistId")
                if (id.isBlank()) continue
                dao.upsertFollowedArtist(
                    FollowedArtistEntity(
                        artistId = id,
                        name = o.optString("name"),
                        genre = o.optString("genre"),
                        artworkUri = o.optNullableString("artworkUri"),
                        followedAtMs = o.optLong("followedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
        }

        root.optJSONArray("savedAlbums")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("albumId")
                if (id.isBlank()) continue
                dao.upsertSavedAlbum(
                    SavedAlbumEntity(
                        albumId = id,
                        title = o.optString("title"),
                        artistName = o.optString("artistName"),
                        artistId = o.optString("artistId"),
                        year = o.optInt("year", 0),
                        artworkUri = o.optNullableString("artworkUri"),
                        savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis()),
                    ),
                )
            }
        }

        root.optJSONArray("recentTracks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("trackId")
                if (id.isBlank()) continue
                dao.upsertRecentTrack(
                    RecentTrackEntity(
                        trackId = id,
                        videoId = o.optNullableString("videoId"),
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        album = o.optString("album"),
                        durationMs = o.optLong("durationMs", 0L),
                        artworkUri = o.optNullableString("artworkUri"),
                        playedAtMs = o.optLong("playedAtMs", System.currentTimeMillis()),
                        playCount = o.optInt("playCount", 1).coerceAtLeast(1),
                    ),
                )
            }
        }

        return preview
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }
}
