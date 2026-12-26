package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "parkplay_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_LANDSCAPE_FULLSCREEN = booleanPreferencesKey("auto_landscape_fullscreen")
        val DESKTOP_MODE_DEFAULT = booleanPreferencesKey("desktop_mode_default")
        val BLOCK_EXTERNAL_REDIRECTS = booleanPreferencesKey("block_external_redirects")
        val AUTO_HIDE_TOOLBAR = booleanPreferencesKey("auto_hide_toolbar")
        val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val SAFETY_ACKNOWLEDGED = booleanPreferencesKey("safety_acknowledged")
        val LAST_URL = stringPreferencesKey("last_url")
        val DESKTOP_HOSTS = stringSetPreferencesKey("desktop_hosts")
        val MOBILE_HOSTS = stringSetPreferencesKey("mobile_hosts")
        val DECODER_MODE = stringPreferencesKey("video_decoder_mode")
        val SUBTITLE_FONT_SIZE_SP = floatPreferencesKey("subtitle_font_size_sp")
        val SUBTITLE_TEXT_COLOR = stringPreferencesKey("subtitle_text_color")
        val SUBTITLE_BG_STYLE = stringPreferencesKey("subtitle_bg_style")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val engineName = prefs[Keys.SEARCH_ENGINE] ?: SearchEngine.GOOGLE.name
            val engine = SearchEngine.entries.firstOrNull { it.name == engineName } ?: SearchEngine.GOOGLE
            val decoderName = prefs[Keys.DECODER_MODE] ?: VideoDecoderMode.HW_PLUS.name
            val decoderMode = VideoDecoderMode.entries.firstOrNull { it.name == decoderName } ?: VideoDecoderMode.HW_PLUS
            val subColorName = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: SubtitleTextColor.WHITE.name
            val subColor = SubtitleTextColor.entries.firstOrNull { it.name == subColorName } ?: SubtitleTextColor.WHITE
            val subBgName = prefs[Keys.SUBTITLE_BG_STYLE] ?: SubtitleBackgroundStyle.BOX.name
            val subBg = SubtitleBackgroundStyle.entries.firstOrNull { it.name == subBgName } ?: SubtitleBackgroundStyle.BOX
            AppSettings(
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                autoLandscapeFullscreen = prefs[Keys.AUTO_LANDSCAPE_FULLSCREEN] ?: true,
                desktopModeDefault = prefs[Keys.DESKTOP_MODE_DEFAULT] ?: false,
                blockExternalRedirects = prefs[Keys.BLOCK_EXTERNAL_REDIRECTS] ?: true,
                autoHideToolbar = prefs[Keys.AUTO_HIDE_TOOLBAR] ?: true,
                adBlockerEnabled = prefs[Keys.AD_BLOCKER_ENABLED] ?: true,
                searchEngine = engine,
                safetyAcknowledged = prefs[Keys.SAFETY_ACKNOWLEDGED] ?: false,
                lastUrl = prefs[Keys.LAST_URL] ?: "",
                desktopHosts = prefs[Keys.DESKTOP_HOSTS] ?: emptySet(),
                mobileHosts = prefs[Keys.MOBILE_HOSTS] ?: emptySet(),
                decoderMode = decoderMode,
                subtitleFontSizeSp = (prefs[Keys.SUBTITLE_FONT_SIZE_SP] ?: 20f).coerceIn(14f, 36f),
                subtitleTextColor = subColor,
                subtitleBackgroundStyle = subBg
            )
        }

    suspend fun setKeepScreenOn(value: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = value }
    }

    suspend fun setAutoLandscapeFullscreen(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LANDSCAPE_FULLSCREEN] = value }
    }

    suspend fun setDesktopModeDefault(value: Boolean) {
        context.dataStore.edit { it[Keys.DESKTOP_MODE_DEFAULT] = value }
    }

    suspend fun setBlockExternalRedirects(value: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_EXTERNAL_REDIRECTS] = value }
    }

    suspend fun setAutoHideToolbar(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_HIDE_TOOLBAR] = value }
    }

    suspend fun setAdBlockerEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.AD_BLOCKER_ENABLED] = value }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.dataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setSafetyAcknowledged(value: Boolean) {
        context.dataStore.edit { it[Keys.SAFETY_ACKNOWLEDGED] = value }
    }

    suspend fun setLastUrl(url: String) {
        if (url.isNotBlank() && url != "about:blank") {
            context.dataStore.edit { it[Keys.LAST_URL] = url }
        }
    }

    suspend fun setSiteDesktopMode(host: String, enabled: Boolean) {
        val normalized = host.trim().lowercase()
        if (normalized.isBlank()) return
        context.dataStore.edit { prefs ->
            val nextDesktop = (prefs[Keys.DESKTOP_HOSTS] ?: emptySet()).toMutableSet()
            val nextMobile = (prefs[Keys.MOBILE_HOSTS] ?: emptySet()).toMutableSet()
            if (enabled) {
                nextDesktop.add(normalized)
                nextMobile.remove(normalized)
            } else {
                nextMobile.add(normalized)
                nextDesktop.remove(normalized)
            }
            prefs[Keys.DESKTOP_HOSTS] = nextDesktop
            prefs[Keys.MOBILE_HOSTS] = nextMobile
        }
    }

    suspend fun setDecoderMode(mode: VideoDecoderMode) {
        context.dataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun setSubtitleFontSizeSp(sizeSp: Float) {
        context.dataStore.edit { it[Keys.SUBTITLE_FONT_SIZE_SP] = sizeSp.coerceIn(14f, 36f) }
    }

    suspend fun setSubtitleTextColor(color: SubtitleTextColor) {
        context.dataStore.edit { it[Keys.SUBTITLE_TEXT_COLOR] = color.name }
    }

    suspend fun setSubtitleBackgroundStyle(style: SubtitleBackgroundStyle) {
        context.dataStore.edit { it[Keys.SUBTITLE_BG_STYLE] = style.name }
    }
}
