package com.classical.clone.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.classical.clone.data.AppFontStyle
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.data.ScrollTopBarMode
import com.classical.clone.data.ArtistPageStyle
import com.classical.clone.data.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.classicalDataStore by preferencesDataStore(name = "classical_settings")

data class ClassicalSettingsSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val animatedArtEnabled: Boolean = true,
    val losslessAudioEnabled: Boolean = true,
    val bitPerfectUsbDacEnabled: Boolean = false,
    val cellularStreamingQuality: String = "High Efficiency",
    val fontStyle: AppFontStyle = AppFontStyle.CLASSICAL_SERIF,
    val artistPageStyle: ArtistPageStyle = ArtistPageStyle.APPLE_MUSIC,
    val albumPageStyle: AlbumPageStyle = AlbumPageStyle.APPLE_MUSIC,
    val scrollTopBarMode: ScrollTopBarMode = ScrollTopBarMode.PINNED_CONTROLS,
    val crossfadeSeconds: Int = 0,
    val mediaCacheCapMb: Int = 2048,
)

class ClassicalPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ANIMATED_ART = booleanPreferencesKey("animated_art")
        val LOSSLESS_AUDIO = booleanPreferencesKey("lossless_audio")
        val BIT_PERFECT_DAC = booleanPreferencesKey("bit_perfect_usb_dac")
        val CELLULAR_QUALITY = stringPreferencesKey("cellular_quality")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val ARTIST_PAGE_STYLE = stringPreferencesKey("artist_page_style")
        val ALBUM_PAGE_STYLE = stringPreferencesKey("album_page_style")
        val PINNED_SCROLL_TOP_BAR = booleanPreferencesKey("pinned_scroll_top_bar")
        val SCROLL_TOP_BAR_MODE = stringPreferencesKey("scroll_top_bar_mode")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val MEDIA_CACHE_CAP_MB = intPreferencesKey("media_cache_cap_mb")
    }

    val settingsFlow: Flow<ClassicalSettingsSnapshot> = context.classicalDataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
        ClassicalSettingsSnapshot(
            themeMode = theme,
            animatedArtEnabled = prefs[Keys.ANIMATED_ART] ?: true,
            losslessAudioEnabled = prefs[Keys.LOSSLESS_AUDIO] ?: true,
            bitPerfectUsbDacEnabled = prefs[Keys.BIT_PERFECT_DAC] ?: false,
            cellularStreamingQuality = prefs[Keys.CELLULAR_QUALITY] ?: "High Efficiency",
            fontStyle = AppFontStyle.entries.firstOrNull { it.name == prefs[Keys.FONT_STYLE] } ?: AppFontStyle.CLASSICAL_SERIF,
            artistPageStyle = ArtistPageStyle.entries.firstOrNull { it.name == prefs[Keys.ARTIST_PAGE_STYLE] } ?: ArtistPageStyle.APPLE_MUSIC,
            albumPageStyle = AlbumPageStyle.entries.firstOrNull { it.name == prefs[Keys.ALBUM_PAGE_STYLE] } ?: AlbumPageStyle.APPLE_MUSIC,
            scrollTopBarMode = ScrollTopBarMode.entries.firstOrNull { it.name == prefs[Keys.SCROLL_TOP_BAR_MODE] }
                ?: if (prefs[Keys.PINNED_SCROLL_TOP_BAR] == false) ScrollTopBarMode.FLOATING_ONLY else ScrollTopBarMode.PINNED_CONTROLS,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
            mediaCacheCapMb = (prefs[Keys.MEDIA_CACHE_CAP_MB] ?: 2048).coerceIn(256, 4096),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.classicalDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAnimatedArt(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.ANIMATED_ART] = enabled }
    }

    suspend fun setLosslessAudio(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.LOSSLESS_AUDIO] = enabled }
    }

    suspend fun setBitPerfectUsbDac(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.BIT_PERFECT_DAC] = enabled }
    }

    suspend fun setCellularQuality(quality: String) {
        context.classicalDataStore.edit { it[Keys.CELLULAR_QUALITY] = quality }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        context.classicalDataStore.edit { it[Keys.FONT_STYLE] = style.name }
    }

    suspend fun setArtistPageStyle(style: ArtistPageStyle) {
        context.classicalDataStore.edit { it[Keys.ARTIST_PAGE_STYLE] = style.name }
    }

    suspend fun setAlbumPageStyle(style: AlbumPageStyle) {
        context.classicalDataStore.edit { it[Keys.ALBUM_PAGE_STYLE] = style.name }
    }

    suspend fun setScrollTopBarMode(mode: ScrollTopBarMode) {
        context.classicalDataStore.edit {
            it[Keys.SCROLL_TOP_BAR_MODE] = mode.name
            it[Keys.PINNED_SCROLL_TOP_BAR] = (mode == ScrollTopBarMode.PINNED_CONTROLS)
        }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.classicalDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setMediaCacheCapMb(capMb: Int) {
        context.classicalDataStore.edit { it[Keys.MEDIA_CACHE_CAP_MB] = capMb.coerceIn(256, 4096) }
    }
}
