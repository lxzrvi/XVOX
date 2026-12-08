// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/data/preferences/UserPreferencesRepository.kt
package com.xvox.music.data.preferences

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import com.xvox.music.features.home.HomePresentation
import com.xvox.music.features.home.HomeSections
import com.xvox.music.features.home.normalizeHomeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * A preferences file that a killed process left half-written used to poison every flow: each read
 * threw, Home stayed empty and the Settings page (which reads dozens of keys at once) took the app
 * down. Replacing a corrupt file with empty preferences keeps the app usable instead.
 */
internal val Context.xvoxDataStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    get() = XvoxDataStoreHolder.get(applicationContext)

/**
 * One process-wide preferences store with a corruption handler: a file that a killed process left
 * half-written used to make every read throw, which emptied Home and took the Settings page down.
 */
private object XvoxDataStoreHolder {
    @Volatile
    private var store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>? = null

    fun get(context: Context): androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> {
        store?.let { return it }
        return synchronized(this) {
            store ?: androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler {
                    androidx.datastore.preferences.core.emptyPreferences()
                },
                produceFile = { context.preferencesDataStoreFile("xvox_preferences") }
            ).also { store = it }
        }
    }
}

/** Persisted Recent-history capacity. Zero deliberately means truly Unlimited. */
object XvoxRecentHistoryCapacity {
    const val UNLIMITED = 0
    val finiteOptions: List<Int> = listOf(20, 30, 40, 50)

    fun normalize(value: Int): Int = if (value == UNLIMITED || value in finiteOptions) value else 20

    fun <T> apply(items: List<T>, capacity: Int): List<T> =
        if (normalize(capacity) == UNLIMITED) items else items.take(normalize(capacity))

    fun label(capacity: Int): String = normalize(capacity).let { if (it == UNLIMITED) "Unlimited" else it.toString() }
}

class UserPreferencesRepository(
    private val context: Context
) {
    private object Keys {
        val setupCompleted = booleanPreferencesKey("setup_completed")
        /** Experimental Offline/Online source choice; online remains provider-gated. */
        val sourceMode = stringPreferencesKey("source_mode")
        val username = stringPreferencesKey("username")
        val selectedPfp = stringPreferencesKey("selected_pfp")
        val customPfpUri = stringPreferencesKey("custom_pfp_uri")
        val customPfpUris = stringPreferencesKey("custom_pfp_uris")
        val customCoverUris = stringPreferencesKey("custom_cover_uris")
        val customArtistImages = stringPreferencesKey("custom_artist_images")
        val hiddenArtists = stringPreferencesKey("hidden_artists")
        val recentSongIds = stringPreferencesKey("recent_song_ids")
        val recentSongSources = stringPreferencesKey("recent_song_sources")
        val recentHistoryCapacity = intPreferencesKey("recent_history_capacity")
        val lyricsUris = stringPreferencesKey("lyrics_uris")
        val lastPlayedSongId = longPreferencesKey("last_played_song_id")
        val fullscreenLyricsGradient = booleanPreferencesKey("fullscreen_lyrics_gradient")
        val hapticFeedbackEnabled = booleanPreferencesKey("haptic_feedback_enabled")
        val glassMaterial = stringPreferencesKey("glass_material")
        val customNavStyle = stringPreferencesKey("custom_nav_style")
        val customMiniStyle = stringPreferencesKey("custom_mini_style")
        val customNowPlayingStyle = stringPreferencesKey("custom_now_playing_style")
        val iosPlayerStyle = stringPreferencesKey("ios_player_style")
        val hapticIntensity = stringPreferencesKey("haptic_intensity")
        val recentSearches = stringPreferencesKey("recent_searches")

        val lyricsSettings = stringPreferencesKey("lyrics_settings_v1")
        val savedQueuesJson = stringPreferencesKey("saved_queues_json_v1")
        val splitShowPill = booleanPreferencesKey("split_show_pill")
        val splitHideCollection = booleanPreferencesKey("split_hide_collection")
        val playlistStyle = stringPreferencesKey("home_playlist_style")
        val playlistLongHeight = intPreferencesKey("home_playlist_long_height")
        val playlistRows = intPreferencesKey("home_playlist_rows")
        val playlistColumns = intPreferencesKey("home_playlist_columns")
        val artistColumns = intPreferencesKey("artist_columns")
        val artistGap = intPreferencesKey("artist_gap")
        val artistRows = intPreferencesKey("artist_rows")
        val artistHideText = booleanPreferencesKey("artist_hide_text")
        val artistDirection = stringPreferencesKey("artist_direction")
        val artistRenames = stringPreferencesKey("artist_renames")
        val hiddenSearchArtists = stringPreferencesKey("hidden_search_artists")
        val hiddenSearchPlaylists = stringPreferencesKey("hidden_search_playlists")
        val homeMerge = booleanPreferencesKey("home_merge")
        val homeMergedSections = stringPreferencesKey("home_merged_sections")
        val homeSectionOrder = stringPreferencesKey("home_section_order")
        val homeHiddenSections = stringPreferencesKey("home_hidden_sections")
        val crossfadeSmart = booleanPreferencesKey("crossfade_smart")
        val crossfadeClashControl = floatPreferencesKey("crossfade_clash_control")
        val crossfadeBeatSync = booleanPreferencesKey("crossfade_beat_sync")
        /** Persisted curve family for the dual-deck gain law. */
        val crossfadeCurveStyle = intPreferencesKey("crossfade_curve_style")
        val widgetCustomization = stringPreferencesKey("widget_customization_v1")
        val widgetPaddingX = intPreferencesKey("widget_padding_x")
        val widgetPaddingY = intPreferencesKey("widget_padding_y")
        val crossfade = booleanPreferencesKey("crossfade")
        val gapless = booleanPreferencesKey("gapless")
        val crossfadeDuration = intPreferencesKey("crossfade_duration")
        val pauseOnHeadphoneDisconnect = booleanPreferencesKey("pause_on_headphone_disconnect")
        val playOnHeadsetConnect = booleanPreferencesKey("play_on_headset_connect")
        val btDisconnectAction = stringPreferencesKey("bt_disconnect_action")
        val btConnectAction = stringPreferencesKey("bt_connect_action")

        val equalizerEnabled = booleanPreferencesKey("equalizer_enabled")
        val eqPreset = stringPreferencesKey("eq_preset")
        val eqBandCount = intPreferencesKey("eq_band_count")
        val noiseReduction = floatPreferencesKey("noise_reduction")
        val softenHighs = floatPreferencesKey("soften_highs")
        val eqBands = stringPreferencesKey("eq_bands")
        /** User-authored bands retained even after a temporary factory preset selection. */
        val customEqBands = stringPreferencesKey("custom_eq_bands")
        val balance = floatPreferencesKey("balance_l_r")
        val stereoWidening = booleanPreferencesKey("stereo_widening")
        val surroundPanSpeed = intPreferencesKey("surround_pan_speed")

        val appVolume = floatPreferencesKey("app_volume")
        /** Peak-only anti-distortion/de-clip amount for the PCM DSP pipeline. */
        val distortionControl = floatPreferencesKey("distortion_control")
        /** Explicit bypass, so a retained amount cannot process while its toggle is off. */
        val distortionControlEnabled = booleanPreferencesKey("distortion_control_enabled")
        val volumeLimit = floatPreferencesKey("volume_limit")

        val surroundWidth = floatPreferencesKey("surround_width")
        val surroundPosition = floatPreferencesKey("surround_position")
        val roomAmount = floatPreferencesKey("room_amount")
        val reverbAmount = floatPreferencesKey("reverb_amount")
        val reverbPreset = stringPreferencesKey("reverb_preset")
        val noiseReductionEnabled = booleanPreferencesKey("noise_reduction_enabled")
        val grainControlEnabled = booleanPreferencesKey("grain_control_enabled")
        val hrtf = floatPreferencesKey("hrtf")
        val centerPreservation = floatPreferencesKey("center_preservation")

        val theme = stringPreferencesKey("theme")
        val accentColor = stringPreferencesKey("accent_color")
        val themeBackground = stringPreferencesKey("theme_background")
        val themeBackgroundImage = stringPreferencesKey("theme_background_image")
        val cardTransparency = floatPreferencesKey("card_transparency")
        val hideStatusBar = booleanPreferencesKey("hide_status_bar")
        val fontSizeScale = floatPreferencesKey("font_size_scale")
        /** Selected app-wide UI typeface ("inter" is the durable default). */
        val fontFamily = stringPreferencesKey("font_family")
        /** Whole-interface density choice: small, medium, or large. */
        val displaySize = stringPreferencesKey("display_size")
        /** Forced app orientation, deliberately independent from the device rotation setting. */
        val appOrientation = stringPreferencesKey("app_orientation")
        val fourRowsGrid = booleanPreferencesKey("four_rows_grid")

        val homeLayoutStyle = stringPreferencesKey("home_layout_style")
        val homeScrollDirection = stringPreferencesKey("home_scroll_direction")
        /** Legacy shared column count retained solely to migrate older installations. */
        val homeColumns = intPreferencesKey("home_columns")
        /** Portrait columns are intentionally independent from landscape columns. */
        val homePortraitColumns = intPreferencesKey("home_portrait_columns")
        /** Landscape starts at eight and may grow to ten without altering portrait. */
        val homeLandscapeColumns = intPreferencesKey("home_landscape_columns")
        /** Horizontal page depth (Rows); the old key remains a safe migration source. */
        val homeHorizontalRows = intPreferencesKey("home_horizontal_rows")
        val recentsPlacement = stringPreferencesKey("recents_placement")
        val eqHeadroomDb = floatPreferencesKey("eq_headroom_db")
        val surroundDepth = floatPreferencesKey("surround_depth")
        val hideRecentlyPlayed = booleanPreferencesKey("hide_recently_played")
        val sortOrder = stringPreferencesKey("sort_order")

        val ignoreBelowSec = intPreferencesKey("ignore_below_sec")
        val ignoreBelowKb = intPreferencesKey("ignore_below_kb")
        /** Header monogram size in dp. */
        val headerLogoSize = intPreferencesKey("header_logo_size")
        /** "id=count;id=count" - the only source for the Top songs row. */
        val playCounts = stringPreferencesKey("play_counts")
        val ignoredFolders = stringPreferencesKey("ignored_folders")

        val widgetTransparency = floatPreferencesKey("widget_transparency")
        val widgetTheme = stringPreferencesKey("widget_theme")
        val widgetCustomColor = stringPreferencesKey("widget_custom_color")
        val widgetShowLogo = booleanPreferencesKey("widget_show_logo")
        val widgetCornerRadius = intPreferencesKey("widget_corner_radius")

        // Revision 7: per-surface chrome (header / mini player / nav bar / pills / cards / boxes).
        val chromeStyle = stringPreferencesKey("chrome_style_v1")
        val backgroundBrightness = floatPreferencesKey("background_brightness")
        val audioOutputRoute = stringPreferencesKey("audio_output_route")
        val playbackSpeed = floatPreferencesKey("playback_speed")
        val coverTransition = androidx.datastore.preferences.core.stringPreferencesKey("np_cover_transition")
        val playbackPitch = floatPreferencesKey("playback_pitch")
        val headerImageUri = stringPreferencesKey("header_image_uri")
        val savedCustomHeaderUri = stringPreferencesKey("saved_custom_header_uri")
        val settingsPreviewHidden = booleanPreferencesKey("settings_preview_hidden")
        val lastSettingsTab = stringPreferencesKey("last_settings_tab")
        val playlistCardOrientation = stringPreferencesKey("playlist_card_orientation")
        val profileLinesInitialized = booleanPreferencesKey("profile_lines_initialized")
        val greetingIntervalMs = longPreferencesKey("greeting_interval_ms")
        val widgetSizes = stringPreferencesKey("widget_sizes_v1")
        val profileLines = stringPreferencesKey("profile_lines")
        val showProfileLines = booleanPreferencesKey("show_profile_lines")
        val remindersEnabled = booleanPreferencesKey("reminders_enabled")
        val remindersLastAt = longPreferencesKey("reminders_last_at")
        val remindersDayCount = intPreferencesKey("reminders_day_count")
        val nowPlayingStyle = stringPreferencesKey("now_playing_style")
        val nowPlayingLayout = stringPreferencesKey("now_playing_layout")
        val designLanguage = stringPreferencesKey("design_language")
        val nowPlayingBackgroundStyle = stringPreferencesKey("now_playing_background_style")
        /** Local blur amount for the optional cover-art Now Playing background only. */
        val nowPlayingCoverBlur = floatPreferencesKey("now_playing_cover_blur")
        val persistentBackgroundPlayback = booleanPreferencesKey("persistent_background_playback")
        /** Prevent repeated Android notification-permission prompts when Background playback is enabled. */
        val backgroundPlaybackPermissionRequested = booleanPreferencesKey("background_playback_permission_requested")
    }

    /** Collapses retired scale values onto the four supported physical sizes. */
    private fun normalizeTextScale(value: Float): Float = when {
        value < .75f -> .70f
        value < .85f -> .80f
        value < .95f -> .90f
        else -> 1.00f
    }

    private fun normalizeDisplaySize(value: String?): String = when (value?.lowercase()) {
        "small" -> "small"
        "large" -> "large"
        else -> "medium"
    }

    private fun normalizeAppOrientation(value: String?): String = when {
        value.equals("landscape", ignoreCase = true) -> "landscape"
        value.equals("auto", ignoreCase = true) -> "auto"
        else -> "portrait"
    }

    private fun normalizeNowPlayingBackgroundStyle(value: String?): String =
        com.xvox.music.player.nowplaying.XvoxNowPlayingBackgroundStyles.normalize(value)

    val preferences: Flow<UserPreferences> = context.xvoxDataStore.data.map { prefs ->
        UserPreferences(
            setupCompleted = prefs[Keys.setupCompleted] ?: false,
            username = prefs[Keys.username].orEmpty(),
            selectedPfp = prefs[Keys.selectedPfp] ?: "DEFAULT",
            customPfpUri = prefs[Keys.customPfpUri],
            customPfpUris = decodeUriList(prefs[Keys.customPfpUris].orEmpty()),
            profileLines = prefs[Keys.profileLines].orEmpty().lines()
                .map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(4),
            showProfileLines = prefs[Keys.showProfileLines] ?: true,
            headerImageUri = prefs[Keys.headerImageUri]?.takeIf { it.isNotBlank() },
            profileLinesInitialized = prefs[Keys.profileLinesInitialized] ?: false,
            greetingIntervalMs = (prefs[Keys.greetingIntervalMs] ?: 8_000L).coerceIn(1_500L, 60_000L)
        )
    }.distinctUntilChanged()

    /** Every custom profile picture the user has kept; they stack next to the built-in ones. */
    val customPfpUris: Flow<List<String>> = context.xvoxDataStore.data
        .map { decodeUriList(it[Keys.customPfpUris].orEmpty()) }.distinctUntilChanged()

    /** Every custom playlist cover the user has kept, reusable across playlists. */
    val customCoverUris: Flow<List<String>> = context.xvoxDataStore.data
        .map { decodeUriList(it[Keys.customCoverUris].orEmpty()) }.distinctUntilChanged()

    val customArtistImages: Flow<Map<String, String>> = context.xvoxDataStore.data.map { prefs ->
        val raw = prefs[Keys.customArtistImages].orEmpty()
        if (raw.isBlank()) emptyMap()
        else raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=", limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
    }.distinctUntilChanged()

    val hiddenArtists: Flow<Set<String>> = context.xvoxDataStore.data.map { prefs ->
        val raw = prefs[Keys.hiddenArtists].orEmpty()
        if (raw.isBlank()) emptySet()
        else raw.split(",").filter { it.isNotBlank() }.toSet()
    }.distinctUntilChanged()

    val artistRenames: Flow<Map<String, String>> = context.xvoxDataStore.data.map { prefs ->
        val raw = prefs[Keys.artistRenames].orEmpty()
        if (raw.isBlank()) emptyMap()
        else raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=", limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
    }.distinctUntilChanged()

    val hiddenSearchArtists: Flow<Set<String>> = context.xvoxDataStore.data.map { prefs ->
        val raw = prefs[Keys.hiddenSearchArtists].orEmpty()
        if (raw.isBlank()) emptySet()
        else raw.split(",").filter { it.isNotBlank() }.toSet()
    }.distinctUntilChanged()

    val hiddenSearchPlaylists: Flow<Set<String>> = context.xvoxDataStore.data.map { prefs ->
        val raw = prefs[Keys.hiddenSearchPlaylists].orEmpty()
        if (raw.isBlank()) emptySet()
        else raw.split(",").filter { it.isNotBlank() }.toSet()
    }.distinctUntilChanged()

    val recentSongIds: Flow<List<Long>> = context.xvoxDataStore.data.map { prefs ->
        XvoxRecentHistoryCapacity.apply(
            decodeRecentIds(prefs[Keys.recentSongIds].orEmpty()),
            prefs[Keys.recentHistoryCapacity] ?: 20
        )
    }.distinctUntilChanged()

    /** 20 is the legacy/default capacity; zero represents an explicitly selected Unlimited list. */
    val recentHistoryCapacity: Flow<Int> = context.xvoxDataStore.data.map { prefs ->
        XvoxRecentHistoryCapacity.normalize(prefs[Keys.recentHistoryCapacity] ?: 20)
    }.distinctUntilChanged()

    /** Where each recent song was started from: Liked, a playlist name, All Songs, XvoxSplit… */
    val recentSongSources: Flow<Map<Long, String>> = context.xvoxDataStore.data.map { prefs ->
        decodeRecentSources(prefs[Keys.recentSongSources].orEmpty())
    }.distinctUntilChanged()

    val lastPlayedSongId: Flow<Long?> = context.xvoxDataStore.data.map { prefs ->
        prefs[Keys.lastPlayedSongId]
    }.distinctUntilChanged()

    val recentSearches: Flow<List<String>> = context.xvoxDataStore.data.map { prefs ->
        decodeRecentSearches(prefs[Keys.recentSearches].orEmpty())
    }.distinctUntilChanged()

    val lyricsSettings: Flow<LyricsSettings> = context.xvoxDataStore.data.map { it[Keys.lyricsSettings].orEmpty() }.distinctUntilChanged().map { LyricsSettings.decode(it) }
    val savedQueuesJson: Flow<String> = context.xvoxDataStore.data.map { it[Keys.savedQueuesJson].orEmpty() }.distinctUntilChanged()
    suspend fun setSavedQueuesJson(json: String) {
        context.xvoxDataStore.edit { it[Keys.savedQueuesJson] = json }
    }
    val splitShowPill: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.splitShowPill] ?: true }.distinctUntilChanged()
    val splitHideCollection: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.splitHideCollection] ?: false }.distinctUntilChanged()
    val playlistStyle: Flow<String> = context.xvoxDataStore.data.map { if (it[Keys.playlistStyle] == "cards") "cards" else "long" }.distinctUntilChanged()
    val playlistRows: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.playlistRows] ?: 2).coerceIn(1, 3) }.distinctUntilChanged()
    val playlistColumns: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.playlistColumns] ?: 1).coerceIn(1, 3) }.distinctUntilChanged()
    /** 0 keeps the legacy proportional card size; otherwise an explicit dp card height. */
    val playlistLongHeight: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.playlistLongHeight] ?: 0).coerceIn(0, 420) }.distinctUntilChanged()
    val homeMerge: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.homeMerge] ?: false }.distinctUntilChanged()
    val homeMergedSections: Flow<Set<String>> = context.xvoxDataStore.data.map {
        val raw = it[Keys.homeMergedSections]
        if (raw != null) {
            raw.split(",").filter { id -> id.isNotBlank() && id in HomeSections.defaultOrder }.toSet()
        } else if (it[Keys.homeMerge] == true) {
            val hidden = it[Keys.homeHiddenSections].orEmpty().split(",").toSet()
            setOf(HomeSections.ARTISTS, HomeSections.LIKED, HomeSections.PLAYLISTS) - hidden
        } else {
            emptySet()
        }
    }.distinctUntilChanged()
    val homeSectionOrder: Flow<List<String>> = context.xvoxDataStore.data.map {
        val raw = it[Keys.homeSectionOrder]
        if (raw.isNullOrBlank()) HomeSections.placeRecent(HomeSections.defaultOrder, it[Keys.recentsPlacement] ?: "bottom")
        else HomeSections.normalize(raw.split(","))
    }.distinctUntilChanged()
    val homeHiddenSections: Flow<Set<String>> = context.xvoxDataStore.data.map {
        it[Keys.homeHiddenSections].orEmpty().split(",").filter { id -> id in HomeSections.defaultOrder }.toSet()
    }.distinctUntilChanged()
    val homePresentation: Flow<HomePresentation> = context.xvoxDataStore.data.map {
        val placement = it[Keys.recentsPlacement] ?: "bottom"
        val rawMerged = it[Keys.homeMergedSections]
        val mergedSet = if (rawMerged != null) {
            rawMerged.split(",").filter { id -> id.isNotBlank() && id in HomeSections.defaultOrder }.toSet()
        } else if (it[Keys.homeMerge] == true) {
            val hidden = it[Keys.homeHiddenSections].orEmpty().split(",").toSet()
            setOf(HomeSections.ARTISTS, HomeSections.LIKED, HomeSections.PLAYLISTS) - hidden
        } else {
            emptySet()
        }
        HomePresentation(
            style = normalizeHomeStyle(it[Keys.homeLayoutStyle]), direction = it[Keys.homeScrollDirection] ?: "vertical",
            // Existing shared-column records migrate only into portrait. Landscape is intentionally
            // independent and always begins at its requested eight-column default.
            portraitColumns = (it[Keys.homePortraitColumns] ?: it[Keys.homeColumns] ?: 4).coerceIn(3, 6),
            landscapeColumns = (it[Keys.homeLandscapeColumns] ?: 8).coerceIn(8, 10),
            rows = (it[Keys.homeHorizontalRows] ?: 4).coerceIn(3, 10), hideRecents = it[Keys.hideRecentlyPlayed] ?: false,
            recentsPlacement = placement, merge = mergedSet.isNotEmpty(),
            mergedSections = mergedSet,
            order = it[Keys.homeSectionOrder]?.let { raw -> HomeSections.normalize(raw.split(",")) }
                ?: HomeSections.placeRecent(HomeSections.defaultOrder, placement),
            playlistStyle = if (it[Keys.playlistStyle] == "cards") "cards" else "long", hideSplit = it[Keys.splitHideCollection] ?: false,
            playlistCardOrientation = if (it[Keys.playlistCardOrientation] == "horizontal") "horizontal" else "vertical",
            playlistLongHeight = (it[Keys.playlistLongHeight] ?: 0).coerceIn(0, 420),
            playlistRows = (it[Keys.playlistRows] ?: 2).coerceIn(1, 3),
            playlistColumns = (it[Keys.playlistColumns] ?: 1).coerceIn(1, 3),
            artistColumns = (it[Keys.artistColumns] ?: 5).coerceIn(2, 7),
            artistGap = (it[Keys.artistGap] ?: 8).coerceIn(2, 24),
            artistRows = (it[Keys.artistRows] ?: 4).coerceIn(1, 8),
            artistHideText = it[Keys.artistHideText] ?: false,
            artistDirection = if (it[Keys.artistDirection] == "horizontal") "horizontal" else "vertical",
            hidden = it[Keys.homeHiddenSections].orEmpty().split(",").filter { id -> id in HomeSections.defaultOrder }.toSet()
        )
    }.distinctUntilChanged()
    val crossfadeSmart: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.crossfadeSmart] ?: true }.distinctUntilChanged()
    val crossfadeClashControl: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.crossfadeClashControl] ?: .7f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val crossfadeBeatSync: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.crossfadeBeatSync] ?: true }.distinctUntilChanged()
    val crossfadeCurveStyle: Flow<Int> = context.xvoxDataStore.data.map {
        (it[Keys.crossfadeCurveStyle] ?: 0).coerceIn(0, 2)
    }.distinctUntilChanged()
    val widgetPaddingX: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.widgetPaddingX] ?: 10).coerceIn(0, 32) }.distinctUntilChanged()
    val widgetPaddingY: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.widgetPaddingY] ?: 8).coerceIn(0, 28) }.distinctUntilChanged()
    val crossfade: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.crossfade] ?: false }.distinctUntilChanged()
    val gapless: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.gapless] ?: true }.distinctUntilChanged()
    val crossfadeDuration: Flow<Int> = context.xvoxDataStore.data.map { it[Keys.crossfadeDuration] ?: 3 }.distinctUntilChanged()
    val pauseOnHeadphoneDisconnect: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.pauseOnHeadphoneDisconnect] ?: true }.distinctUntilChanged()
    val playOnHeadsetConnect: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.playOnHeadsetConnect] ?: false }.distinctUntilChanged()
    val btDisconnectAction: Flow<String> = context.xvoxDataStore.data.map { it[Keys.btDisconnectAction] ?: "pause" }.distinctUntilChanged()
    val btConnectAction: Flow<String> = context.xvoxDataStore.data.map { it[Keys.btConnectAction] ?: "none" }.distinctUntilChanged()

    val equalizerEnabled: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.equalizerEnabled] ?: false }.distinctUntilChanged()
    val eqPreset: Flow<String> = context.xvoxDataStore.data.map {
        com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(it[Keys.eqPreset])
    }.distinctUntilChanged()
    val eqBandCount: Flow<Int> = context.xvoxDataStore.data.map { com.xvox.music.audio.EqBands.count(it[Keys.eqBandCount] ?: 5) }.distinctUntilChanged()
    val noiseReduction: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.noiseReduction] ?: 0f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val noiseReductionEnabled: Flow<Boolean> = context.xvoxDataStore.data.map {
        it[Keys.noiseReductionEnabled] ?: ((it[Keys.noiseReduction] ?: 0f) > .001f)
    }.distinctUntilChanged()
    val softenHighs: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.softenHighs] ?: 0f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val grainControlEnabled: Flow<Boolean> = context.xvoxDataStore.data.map {
        it[Keys.grainControlEnabled] ?: ((it[Keys.softenHighs] ?: 0f) > .001f)
    }.distinctUntilChanged()
    val eqBands: Flow<List<Int>> = context.xvoxDataStore.data.map {
        com.xvox.music.audio.EqBands.convert(decodeBands(it[Keys.eqBands].orEmpty()), com.xvox.music.audio.EqBands.count(it[Keys.eqBandCount] ?: 5))
    }.distinctUntilChanged()
    val customEqBands: Flow<List<Int>> = context.xvoxDataStore.data.map { prefs ->
        val saved = prefs[Keys.customEqBands]
        val legacyCustom = if (saved.isNullOrBlank() &&
            com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(prefs[Keys.eqPreset]) == "Custom"
        ) prefs[Keys.eqBands].orEmpty() else saved.orEmpty()
        com.xvox.music.audio.EqBands.convert(decodeBands(legacyCustom), 5)
    }.distinctUntilChanged()
    val balance: Flow<Float> = context.xvoxDataStore.data.map { it[Keys.balance] ?: 0f }.distinctUntilChanged()
    val stereoWidening: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.stereoWidening] ?: false }.distinctUntilChanged()
    val surroundPanSpeed: Flow<Int> = context.xvoxDataStore.data.map { it[Keys.surroundPanSpeed] ?: 6 }.distinctUntilChanged()
    val surroundWidth: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.surroundWidth] ?: .78f).coerceIn(.05f, 1f) }.distinctUntilChanged()
    val surroundPosition: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.surroundPosition] ?: 0f).coerceIn(-1.5f, 1.5f) }.distinctUntilChanged()
    val roomAmount: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.roomAmount] ?: .5f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val reverbAmount: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.reverbAmount] ?: 0f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val reverbPreset: Flow<String> = context.xvoxDataStore.data.map { prefs ->
        com.xvox.music.audio.ReverbPresets.normalize(
            prefs[Keys.reverbPreset] ?: com.xvox.music.audio.ReverbPresets.legacySelection(
                prefs[Keys.roomAmount] ?: .5f,
                prefs[Keys.reverbAmount] ?: 0f
            )
        )
    }.distinctUntilChanged()
    val hrtf: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.hrtf] ?: .6f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val centerPreservation: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.centerPreservation] ?: 0f).coerceIn(0f, 1f) }.distinctUntilChanged()

    /** Raw storage contract is intentionally owned by data/sourcemode's typed repository. */
    val sourceMode: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.sourceMode] ?: "offline" }
        .distinctUntilChanged()

    val appVolume: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.appVolume] ?: 1.0f).coerceIn(0f, 2f) }.distinctUntilChanged()
    val distortionControl: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.distortionControl] ?: 0f).coerceIn(0f, 1f) }.distinctUntilChanged()
    val distortionControlEnabled: Flow<Boolean> = context.xvoxDataStore.data.map {
        it[Keys.distortionControlEnabled] ?: ((it[Keys.distortionControl] ?: 0f) > .001f)
    }.distinctUntilChanged()
    val volumeLimit: Flow<Float> = context.xvoxDataStore.data.map { it[Keys.volumeLimit] ?: 1.0f }.distinctUntilChanged()

    val hapticFeedbackEnabled: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.hapticFeedbackEnabled] ?: true }.distinctUntilChanged()
    val hapticIntensity: Flow<String> = context.xvoxDataStore.data.map { it[Keys.hapticIntensity] ?: "medium" }.distinctUntilChanged()
    val theme: Flow<String> = context.xvoxDataStore.data.map { it[Keys.theme] ?: "System" }.distinctUntilChanged()
    val accentColor: Flow<String> = context.xvoxDataStore.data.map { it[Keys.accentColor] ?: "Red" }.distinctUntilChanged()
    val fullscreenLyricsGradient: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.fullscreenLyricsGradient] ?: true }.distinctUntilChanged()

    suspend fun setFullscreenLyricsGradient(enabled: Boolean) {
        context.xvoxDataStore.edit { it[Keys.fullscreenLyricsGradient] = enabled }
    }
    val themeBackground: Flow<String> = context.xvoxDataStore.data.map { it[Keys.themeBackground] ?: "Default" }.distinctUntilChanged()
    val themeBackgroundImage: Flow<String> = context.xvoxDataStore.data.map { it[Keys.themeBackgroundImage].orEmpty() }.distinctUntilChanged()
    val cardTransparency: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.cardTransparency] ?: 0f).coerceIn(0f, 0.6f) }.distinctUntilChanged()
    val hideStatusBar: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.hideStatusBar] ?: false }.distinctUntilChanged()
    // M is the fresh-install default; L remains available without changing older saved choices.
    val fontSizeScale: Flow<Float> = context.xvoxDataStore.data
        .map { normalizeTextScale(it[Keys.fontSizeScale] ?: .90f) }
        .distinctUntilChanged()
    val fontFamily: Flow<String> = context.xvoxDataStore.data
        .map { raw ->
            val key = raw[Keys.fontFamily].orEmpty()
            if (com.xvox.music.core.design.theme.XvoxFontOptions.any { it.key == key }) key else "inter"
        }
        .distinctUntilChanged()
    val displaySize: Flow<String> = context.xvoxDataStore.data
        .map { normalizeDisplaySize(it[Keys.displaySize]) }
        .distinctUntilChanged()
    val appOrientation: Flow<String> = context.xvoxDataStore.data
        .map { normalizeAppOrientation(it[Keys.appOrientation]) }
        .distinctUntilChanged()
    val fourRowsGrid: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.fourRowsGrid] ?: true }.distinctUntilChanged()

    val homeLayoutStyle: Flow<String> = context.xvoxDataStore.data.map { normalizeHomeStyle(it[Keys.homeLayoutStyle]) }.distinctUntilChanged()
    val homeScrollDirection: Flow<String> = context.xvoxDataStore.data.map { it[Keys.homeScrollDirection] ?: "vertical" }.distinctUntilChanged()
    /** Legacy compatibility alias: portrait is the only former shared presentation. */
    val homeColumns: Flow<Int> = context.xvoxDataStore.data.map {
        (it[Keys.homePortraitColumns] ?: it[Keys.homeColumns] ?: 4).coerceIn(3, 6)
    }.distinctUntilChanged()
    val homePortraitColumns: Flow<Int> = homeColumns
    val homeLandscapeColumns: Flow<Int> = context.xvoxDataStore.data.map {
        (it[Keys.homeLandscapeColumns] ?: 8).coerceIn(8, 10)
    }.distinctUntilChanged()
    val homeHorizontalRows: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.homeHorizontalRows] ?: 4).coerceIn(3, 10) }.distinctUntilChanged()
    val recentsPlacement: Flow<String> = context.xvoxDataStore.data.map { if (it[Keys.recentsPlacement] == "top") "top" else "bottom" }.distinctUntilChanged()
    val eqHeadroomDb: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.eqHeadroomDb] ?: 0f).coerceIn(0f, 18f) }.distinctUntilChanged()
    val surroundDepth: Flow<Float> = context.xvoxDataStore.data.map { (it[Keys.surroundDepth] ?: 0.65f).coerceIn(0f, 1f) }.distinctUntilChanged()

    // Read audio settings atomically, so a preset never passes through a half-updated state.
    val audioDspSettings: Flow<com.xvox.music.audio.AudioDspSettings> = context.xvoxDataStore.data.map {
        val preset = com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(it[Keys.eqPreset])
        val count = com.xvox.music.audio.EqBands.count(it[Keys.eqBandCount] ?: 5)
        val bands = com.xvox.music.audio.EqBands.convert(com.xvox.music.audio.AudioEffectsManager.PRESETS[preset] ?: decodeBands(it[Keys.eqBands].orEmpty()), count)
        val noiseAmount = (it[Keys.noiseReduction] ?: 0f).coerceIn(0f, 1f)
        val grainAmount = (it[Keys.softenHighs] ?: 0f).coerceIn(0f, 1f)
        val reverbAmount = (it[Keys.reverbAmount] ?: 0f).coerceIn(0f, 1f)
        val reverbPreset = com.xvox.music.audio.ReverbPresets.normalize(
            it[Keys.reverbPreset] ?: com.xvox.music.audio.ReverbPresets.legacySelection(
                it[Keys.roomAmount] ?: .5f,
                reverbAmount
            )
        )
        com.xvox.music.audio.AudioDspSettings(
            equalizerEnabled = it[Keys.equalizerEnabled] ?: false,
            bands = bands.map { it.toFloat() }, bandCount = count,
            noiseReduction = noiseAmount, softenHighs = grainAmount,
            noiseReductionEnabled = it[Keys.noiseReductionEnabled] ?: (noiseAmount > .001f),
            grainControlEnabled = it[Keys.grainControlEnabled] ?: (grainAmount > .001f),
            headroomDb = (it[Keys.eqHeadroomDb] ?: 0f).coerceIn(0f, 18f),
            balance = (it[Keys.balance] ?: 0f).coerceIn(-1f, 1f),
            surroundEnabled = it[Keys.stereoWidening] ?: false,
            surroundDepth = (it[Keys.surroundDepth] ?: 0.65f).coerceIn(0f, 1f),
            orbitSeconds = (it[Keys.surroundPanSpeed] ?: 6).toFloat().coerceIn(0f, 20f),
            masterVolume = ((it[Keys.appVolume] ?: 1f).coerceIn(0f, 2f) * (it[Keys.volumeLimit] ?: 1f)).coerceIn(0f, 2f),
            distortionControl = (it[Keys.distortionControl] ?: 0f).coerceIn(0f, 1f),
            distortionControlEnabled = it[Keys.distortionControlEnabled] ?: ((it[Keys.distortionControl] ?: 0f) > .001f),
            surroundWidth = (it[Keys.surroundWidth] ?: .78f).coerceIn(.05f, 1f),
            surroundPosition = (it[Keys.surroundPosition] ?: 0f).coerceIn(-1.5f, 1.5f),
            roomAmount = (it[Keys.roomAmount] ?: .5f).coerceIn(0f, 1f),
            reverbAmount = reverbAmount,
            reverbPreset = reverbPreset,
            hrtf = (it[Keys.hrtf] ?: .6f).coerceIn(0f, 1f),
            centerPreservation = (it[Keys.centerPreservation] ?: 0f).coerceIn(0f, 1f)
        )
    }.distinctUntilChanged()

    val hideRecentlyPlayed: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.hideRecentlyPlayed] ?: false }.distinctUntilChanged()
    val sortOrder: Flow<String> = context.xvoxDataStore.data.map { it[Keys.sortOrder] ?: "A-Z" }.distinctUntilChanged()

    val ignoreBelowSec: Flow<Int> = context.xvoxDataStore.data.map { it[Keys.ignoreBelowSec] ?: 0 }.distinctUntilChanged()
    val ignoreBelowKb: Flow<Int> = context.xvoxDataStore.data.map { it[Keys.ignoreBelowKb] ?: 0 }.distinctUntilChanged()

    /** Header monogram size in dp (18..56). */
    val headerLogoSize: Flow<Int> = context.xvoxDataStore.data.map { (it[Keys.headerLogoSize] ?: 24).coerceIn(18, 56) }.distinctUntilChanged()

    /** songId -> how many times it was started from the library. */
    val playCounts: Flow<Map<Long, Int>> = context.xvoxDataStore.data.map { prefs ->
        decodePlayCounts(prefs[Keys.playCounts].orEmpty())
    }.distinctUntilChanged()
    val ignoredFolders: Flow<Set<String>> = context.xvoxDataStore.data.map {
        it[Keys.ignoredFolders].orEmpty().split("\n").map { s -> s.trim() }.filter { s -> s.isNotEmpty() }.toSet()
    }.distinctUntilChanged()

    val widgetCustomization: Flow<com.xvox.music.widget.WidgetCustomization> = context.xvoxDataStore.data.map { it[Keys.widgetCustomization].orEmpty() }
        .distinctUntilChanged().map { com.xvox.music.widget.WidgetCustomization.decode(it) }
    val widgetStyle: Flow<com.xvox.music.widget.WidgetStyle> = context.xvoxDataStore.data.map {
        com.xvox.music.widget.WidgetStyle(it[Keys.widgetTransparency] ?: .25f, it[Keys.widgetTheme] ?: "Dark",
            it[Keys.widgetCustomColor] ?: "#000000", it[Keys.widgetShowLogo] ?: true, it[Keys.widgetCornerRadius] ?: 16,
            (it[Keys.widgetPaddingX] ?: 10).coerceIn(0, 32), (it[Keys.widgetPaddingY] ?: 8).coerceIn(0, 28),
            com.xvox.music.widget.WidgetCustomization.decode(it[Keys.widgetCustomization].orEmpty()))
    }.distinctUntilChanged()
    val widgetTransparency: Flow<Float> = context.xvoxDataStore.data.map { it[Keys.widgetTransparency] ?: 0.25f }.distinctUntilChanged()
    val widgetTheme: Flow<String> = context.xvoxDataStore.data.map { it[Keys.widgetTheme] ?: "Dark" }.distinctUntilChanged()
    val widgetCustomColor: Flow<String> = context.xvoxDataStore.data.map { it[Keys.widgetCustomColor] ?: "#000000" }.distinctUntilChanged()
    val widgetShowLogo: Flow<Boolean> = context.xvoxDataStore.data.map { it[Keys.widgetShowLogo] ?: true }.distinctUntilChanged()
    val widgetCornerRadius: Flow<Int> = context.xvoxDataStore.data.map { it[Keys.widgetCornerRadius] ?: 16 }.distinctUntilChanged()

    val chromeStyle: Flow<com.xvox.music.core.ui.chrome.XvoxChromeStyle> = context.xvoxDataStore.data
        .map { com.xvox.music.core.ui.chrome.XvoxChromeStyle.decode(it[Keys.chromeStyle].orEmpty()) }
        .distinctUntilChanged()
    val backgroundBrightness: Flow<Float> = context.xvoxDataStore.data
        .map { (it[Keys.backgroundBrightness] ?: 0.8f).coerceIn(0.2f, 1f) }.distinctUntilChanged()
    val audioOutputRoute: Flow<String> = context.xvoxDataStore.data
        .map { (it[Keys.audioOutputRoute] ?: "auto").let { route -> if (route == "headset" || route == "phone") route else "auto" } }
        .distinctUntilChanged()
    /** Now Playing cover swipe transition: slide, crossfade, tumble, page, cascade, rotate, cube. */
    val coverTransition: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.coverTransition] ?: "slide" }.distinctUntilChanged()

    suspend fun setCoverTransition(v: String) {
        context.xvoxDataStore.edit { it[Keys.coverTransition] = v }
    }

    val playbackSpeed: Flow<Float> = context.xvoxDataStore.data
        .map { (it[Keys.playbackSpeed] ?: 1f).coerceIn(.25f, 3f) }.distinctUntilChanged()
    val playbackPitch: Flow<Float> = context.xvoxDataStore.data
        .map { (it[Keys.playbackPitch] ?: 1f).coerceIn(.25f, 3f) }.distinctUntilChanged()
    val headerImageUri: Flow<String?> = context.xvoxDataStore.data.map { it[Keys.headerImageUri]?.takeIf { s -> s.isNotBlank() } }
    val savedCustomHeaderUri: Flow<String?> = context.xvoxDataStore.data.map { it[Keys.savedCustomHeaderUri]?.takeIf { s -> s.isNotBlank() } }
        .distinctUntilChanged()
    val nowPlayingStyle: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.nowPlayingStyle] ?: "default" }.distinctUntilChanged()
    val nowPlayingLayout: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.nowPlayingLayout] ?: "xvox" }.distinctUntilChanged()
    suspend fun setNowPlayingLayout(v: String) { context.xvoxDataStore.edit { it[Keys.nowPlayingLayout] = v } }
    /** xvox | material | ios - app-wide design language. */
    val designLanguage: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.designLanguage] ?: "xvox" }.distinctUntilChanged()
    suspend fun setDesignLanguage(v: String) { context.xvoxDataStore.edit { it[Keys.designLanguage] = v } }
    val nowPlayingBackgroundStyle: Flow<String> = context.xvoxDataStore.data
        .map { normalizeNowPlayingBackgroundStyle(it[Keys.nowPlayingBackgroundStyle]) }.distinctUntilChanged()
    val nowPlayingCoverBlur: Flow<Float> = context.xvoxDataStore.data
        .map { (it[Keys.nowPlayingCoverBlur] ?: 24f).coerceIn(3f, 50f) }.distinctUntilChanged()
    val persistentBackgroundPlayback: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.persistentBackgroundPlayback] ?: false }.distinctUntilChanged()
    val backgroundPlaybackPermissionRequested: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.backgroundPlaybackPermissionRequested] ?: false }.distinctUntilChanged()
    val settingsPreviewHidden: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.settingsPreviewHidden] ?: false }.distinctUntilChanged()
    val lastSettingsTab: Flow<String> = context.xvoxDataStore.data
        .map { it[Keys.lastSettingsTab] ?: "Appearance" }.distinctUntilChanged()
    val playlistCardOrientation: Flow<String> = context.xvoxDataStore.data
        .map { if (it[Keys.playlistCardOrientation] == "horizontal") "horizontal" else "vertical" }
        .distinctUntilChanged()
    val profileLinesInitialized: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.profileLinesInitialized] ?: false }.distinctUntilChanged()
    /** How long each rotating line under the name stays on screen. */
    val greetingIntervalMs: Flow<Long> = context.xvoxDataStore.data
        .map { (it[Keys.greetingIntervalMs] ?: 8_000L).coerceIn(1_500L, 60_000L) }
        .distinctUntilChanged()
    /** Per-size widget settings: "3x1" -> that size's own customization. */
    val widgetSizes: Flow<Map<String, com.xvox.music.widget.WidgetCustomization>> = context.xvoxDataStore.data
        .map { com.xvox.music.widget.WidgetCustomization.decodeSizes(it[Keys.widgetSizes].orEmpty()) }
        .distinctUntilChanged()
    val profileLines: Flow<List<String>> = context.xvoxDataStore.data
        .map { it[Keys.profileLines].orEmpty().lines().map { l -> l.trim() }.filter { l -> l.isNotEmpty() }.distinct().take(4) }
        .distinctUntilChanged()
    /** Daily music reminders are opt-out by default; an explicit false is always respected. */
    val remindersEnabled: Flow<Boolean> = context.xvoxDataStore.data
        .map { it[Keys.remindersEnabled] ?: true }.distinctUntilChanged()

    suspend fun setLyricsSettings(settings: LyricsSettings) { context.xvoxDataStore.edit { it[Keys.lyricsSettings] = settings.sanitized().encode() } }
    suspend fun setSplitShowPill(v: Boolean) { context.xvoxDataStore.edit { it[Keys.splitShowPill] = v } }
    suspend fun setSplitHideCollection(v: Boolean) { context.xvoxDataStore.edit { it[Keys.splitHideCollection] = v } }
    suspend fun setPlaylistStyle(value: String) { context.xvoxDataStore.edit { it[Keys.playlistStyle] = if (value == "cards") "cards" else "long" } }
    suspend fun setPlaylistLongHeight(value: Int) { context.xvoxDataStore.edit { it[Keys.playlistLongHeight] = value.coerceIn(0, 420) } }
    suspend fun setPlaylistRows(value: Int) { context.xvoxDataStore.edit { it[Keys.playlistRows] = value.coerceIn(1, 3) } }
    suspend fun setPlaylistColumns(value: Int) { context.xvoxDataStore.edit { it[Keys.playlistColumns] = value.coerceIn(1, 3) } }
    suspend fun setArtistColumns(value: Int) { context.xvoxDataStore.edit { it[Keys.artistColumns] = value.coerceIn(2, 7) } }
    suspend fun setArtistGap(value: Int) { context.xvoxDataStore.edit { it[Keys.artistGap] = value.coerceIn(2, 24) } }
    suspend fun setArtistRows(value: Int) { context.xvoxDataStore.edit { it[Keys.artistRows] = value.coerceIn(1, 8) } }
    suspend fun setArtistHideText(hide: Boolean) { context.xvoxDataStore.edit { it[Keys.artistHideText] = hide } }
    suspend fun setArtistDirection(value: String) { context.xvoxDataStore.edit { it[Keys.artistDirection] = if (value == "horizontal") "horizontal" else "vertical" } }
    suspend fun setHomeMerge(enabled: Boolean) {
        context.xvoxDataStore.edit {
            it[Keys.homeMerge] = enabled
            if (enabled) {
                val current = it[Keys.homeMergedSections]?.split(",")?.filter { id -> id.isNotBlank() && id in HomeSections.defaultOrder }?.toSet().orEmpty()
                if (current.isEmpty()) {
                    it[Keys.homeMergedSections] = setOf(HomeSections.ARTISTS, HomeSections.LIKED, HomeSections.PLAYLISTS).joinToString(",")
                }
            } else {
                it[Keys.homeMergedSections] = ""
            }
        }
    }
    suspend fun setHomeSectionMerged(id: String, merged: Boolean) {
        if (id !in HomeSections.defaultOrder) return
        context.xvoxDataStore.edit { prefs ->
            val raw = prefs[Keys.homeMergedSections]
            val current = if (raw != null) {
                raw.split(",").filter { it.isNotBlank() && it in HomeSections.defaultOrder }.toSet()
            } else if (prefs[Keys.homeMerge] == true) {
                val hidden = prefs[Keys.homeHiddenSections].orEmpty().split(",").toSet()
                setOf(HomeSections.ARTISTS, HomeSections.LIKED, HomeSections.PLAYLISTS) - hidden
            } else {
                emptySet()
            }
            val updated = if (merged) current + id else current - id
            prefs[Keys.homeMergedSections] = updated.joinToString(",")
            prefs[Keys.homeMerge] = updated.isNotEmpty()
            if (merged) {
                val hidden = prefs[Keys.homeHiddenSections].orEmpty().split(",").filter { it.isNotBlank() }.toSet()
                prefs[Keys.homeHiddenSections] = (hidden - id).joinToString(",")
            }
        }
    }
    suspend fun setHomeSectionOrder(order: List<String>) {
        context.xvoxDataStore.edit {
            val normalized = HomeSections.normalize(order)
            it[Keys.homeSectionOrder] = normalized.joinToString(",")
            it[Keys.recentsPlacement] = if (normalized.indexOf(HomeSections.RECENT) < normalized.indexOf(HomeSections.ALL)) "top" else "bottom"
        }
    }
    suspend fun setHomeSectionVisible(id: String, visible: Boolean) {
        if (id !in HomeSections.defaultOrder) return
        context.xvoxDataStore.edit {
            val hidden = it[Keys.homeHiddenSections].orEmpty().split(",").filter { key -> key in HomeSections.defaultOrder }.toSet()
            it[Keys.homeHiddenSections] = (if (visible) hidden - id else hidden + id).joinToString(",")
            if (id == HomeSections.RECENT) it[Keys.hideRecentlyPlayed] = !visible
        }
    }
    suspend fun setCrossfadeSmart(v: Boolean) { context.xvoxDataStore.edit { it[Keys.crossfadeSmart] = v } }
    suspend fun setCrossfadeClashControl(v: Float) { context.xvoxDataStore.edit { it[Keys.crossfadeClashControl] = v.coerceIn(0f, 1f) } }
    suspend fun setCrossfadeBeatSync(enabled: Boolean) { context.xvoxDataStore.edit { it[Keys.crossfadeBeatSync] = enabled } }
    suspend fun setCrossfadeCurveStyle(style: Int) {
        context.xvoxDataStore.edit { it[Keys.crossfadeCurveStyle] = style.coerceIn(0, 2) }
    }
    suspend fun setWidgetCustomization(value: com.xvox.music.widget.WidgetCustomization) { context.xvoxDataStore.edit { it[Keys.widgetCustomization] = value.sanitized().encode() } }
    suspend fun setWidgetPaddingX(value: Int) { context.xvoxDataStore.edit { it[Keys.widgetPaddingX] = value.coerceIn(0, 32) } }
    suspend fun setWidgetPaddingY(value: Int) { context.xvoxDataStore.edit { it[Keys.widgetPaddingY] = value.coerceIn(0, 28) } }
    suspend fun setCrossfade(v: Boolean) { context.xvoxDataStore.edit { it[Keys.crossfade] = v } }
    suspend fun setGapless(v: Boolean) { context.xvoxDataStore.edit { it[Keys.gapless] = v } }
    suspend fun setCrossfadeDuration(v: Int) { context.xvoxDataStore.edit { it[Keys.crossfadeDuration] = v.coerceIn(1, 20) } }
    suspend fun setPauseOnHeadphoneDisconnect(v: Boolean) { context.xvoxDataStore.edit { it[Keys.pauseOnHeadphoneDisconnect] = v } }
    suspend fun setPlayOnHeadsetConnect(v: Boolean) { context.xvoxDataStore.edit { it[Keys.playOnHeadsetConnect] = v } }
    suspend fun setBtDisconnectAction(v: String) { context.xvoxDataStore.edit { it[Keys.btDisconnectAction] = v } }
    suspend fun setBtConnectAction(v: String) { context.xvoxDataStore.edit { it[Keys.btConnectAction] = v } }

    suspend fun setEqualizerEnabled(v: Boolean) { context.xvoxDataStore.edit { it[Keys.equalizerEnabled] = v } }
    suspend fun setEqPreset(preset: String) {
        context.xvoxDataStore.edit { it[Keys.eqPreset] = com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(preset) }
    }
    suspend fun setEqBands(bands: List<Int>) {
        context.xvoxDataStore.edit {
            val safe = com.xvox.music.audio.EqBands.convert(bands, 5).joinToString(",")
            it[Keys.eqBands] = safe
            it[Keys.customEqBands] = safe
        }
    }
    suspend fun setBalance(v: Float) { context.xvoxDataStore.edit { it[Keys.balance] = v } }
    suspend fun setStereoWidening(v: Boolean) { context.xvoxDataStore.edit { it[Keys.stereoWidening] = v } }
    suspend fun setSurroundPanSpeed(v: Int) { context.xvoxDataStore.edit { it[Keys.surroundPanSpeed] = v.coerceIn(0, 20) } }

    suspend fun setSourceMode(value: String) {
        context.xvoxDataStore.edit {
            it[Keys.sourceMode] = if (value.equals("online", ignoreCase = true)) "online" else "offline"
        }
    }
    suspend fun setAppVolume(v: Float) { context.xvoxDataStore.edit { it[Keys.appVolume] = v.coerceIn(0f, 2f) } }
    suspend fun setVolumeLimit(v: Float) { context.xvoxDataStore.edit { it[Keys.volumeLimit] = v } }

    /** Glass blur level of XVOX's own glass: clear, small, regular or large. */
    val glassMaterial: Flow<String> = context.xvoxDataStore.data.map { it[Keys.glassMaterial] ?: "clear" }.distinctUntilChanged()
    suspend fun setGlassMaterial(v: String) { context.xvoxDataStore.edit { it[Keys.glassMaterial] = v } }


    // Custom UI style: each surface picks its own language when "custom" is selected.
    val customNavStyle: Flow<String> = context.xvoxDataStore.data.map { it[Keys.customNavStyle] ?: "ios" }.distinctUntilChanged()
    suspend fun setCustomNavStyle(v: String) { context.xvoxDataStore.edit { it[Keys.customNavStyle] = v } }
    val customMiniStyle: Flow<String> = context.xvoxDataStore.data.map { it[Keys.customMiniStyle] ?: "ios" }.distinctUntilChanged()
    suspend fun setCustomMiniStyle(v: String) { context.xvoxDataStore.edit { it[Keys.customMiniStyle] = v } }
    val iosPlayerStyle: Flow<String> = context.xvoxDataStore.data.map { it[Keys.iosPlayerStyle] ?: "new" }.distinctUntilChanged()
    suspend fun setIosPlayerStyle(v: String) { context.xvoxDataStore.edit { it[Keys.iosPlayerStyle] = v } }
    val customNowPlayingStyle: Flow<String> = context.xvoxDataStore.data.map { it[Keys.customNowPlayingStyle] ?: "ios" }.distinctUntilChanged()
    suspend fun setCustomNowPlayingStyle(v: String) { context.xvoxDataStore.edit { it[Keys.customNowPlayingStyle] = v } }
    suspend fun setHapticFeedbackEnabled(v: Boolean) { context.xvoxDataStore.edit { it[Keys.hapticFeedbackEnabled] = v } }
    suspend fun setHapticIntensity(v: String) { context.xvoxDataStore.edit { it[Keys.hapticIntensity] = v } }
    suspend fun setTheme(v: String) { context.xvoxDataStore.edit { it[Keys.theme] = v } }
    suspend fun setAccentColor(v: String) { context.xvoxDataStore.edit { it[Keys.accentColor] = v } }
    suspend fun setThemeBackground(v: String) {
        context.xvoxDataStore.edit { it[Keys.themeBackground] = if (v == "Midnight" || v == "Warm" || Regex("#[0-9A-Fa-f]{6,8}").matches(v)) v else "Default" }
    }
    suspend fun setThemeBackgroundImage(uri: String?) {
        val previous = context.xvoxDataStore.data.map { it[Keys.themeBackgroundImage] }.first()
        val persisted = if (uri.isNullOrBlank()) null else persistGalleryImage(uri, "background")
        context.xvoxDataStore.edit { prefs ->
            if (persisted == null) prefs.remove(Keys.themeBackgroundImage)
            else prefs[Keys.themeBackgroundImage] = persisted
        }
        if (previous != null && previous != persisted) deleteAppFile(previous)
    }
    suspend fun setCardTransparency(v: Float) {
        context.xvoxDataStore.edit { it[Keys.cardTransparency] = v.coerceIn(0f, 0.6f) }
    }

    suspend fun setHideStatusBar(v: Boolean) {
        context.xvoxDataStore.edit { it[Keys.hideStatusBar] = v }
    }
    suspend fun setFontSizeScale(v: Float) {
        context.xvoxDataStore.edit { it[Keys.fontSizeScale] = normalizeTextScale(v) }
    }
    suspend fun setFontFamily(key: String) {
        val normalized = if (com.xvox.music.core.design.theme.XvoxFontOptions.any { it.key == key }) key else "inter"
        context.xvoxDataStore.edit { it[Keys.fontFamily] = normalized }
    }
    suspend fun setDisplaySize(value: String) {
        context.xvoxDataStore.edit { it[Keys.displaySize] = normalizeDisplaySize(value) }
    }
    suspend fun setAppOrientation(value: String) {
        context.xvoxDataStore.edit { it[Keys.appOrientation] = normalizeAppOrientation(value) }
    }
    suspend fun setFourRowsGrid(v: Boolean) { context.xvoxDataStore.edit { it[Keys.fourRowsGrid] = v } }

    suspend fun setHomeLayoutStyle(style: String) { context.xvoxDataStore.edit { it[Keys.homeLayoutStyle] = normalizeHomeStyle(style) } }
    suspend fun setHomeScrollDirection(direction: String) {
        context.xvoxDataStore.edit { it[Keys.homeScrollDirection] = if (direction == "vertical") "vertical" else "horizontal" }
    }
    /** Legacy callers now update portrait only; landscape deliberately remains independent. */
    suspend fun setHomeColumns(columns: Int) = setHomePortraitColumns(columns)
    suspend fun setHomePortraitColumns(columns: Int) {
        context.xvoxDataStore.edit { it[Keys.homePortraitColumns] = columns.coerceIn(3, 6) }
    }
    suspend fun setHomeLandscapeColumns(columns: Int) {
        context.xvoxDataStore.edit { it[Keys.homeLandscapeColumns] = columns.coerceIn(8, 10) }
    }
    suspend fun setHomeHorizontalRows(rows: Int) { context.xvoxDataStore.edit { it[Keys.homeHorizontalRows] = rows.coerceIn(3, 10) } }
    suspend fun setRecentsPlacement(value: String) {
        context.xvoxDataStore.edit {
            val placement = if (value == "top") "top" else "bottom"
            it[Keys.recentsPlacement] = placement
            val order = it[Keys.homeSectionOrder]?.split(",") ?: HomeSections.defaultOrder
            it[Keys.homeSectionOrder] = HomeSections.placeRecent(order, placement).joinToString(",")
        }
    }
    suspend fun setEqHeadroomDb(value: Float) { context.xvoxDataStore.edit { it[Keys.eqHeadroomDb] = value.coerceIn(0f, 18f) } }
    suspend fun setSurroundDepth(value: Float) { context.xvoxDataStore.edit { it[Keys.surroundDepth] = value.coerceIn(0f, 1f) } }
    suspend fun setIgnoredFolders(folders: Set<String>) { context.xvoxDataStore.edit { it[Keys.ignoredFolders] = folders.joinToString("\n") } }
    suspend fun setAudioState(state: com.xvox.music.audio.LiveEqState) {
        context.xvoxDataStore.edit {
            it[Keys.equalizerEnabled] = state.enabled
            it[Keys.eqPreset] = com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(state.preset)
            it[Keys.eqBands] = state.bands.joinToString(",")
            it[Keys.customEqBands] = com.xvox.music.audio.EqBands.convert(state.customBands, 5).joinToString(",")
            it[Keys.eqBandCount] = com.xvox.music.audio.EqBands.count(state.bandCount)
            it[Keys.noiseReduction] = state.noiseReduction.coerceIn(0f, 1f)
            it[Keys.noiseReductionEnabled] = state.noiseReductionEnabled
            it[Keys.softenHighs] = state.softenHighs.coerceIn(0f, 1f)
            it[Keys.grainControlEnabled] = state.grainControlEnabled
            it[Keys.eqHeadroomDb] = state.headroomDb.coerceIn(0f, 18f)
            it[Keys.balance] = state.balance.coerceIn(-1f, 1f)
            it[Keys.stereoWidening] = state.surroundEnabled
            it[Keys.surroundDepth] = state.surroundDepth.coerceIn(0f, 1f)
            it[Keys.surroundPanSpeed] = state.orbitSeconds.toInt().coerceIn(0, 20)
            it[Keys.surroundWidth] = state.surroundWidth.coerceIn(.05f, 1f)
            it[Keys.surroundPosition] = state.surroundPosition.coerceIn(-1.5f, 1.5f)
            it[Keys.roomAmount] = state.roomAmount.coerceIn(0f, 1f)
            it[Keys.reverbAmount] = state.reverbAmount.coerceIn(0f, 1f)
            it[Keys.reverbPreset] = com.xvox.music.audio.ReverbPresets.normalize(state.reverbPreset)
            it[Keys.hrtf] = state.hrtf.coerceIn(0f, 1f)
            it[Keys.centerPreservation] = state.centerPreservation.coerceIn(0f, 1f)
            it[Keys.appVolume] = state.appVolume.coerceIn(0f, 2f)
            it[Keys.distortionControl] = state.distortionControl.coerceIn(0f, 1f)
            it[Keys.distortionControlEnabled] = state.distortionControlEnabled
            it[Keys.volumeLimit] = state.volumeLimit.coerceIn(0f, 1f)
        }
    }
    suspend fun setEqState(enabled: Boolean, preset: String, bands: List<Int>) {
        context.xvoxDataStore.edit {
            it[Keys.equalizerEnabled] = enabled
            val normalized = com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(preset)
            val safe = List(5) { i -> bands.getOrElse(i) { 0 }.coerceIn(-12, 12) }.joinToString(",")
            it[Keys.eqPreset] = normalized
            it[Keys.eqBands] = safe
            if (normalized == "Custom") it[Keys.customEqBands] = safe
        }
    }
    suspend fun setEqConfiguration(preset: String, bands: List<Int>) {
        context.xvoxDataStore.edit {
            val normalized = com.xvox.music.audio.AudioEffectsManager.normalizeEqPreset(preset)
            val safe = List(5) { i -> bands.getOrElse(i) { 0 }.coerceIn(-12, 12) }.joinToString(",")
            it[Keys.eqPreset] = normalized
            it[Keys.eqBands] = safe
            if (normalized == "Custom") it[Keys.customEqBands] = safe
        }
    }
    suspend fun setHideRecentlyPlayed(hide: Boolean) { setHomeSectionVisible(HomeSections.RECENT, !hide) }
    suspend fun setSortOrder(order: String) { context.xvoxDataStore.edit { it[Keys.sortOrder] = order } }

    suspend fun setIgnoreBelowSec(sec: Int) { context.xvoxDataStore.edit { it[Keys.ignoreBelowSec] = sec.coerceIn(0, 86400) } }
    suspend fun setIgnoreBelowKb(kb: Int) { context.xvoxDataStore.edit { it[Keys.ignoreBelowKb] = kb.coerceIn(0, 10485760) } }

    suspend fun setHeaderLogoSize(dp: Int) { context.xvoxDataStore.edit { it[Keys.headerLogoSize] = dp.coerceIn(18, 56) } }

    /**
     * One tick per start. The map is trimmed to the two hundred best-played songs so the persisted
     * string stays tiny and every write stays cheap.
     */
    suspend fun recordPlayCount(songId: Long) {
        context.xvoxDataStore.edit { prefs ->
            val counts = decodePlayCounts(prefs[Keys.playCounts].orEmpty()).toMutableMap()
            counts[songId] = (counts[songId] ?: 0) + 1
            prefs[Keys.playCounts] = counts.entries
                .sortedByDescending { it.value }
                .take(200)
                .joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    private fun decodePlayCounts(raw: String): Map<Long, Int> =
        raw.split(';').mapNotNull { entry ->
            val eq = entry.indexOf('=')
            if (eq <= 0) null else {
                val id = entry.substring(0, eq).toLongOrNull()
                val count = entry.substring(eq + 1).toIntOrNull()
                if (id == null || count == null) null else id to count
            }
        }.toMap()
    suspend fun toggleIgnoredFolder(folder: String) {
        context.xvoxDataStore.edit { prefs ->
            val current = prefs[Keys.ignoredFolders].orEmpty().split("\n").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (current.contains(folder)) {
                current.remove(folder)
            } else {
                current.add(folder)
            }
            prefs[Keys.ignoredFolders] = current.joinToString("\n")
        }
    }

    suspend fun setWidgetTransparency(v: Float) { context.xvoxDataStore.edit { it[Keys.widgetTransparency] = v } }
    suspend fun setWidgetTheme(v: String) { context.xvoxDataStore.edit { it[Keys.widgetTheme] = v } }
    suspend fun setWidgetCustomColor(v: String) { context.xvoxDataStore.edit { it[Keys.widgetCustomColor] = v } }
    suspend fun setWidgetShowLogo(v: Boolean) { context.xvoxDataStore.edit { it[Keys.widgetShowLogo] = v } }
    suspend fun setWidgetCornerRadius(v: Int) { context.xvoxDataStore.edit { it[Keys.widgetCornerRadius] = v } }

    /** Atomic read-modify-write on the persisted chrome, so no writer can clobber another's fields
     *  (e.g. header transparency) with a stale copy. */
    suspend fun updateChromeStyle(
        change: (com.xvox.music.core.ui.chrome.XvoxChromeStyle) -> com.xvox.music.core.ui.chrome.XvoxChromeStyle
    ): com.xvox.music.core.ui.chrome.XvoxChromeStyle {
        var result = com.xvox.music.core.ui.chrome.XvoxChromeStyle()
        context.xvoxDataStore.edit {
            val cur = com.xvox.music.core.ui.chrome.XvoxChromeStyle.decode(it[Keys.chromeStyle].orEmpty())
            result = change(cur)
            it[Keys.chromeStyle] = result.encode()
        }
        return result
    }

    suspend fun setChromeStyle(v: com.xvox.music.core.ui.chrome.XvoxChromeStyle) {
        context.xvoxDataStore.edit { it[Keys.chromeStyle] = v.encode() }
    }
    suspend fun setBackgroundBrightness(v: Float) {
        context.xvoxDataStore.edit { it[Keys.backgroundBrightness] = v.coerceIn(0.2f, 1f) }
    }
    suspend fun setAudioOutputRoute(v: String) {
        context.xvoxDataStore.edit { it[Keys.audioOutputRoute] = when (v) { "headset", "phone" -> v; else -> "auto" } }
    }
    suspend fun setPlaybackSpeed(v: Float) {
        context.xvoxDataStore.edit { it[Keys.playbackSpeed] = v.coerceIn(.25f, 3f) }
    }
    suspend fun setPlaybackPitch(v: Float) {
        context.xvoxDataStore.edit { it[Keys.playbackPitch] = v.coerceIn(.25f, 3f) }
    }
    suspend fun setProfileLines(lines: List<String>) {
        context.xvoxDataStore.edit { it[Keys.profileLines] = lines.map { l -> l.trim() }.filter { l -> l.isNotEmpty() }.distinct().take(4).joinToString("\n") }
    }
    suspend fun setShowProfileLines(enabled: Boolean) {
        context.xvoxDataStore.edit { it[Keys.showProfileLines] = enabled }
    }
    suspend fun setHeaderImageUri(uri: String?) {
        context.xvoxDataStore.edit {
            it[Keys.headerImageUri] = uri.orEmpty()
            if (!uri.isNullOrBlank()) {
                it[Keys.savedCustomHeaderUri] = uri
            }
        }
    }
    suspend fun setNowPlayingStyle(style: String) {
        val normalized = if (style == "compact" || style == "immersive") "compact" else "default"
        context.xvoxDataStore.edit { it[Keys.nowPlayingStyle] = normalized }
    }
    suspend fun setNowPlayingBackgroundStyle(style: String) {
        context.xvoxDataStore.edit { it[Keys.nowPlayingBackgroundStyle] = normalizeNowPlayingBackgroundStyle(style) }
    }
    suspend fun setNowPlayingCoverBlur(amount: Float) {
        context.xvoxDataStore.edit { it[Keys.nowPlayingCoverBlur] = amount.coerceIn(3f, 50f) }
    }
    /** Commit the overflow sheet's style and local cover-blur draft in one observable DataStore edit. */
    suspend fun setNowPlayingBackground(style: String, coverBlur: Float) {
        context.xvoxDataStore.edit {
            it[Keys.nowPlayingBackgroundStyle] = normalizeNowPlayingBackgroundStyle(style)
            it[Keys.nowPlayingCoverBlur] = coverBlur.coerceIn(3f, 50f)
        }
    }
    suspend fun setPersistentBackgroundPlayback(enabled: Boolean) {
        context.xvoxDataStore.edit { it[Keys.persistentBackgroundPlayback] = enabled }
    }
    suspend fun setBackgroundPlaybackPermissionRequested(requested: Boolean) {
        context.xvoxDataStore.edit { it[Keys.backgroundPlaybackPermissionRequested] = requested }
    }
    suspend fun setSettingsPreviewHidden(hidden: Boolean) {
        context.xvoxDataStore.edit { it[Keys.settingsPreviewHidden] = hidden }
    }
    suspend fun setLastSettingsTab(tab: String) {
        context.xvoxDataStore.edit { it[Keys.lastSettingsTab] = tab }
    }
    suspend fun setPlaylistCardOrientation(value: String) {
        context.xvoxDataStore.edit { it[Keys.playlistCardOrientation] = if (value == "horizontal") "horizontal" else "vertical" }
    }
    suspend fun setGreetingIntervalMs(value: Long) {
        context.xvoxDataStore.edit { it[Keys.greetingIntervalMs] = value.coerceIn(1_500L, 60_000L) }
    }
    suspend fun setProfileLinesInitialized(value: Boolean) {
        context.xvoxDataStore.edit { it[Keys.profileLinesInitialized] = value }
    }
    suspend fun setWidgetSizeCustomization(key: String, value: com.xvox.music.widget.WidgetCustomization) {
        context.xvoxDataStore.edit { prefs ->
            val next = com.xvox.music.widget.WidgetCustomization.decodeSizes(prefs[Keys.widgetSizes].orEmpty()).toMutableMap()
            next[key] = value.sanitized()
            prefs[Keys.widgetSizes] = com.xvox.music.widget.WidgetCustomization.encodeSizes(next)
        }
    }
    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.xvoxDataStore.edit { it[Keys.remindersEnabled] = enabled }
    }
    suspend fun setReminderFired() {
        context.xvoxDataStore.edit { it[Keys.remindersLastAt] = System.currentTimeMillis() }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.xvoxDataStore.edit { prefs ->
            val current = decodeRecentSearches(prefs[Keys.recentSearches].orEmpty())
            val updated = buildList {
                add(clean)
                addAll(current.filterNot { it.equals(clean, ignoreCase = true) })
            }.take(10)
            prefs[Keys.recentSearches] = updated.joinToString("\n")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.xvoxDataStore.edit { prefs ->
            val updated = decodeRecentSearches(prefs[Keys.recentSearches].orEmpty()).filterNot { it == query }
            if (updated.isEmpty()) prefs.remove(Keys.recentSearches) else prefs[Keys.recentSearches] = updated.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.xvoxDataStore.edit { it.remove(Keys.recentSearches) }
    }

    private fun decodeRecentSearches(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun decodeBands(raw: String): List<Int> {
        if (raw.isBlank()) return listOf(0, 0, 0, 0, 0)
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.ifEmpty { listOf(0, 0, 0, 0, 0) }
    }

    suspend fun setLastPlayedSongId(songId: Long?) {
        context.xvoxDataStore.edit { prefs ->
            if (songId == null) {
                prefs.remove(Keys.lastPlayedSongId)
            } else {
                prefs[Keys.lastPlayedSongId] = songId
            }
        }
    }

    suspend fun completeSetup(username: String, selectedPfp: String, customPfpUri: String?) {
        val persistedPfp = persistProfileImage(customPfpUri)
        context.xvoxDataStore.edit { prefs ->
            prefs[Keys.username] = username.trim()
            prefs[Keys.selectedPfp] = selectedPfp
            if (persistedPfp != null) {
                prefs[Keys.customPfpUri] = persistedPfp
            } else {
                prefs.remove(Keys.customPfpUri)
            }
            prefs[Keys.setupCompleted] = true
        }
        cleanupProfileImages(persistedPfp)
    }

    suspend fun saveProfile(username: String, selectedPfp: String, customPfpUri: String?) {
        val cleanName = username.trim()
        if (cleanName.isEmpty()) return
        val persistedPfp = persistProfileImage(customPfpUri)
        context.xvoxDataStore.edit { prefs ->
            prefs[Keys.username] = cleanName
            prefs[Keys.selectedPfp] = selectedPfp
            if (persistedPfp != null) {
                prefs[Keys.customPfpUri] = persistedPfp
            } else {
                prefs.remove(Keys.customPfpUri)
            }
        }
        cleanupProfileImages(persistedPfp)
    }

    suspend fun recordRecentSong(songId: Long, source: String? = null) {
        context.xvoxDataStore.edit { prefs ->
            val current = decodeRecentIds(prefs[Keys.recentSongIds].orEmpty())
            val capacity = XvoxRecentHistoryCapacity.normalize(prefs[Keys.recentHistoryCapacity] ?: 20)
            val updated = XvoxRecentHistoryCapacity.apply(
                buildList {
                    add(songId)
                    addAll(current.filterNot { it == songId })
                },
                capacity
            )
            prefs[Keys.recentSongIds] = updated.joinToString(",")
            // Remember the origin alongside the id, and drop entries that fell off the list.
            val sources = decodeRecentSources(prefs[Keys.recentSongSources].orEmpty()).toMutableMap()
            if (!source.isNullOrBlank()) sources[songId] = source.take(48)
            sources.keys.retainAll(updated.toSet())
            prefs[Keys.recentSongSources] = encodeRecentSources(sources)
        }
    }

    /** Changes capacity atomically and immediately trims existing ids and their source metadata. */
    suspend fun setRecentHistoryCapacity(value: Int) {
        context.xvoxDataStore.edit { prefs ->
            val capacity = XvoxRecentHistoryCapacity.normalize(value)
            prefs[Keys.recentHistoryCapacity] = capacity
            val retained = XvoxRecentHistoryCapacity.apply(
                decodeRecentIds(prefs[Keys.recentSongIds].orEmpty()),
                capacity
            )
            if (retained.isEmpty()) prefs.remove(Keys.recentSongIds)
            else prefs[Keys.recentSongIds] = retained.joinToString(",")
            val sources = decodeRecentSources(prefs[Keys.recentSongSources].orEmpty()).toMutableMap()
            sources.keys.retainAll(retained.toSet())
            if (sources.isEmpty()) prefs.remove(Keys.recentSongSources)
            else prefs[Keys.recentSongSources] = encodeRecentSources(sources)
        }
    }

    suspend fun removeRecentSong(songId: Long) {
        context.xvoxDataStore.edit { prefs ->
            val updated = decodeRecentIds(prefs[Keys.recentSongIds].orEmpty()).filterNot { it == songId }
            if (updated.isEmpty()) {
                prefs.remove(Keys.recentSongIds)
            } else {
                prefs[Keys.recentSongIds] = updated.joinToString(",")
            }
            val sources = decodeRecentSources(prefs[Keys.recentSongSources].orEmpty()).toMutableMap()
            sources.remove(songId)
            if (sources.isEmpty()) prefs.remove(Keys.recentSongSources)
            else prefs[Keys.recentSongSources] = encodeRecentSources(sources)
        }
    }

    fun lyricsUri(songId: Long): Flow<String?> = context.xvoxDataStore.data.map { prefs ->
        decodeLyricsUris(prefs[Keys.lyricsUris].orEmpty())[songId]
    }.distinctUntilChanged()

    suspend fun setLyricsUri(songId: Long, uri: String?) {
        context.xvoxDataStore.edit { prefs ->
            val map = decodeLyricsUris(prefs[Keys.lyricsUris].orEmpty()).toMutableMap()
            if (uri == null) {
                map.remove(songId)
            } else {
                map[songId] = uri
            }
            prefs[Keys.lyricsUris] = map.entries.joinToString("\n") { "${it.key}\t${it.value}" }
        }
    }

    private fun decodeRecentSources(raw: String): Map<Long, String> {
        if (raw.isBlank()) return emptyMap()
        return buildMap {
            raw.lineSequence().forEach { line ->
                val separator = line.indexOf('\t')
                if (separator <= 0 || separator >= line.lastIndex) return@forEach
                val id = line.substring(0, separator).toLongOrNull() ?: return@forEach
                put(id, line.substring(separator + 1))
            }
        }
    }

    private fun encodeRecentSources(sources: Map<Long, String>): String =
        sources.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    private fun decodeRecentIds(raw: String): List<Long> =
        raw.split(",").mapNotNull { it.trim().toLongOrNull() }.distinct()

    private suspend fun persistProfileImage(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return@withContext value
            val profileDirectory = File(context.filesDir, "profile")
            val existing = if (uri.scheme == "file") uri.path?.let(::File) else null

            if (existing != null && existing.exists() && runCatching {
                existing.parentFile?.canonicalPath == profileDirectory.canonicalPath
            }.getOrDefault(false)) {
                return@withContext value
            }

            runCatching {
                profileDirectory.mkdirs()
                val target = File(profileDirectory, "pfp_${System.nanoTime()}.img")
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                    true
                } ?: false

                if (!copied) {
                    target.delete()
                    value
                } else {
                    Uri.fromFile(target).toString()
                }
            }.getOrDefault(value)
        }
    }

    /**
     * Only orphans are reclaimed.
     *
     * The old behaviour deleted every profile image except the selected one, which is exactly why
     * a second custom picture could never be kept. Files that are still listed in the gallery are
     * now preserved; the user removes them with the delete badge instead.
     */
    private suspend fun cleanupProfileImages(retainedUri: String?) {
        val kept = context.xvoxDataStore.data.map { decodeUriList(it[Keys.customPfpUris].orEmpty()) }.first()
        withContext(Dispatchers.IO) {
            val protectedPaths = (kept + listOfNotNull(retainedUri)).mapNotNull {
                runCatching { Uri.parse(it) }.getOrNull()?.takeIf { uri -> uri.scheme == "file" }?.path
            }.toSet()
            if (protectedPaths.isEmpty()) return@withContext
            File(context.filesDir, "profile").listFiles()?.forEach { file ->
                if (file.path !in protectedPaths) file.delete()
            }
        }
    }

    /** Copies a picked image into app storage and stacks it in the profile gallery. */
    suspend fun addCustomPfp(source: String): String? {
        val persisted = persistProfileImage(source) ?: return null
        context.xvoxDataStore.edit { prefs ->
            val current = decodeUriList(prefs[Keys.customPfpUris].orEmpty())
            prefs[Keys.customPfpUris] = encodeUriList(listOf(persisted) + current.filterNot { it == persisted })
        }
        return persisted
    }

    /** Removes a stacked profile picture and its file; falls back to the default if it was in use. */
    suspend fun removeCustomPfp(uri: String) {
        context.xvoxDataStore.edit { prefs ->
            val remaining = decodeUriList(prefs[Keys.customPfpUris].orEmpty()).filterNot { it == uri }
            if (remaining.isEmpty()) prefs.remove(Keys.customPfpUris) else prefs[Keys.customPfpUris] = encodeUriList(remaining)
            if (prefs[Keys.customPfpUri] == uri) {
                prefs.remove(Keys.customPfpUri)
                if (prefs[Keys.selectedPfp] == "CUSTOM") prefs[Keys.selectedPfp] = "DEFAULT"
            }
        }
        deleteAppFile(uri)
    }

    /** Copies a picked image into app storage and stacks it in the playlist-cover gallery. */
    suspend fun addCustomCover(source: String): String? {
        val persisted = persistGalleryImage(source, "cover_gallery") ?: return null
        context.xvoxDataStore.edit { prefs ->
            val current = decodeUriList(prefs[Keys.customCoverUris].orEmpty())
            prefs[Keys.customCoverUris] = encodeUriList(listOf(persisted) + current.filterNot { it == persisted })
        }
        return persisted
    }

    suspend fun persistArtistImage(source: String): String? = persistGalleryImage(source, "artist_images")

    suspend fun setArtistImage(artist: String, uri: String?) {
        context.xvoxDataStore.edit { prefs ->
            val raw = prefs[Keys.customArtistImages].orEmpty()
            val map = if (raw.isBlank()) mutableMapOf()
            else raw.split(";").mapNotNull { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap().toMutableMap()
            if (uri != null) {
                map[artist] = uri
            } else {
                map.remove(artist)
            }
            prefs[Keys.customArtistImages] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    suspend fun renameArtist(oldName: String, newName: String, merge: Boolean) {
        context.xvoxDataStore.edit { prefs ->
            val raw = prefs[Keys.artistRenames].orEmpty()
            val map = if (raw.isBlank()) mutableMapOf()
            else raw.split(";").mapNotNull { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap().toMutableMap()

            map[oldName] = newName
            map.entries.forEach { (k, v) ->
                if (v.equals(oldName, ignoreCase = true)) {
                    map[k] = newName
                }
            }
            prefs[Keys.artistRenames] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    suspend fun unmergeArtist(artistName: String) {
        context.xvoxDataStore.edit { prefs ->
            val raw = prefs[Keys.artistRenames].orEmpty()
            if (raw.isBlank()) return@edit
            val map = raw.split(";").mapNotNull { entry ->
                val parts = entry.split("=", limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap().toMutableMap()

            val keysToRemove = map.filter { (k, v) ->
                k.equals(artistName, ignoreCase = true) || v.equals(artistName, ignoreCase = true)
            }.keys

            keysToRemove.forEach { map.remove(it) }

            if (map.isEmpty()) {
                prefs.remove(Keys.artistRenames)
            } else {
                prefs[Keys.artistRenames] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
            }
        }
    }

    suspend fun revertArtist(artistName: String) {
        context.xvoxDataStore.edit { prefs ->
            // 1. Remove from artistRenames
            val rawRenames = prefs[Keys.artistRenames].orEmpty()
            if (rawRenames.isNotBlank()) {
                val map = rawRenames.split(";").mapNotNull { entry ->
                    val parts = entry.split("=", limit = 2)
                    if (parts.size == 2) parts[0] to parts[1] else null
                }.toMap().toMutableMap()
                val keysToRemove = map.filter { (k, v) ->
                    k.equals(artistName, ignoreCase = true) || v.equals(artistName, ignoreCase = true)
                }.keys
                keysToRemove.forEach { map.remove(it) }
                if (map.isEmpty()) prefs.remove(Keys.artistRenames)
                else prefs[Keys.artistRenames] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
            }

            // 2. Remove from customArtistImages
            val rawImages = prefs[Keys.customArtistImages].orEmpty()
            if (rawImages.isNotBlank()) {
                val imgMap = rawImages.split(";").mapNotNull { entry ->
                    val parts = entry.split("=", limit = 2)
                    if (parts.size == 2) parts[0] to parts[1] else null
                }.toMap().toMutableMap()
                imgMap.remove(artistName)
                if (imgMap.isEmpty()) prefs.remove(Keys.customArtistImages)
                else prefs[Keys.customArtistImages] = imgMap.entries.joinToString(";") { "${it.key}=${it.value}" }
            }
        }
    }

    suspend fun addHiddenSearchArtist(artist: String) {
        context.xvoxDataStore.edit { prefs ->
            val set = prefs[Keys.hiddenSearchArtists].orEmpty().split(",").filter { it.isNotBlank() }.toMutableSet()
            set.add(artist)
            prefs[Keys.hiddenSearchArtists] = set.joinToString(",")
        }
    }

    suspend fun addHiddenSearchPlaylist(playlistId: String) {
        context.xvoxDataStore.edit { prefs ->
            val set = prefs[Keys.hiddenSearchPlaylists].orEmpty().split(",").filter { it.isNotBlank() }.toMutableSet()
            set.add(playlistId)
            prefs[Keys.hiddenSearchPlaylists] = set.joinToString(",")
        }
    }

    suspend fun addHiddenArtist(artist: String) {
        context.xvoxDataStore.edit { prefs ->
            val set = prefs[Keys.hiddenArtists].orEmpty().split(",").filter { it.isNotBlank() }.toMutableSet()
            set.add(artist)
            prefs[Keys.hiddenArtists] = set.joinToString(",")
        }
    }

    suspend fun removeHiddenArtist(artist: String) {
        context.xvoxDataStore.edit { prefs ->
            val set = prefs[Keys.hiddenArtists].orEmpty().split(",").filter { it.isNotBlank() }.toMutableSet()
            set.remove(artist)
            prefs[Keys.hiddenArtists] = set.joinToString(",")
        }
    }

    suspend fun removeCustomCover(uri: String) {
        context.xvoxDataStore.edit { prefs ->
            val remaining = decodeUriList(prefs[Keys.customCoverUris].orEmpty()).filterNot { it == uri }
            if (remaining.isEmpty()) prefs.remove(Keys.customCoverUris) else prefs[Keys.customCoverUris] = encodeUriList(remaining)
        }
        deleteAppFile(uri)
    }

    private suspend fun deleteAppFile(uri: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(uri)
                if (parsed.scheme == "file") parsed.path?.let { File(it).delete() }
            }
        }
    }

    private suspend fun persistGalleryImage(value: String, folder: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(value)
            val directory = File(context.filesDir, folder).apply { mkdirs() }
            val existing = if (uri.scheme == "file") uri.path?.let(::File) else null
            if (existing != null && existing.exists() &&
                runCatching { existing.parentFile?.canonicalPath == directory.canonicalPath }.getOrDefault(false)
            ) return@runCatching value
            val target = File(directory, "img_${System.nanoTime()}.img")
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied) { target.delete(); null } else Uri.fromFile(target).toString()
        }.getOrNull()
    }

    private fun decodeUriList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    private fun encodeUriList(values: List<String>): String = values.distinct().take(24).joinToString("\n")

    private fun decodeLyricsUris(raw: String): Map<Long, String> {
        if (raw.isBlank()) return emptyMap()
        return buildMap {
            raw.lineSequence().forEach { line ->
                val separator = line.indexOf('\t')
                if (separator <= 0 || separator >= line.lastIndex) return@forEach
                val id = line.substring(0, separator).toLongOrNull() ?: return@forEach
                val uri = line.substring(separator + 1)
                if (uri.isNotBlank()) {
                    put(id, uri)
                }
            }
        }
    }
}
