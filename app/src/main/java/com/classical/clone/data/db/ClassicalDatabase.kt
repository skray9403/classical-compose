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
}

@Database(
    entities = [
        FavoriteTrackEntity::class,
        SearchHistoryEntity::class,
        CachedAppleArtEntity::class,
        RecentTrackEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ClassicalDatabase : RoomDatabase() {
    abstract fun dao(): ClassicalDao

    companion object {
        @Volatile
        private var INSTANCE: ClassicalDatabase? = null

        fun getInstance(context: Context): ClassicalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClassicalDatabase::class.java,
                    "classical_compose.db",
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
