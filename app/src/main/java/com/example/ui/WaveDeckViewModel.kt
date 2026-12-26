package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.BuildConfig
import com.example.R
import com.example.ui.localization.labelRes
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.DeviceMediaScanner
import com.example.audio.EqualizerEngine
import com.example.audio.HardwareDiagnosticsHelper
import com.example.audio.PickedMediaEntry
import com.example.audio.PlaybackProgress
import com.example.audio.PlaybackSnapshot
import com.example.audio.WaveDeckPlayerController
import com.example.data.AppUpdateChecker
import com.example.data.FmTunerResolver
import com.example.data.PersistedSettings
import com.example.data.PersonalBroadcastRepository
import com.example.data.RadioBrowserRepository
import com.example.data.RadioDirectoryResult
import com.example.data.CloudUser
import com.example.data.SecureCredentialStore
import com.example.data.WaveDeckCloud
import com.example.data.TunerAudioSource
import com.example.data.UpdateCheckResult
import com.example.data.WaveDeckPreferencesRepository
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.CustomCloudApp
import com.example.model.CustomEqPreset
import com.example.model.CustomEqPresetOps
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
import com.example.model.QuickSoundMode
import com.example.model.RadioCategory
import com.example.model.RadioStation
import com.example.model.RepeatModeOption
import com.example.model.SpeakerProfile
import com.example.model.UserAccount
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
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
  val tunerFmStations: List<RadioStation> = emptyList(),
  val isLoadingTunerFm: Boolean = false,
  val tunerAudioSource: TunerAudioSource = TunerAudioSource.LIVE_FM,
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
  val deviceAudioCount: Int = 0,
  val deviceVideoCount: Int = 0,
  val activeTrack: MediaTrackItem? = null,
  val activeAudioTrack: MediaTrackItem? = null,
  val activeVideoTrack: MediaTrackItem? = null,
  val effectiveTunerFmPool: List<RadioStation> = emptyList(),
  val tunedFmStation: RadioStation? = null,
  val visibleRadioStations: List<RadioStation> = emptyList(),
  val audioLibraryTracks: List<MediaTrackItem> = emptyList(),
  val videoLibraryTracks: List<MediaTrackItem> = emptyList(),
  val activeCustomEqPresetId: String? = null,
) {
  val activeCustomEqPreset: CustomEqPreset?
    get() = settings.customEqPresets.firstOrNull { it.id == activeCustomEqPresetId }

  /** True when the sliders were changed after the active custom preset was loaded or saved. */
  val activeCustomEqPresetHasUnsavedChanges: Boolean
    get() = activeCustomEqPreset?.let { preset ->
      CustomEqPresetOps.hasUnsavedChanges(
        preset = preset,
        bandLevelsMb = eqBands.map { it.levelMb },
        bassBoost = settings.bassBoostStrength,
        warmthBoost = settings.warmthBoostPct,
        clarityBoost = settings.clarityBoostPct,
        virtualizerStrength = settings.virtualizerStrength,
        loudnessGainMb = settings.loudnessGainMb,
        speakerProfile = settings.speakerProfile,
      )
    } ?: false

  val isAudioPlaying: Boolean
    get() = playback.isPlaying && activeTrack?.isVideo == false && activeTrack?.isLiveRadio == false

  val isVideoPlaying: Boolean
    get() = playback.isPlaying && activeTrack?.isVideo == true

  val isTunerPlaying: Boolean
    get() = when (tunerAudioSource) {
      TunerAudioSource.LIVE_FM ->
        (playback.isPlaying || playback.isReconnecting) && activeTrack?.isLiveRadio == true
      TunerAudioSource.DECK_AUDIO -> isAudioPlaying
    }
}

class WaveDeckViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext

  /** Context for user-facing text, in the app's current language. */
  private val text: android.content.Context
    get() = com.example.ui.localization.AppLocale.localized(appContext)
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
  private val activeCustomEqPresetIdFlow = MutableStateFlow<String?>(null)
  private val dspAttachedFlow = MutableStateFlow(false)
  private val diagnosticsFlow = MutableStateFlow(
    HardwareDiagnostics(
      hasInternalFmTransmitter = false,
      activeOutputLabel = "Phone Speaker",
      outputRouteType = "Speaker",
      audioSampleRateHz = 48000,
      bufferFrames = 256,
      lowLatencySupported = false,
    ),
  )
  private val compatibilityReportFlow = MutableStateFlow<DeviceCompatibilityReport?>(null)
  private val fullscreenFlow = MutableStateFlow(false)
  private val diagnosticsSheetFlow = MutableStateFlow(false)
  private val connectionGuideSheetFlow = MutableStateFlow(false)
  private val updateSheetFlow = MutableStateFlow(false)
  private val updateResultFlow = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
  private val updatePromptFlow = MutableStateFlow<UpdateCheckResult.UpdateAvailable?>(null)

  /** Newer release found by the automatic launch check; drives the "Update available" popup. */
  val updatePrompt: StateFlow<UpdateCheckResult.UpdateAvailable?> = updatePromptFlow
  private val bannerMessageFlow = MutableStateFlow<String?>(null)

  /** True once this session's cloud presets have been merged in; uploads wait for it. */
  @Volatile
  private var cloudSyncReady = false

  private val radioDirectoryResultFlow = MutableStateFlow<RadioDirectoryResult>(RadioDirectoryResult.Loading)
  private val radioCategoryFlow = MutableStateFlow(RadioCategory.TRENDING)
  private val radioCountryCodeFlow = MutableStateFlow<String?>(null)
  private val radioSearchQueryFlow = MutableStateFlow("")
  private val activeRadioStationFlow = MutableStateFlow<RadioStation?>(null)
  private val tunerFmStationsFlow = MutableStateFlow<List<RadioStation>>(emptyList())
  private val isLoadingTunerFmFlow = MutableStateFlow(false)
  private val tunerAudioSourceFlow = MutableStateFlow(TunerAudioSource.LIVE_FM)
  private val selectedStereoFlow = MutableStateFlow(VehicleStereoType.FM_ONLY)
  private val personalStatusFlow = MutableStateFlow(PersonalStationLiveStatus())
  private val personalApiKeyFlow = MutableStateFlow("")

  private val builtInTracks: List<MediaTrackItem> = buildBuiltInTracks(appContext.packageName)
  private val tunerStationsCache = mutableMapOf<FmRegion, List<RadioStation>>()
  private val sessionUnreachableFmIds = mutableSetOf<String>()
  private var consecutiveFmFailovers = 0
  private var latestSettings = PersistedSettings()
  private var lastSyncedFolderUris: Set<String>? = null
  private var lastSyncedPickedEntries: List<PickedMediaEntry>? = null
  private var unregisterRouteListener: (() -> Unit)? = null
  private var unregisterMediaObserver: (() -> Unit)? = null
  private var sleepTimerJob: Job? = null
  private var radioFetchJob: Job? = null
  private var tunerFetchJob: Job? = null
  private var dialRetuneJob: Job? = null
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
    onStreamUnreachable = { failedTrack ->
      handleStreamUnreachable(failedTrack)
    },
    createAudioProcessor = { eqEngine.createAudioProcessor() },
  )

  val playbackProgress: StateFlow<PlaybackProgress> = playerController.progress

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
    val tunerStations: List<RadioStation>,
    val isLoadingTuner: Boolean,
    val tunerSource: TunerAudioSource,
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
      tunerStations = emptyList(),
      isLoadingTuner = false,
      tunerSource = TunerAudioSource.LIVE_FM,
      stereoType = VehicleStereoType.FM_ONLY,
      personalStatus = PersonalStationLiveStatus(),
      apiKey = "",
      report = null,
    )
  }

  private val tunerUiFlow = combine(
    tunerFmStationsFlow,
    isLoadingTunerFmFlow,
    tunerAudioSourceFlow,
  ) { stations, loading, source ->
    Triple(stations, loading, source)
  }

  private val radioPart2Flow = combine(
    radioPart1Flow,
    tunerUiFlow,
  ) { part1, tunerTriple ->
    part1.copy(
      tunerStations = tunerTriple.first,
      isLoadingTuner = tunerTriple.second,
      tunerSource = tunerTriple.third,
    )
  }

  private val radioAndWizardFlow = combine(
    radioPart2Flow,
    selectedStereoFlow,
    personalStatusFlow,
    personalApiKeyFlow,
    compatibilityReportFlow,
  ) { part2, stereo, personalStatus, apiKey, report ->
    part2.copy(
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
    val activeCustomEqPresetId: String? = null,
  )

  private val playbackVisualFlagsFlow = combine(
    eqBandsFlow,
    dspAttachedFlow,
    fullscreenFlow,
    hasAudioPermissionFlow,
    activeCustomEqPresetIdFlow,
  ) { bands, dsp, fs, hasPerm, customId ->
    PlaybackVisualFlags(
      bands = bands,
      isDspAttached = dsp,
      isFullscreen = fs,
      hasAudioPermission = hasPerm,
      activeCustomEqPresetId = customId,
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
    val tracks = base.tracks
    val settings = base.settings

    val devAudioCount = tracks.count { !it.isVideo && !it.isLiveRadio && it.isDeviceFile }
    val devVideoCount = tracks.count { it.isVideo && it.isDeviceFile }
    val activeTrack = tracks.firstOrNull { it.id == base.activeTrackId } ?: tracks.firstOrNull()
    val activeAudio = tracks.firstOrNull {
      !it.isVideo && !it.isLiveRadio && it.id == videoState.lastAudioId
    } ?: tracks.firstOrNull { !it.isVideo && !it.isLiveRadio }
    val activeVideo = tracks.firstOrNull {
      it.isVideo && it.id == videoState.lastVideoId
    } ?: tracks.firstOrNull { it.isVideo }

    val broken = settings.brokenStationIds
    val dirStations = (radioState.dirResult as? RadioDirectoryResult.Success)?.stations
      .orEmpty()
      .filterNot { broken.contains(it.stationUuid) }

    val fmPool = radioState.tunerStations
      .filterNot { broken.contains(it.stationUuid) }
      .ifEmpty { dirStations }
      .ifEmpty {
        (settings.favoriteRadioStations + settings.recentRadioStations)
          .distinctBy { it.stationUuid }
          .filterNot { broken.contains(it.stationUuid) }
      }

    val resolvedFm = FmTunerResolver.resolveStationForFrequency(
      frequencyMhz = settings.frequencyMhz,
      region = settings.region,
      presets = settings.presets,
      stationPool = fmPool,
    )

    val visibleRadios = run {
      val baseRadios = when (radioState.category) {
        RadioCategory.FAVORITES -> settings.favoriteRadioStations
        RadioCategory.RECENT -> settings.recentRadioStations
        else -> dirStations
      }.filterNot { broken.contains(it.stationUuid) }

      val q = radioState.searchQuery.trim()
      if (q.isEmpty() ||
        (radioState.category != RadioCategory.FAVORITES && radioState.category != RadioCategory.RECENT)
      ) {
        baseRadios
      } else {
        baseRadios.filter {
          it.name.contains(q, ignoreCase = true) ||
            it.country.contains(q, ignoreCase = true) ||
            it.language.contains(q, ignoreCase = true) ||
            it.tags.contains(q, ignoreCase = true)
        }
      }
    }

    val audioLib = run {
      val baseAudio = tracks.filter { !it.isVideo && !it.isLiveRadio }
      val filtered = when (extra.filter) {
        MediaFilter.FAVORITES -> baseAudio.filter { settings.favoriteTrackIds.contains(it.id) }
        MediaFilter.DEVICE -> baseAudio.filter { it.isDeviceFile }
        else -> baseAudio
      }
      val q = extra.searchQuery.trim()
      if (q.isEmpty()) filtered else filtered.filter {
        it.title.contains(q, ignoreCase = true) ||
          it.artist.contains(q, ignoreCase = true) ||
          it.album.contains(q, ignoreCase = true) ||
          it.genre.contains(q, ignoreCase = true)
      }
    }

    val videoLib = run {
      val baseVideo = tracks.filter { it.isVideo }
      val filtered = when (videoState.videoFilter) {
        VideoFilter.FAVORITES -> baseVideo.filter { settings.favoriteTrackIds.contains(it.id) }
        VideoFilter.DEVICE -> baseVideo.filter { it.isDeviceFile }
        VideoFilter.ALL -> baseVideo
      }
      val q = videoState.videoSearchQuery.trim()
      if (q.isEmpty()) filtered else filtered.filter {
        it.title.contains(q, ignoreCase = true) ||
          it.artist.contains(q, ignoreCase = true) ||
          it.album.contains(q, ignoreCase = true) ||
          it.genre.contains(q, ignoreCase = true)
      }
    }

    base.copy(
      eqBands = visualFlags.bands,
      isDspAttached = visualFlags.isDspAttached,
      isVideoFullscreen = visualFlags.isFullscreen,
      hasAudioPermission = visualFlags.hasAudioPermission,
      activeCustomEqPresetId = visualFlags.activeCustomEqPresetId,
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
      tunerFmStations = radioState.tunerStations,
      isLoadingTunerFm = radioState.isLoadingTuner,
      tunerAudioSource = radioState.tunerSource,
      selectedVehicleStereo = radioState.stereoType,
      personalStationStatus = radioState.personalStatus,
      savedPersonalApiKey = radioState.apiKey,
      compatibilityReport = radioState.report,
      deviceAudioCount = devAudioCount,
      deviceVideoCount = devVideoCount,
      activeTrack = activeTrack,
      activeAudioTrack = activeAudio,
      activeVideoTrack = activeVideo,
      effectiveTunerFmPool = fmPool,
      tunedFmStation = resolvedFm,
      visibleRadioStations = visibleRadios,
      audioLibraryTracks = audioLib,
      videoLibraryTracks = videoLib,
    )
  }.flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = WaveDeckUiState(
      diagnostics = diagnosticsFlow.value,
      compatibilityReport = compatibilityReportFlow.value,
      eqBands = eqEngine.readBands(emptyList()),
      hasAudioPermission = hasAudioPermissionFlow.value,
      tracks = builtInTracks,
      activeTrackId = builtInTracks.firstOrNull { !it.isVideo }?.id,
      lastAudioTrackId = builtInTracks.firstOrNull { !it.isVideo }?.id,
      lastVideoTrackId = builtInTracks.firstOrNull { it.isVideo }?.id,
      activeTrack = builtInTracks.firstOrNull { !it.isVideo },
      activeAudioTrack = builtInTracks.firstOrNull { !it.isVideo },
      activeVideoTrack = builtInTracks.firstOrNull { it.isVideo },
      audioLibraryTracks = builtInTracks.filter { !it.isVideo && !it.isLiveRadio },
      videoLibraryTracks = builtInTracks.filter { it.isVideo },
    ),
  )

  init {
    autoCheckForUpdateOnLaunch()
    observeCloudAccount()
    tracksFlow.value = builtInTracks
    val firstAudio = builtInTracks.first { !it.isVideo }
    val firstVideo = builtInTracks.first { it.isVideo }
    activeTrackIdFlow.value = firstAudio.id
    lastAudioTrackIdFlow.value = firstAudio.id
    lastVideoTrackIdFlow.value = firstVideo.id

    CloudWebPlaybackManager.onCloudMediaStarted = {
      if (playerController.snapshot.value.isPlaying) {
        playerController.pause()
      }
    }

    unregisterRouteListener = HardwareDiagnosticsHelper.registerRouteListener(appContext) { updated ->
      diagnosticsFlow.value = updated
      viewModelScope.launch(Dispatchers.Default) {
        compatibilityReportFlow.value = HardwareDiagnosticsHelper.buildCompatibilityReport(text)
      }
      applyDspAndHeadroom(latestSettings, updated)
    }

    unregisterMediaObserver = DeviceMediaScanner.registerMediaObserver(appContext) {
      scheduleDeviceMediaRefresh()
    }

    // Defer hardware inspection & initial player warm-up past first Compose frame
    viewModelScope.launch {
      yield()
      playerController.loadAndPlay(
        track = firstAudio,
        lowLatency = latestSettings.lowLatencyMode,
        autoPlay = false,
      )
      val diagAndReport = withContext(Dispatchers.Default) {
        val diag = HardwareDiagnosticsHelper.inspect(text)
        val report = HardwareDiagnosticsHelper.buildCompatibilityReport(text)
        val secret = SecureCredentialStore.readSecret(appContext, "personal_broadcast_api_key")
        Triple(diag, report, secret)
      }
      diagnosticsFlow.value = diagAndReport.first
      compatibilityReportFlow.value = diagAndReport.second
      personalApiKeyFlow.value = diagAndReport.third
    }

    // Warm FM & Radio caches immediately off the main thread for instant playback readiness
    viewModelScope.launch(Dispatchers.IO) {
      val initialRegion = latestSettings.region
      val cacheKey = tunerCacheKey(initialRegion, latestSettings.lowBandwidthRadio)
      val cachedFm = RadioBrowserRepository.loadCachedStations(
        context = appContext,
        cacheKey = cacheKey,
        lowBandwidthMode = latestSettings.lowBandwidthRadio,
      )
      if (cachedFm.isNotEmpty() && tunerFmStationsFlow.value.isEmpty()) {
        tunerStationsCache[initialRegion] = cachedFm
        tunerFmStationsFlow.value = cachedFm
      }
      val dirCacheKey = radioCacheKey("", RadioCategory.TRENDING, null, latestSettings.lowBandwidthRadio)
      val cachedDir = RadioBrowserRepository.loadCachedStations(
        context = appContext,
        cacheKey = dirCacheKey,
        lowBandwidthMode = latestSettings.lowBandwidthRadio,
      )
      if (cachedDir.isNotEmpty() && radioDirectoryResultFlow.value is RadioDirectoryResult.Loading) {
        radioDirectoryResultFlow.value = RadioDirectoryResult.Success(cachedDir, "Cached")
      }
    }

    viewModelScope.launch {
      prefsRepo.settingsFlow.collect { settings ->
        latestSettings = settings
        CloudWebPlaybackManager.setBackgroundPlayEnabled(appContext, settings.cloudBackgroundPlayEnabled)
        playerController.setRepeatOneMode(settings.repeatMode == RepeatModeOption.ONE)
        playerController.setPlaybackSpeed(settings.playbackSpeed)
        applyDspAndHeadroom(settings, diagnosticsFlow.value)
        if (activeCustomEqPresetIdFlow.value == null && settings.eqPreset == EqPreset.CUSTOM && settings.activeCustomEqPresetId != null) {
          activeCustomEqPresetIdFlow.value = settings.activeCustomEqPresetId
        }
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
    refreshTunerFmStations(latestSettings.region)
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
        bannerMessageFlow.value = text.getString(R.string.mobile_scan_complete_songs_videos_found, result.audioTracks.size.toString(), result.videoTracks.size.toString())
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
      bannerMessageFlow.value = text.getString(R.string.folder_synced_mobile_songs_mobile_videos, result.audioTracks.size.toString(), result.videoTracks.size.toString())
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
          ?: if (isVideo) text.getString(R.string.mobile_video, index + 1) else text.getString(R.string.mobile_audio, index + 1),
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
      bannerMessageFlow.value = text.getString(if (isVideo) R.string.added_videos_from_mobile else R.string.added_audio_from_mobile, uris.size.toString())
    }
  }

  fun getPlayer(): ExoPlayer = playerController.getOrCreatePlayer(latestSettings.lowLatencyMode)

  private var shownLanguage: String? = null

  /** The activity reports its language; after a switch, rebuild texts the view model keeps. */
  fun onLanguageShown(language: String) {
    val previous = shownLanguage
    shownLanguage = language
    if (previous != null && previous != language) {
      refreshDiagnostics()
      refreshDeviceMedia(showBanner = false)
    }
  }

  fun refreshDiagnostics() {
    val updated = HardwareDiagnosticsHelper.inspect(text)
    diagnosticsFlow.value = updated
    compatibilityReportFlow.value = HardwareDiagnosticsHelper.buildCompatibilityReport(text)
    applyDspAndHeadroom(latestSettings, updated)
  }

  private fun needsCleanHeadroom(
    settings: PersistedSettings,
    isExternalCarRoute: Boolean,
  ): Boolean {
    return settings.antiWhineEnabled ||
      isExternalCarRoute ||
      settings.speakerProfile == SpeakerProfile.OLD_LOW_SPEAKER ||
      (settings.bassGuardEnabled && settings.bassBoostStrength >= 600)
  }

  private fun applyDspAndHeadroom(
    settings: PersistedSettings,
    diagnostics: HardwareDiagnostics,
  ) {
    val antiWhineActive = settings.antiWhineEnabled
    playerController.setCleanHeadroom(needsCleanHeadroom(settings, diagnostics.isExternalCarRoute))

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
    eqEngine.setSpatial8d(settings.spatial8dEnabled, settings.spatial8dPeriodSec, settings.spatial8dDepthPct)
    eqEngine.applySettingsAsync(
      eqEnabled = settings.eqEnabled,
      bandLevelsMb = initialBands.map { it.levelMb },
      bassStrength = settings.bassBoostStrength,
      loudnessGainMb = settings.loudnessGainMb,
      antiWhineActive = antiWhineActive,
      speakerProfile = settings.speakerProfile,
      virtualizerStrength = settings.virtualizerStrength,
      warmthBoostPct = settings.warmthBoostPct,
      clarityBoostPct = settings.clarityBoostPct,
      bassGuardEnabled = settings.bassGuardEnabled,
    )
  }

  private fun attachEqualizer(audioSessionId: Int) {
    val snapshotSettings = latestSettings
    val isCarRoute = diagnosticsFlow.value.isExternalCarRoute
    val antiWhineActive = snapshotSettings.antiWhineEnabled
    playerController.setCleanHeadroom(needsCleanHeadroom(snapshotSettings, isCarRoute))

    viewModelScope.launch(Dispatchers.Default) {
      val currentLevels = if (snapshotSettings.eqBandLevelsMb.isNotEmpty()) {
        snapshotSettings.eqBandLevelsMb
      } else {
        val template = eqEngine.readBands(emptyList())
        eqEngine.computePresetLevels(snapshotSettings.eqPreset, template)
      }
      val attachedBands = eqEngine.attachToAudioSession(
        audioSessionId = audioSessionId,
        eqEnabled = snapshotSettings.eqEnabled,
        bandLevelsMb = currentLevels,
        bassStrength = snapshotSettings.bassBoostStrength,
        loudnessGainMb = snapshotSettings.loudnessGainMb,
        antiWhineActive = antiWhineActive,
        speakerProfile = snapshotSettings.speakerProfile,
        virtualizerStrength = snapshotSettings.virtualizerStrength,
        warmthBoostPct = snapshotSettings.warmthBoostPct,
        clarityBoostPct = snapshotSettings.clarityBoostPct,
        bassGuardEnabled = snapshotSettings.bassGuardEnabled,
      )
      eqBandsFlow.value = attachedBands
      dspAttachedFlow.value = eqEngine.isDspAttached
    }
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

  private fun radioCacheKey(
    query: String,
    category: RadioCategory,
    countryCode: String?,
    lowBandwidth: Boolean,
  ): String = "dir_${category.name}_${countryCode.orEmpty()}_${lowBandwidth}_${query.trim().lowercase()}"

  private fun tunerCacheKey(region: FmRegion, lowBandwidth: Boolean): String =
    "tuner_${region.name}_$lowBandwidth"

  private suspend fun executeRadioFetch() {
    val query = radioSearchQueryFlow.value
    val category = radioCategoryFlow.value
    val countryCode = radioCountryCodeFlow.value
    val lowBw = latestSettings.lowBandwidthRadio
    val cacheKey = if (query.isBlank() &&
      category != RadioCategory.FAVORITES &&
      category != RadioCategory.RECENT
    ) {
      radioCacheKey(query, category, countryCode, lowBw)
    } else {
      null
    }

    if (cacheKey != null) {
      val cached = withContext(Dispatchers.IO) {
        RadioBrowserRepository.loadCachedStations(appContext, cacheKey, lowBw)
      }
      if (cached.isNotEmpty()) {
        radioDirectoryResultFlow.value = RadioDirectoryResult.Success(cached, "Cached")
      } else {
        radioDirectoryResultFlow.value = RadioDirectoryResult.Loading
      }
    } else {
      radioDirectoryResultFlow.value = RadioDirectoryResult.Loading
    }

    val result = RadioBrowserRepository.fetchStations(
      query = query,
      category = category,
      countryCodeOverride = countryCode,
      lowBandwidthMode = lowBw,
      cacheContext = if (cacheKey != null) appContext else null,
      cacheKey = cacheKey,
    )
    if (result is RadioDirectoryResult.Success ||
      radioDirectoryResultFlow.value !is RadioDirectoryResult.Success
    ) {
      radioDirectoryResultFlow.value = result
    }
  }

  fun playRadioStation(station: RadioStation) {
    if (!SecureCredentialStore.isValidStreamUrl(station.streamUrl)) {
      bannerMessageFlow.value = text.getString(R.string.invalid_radio_stream_url)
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
    val shareText = text.getString(R.string.listen_to_on_wavedeck, station.name, station.country, station.streamUrl)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, station.name)
      putExtra(Intent.EXTRA_TEXT, shareText)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(intent, text.getString(R.string.share_radio_station)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      appContext.startActivity(chooser)
    } catch (_: Throwable) {
      bannerMessageFlow.value = text.getString(R.string.no_share_app_available)
    }
  }

  fun reportBrokenRadioStation(station: RadioStation) {
    val updated = latestSettings.brokenStationIds + station.stationUuid
    viewModelScope.launch {
      prefsRepo.saveBrokenStationIds(updated)
      bannerMessageFlow.value = text.getString(R.string.flagged_as_broken_and_hid_it, station.name)
    }
  }

  // --- Personal 24/7 Station Controls ---

  fun savePersonalStation(config: PersonalStationConfig, apiKey: String) {
    SecureCredentialStore.saveSecret(appContext, "personal_broadcast_api_key", apiKey)
    personalApiKeyFlow.value = apiKey
    viewModelScope.launch {
      prefsRepo.savePersonalStation(config)
      bannerMessageFlow.value = text.getString(R.string.saved_personal_24_7_station_settings)
    }
  }

  fun checkPersonalStationStatus() {
    val cfg = latestSettings.personalStation
    val apiKey = SecureCredentialStore.readSecret(appContext, "personal_broadcast_api_key")
    viewModelScope.launch {
      personalStatusFlow.value = personalStatusFlow.value.copy(
        isChecking = true,
        message = text.getString(R.string.checking_server, cfg.serverType.label),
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
      name = cfg.stationName.ifBlank { text.getString(R.string.my_24_7_station) },
      country = if (cfg.isPublic) text.getString(R.string.public_broadcast) else text.getString(R.string.private_stream),
      countryCode = "",
      language = text.getString(R.string.personal),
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

  private fun refreshTunerFmStations(region: FmRegion, forceRefresh: Boolean = false) {
    tunerFetchJob?.cancel()
    tunerFetchJob = viewModelScope.launch {
      fetchTunerFmStations(region = region, forceRefresh = forceRefresh, refreshSilentlyIfCached = !forceRefresh)
    }
  }

  private suspend fun fetchTunerFmStations(
    region: FmRegion,
    forceRefresh: Boolean = false,
    refreshSilentlyIfCached: Boolean = false,
  ): List<RadioStation> {
    val lowBw = latestSettings.lowBandwidthRadio
    val cacheKey = tunerCacheKey(region, lowBw)
    var hadCachedStations = false
    if (!forceRefresh) {
      val cached = tunerStationsCache[region]
      if (!cached.isNullOrEmpty()) {
        tunerFmStationsFlow.value = cached
        if (!refreshSilentlyIfCached) return cached
        hadCachedStations = true
      } else {
        val diskCached = withContext(Dispatchers.IO) {
          RadioBrowserRepository.loadCachedStations(appContext, cacheKey, lowBw)
        }
        if (diskCached.isNotEmpty()) {
          tunerStationsCache[region] = diskCached
          tunerFmStationsFlow.value = diskCached
          if (!refreshSilentlyIfCached) return diskCached
          hadCachedStations = true
        }
      }
    }

    if (!hadCachedStations && tunerFmStationsFlow.value.isEmpty()) {
      isLoadingTunerFmFlow.value = true
    }
    return try {
      val countryCode = FmTunerResolver.countryCodeForRegion(region)
      val category = if (region == FmRegion.SAUDI_ARABIA) {
        RadioCategory.SAUDI_ARABIA
      } else {
        RadioCategory.TRENDING
      }
      var result = RadioBrowserRepository.fetchStations(
        query = "",
        category = category,
        countryCodeOverride = countryCode,
        lowBandwidthMode = lowBw,
        cacheContext = appContext,
        cacheKey = cacheKey,
      )
      val broken = latestSettings.brokenStationIds + sessionUnreachableFmIds
      var stations = (result as? RadioDirectoryResult.Success)?.stations
        .orEmpty()
        .filterNot { broken.contains(it.stationUuid) }

      if (stations.isEmpty() && countryCode != null) {
        result = RadioBrowserRepository.fetchStations(
          query = "",
          category = RadioCategory.TRENDING,
          countryCodeOverride = null,
          lowBandwidthMode = lowBw,
          cacheContext = appContext,
          cacheKey = cacheKey,
        )
        stations = (result as? RadioDirectoryResult.Success)?.stations
          .orEmpty()
          .filterNot { broken.contains(it.stationUuid) }
      }

      if (stations.isNotEmpty()) {
        tunerStationsCache[region] = stations
        tunerFmStationsFlow.value = stations
      }
      stations.ifEmpty { tunerStationsCache[region].orEmpty() }
    } finally {
      isLoadingTunerFmFlow.value = false
    }
  }

  private fun resolveEffectiveFmPool(poolOverride: List<RadioStation>? = null): List<RadioStation> {
    val broken = latestSettings.brokenStationIds + sessionUnreachableFmIds
    val primary = (poolOverride ?: tunerFmStationsFlow.value).filterNot { broken.contains(it.stationUuid) }
    if (primary.isNotEmpty()) return primary
    val dirStations = (radioDirectoryResultFlow.value as? RadioDirectoryResult.Success)?.stations
      .orEmpty()
      .filterNot { broken.contains(it.stationUuid) }
    if (dirStations.isNotEmpty()) return dirStations
    return (latestSettings.favoriteRadioStations + latestSettings.recentRadioStations)
      .distinctBy { it.stationUuid }
      .filterNot { broken.contains(it.stationUuid) }
  }

  private fun handleStreamUnreachable(failedTrack: MediaTrackItem): Boolean {
    if (!failedTrack.isLiveRadio) return false
    val failedUuid = failedTrack.id.removePrefix("radio_")
    sessionUnreachableFmIds.add(failedUuid)
    if (tunerAudioSourceFlow.value != TunerAudioSource.LIVE_FM) return false
    if (consecutiveFmFailovers >= 3) {
      consecutiveFmFailovers = 0
      return false
    }
    val remaining = resolveEffectiveFmPool().filterNot { it.stationUuid == failedUuid }
    if (remaining.isEmpty()) return false
    consecutiveFmFailovers += 1
    val nextStation = FmTunerResolver.resolveStationForFrequency(
      frequencyMhz = latestSettings.frequencyMhz,
      region = latestSettings.region,
      presets = latestSettings.presets,
      stationPool = remaining,
    ) ?: remaining.first()
    playFmStationOnFrequency(nextStation, latestSettings.frequencyMhz)
    return true
  }

  private fun playFmStationOnFrequency(station: RadioStation, frequencyMhz: Double) {
    if (!SecureCredentialStore.isValidStreamUrl(station.streamUrl)) {
      bannerMessageFlow.value = text.getString(R.string.invalid_fm_radio_stream_url)
      return
    }
    consecutiveFmFailovers = 0
    activeRadioStationFlow.value = station
    val track = station.toMediaTrackItem().copy(
      subtitle = "${formatFreq(frequencyMhz)} MHz FM · ${station.country.ifBlank { text.getString(R.string.tuner_audio_source_label_live_fm) }}",
    )
    customStreamTracksFlow.update { current ->
      val withoutOld = current.filterNot { it.id == track.id }
      listOf(track) + withoutOld
    }
    rebuildTrackList()
    selectTrack(track, autoPlay = true)

    val recent = listOf(station) + latestSettings.recentRadioStations.filterNot {
      it.stationUuid == station.stationUuid
    }
    viewModelScope.launch(Dispatchers.IO) {
      prefsRepo.saveRecentRadioStations(recent.take(20))
      RadioBrowserRepository.registerStationClick(station.stationUuid)
    }
  }

  private fun playResolvedFmOrFallback(
    frequencyMhz: Double,
    region: FmRegion = latestSettings.region,
    presets: List<FmPresetSlot> = latestSettings.presets,
    poolOverride: List<RadioStation>? = null,
    allowFetchIfEmpty: Boolean = true,
  ) {
    val pool = resolveEffectiveFmPool(poolOverride)
    val resolved = FmTunerResolver.resolveStationForFrequency(
      frequencyMhz = frequencyMhz,
      region = region,
      presets = presets,
      stationPool = pool,
    )
    if (resolved != null) {
      val currentTrack = uiState.value.activeTrack
      if (currentTrack?.id == "radio_${resolved.stationUuid}" &&
        playerController.snapshot.value.errorMessage == null &&
        playerController.snapshot.value.isPlaying
      ) {
        return
      }
      playFmStationOnFrequency(resolved, frequencyMhz)
      return
    }

    if (allowFetchIfEmpty) {
      tunerFetchJob?.cancel()
      tunerFetchJob = viewModelScope.launch {
        val fetched = fetchTunerFmStations(region = region, forceRefresh = true)
        val afterPool = resolveEffectiveFmPool(fetched)
        val stationAfterFetch = FmTunerResolver.resolveStationForFrequency(
          frequencyMhz = frequencyMhz,
          region = region,
          presets = presets,
          stationPool = afterPool,
        )
        if (stationAfterFetch != null) {
          playFmStationOnFrequency(stationAfterFetch, frequencyMhz)
        } else {
          val fallbackAudio = uiState.value.activeAudioTrack
          if (fallbackAudio != null) {
            selectTrack(fallbackAudio, autoPlay = true)
            bannerMessageFlow.value = text.getString(R.string.offline_playing_on_mhz, fallbackAudio.title, formatFreq(frequencyMhz))
          } else {
            bannerMessageFlow.value = text.getString(R.string.no_internet_connection_to_stream_live)
          }
        }
      }
    } else {
      val fallbackAudio = uiState.value.activeAudioTrack
      if (fallbackAudio != null) {
        selectTrack(fallbackAudio, autoPlay = true)
        bannerMessageFlow.value = text.getString(R.string.offline_playing_on_mhz, fallbackAudio.title, formatFreq(frequencyMhz))
      }
    }
  }

  private fun scheduleFmRetuneIfPlaying(frequencyMhz: Double, region: FmRegion = latestSettings.region) {
    if (tunerAudioSourceFlow.value != TunerAudioSource.LIVE_FM) return
    val isFmActive = (playerController.snapshot.value.isPlaying ||
      playerController.snapshot.value.isBuffering ||
      playerController.snapshot.value.isReconnecting) &&
      uiState.value.activeTrack?.isLiveRadio == true
    if (!isFmActive) return

    dialRetuneJob?.cancel()
    dialRetuneJob = viewModelScope.launch {
      delay(240L)
      playResolvedFmOrFallback(
        frequencyMhz = frequencyMhz,
        region = region,
        presets = latestSettings.presets,
      )
    }
  }

  fun setTunerAudioSource(source: TunerAudioSource) {
    if (tunerAudioSourceFlow.value == source) return
    tunerAudioSourceFlow.value = source
    val wasPlaying = playerController.snapshot.value.isPlaying ||
      playerController.snapshot.value.isBuffering ||
      playerController.snapshot.value.isReconnecting
    if (wasPlaying) {
      when (source) {
        TunerAudioSource.LIVE_FM -> playResolvedFmOrFallback(latestSettings.frequencyMhz)
        TunerAudioSource.DECK_AUDIO -> {
          val target = uiState.value.activeAudioTrack ?: return
          selectTrack(target, autoPlay = true)
        }
      }
    }
  }

  fun toggleTunerPlayback() {
    when (tunerAudioSourceFlow.value) {
      TunerAudioSource.DECK_AUDIO -> toggleAudioPlayPause()
      TunerAudioSource.LIVE_FM -> {
        val snap = playerController.snapshot.value
        val active = uiState.value.activeTrack
        if ((snap.isPlaying || snap.isReconnecting) && active?.isLiveRadio == true) {
          dialRetuneJob?.cancel()
          playerController.pause()
          return
        }
        CloudWebPlaybackManager.pauseMediaPlayback()
        val targetStation = FmTunerResolver.resolveStationForFrequency(
          frequencyMhz = latestSettings.frequencyMhz,
          region = latestSettings.region,
          presets = latestSettings.presets,
          stationPool = resolveEffectiveFmPool(),
        )
        if (targetStation != null &&
          active?.id == "radio_${targetStation.stationUuid}" &&
          snap.errorMessage == null
        ) {
          playerController.togglePlayPause()
        } else {
          playResolvedFmOrFallback(latestSettings.frequencyMhz)
        }
      }
    }
  }

  fun stepFrequency(steps: Int) {
    val region = latestSettings.region
    val next = snapToRegion(latestSettings.frequencyMhz + steps * region.stepMhz, region)
    viewModelScope.launch { prefsRepo.saveFrequency(next) }
    scheduleFmRetuneIfPlaying(next, region)
  }

  fun setFrequency(freqMhz: Double) {
    val region = latestSettings.region
    val snapped = snapToRegion(freqMhz, region)
    viewModelScope.launch { prefsRepo.saveFrequency(snapped) }
    scheduleFmRetuneIfPlaying(snapped, region)
  }

  fun setRegion(region: FmRegion) {
    val snapped = snapToRegion(latestSettings.frequencyMhz, region)
    val shouldRetune = tunerAudioSourceFlow.value == TunerAudioSource.LIVE_FM &&
      (playerController.snapshot.value.isPlaying ||
        playerController.snapshot.value.isBuffering ||
        playerController.snapshot.value.isReconnecting) &&
      uiState.value.activeTrack?.isLiveRadio == true

    viewModelScope.launch {
      prefsRepo.saveRegion(region)
      prefsRepo.saveFrequency(snapped)
      val stations = fetchTunerFmStations(region = region)
      if (shouldRetune) {
        playResolvedFmOrFallback(
          frequencyMhz = snapped,
          region = region,
          presets = latestSettings.presets,
          poolOverride = stations,
          allowFetchIfEmpty = false,
        )
      }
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
    bannerMessageFlow.value = text.getString(R.string.tuned_to_mhz_clear_slot, formatFreq(next))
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
    tunerAudioSourceFlow.value = TunerAudioSource.LIVE_FM
    viewModelScope.launch {
      prefsRepo.saveRegion(FmRegion.SAUDI_ARABIA)
      prefsRepo.savePresets(ksaPresets)
      prefsRepo.saveFrequency(102.0)
      val stations = fetchTunerFmStations(region = FmRegion.SAUDI_ARABIA)
      playResolvedFmOrFallback(
        frequencyMhz = 102.0,
        region = FmRegion.SAUDI_ARABIA,
        presets = ksaPresets,
        poolOverride = stations,
        allowFetchIfEmpty = false,
      )
      bannerMessageFlow.value = text.getString(R.string.loaded_saudi_arabia_fm_stations_tuned)
    }
  }

  fun recallPreset(slot: FmPresetSlot) {
    val snapped = snapToRegion(slot.frequencyMhz, latestSettings.region)
    viewModelScope.launch { prefsRepo.saveFrequency(snapped) }
    if (tunerAudioSourceFlow.value == TunerAudioSource.LIVE_FM) {
      CloudWebPlaybackManager.pauseMediaPlayback()
      playResolvedFmOrFallback(
        frequencyMhz = snapped,
        region = latestSettings.region,
        presets = latestSettings.presets,
      )
    } else if (!playerController.snapshot.value.isPlaying) {
      toggleAudioPlayPause()
    }
  }

  fun saveCurrentToPreset(slotIndex: Int) {
    val currentFreq = latestSettings.frequencyMhz
    val tunedName = uiState.value.tunedFmStation?.name
      ?.trim()
      ?.takeIf { it.isNotBlank() }
      ?.take(14)
    val updated = latestSettings.presets.map { slot ->
      if (slot.slotIndex == slotIndex) {
        slot.copy(
          frequencyMhz = currentFreq,
          stationLabel = tunedName ?: slot.stationLabel,
        )
      } else {
        slot
      }
    }
    viewModelScope.launch {
      prefsRepo.savePresets(updated)
      bannerMessageFlow.value = text.getString(R.string.saved_mhz_to_preset, formatFreq(currentFreq), (slotIndex + 1).toString())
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
        bannerMessageFlow.value = text.getString(R.string.sleep_timer_finished_playback_paused)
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
      title = Uri.parse(trimmed).lastPathSegment?.takeIf { it.isNotBlank() } ?: text.getString(R.string.network_stream),
      subtitle = trimmed,
      uriString = trimmed,
      isVideo = isVideo,
      isLiveRadio = !isVideo,
      artist = text.getString(R.string.live_stream),
      album = text.getString(R.string.network_url),
      genre = if (isVideo) text.getString(R.string.video_stream) else text.getString(R.string.audio_stream),
      durationLabel = text.getString(R.string.live),
      artworkResId = R.drawable.img_deck_hero,
    )
    customStreamTracksFlow.update { current -> listOf(item) + current }
    rebuildTrackList()
    selectTrack(item, autoPlay = true)
  }

  fun selectTrack(track: MediaTrackItem, autoPlay: Boolean = true) {
    if (autoPlay) {
      CloudWebPlaybackManager.pauseMediaPlayback()
    }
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
    if (!playerController.snapshot.value.isPlaying) {
      CloudWebPlaybackManager.pauseMediaPlayback()
    }
    if (activeTrackIdFlow.value == null) {
      selectTrack(active, autoPlay = true)
    } else {
      playerController.togglePlayPause()
    }
  }

  fun toggleAudioPlayPause() {
    val active = uiState.value.activeTrack
    if (!playerController.snapshot.value.isPlaying) {
      CloudWebPlaybackManager.pauseMediaPlayback()
    }
    if (active != null && !active.isVideo && !active.isLiveRadio) {
      playerController.togglePlayPause()
    } else {
      val target = uiState.value.activeAudioTrack ?: return
      selectTrack(target, autoPlay = true)
    }
  }

  fun toggleVideoPlayPause() {
    val active = uiState.value.activeTrack
    if (!playerController.snapshot.value.isPlaying) {
      CloudWebPlaybackManager.pauseMediaPlayback()
    }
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
    val prog = playerController.progress.value
    val maxPos = prog.durationMs.coerceAtLeast(0L)
    val nextPos = (prog.currentPositionMs + deltaMs).coerceIn(0L, maxPos)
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
        text.getString(R.string.low_latency_buffer_250_ms_active)
      } else {
        text.getString(R.string.standard_media_buffering_active)
      }
    }
  }

  fun setVideoFullscreen(fullscreen: Boolean) {
    fullscreenFlow.value = fullscreen
  }

  // --- Equalizer Controls ---

  private fun applyCurrentDspOverrides(
    eqEnabled: Boolean = latestSettings.eqEnabled,
    bandLevelsMb: List<Int> = eqBandsFlow.value.map { it.levelMb },
    bassStrength: Int = latestSettings.bassBoostStrength,
    loudnessGainMb: Int = latestSettings.loudnessGainMb,
    antiWhineActive: Boolean = latestSettings.antiWhineEnabled,
    speakerProfile: SpeakerProfile = latestSettings.speakerProfile,
    virtualizerStrength: Int = latestSettings.virtualizerStrength,
    warmthBoostPct: Int = latestSettings.warmthBoostPct,
    clarityBoostPct: Int = latestSettings.clarityBoostPct,
    bassGuardEnabled: Boolean = latestSettings.bassGuardEnabled,
  ) {
    eqEngine.applySettingsAsync(
      eqEnabled = eqEnabled,
      bandLevelsMb = bandLevelsMb,
      bassStrength = bassStrength,
      loudnessGainMb = loudnessGainMb,
      antiWhineActive = antiWhineActive,
      speakerProfile = speakerProfile,
      virtualizerStrength = virtualizerStrength,
      warmthBoostPct = warmthBoostPct,
      clarityBoostPct = clarityBoostPct,
      bassGuardEnabled = bassGuardEnabled,
    )
  }

  fun toggleEqEnabled() {
    val next = !latestSettings.eqEnabled
    viewModelScope.launch {
      prefsRepo.saveEqEnabled(next)
    }
  }

  fun selectEqPreset(preset: EqPreset) {
    if (preset != EqPreset.CUSTOM) {
      activeCustomEqPresetIdFlow.value = null
      viewModelScope.launch { prefsRepo.saveActiveCustomEqPresetId(null) }
    }
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val newLevels = eqEngine.computePresetLevels(preset, currentBands)
    val updatedBands = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = newLevels.getOrElse(idx) { 0 })
    }
    eqBandsFlow.value = updatedBands
    applyCurrentDspOverrides(bandLevelsMb = newLevels)
    viewModelScope.launch {
      prefsRepo.saveEqConfig(preset, newLevels)
    }
  }

  fun previewBandLevels(levelsMb: List<Int>) {
    applyCurrentDspOverrides(bandLevelsMb = levelsMb)
  }

  fun commitBandLevels(levelsMb: List<Int>) {
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val updatedBands = currentBands.mapIndexed { idx, band ->
      val target = levelsMb.getOrElse(idx) { band.levelMb }.coerceIn(band.minLevelMb, band.maxLevelMb)
      band.copy(levelMb = target)
    }
    eqBandsFlow.value = updatedBands
    val clamped = updatedBands.map { it.levelMb }
    applyCurrentDspOverrides(bandLevelsMb = clamped)
    viewModelScope.launch {
      prefsRepo.saveEqConfig(EqPreset.CUSTOM, clamped)
    }
  }

  /** Builds a preset from the live equalizer: bands, bass, warmth, clarity, 3D, loudness, speaker. */
  private fun snapshotCurrentEq(id: String, name: String): CustomEqPreset {
    val settings = latestSettings
    return CustomEqPreset(
      id = id,
      name = name,
      bandLevelsMb = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }.map { it.levelMb },
      bassBoost = settings.bassBoostStrength,
      warmthBoost = settings.warmthBoostPct,
      clarityBoost = settings.clarityBoostPct,
      virtualizerStrength = settings.virtualizerStrength,
      loudnessGainMb = settings.loudnessGainMb,
      speakerProfile = settings.speakerProfile,
    )
  }

  /**
   * Saves the live equalizer under [name]. If a preset with that name already exists it is
   * updated in place (the save dialog warns about this); otherwise a new preset is added.
   * There is no limit on how many presets can be saved.
   */
  fun saveCustomNamedPreset(name: String) {
    val presets = latestSettings.customEqPresets
    val trimmedName = name.trim().ifBlank { CustomEqPresetOps.uniqueName(presets, text.getString(R.string.custom_preset)) }
    val existingSameName = CustomEqPresetOps.findByName(presets, trimmedName)
    if (existingSameName != null) {
      updateCustomEqPreset(existingSameName.id, existingSameName.name, overwriteWithCurrentSettings = true)
      return
    }
    val newPreset = snapshotCurrentEq(CustomEqPresetOps.newId(presets), trimmedName)
    activeCustomEqPresetIdFlow.value = newPreset.id
    viewModelScope.launch {
      prefsRepo.upsertCustomEqPreset(newPreset, makeActive = true)
      bannerMessageFlow.value = text.getString(R.string.saved_custom_preset, trimmedName)
    }
  }

  /** Always creates a new preset from the live equalizer, never overwriting an existing one. */
  fun saveCustomPresetAsCopy(name: String) {
    val presets = latestSettings.customEqPresets
    val uniqueName = CustomEqPresetOps.uniqueName(presets, name)
    val newPreset = snapshotCurrentEq(CustomEqPresetOps.newId(presets), uniqueName)
    activeCustomEqPresetIdFlow.value = newPreset.id
    viewModelScope.launch {
      prefsRepo.upsertCustomEqPreset(newPreset, makeActive = true)
      bannerMessageFlow.value = text.getString(R.string.saved_new_preset, uniqueName)
    }
  }

  fun updateCustomEqPreset(
    presetId: String,
    newName: String,
    overwriteWithCurrentSettings: Boolean = true,
  ) {
    val presets = latestSettings.customEqPresets
    val existing = presets.firstOrNull { it.id == presetId } ?: return
    val requested = newName.trim().ifBlank { existing.name }
    val finalName = CustomEqPresetOps.uniqueName(presets, requested, excludeId = presetId)
    val updatedPreset = if (overwriteWithCurrentSettings) {
      snapshotCurrentEq(existing.id, finalName)
    } else {
      existing.copy(name = finalName)
    }
    // Renaming alone keeps whatever preset is currently active; re-saving activates this one.
    val makeActive = overwriteWithCurrentSettings || activeCustomEqPresetIdFlow.value == presetId
    if (makeActive) activeCustomEqPresetIdFlow.value = updatedPreset.id
    viewModelScope.launch {
      if (overwriteWithCurrentSettings) {
        prefsRepo.upsertCustomEqPreset(updatedPreset, makeActive = true)
        bannerMessageFlow.value = text.getString(R.string.saved_changes_to, finalName)
      } else {
        prefsRepo.upsertCustomEqPreset(updatedPreset, makeActive = false)
        bannerMessageFlow.value = if (finalName != requested) {
          text.getString(R.string.renamed_to_that_name_was_already, finalName)
        } else {
          text.getString(R.string.renamed_preset_to, finalName)
        }
      }
    }
  }

  fun resaveActiveCustomPreset() {
    val activeId = activeCustomEqPresetIdFlow.value
    if (activeId != null) {
      val existing = latestSettings.customEqPresets.firstOrNull { it.id == activeId }
      if (existing != null) {
        updateCustomEqPreset(activeId, existing.name, overwriteWithCurrentSettings = true)
        return
      }
    }
    saveCustomPresetAsCopy(text.getString(R.string.custom_preset))
  }

  fun applyCustomEqPreset(preset: CustomEqPreset) {
    activeCustomEqPresetIdFlow.value = preset.id
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val updatedBands = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = preset.bandLevelsMb.getOrElse(idx) { 0 })
    }
    eqBandsFlow.value = updatedBands
    applyCurrentDspOverrides(
      bandLevelsMb = preset.bandLevelsMb,
      bassStrength = preset.bassBoost,
      loudnessGainMb = preset.loudnessGainMb,
      virtualizerStrength = preset.virtualizerStrength,
      warmthBoostPct = preset.warmthBoost,
      clarityBoostPct = preset.clarityBoost,
      speakerProfile = preset.speakerProfile,
    )
    viewModelScope.launch {
      prefsRepo.saveActiveCustomEqPresetId(preset.id)
      prefsRepo.saveEqConfig(EqPreset.CUSTOM, preset.bandLevelsMb)
      prefsRepo.saveSpeakerProfile(preset.speakerProfile)
      prefsRepo.saveBassBoost(preset.bassBoost)
      prefsRepo.saveLoudnessGain(preset.loudnessGainMb)
      prefsRepo.saveVirtualizerStrength(preset.virtualizerStrength)
      prefsRepo.saveWarmthBoostPct(preset.warmthBoost)
      prefsRepo.saveClarityBoostPct(preset.clarityBoost)
      bannerMessageFlow.value = text.getString(R.string.loaded_preset, preset.name)
    }
  }

  fun deleteCustomEqPreset(id: String) {
    val name = latestSettings.customEqPresets.firstOrNull { it.id == id }?.name
    if (activeCustomEqPresetIdFlow.value == id) {
      activeCustomEqPresetIdFlow.value = null
    }
    viewModelScope.launch {
      prefsRepo.deleteCustomEqPreset(id)
      bannerMessageFlow.value = if (name != null) text.getString(R.string.deleted_preset, name) else text.getString(R.string.deleted_custom_preset)
    }
  }

  /** Heard live while a slider moves; [commitSpatial8d] also saves it. */
  fun previewSpatial8d(periodSec: Int, depthPct: Int) {
    eqEngine.setSpatial8d(latestSettings.spatial8dEnabled, periodSec, depthPct)
  }

  fun commitSpatial8d(enabled: Boolean, periodSec: Int, depthPct: Int) {
    eqEngine.setSpatial8d(enabled, periodSec, depthPct)
    viewModelScope.launch { prefsRepo.saveSpatial8d(enabled, periodSec, depthPct) }
  }

  fun previewBassBoost(strength: Int) {
    applyCurrentDspOverrides(bassStrength = strength.coerceIn(0, 1000))
  }

  fun commitBassBoost(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    previewBassBoost(clamped)
    viewModelScope.launch { prefsRepo.saveBassBoost(clamped) }
  }

  fun previewLoudnessGain(gainMb: Int) {
    applyCurrentDspOverrides(loudnessGainMb = gainMb.coerceIn(0, 1000))
  }

  fun commitLoudnessGain(gainMb: Int) {
    val clamped = gainMb.coerceIn(0, 1000)
    previewLoudnessGain(clamped)
    viewModelScope.launch { prefsRepo.saveLoudnessGain(clamped) }
  }

  fun previewVirtualizer(strength: Int) {
    applyCurrentDspOverrides(virtualizerStrength = strength.coerceIn(0, 1000))
  }

  fun commitVirtualizer(strength: Int) {
    val clamped = strength.coerceIn(0, 1000)
    previewVirtualizer(clamped)
    viewModelScope.launch { prefsRepo.saveVirtualizerStrength(clamped) }
  }

  fun previewWarmthBoost(pct: Int) {
    applyCurrentDspOverrides(warmthBoostPct = pct.coerceIn(0, 100))
  }

  fun commitWarmthBoost(pct: Int) {
    val clamped = pct.coerceIn(0, 100)
    previewWarmthBoost(clamped)
    viewModelScope.launch { prefsRepo.saveWarmthBoostPct(clamped) }
  }

  fun previewClarityBoost(pct: Int) {
    applyCurrentDspOverrides(clarityBoostPct = pct.coerceIn(0, 100))
  }

  fun commitClarityBoost(pct: Int) {
    val clamped = pct.coerceIn(0, 100)
    previewClarityBoost(clamped)
    viewModelScope.launch { prefsRepo.saveClarityBoostPct(clamped) }
  }

  fun selectSpeakerProfile(profile: SpeakerProfile) {
    val updatedSettings = latestSettings.copy(speakerProfile = profile)
    playerController.setCleanHeadroom(
      needsCleanHeadroom(updatedSettings, diagnosticsFlow.value.isExternalCarRoute),
    )
    applyCurrentDspOverrides(speakerProfile = profile)
    viewModelScope.launch {
      prefsRepo.saveSpeakerProfile(profile)
      bannerMessageFlow.value = text.getString(R.string.tuning_active, text.getString(profile.labelRes))
    }
  }

  fun toggleBassGuard() {
    val next = !latestSettings.bassGuardEnabled
    val updatedSettings = latestSettings.copy(bassGuardEnabled = next)
    playerController.setCleanHeadroom(
      needsCleanHeadroom(updatedSettings, diagnosticsFlow.value.isExternalCarRoute),
    )
    applyCurrentDspOverrides(bassGuardEnabled = next)
    viewModelScope.launch {
      prefsRepo.saveBassGuardEnabled(next)
      bannerMessageFlow.value = if (next) {
        text.getString(R.string.anti_clip_bass_guard_on_protects)
      } else {
        text.getString(R.string.anti_clip_bass_guard_off_uncapped)
      }
    }
  }

  fun applyQuickSoundMode(mode: QuickSoundMode) {
    val targetPreset: EqPreset
    val targetProfile: SpeakerProfile
    val targetBass: Int
    val targetWarmth: Int
    val targetClarity: Int
    val targetVirtualizer: Int
    val targetLoudness: Int
    val targetAntiWhine: Boolean
    val targetBassGuard: Boolean
    val message: String

    when (mode) {
      QuickSoundMode.OLD_LOW_SPEAKER_BOOST -> {
        targetPreset = EqPreset.OLD_SPEAKER_PRO
        targetProfile = SpeakerProfile.OLD_LOW_SPEAKER
        targetBass = 500
        targetWarmth = 68
        targetClarity = 58
        targetVirtualizer = 350
        targetLoudness = 350
        targetAntiWhine = false
        targetBassGuard = true
        message = text.getString(R.string.old_low_speaker_boost_active_clean)
      }
      QuickSoundMode.DEEP_BASS_CLEAN -> {
        targetPreset = EqPreset.DEEP_BASS
        targetProfile = SpeakerProfile.GOOD_HIFI
        targetBass = 780
        targetWarmth = 45
        targetClarity = 42
        targetVirtualizer = 450
        targetLoudness = if (diagnosticsFlow.value.isExternalCarRoute) 0 else 250
        targetAntiWhine = diagnosticsFlow.value.isExternalCarRoute
        targetBassGuard = true
        message = text.getString(R.string.deep_bass_clean_active_heavy_chest)
      }
      QuickSoundMode.HIFI_CRISP -> {
        targetPreset = EqPreset.HIFI_STUDIO
        targetProfile = SpeakerProfile.GOOD_HIFI
        targetBass = 380
        targetWarmth = 22
        targetClarity = 62
        targetVirtualizer = 680
        targetLoudness = 0
        targetAntiWhine = false
        targetBassGuard = true
        message = text.getString(R.string.hi_fi_studio_crisp_active_wide)
      }
      QuickSoundMode.CAR_CLEAN_SAFE -> {
        targetPreset = EqPreset.CAR_CLEAN
        targetProfile = SpeakerProfile.CAR_CABIN
        targetBass = 200
        targetWarmth = 20
        targetClarity = 15
        targetVirtualizer = 0
        targetLoudness = 0
        targetAntiWhine = true
        targetBassGuard = true
        message = text.getString(R.string.car_clean_safe_active_zero_aux)
      }
    }

    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val targetLevels = eqEngine.computePresetLevels(targetPreset, currentBands)
    eqBandsFlow.value = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = targetLevels.getOrElse(idx) { 0 })
    }
    val nextSettings = latestSettings.copy(
      eqEnabled = true,
      eqPreset = targetPreset,
      eqBandLevelsMb = targetLevels,
      speakerProfile = targetProfile,
      bassBoostStrength = targetBass,
      warmthBoostPct = targetWarmth,
      clarityBoostPct = targetClarity,
      virtualizerStrength = targetVirtualizer,
      loudnessGainMb = targetLoudness,
      antiWhineEnabled = targetAntiWhine,
      bassGuardEnabled = targetBassGuard,
    )
    playerController.setCleanHeadroom(
      needsCleanHeadroom(nextSettings, diagnosticsFlow.value.isExternalCarRoute),
    )
    eqEngine.applySettingsAsync(
      eqEnabled = true,
      bandLevelsMb = targetLevels,
      bassStrength = targetBass,
      loudnessGainMb = targetLoudness,
      antiWhineActive = targetAntiWhine,
      speakerProfile = targetProfile,
      virtualizerStrength = targetVirtualizer,
      warmthBoostPct = targetWarmth,
      clarityBoostPct = targetClarity,
      bassGuardEnabled = targetBassGuard,
    )
    viewModelScope.launch {
      prefsRepo.saveEqEnabled(true)
      prefsRepo.saveEqConfig(targetPreset, targetLevels)
      prefsRepo.saveSpeakerProfile(targetProfile)
      prefsRepo.saveBassBoost(targetBass)
      prefsRepo.saveWarmthBoostPct(targetWarmth)
      prefsRepo.saveClarityBoostPct(targetClarity)
      prefsRepo.saveVirtualizerStrength(targetVirtualizer)
      prefsRepo.saveLoudnessGain(targetLoudness)
      prefsRepo.saveAntiWhineEnabled(targetAntiWhine)
      prefsRepo.saveBassGuardEnabled(targetBassGuard)
      bannerMessageFlow.value = message
    }
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int) {
    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val levels = currentBands.map { band ->
      if (band.bandIndex == bandIndex) {
        levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
      } else {
        band.levelMb
      }
    }
    commitBandLevels(levels)
  }

  fun setBassBoost(strength: Int) {
    commitBassBoost(strength)
  }

  fun setLoudnessGain(gainMb: Int) {
    commitLoudnessGain(gainMb)
  }

  fun toggleAntiWhineMode() {
    val next = !latestSettings.antiWhineEnabled
    val nextSettings = latestSettings.copy(antiWhineEnabled = next)
    playerController.setCleanHeadroom(
      needsCleanHeadroom(nextSettings, diagnosticsFlow.value.isExternalCarRoute),
    )
    applyCurrentDspOverrides(antiWhineActive = next)
    viewModelScope.launch {
      prefsRepo.saveAntiWhineEnabled(next)
      if (next && latestSettings.loudnessGainMb > 0) {
        prefsRepo.saveLoudnessGain(0)
      }
      bannerMessageFlow.value = if (next) {
        text.getString(R.string.car_anti_whine_active_82_headroom)
      } else {
        text.getString(R.string.car_anti_whine_disabled_full_gain)
      }
    }
  }

  fun resetEq() {
    selectEqPreset(EqPreset.FLAT)
    selectSpeakerProfile(SpeakerProfile.BALANCED)
    commitBassBoost(0)
    commitLoudnessGain(0)
    commitVirtualizer(0)
    commitWarmthBoost(0)
    commitClarityBoost(0)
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
      // Clearing this phone must not wipe the account's cloud backup.
      cloudSyncReady = false
      prefsRepo.clearAllUserData()
      personalApiKeyFlow.value = ""
      bannerMessageFlow.value = text.getString(R.string.cleared_saved_stations_presets_and_encrypted)
    }
  }

  fun toggleKeepScreenAwake() {
    val next = !latestSettings.keepScreenAwake
    viewModelScope.launch {
      prefsRepo.saveKeepScreenAwake(next)
      bannerMessageFlow.value = if (next) {
        text.getString(R.string.screen_will_stay_awake_while_driving)
      } else {
        text.getString(R.string.normal_screen_timeout_restored)
      }
    }
  }

  fun applyCarCabinSpeakerBoost() {
    val isCarExternal = diagnosticsFlow.value.isExternalCarRoute
    val targetPreset = if (isCarExternal) EqPreset.CAR_CLEAN else EqPreset.HIGHWAY
    val targetProfile = if (isCarExternal) SpeakerProfile.CAR_CABIN else SpeakerProfile.OLD_LOW_SPEAKER
    val targetBass = if (isCarExternal) 250 else 450
    val targetWarmth = if (isCarExternal) 20 else 50
    val targetClarity = if (isCarExternal) 15 else 45
    val targetVirtualizer = if (isCarExternal) 0 else 300
    val targetLoudness = if (isCarExternal) 0 else 650
    val targetAntiWhine = isCarExternal

    val currentBands = eqBandsFlow.value.ifEmpty { eqEngine.readBands(emptyList()) }
    val targetLevels = eqEngine.computePresetLevels(targetPreset, currentBands)
    val updatedBands = currentBands.mapIndexed { idx, band ->
      band.copy(levelMb = targetLevels.getOrElse(idx) { 0 })
    }
    eqBandsFlow.value = updatedBands
    val nextSettings = latestSettings.copy(
      eqEnabled = true,
      eqPreset = targetPreset,
      speakerProfile = targetProfile,
      bassBoostStrength = targetBass,
      warmthBoostPct = targetWarmth,
      clarityBoostPct = targetClarity,
      virtualizerStrength = targetVirtualizer,
      loudnessGainMb = targetLoudness,
      antiWhineEnabled = targetAntiWhine,
    )
    playerController.setCleanHeadroom(needsCleanHeadroom(nextSettings, isCarExternal))
    eqEngine.applySettings(
      eqEnabled = true,
      bandLevelsMb = targetLevels,
      bassStrength = targetBass,
      loudnessGainMb = targetLoudness,
      antiWhineActive = targetAntiWhine,
      speakerProfile = targetProfile,
      virtualizerStrength = targetVirtualizer,
      warmthBoostPct = targetWarmth,
      clarityBoostPct = targetClarity,
      bassGuardEnabled = latestSettings.bassGuardEnabled,
    )
    viewModelScope.launch {
      prefsRepo.saveEqEnabled(true)
      prefsRepo.saveEqConfig(targetPreset, targetLevels)
      prefsRepo.saveSpeakerProfile(targetProfile)
      prefsRepo.saveBassBoost(targetBass)
      prefsRepo.saveWarmthBoostPct(targetWarmth)
      prefsRepo.saveClarityBoostPct(targetClarity)
      prefsRepo.saveVirtualizerStrength(targetVirtualizer)
      prefsRepo.saveLoudnessGain(targetLoudness)
      prefsRepo.saveAntiWhineEnabled(targetAntiWhine)
      bannerMessageFlow.value = if (isCarExternal) {
        text.getString(R.string.car_clean_eq_active_anti_whine)
      } else {
        text.getString(R.string.speaker_cabin_boost_active_6_5)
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
    if (BuildConfig.PLAY_STORE_BUILD) {
      AppUpdateChecker.openPlayStore(appContext)
      return
    }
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

  /**
   * Checks the public release feed once per launch. Skipped for debug builds (they are signed with
   * a different key, so a release APK can't update them) and for Play Store installs (Play policy:
   * those must update through Play only).
   */
  private fun autoCheckForUpdateOnLaunch() {
    if (BuildConfig.DEBUG) return
    if (BuildConfig.PLAY_STORE_BUILD) return
    if (AppUpdateChecker.isInstalledFromPlayStore(appContext)) return
    viewModelScope.launch {
      val savedFeed = prefsRepo.settingsFlow.first().updateFeedUrl
      val result = AppUpdateChecker.checkFeedUrl(
        feedUrl = savedFeed.ifBlank { AppUpdateChecker.DEFAULT_FEED_URL },
        currentVersionCode = BuildConfig.VERSION_CODE,
        currentVersionName = BuildConfig.VERSION_NAME,
      )
      if (result is UpdateCheckResult.UpdateAvailable && result.downloadUrl.isNotBlank()) {
        updateResultFlow.value = result
        updatePromptFlow.value = result
      }
    }
  }

  /** "Later": hide the popup until the next app launch. */
  fun dismissUpdatePrompt() {
    updatePromptFlow.value = null
  }

  /** "Update now": open the APK link; the browser downloads it and Android asks to install. */
  fun startUpdateDownload(update: UpdateCheckResult.UpdateAvailable) {
    updatePromptFlow.value = null
    openUpdateDownloadUrl(update.downloadUrl)
  }

  fun openStoreForUpdate() {
    AppUpdateChecker.openPlayStore(appContext)
  }

  fun openUpdateDownloadUrl(url: String) {
    // Play builds update only through Google Play.
    if (BuildConfig.PLAY_STORE_BUILD) {
      AppUpdateChecker.openPlayStore(appContext)
      return
    }
    val opened = AppUpdateChecker.openUrlInBrowser(appContext, url)
    if (!opened) {
      bannerMessageFlow.value = text.getString(R.string.unable_to_open_update_link_in)
    }
  }

  /**
   * Real sign-in: Google's account picker, verified by Google and Clerk. The account shown in
   * the app is updated by [observeCloudAccount] when Clerk reports the new session.
   */
  fun signInWithGoogle(onResult: (Boolean, String) -> Unit) {
    viewModelScope.launch {
      WaveDeckCloud.signInWithGoogle()
        .onSuccess { onResult(true, text.getString(R.string.signed_in_with_google)) }
        .onFailure { onResult(false, it.message ?: text.getString(R.string.google_sign_in_failed)) }
    }
  }

  /** Permanently deletes the Google account's WaveDeck data and Clerk account. */
  fun deleteAccount(onResult: (Boolean, String) -> Unit) {
    viewModelScope.launch {
      cloudSyncReady = false
      WaveDeckCloud.deleteAccount()
        .onSuccess {
          prefsRepo.saveUserAccount(UserAccount())
          bannerMessageFlow.value = text.getString(R.string.your_wavedeck_account_and_cloud_backup)
          onResult(true, text.getString(R.string.account_deleted))
        }
        .onFailure { onResult(false, it.message ?: text.getString(R.string.account_deletion_failed)) }
    }
  }

  fun signOut() {
    viewModelScope.launch {
      cloudSyncReady = false
      WaveDeckCloud.signOut()
        .onSuccess { bannerMessageFlow.value = text.getString(R.string.signed_out_of_wavedeck) }
        .onFailure { bannerMessageFlow.value = it.message ?: text.getString(R.string.sign_out_failed) }
    }
  }

  /**
   * Mirrors the Clerk session into the app's account state (which gates the Cloud hub), and on
   * each new sign-in stores the profile in Convex and restores the EQ preset backup.
   * Accounts from the old phone-only login, or the former simulated Google/Apple buttons, are
   * signed out because they were never verified.
   */
  private fun observeCloudAccount() {
    viewModelScope.launch(Dispatchers.IO) {
      SecureCredentialStore.clearLegacyAccountPasswords(appContext)
    }
    if (!WaveDeckCloud.isClerkConfigured || WaveDeckCloud.initError.value != null) {
      viewModelScope.launch { signOutLocalAccountIfNeeded() }
      return
    }
    viewModelScope.launch {
      WaveDeckCloud.isReady.first { it }
      var lastUserId: String? = null
      WaveDeckCloud.userFlow.collect { user ->
        if (user == null) {
          cloudSyncReady = false
          lastUserId = null
          signOutLocalAccountIfNeeded()
          return@collect
        }
        val cloudUser = WaveDeckCloud.toCloudUser(user)
        val current = prefsRepo.settingsFlow.first().userAccount
        if (!current.isAuthenticated || current.email != cloudUser.email ||
          current.displayName != cloudUser.name || current.authProvider != "google"
        ) {
          prefsRepo.saveUserAccount(
            UserAccount(
              email = cloudUser.email,
              displayName = cloudUser.name,
              isAuthenticated = true,
              signedInAtMs = System.currentTimeMillis(),
              authProvider = "google",
            ),
          )
        }
        if (cloudUser.id != lastUserId) {
          lastUserId = cloudUser.id
          cloudSyncReady = false
          launch { syncCloudOnSignIn(cloudUser) }
        }
      }
    }
    viewModelScope.launch {
      prefsRepo.settingsFlow
        .map { it.customEqPresets }
        .distinctUntilChanged()
        .collectLatest { presets ->
          if (!cloudSyncReady) return@collectLatest
          delay(1_500L) // batch quick edits into one upload
          runCatching { WaveDeckCloud.saveEqPresetsJson(prefsRepo.encodeCustomEqPresetsJson(presets)) }
        }
    }
  }

  private suspend fun signOutLocalAccountIfNeeded() {
    val current = prefsRepo.settingsFlow.first().userAccount
    if (current.isAuthenticated) {
      prefsRepo.saveUserAccount(UserAccount())
    }
  }

  private suspend fun syncCloudOnSignIn(user: CloudUser) {
    if (!WaveDeckCloud.isConvexConfigured) return
    try {
      WaveDeckCloud.storeProfile(user)
      val cloud = prefsRepo.decodeCustomEqPresetsJson(WaveDeckCloud.fetchEqPresetsJson())
      val local = prefsRepo.settingsFlow.first().customEqPresets
      val merged = CustomEqPresetOps.mergeBackup(local, cloud)
      if (merged != local) prefsRepo.saveCustomEqPresets(merged)
      WaveDeckCloud.saveEqPresetsJson(prefsRepo.encodeCustomEqPresetsJson(merged))
      cloudSyncReady = true
      val restored = merged.size - local.size
      if (restored > 0) {
        bannerMessageFlow.value = text.resources.getQuantityString(R.plurals.restored_eq_presets, restored, restored.toString())
      }
    } catch (t: Throwable) {
      bannerMessageFlow.value = text.getString(R.string.cloud_unreachable, t.message ?: text.getString(R.string.network_error))
    }
  }

  fun toggleCloudBackgroundPlay() {
    val next = !latestSettings.cloudBackgroundPlayEnabled
    viewModelScope.launch {
      prefsRepo.saveCloudBackgroundPlay(next)
      CloudWebPlaybackManager.setBackgroundPlayEnabled(appContext, next)
      bannerMessageFlow.value = if (next) {
        text.getString(R.string.background_audio_video_enabled_for_all)
      } else {
        text.getString(R.string.cloud_background_playback_disabled)
      }
    }
  }

  fun toggleCloudAutoPip() {
    val next = !latestSettings.cloudAutoPipEnabled
    viewModelScope.launch {
      prefsRepo.saveCloudAutoPip(next)
      bannerMessageFlow.value = if (next) {
        text.getString(R.string.auto_picture_in_picture_enabled_when)
      } else {
        text.getString(R.string.auto_picture_in_picture_disabled_pure)
      }
    }
  }

  fun addCustomCloudApp(
    name: String,
    rawUrl: String,
    defaultDesktopMode: Boolean,
    onResult: (Boolean, String) -> Unit,
  ) {
    val cleanName = name.trim()
    val normalizedUrl = rawUrl.trim().let {
      if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) {
        it
      } else {
        "https://$it"
      }
    }
    if (cleanName.length < 2) {
      onResult(false, text.getString(R.string.app_name_must_be_at_least))
      return
    }
    if (!SecureCredentialStore.isValidStreamUrl(normalizedUrl)) {
      onResult(false, "Please enter a valid https:// website URL.")
      return
    }
    val item = CustomCloudApp(
      id = "custom_${UUID.randomUUID().toString().take(8)}",
      name = cleanName,
      url = normalizedUrl,
      category = text.getString(R.string.added_cloud_app),
      defaultDesktopMode = defaultDesktopMode,
    )
    val updated = latestSettings.customCloudApps + item
    viewModelScope.launch {
      prefsRepo.saveCustomCloudApps(updated)
      bannerMessageFlow.value = text.getString(R.string.added_to_cloud_hub_with_background, cleanName)
      onResult(true, text.getString(R.string.added, cleanName))
    }
  }

  fun removeCustomCloudApp(id: String) {
    val updated = latestSettings.customCloudApps.filterNot { it.id == id }
    viewModelScope.launch {
      prefsRepo.saveCustomCloudApps(updated)
      bannerMessageFlow.value = text.getString(R.string.removed_custom_cloud_app)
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
    CloudWebPlaybackManager.onCloudMediaStarted = null
    sleepTimerJob?.cancel()
    radioFetchJob?.cancel()
    tunerFetchJob?.cancel()
    dialRetuneJob?.cancel()
    deviceScanJob?.cancel()
    unregisterRouteListener?.invoke()
    unregisterMediaObserver?.invoke()
    eqEngine.release()
    playerController.release()
  }
}
