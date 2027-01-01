package com.classical.clone.service

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Shared process-wide Media3 SimpleCache (default 2 GB LRU) used by both
 * ClassicalMediaService (audio streams) and MotionPosterVideo (looping Apple Music motion art).
 * Single SimpleCache instance per directory is strictly enforced by Media3.
 */
@OptIn(UnstableApi::class)
object MediaCacheProvider {
    private const val TAG = "MediaCacheProvider"
    private const val PREFS_NAME = "media_cache_prefs"
    private const val KEY_CAP_MB = "media_cache_cap_mb"
    const val DEFAULT_CAP_MB = 2048

    @Volatile
    private var cacheInstance: SimpleCache? = null

    fun readSavedCapMb(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CAP_MB, DEFAULT_CAP_MB).coerceIn(256, 4096)
    }

    fun saveCapMbForNextLaunch(context: Context, capMb: Int) {
        val clamped = capMb.coerceIn(256, 4096)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_CAP_MB, clamped)
            .apply()
    }

    fun getCache(context: Context): SimpleCache {
        cacheInstance?.let { return it }
        return synchronized(this) {
            cacheInstance?.let { return it }
            val appCtx = context.applicationContext
            val capMb = readSavedCapMb(appCtx)
            val capBytes = capMb.toLong() * 1024L * 1024L
            val cacheDir = File(appCtx.cacheDir, "media_cache").apply { mkdirs() }
            val dbProvider = StandaloneDatabaseProvider(appCtx)
            val evictor = LeastRecentlyUsedCacheEvictor(capBytes)
            Log.i(TAG, "Initializing shared SimpleCache at ${cacheDir.absolutePath} (cap=${capMb}MB)")
            SimpleCache(cacheDir, evictor, dbProvider).also { cacheInstance = it }
        }
    }

    fun buildCacheDataSourceFactory(
        context: Context,
        upstreamFactory: DataSource.Factory,
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun buildMotionPosterCacheFactory(context: Context): CacheDataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
        return buildCacheDataSourceFactory(context, httpFactory)
    }

    /** Strips ephemeral query params so looping motion posters reuse the same cache key. */
    fun canonicalCacheKey(url: String): String {
        val base = url.substringBefore('?').substringBefore('#')
        return "mp_${base.hashCode().toUInt().toString(16)}"
    }

    fun getUsageBytes(context: Context): Long {
        cacheInstance?.let { return runCatching { it.cacheSpace }.getOrDefault(0L) }
        val cacheDir = File(context.applicationContext.cacheDir, "media_cache")
        if (!cacheDir.exists()) return 0L
        return runCatching {
            cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    fun clearCache(context: Context): Long {
        return runCatching {
            val cache = getCache(context)
            val keys = cache.keys.toList()
            for (k in keys) {
                runCatching { cache.removeResource(k) }
            }
            Log.i(TAG, "Cleared ${keys.size} cached media entries")
            cache.cacheSpace
        }.getOrDefault(0L)
    }
}
