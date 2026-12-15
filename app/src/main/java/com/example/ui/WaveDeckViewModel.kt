package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.BuildConfig
import com.example.R
import com.example.audio.DeviceMediaScanner
import com.example.audio.EqualizerEngine
import com.example.audio.HardwareDiagnosticsHelper
import com.example.audio.PickedMediaEntry
import com.example.audio.PlaybackSnapshot
import com.example.audio.WaveDeckPlayerController
import com.example.data.AppUpdateChecker
import com.example.data.PersistedSettings
import com.example.data.PersonalBroadcastRepository
import com.example.data.RadioBrowserRepository
import com.example.data.RadioDirectoryResult
import com.example.data.SecureCredentialStore
import com.example.data.UpdateCheckResult
import com.example.data.WaveDeckPreferencesRepository
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.DeviceCompatibilityReport
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.HardwareDiagnostics
import com.example.model.MediaFilter
import com.example.model.MediaTrackItem
import com.example.model.PersonalStationConfig
import com.example.model.PersonalStationLiveStatus
import com.example.model.RadioCategory
import com.example.model.RadioStation
import com.example.model.RepeatModeOption
import com.example.model.VehicleStereoType
import com.example.model.VideoFilter
import com.example.model.VideoResizeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

data class WaveDeckUiState(
  val settings: PersistedSettings = PersistedSettings(),
  val diagnostics: HardwareDiagnostics = HardwareDiagnostics(
    hasInternalFmTransmitter = false,
    activeOutputLabel = "Phone Speaker",
    outputRouteType = "Speaker",
    audioSampleRateHz = 48000,
    bufferFrames = 256,
    lowLatencySupported = false,
  ),
  val compatibilityReport: DeviceCompatibilityReport? = null,
  val playback: PlaybackSnapshot = PlaybackSnapshot(),
  val tracks: List<MediaTrackItem> = emptyList(),
  val activeTrackId: String? = null,
  val lastAudioTrackId: String? = null,
  val lastVideoTrackId: String? = null,
  val mediaFilter: MediaFilter = MediaFilter.ALL,
  val mediaSearchQuery: String = "",
  val videoFilter: VideoFilter = VideoFilter.ALL,
  val videoSearchQuery: String = "",
  val videoResizeMode: VideoResizeOption = VideoResizeOption.FIT,
  val radioDirectoryResult: RadioDirectoryResult = RadioDirectoryResult.Loading,
  val radioCategory: RadioCategory = RadioCategory.TRENDING,
  val selectedRadioCountryCode: String? = null,
  val radioSearchQuery: String = "",
  val activeRadioStation: RadioStation? = null,
  val selectedVehicleStereo: VehicleStereoType = VehicleStereoType.FM_ONLY,
  val personalStationStatus: PersonalStationLiveStatus = PersonalStationLiveStatus(),
  val savedPersonalApiKey: String = "",
  val sleepTimerMinutesLeft: Int? = null,
  val eqBands: List<EqBandState> = emptyList(),
  val isDspAttached: Boolean = false,
  val isVideoFullscreen: Boolean = false,
  val showDiagnosticsSheet: Boolean = false,
  val showConnectionGuideSheet: Boolean = false,
  val showUpdateSheet: Boolean = false,
  val updateCheckResult: UpdateCheckResult = UpdateCheckResult.Idle,
  val hasAudioPermission: Boolean = false,
  val statusBannerMessage: String? = null,
) {
  val deviceAudioCount: Int
    get() = tracks.count { !it.isVideo && !it.isLiveRadio && it.isDeviceFile }

  val deviceVideoCount: Int
    get() = tracks.count { it.isVideo && it.isDeviceFile }

  val activeTrack: MediaTrackItem?
    get() = tracks.firstOrNull { it.id == activeTrackId } ?: tracks.firstOrNull()

  val activeAudioTrack: MediaTrackItem?
    get() = tracks.firstOrNull { !it.isVideo && !it.isLiveRadio && it.id == lastAudioTrackId }
      ?: tracks.firstOrNull { !it.isVideo && !it.isLiveRadio }

  val activeVideoTrack: MediaTrackItem?
    get() = tracks.firstOrNull { it.isVideo && it.id == lastVideoTrackId }
      ?: tracks.firstOrNull { it.isVideo }

  val isAudioPlaying: Boolean
    get() = playback.isPlaying && activeTrack?.isVideo == false && activeTrack?.isLiveRadio == false

  val isVideoPlaying: Boolean
    get() = playback.isPlaying && activeTrack?.isVideo == true

  val visibleRadioStations: List<RadioStation>
    get() {
      val broken = settings.brokenStationIds
      val base = when (radioCategory) {
        RadioCategory.FAVORITES -> settings.favoriteRadioStations
        RadioCategory.RECENT -> settings.recentRadioStations
        else -> (radioDirectoryResult as? RadioDirectoryResult.Success)?.stations.orEmpty()
      }.filterNot { broken.contains(it.stationUuid) }

      val q = radioSearchQuery.trim()
      if (q.isEmpty() || (radioCategory != RadioCategory.FAVORITES && radioCategory != RadioCategory.RECENT)) {
        return base
      }
      return base.filter {
        it.name.contains(q, ignoreCase = true) ||
          it.country.contains(q, ignoreCase = true) ||
          it.language.contains(q, ignoreCase = true) ||
          it.tags.contains(q, ignoreCase = true)
      }
    }

  val audioLibraryTracks: List<MediaTrackItem>
    get() {
      val base = tracks.filter { !it.isVideo && !it.isLiveRadio }
      val filtered = when (mediaFilter) {
        MediaFilter.FAVORITES -> base.filter { settings.favoriteTrackIds.contains(it.id) }
        MediaFilter.DEVICE -> base.filter { it.isDeviceFile }
        else -> base
      }
      val q = mediaSearchQuery.trim()
      if (q.isEmpty()) return filtered
      return filtered.filter {
        it.title.contains(q, ignoreCase = true) ||
          it.artist.contains(q, ignoreCase = true) ||
          it.album.contains(q, ignoreCase = true) ||
          it.genre.contains(q, ignoreCase = true)
      }
    }

  val videoLibraryTracks: List<MediaTrackItem>
    get() {
      val base = tracks.filter { it.isVideo }
      val filtered = when (videoFilter) {
        VideoFilter.FAVORITES -> base.filter { settings.favoriteTrackIds.contains(it.id) }
        VideoFilter.DEVICE -> base.filter { it.isDeviceFile }
        VideoFilter.ALL -> base
      }
      val q = videoSearchQuery.trim()
      if (q.isEmpty()) return filtered
      return filtered.filter {
        it.title.contains(q, ignoreCase = true) ||
          it.artist.contains(q, ignoreCase = true) ||
          it.album.contains(q, ignoreCase = true) ||
          it.genre.contains(q, ignoreCase = true)
      }
    }
}

class WaveDeckViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext
  private val prefsRepo = WaveDeckPreferencesRepository(appContext)
  private val eqEngine = EqualizerEngine()

  private val tracksFlow = MutableStateFlow<List<MediaTrackItem>>(emptyList())
  private val customStreamTracksFlow = MutableStateFlow<List<MediaTrackItem>>(emptyList())
  private val deviceAudioTracksFlow = MutableStateFlow<List<MediaTrackItem>>(emptyList())
  private val deviceVideoTracksFlow = MutableStateFlow<List<MediaTrackItem>>(emptyList())
  private val hasAudioPermissionFlow = MutableStateFlow(DeviceMediaScanner.hasAudioPermission(appContext))
  private val activeTrackIdFlow = MutableStateFlow<String?>(null)
  private val lastAudioTrackIdFlow = MutableStateFlow<String?>(null)
  private val lastVideoTrackIdFlow = MutableStateFlow<String?>(null)
  private val mediaFilterFlow = MutableStateFlow(MediaFilter.ALL)
  private val mediaSearchQueryFlow = MutableStateFlow("")
  private val videoFilterFlow = MutableStateFlow(VideoFilter.ALL)
  private val videoSearchQueryFlow = MutableStateFlow("")
  private val videoResizeModeFlow = MutableStateFlow(VideoResizeOption.FIT)
  private val sleepTimerMinutesFlow = MutableStateFlow<Int?>(null)
  private val eqBandsFlow = MutableStateFlow<List<EqBandState>>(emptyList())
  private val dspAttachedFlow = MutableStateFlow(false)
  private val diagnosticsFlow = MutableStateFlow(HardwareDiagnosticsHelper.inspect(appContext))
  private val compatibilityReportFlow = MutableStateFlow(
    HardwareDiagnosticsHelper.buildCompatibilityReport(appContext)
  )
  private val fullscreenFlow = MutableStateFlow(false)
  private val diagnosticsSheetFlow = MutableStateFlow(false)
  private val connectionGuideSheetFlow = MutableStateFlow(false)
  private val updateSheetFlow = MutableStateFlow(false)
  private val updateResultFlow = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
  private val bannerMessageFlow = MutableStateFlow<String?>(null)

  private val radioDirectoryResultFlow = MutableStateFlow<RadioDirectoryResult>(RadioDirectoryResult.Loading)
  private val radioCategoryFlow = MutableStateFlow(RadioCategory.TRENDING)
  private val radioCountryCodeFlow = MutableStateFlow<String?>(null)
  private val radioSearchQueryFlow = MutableStateFlow("")
  private val activeRadioStationFlow = MutableStateFlow<RadioStation?>(null)
  private val selectedStereoFlow = MutableStateFlow(VehicleStereoType.FM_ONLY)
  private val personalStatusFlow = MutableStateFlow(PersonalStationLiveStatus())
  private val personalApiKeyFlow = MutableStateFlow(
    SecureCredentialStore.readSecret(appContext, "personal_broadcast_api_key")
  )

  private val builtInTracks: List<MediaTrackItem> = buildBuiltInTracks(appContext.packageName)
  private var latestSettings = PersistedSettings()
  private var lastSyncedFolderUris: Set<String>? = null
  private var lastSyncedPickedEntries: List<PickedMediaEntry>? = null
  private var unregisterRouteListener: (() -> Unit)? = null
  private var unregisterMediaObserver: (() -> Unit)? = null
  private var sleepTimerJob: Job? = null
  private var radioFetchJob: Job? = null
  private var deviceScanJob: Job? = null

  private val playerController = WaveDeckPlayerController(
    context = appContext,
    scope = viewModelScope,
    onAudioSessionReady = { sessionId ->
      attachEqualizer(sessionId)
    },
    onTrackCompleted = {
      handleTrackCompleted()
    },
  )

  private val baseStateFlow = combine(
    prefsRepo.settingsFlow,
    diagnosticsFlow,
    playerController.snapshot,
    tracksFlow,
    activeTrackIdFlow,
  ) { settings, diagnostics, playback, tracks, activeId ->
    latestSettings = settings
    WaveDeckUiState(
      settings = settings,
      diagnostics = diagnostics,
      playback = playback,
      tracks = tracks,
      activeTrackId = activeId,
    )
  }

  private data class VideoUiState(
    val lastAudioId: String?,
    val lastVideoId: String?,
    val videoFilter: VideoFilter,
    val videoSearchQuery: String,
    val videoResizeMode: VideoResizeOption,
  )

  private val videoUiFlow = combine(
    lastAudioTrackIdFlow,
    lastVideoTrackIdFlow,
    videoFilterFlow,
    videoSearchQueryFlow,
    videoResizeModeFlow,
  ) { lastAudio, lastVideo, vFilter, vQuery, vResize ->
    VideoUiState(
      lastAudioId = lastAudio,
      lastVideoId = lastVideo,
      videoFilter = vFilter,
      videoSearchQuery = vQuery,
      videoResizeMode = vResize,
    )
  }

  private data class RadioAndWizardState(
    val dirResult: RadioDirectoryResult,
    val category: RadioCategory,
    val countryCode: String?,
    val searchQuery: String,
    val activeRadio: RadioStation?,
    val stereoType: VehicleStereoType,
    val personalStatus: PersonalStationLiveStatus,
    val apiKey: String,
    val report: DeviceCompatibilityReport?,
  )

  private val radioPart1Flow = combine(
    radioDirectoryResultFlow,
    radioCategoryFlow,
    radioCountryCodeFlow,
    radioSearchQueryFlow,
    activeRadioStationFlow,
  ) { dir, cat, cc, q, activeRadio ->
    RadioAndWizardState(
      dirResult = dir,
      category = cat,
      countryCode = cc,
      searchQuery = q,
      activeRadio = activeRadio,
      stereoType = VehicleStereoType.FM_ONLY,
      personalStatus = PersonalStationLiveStatus(),
      apiKey = "",
      report = null,
    )
  }

  private val radioAndWizardFlow = combine(
    radioPart1Flow,
    selectedStereoFlow,
    personalStatusFlow,
    personalApiKeyFlow,
    compatibilityReportFlow,
  ) { part1, stereo, personalStatus, apiKey, report ->
    part1.copy(
      stereoType = stereo,
      personalStatus = personalStatus,
      apiKey = apiKey,
      report = report,
    )
  }

  private data class SheetAndUpdateState(
    val filter: MediaFilter,
    val searchQuery: String,
    val sleepMinutes: Int?,
    val showDiag: Boolean,
    val showGuide: Boolean,
    val showUpdate: Boolean,
    val updateResult: UpdateCheckResult,
    val banner: String?,
  )

  private val sheetFlagsFlow = combine(
    mediaFilterFlow,
    mediaSearchQueryFlow,
    sleepTimerMinutesFlow,
    diagnosticsSheetFlow,
    connectionGuideSheetFlow,
  ) { filter, query, sleepMin, showDiag, showGuide ->
    SheetAndUpdateState(
      filter = filter,
      searchQuery = query,
      sleepMinutes = sleepMin,
      showDiag = showDiag,
      showGuide = showGuide,
      showUpdate = false,
      updateResult = UpdateCheckResult.Idle,
      banner = null,
    )
  }

  private val mediaAndSheetFlow = combine(
    sheetFlagsFlow,
    updateSheetFlow,
    updateResultFlow,
    bannerMessageFlow,
    videoUiFlow,
  ) { flags, showUpdate, updateResult, banner, videoState ->
    Pair(
      flags.copy(
        showUpdate = showUpdate,
        updateResult = updateResult,
        banner = banner,
      ),
      videoState,
    )
  }

  private data class PlaybackVisualFlags(
    val bands: List<EqBandState>,
    val isDspAttached: Boolean,
    val isFullscreen: Boolean,
    val hasAudioPermission: Boolean,
  )

  private val playbackVisualFlagsFlow = combine(
    eqBandsFlow,
    dspAttachedFlow,
    fullscreenFlow,
    hasAudioPermissionFlow,
  ) { bands, dsp, fs, hasPerm ->
    PlaybackVisualFlags(
      bands = bands,
      isDspAttached = dsp,
      isFullscreen = fs,
      hasAudioPermission = hasPerm,
    )
  }

  val uiState: StateFlow<WaveDeckUiState> = combine(
    baseStateFlow,
    playbackVisualFlagsFlow,
    mediaAndSheetFlow,
    radioAndWizardFlow,
  ) { base, visualFlags, packed, radioState ->
    val extra = packed.first
    val videoState = packed.second
    base.copy(
      eqBands = visualFlags.bands,
      isDspAttached = visualFlags.isDspAttached,
      isVideoFullscreen = visualFlags.isFullscreen,
      hasAudioPermission = visualFlags.hasAudioPermission,
      lastAudioTrackId = videoState.lastAudioId,
      lastVideoTrackId = videoState.lastVideoId,
      videoFilter = videoState.videoFilter,
      videoSearchQuery = videoState.videoSearchQuery,
      videoResizeMode = videoState.videoResizeMode,
      mediaFilter = extra.filter,
      mediaSearchQuery = extra.searchQuery,
      sleepTimerMinutesLeft = extra.sleepMinutes,
      showDiagnosticsSheet = extra.showDiag,
      showConnectionGuideSheet = extra.showGuide,
      showUpdateSheet = extra.showUpdate,
      updateCheckResult = extra.updateResult,
      statusBannerMessage = extra.banner,
      radioDirectoryResult = radioState.dirResult,
      radioCategory = radioState.category,
      selectedRadioCountryCode = radioState.countryCode,
      radioSearchQuery = radioState.searchQuery,
      activeRadioStation = radioState.activeRadio,
      selectedVehicleStereo = radioState.stereoType,
      personalStationStatus = radioState.personalStatus,
      savedPersonalApiKey = radioState.apiKey,
      compatibilityReport = radioState.report,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = WaveDeckUiState(
      diagnostics = diagnosticsFlow.value,
      compatibilityReport = compatibilityReportFlow.value,
      eqBands = eqEngine.readBands(emptyList()),
      hasAudioPermission = hasAudioPermissionFlow.value,
    ),
  )

  init {
    unregisterRouteListener = HardwareDiagnosticsHelper.registerRouteListener(appContext) { updated ->
      diagnosticsFlow.value = updated
      compatibilityReportFlow.value = HardwareDiagnosticsHelper.buildCompatibilityReport(appContext)
      applyDspAndHeadroom(latestSettings, updated)
    }

    unregisterMediaObserver = DeviceMediaScanner.registerMediaObserver(appContext) {
      scheduleDeviceMediaRefresh()
    }

    tracksFlow.value = builtInTracks
    val firstAudio = builtInTracks.first { !it.isVideo }
    val firstVideo = builtInTracks.first { it.isVideo }
    activeTrackIdFlow.value = firstAudio.id
    lastAudioTrackIdFlow.value = firstAudio.id
    lastVideoTrackIdFlow.value = firstVideo.id
    playerController.loadAndPlay(
      track = firstAudio,
      lowLatency = latestSettings.lowLatencyMode,
      autoPlay = false,
    )

    viewModelScope.launch {
      prefsRepo.settingsFlow.collect { settings ->
        latestSettings = settings
        playerController.setRepeatOneMode(settings.repeatMode == RepeatModeOption.ONE)
        playerController.setPlaybackSpeed(settings.playbackSpeed)
        applyDspAndHeadroom(settings, diagnosticsFlow.value)
        if (settings.linkedFolderUris != lastSyncedFolderUris ||
          settings.pickedMediaEntries != lastSyncedPickedEntries
        ) {
          lastSyncedFolderUris = settings.linkedFolderUris
          lastSyncedPickedEntries = settings.pickedMediaEntries
          refreshDeviceMedia(showBanner = false)
        }
      }
    }

    refreshDeviceMedia(showBanner = false)
    refreshRadioDirectory()
  }

  private fun buildBuiltInTracks(pkg: String): List<MediaTrackItem> = listOf(
    MediaTrackItem(
      id = "audio_cruise_groove",
      title = "Cruise Groove",
      subtitle = "WaveDeck Studio · Sunset Drive",
      uriString = "android.resource://$pkg/${R.raw.audio_cruise_groove}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "WaveDeck Studio",
      album = "Sunset Drive",
      genre = "Synthwave",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_deck_hero,
    ),
    MediaTrackItem(
      id = "audio_highway_beat",
      title = "Highway Beat",
      subtitle = "Turbo Pulse · Asphalt Nights",
      uriString = "android.resource://$pkg/${R.raw.audio_highway_beat}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "Turbo Pulse",
      album = "Asphalt Nights",
      genre = "Electro",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_album_neon,
    ),
    MediaTrackItem(
      id = "audio_riyadh_horizon",
      title = "Riyadh Horizon",
      subtitle = "Layali Sound · Desert Highway",
      uriString = "android.resource://$pkg/${R.raw.audio_riyadh_horizon}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "Layali Sound",
      album = "Desert Highway",
      genre = "Arabic Chill",
      durationLabel = "00:18",
      artworkResId = R.drawable.img_album_desert,
    ),
    MediaTrackItem(
      id = "audio_neon_drift",
      title = "Neon Drift",
      subtitle = "Skyline FM · Midnight City",
      uriString = "android.resource://$pkg/${R.raw.audio_neon_drift}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "Skyline FM",
      album = "Midnight City",
      genre = "Outrun",
      durationLabel = "00:18",
      artworkResId = R.drawable.img_album_neon,
    ),
    MediaTrackItem(
      id = "audio_morning_coffee",
      title = "Morning Coffee",
      subtitle = "Acoustic Miles · Open Road",
      uriString = "android.resource://$pkg/${R.raw.audio_morning_coffee}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "Acoustic Miles",
      album = "Open Road",
      genre = "Acoustic",
      durationLabel = "00:18",
      artworkResId = R.drawable.img_album_acoustic,
    ),
    MediaTrackItem(
      id = "audio_night_chill",
      title = "Night Chill",
      subtitle = "Luna Echo · Midnight Cabin",
      uriString = "android.resource://$pkg/${R.raw.audio_night_chill}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "Luna Echo",
      album = "Midnight Cabin",
      genre = "Lo-Fi",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_album_desert,
    ),
    MediaTrackItem(
      id = "audio_deep_bass",
      title = "Subwoofer Cabin Check",
      subtitle = "DSP Lab · Car Bass Mix",
      uriString = "android.resource://$pkg/${R.raw.audio_deep_bass}",
      isVideo = false,
      isBuiltInTone = true,
      artist = "DSP Lab",
      album = "Cabin Check",
      genre = "Deep Bass",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_deck_hero,
    ),
    MediaTrackItem(
      id = "video_cockpit_wave",
      title = "Cockpit Wave Visual",
      subtitle = "WaveDeck Visuals · 360p H.264 Audio Wave",
      uriString = "android.resource://$pkg/${R.raw.video_cockpit_wave}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "WaveDeck Visuals",
      album = "Car Display",
      genre = "360p Wave",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_deck_hero,
    ),
    MediaTrackItem(
      id = "video_highway_spectrum",
      title = "Highway Spectrum",
      subtitle = "WaveDeck Visuals · 360p H.264 Frequency Scope",
      uriString = "android.resource://$pkg/${R.raw.video_highway_spectrum}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "WaveDeck Visuals",
      album = "Scope HD",
      genre = "Spectrum",
      durationLabel = "00:16",
      artworkResId = R.drawable.img_album_neon,
    ),
    MediaTrackItem(
      id = "video_neon_drive",
      title = "Neon Night Drive",
      subtitle = "Skyline Motion · Outrun Wave Video",
      uriString = "android.resource://$pkg/${R.raw.video_neon_drive}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "Skyline Motion",
      album = "Outrun Visuals",
      genre = "Synthwave",
      durationLabel = "00:14",
      artworkResId = R.drawable.img_album_neon,
    ),
    MediaTrackItem(
      id = "video_desert_sunset",
      title = "Riyadh Sunset Horizon",
      subtitle = "Desert Motion · Hijaz Visual Groove",
      uriString = "android.resource://$pkg/${R.raw.video_desert_sunset}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "Desert Motion",
      album = "Hijaz Visuals",
      genre = "Desert Chill",
      durationLabel = "00:14",
      artworkResId = R.drawable.img_album_desert,
    ),
    MediaTrackItem(
      id = "video_pulse_radar",
      title = "Pulse Radar Scope",
      subtitle = "Car HUD · Concentric Sonar Beat",
      uriString = "android.resource://$pkg/${R.raw.video_pulse_radar}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "Car HUD",
      album = "Sonar Scope",
      genre = "HUD Visual",
      durationLabel = "00:14",
      artworkResId = R.drawable.img_deck_hero,
    ),
    MediaTrackItem(
      id = "video_eq_bars",
      title = "Cabin Equalizer Bars",
      subtitle = "DSP Visuals · Multi-Band Stereo Meter",
      uriString = "android.resource://$pkg/${R.raw.video_eq_bars}",
      isVideo = true,
      isBuiltInTone = true,
      artist = "DSP Visuals",
      album = "Stereo Meter",
      genre = "Visualizer",
      durationLabel = "00:14",
      artworkResId = R.drawable.img_album_acoustic,
    ),
  )

  private fun rebuildTrackList() {
    val combined = (
      customStreamTracksFlow.value +
        deviceAudioTracksFlow.value +
        deviceVideoTracksFlow.value +
        builtInTracks
      ).distinctBy { it.id }
    tracksFlow.value = combined
  }

  private fun scheduleDeviceMediaRefresh() {
    deviceScanJob?.cancel()
    deviceScanJob = viewModelScope.launch {
      delay(350L)
      refreshDeviceMedia(showBanner = false)
    }
  }

  fun onAudioPermissionUpdated() {
    val granted = DeviceMediaScanner.hasAudioPermission(appContext)
    hasAudioPermissionFlow.value = granted
    refreshDeviceMedia(showBanner = granted)
  }

  fun refreshDeviceMedia(showBanner: Boolean = true) {
    hasAudioPermissionFlow.value = DeviceMediaScanner.hasAudioPermission(appContext)
    val folders = latestSettings.linkedFolderUris
    val picked = latestSettings.pickedMediaEntries
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        DeviceMediaScanner.scanDeviceMedia(
          context = appContext,
          linkedFolderUris = folders,
          pickedEntries = picked,
        )
      }
      deviceAudioTracksFlow.value = result.audioTracks
      deviceVideoTracksFlow.value = result.videoTracks
      rebuildTrackList()
      if (showBanner) {
        bannerMessageFlow.value = "Mobile scan complete: ${result.audioTracks.size} songs, ${result.videoTracks.size} videos found."
      }
    }
  }

  fun addLinkedFolderTree(treeUri: Uri) {
    runCatching {
      appContext.contentResolver.takePersistableUriPermission(
        treeUri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
    val nextFolders = latestSettings.linkedFolderUris + treeUri.toString()
    viewModelScope.launch {
      prefsRepo.saveLinkedFolderUris(nextFolders)
      val result = withContext(Dispatchers.IO) {
        DeviceMediaScanner.scanDeviceMedia(
          context = appContext,
          linkedFolderUris = nextFolders,
          pickedEntries = latestSettings.pickedMediaEntries,
        )
      }
      deviceAudioTracksFlow.value = result.audioTracks
      deviceVideoTracksFlow.value = result.videoTracks
      rebuildTrackList()
      bannerMessageFlow.value = "Folder synced: ${result.audioTracks.size} mobile songs & ${result.videoTracks.size} mobile videos loaded."
    }
  }

  fun addPickedMediaUris(uris: List<Uri>, isVideo: Boolean) {
    if (uris.isEmpty()) return
    val now = System.currentTimeMillis()
    val newEntries = uris.mapIndexed { index, uri ->
      runCatching {
        appContext.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
      PickedMediaEntry(
        uriString = uri.toString(),
        isVideo = isVideo,
        title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
          ?: if (isVideo) "Mobile Video ${index + 1}" else "Mobile Audio ${index + 1}",
        addedAtMs = now + index,
      )
    }
    val merged = (newEntries + latestSettings.pickedMediaEntries)
      .distinctBy { it.uriString }
      .take(150)

    viewModelScope.launch {
      prefsRepo.savePickedMediaEntries(merged)
      val result = withContext(Dispatchers.IO) {
        DeviceMediaScanner.scanDeviceMedia(
          context = appContext,
          linkedFolderUris = latestSettings.linkedFolderUris,
          pickedEntries = merged,
        )
      }
      deviceAudioTracksFlow.value = result.audioTracks
      deviceVideoTracksFlow.value = result.videoTracks
      rebuildTrackList()
      val addedTarget = if (isVideo) {
        result.videoTracks.firstOrNull { it.uriString == newEntries.first().uriString }
      } else {
        result.audioTracks.firstOrNull { it.uriString == newEntries.first().uriString }
      }
      if (addedTarget != null) {
        selectTrack(addedTarget, autoPlay = true)
      }
      bannerMessageFlow.value = "Added ${uris.size} ${if (isVideo) "video(s)" else "audio file(s)"} from mobile."
    }
  }

  fun getPlayer(): ExoPlayer = playerController.getOrCreatePlayer(latestSettings.lowLatencyMode)

  fun refreshDiagnostics() {
    val updated = HardwareDiagnosticsHelper.inspect(appContext)
    diagnosticsFlow.value = updated
    compatibilityReportFlow.value = HardwareDiagnosticsHelper.buildCompatibilityReport(appContext)
    applyDspAndHeadroom(latestSettings, updated)
  }

  private fun applyDspAndHeadroom(
    settings: PersistedSettings,
    diagnostics: HardwareDiagnostics,
  ) {
    val antiWhineActive = settings.antiWhineEnabled
    playerController.setCleanHeadroom(antiWhineActive || diagnostics.isExternalCarRoute)

    val initialBands = if (settings.eqBandLevelsMb.isNotEmpty()) {
      eqEngine.readBands(settings.eqBandLevelsMb)
    } else {
      val baseBands = eqEngine.readBands(emptyList())
      val computed = eqEngine.computePresetLevels(settings.eqPreset, baseBands)
      baseBands.mapIndexed { idx, band ->
        band.copy(levelMb = computed.getOrElse(idx) { 0 })
      }
    }
    eqBandsFlow.value = initialBands
    eqEngine.applySettings(
      eqEnabled = settings.eqEnabled,
      bandLevelsMb = initialBands.map { it.levelMb },
      bassStrength = settings.bassBoostStrength,
      loudnessGainMb = settings.loudnessGainMb,
      antiWhineActive = antiWhineActive,
    )
  }

  private fun attachEqualizer(audioSessionId: Int) {
    val currentLevels = if (latestSettings.eqBandLevelsMb.isNotEmpty()) {
      latestSettings.eqBandLevelsMb
    } else {
      val template = eqEngine.readBands(emptyList())
      eqEngine.computePresetLevels(latestSettings.eqPreset, template)
    }
    val antiWhineActive = latestSettings.antiWhineEnabled
    playerController.setCleanHeadroom(antiWhineActive || diagnosticsFlow.value.isExternalCarRoute)
    val attachedBands = eqEngine.attachToAudioSession(
      audioSessionId = audioSessionId,
      eqEnabled = latestSettings.eqEnabled,
      bandLevelsMb = currentLevels,
      bassStrength = latestSettings.bassBoostStrength,
      loudnessGainMb = latestSettings.loudnessGainMb,
      antiWhineActive = antiWhineActive,
    )
    eqBandsFlow.value = attachedBands
    dspAttachedFlow.value = eqEngine.isDspAttached
  }

  // --- Worldwide Radio Browser Controls ---

  fun selectRadioCategory(category: RadioCategory) {
    radioCategoryFlow.value = category
    if (category == RadioCategory.SAUDI_ARABIA) {
      radioCountryCodeFlow.value = "SA"
    }
    if (category != RadioCategory.FAVORITES && category != RadioCategory.RECENT) {
      refreshRadioDirectory()
    }
  }

  fun selectRadioCountryCode(code: String?) {
    radioCountryCodeFlow.value = code
    if (radioCategoryFlow.value == RadioCategory.FAVORITES ||
      radioCategoryFlow.value == RadioCategory.RECENT
    ) {
      radioCategoryFlow.value = RadioCategory.TRENDING
    }
    refreshRadioDirectory()
  }

  fun setRadioSearchQuery(query: String) {
    radioSearchQueryFlow.value = query
    if (radioCategoryFlow.value != RadioCategory.FAVORITES &&
      radioCategoryFlow.value != RadioCategory.RECENT
    ) {
      radioFetchJob?.cancel()
      radioFetchJob = viewModelScope.launch {
        delay(350L)
        executeRadioFetch()
      }
    }
  }

  fun refreshRadioDirectory() {
    radioFetchJob?.cancel()
    radioFetchJob = viewModelScope.launch {
      executeRadioFetch()
    }
  }

  private suspend fun executeRadioFetch() {
    radioDirectoryResultFlow.value = RadioDirectoryResult.Loading
    val result = RadioBrowserRepository.fetchStations(
      query = radioSearchQueryFlow.value,
      category = radioCategoryFlow.value,
      countryCodeOverride = radioCountryCodeFlow.value,
      lowBandwidthMode = latestSettings.lowBandwidthRadio,
    )
    radioDirectoryResultFlow.value = result
  }

  fun playRadioStation(station: RadioStation) {
    if (!SecureCredentialStore.isValidStreamUrl(station.streamUrl)) {
      bannerMessageFlow.value = "Invalid radio stream URL."
      return
    }
    activeRadioStationFlow.value = station
    val track = station.toMediaTrackItem()
    customStreamTracksFlow.update { current ->
      val withoutOld = current.filterNot { it.id == track.id }
      listOf(track) + withoutOld
    }
    rebuildTrackList()
    selectTrack(track, autoPlay = true)

    val recent = listOf(station) + latestSettings.recentRadioStations.filterNot {
      it.stationUuid == station.stationUuid
    }
    viewModelScope.launch {
      prefsRepo.saveRecentRadioStations(recent.take(20))
      RadioBrowserRepository.registerStationClick(station.stationUuid)
    }
  }

  fun toggleFavoriteRadioStation(station: RadioStation) {
    val existing = latestSettings.favoriteRadioStations
    val updated = if (existing.any { it.stationUuid == station.stationUuid }) {
      existing.filterNot { it.stationUuid == station.stationUuid }
    } else {
      listOf(station) + existing
    }
    viewModelScope.launch {
      prefsRepo.saveFavoriteRadioStations(updated)
    }
  }

  fun shareRadioStation(station: RadioStation) {
    val shareText = "Listen to ${station.name} (${station.country}) on WaveDeck: ${station.streamUrl}"
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, station.name)
      putExtra(Intent.EXTRA_TEXT, shareText)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, "Share Radio Station").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      appContext.startActivity(chooser)
    } catch (_: Throwable) {
      bannerMessageFlow.value = "No share app available."
    }
  }

  fun reportBrokenRadioStation(station: RadioStation) {
    val updated = latestSettings.brokenStationIds + station.stationUuid
    viewModelScope.launch {
      prefsRepo.saveBrokenStationIds(updated)
      bannerMessageFlow.value = "Flagged ${station.name} as broken and hid it from your list."
    }
  }

  // --- Personal 24/7 Station Controls ---

  fun savePersonalStation(config: PersonalStationConfig, apiKey: String) {
    SecureCredentialStore.saveSecret(appContext, "personal_broadcast_api_key", apiKey)
    personalApiKeyFlow.value = apiKey
    viewModelScope.launch {
      prefsRepo.savePersonalStation(config)
      bannerMessageFlow.value = "Saved personal 24/7 station settings securely."
    }
  }

  fun checkPersonalStationStatus() {
    val cfg = latestSettings.personalStation
    val apiKey = SecureCredentialStore.readSecret(appContext, "personal_broadcast_api_key")
    viewModelScope.launch {
      personalStatusFlow.value = personalStatusFlow.value.copy(
        isChecking = true,
        message = "Checking ${cfg.serverType.label} server...",
      )
      personalStatusFlow.value = PersonalBroadcastRepository.checkLiveStatus(
        serverType = cfg.serverType,
        statusApiUrl = cfg.statusApiUrl,
        apiKey = apiKey,
      )
    }
  }

  fun listenToPersonalStation() {
    val cfg = latestSettings.personalStation
    if (!SecureCredentialStore.isValidStreamUrl(cfg.streamUrl)) {
      bannerMessageFlow.value = "Enter a valid https:// or http:// stream URL first."
      return
    }
    val station = RadioStation(
      stationUuid = "personal_station",
      name = cfg.stationName.ifBlank { "My 24/7 Station" },
      country = if (cfg.isPublic) "Public Broadcast" else "Private Stream",
      countryCode = "",
      language = "Personal",
      tags = cfg.genre,
      streamUrl = cfg.streamUrl,
      codec = "MP3",
      bitrateKbps = cfg.bitrateKbps,
      isPersonalStation = true,
    )
    playRadioStation(station)
  }

  fun togglePersonalScheduledTrack(trackId: String) {
    val current = latestSettings.personalStation
    val nextIds = if (current.scheduledTrackIds.contains(trackId)) {
      current.scheduledTrackIds - trackId
    } else {
      current.scheduledTrackIds + trackId
    }
    viewModelScope.launch {
      prefsRepo.savePersonalStation(current.copy(scheduledTrackIds = nextIds))
    }
  }

  // --- Car Connect Wizard ---

  fun selectVehicleStereo(type: VehicleStereoType) {
    selectedStereoFlow.value = type
  }

  // --- FM Tuner Controls ---

  fun stepFrequency(steps: Int) {
    val region = latestSettings.region
    val next = snapToRegion(latestSettings.frequencyMhz + steps * region.stepMhz, region)
    viewModelScope.launch { prefsRepo.saveFrequency(next) }
  }

  fun setFrequency(freqMhz: Double) {
    val snapped = snapToRegion(freqMhz, latestSettings.region)
    viewModelScope.launch { prefsRepo.saveFrequency(snapped) }
  }

  fun setRegion(region: FmRegion) {
    val snapped = snapToRegion(latestSettings.frequencyMhz, region)
    viewModelScope.launch {
      prefsRepo.saveRegion(region)
      prefsRepo.saveFrequency(snapped)
    }
  }

  fun jumpToRecommendedClearChannel() {
    val candidates = when (latestSettings.region) {
      FmRegion.NORTH_AMERICA -> listOf(87.9, 88.1, 88.3, 97.9, 107.7, 107.9)
      FmRegion.EUROPE_GLOBAL -> listOf(87.5, 87.7, 88.1, 98.1, 107.6, 108.0)
      FmRegion.SAUDI_ARABIA -> listOf(87.5, 87.7, 96.5, 105.7, 107.6, 108.0)
      FmRegion.JAPAN -> listOf(76.1, 77.5, 82.5, 88.3, 94.5)
    }
    val current = latestSettings.frequencyMhz
    val next = candidates.firstOrNull { kotlin.math.abs(it - current) > 0.25 && it > current }
      ?: candidates.first()
    setFrequency(next)
    bannerMessageFlow.value = "Tuned to ${formatFreq(next)} MHz low-congestion guard slot."
  }

  fun loadSaudiArabiaPresets() {
    val ksaPresets = listOf(
      FmPresetSlot(0, 88.0, "Rotana FM"),
      FmPresetSlot(1, 89.8, "Quran Jed"),
      FmPresetSlot(2, 99.0, "Loud Riy"),
      FmPresetSlot(3, 100.0, "Quran Riy"),
      FmPresetSlot(4, 102.0, "MBC Riy"),
      FmPresetSlot(5, 103.0, "MBC Jed"),
    )
    viewModelScope.launch {
      prefsRepo.saveRegion(FmRegion.SAUDI_ARABIA)
      prefsRepo.savePresets(ksaPresets)
      prefsRepo.saveFrequency(102.0)
      bannerMessageFlow.value = "Loaded Saudi Arabia (Riyadh & Jeddah) FM station presets."
    }
  }

  fun recallPreset(slot: FmPresetSlot) {
    setFrequency(slot.frequencyMhz)
  }

  fun saveCurrentToPreset(slotIndex: Int) {
    val currentFreq = latestSettings.frequencyMhz
    val updated = latestSettings.presets.map { slot ->
      if (slot.slotIndex == slotIndex) {
        slot.copy(frequencyMhz = currentFreq)
      } else {
        slot
      }
    }
    viewModelScope.launch {
      prefsRepo.savePresets(updated)
      bannerMessageFlow.value = "Saved ${formatFreq(currentFreq)} MHz to Preset ${slotIndex + 1}."
    }
  }

  // --- Media Playback Controls ---

  fun setMediaFilter(filter: MediaFilter) {
    mediaFilterFlow.value = filter
  }

  fun setMediaSearchQuery(query: String) {
    mediaSearchQueryFlow.value = query
  }

  fun toggleShuffle() {
    val next = !latestSettings.shuffleEnabled
    viewModelScope.launch { prefsRepo.saveShuffleEnabled(next) }
  }

  fun cycleRepeatMode() {
    val entries = RepeatModeOption.entries
    val next = entries[(entries.indexOf(latestSettings.repeatMode) + 1) % entries.size]
    viewModelScope.launch { prefsRepo.saveRepeatMode(next) }
  }

  fun cyclePlaybackSpeed() {
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val curIdx = speeds.indexOfFirst { kotlin.math.abs(it - latestSettings.playbackSpeed) < 0.05f }
    val next = speeds[(curIdx + 1) % speeds.size]
    viewModelScope.launch { prefsRepo.savePlaybackSpeed(next) }
  }

  fun cycleSleepTimer() {
    val current = sleepTimerMinutesFlow.value
    val next = when {
      current == null -> 15
      current <= 15 -> 30
      current <= 30 -> 60
      else -> null
    }
    sleepTimerJob?.cancel()
    sleepTimerMinutesFlow.value = next
    if (next != null) {
      sleepTimerJob = viewModelScope.launch {
        var remaining = next
        while (remaining > 0) {
          delay(60_000L)
          remaining -= 1
          sleepTimerMinutesFlow.value = if (remaining > 0) remaining else null
        }
        playerController.pause()
        bannerMessageFlow.value = "Sleep timer finished — playback paused."
      }
    }
  }

  fun toggleFavoriteTrack(trackId: String) {
    val updated = latestSettings.favoriteTrackIds.toMutableSet()
    if (!updated.add(trackId)) {
      updated.remove(trackId)
    }
    viewModelScope.launch { prefsRepo.saveFavoriteTrackIds(updated) }
  }

  fun toggleActiveItemFavorite() {
    val active = uiState.value.activeTrack ?: return
    if (active.isLiveRadio) {
      val radio = activeRadioStationFlow.value ?: return
      toggleFavoriteRadioStation(radio)
    } else {
      toggleFavoriteTrack(active.id)
    }
  }

  fun setVideoFilter(filter: VideoFilter) {
    videoFilterFlow.value = filter
  }

  fun setVideoSearchQuery(query: String) {
    videoSearchQueryFlow.value = query
  }

  fun cycleVideoResizeMode() {
    val entries = VideoResizeOption.entries
    val next = entries[(entries.indexOf(videoResizeModeFlow.value) + 1) % entries.size]
    videoResizeModeFlow.value = next
  }

  fun playAllAudio() {
    val audioTracks = tracksFlow.value.filter { !it.isVideo && !it.isLiveRadio }
    if (audioTracks.isEmpty()) return
    mediaFilterFlow.value = MediaFilter.AUDIO
    viewModelScope.launch { prefsRepo.saveShuffleEnabled(false) }
    selectTrack(audioTracks.first(), autoPlay = true)
  }

  fun shuffleAllAudio() {
    val audioTracks = tracksFlow.value.filter { !it.isVideo && !it.isLiveRadio }
    if (audioTracks.isEmpty()) return
    mediaFilterFlow.value = MediaFilter.AUDIO
    viewModelScope.launch { prefsRepo.saveShuffleEnabled(true) }
    val picked = audioTracks[Random.nextInt(audioTracks.size)]
    selectTrack(picked, autoPlay = true)
  }

  fun playAllVideos() {
    val videos = tracksFlow.value.filter { it.isVideo }
    if (videos.isEmpty()) return
    videoFilterFlow.value = VideoFilter.ALL
    viewModelScope.launch { prefsRepo.saveShuffleEnabled(false) }
    selectTrack(videos.first(), autoPlay = true)
  }

  fun shuffleAllVideos() {
    val videos = tracksFlow.value.filter { it.isVideo }
    if (videos.isEmpty()) return
    videoFilterFlow.value = VideoFilter.ALL
    viewModelScope.launch { prefsRepo.saveShuffleEnabled(true) }
    val picked = videos[Random.nextInt(videos.size)]
    selectTrack(picked, autoPlay = true)
  }

  fun addStreamUrl(url: String, isVideo: Boolean) {
    val trimmed = url.trim()
    if (!SecureCredentialStore.isValidStreamUrl(trimmed)) {
      bannerMessageFlow.value = "Enter a valid https:// or http:// stream URL."
      return
    }
    val item = MediaTrackItem(
      id = UUID.randomUUID().toString(),
      title = Uri.parse(trimmed).lastPathSegment?.takeIf { it.isNotBlank() } ?: "Network Stream",
      subtitle = trimmed,
      uriString = trimmed,
      isVideo = isVideo,
      isLiveRadio = !isVideo,
      artist = "Live Stream",
      album = "Network URL",
      genre = if (isVideo) "Video Stream" else "Audio Stream",
      durationLabel = "LIVE",
      artworkResId = R.drawable.img_deck_hero,
    )
    customStreamTracksFlow.update { current -> listOf(item) + current }
    rebuildTrackList()
    selectTrack(item, autoPlay = true)
  }

  fun selectTrack(track: MediaTrackItem, autoPlay: Boolean = true) {
    activeTrackIdFlow.value = track.id
    if (track.isVideo) {
      lastVideoTrackIdFlow.value = track.id
    } else if (!track.isLiveRadio) {
      lastAudioTrackIdFlow.value = track.id
    }
    playerController.loadAndPlay(
      track = track,
      lowLatency = latestSettings.lowLatencyMode,
      autoPlay = autoPlay,
    )
  }

  fun togglePlayPause() {
    val active = uiState.value.activeTrack ?: return
    if (activeTrackIdFlow.value == null) {
      selectTrack(active, autoPlay = true)
    } else {
      playerController.togglePlayPause()
    }
  }

  fun toggleAudioPlayPause() {
    val active = uiState.value.activeTrack
    if (active != null && !active.isVideo && !active.isLiveRadio) {
      playerController.togglePlayPause()
    } else {
      val target = uiState.value.activeAudioTrack ?: return
      selectTrack(target, autoPlay = true)
    }
  }

  fun toggleVideoPlayPause() {
    val active = uiState.value.activeTrack
    if (active != null && active.isVideo) {
      playerController.togglePlayPause()
    } else {
      val target = uiState.value.activeVideoTrack ?: return
      selectTrack(target, autoPlay = true)
    }
  }

  fun seekTo(positionMs: Long) {
    playerController.seekTo(positionMs)
  }

  fun seekRelative(deltaMs: Long) {
    val snapshot = playerController.snapshot.value
    val maxPos = snapshot.durationMs.coerceAtLeast(0L)
    val nextPos = (snapshot.currentPositionMs + deltaMs).coerceIn(0L, maxPos)
    playerController.seekTo(nextPos)
  }

  fun skipTrack(delta: Int) {
    val active = uiState.value.activeTrack
    when {
      active?.isLiveRadio == true -> {
        val radios = uiState.value.visibleRadioStations
        if (radios.isEmpty()) return
        val curIdx = radios.indexOfFirst { "radio_${it.stationUuid}" == active.id }.coerceAtLeast(0)
        val nextIdx = ((curIdx + delta) % radios.size + radios.size) % radios.size
        playRadioStation(radios[nextIdx])
      }
      active?.isVideo == true -> skipVideoTrack(delta)
      else -> skipAudioTrack(delta)
    }
  }

  fun skipAudioTrack(delta: Int) {
    val list = uiState.value.audioLibraryTracks.ifEmpty {
      tracksFlow.value.filter { !it.isVideo && !it.isLiveRadio }
    }
    val currentId = if (uiState.value.activeTrack?.isVideo == false &&
      uiState.value.activeTrack?.isLiveRadio == false
    ) {
      activeTrackIdFlow.value
    } else {
      lastAudioTrackIdFlow.value
    }
    skipInList(list, currentId, delta)
  }

  fun skipVideoTrack(delta: Int) {
    val list = uiState.value.videoLibraryTracks.ifEmpty { tracksFlow.value.filter { it.isVideo } }
    val currentId = if (uiState.value.activeTrack?.isVideo == true) {
      activeTrackIdFlow.value
    } else {
      lastVideoTrackIdFlow.value
    }
    skipInList(list, currentId, delta)
  }

  private fun skipInList(list: List<MediaTrackItem>, currentId: String?, delta: Int) {
    if (list.isEmpty()) return
    if (latestSettings.shuffleEnabled && delta > 0 && list.size > 1) {
      val candidates = list.filter { it.id != currentId }
      val randomNext = candidates[Random.nextInt(candidates.size)]
      selectTrack(randomNext, autoPlay = true)
      return
    }
    val currentIdx = list.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    val nextIdx = ((currentIdx + delta) % list.size + list.size) % list.size
    selectTrack(list[nextIdx], autoPlay = true)
  }

  private fun handleTrackCompleted() {
    val active = uiState.value.activeTrack ?: return
    if (active.isLiveRadio) return
    val isVideo = active.isVideo
    val list = if (isVideo) {
      uiState.value.videoLibraryTracks.ifEmpty { tracksFlow.value.filter { it.isVideo } }
    } else {
      uiState.value.audioLibraryTracks.ifEmpty {
        tracksFlow.value.filter { !it.isVideo && !it.isLiveRadio }
      }
    }
    if (list.isEmpty()) return
    when (latestSettings.repeatMode) {
      RepeatModeOption.ONE -> {
        playerController.seekTo(0L)
        playerController.togglePlayPause()
      }

      RepeatModeOption.ALL -> {
        skipInList(list, activeTrackIdFlow.value, 1)
      }

      RepeatModeOption.OFF -> {
        if (latestSettings.shuffleEnabled && list.size > 1) {
          val candidates = list.filter { it.id != activeTrackIdFlow.value }
          selectTrack(candidates[Random.nextInt(candidates.size)], autoPlay = true)
        } else {
          val currentIdx = list.indexOfFirst { it.id == activeTrackIdFlow.value }
          if (currentIdx in 0 until list.lastIndex) {
            selectTrack(list[currentIdx + 1], autoPlay = true)
          }
        }
      }
    }
  }

  fun toggleLowLatencyMode() {
    val next = !latestSettings.lowLatencyMode
    viewModelScope.launch {
      prefsRepo.saveLowLatencyMode(next)
      playerController.getOrCreatePlayer(next)
      bannerMessageFlow.value = if (next) {
        "Low-latency buffer (250 ms) active."
      } else {
        "Standard media buffering active."
      }
    }
  }

  fun setVideoFullscreen(fullscreen: Boolean) {
    fullscreenFlow.value = fullscreen
  }

  // --- Equalizer Controls ---

  fun toggleEqEnabled() {
    val next = !latestSettings.eqEnabled
    viewModelScope.launch {
      prefsRepo.saveEqEnabled(next)
    }
  }

  fun selectEqPreset(preset: EqPreset) {
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val newLevels = eqEngine.computePresetLevels(preset, currentBands)
    val updatedBands = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = newLevels.getOrElse(idx) { 0 })
    }
    eqBandsFlow.value = updatedBands
    viewModelScope.launch {
      prefsRepo.saveEqConfig(preset, newLevels)
    }
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val updatedBands = currentBands.map { band ->
      if (band.bandIndex == bandIndex) {
        band.copy(levelMb = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb))
      } else {
        band
      }
    }
    eqBandsFlow.value = updatedBands
    val levels = updatedBands.map { it.levelMb }
    eqEngine.applySettings(
      eqEnabled = latestSettings.eqEnabled,
      bandLevelsMb = levels,
      bassStrength = latestSettings.bassBoostStrength,
      loudnessGainMb = latestSettings.loudnessGainMb,
      antiWhineActive = latestSettings.antiWhineEnabled,
    )
    viewModelScope.launch {
      prefsRepo.saveEqConfig(EqPreset.CUSTOM, levels)
    }
  }

  fun setBassBoost(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    eqEngine.applySettings(
      eqEnabled = latestSettings.eqEnabled,
      bandLevelsMb = eqBandsFlow.value.map { it.levelMb },
      bassStrength = clamped,
      loudnessGainMb = latestSettings.loudnessGainMb,
      antiWhineActive = latestSettings.antiWhineEnabled,
    )
    viewModelScope.launch { prefsRepo.saveBassBoost(clamped) }
  }

  fun setLoudnessGain(gainMb: Int) {
    val clamped = gainMb.coerceIn(0, 1000)
    eqEngine.applySettings(
      eqEnabled = latestSettings.eqEnabled,
      bandLevelsMb = eqBandsFlow.value.map { it.levelMb },
      bassStrength = latestSettings.bassBoostStrength,
      loudnessGainMb = clamped,
      antiWhineActive = latestSettings.antiWhineEnabled,
    )
    viewModelScope.launch { prefsRepo.saveLoudnessGain(clamped) }
  }

  fun toggleAntiWhineMode() {
    val next = !latestSettings.antiWhineEnabled
    playerController.setCleanHeadroom(next || diagnosticsFlow.value.isExternalCarRoute)
    eqEngine.applySettings(
      eqEnabled = latestSettings.eqEnabled,
      bandLevelsMb = eqBandsFlow.value.map { it.levelMb },
      bassStrength = latestSettings.bassBoostStrength,
      loudnessGainMb = latestSettings.loudnessGainMb,
      antiWhineActive = next,
    )
    viewModelScope.launch {
      prefsRepo.saveAntiWhineEnabled(next)
      if (next && latestSettings.loudnessGainMb > 0) {
        prefsRepo.saveLoudnessGain(0)
      }
      bannerMessageFlow.value = if (next) {
        "Car Anti-Whine active: 82% headroom & 3-14 kHz whine cut."
      } else {
        "Car Anti-Whine disabled (full gain output)."
      }
    }
  }

  fun resetEq() {
    selectEqPreset(EqPreset.FLAT)
    setBassBoost(0)
    setLoudnessGain(0)
  }

  // --- UI, Theme, Language & Privacy Settings ---

  fun toggleDarkTheme() {
    val next = if (latestSettings.themeMode == AppThemeMode.LIGHT) {
      AppThemeMode.DARK
    } else {
      AppThemeMode.LIGHT
    }
    setThemeMode(next)
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { prefsRepo.saveThemeMode(mode) }
  }

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch { prefsRepo.saveLanguage(language) }
  }

  fun setTextScale(scale: Float) {
    viewModelScope.launch { prefsRepo.saveTextScale(scale) }
  }

  fun toggleReducedMotion() {
    viewModelScope.launch { prefsRepo.saveReducedMotion(!latestSettings.reducedMotion) }
  }

  fun toggleLowPerformanceMode() {
    viewModelScope.launch { prefsRepo.saveLowPerformanceMode(!latestSettings.lowPerformanceMode) }
  }

  fun toggleLowBandwidthRadio() {
    val next = !latestSettings.lowBandwidthRadio
    viewModelScope.launch {
      prefsRepo.saveLowBandwidthRadio(next)
      refreshRadioDirectory()
    }
  }

  fun clearAllUserData() {
    viewModelScope.launch {
      prefsRepo.clearAllUserData()
      personalApiKeyFlow.value = ""
      bannerMessageFlow.value = "Cleared saved stations, presets, and encrypted broadcast keys."
    }
  }

  fun toggleKeepScreenAwake() {
    val next = !latestSettings.keepScreenAwake
    viewModelScope.launch {
      prefsRepo.saveKeepScreenAwake(next)
      bannerMessageFlow.value = if (next) {
        "Screen will stay awake while driving."
      } else {
        "Normal screen timeout restored."
      }
    }
  }

  fun applyCarCabinSpeakerBoost() {
    val isCarExternal = diagnosticsFlow.value.isExternalCarRoute
    val targetPreset = if (isCarExternal) EqPreset.CAR_CLEAN else EqPreset.HIGHWAY
    val targetBass = if (isCarExternal) 250 else 450
    val targetLoudness = if (isCarExternal) 0 else 650
    val targetAntiWhine = isCarExternal

    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val targetLevels = eqEngine.computePresetLevels(targetPreset, currentBands)
    val updatedBands = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = targetLevels.getOrElse(idx) { 0 })
    }
    eqBandsFlow.value = updatedBands
    playerController.setCleanHeadroom(targetAntiWhine)
    eqEngine.applySettings(
      eqEnabled = true,
      bandLevelsMb = targetLevels,
      bassStrength = targetBass,
      loudnessGainMb = targetLoudness,
      antiWhineActive = targetAntiWhine,
    )
    viewModelScope.launch {
      prefsRepo.saveEqEnabled(true)
      prefsRepo.saveEqConfig(targetPreset, targetLevels)
      prefsRepo.saveBassBoost(targetBass)
      prefsRepo.saveLoudnessGain(targetLoudness)
      prefsRepo.saveAntiWhineEnabled(targetAntiWhine)
      bannerMessageFlow.value = if (isCarExternal) {
        "Car Clean EQ active (Anti-Whine & 0 dB loudness for car audio)."
      } else {
        "Phone Speaker Cabin Boost active (+6.5 dB loudness & Highway EQ)."
      }
    }
  }

  fun setShowDiagnosticsSheet(show: Boolean) {
    if (show) refreshDiagnostics()
    diagnosticsSheetFlow.value = show
  }

  fun setShowConnectionGuideSheet(show: Boolean) {
    if (show) refreshDiagnostics()
    connectionGuideSheetFlow.value = show
  }

  fun setShowUpdateSheet(show: Boolean) {
    updateSheetFlow.value = show
    if (!show && updateResultFlow.value is UpdateCheckResult.Error) {
      updateResultFlow.value = UpdateCheckResult.Idle
    }
  }

  fun checkForUpdates(feedUrl: String) {
    val trimmed = feedUrl.trim()
    viewModelScope.launch {
      prefsRepo.saveUpdateFeedUrl(trimmed)
      updateResultFlow.value = UpdateCheckResult.Checking
      updateResultFlow.value = AppUpdateChecker.checkFeedUrl(
        feedUrl = trimmed,
        currentVersionCode = BuildConfig.VERSION_CODE,
        currentVersionName = BuildConfig.VERSION_NAME,
      )
    }
  }

  fun openStoreForUpdate() {
    AppUpdateChecker.openPlayStore(appContext)
  }

  fun openUpdateDownloadUrl(url: String) {
    val opened = AppUpdateChecker.openUrlInBrowser(appContext, url)
    if (!opened) {
      bannerMessageFlow.value = "Unable to open update link in browser."
    }
  }

  fun clearBannerMessage() {
    bannerMessageFlow.value = null
  }

  private fun snapToRegion(freqMhz: Double, region: FmRegion): Double {
    val clamped = freqMhz.coerceIn(region.minFreqMhz, region.maxFreqMhz)
    val steps = ((clamped - region.minFreqMhz) / region.stepMhz).roundToInt()
    val snapped = region.minFreqMhz + steps * region.stepMhz
    return (snapped * 10.0).roundToInt() / 10.0
  }

  private fun formatFreq(freq: Double): String = String.format(Locale.US, "%.1f", freq)

  override fun onCleared() {
    super.onCleared()
    sleepTimerJob?.cancel()
    radioFetchJob?.cancel()
    deviceScanJob?.cancel()
    unregisterRouteListener?.invoke()
    unregisterMediaObserver?.invoke()
    eqEngine.release()
    playerController.release()
  }
}
