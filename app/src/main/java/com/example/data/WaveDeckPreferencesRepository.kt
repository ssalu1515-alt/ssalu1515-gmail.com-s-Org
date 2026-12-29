package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.PickedMediaEntry
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.BroadcastServerType
import com.example.audio.VideoLiteStore
import com.example.model.CustomCloudApp
import com.example.model.CustomEqPreset
import com.example.model.CustomEqPresetOps
import com.example.model.EqBands
import com.example.model.EqPreset
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.PersonalStationConfig
import com.example.model.RadioStation
import com.example.model.RepeatModeOption
import com.example.model.SpeakerProfile
import com.example.model.UserAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Context.waveDeckDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "wavedeck_prefs"
)

data class PersistedSettings(
  val frequencyMhz: Double = 98.1,
  val region: FmRegion = FmRegion.EUROPE_GLOBAL,
  val presets: List<FmPresetSlot> = defaultPresets(),
  val eqEnabled: Boolean = true,
  val eqPreset: EqPreset = EqPreset.CAR_CLEAN,
  val eqBandLevelsMb: List<Int> = emptyList(),
  val bassBoostStrength: Int = 200,
  val loudnessGainMb: Int = 0,
  val antiWhineEnabled: Boolean = true,
  val speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
  val virtualizerStrength: Int = 0,
  val spatial8dEnabled: Boolean = false,
  val spatial8dPeriodSec: Int = 10,
  val spatial8dDepthPct: Int = 80,
  val warmthBoostPct: Int = 0,
  val clarityBoostPct: Int = 0,
  val bassGuardEnabled: Boolean = true,
  val lowLatencyMode: Boolean = true,
  val darkTheme: Boolean = true,
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val language: AppLanguage = AppLanguage.EN,
  val keepScreenAwake: Boolean = true,
  val updateFeedUrl: String = "",
  val shuffleEnabled: Boolean = false,
  val repeatMode: RepeatModeOption = RepeatModeOption.ALL,
  val playbackSpeed: Float = 1.0f,
  val favoriteTrackIds: Set<String> = emptySet(),
  val lowBandwidthRadio: Boolean = false,
  val reducedMotion: Boolean = false,
  val lowPerformanceMode: Boolean = false,
  val textScale: Float = 1.0f,
  val onboardingCompleted: Boolean = true,
  val favoriteRadioStations: List<RadioStation> = emptyList(),
  val recentRadioStations: List<RadioStation> = emptyList(),
  val brokenStationIds: Set<String> = emptySet(),
  val personalStation: PersonalStationConfig = PersonalStationConfig(),
  val linkedFolderUris: Set<String> = emptySet(),
  val pickedMediaEntries: List<PickedMediaEntry> = emptyList(),
  val userAccount: UserAccount = UserAccount(),
  val cloudBackgroundPlayEnabled: Boolean = true,
  val cloudAutoPipEnabled: Boolean = false,
  val customCloudApps: List<CustomCloudApp> = emptyList(),
  val customEqPresets: List<CustomEqPreset> = emptyList(),
  val activeCustomEqPresetId: String? = null,
)


fun defaultPresets(): List<FmPresetSlot> = listOf(
  FmPresetSlot(0, 88.3, "CH 1"),
  FmPresetSlot(1, 91.5, "CH 2"),
  FmPresetSlot(2, 95.7, "CH 3"),
  FmPresetSlot(3, 98.1, "CH 4"),
  FmPresetSlot(4, 101.9, "CH 5"),
  FmPresetSlot(5, 106.5, "CH 6"),
)

class WaveDeckPreferencesRepository(private val context: Context) {

  private object Keys {
    val FREQUENCY_MHZ = doublePreferencesKey("frequency_mhz")
    val REGION = stringPreferencesKey("fm_region")
    val PRESETS = stringPreferencesKey("fm_presets")
    val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
    val EQ_PRESET = stringPreferencesKey("eq_preset")
    val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
    val BASS_BOOST = intPreferencesKey("bass_boost")
    val LOUDNESS_GAIN = intPreferencesKey("loudness_gain")
    val ANTI_WHINE = booleanPreferencesKey("anti_whine_enabled")
    val SPEAKER_PROFILE = stringPreferencesKey("speaker_profile")
    val VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
    val SPATIAL_8D_ENABLED = booleanPreferencesKey("spatial_8d_enabled")
    val SPATIAL_8D_PERIOD_SEC = intPreferencesKey("spatial_8d_period_sec")
    val SPATIAL_8D_DEPTH_PCT = intPreferencesKey("spatial_8d_depth_pct")
    val WARMTH_BOOST_PCT = intPreferencesKey("warmth_boost_pct")
    val CLARITY_BOOST_PCT = intPreferencesKey("clarity_boost_pct")
    val BASS_GUARD_ENABLED = booleanPreferencesKey("bass_guard_enabled")
    val LOW_LATENCY = booleanPreferencesKey("low_latency")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
    val UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
    val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
    val REPEAT_MODE = stringPreferencesKey("repeat_mode")
    val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    val FAVORITE_TRACK_IDS = stringPreferencesKey("favorite_track_ids")
    val LOW_BANDWIDTH_RADIO = booleanPreferencesKey("low_bandwidth_radio")
    val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    val LOW_PERF_MODE = booleanPreferencesKey("low_perf_mode")
    val TEXT_SCALE = floatPreferencesKey("text_scale")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val FAVORITE_RADIOS = stringPreferencesKey("favorite_radio_stations")
    val RECENT_RADIOS = stringPreferencesKey("recent_radio_stations")
    val BROKEN_STATION_IDS = stringPreferencesKey("broken_station_ids")
    val PERSONAL_STATION = stringPreferencesKey("personal_station_config")
    val LINKED_FOLDER_URIS = stringPreferencesKey("linked_folder_uris")
    val PICKED_MEDIA_ENTRIES = stringPreferencesKey("picked_media_entries")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
    val USER_IS_AUTHENTICATED = booleanPreferencesKey("user_is_authenticated")
    val USER_SIGNED_IN_AT = longPreferencesKey("user_signed_in_at")
    val USER_AUTH_PROVIDER = stringPreferencesKey("user_auth_provider")
    val CLOUD_BACKGROUND_PLAY = booleanPreferencesKey("cloud_background_play")
    val CLOUD_AUTO_PIP = booleanPreferencesKey("cloud_auto_pip")
    val CUSTOM_CLOUD_APPS = stringPreferencesKey("custom_cloud_apps")
    val CUSTOM_EQ_PRESETS = stringPreferencesKey("custom_eq_presets")
    val ACTIVE_CUSTOM_EQ_PRESET_ID = stringPreferencesKey("active_custom_eq_preset_id")
  }

  val settingsFlow: Flow<PersistedSettings> = context.waveDeckDataStore.data.map { prefs ->
    val region = prefs[Keys.REGION]?.let { name ->
      FmRegion.entries.firstOrNull { it.name == name }
    } ?: FmRegion.EUROPE_GLOBAL

    val eqPreset = prefs[Keys.EQ_PRESET]?.let { name ->
      EqPreset.entries.firstOrNull { it.name == name }
    } ?: EqPreset.CAR_CLEAN

    val speakerProfile = prefs[Keys.SPEAKER_PROFILE]?.let { name ->
      SpeakerProfile.entries.firstOrNull { it.name == name }
    } ?: SpeakerProfile.BALANCED

    val repeatMode = prefs[Keys.REPEAT_MODE]?.let { name ->
      RepeatModeOption.entries.firstOrNull { it.name == name }
    } ?: RepeatModeOption.ALL

    val darkTheme = prefs[Keys.DARK_THEME] ?: true
    val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
      AppThemeMode.entries.firstOrNull { it.name == name }
    } ?: if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT

    val language = prefs[Keys.APP_LANGUAGE]?.let { code ->
      AppLanguage.entries.firstOrNull { it.code == code || it.name == code }
    } ?: AppLanguage.EN

    val presets = parsePresets(prefs[Keys.PRESETS]) ?: defaultPresets()
    val storedLevels = prefs[Keys.EQ_BAND_LEVELS]
      ?.split(",")
      ?.mapNotNull { it.trim().toIntOrNull() }
      ?: emptyList()
    // Levels saved before the 6-band equalizer: a built-in preset is simply computed again, the
    // user's own curve is converted.
    val bandLevels = if (storedLevels.size != EqBands.FREQS_HZ.size && eqPreset != EqPreset.CUSTOM) {
      emptyList()
    } else {
      EqBands.migrate(storedLevels)
    }
    val favorites = prefs[Keys.FAVORITE_TRACK_IDS]
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?.toSet()
      ?: emptySet()
    val brokenIds = prefs[Keys.BROKEN_STATION_IDS]
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?.toSet()
      ?: emptySet()

    val userAccount = UserAccount(
      email = prefs[Keys.USER_EMAIL] ?: "",
      displayName = prefs[Keys.USER_DISPLAY_NAME] ?: "",
      isAuthenticated = prefs[Keys.USER_IS_AUTHENTICATED] ?: false,
      signedInAtMs = prefs[Keys.USER_SIGNED_IN_AT] ?: 0L,
      authProvider = prefs[Keys.USER_AUTH_PROVIDER] ?: "email",
    )

    PersistedSettings(
      frequencyMhz = prefs[Keys.FREQUENCY_MHZ] ?: 98.1,
      region = region,
      presets = presets,
      eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
      eqPreset = eqPreset,
      eqBandLevelsMb = bandLevels,
      bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 200,
      loudnessGainMb = prefs[Keys.LOUDNESS_GAIN] ?: 0,
      antiWhineEnabled = prefs[Keys.ANTI_WHINE] ?: true,
      speakerProfile = speakerProfile,
      virtualizerStrength = (prefs[Keys.VIRTUALIZER_STRENGTH] ?: 0).coerceIn(0, 1000),
      spatial8dEnabled = prefs[Keys.SPATIAL_8D_ENABLED] ?: false,
      spatial8dPeriodSec = (prefs[Keys.SPATIAL_8D_PERIOD_SEC] ?: 10).coerceIn(4, 20),
      spatial8dDepthPct = (prefs[Keys.SPATIAL_8D_DEPTH_PCT] ?: 80).coerceIn(20, 100),
      warmthBoostPct = (prefs[Keys.WARMTH_BOOST_PCT] ?: 0).coerceIn(0, 100),
      clarityBoostPct = (prefs[Keys.CLARITY_BOOST_PCT] ?: 0).coerceIn(0, 100),
      bassGuardEnabled = prefs[Keys.BASS_GUARD_ENABLED] ?: true,
      lowLatencyMode = prefs[Keys.LOW_LATENCY] ?: true,
      darkTheme = themeMode != AppThemeMode.LIGHT,
      themeMode = themeMode,
      language = language,
      keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
      updateFeedUrl = prefs[Keys.UPDATE_FEED_URL] ?: "",
      shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
      repeatMode = repeatMode,
      playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.75f, 1.5f),
      favoriteTrackIds = favorites,
      lowBandwidthRadio = prefs[Keys.LOW_BANDWIDTH_RADIO] ?: false,
      reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
      lowPerformanceMode = prefs[Keys.LOW_PERF_MODE] ?: false,
      textScale = (prefs[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.9f, 1.3f),
      onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: true,
      favoriteRadioStations = parseRadioStations(prefs[Keys.FAVORITE_RADIOS]),
      recentRadioStations = parseRadioStations(prefs[Keys.RECENT_RADIOS]),
      brokenStationIds = brokenIds,
      personalStation = parsePersonalStation(prefs[Keys.PERSONAL_STATION]),
      linkedFolderUris = parseStringSet(prefs[Keys.LINKED_FOLDER_URIS]),
      pickedMediaEntries = parsePickedMediaEntries(prefs[Keys.PICKED_MEDIA_ENTRIES]),
      userAccount = userAccount,
      cloudBackgroundPlayEnabled = prefs[Keys.CLOUD_BACKGROUND_PLAY] ?: true,
      cloudAutoPipEnabled = prefs[Keys.CLOUD_AUTO_PIP] ?: false,
      customCloudApps = parseCustomCloudApps(prefs[Keys.CUSTOM_CLOUD_APPS]),
      customEqPresets = parseCustomEqPresets(prefs[Keys.CUSTOM_EQ_PRESETS]),
      activeCustomEqPresetId = prefs[Keys.ACTIVE_CUSTOM_EQ_PRESET_ID],
    )
  }

  suspend fun saveFrequency(freqMhz: Double) {
    context.waveDeckDataStore.edit { it[Keys.FREQUENCY_MHZ] = freqMhz }
  }

  suspend fun saveRegion(region: FmRegion) {
    context.waveDeckDataStore.edit { it[Keys.REGION] = region.name }
  }

  suspend fun savePresets(presets: List<FmPresetSlot>) {
    val serialized = presets.joinToString(";") { slot ->
      val freq = String.format(Locale.US, "%.1f", slot.frequencyMhz)
      "${slot.slotIndex}|$freq|${slot.stationLabel.replace("|", "").replace(";", "")}"
    }
    context.waveDeckDataStore.edit { it[Keys.PRESETS] = serialized }
  }

  suspend fun saveEqEnabled(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
  }

  suspend fun saveEqConfig(preset: EqPreset, bandLevelsMb: List<Int>) {
    context.waveDeckDataStore.edit {
      it[Keys.EQ_PRESET] = preset.name
      it[Keys.EQ_BAND_LEVELS] = bandLevelsMb.joinToString(",")
    }
  }

  suspend fun saveSpatial8d(enabled: Boolean, periodSec: Int, depthPct: Int) {
    context.waveDeckDataStore.edit {
      it[Keys.SPATIAL_8D_ENABLED] = enabled
      it[Keys.SPATIAL_8D_PERIOD_SEC] = periodSec.coerceIn(4, 20)
      it[Keys.SPATIAL_8D_DEPTH_PCT] = depthPct.coerceIn(20, 100)
    }
  }

  suspend fun saveBassBoost(strength: Int) {
    context.waveDeckDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
  }

  suspend fun saveLoudnessGain(gainMb: Int) {
    context.waveDeckDataStore.edit { it[Keys.LOUDNESS_GAIN] = gainMb.coerceIn(0, 1000) }
  }

  suspend fun saveAntiWhineEnabled(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.ANTI_WHINE] = enabled }
  }

  suspend fun saveSpeakerProfile(profile: SpeakerProfile) {
    context.waveDeckDataStore.edit { it[Keys.SPEAKER_PROFILE] = profile.name }
  }

  suspend fun saveVirtualizerStrength(strength: Int) {
    context.waveDeckDataStore.edit { it[Keys.VIRTUALIZER_STRENGTH] = strength.coerceIn(0, 1000) }
  }

  suspend fun saveWarmthBoostPct(pct: Int) {
    context.waveDeckDataStore.edit { it[Keys.WARMTH_BOOST_PCT] = pct.coerceIn(0, 100) }
  }

  suspend fun saveClarityBoostPct(pct: Int) {
    context.waveDeckDataStore.edit { it[Keys.CLARITY_BOOST_PCT] = pct.coerceIn(0, 100) }
  }

  suspend fun saveBassGuardEnabled(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.BASS_GUARD_ENABLED] = enabled }
  }

  suspend fun saveLowLatencyMode(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.LOW_LATENCY] = enabled }
  }

  suspend fun saveDarkTheme(dark: Boolean) {
    context.waveDeckDataStore.edit {
      it[Keys.DARK_THEME] = dark
      it[Keys.THEME_MODE] = if (dark) AppThemeMode.DARK.name else AppThemeMode.LIGHT.name
    }
  }

  suspend fun saveThemeMode(mode: AppThemeMode) {
    context.waveDeckDataStore.edit {
      it[Keys.THEME_MODE] = mode.name
      it[Keys.DARK_THEME] = mode != AppThemeMode.LIGHT
    }
  }

  suspend fun saveLanguage(language: AppLanguage) {
    context.waveDeckDataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
  }

  suspend fun saveKeepScreenAwake(keepAwake: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = keepAwake }
  }

  suspend fun saveUpdateFeedUrl(url: String) {
    context.waveDeckDataStore.edit { it[Keys.UPDATE_FEED_URL] = url.trim() }
  }

  suspend fun saveShuffleEnabled(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
  }

  suspend fun saveRepeatMode(mode: RepeatModeOption) {
    context.waveDeckDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
  }

  suspend fun savePlaybackSpeed(speed: Float) {
    context.waveDeckDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.75f, 1.5f) }
  }

  suspend fun saveFavoriteTrackIds(ids: Set<String>) {
    context.waveDeckDataStore.edit {
      it[Keys.FAVORITE_TRACK_IDS] = ids.joinToString(",")
    }
  }

  suspend fun saveLowBandwidthRadio(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.LOW_BANDWIDTH_RADIO] = enabled }
  }

  suspend fun saveReducedMotion(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
  }

  suspend fun saveLowPerformanceMode(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.LOW_PERF_MODE] = enabled }
  }

  suspend fun saveTextScale(scale: Float) {
    context.waveDeckDataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.9f, 1.3f) }
  }

  suspend fun saveOnboardingCompleted(completed: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun saveFavoriteRadioStations(stations: List<RadioStation>) {
    context.waveDeckDataStore.edit {
      it[Keys.FAVORITE_RADIOS] = serializeRadioStations(stations)
    }
  }

  suspend fun saveRecentRadioStations(stations: List<RadioStation>) {
    context.waveDeckDataStore.edit {
      it[Keys.RECENT_RADIOS] = serializeRadioStations(stations.take(20))
    }
  }

  suspend fun saveBrokenStationIds(ids: Set<String>) {
    context.waveDeckDataStore.edit {
      it[Keys.BROKEN_STATION_IDS] = ids.joinToString(",")
    }
  }

  suspend fun savePersonalStation(config: PersonalStationConfig) {
    context.waveDeckDataStore.edit {
      it[Keys.PERSONAL_STATION] = serializePersonalStation(config)
    }
  }

  suspend fun saveLinkedFolderUris(uris: Set<String>) {
    context.waveDeckDataStore.edit {
      it[Keys.LINKED_FOLDER_URIS] = JSONArray(uris.toList()).toString()
    }
  }

  suspend fun savePickedMediaEntries(entries: List<PickedMediaEntry>) {
    val arr = JSONArray()
    entries.forEach { entry ->
      arr.put(
        JSONObject().apply {
          put("uri", entry.uriString)
          put("video", entry.isVideo)
          put("title", entry.title)
          put("ts", entry.addedAtMs)
        },
      )
    }
    context.waveDeckDataStore.edit {
      it[Keys.PICKED_MEDIA_ENTRIES] = arr.toString()
    }
  }

  suspend fun saveUserAccount(account: UserAccount) {
    context.waveDeckDataStore.edit {
      it[Keys.USER_EMAIL] = account.email
      it[Keys.USER_DISPLAY_NAME] = account.displayName
      it[Keys.USER_IS_AUTHENTICATED] = account.isAuthenticated
      it[Keys.USER_SIGNED_IN_AT] = account.signedInAtMs
      it[Keys.USER_AUTH_PROVIDER] = account.authProvider
    }
  }

  suspend fun saveCloudBackgroundPlay(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.CLOUD_BACKGROUND_PLAY] = enabled }
  }

  suspend fun saveCloudAutoPip(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.CLOUD_AUTO_PIP] = enabled }
  }

  suspend fun saveCustomCloudApps(apps: List<CustomCloudApp>) {
    val arr = JSONArray()
    apps.forEach { app ->
      arr.put(
        JSONObject().apply {
          put("id", app.id)
          put("name", app.name)
          put("url", app.url)
          put("cat", app.category)
          put("desktop", app.defaultDesktopMode)
        },
      )
    }
    context.waveDeckDataStore.edit {
      it[Keys.CUSTOM_CLOUD_APPS] = arr.toString()
    }
  }

  suspend fun clearAllUserData() {
    context.waveDeckDataStore.edit { it.clear() }
    SecureCredentialStore.clearAllSecrets(context)
    VideoLiteStore.clear(context)
  }

  private fun parsePresets(raw: String?): List<FmPresetSlot>? {
    if (raw.isNullOrBlank()) return null
    val parsed = raw.split(";").mapNotNull { entry ->
      val parts = entry.split("|")
      if (parts.size < 3) return@mapNotNull null
      val idx = parts[0].toIntOrNull() ?: return@mapNotNull null
      val freq = parts[1].toDoubleOrNull() ?: return@mapNotNull null
      val label = parts[2].ifBlank { "CH ${idx + 1}" }
      FmPresetSlot(idx, freq, label)
    }
    return if (parsed.size == 6) parsed else null
  }

  private fun serializeRadioStations(list: List<RadioStation>): String {
    val arr = JSONArray()
    list.forEach { st ->
      val obj = JSONObject().apply {
        put("uuid", st.stationUuid)
        put("name", st.name)
        put("country", st.country)
        put("cc", st.countryCode)
        put("lang", st.language)
        put("tags", st.tags)
        put("url", st.streamUrl)
        put("home", st.homepage)
        put("icon", st.faviconUrl)
        put("codec", st.codec)
        put("br", st.bitrateKbps)
        put("personal", st.isPersonalStation)
      }
      arr.put(obj)
    }
    return arr.toString()
  }

  private fun parseRadioStations(raw: String?): List<RadioStation> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val url = obj.optString("url", "")
        if (url.isBlank()) return@mapNotNull null
        RadioStation(
          stationUuid = obj.optString("uuid", ""),
          name = obj.optString("name", "Radio Station"),
          country = obj.optString("country", ""),
          countryCode = obj.optString("cc", ""),
          language = obj.optString("lang", ""),
          tags = obj.optString("tags", ""),
          streamUrl = url,
          homepage = obj.optString("home", ""),
          faviconUrl = obj.optString("icon", ""),
          codec = obj.optString("codec", "MP3"),
          bitrateKbps = obj.optInt("br", 128),
          isPersonalStation = obj.optBoolean("personal", false),
        )
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }

  private fun serializePersonalStation(cfg: PersonalStationConfig): String {
    return JSONObject().apply {
      put("name", cfg.stationName)
      put("genre", cfg.genre)
      put("tagline", cfg.tagline)
      put("public", cfg.isPublic)
      put("type", cfg.serverType.name)
      put("streamUrl", cfg.streamUrl)
      put("statusUrl", cfg.statusApiUrl)
      put("bitrate", cfg.bitrateKbps)
      put("tracks", JSONArray(cfg.scheduledTrackIds))
    }.toString()
  }

  private fun parsePersonalStation(raw: String?): PersonalStationConfig {
    if (raw.isNullOrBlank()) return PersonalStationConfig()
    return try {
      val obj = JSONObject(raw)
      val type = BroadcastServerType.entries.firstOrNull {
        it.name == obj.optString("type", "")
      } ?: BroadcastServerType.AZURACAST
      val tracksArr = obj.optJSONArray("tracks")
      val tracks = if (tracksArr != null) {
        (0 until tracksArr.length()).mapNotNull { tracksArr.optString(it).takeIf { id -> id.isNotBlank() } }
      } else {
        emptyList()
      }
      PersonalStationConfig(
        stationName = obj.optString("name", "My WaveDeck 24/7 FM"),
        genre = obj.optString("genre", "Car Mix & Talk"),
        tagline = obj.optString("tagline", "Independent 24/7 internet station"),
        isPublic = obj.optBoolean("public", false),
        serverType = type,
        streamUrl = obj.optString("streamUrl", ""),
        statusApiUrl = obj.optString("statusUrl", ""),
        bitrateKbps = obj.optInt("bitrate", 128),
        scheduledTrackIds = tracks,
      )
    } catch (_: Throwable) {
      PersonalStationConfig()
    }
  }

  private fun parseStringSet(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return emptySet()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        arr.optString(i).takeIf { it.isNotBlank() }
      }.toSet()
    } catch (_: Throwable) {
      emptySet()
    }
  }

  private fun parsePickedMediaEntries(raw: String?): List<PickedMediaEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val uri = obj.optString("uri", "")
        if (uri.isBlank()) return@mapNotNull null
        PickedMediaEntry(
          uriString = uri,
          isVideo = obj.optBoolean("video", false),
          title = obj.optString("title", ""),
          addedAtMs = obj.optLong("ts", 0L),
        )
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }

  private fun parseCustomCloudApps(raw: String?): List<CustomCloudApp> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = obj.optString("id", "")
        val name = obj.optString("name", "")
        val url = obj.optString("url", "")
        if (id.isBlank() || name.isBlank() || url.isBlank()) return@mapNotNull null
        CustomCloudApp(
          id = id,
          name = name,
          url = url,
          category = obj.optString("cat", "Added Cloud App"),
          defaultDesktopMode = obj.optBoolean("desktop", false),
        )
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }

  suspend fun saveCustomEqPresets(presets: List<CustomEqPreset>) {
    context.waveDeckDataStore.edit {
      it[Keys.CUSTOM_EQ_PRESETS] = serializeCustomEqPresets(presets)
    }
  }

  /**
   * Atomically inserts or replaces a custom preset (matched by id) against the stored list,
   * so rapid consecutive saves can never drop each other. Optionally marks it active.
   * Returns the stored list after the write.
   */
  suspend fun upsertCustomEqPreset(
    preset: CustomEqPreset,
    makeActive: Boolean = true,
  ): List<CustomEqPreset> {
    var result: List<CustomEqPreset> = emptyList()
    context.waveDeckDataStore.edit {
      val current = parseCustomEqPresets(it[Keys.CUSTOM_EQ_PRESETS])
      result = CustomEqPresetOps.upsert(current, preset)
      it[Keys.CUSTOM_EQ_PRESETS] = serializeCustomEqPresets(result)
      if (makeActive) {
        it[Keys.ACTIVE_CUSTOM_EQ_PRESET_ID] = preset.id
        it[Keys.EQ_PRESET] = EqPreset.CUSTOM.name
        it[Keys.EQ_BAND_LEVELS] = preset.bandLevelsMb.joinToString(",")
      }
    }
    return result
  }

  /** Atomically removes a custom preset and clears the active id if it pointed at it. */
  suspend fun deleteCustomEqPreset(id: String) {
    context.waveDeckDataStore.edit {
      val current = parseCustomEqPresets(it[Keys.CUSTOM_EQ_PRESETS])
      it[Keys.CUSTOM_EQ_PRESETS] = serializeCustomEqPresets(CustomEqPresetOps.remove(current, id))
      if (it[Keys.ACTIVE_CUSTOM_EQ_PRESET_ID] == id) {
        it.remove(Keys.ACTIVE_CUSTOM_EQ_PRESET_ID)
      }
    }
  }

  suspend fun saveActiveCustomEqPresetId(id: String?) {
    context.waveDeckDataStore.edit {
      if (id.isNullOrBlank()) {
        it.remove(Keys.ACTIVE_CUSTOM_EQ_PRESET_ID)
      } else {
        it[Keys.ACTIVE_CUSTOM_EQ_PRESET_ID] = id
      }
    }
  }

  /** The preset list in the same JSON format the app stores, for the cloud backup. */
  fun encodeCustomEqPresetsJson(presets: List<CustomEqPreset>): String = serializeCustomEqPresets(presets)

  /** Parses a cloud backup; malformed entries are skipped, never trusted. */
  fun decodeCustomEqPresetsJson(raw: String?): List<CustomEqPreset> = parseCustomEqPresets(raw)

  private fun serializeCustomEqPresets(presets: List<CustomEqPreset>): String {
    val arr = JSONArray()
    presets.forEach { p ->
      arr.put(
        JSONObject().apply {
          put("id", p.id)
          put("name", p.name)
          put("bands", JSONArray(p.bandLevelsMb))
          put("bass", p.bassBoost)
          put("warmth", p.warmthBoost)
          put("clarity", p.clarityBoost)
          put("virt", p.virtualizerStrength)
          put("loud", p.loudnessGainMb)
          put("profile", p.speakerProfile.name)
        },
      )
    }
    return arr.toString()
  }

  private fun parseCustomEqPresets(raw: String?): List<CustomEqPreset> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = obj.optString("id", "")
        val name = obj.optString("name", "")
        if (id.isBlank() || name.isBlank()) return@mapNotNull null
        val bandsArr = obj.optJSONArray("bands")
        val bands = if (bandsArr != null) {
          (0 until bandsArr.length()).map { bandsArr.optInt(it, 0) }
        } else {
          emptyList()
        }
        val profileName = obj.optString("profile", SpeakerProfile.BALANCED.name)
        val profile = SpeakerProfile.entries.firstOrNull { it.name == profileName } ?: SpeakerProfile.BALANCED
        CustomEqPreset(
          id = id,
          name = name,
          bandLevelsMb = EqBands.migrate(bands),
          bassBoost = obj.optInt("bass", 200),
          warmthBoost = obj.optInt("warmth", 0),
          clarityBoost = obj.optInt("clarity", 0),
          virtualizerStrength = obj.optInt("virt", 0),
          loudnessGainMb = obj.optInt("loud", 0),
          speakerProfile = profile,
        )
      }
    } catch (_: Throwable) {
      emptyList()
    }
  }
}
