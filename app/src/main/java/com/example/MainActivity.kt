package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.WaveDeckUiState
import com.example.ui.WaveDeckViewModel
import com.example.ui.components.AppUpdateSheet
import com.example.ui.components.CarSetupGuideSheet
import com.example.ui.components.HardwareDiagnosticsSheet
import com.example.ui.localization.AppLocalization
import com.example.ui.localization.AppStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CarConnectWizardScreen
import com.example.ui.screens.DrivingModeScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.MediaDeckScreen
import com.example.ui.screens.PersonalBroadcastScreen
import com.example.ui.screens.RadioExplorerScreen
import com.example.ui.screens.SettingsAndSupportScreen
import com.example.ui.screens.StreamingSyncHubScreen
import com.example.ui.screens.TunerScreen
import com.example.ui.screens.VideoDeckScreen
import com.example.ui.theme.WaveDeckTheme
import kotlinx.coroutines.delay
import java.util.Locale

const val ROUTE_TUNER = "tuner"
const val ROUTE_RADIO = "radio"
const val ROUTE_MEDIA = "media"
const val ROUTE_VIDEO = "video"
const val ROUTE_EQUALIZER = "equalizer"
const val ROUTE_CAR_CONNECT = "car_connect"
const val ROUTE_PERSONAL_RADIO = "personal_radio"
const val ROUTE_DRIVING_MODE = "driving_mode"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_AUTH = "auth"
const val ROUTE_STREAMING_HUB = "streaming_hub"

private data class NavTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: WaveDeckViewModel = viewModel()
      val state by viewModel.uiState.collectAsStateWithLifecycle()

      LaunchedEffect(state.statusBannerMessage) {
        if (state.statusBannerMessage != null) {
          delay(3500L)
          viewModel.clearBannerMessage()
        }
      }

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            viewModel.refreshDeviceMedia(showBanner = false)
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
        }
      }

      DisposableEffect(state.settings.keepScreenAwake) {
        if (state.settings.keepScreenAwake) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
      }

      val strings = AppLocalization.forLanguage(state.settings.language)
      val layoutDirection = if (state.settings.language.isRtl) {
        LayoutDirection.Rtl
      } else {
        LayoutDirection.Ltr
      }
      val baseDensity = LocalDensity.current
      val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * state.settings.textScale,
      )

      CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalDensity provides scaledDensity,
      ) {
        WaveDeckTheme(
          darkTheme = state.settings.darkTheme,
          themeMode = state.settings.themeMode,
        ) {
          WaveDeckApp(
            state = state,
            strings = strings,
            viewModel = viewModel,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaveDeckApp(
  state: WaveDeckUiState,
  strings: AppStrings,
  viewModel: WaveDeckViewModel,
) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_TUNER

  val navTabs = listOf(
    NavTab(ROUTE_TUNER, strings.navTuner, Icons.Rounded.Radio, Icons.Outlined.Radio),
    NavTab(ROUTE_RADIO, strings.navRadio, Icons.Rounded.Public, Icons.Outlined.Public),
    NavTab(ROUTE_MEDIA, strings.navAudio, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote),
    NavTab(ROUTE_VIDEO, strings.navVideo, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    NavTab(ROUTE_STREAMING_HUB, "Cloud", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavTab(ROUTE_EQUALIZER, strings.navEq, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
  )

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  if (state.showDiagnosticsSheet) {
    HardwareDiagnosticsSheet(
      diagnostics = state.diagnostics,
      isDspAttached = state.isDspAttached,
      lowLatencyMode = state.settings.lowLatencyMode,
      onDismiss = { viewModel.setShowDiagnosticsSheet(false) },
    )
  }

  if (state.showConnectionGuideSheet) {
    CarSetupGuideSheet(
      activeOutputLabel = state.diagnostics.activeOutputLabel,
      onActivateCabinBoost = { viewModel.applyCarCabinSpeakerBoost() },
      onDismiss = { viewModel.setShowConnectionGuideSheet(false) },
    )
  }

  if (state.showUpdateSheet) {
    AppUpdateSheet(
      savedFeedUrl = state.settings.updateFeedUrl,
      updateResult = state.updateCheckResult,
      onSaveAndCheckFeed = { viewModel.checkForUpdates(it) },
      onOpenPlayStore = { viewModel.openStoreForUpdate() },
      onOpenDownloadUrl = { viewModel.openUpdateDownloadUrl(it) },
      onDismiss = { viewModel.setShowUpdateSheet(false) },
    )
  }

  val isDrivingFullscreen = currentRoute == ROUTE_DRIVING_MODE

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      topBar = {
        if (!isDrivingFullscreen) {
          CenterAlignedTopAppBar(
            title = {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "WaveDeck",
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                IconButton(
                  onClick = { viewModel.setShowDiagnosticsSheet(true) },
                  modifier = Modifier.testTag("top_hardware_pill"),
                ) {
                  Icon(
                    imageVector = if (state.diagnostics.hasInternalFmTransmitter) {
                      Icons.Rounded.Radio
                    } else {
                      Icons.Outlined.Radio
                    },
                    contentDescription = if (state.diagnostics.hasInternalFmTransmitter) "FM Transmitter Active" else "No FM Transmitter Hardware",
                    tint = if (state.diagnostics.hasInternalFmTransmitter) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
              }
            },
            actions = {
              IconButton(
                onClick = { navigateTo(ROUTE_DRIVING_MODE) },
                modifier = Modifier.testTag("top_driving_mode_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DirectionsCar,
                  contentDescription = strings.drivingMode,
                )
              }
              IconButton(
                onClick = { viewModel.setShowUpdateSheet(true) },
                modifier = Modifier.testTag("top_update_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SystemUpdate,
                  contentDescription = "Check for app updates",
                )
              }
              IconButton(
                onClick = { viewModel.toggleDarkTheme() },
                modifier = Modifier.testTag("theme_toggle_button"),
              ) {
                Icon(
                  imageVector = if (state.settings.darkTheme) {
                    Icons.Rounded.LightMode
                  } else {
                    Icons.Rounded.DarkMode
                  },
                  contentDescription = "Toggle light or dark cockpit theme",
                )
              }
              IconButton(
                onClick = { navigateTo(ROUTE_SETTINGS) },
                modifier = Modifier.testTag("top_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = strings.settingsTitle,
                )
              }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
            ),
          )
        }
      },
      bottomBar = {
        if (!useNavRail && !isDrivingFullscreen) {
          val activeTabRoute = when {
            state.activeTrack?.isLiveRadio == true -> ROUTE_RADIO
            state.activeTrack?.isVideo == true -> ROUTE_VIDEO
            else -> ROUTE_MEDIA
          }
          Column {
            MiniTransportStrip(
              state = state,
              visible = currentRoute != activeTabRoute && state.activeTrack != null,
              onTogglePlayPause = { viewModel.togglePlayPause() },
              onOpenMedia = { navigateTo(activeTabRoute) },
            )
            NavigationBar(
              windowInsets = WindowInsets.navigationBars,
              containerColor = MaterialTheme.colorScheme.surface,
            ) {
              navTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTo(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = {
                    Text(
                      text = tab.label,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  },
                  modifier = Modifier.testTag("nav_tab_${tab.route}"),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail && !isDrivingFullscreen) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(modifier = Modifier.weight(0.2f))
            navTabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label, maxLines = 1) },
                modifier = Modifier.testTag("rail_tab_${tab.route}"),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (useNavRail && !isDrivingFullscreen) {
            val activeTabRoute = when {
              state.activeTrack?.isLiveRadio == true -> ROUTE_RADIO
              state.activeTrack?.isVideo == true -> ROUTE_VIDEO
              else -> ROUTE_MEDIA
            }
            MiniTransportStrip(
              state = state,
              visible = currentRoute != activeTabRoute && state.activeTrack != null,
              onTogglePlayPause = { viewModel.togglePlayPause() },
              onOpenMedia = { navigateTo(activeTabRoute) },
            )
          }

          Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            NavHost(
              navController = navController,
              startDestination = ROUTE_TUNER,
              modifier = Modifier.fillMaxSize(),
            ) {
              composable(ROUTE_TUNER) {
                TunerScreen(
                  state = state,
                  onStepFrequency = { viewModel.stepFrequency(it) },
                  onSetFrequency = { viewModel.setFrequency(it) },
                  onSelectRegion = { viewModel.setRegion(it) },
                  onSeekClearChannel = { viewModel.jumpToRecommendedClearChannel() },
                  onRecallPreset = { viewModel.recallPreset(it) },
                  onSavePreset = { viewModel.saveCurrentToPreset(it) },
                  onToggleLowLatency = { viewModel.toggleLowLatencyMode() },
                  onToggleAntiWhine = { viewModel.toggleAntiWhineMode() },
                  onToggleKeepScreenAwake = { viewModel.toggleKeepScreenAwake() },
                  onActivateCabinBoost = { viewModel.applyCarCabinSpeakerBoost() },
                  onOpenConnectionGuide = { navigateTo(ROUTE_CAR_CONNECT) },
                  onLoadKsaPresets = { viewModel.loadSaudiArabiaPresets() },
                  onTogglePlayPause = { viewModel.togglePlayPause() },
                  onOpenDiagnostics = { viewModel.setShowDiagnosticsSheet(true) },
                  onOpenEqualizer = { navigateTo(ROUTE_EQUALIZER) },
                  onOpenUpdates = { viewModel.setShowUpdateSheet(true) },
                )
              }
              composable(ROUTE_RADIO) {
                RadioExplorerScreen(
                  state = state,
                  strings = strings,
                  onSelectCategory = { viewModel.selectRadioCategory(it) },
                  onSelectCountryCode = { viewModel.selectRadioCountryCode(it) },
                  onSearchQueryChange = { viewModel.setRadioSearchQuery(it) },
                  onRefreshDirectory = { viewModel.refreshRadioDirectory() },
                  onToggleLowBandwidth = { viewModel.toggleLowBandwidthRadio() },
                  onPlayStation = { viewModel.playRadioStation(it) },
                  onToggleFavoriteStation = { viewModel.toggleFavoriteRadioStation(it) },
                  onShareStation = { viewModel.shareRadioStation(it) },
                  onReportBrokenStation = { viewModel.reportBrokenRadioStation(it) },
                  onTogglePlayPause = { viewModel.togglePlayPause() },
                  onOpenPersonalStation = { navigateTo(ROUTE_PERSONAL_RADIO) },
                )
              }
              composable(ROUTE_MEDIA) {
                MediaDeckScreen(
                  state = state,
                  onSelectFilter = { viewModel.setMediaFilter(it) },
                  onSearchQueryChange = { viewModel.setMediaSearchQuery(it) },
                  onAddStreamUrl = { url -> viewModel.addStreamUrl(url, isVideo = false) },
                  onSelectTrack = { viewModel.selectTrack(it) },
                  onTogglePlayPause = { viewModel.toggleAudioPlayPause() },
                  onSeekTo = { viewModel.seekTo(it) },
                  onSkipTrack = { viewModel.skipAudioTrack(it) },
                  onToggleShuffle = { viewModel.toggleShuffle() },
                  onCycleRepeatMode = { viewModel.cycleRepeatMode() },
                  onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                  onCycleSleepTimer = { viewModel.cycleSleepTimer() },
                  onToggleFavorite = { viewModel.toggleFavoriteTrack(it) },
                  onPlayAllAudio = { viewModel.playAllAudio() },
                  onShuffleAllAudio = { viewModel.shuffleAllAudio() },
                  onAudioPermissionResult = { viewModel.onAudioPermissionUpdated() },
                  onLinkFolderUri = { uri -> viewModel.addLinkedFolderTree(uri) },
                  onRefreshDeviceMedia = { viewModel.refreshDeviceMedia(showBanner = true) },
                )
              }
              composable(ROUTE_VIDEO) {
                VideoDeckScreen(
                  state = state,
                  player = viewModel.getPlayer(),
                  onSelectFilter = { viewModel.setVideoFilter(it) },
                  onSearchQueryChange = { viewModel.setVideoSearchQuery(it) },
                  onAddVideoUrl = { url -> viewModel.addStreamUrl(url, isVideo = true) },
                  onSelectVideo = { viewModel.selectTrack(it) },
                  onTogglePlayPause = { viewModel.toggleVideoPlayPause() },
                  onSeekTo = { viewModel.seekTo(it) },
                  onSeekRelative = { viewModel.seekRelative(it) },
                  onSkipVideo = { viewModel.skipVideoTrack(it) },
                  onToggleShuffle = { viewModel.toggleShuffle() },
                  onCycleRepeatMode = { viewModel.cycleRepeatMode() },
                  onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                  onCycleSleepTimer = { viewModel.cycleSleepTimer() },
                  onCycleResizeMode = { viewModel.cycleVideoResizeMode() },
                  onToggleFavorite = { viewModel.toggleFavoriteTrack(it) },
                  onPlayAllVideos = { viewModel.playAllVideos() },
                  onShuffleAllVideos = { viewModel.shuffleAllVideos() },
                  onToggleFullscreen = { viewModel.setVideoFullscreen(it) },
                  onLinkFolderUri = { uri -> viewModel.addLinkedFolderTree(uri) },
                  onPickVideos = { uris -> viewModel.addPickedMediaUris(uris, isVideo = true) },
                  onRefreshDeviceMedia = { viewModel.refreshDeviceMedia(showBanner = true) },
                )
              }
              composable(ROUTE_EQUALIZER) {
                EqualizerScreen(
                  state = state,
                  onToggleEq = { viewModel.toggleEqEnabled() },
                  onSelectPreset = { viewModel.selectEqPreset(it) },
                  onSetBandLevel = { bandIdx, level -> viewModel.setBandLevel(bandIdx, level) },
                  onSetBassBoost = { viewModel.setBassBoost(it) },
                  onSetLoudnessGain = { viewModel.setLoudnessGain(it) },
                  onToggleAntiWhine = { viewModel.toggleAntiWhineMode() },
                  onResetEq = { viewModel.resetEq() },
                )
              }
              composable(ROUTE_CAR_CONNECT) {
                CarConnectWizardScreen(
                  state = state,
                  onSelectStereoType = { viewModel.selectVehicleStereo(it) },
                  onRefreshRoute = { viewModel.refreshDiagnostics() },
                  onActivateCabinBoost = { viewModel.applyCarCabinSpeakerBoost() },
                  onOpenDrivingMode = { navigateTo(ROUTE_DRIVING_MODE) },
                  onOpenHardwareReport = { navigateTo(ROUTE_SETTINGS) },
                  onBack = { navController.popBackStack() },
                )
              }
              composable(ROUTE_PERSONAL_RADIO) {
                PersonalBroadcastScreen(
                  state = state,
                  savedApiKey = state.savedPersonalApiKey,
                  onSaveConfig = { cfg, key -> viewModel.savePersonalStation(cfg, key) },
                  onCheckLiveServer = { viewModel.checkPersonalStationStatus() },
                  onListenPersonalStream = { viewModel.listenToPersonalStation() },
                  onToggleScheduledTrack = { viewModel.togglePersonalScheduledTrack(it) },
                  onBack = { navController.popBackStack() },
                )
              }
              composable(ROUTE_DRIVING_MODE) {
                DrivingModeScreen(
                  state = state,
                  strings = strings,
                  onTogglePlayPause = { viewModel.togglePlayPause() },
                  onSkipPrevious = { viewModel.skipTrack(-1) },
                  onSkipNext = { viewModel.skipTrack(1) },
                  onToggleFavoriteActive = { viewModel.toggleActiveItemFavorite() },
                  onExit = { navController.popBackStack() },
                )
              }
              composable(ROUTE_SETTINGS) {
                SettingsAndSupportScreen(
                  state = state,
                  strings = strings,
                  onSelectThemeMode = { viewModel.setThemeMode(it) },
                  onSelectLanguage = { viewModel.setLanguage(it) },
                  onSelectTextScale = { viewModel.setTextScale(it) },
                  onToggleReducedMotion = { viewModel.toggleReducedMotion() },
                  onToggleLowPerfMode = { viewModel.toggleLowPerformanceMode() },
                  onToggleLowBandwidthRadio = { viewModel.toggleLowBandwidthRadio() },
                  onOpenCarConnect = { navigateTo(ROUTE_CAR_CONNECT) },
                  onOpenUpdates = { viewModel.setShowUpdateSheet(true) },
                  onRefreshCompatibility = { viewModel.refreshDiagnostics() },
                  onClearAllUserData = { viewModel.clearAllUserData() },
                  onBack = { navController.popBackStack() },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MiniTransportStrip(
  state: WaveDeckUiState,
  visible: Boolean,
  onTogglePlayPause: () -> Unit,
  onOpenMedia: () -> Unit,
) {
  AnimatedVisibility(visible = visible) {
    val active = state.activeTrack ?: return@AnimatedVisibility
    val freqText = String.format(Locale.US, "%.1f MHz", state.settings.frequencyMhz)
    Surface(
      onClick = onOpenMedia,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("mini_transport_strip"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = active.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = state.playback.liveMetadataTitle ?: "$freqText · ${state.diagnostics.activeOutputLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
          onClick = onTogglePlayPause,
          modifier = Modifier.testTag("mini_play_pause_button"),
        ) {
          Icon(
            imageVector = if (state.playback.isPlaying) {
              Icons.Rounded.Pause
            } else {
              Icons.Rounded.PlayArrow
            },
            contentDescription = if (state.playback.isPlaying) "Pause" else "Play",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
