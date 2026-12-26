package com.example

import androidx.compose.ui.res.stringResource
import com.example.R
import android.net.Uri
import android.content.Context
import com.example.model.AppLanguage
import com.example.ui.localization.AppLocale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.example.data.AppUpdateChecker
import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoLibrary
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
import com.example.audio.CloudMediaForegroundService
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.CloudWebSessionState
import com.example.ui.WaveDeckUiState
import com.example.ui.WaveDeckViewModel
import com.example.ui.components.AppUpdateSheet
import com.example.ui.components.BottomNavCarousel
import com.example.ui.components.BottomNavItem
import com.example.ui.components.CarSetupGuideSheet
import com.example.ui.components.CloudPlayerHost
import com.example.ui.components.FloatingGlassTopBar
import com.example.ui.components.HardwareDiagnosticsSheet
import com.example.ui.components.TopActionItem
import com.example.ui.localization.AppLocalization
import com.example.ui.localization.AppStrings
import com.example.ui.screens.AddCloudAppDialog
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
import com.example.ui.screens.buildAllCloudServices
import com.example.ui.theme.WaveDeckTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import kotlin.math.abs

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

class MainActivity : ComponentActivity() {

  private val isPipModeFlow = MutableStateFlow(false)
  private val openCloudHubTriggerFlow = MutableStateFlow(0)

  @Volatile
  private var latestAutoPipEnabled: Boolean = false

  private fun supportsPictureInPicture(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
  }

  private fun enterCloudPipMode() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPictureInPicture()) {
      try {
        val params = PictureInPictureParams.Builder()
          .setAspectRatio(Rational(16, 9))
          .build()
        enterPictureInPictureMode(params)
      } catch (_: Throwable) {
        // Ignore if PiP is not allowed in current windowing state
      }
    }
  }

  private fun enableHighRefreshRate() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    try {
      val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
      } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
      } ?: return

      val activeMode = currentDisplay.mode ?: return
      val bestMode = currentDisplay.supportedModes
        .filter {
          it.physicalWidth == activeMode.physicalWidth &&
            it.physicalHeight == activeMode.physicalHeight
        }
        .maxByOrNull { it.refreshRate }

      if (bestMode != null && bestMode.modeId != activeMode.modeId) {
        window.attributes = window.attributes.apply {
          preferredDisplayModeId = bestMode.modeId
        }
      }
    } catch (_: Throwable) {
      // Ignore if device restricts display mode switching
    }
  }

  override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(AppLocale.wrap(newBase))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    enableHighRefreshRate()
    // One App Open ad per launch (skipped on the first launch and on recreation).
    com.example.ads.LaunchAd.onActivityCreated(this, isFreshStart = savedInstanceState == null)
    if (intent?.getBooleanExtra(CloudMediaForegroundService.EXTRA_OPEN_CLOUD_HUB, false) == true) {
      openCloudHubTriggerFlow.value += 1
    }

    setContent {
      val viewModel: WaveDeckViewModel = viewModel()
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      val isPipMode by isPipModeFlow.collectAsStateWithLifecycle()
      val openCloudTrigger by openCloudHubTriggerFlow.collectAsStateWithLifecycle()

      LaunchedEffect(state.settings.cloudAutoPipEnabled) {
        latestAutoPipEnabled = state.settings.cloudAutoPipEnabled
      }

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

      val strings = AppLocalization.current()
      val shownLanguage = AppLocale.current(this@MainActivity).code
      LaunchedEffect(shownLanguage) { viewModel.onLanguageShown(shownLanguage) }
      // Right-to-left layout comes from the app locale (supportsRtl), so Arabic mirrors automatically.
      // Carry over an Arabic choice saved by older versions, unless a language was picked since.
      LaunchedEffect(state.settings.language) {
        if (state.settings.language == AppLanguage.AR &&
          AppLocale.current(this@MainActivity) != AppLanguage.AR &&
          !AppLocale.hasExplicitChoice(this@MainActivity)
        ) {
          AppLocale.set(this@MainActivity, AppLanguage.AR)
        }
      }
      val baseDensity = LocalDensity.current
      val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * state.settings.textScale,
      )

      CompositionLocalProvider(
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
            isPipMode = isPipMode,
            supportsPip = supportsPictureInPicture(),
            openCloudTrigger = openCloudTrigger,
            onEnterPip = { enterCloudPipMode() },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(CloudMediaForegroundService.EXTRA_OPEN_CLOUD_HUB, false)) {
      openCloudHubTriggerFlow.value += 1
    }
  }

  override fun onUserLeaveHint() {
    super.onUserLeaveHint()
    val cloudState = CloudWebPlaybackManager.state.value
    if (latestAutoPipEnabled && cloudState.activeService != null && cloudState.isPlayerExpanded) {
      enterCloudPipMode()
    }
  }

  override fun onResume() {
    super.onResume()
    // Coming back with sign-in still waiting means the browser was closed: AuthRedirectActivity
    // clears the wait before this activity resumes when sign-in did finish.
    if (leftForBrowser) com.example.data.WaveDeckCloud.cancelPendingSignIn()
    leftForBrowser = false
  }

  override fun onStop() {
    super.onStop()
    leftForBrowser = true
  }

  private var leftForBrowser = false

  override fun onPause() {
    super.onPause()
    CloudWebPlaybackManager.onHostActivityPaused(this)
  }

  @Suppress("OVERRIDE_DEPRECATION")
  override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isPipModeFlow.value = isInPictureInPictureMode
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaveDeckApp(
  state: WaveDeckUiState,
  strings: AppStrings,
  viewModel: WaveDeckViewModel,
  isPipMode: Boolean,
  supportsPip: Boolean,
  openCloudTrigger: Int,
  onEnterPip: () -> Unit,
) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_TUNER
  val cloudState by CloudWebPlaybackManager.state.collectAsStateWithLifecycle()
  val allCloudServices = remember(state.settings.customCloudApps) {
    buildAllCloudServices(state.settings.customCloudApps)
  }
  var showAddCloudAppDialog by remember { mutableStateOf(false) }
  var selectedTopUtilityId by remember { mutableStateOf<String?>(null) }
  var isBottomBarVisible by remember { mutableStateOf(true) }
  var accumulatedScrollDelta by remember { mutableFloatStateOf(0f) }
  val scrollThresholdPx = with(LocalDensity.current) { 18.dp.toPx() }

  LaunchedEffect(currentRoute, cloudState.isPlayerExpanded, cloudState.activeService?.id) {
    // An open cloud app gets the whole screen: start with the bottom bar hidden.
    // Scrolling the page up brings it back; minimize or Back restores it too.
    val cloudAppOpen = currentRoute == ROUTE_STREAMING_HUB &&
      cloudState.activeService != null &&
      cloudState.isPlayerExpanded
    isBottomBarVisible = !cloudAppOpen
    accumulatedScrollDelta = 0f
  }

  val bottomBarNestedScrollConnection = remember(scrollThresholdPx) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        val dy = available.y
        if (abs(dy) < 1f) return Offset.Zero

        if ((dy < 0f && accumulatedScrollDelta > 0f) || (dy > 0f && accumulatedScrollDelta < 0f)) {
          accumulatedScrollDelta = 0f
        }
        accumulatedScrollDelta += dy

        if (accumulatedScrollDelta <= -scrollThresholdPx) {
          isBottomBarVisible = false
          accumulatedScrollDelta = 0f
        } else if (accumulatedScrollDelta >= scrollThresholdPx) {
          isBottomBarVisible = true
          accumulatedScrollDelta = 0f
        }
        return Offset.Zero
      }
    }
  }

  LaunchedEffect(currentRoute, state.showDiagnosticsSheet, state.showUpdateSheet) {
    if (
      currentRoute == ROUTE_AUTH ||
      currentRoute == ROUTE_SETTINGS ||
      currentRoute == ROUTE_DRIVING_MODE ||
      state.showDiagnosticsSheet ||
      state.showUpdateSheet
    ) {
      selectedTopUtilityId = null
    }
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ -> }

  fun launchCloudServiceInApp(
    service: com.example.audio.CloudServiceDescriptor,
    url: String = service.webUrl,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      state.settings.cloudBackgroundPlayEnabled &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    // Cloud apps (third-party streaming sites) are left out of the Google Play build.
    if (BuildConfig.PLAY_STORE_BUILD) return
    service.androidPackage?.let { pkg ->
      openInstalledAppOrStore(context, pkg)
      return
    }
    CloudWebPlaybackManager.launchService(context, service, url)
  }

  val navTabs = listOf(
    BottomNavItem(ROUTE_TUNER, strings.navTuner, Icons.Rounded.Radio, Icons.Outlined.Radio),
    BottomNavItem(ROUTE_RADIO, strings.navRadio, Icons.Rounded.Public, Icons.Outlined.Public),
    BottomNavItem(ROUTE_MEDIA, strings.navAudio, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote),
    BottomNavItem(ROUTE_VIDEO, strings.navVideo, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    BottomNavItem(ROUTE_STREAMING_HUB, stringResource(R.string.cloud), Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    BottomNavItem(ROUTE_EQUALIZER, strings.navEq, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
  ).filterNot { BuildConfig.PLAY_STORE_BUILD && it.route == ROUTE_STREAMING_HUB }

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  LaunchedEffect(openCloudTrigger) {
    if (openCloudTrigger > 0 && !BuildConfig.PLAY_STORE_BUILD) {
      CloudWebPlaybackManager.setPlayerExpanded(true)
      navigateTo(ROUTE_STREAMING_HUB)
    }
  }

  val isCloudPlayerVisibleInHub =
    currentRoute == ROUTE_STREAMING_HUB && cloudState.activeService != null && cloudState.isPlayerExpanded

  if (isCloudPlayerVisibleInHub && !isPipMode) {
    BackHandler {
      when {
        cloudState.customFullscreenView != null -> {
          CloudWebPlaybackManager.dismissCustomFullscreenView()
        }
        CloudWebPlaybackManager.goBack() -> Unit
        else -> CloudWebPlaybackManager.setPlayerExpanded(false)
      }
    }
  }

  if (showAddCloudAppDialog) {
    AddCloudAppDialog(
      onDismiss = { showAddCloudAppDialog = false },
      onAdd = { name, url, desktop, cb ->
        viewModel.addCustomCloudApp(name, url, desktop) { ok, msg ->
          cb(ok, msg)
          if (ok) showAddCloudAppDialog = false
        }
      },
    )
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
      savedFeedUrl = state.settings.updateFeedUrl.ifBlank { AppUpdateChecker.DEFAULT_FEED_URL },
      updateResult = state.updateCheckResult,
      onSaveAndCheckFeed = { viewModel.checkForUpdates(it) },
      onOpenPlayStore = { viewModel.openStoreForUpdate() },
      onOpenDownloadUrl = { viewModel.openUpdateDownloadUrl(it) },
      onDismiss = { viewModel.setShowUpdateSheet(false) },
    )
  }

  val pendingUpdate by viewModel.updatePrompt.collectAsStateWithLifecycle()
  pendingUpdate?.let { update ->
    AlertDialog(
      onDismissRequest = { viewModel.dismissUpdatePrompt() },
      title = { Text(stringResource(R.string.update_available)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            stringResource(R.string.wavedeck_is_ready_you_have, update.versionName, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
          )
          Text(
            update.releaseNotes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 6,
          )
          Text(
            stringResource(R.string.tap_update_now_to_download_it),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { viewModel.startUpdateDownload(update) },
          modifier = Modifier.testTag("update_prompt_update_now"),
        ) { Text(stringResource(R.string.update_now)) }
      },
      dismissButton = {
        TextButton(onClick = { viewModel.dismissUpdatePrompt() }) { Text(stringResource(R.string.later)) }
      },
    )
  }

  val isDrivingFullscreen = currentRoute == ROUTE_DRIVING_MODE || isPipMode

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp && !isPipMode

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing.only(
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
      ),
      topBar = {
        if (!isDrivingFullscreen && !isPipMode) {
          val topActionItems = listOf(
            TopActionItem(
              id = "auth",
              icon = if (state.settings.userAccount.isAuthenticated) {
                Icons.Rounded.AccountCircle
              } else {
                Icons.Rounded.Person
              },
              contentDescription = if (state.settings.userAccount.isAuthenticated) {
                stringResource(R.string.wavedeck_account_2, state.settings.userAccount.displayName)
              } else {
                stringResource(R.string.sign_in_sign_up)
              },
              testTag = "top_auth_button",
              isSelected = currentRoute == ROUTE_AUTH,
              hasActiveDot = state.settings.userAccount.isAuthenticated,
              onClick = {
                selectedTopUtilityId = null
                navigateTo(ROUTE_AUTH)
              },
            ),
            TopActionItem(
              id = "settings",
              icon = Icons.Rounded.Settings,
              contentDescription = strings.settingsTitle,
              testTag = "top_settings_button",
              isSelected = currentRoute == ROUTE_SETTINGS,
              onClick = {
                selectedTopUtilityId = null
                navigateTo(ROUTE_SETTINGS)
              },
            ),
            TopActionItem(
              id = "driving",
              icon = Icons.Rounded.DirectionsCar,
              contentDescription = strings.drivingMode,
              testTag = "top_driving_mode_button",
              isSelected = currentRoute == ROUTE_DRIVING_MODE,
              onClick = {
                selectedTopUtilityId = null
                navigateTo(ROUTE_DRIVING_MODE)
              },
            ),
            TopActionItem(
              id = "theme",
              icon = if (state.settings.darkTheme) {
                Icons.Rounded.LightMode
              } else {
                Icons.Rounded.DarkMode
              },
              contentDescription = stringResource(R.string.toggle_light_or_dark_cockpit_theme),
              testTag = "theme_toggle_button",
              isSelected = selectedTopUtilityId == "theme" &&
                currentRoute != ROUTE_AUTH &&
                currentRoute != ROUTE_SETTINGS &&
                !state.showDiagnosticsSheet &&
                !state.showUpdateSheet,
              onClick = {
                selectedTopUtilityId = "theme"
                viewModel.toggleDarkTheme()
              },
            ),
            TopActionItem(
              id = "hardware",
              icon = if (state.diagnostics.hasInternalFmTransmitter) {
                Icons.Rounded.Radio
              } else {
                Icons.Outlined.Radio
              },
              contentDescription = if (state.diagnostics.hasInternalFmTransmitter) {
                stringResource(R.string.fm_transmitter_active)
              } else {
                stringResource(R.string.no_fm_transmitter_hardware)
              },
              testTag = "top_hardware_pill",
              isSelected = state.showDiagnosticsSheet,
              hasActiveDot = state.diagnostics.hasInternalFmTransmitter,
              onClick = {
                selectedTopUtilityId = null
                viewModel.setShowDiagnosticsSheet(true)
              },
            ),
            TopActionItem(
              id = "updates",
              icon = Icons.Rounded.SystemUpdate,
              contentDescription = stringResource(R.string.check_for_app_updates),
              testTag = "top_update_button",
              isSelected = state.showUpdateSheet,
              onClick = {
                selectedTopUtilityId = null
                viewModel.setShowUpdateSheet(true)
              },
            ),
          )

          FloatingGlassTopBar(
            title = "WaveDeck",
            items = topActionItems,
          )
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .nestedScroll(bottomBarNestedScrollConnection),
      ) {
        if (useNavRail && !isDrivingFullscreen && !isPipMode) {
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
          if (useNavRail && !isDrivingFullscreen && !isPipMode) {
            val activeTabRoute = when {
              state.activeTrack?.isLiveRadio == true -> ROUTE_RADIO
              state.activeTrack?.isVideo == true -> ROUTE_VIDEO
              else -> ROUTE_MEDIA
            }
            val showCloudStrip = cloudState.activeService != null && !isCloudPlayerVisibleInHub
            CloudMiniTransportStrip(
              cloudState = cloudState,
              visible = showCloudStrip,
              supportsPip = supportsPip,
              onTogglePlayPause = { CloudWebPlaybackManager.toggleMediaPlayback() },
              onOpenCloudPlayer = {
                CloudWebPlaybackManager.setPlayerExpanded(true)
                navigateTo(ROUTE_STREAMING_HUB)
              },
              onEnterPip = {
                CloudWebPlaybackManager.setPlayerExpanded(true)
                navigateTo(ROUTE_STREAMING_HUB)
                onEnterPip()
              },
              onStop = { CloudWebPlaybackManager.stopAndCloseSession(context) },
            )
            MiniTransportStrip(
              state = state,
              visible = currentRoute != activeTabRoute &&
                (currentRoute != ROUTE_TUNER || state.activeTrack?.isVideo == true) &&
                state.activeTrack != null &&
                (!showCloudStrip || state.playback.isPlaying),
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
                  onSelectTunerSource = { viewModel.setTunerAudioSource(it) },
                  onSeekClearChannel = { viewModel.jumpToRecommendedClearChannel() },
                  onRecallPreset = { viewModel.recallPreset(it) },
                  onSavePreset = { viewModel.saveCurrentToPreset(it) },
                  onToggleLowLatency = { viewModel.toggleLowLatencyMode() },
                  onToggleAntiWhine = { viewModel.toggleAntiWhineMode() },
                  onToggleKeepScreenAwake = { viewModel.toggleKeepScreenAwake() },
                  onActivateCabinBoost = { viewModel.applyCarCabinSpeakerBoost() },
                  onOpenConnectionGuide = { navigateTo(ROUTE_CAR_CONNECT) },
                  onLoadKsaPresets = { viewModel.loadSaudiArabiaPresets() },
                  onTogglePlayPause = { viewModel.toggleTunerPlayback() },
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
                  progressFlow = viewModel.playbackProgress,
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
                  progressFlow = viewModel.playbackProgress,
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
                  onSelectSpeakerProfile = { viewModel.selectSpeakerProfile(it) },
                  onApplyQuickMode = { viewModel.applyQuickSoundMode(it) },
                  onPreviewBandLevels = { viewModel.previewBandLevels(it) },
                  onCommitBandLevels = { viewModel.commitBandLevels(it) },
                  onPreviewSpatial8d = { period, depth -> viewModel.previewSpatial8d(period, depth) },
                  onCommitSpatial8d = { on, period, depth -> viewModel.commitSpatial8d(on, period, depth) },
                  onPreviewBassBoost = { viewModel.previewBassBoost(it) },
                  onCommitBassBoost = { viewModel.commitBassBoost(it) },
                  onPreviewWarmthBoost = { viewModel.previewWarmthBoost(it) },
                  onCommitWarmthBoost = { viewModel.commitWarmthBoost(it) },
                  onPreviewClarityBoost = { viewModel.previewClarityBoost(it) },
                  onCommitClarityBoost = { viewModel.commitClarityBoost(it) },
                  onPreviewVirtualizer = { viewModel.previewVirtualizer(it) },
                  onCommitVirtualizer = { viewModel.commitVirtualizer(it) },
                  onPreviewLoudnessGain = { viewModel.previewLoudnessGain(it) },
                  onCommitLoudnessGain = { viewModel.commitLoudnessGain(it) },
                  onToggleBassGuard = { viewModel.toggleBassGuard() },
                  onToggleAntiWhine = { viewModel.toggleAntiWhineMode() },
                  onResetEq = { viewModel.resetEq() },
                  onSaveCustomPresetName = { viewModel.saveCustomNamedPreset(it) },
                  onSaveCustomPresetCopy = { viewModel.saveCustomPresetAsCopy(it) },
                  onUpdateCustomPreset = { id, name, overwrite -> viewModel.updateCustomEqPreset(id, name, overwrite) },
                  onResaveActiveCustomPreset = { viewModel.resaveActiveCustomPreset() },
                  onApplyCustomPreset = { viewModel.applyCustomEqPreset(it) },
                  onDeleteCustomPreset = { viewModel.deleteCustomEqPreset(it) },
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
                  onSelectLanguage = { lang ->
                    viewModel.setLanguage(lang)
                    (context as? android.app.Activity)?.let { AppLocale.set(it, lang) }
                  },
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
              composable(ROUTE_AUTH) {
                AuthScreen(
                  state = state,
                  onSignInWithGoogle = { onResult -> viewModel.signInWithGoogle(onResult) },
                  onSignOut = {
                    viewModel.signOut()
                  },
                  onDeleteAccount = { onResult -> viewModel.deleteAccount(onResult) },
                  onBack = { navController.popBackStack() },
                )
              }
              composable(ROUTE_STREAMING_HUB) {
                if (BuildConfig.PLAY_STORE_BUILD) {
                  // Not in the Play build: leave if anything ever routes here.
                  LaunchedEffect(Unit) { navController.popBackStack() }
                  return@composable
                }
                StreamingSyncHubScreen(
                  state = state,
                  cloudState = cloudState,
                  services = allCloudServices,
                  supportsPip = supportsPip,
                  showAddDialog = showAddCloudAppDialog,
                  onSetShowAddDialog = { showAddCloudAppDialog = it },
                  onLaunchService = { service, url ->
                    launchCloudServiceInApp(service, url)
                  },
                  onToggleBackgroundPlay = { viewModel.toggleCloudBackgroundPlay() },
                  onToggleAutoPip = { viewModel.toggleCloudAutoPip() },
                  onAddCustomApp = { name, url, desktop, cb ->
                    viewModel.addCustomCloudApp(name, url, desktop, cb)
                  },
                  onRemoveCustomApp = { viewModel.removeCustomCloudApp(it) },
                  onEnterPip = onEnterPip,
                  onNavigateToAuth = { navigateTo(ROUTE_AUTH) },
                  onBack = { navController.popBackStack() },
                )
              }
            }

            if (cloudState.activeService != null) {
              CloudPlayerHost(
                cloudState = cloudState,
                services = allCloudServices,
                isVisibleInHub = isCloudPlayerVisibleInHub,
                isPipMode = isPipMode,
                supportsPip = supportsPip,
                onSelectService = { service ->
                  if (state.settings.userAccount.isAuthenticated) {
                    launchCloudServiceInApp(service, service.webUrl)
                  } else {
                    CloudWebPlaybackManager.setPlayerExpanded(false)
                    navigateTo(ROUTE_AUTH)
                  }
                },
                onOpenHubOverview = {
                  CloudWebPlaybackManager.setPlayerExpanded(false)
                },
                onEnterPip = onEnterPip,
                onOpenAddDialog = { showAddCloudAppDialog = true },
                onVerticalScrollDirection = { isScrollingDown ->
                  isBottomBarVisible = !isScrollingDown
                },
                modifier = Modifier.align(Alignment.BottomStart),
              )
            }
          }
        }
      }
    }

    if (!useNavRail && !isDrivingFullscreen && !isPipMode) {
      val activeTabRoute = when {
        state.activeTrack?.isLiveRadio == true -> ROUTE_RADIO
        state.activeTrack?.isVideo == true -> ROUTE_VIDEO
        else -> ROUTE_MEDIA
      }
      val showCloudStrip = cloudState.activeService != null && !isCloudPlayerVisibleInHub
      var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
      val bottomHideFraction by animateFloatAsState(
        targetValue = if (isBottomBarVisible) 0f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "bottomBarHideFraction",
      )
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .onSizeChanged { bottomOverlayHeightPx = it.height }
          .graphicsLayer {
            translationY = bottomHideFraction * (bottomOverlayHeightPx + 48f)
            alpha = (1f - bottomHideFraction).coerceIn(0f, 1f)
          },
      ) {
        CloudMiniTransportStrip(
          cloudState = cloudState,
          visible = showCloudStrip,
          supportsPip = supportsPip,
          floatingGlass = true,
          onTogglePlayPause = { CloudWebPlaybackManager.toggleMediaPlayback() },
          onOpenCloudPlayer = {
            CloudWebPlaybackManager.setPlayerExpanded(true)
            navigateTo(ROUTE_STREAMING_HUB)
          },
          onEnterPip = {
            CloudWebPlaybackManager.setPlayerExpanded(true)
            navigateTo(ROUTE_STREAMING_HUB)
            onEnterPip()
          },
          onStop = { CloudWebPlaybackManager.stopAndCloseSession(context) },
        )
        MiniTransportStrip(
          state = state,
          visible = currentRoute != activeTabRoute &&
            (currentRoute != ROUTE_TUNER || state.activeTrack?.isVideo == true) &&
            state.activeTrack != null &&
            (!showCloudStrip || state.playback.isPlaying),
          floatingGlass = true,
          onTogglePlayPause = { viewModel.togglePlayPause() },
          onOpenMedia = { navigateTo(activeTabRoute) },
        )
        BottomNavCarousel(
          items = navTabs,
          currentRoute = currentRoute,
          onSelectRoute = { navigateTo(it) },
        )
      }
    }
  }
}

@Composable
private fun CloudMiniTransportStrip(
  cloudState: CloudWebSessionState,
  visible: Boolean,
  supportsPip: Boolean,
  floatingGlass: Boolean = false,
  onTogglePlayPause: () -> Unit,
  onOpenCloudPlayer: () -> Unit,
  onEnterPip: () -> Unit,
  onStop: () -> Unit,
) {
  AnimatedVisibility(visible = visible) {
    val active = cloudState.activeService ?: return@AnimatedVisibility
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val glassShape = remember(floatingGlass) {
      if (floatingGlass) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp)
    }
    val glassColor = if (floatingGlass) {
      if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
      else Color.White.copy(alpha = 0.78f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val glassBorder = remember(floatingGlass, isDark, outlineVariant) {
      if (floatingGlass) {
        BorderStroke(
          1.dp,
          Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
              Color.White.copy(alpha = if (isDark) 0.12f else 0.35f),
            ),
          ),
        )
      } else {
        BorderStroke(1.dp, outlineVariant)
      }
    }

    Surface(
      onClick = onOpenCloudPlayer,
      shape = glassShape,
      color = glassColor,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = glassBorder,
      shadowElevation = if (floatingGlass) 10.dp else 0.dp,
      modifier = Modifier
        .then(
          if (floatingGlass) {
            Modifier
              .widthIn(max = 480.dp)
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 2.dp)
          } else {
            Modifier.fillMaxWidth()
          },
        )
        .testTag("cloud_mini_transport_strip"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = Color(active.badgeColorHex),
          shape = CircleShape,
          modifier = Modifier.size(10.dp),
        ) {}
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = cloudState.pageTitle.ifBlank { active.name },
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (cloudState.isMediaPlaying) {
              stringResource(R.string.playing_in_background, active.name)
            } else {
              stringResource(R.string.cloud_session_active, active.name)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onTogglePlayPause,
          modifier = Modifier.testTag("cloud_mini_play_pause_button"),
        ) {
          Icon(
            imageVector = if (cloudState.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (cloudState.isMediaPlaying) stringResource(R.string.pause_cloud_stream) else stringResource(R.string.play_cloud_stream),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        if (supportsPip) {
          IconButton(
            onClick = onEnterPip,
            modifier = Modifier.testTag("cloud_mini_pip_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PictureInPictureAlt,
              contentDescription = stringResource(R.string.floating_picture_in_picture),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        IconButton(
          onClick = onStop,
          modifier = Modifier.testTag("cloud_mini_stop_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.stop_cloud_playback),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun MiniTransportStrip(
  state: WaveDeckUiState,
  visible: Boolean,
  floatingGlass: Boolean = false,
  onTogglePlayPause: () -> Unit,
  onOpenMedia: () -> Unit,
) {
  AnimatedVisibility(visible = visible) {
    val active = state.activeTrack ?: return@AnimatedVisibility
    val freqText = String.format(Locale.US, "\u2066%.1f MHz\u2069", state.settings.frequencyMhz)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val glassShape = remember(floatingGlass) {
      if (floatingGlass) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp)
    }
    val glassColor = if (floatingGlass) {
      if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
      else Color.White.copy(alpha = 0.78f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val glassBorder = remember(floatingGlass, isDark, outlineVariant) {
      if (floatingGlass) {
        BorderStroke(
          1.dp,
          Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
              Color.White.copy(alpha = if (isDark) 0.12f else 0.35f),
            ),
          ),
        )
      } else {
        BorderStroke(1.dp, outlineVariant)
      }
    }

    Surface(
      onClick = onOpenMedia,
      shape = glassShape,
      color = glassColor,
      // The translucent color has no automatic text color, which left the title black.
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = glassBorder,
      shadowElevation = if (floatingGlass) 10.dp else 0.dp,
      modifier = Modifier
        .then(
          if (floatingGlass) {
            Modifier
              .widthIn(max = 480.dp)
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 2.dp)
          } else {
            Modifier.fillMaxWidth()
          },
        )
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
            contentDescription = if (state.playback.isPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

/** Opens an installed app, or its Google Play page when it is not installed. */
private fun openInstalledAppOrStore(context: Context, packageName: String) {
  val launch = context.packageManager.getLaunchIntentForPackage(packageName)
  val intent = launch ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
  intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  try {
    context.startActivity(intent)
  } catch (_: android.content.ActivityNotFoundException) {
    context.startActivity(
      Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  }
}
