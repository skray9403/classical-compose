package com.classical.clone.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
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
    ],
    version = 2,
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

        @Volatile
        private var INSTANCE: ClassicalDatabase? = null

        fun getInstance(context: Context): ClassicalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClassicalDatabase::class.java,
                    "classical_compose.db",
                ).fallbackToDestructiveMigration().addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
