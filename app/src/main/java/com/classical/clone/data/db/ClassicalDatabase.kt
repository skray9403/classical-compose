package com.classical.clone.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "cached_apple_art")
data class CachedAppleArtEntity(
    @PrimaryKey val lookupKey: String,
    val artworkUrl: String?,
    val canonicalTitle: String?,
    val canonicalArtist: String?,
    val albumName: String?,
    val previewUrl: String?,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "recent_tracks")
data class RecentTrackEntity(
    @PrimaryKey val trackId: String,
    val videoId: String?,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val playedAtMs: Long = System.currentTimeMillis(),
    val playCount: Int = 1,
)


@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val localPath: String,
    val codecLabel: String,
    val bitrateKbps: Int,
    val sizeBytes: Long,
    val downloadedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "followed_artists")
data class FollowedArtistEntity(
    @PrimaryKey val artistId: String,
    val name: String,
    val genre: String,
    val artworkUri: String?,
    val followedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_albums")
data class SavedAlbumEntity(
    @PrimaryKey val albumId: String,
    val title: String,
    val artistName: String,
    val artistId: String,
    val year: Int,
    val artworkUri: String?,
    val savedAtMs: Long = System.currentTimeMillis(),
)


@Entity(tableName = "user_playlists")
data class UserPlaylistEntity(
    @PrimaryKey val playlistId: String,
    val name: String,
    val description: String = "",
    val artworkUri: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index(value = ["playlistId", "position"])],
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val position: Int,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUri: String?,
    val youtubeVideoId: String?,
    val audioUri: String?,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface ClassicalDao {
    @Query("SELECT trackId FROM favorite_tracks ORDER BY addedAtMs DESC")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteFavorite(trackId: String)

    @Query("SELECT `query` FROM search_history ORDER BY timestampMs DESC LIMIT 20")
    fun observeSearchHistory(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun deleteSearchQuery(query: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchQueries(entities: List<SearchHistoryEntity>)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("SELECT * FROM cached_apple_art WHERE lookupKey = :key LIMIT 1")
    suspend fun getCachedAppleArt(key: String): CachedAppleArtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCachedAppleArt(entity: CachedAppleArtEntity)

    @Query("SELECT * FROM recent_tracks ORDER BY playedAtMs DESC LIMIT 30")
    fun observeRecentTracks(): Flow<List<RecentTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentTrack(entity: RecentTrackEntity)

    @Query("SELECT * FROM favorite_tracks ORDER BY addedAtMs DESC")
    fun observeFavoriteTracks(): Flow<List<FavoriteTrackEntity>>

    @Query("SELECT * FROM downloaded_tracks ORDER BY downloadedAtMs DESC")
    fun observeDownloadedTracks(): Flow<List<DownloadedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadedTrack(entity: DownloadedTrackEntity)

    @Query("DELETE FROM downloaded_tracks WHERE trackId = :trackId")
    suspend fun deleteDownloadedTrack(trackId: String)

    @Query("SELECT * FROM followed_artists ORDER BY followedAtMs DESC")
    fun observeFollowedArtists(): Flow<List<FollowedArtistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowedArtist(entity: FollowedArtistEntity)

    @Query("DELETE FROM followed_artists WHERE artistId = :artistId")
    suspend fun deleteFollowedArtist(artistId: String)

    @Query("SELECT * FROM saved_albums ORDER BY savedAtMs DESC")
    fun observeSavedAlbums(): Flow<List<SavedAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedAlbum(entity: SavedAlbumEntity)

    @Query("DELETE FROM saved_albums WHERE albumId = :albumId")
    suspend fun deleteSavedAlbum(albumId: String)
    @Query("SELECT playCount FROM recent_tracks WHERE trackId = :trackId LIMIT 1")
    suspend fun getRecentPlayCount(trackId: String): Int?

    @Query("SELECT * FROM recent_tracks ORDER BY playCount DESC, playedAtMs DESC LIMIT 30")
    fun observeMostPlayedTracks(): Flow<List<RecentTrackEntity>>

    @Query("SELECT * FROM user_playlists ORDER BY updatedAtMs DESC")
    fun observeUserPlaylists(): Flow<List<UserPlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserPlaylist(entity: UserPlaylistEntity)

    @Query("UPDATE user_playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE playlistId = :playlistId")
    suspend fun renameUserPlaylist(playlistId: String, name: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query("UPDATE user_playlists SET updatedAtMs = :updatedAtMs, artworkUri = COALESCE(:artworkUri, artworkUri) WHERE playlistId = :playlistId")
    suspend fun touchUserPlaylist(playlistId: String, artworkUri: String? = null, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM user_playlists WHERE playlistId = :playlistId")
    suspend fun deleteUserPlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteTracksForPlaylist(playlistId: String)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPlaylistPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistTrack(entity: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deletePlaylistTrack(playlistId: String, trackId: String)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackPosition(playlistId: String, trackId: String, position: Int)

    @Transaction
    suspend fun commitPlaylistOrder(
        playlistId: String,
        orderedTrackIds: List<String>,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        val currentIds = getTracksForPlaylist(playlistId).map { it.trackId }
        val currentSet = currentIds.toHashSet()
        val surviving = orderedTrackIds.filter { it in currentSet }.distinct()
        val survivingSet = surviving.toHashSet()
        val added = currentIds.filterNot { it in survivingSet }
        val finalOrder = surviving + added
        finalOrder.forEachIndexed { idx, trackId ->
            updatePlaylistTrackPosition(playlistId, trackId, idx)
        }
        touchUserPlaylist(playlistId, updatedAtMs = updatedAtMs)
    }

    @Transaction
    suspend fun createPlaylistWithTracks(
        playlist: UserPlaylistEntity,
        tracks: List<PlaylistTrackEntity>,
    ) {
        upsertUserPlaylist(playlist)
        tracks.forEach { upsertPlaylistTrack(it) }
    }

    // Wave 4: one-shot read/clear helpers for JSON Library Backup & MediaLibrarySession browse tree
    @Query("SELECT * FROM favorite_tracks ORDER BY addedAtMs DESC")
    suspend fun getAllFavoriteTracks(): List<FavoriteTrackEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE trackId = :trackId)")
    suspend fun isFavoriteTrack(trackId: String): Boolean

    @Query("SELECT * FROM recent_tracks ORDER BY playedAtMs DESC")
    suspend fun getAllRecentTracks(): List<RecentTrackEntity>

    @Query("SELECT * FROM followed_artists ORDER BY followedAtMs DESC")
    suspend fun getAllFollowedArtists(): List<FollowedArtistEntity>

    @Query("SELECT * FROM saved_albums ORDER BY savedAtMs DESC")
    suspend fun getAllSavedAlbums(): List<SavedAlbumEntity>

    @Query("SELECT * FROM user_playlists ORDER BY updatedAtMs DESC")
    suspend fun getAllUserPlaylists(): List<UserPlaylistEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    suspend fun getAllPlaylistTracks(): List<PlaylistTrackEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getTracksForPlaylist(playlistId: String): List<PlaylistTrackEntity>

    @Query("DELETE FROM favorite_tracks")
    suspend fun clearAllFavoriteTracks()

    @Query("DELETE FROM recent_tracks")
    suspend fun clearAllRecentTracks()

    @Query("DELETE FROM followed_artists")
    suspend fun clearAllFollowedArtists()

    @Query("DELETE FROM saved_albums")
    suspend fun clearAllSavedAlbums()

    @Query("DELETE FROM user_playlists")
    suspend fun clearAllUserPlaylists()

    @Query("DELETE FROM playlist_tracks")
    suspend fun clearAllPlaylistTracks()

    @Query("UPDATE recent_tracks SET artworkUri = :artworkUri WHERE trackId = :trackId")
    suspend fun updateRecentTrackArtwork(trackId: String, artworkUri: String)

    @Query("UPDATE favorite_tracks SET artworkUri = :artworkUri WHERE trackId = :trackId")
    suspend fun updateFavoriteTrackArtwork(trackId: String, artworkUri: String)
}

@Database(
    entities = [
        FavoriteTrackEntity::class,
        SearchHistoryEntity::class,
        CachedAppleArtEntity::class,
        RecentTrackEntity::class,
        DownloadedTrackEntity::class,
        FollowedArtistEntity::class,
        SavedAlbumEntity::class,
        UserPlaylistEntity::class,
        PlaylistTrackEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class ClassicalDatabase : RoomDatabase() {
    abstract fun dao(): ClassicalDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `downloaded_tracks` (
                        `trackId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `artworkUri` TEXT,
                        `localPath` TEXT NOT NULL,
                        `codecLabel` TEXT NOT NULL,
                        `bitrateKbps` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `downloadedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `followed_artists` (
                        `artistId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `artworkUri` TEXT,
                        `followedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`artistId`)
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `saved_albums` (
                        `albumId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `artworkUri` TEXT,
                        `savedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`albumId`)
                    )"""
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recent_tracks` ADD COLUMN `playCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `user_playlists` (
                        `playlistId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `artworkUri` TEXT,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`)
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `playlistId` TEXT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `artworkUri` TEXT,
                        `youtubeVideoId` TEXT,
                        `audioUri` TEXT,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `trackId`)
                    )"""
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId_position` ON `playlist_tracks` (`playlistId`, `position`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: ClassicalDatabase? = null

        fun getInstance(context: Context): ClassicalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClassicalDatabase::class.java,
                    "classical_compose.db",
                ).fallbackToDestructiveMigration().addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
