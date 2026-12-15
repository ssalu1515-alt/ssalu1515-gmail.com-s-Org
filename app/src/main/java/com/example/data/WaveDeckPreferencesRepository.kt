package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.PickedMediaEntry
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.BroadcastServerType
import com.example.model.EqPreset
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.PersonalStationConfig
import com.example.model.RadioStation
import com.example.model.RepeatModeOption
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
  }

  val settingsFlow: Flow<PersistedSettings> = context.waveDeckDataStore.data.map { prefs ->
    val region = prefs[Keys.REGION]?.let { name ->
      FmRegion.entries.firstOrNull { it.name == name }
    } ?: FmRegion.EUROPE_GLOBAL

    val eqPreset = prefs[Keys.EQ_PRESET]?.let { name ->
      EqPreset.entries.firstOrNull { it.name == name }
    } ?: EqPreset.CAR_CLEAN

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
    val bandLevels = prefs[Keys.EQ_BAND_LEVELS]
      ?.split(",")
      ?.mapNotNull { it.trim().toIntOrNull() }
      ?: emptyList()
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

  suspend fun saveBassBoost(strength: Int) {
    context.waveDeckDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
  }

  suspend fun saveLoudnessGain(gainMb: Int) {
    context.waveDeckDataStore.edit { it[Keys.LOUDNESS_GAIN] = gainMb.coerceIn(0, 1000) }
  }

  suspend fun saveAntiWhineEnabled(enabled: Boolean) {
    context.waveDeckDataStore.edit { it[Keys.ANTI_WHINE] = enabled }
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

  suspend fun clearAllUserData() {
    context.waveDeckDataStore.edit { it.clear() }
    SecureCredentialStore.clearAllSecrets(context)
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
}
