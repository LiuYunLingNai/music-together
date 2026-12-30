package io.github.yueby.musictogether.settings

import android.content.Context
import io.github.yueby.musictogether.logging.AppLogger
import io.github.yueby.musictogether.model.DEFAULT_MUSIC_DOWNLOAD_DIRECTORY
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.model.ReplayGainMode
import io.github.yueby.musictogether.model.PlayerDisplaySettings
import io.github.yueby.musictogether.model.ShareCardBackgroundSource
import io.github.yueby.musictogether.model.ShareCardSettings
import io.github.yueby.musictogether.model.ThemeMode
import io.github.yueby.musictogether.model.UpdateDownloadSource
import io.github.yueby.musictogether.network.ServerCatalog
import io.github.yueby.musictogether.network.normalizeMusicDownloadDirectory
import org.json.JSONObject

internal data class PlaybackSyncSettings(
    val tempoEnabled: Boolean,
    val hardSeekEnabled: Boolean,
)

internal data class RoomRejoinCredential(
    val token: String?,
    val expiresAt: Long,
)

/**
 * Typed boundary for app-owned preferences. Network cookies remain managed by
 * PersistentCookieJar because their storage and isolation rules are separate.
 */
internal class AppPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("music_together", Context.MODE_PRIVATE)

    fun initialServerUrls(defaultServerUrl: String): List<String> =
        ServerCatalog.decode(
            preferences.getString(SERVERS_KEY, null),
            preferences.getString(SERVER_URL_KEY, defaultServerUrl).orEmpty().ifBlank { defaultServerUrl },
        ).ifEmpty { listOf(defaultServerUrl) }

    fun persistServers(urls: List<String>) {
        preferences.edit().putString(SERVERS_KEY, ServerCatalog.encode(urls)).apply()
    }

    fun selectedServerUrl(defaultServerUrl: String): String =
        preferences.getString(SERVER_URL_KEY, defaultServerUrl).orEmpty().ifBlank { defaultServerUrl }

    fun selectServer(url: String) {
        preferences.edit().putString(SERVER_URL_KEY, url).apply()
    }

    fun nickname(): String = preferences.getString(NICKNAME_KEY, "").orEmpty()

    fun setNickname(value: String) {
        preferences.edit().putString(NICKNAME_KEY, value).apply()
    }

    fun clearNickname() {
        preferences.edit().remove(NICKNAME_KEY).apply()
    }

    fun updateSource(): UpdateDownloadSource =
        preferences.getString(UPDATE_SOURCE_KEY, null)
            ?.let { runCatching { UpdateDownloadSource.valueOf(it) }.getOrNull() }
            ?: UpdateDownloadSource.GitHub

    fun setUpdateSource(source: UpdateDownloadSource) {
        preferences.edit().putString(UPDATE_SOURCE_KEY, source.name).apply()
    }

    fun musicDownloadDirectory(): String = normalizeMusicDownloadDirectory(
        preferences.getString(MUSIC_DOWNLOAD_DIRECTORY_KEY, DEFAULT_MUSIC_DOWNLOAD_DIRECTORY).orEmpty(),
    )

    fun setMusicDownloadDirectory(value: String) {
        preferences.edit().putString(MUSIC_DOWNLOAD_DIRECTORY_KEY, normalizeMusicDownloadDirectory(value)).apply()
    }

    fun syncPacketInterval(defaultValue: Int, range: IntRange): Int =
        preferences.getInt(SYNC_PACKET_INTERVAL_KEY, defaultValue).coerceIn(range)

    fun setSyncPacketInterval(value: Int) {
        preferences.edit().putInt(SYNC_PACKET_INTERVAL_KEY, value).apply()
    }

    fun loadPlaybackSyncSettings(): PlaybackSyncSettings {
        val schemaVersion = preferences.getInt(PLAYBACK_SETTINGS_SCHEMA_KEY, 0)
        if (schemaVersion < PLAYBACK_SETTINGS_SCHEMA_VERSION) {
            preferences.edit()
                .putBoolean(PLAYBACK_TEMPO_SYNC_KEY, false)
                .putBoolean(PLAYBACK_HARD_SEEK_SYNC_KEY, false)
                .putInt(PLAYBACK_SETTINGS_SCHEMA_KEY, PLAYBACK_SETTINGS_SCHEMA_VERSION)
                .apply()
            return PlaybackSyncSettings(tempoEnabled = false, hardSeekEnabled = false)
        }
        return PlaybackSyncSettings(
            tempoEnabled = preferences.getBoolean(PLAYBACK_TEMPO_SYNC_KEY, false),
            hardSeekEnabled = preferences.getBoolean(PLAYBACK_HARD_SEEK_SYNC_KEY, false),
        )
    }

    fun setPlaybackTempoSync(enabled: Boolean) {
        preferences.edit().putBoolean(PLAYBACK_TEMPO_SYNC_KEY, enabled).apply()
    }

    fun setPlaybackHardSeekSync(enabled: Boolean) {
        preferences.edit().putBoolean(PLAYBACK_HARD_SEEK_SYNC_KEY, enabled).apply()
    }

    fun allowAudioMixing(): Boolean = preferences.getBoolean(ALLOW_AUDIO_MIXING_KEY, false)

    fun setAllowAudioMixing(enabled: Boolean) {
        preferences.edit().putBoolean(ALLOW_AUDIO_MIXING_KEY, enabled).apply()
    }

    fun equalizerEnabled(): Boolean = preferences.getBoolean(EQUALIZER_ENABLED_KEY, false)

    fun equalizerPreset(): Int = preferences.getInt(EQUALIZER_PRESET_KEY, 0)

    fun setEqualizer(enabled: Boolean, preset: Int) {
        preferences.edit().putBoolean(EQUALIZER_ENABLED_KEY, enabled).putInt(EQUALIZER_PRESET_KEY, preset).apply()
    }

    fun mediaCacheEnabled(): Boolean = preferences.getBoolean(MEDIA_CACHE_ENABLED_KEY, true)

    fun mediaCacheLimitMb(): Int = preferences.getInt(MEDIA_CACHE_LIMIT_KEY, 512)

    fun preloadNextTrack(): Boolean = preferences.getBoolean(PRELOAD_NEXT_KEY, true)

    fun replayGainMode(): ReplayGainMode = ReplayGainMode.fromValue(preferences.getString(REPLAY_GAIN_MODE_KEY, null))

    fun setMediaCache(enabled: Boolean, limitMb: Int, preload: Boolean) {
        preferences.edit()
            .putBoolean(MEDIA_CACHE_ENABLED_KEY, enabled)
            .putInt(MEDIA_CACHE_LIMIT_KEY, limitMb)
            .putBoolean(PRELOAD_NEXT_KEY, preload)
            .apply()
    }

    fun setReplayGainMode(mode: ReplayGainMode) {
        preferences.edit().putString(REPLAY_GAIN_MODE_KEY, mode.value).apply()
    }

    fun ttmlLyricsEnabled(): Boolean = preferences.getBoolean(TTML_LYRICS_ENABLED_KEY, true)

    fun setTtmlLyricsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(TTML_LYRICS_ENABLED_KEY, enabled).apply()
    }

    fun hapticFeedbackEnabled(): Boolean = preferences.getBoolean(HAPTIC_FEEDBACK_ENABLED_KEY, true)

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(HAPTIC_FEEDBACK_ENABLED_KEY, enabled).apply()
    }

    fun themeMode(): ThemeMode = ThemeMode.fromPreferenceValue(
        preferences.getString(THEME_MODE_KEY, null),
    )

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit().putString(THEME_MODE_KEY, mode.preferenceValue).apply()
    }

    fun pureBlackBackground(): Boolean = preferences.getBoolean(PURE_BLACK_BACKGROUND_KEY, false)

    fun setPureBlackBackground(enabled: Boolean) {
        preferences.edit().putBoolean(PURE_BLACK_BACKGROUND_KEY, enabled).apply()
    }

    fun dynamicColor(): Boolean = preferences.getBoolean(DYNAMIC_COLOR_KEY, false)

    fun setDynamicColor(enabled: Boolean) {
        preferences.edit().putBoolean(DYNAMIC_COLOR_KEY, enabled).apply()
    }

    fun appBlurEnabled(): Boolean = preferences.getBoolean(APP_BLUR_KEY, true)

    fun setAppBlurEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(APP_BLUR_KEY, enabled).apply()
    }

    fun pageGlassEnabled(): Boolean = preferences.getBoolean(PAGE_GLASS_KEY, true)

    fun setPageGlassEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(PAGE_GLASS_KEY, enabled).apply()
    }

    fun bottomBarStyle(): BottomBarStyle = BottomBarStyle.fromPreferenceValue(
        preferences.getString(BOTTOM_BAR_STYLE_KEY, null),
    )

    fun setBottomBarStyle(style: BottomBarStyle) {
        preferences.edit().putString(BOTTOM_BAR_STYLE_KEY, style.preferenceValue).apply()
    }

    fun glassBottomBar(): Boolean = preferences.getBoolean(GLASS_BOTTOM_BAR_KEY, true)

    fun setGlassBottomBar(enabled: Boolean) {
        preferences.edit().putBoolean(GLASS_BOTTOM_BAR_KEY, enabled).apply()
    }

    fun shareCardSettings(): ShareCardSettings = ShareCardSettings(
        backgroundSource = ShareCardBackgroundSource.fromPreferenceValue(
            preferences.getString(SHARE_CARD_BACKGROUND_SOURCE_KEY, null),
        ),
        localImagePath = preferences.getString(SHARE_CARD_LOCAL_IMAGE_KEY, null),
        backgroundUrl = preferences.getString(SHARE_CARD_BACKGROUND_URL_KEY, "").orEmpty(),
        backgroundBlur = preferences.getInt(SHARE_CARD_BACKGROUND_BLUR_KEY, 3),
        backgroundDim = preferences.getFloat(SHARE_CARD_BACKGROUND_DIM_KEY, 0.42f),
        showCover = preferences.getBoolean(SHARE_CARD_SHOW_COVER_KEY, true),
        showQrCode = preferences.getBoolean(SHARE_CARD_SHOW_QR_KEY, true),
        showLink = preferences.getBoolean(SHARE_CARD_SHOW_LINK_KEY, true),
    ).normalized()

    fun setShareCardSettings(settings: ShareCardSettings) {
        val value = settings.normalized()
        preferences.edit()
            .putString(SHARE_CARD_BACKGROUND_SOURCE_KEY, value.backgroundSource.preferenceValue)
            .putString(SHARE_CARD_LOCAL_IMAGE_KEY, value.localImagePath)
            .putString(SHARE_CARD_BACKGROUND_URL_KEY, value.backgroundUrl)
            .putInt(SHARE_CARD_BACKGROUND_BLUR_KEY, value.backgroundBlur)
            .putFloat(SHARE_CARD_BACKGROUND_DIM_KEY, value.backgroundDim)
            .putBoolean(SHARE_CARD_SHOW_COVER_KEY, value.showCover)
            .putBoolean(SHARE_CARD_SHOW_QR_KEY, value.showQrCode)
            .putBoolean(SHARE_CARD_SHOW_LINK_KEY, value.showLink)
            .apply()
    }

    fun playerDisplaySettings(): PlayerDisplaySettings = PlayerDisplaySettings(
        showTranslation = preferences.getBoolean(SHOW_TRANSLATION_KEY, true),
        showRomanization = preferences.getBoolean(SHOW_ROMANIZATION_KEY, true),
        lyricFontScale = preferences.getFloat(LYRIC_FONT_SCALE_KEY, 1f).coerceIn(0.8f, 1.3f),
        lyricFontWeight = preferences.getInt(LYRIC_FONT_WEIGHT_KEY, 600).coerceIn(400, 800),
        lyricAlignPosition = preferences.getFloat(LYRIC_ALIGN_POSITION_KEY, 0.10f).coerceIn(0.05f, 0.45f),
        lyricSpringAnimation = preferences.getBoolean(LYRIC_SPRING_KEY, true),
        lyricScaleEffect = preferences.getBoolean(LYRIC_SCALE_KEY, true),
        lyricBlurEffect = preferences.getBoolean(LYRIC_BLUR_KEY, false),
        backgroundMotion = preferences.getBoolean(BACKGROUND_MOTION_KEY, true),
        backgroundMotionStrength = preferences.getFloat(BACKGROUND_MOTION_STRENGTH_KEY, 1f).coerceIn(0.5f, 1.5f),
        showRemainingTime = preferences.getBoolean(SHOW_REMAINING_TIME_KEY, false),
        controlsSpectrum = preferences.getBoolean(CONTROLS_SPECTRUM_KEY, false),
        immersiveCover = preferences.getBoolean(IMMERSIVE_COVER_KEY, true),
        songHandoff = preferences.getBoolean(SONG_HANDOFF_KEY, true),
        transitionCue = preferences.getBoolean(TRANSITION_CUE_KEY, true),
        dynamicCover = preferences.getBoolean(DYNAMIC_COVER_KEY, true),
        backgroundFps = preferences.getInt(BACKGROUND_FPS_KEY, 60),
        lyricAutoAlign = preferences.getBoolean(LYRIC_AUTO_ALIGN_KEY, true),
        lyricSubFontScale = preferences.getFloat(LYRIC_SUB_FONT_SCALE_KEY, 1f),
        lyricRomanFontScale = preferences.getFloat(LYRIC_ROMAN_FONT_SCALE_KEY, 1f),
        lyricWordFadeWidth = preferences.getFloat(LYRIC_WORD_FADE_WIDTH_KEY, 0.5f),
        lyricHidePassedLines = preferences.getBoolean(LYRIC_HIDE_PASSED_KEY, false),
        lyricSwapTransRoman = preferences.getBoolean(LYRIC_SWAP_TRANS_ROMAN_KEY, false),
        liveLyricNotification = preferences.getBoolean(LIVE_LYRIC_NOTIFICATION_KEY, false),
        floatingLyricEnabled = preferences.getBoolean(FLOATING_LYRIC_ENABLED_KEY, false),
        floatingLyricStatusBarMode = preferences.getBoolean(FLOATING_LYRIC_STATUS_BAR_KEY, true),
        floatingLyricLocked = preferences.getBoolean(FLOATING_LYRIC_LOCKED_KEY, false),
    )

    fun setPlayerDisplaySettings(settings: PlayerDisplaySettings) {
        preferences.edit()
            .putBoolean(SHOW_TRANSLATION_KEY, settings.showTranslation)
            .putBoolean(SHOW_ROMANIZATION_KEY, settings.showRomanization)
            .putFloat(LYRIC_FONT_SCALE_KEY, settings.lyricFontScale.coerceIn(0.8f, 1.3f))
            .putInt(LYRIC_FONT_WEIGHT_KEY, settings.lyricFontWeight.coerceIn(400, 800))
            .putFloat(LYRIC_ALIGN_POSITION_KEY, settings.lyricAlignPosition.coerceIn(0.05f, 0.45f))
            .putBoolean(LYRIC_SPRING_KEY, settings.lyricSpringAnimation)
            .putBoolean(LYRIC_SCALE_KEY, settings.lyricScaleEffect)
            .putBoolean(LYRIC_BLUR_KEY, settings.lyricBlurEffect)
            .putBoolean(BACKGROUND_MOTION_KEY, settings.backgroundMotion)
            .putFloat(BACKGROUND_MOTION_STRENGTH_KEY, settings.backgroundMotionStrength.coerceIn(0.5f, 1.5f))
            .putBoolean(SHOW_REMAINING_TIME_KEY, settings.showRemainingTime)
            .putBoolean(CONTROLS_SPECTRUM_KEY, settings.controlsSpectrum)
            .putBoolean(IMMERSIVE_COVER_KEY, settings.immersiveCover)
            .putBoolean(SONG_HANDOFF_KEY, settings.songHandoff)
            .putBoolean(TRANSITION_CUE_KEY, settings.transitionCue)
            .putBoolean(DYNAMIC_COVER_KEY, settings.dynamicCover)
            .putInt(BACKGROUND_FPS_KEY, settings.backgroundFps)
            .putBoolean(LYRIC_AUTO_ALIGN_KEY, settings.lyricAutoAlign)
            .putFloat(LYRIC_SUB_FONT_SCALE_KEY, settings.lyricSubFontScale)
            .putFloat(LYRIC_ROMAN_FONT_SCALE_KEY, settings.lyricRomanFontScale)
            .putFloat(LYRIC_WORD_FADE_WIDTH_KEY, settings.lyricWordFadeWidth)
            .putBoolean(LYRIC_HIDE_PASSED_KEY, settings.lyricHidePassedLines)
            .putBoolean(LYRIC_SWAP_TRANS_ROMAN_KEY, settings.lyricSwapTransRoman)
            .putBoolean(LIVE_LYRIC_NOTIFICATION_KEY, settings.liveLyricNotification)
            .putBoolean(FLOATING_LYRIC_ENABLED_KEY, settings.floatingLyricEnabled)
            .putBoolean(FLOATING_LYRIC_STATUS_BAR_KEY, settings.floatingLyricStatusBarMode)
            .putBoolean(FLOATING_LYRIC_LOCKED_KEY, settings.floatingLyricLocked)
            .apply()
    }

    fun loadLyricOffsets(): Map<String, Int> {
        val raw = preferences.getString(LYRIC_OFFSETS_KEY, null) ?: return emptyMap()
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        return buildMap {
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.optInt(key, 0).coerceIn(-10_000, 10_000)
                if (value != 0) put(key, value)
            }
        }
    }

    fun persistLyricOffsets(offsets: Map<String, Int>) {
        val json = JSONObject()
        offsets.forEach { (key, value) -> json.put(key, value) }
        preferences.edit().putString(LYRIC_OFFSETS_KEY, json.toString()).apply()
    }

    fun saveRoomRejoin(serverUrl: String, roomId: String, token: String, expiresAt: Long) {
        val key = rejoinKey(serverUrl, roomId)
        preferences.edit()
            .putString(key, token)
            .putLong("$key:expires", expiresAt)
            .apply()
    }

    fun roomRejoin(serverUrl: String, roomId: String): RoomRejoinCredential {
        val key = rejoinKey(serverUrl, roomId)
        return RoomRejoinCredential(
            token = preferences.getString(key, null),
            expiresAt = preferences.getLong("$key:expires", 0),
        )
    }

    fun clearRoomRejoin(serverUrl: String, roomId: String) {
        val key = rejoinKey(serverUrl, roomId)
        preferences.edit().remove(key).remove("$key:expires").apply()
    }

    fun platformCookie(serverUrl: String, platform: String): String? =
        preferences.getString(platformCookieKey(serverUrl, platform), null)
            ?.takeIf { it.isNotBlank() }

    fun storePlatformCookie(serverUrl: String, platform: String, cookie: String) {
        preferences.edit().putString(platformCookieKey(serverUrl, platform), cookie).apply()
        AppLogger.info("Auth", "stored platform credential platform=$platform server=$serverUrl")
    }

    fun removePlatformCookie(serverUrl: String, platform: String) {
        preferences.edit().remove(platformCookieKey(serverUrl, platform)).apply()
    }

    fun clearIdentityBoundState(serverUrl: String) {
        val prefixes = listOf("platform_auth:$serverUrl:", "rejoin:$serverUrl:")
        val editor = preferences.edit()
        preferences.all.keys.filter { key -> prefixes.any(key::startsWith) }.forEach(editor::remove)
        editor.apply()
    }

    fun searchHistory(): List<String> {
        val raw = preferences.getString(SEARCH_HISTORY_KEY, null) ?: return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSearchHistory(items: List<String>) {
        val array = org.json.JSONArray()
        items.take(MAX_SEARCH_HISTORY).forEach(array::put)
        preferences.edit().putString(SEARCH_HISTORY_KEY, array.toString()).apply()
    }

    private fun rejoinKey(serverUrl: String, roomId: String): String =
        "rejoin:$serverUrl:$roomId"

    private fun platformCookieKey(serverUrl: String, platform: String): String =
        "platform_auth:$serverUrl:$platform"

    private companion object {
        const val SERVER_URL_KEY = "server_url"
        const val SERVERS_KEY = "server_urls"
        const val NICKNAME_KEY = "nickname"
        const val UPDATE_SOURCE_KEY = "update_download_source"
        const val MUSIC_DOWNLOAD_DIRECTORY_KEY = "music_download_directory"
        const val LYRIC_OFFSETS_KEY = "lyric_offsets"
        const val PLAYBACK_TEMPO_SYNC_KEY = "playback_tempo_sync_enabled"
        const val PLAYBACK_HARD_SEEK_SYNC_KEY = "playback_hard_seek_sync_enabled"
        const val ALLOW_AUDIO_MIXING_KEY = "allow_audio_mixing"
        const val HAPTIC_FEEDBACK_ENABLED_KEY = "haptic_feedback_enabled"
        const val THEME_MODE_KEY = "theme_mode"
        const val PURE_BLACK_BACKGROUND_KEY = "pure_black_background"
        const val DYNAMIC_COLOR_KEY = "dynamic_color"
        const val PAGE_GLASS_KEY = "page_glass_enabled"
        const val APP_BLUR_KEY = "app_blur_enabled"
        const val BOTTOM_BAR_STYLE_KEY = "bottom_bar_style"
        const val GLASS_BOTTOM_BAR_KEY = "glass_bottom_bar"
        const val SHARE_CARD_BACKGROUND_SOURCE_KEY = "share_card_background_source"
        const val SHARE_CARD_LOCAL_IMAGE_KEY = "share_card_local_image"
        const val SHARE_CARD_BACKGROUND_URL_KEY = "share_card_background_url"
        const val SHARE_CARD_BACKGROUND_BLUR_KEY = "share_card_background_blur"
        const val SHARE_CARD_BACKGROUND_DIM_KEY = "share_card_background_dim"
        const val SHARE_CARD_SHOW_COVER_KEY = "share_card_show_cover"
        const val SHARE_CARD_SHOW_QR_KEY = "share_card_show_qr"
        const val SHARE_CARD_SHOW_LINK_KEY = "share_card_show_link"
        const val SHOW_TRANSLATION_KEY = "player_show_translation"
        const val SHOW_ROMANIZATION_KEY = "player_show_romanization"
        const val LYRIC_FONT_SCALE_KEY = "player_lyric_font_scale"
        const val LYRIC_FONT_WEIGHT_KEY = "player_lyric_font_weight"
        const val LYRIC_ALIGN_POSITION_KEY = "player_lyric_align_position"
        const val LYRIC_SPRING_KEY = "player_lyric_spring"
        const val LYRIC_SCALE_KEY = "player_lyric_scale"
        const val LYRIC_BLUR_KEY = "player_lyric_blur"
        const val BACKGROUND_MOTION_KEY = "player_background_motion"
        const val BACKGROUND_MOTION_STRENGTH_KEY = "player_background_motion_strength"
        const val SHOW_REMAINING_TIME_KEY = "player_show_remaining_time"
        const val CONTROLS_SPECTRUM_KEY = "player_controls_spectrum"
        const val IMMERSIVE_COVER_KEY = "player_immersive_cover"
        const val SONG_HANDOFF_KEY = "player_song_handoff"
        const val TRANSITION_CUE_KEY = "player_transition_cue"
        const val DYNAMIC_COVER_KEY = "player_dynamic_cover"
        const val BACKGROUND_FPS_KEY = "player_background_fps"
        const val LYRIC_AUTO_ALIGN_KEY = "player_lyric_auto_align"
        const val LYRIC_SUB_FONT_SCALE_KEY = "player_lyric_sub_font_scale"
        const val LYRIC_ROMAN_FONT_SCALE_KEY = "player_lyric_roman_font_scale"
        const val LYRIC_WORD_FADE_WIDTH_KEY = "player_lyric_word_fade_width"
        const val LYRIC_HIDE_PASSED_KEY = "player_lyric_hide_passed"
        const val LYRIC_SWAP_TRANS_ROMAN_KEY = "player_lyric_swap_trans_roman"
        const val LIVE_LYRIC_NOTIFICATION_KEY = "player_live_lyric_notification"
        const val FLOATING_LYRIC_ENABLED_KEY = "player_floating_lyric_enabled"
        const val FLOATING_LYRIC_STATUS_BAR_KEY = "player_floating_lyric_status_bar"
        const val FLOATING_LYRIC_LOCKED_KEY = "player_floating_lyric_locked"
        const val EQUALIZER_ENABLED_KEY = "equalizer_enabled"
        const val EQUALIZER_PRESET_KEY = "equalizer_preset"
        const val TTML_LYRICS_ENABLED_KEY = "ttml_lyrics_enabled"
        const val MEDIA_CACHE_ENABLED_KEY = "media_cache_enabled"
        const val MEDIA_CACHE_LIMIT_KEY = "media_cache_limit_mb"
        const val PRELOAD_NEXT_KEY = "preload_next_track"
        const val REPLAY_GAIN_MODE_KEY = "replay_gain_mode"
        const val PLAYBACK_SETTINGS_SCHEMA_KEY = "playback_settings_schema_version"
        const val PLAYBACK_SETTINGS_SCHEMA_VERSION = 2
        const val SYNC_PACKET_INTERVAL_KEY = "sync_packet_interval_seconds"
        const val SEARCH_HISTORY_KEY = "search_history"
        const val MAX_SEARCH_HISTORY = 12
    }
}
