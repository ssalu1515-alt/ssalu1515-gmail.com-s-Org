package com.example.ui.components

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.audio.CloudServiceDescriptor
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.CloudWebSessionState

/**
 * Persistent host for the in-app Cloud Streaming WebView.
 * When visible in the Cloud Hub or PiP mode, renders full-screen/player UI.
 * When minimized or when the user navigates to another WaveDeck tab (Tuner, EQ, Radio, etc.),
 * keeps the WebView mounted at its full size inside a clipped 1.dp box, so audio/video continues.
 * The page itself must not shrink: YouTube pauses its player when the page becomes 1x1.
 */
@Composable
fun CloudPlayerHost(
  cloudState: CloudWebSessionState,
  services: List<CloudServiceDescriptor>,
  isVisibleInHub: Boolean,
  isPipMode: Boolean,
  supportsPip: Boolean,
  onSelectService: (CloudServiceDescriptor) -> Unit,
  onOpenHubOverview: () -> Unit,
  onEnterPip: () -> Unit,
  onOpenAddDialog: () -> Unit,
  onVerticalScrollDirection: (isScrollingDown: Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val currentService = cloudState.activeService ?: return
  val showFullUi = isVisibleInHub || isPipMode
  var playerSize by remember { mutableStateOf(IntSize.Zero) }

  val rootModifier = if (showFullUi) {
    modifier
      .fillMaxSize()
      .background(if (isPipMode) Color.Black else MaterialTheme.colorScheme.background)
  } else {
    modifier
      .size(1.dp)
      .clipToBounds()
      .alpha(0.01f)
  }

  Column(modifier = rootModifier) {
    if (isVisibleInHub && !isPipMode) {
      // Quick Service Switcher Bar
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        LazyRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          item {
            FilterChip(
              selected = false,
              onClick = onOpenHubOverview,
              label = { Text(stringResource(R.string.hub_overview)) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Stream,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              colors = FilterChipDefaults.filterChipColors(),
              modifier = Modifier.testTag("hub_tab_overview"),
            )
          }

          items(services, key = { it.id }) { service ->
            val isSelected = currentService.id == service.id
            FilterChip(
              selected = isSelected,
              onClick = { onSelectService(service) },
              label = { Text(service.name) },
              leadingIcon = {
                Surface(
                  color = Color(service.badgeColorHex),
                  shape = CircleShape,
                  modifier = Modifier.size(10.dp),
                ) {}
              },
              colors = FilterChipDefaults.filterChipColors(),
              modifier = Modifier.testTag("hub_tab_${service.id}"),
            )
          }

          item {
            FilterChip(
              selected = false,
              onClick = onOpenAddDialog,
              label = { Text(stringResource(R.string.add_app)) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              modifier = Modifier.testTag("hub_tab_add_app"),
            )
          }
        }
      }

      // Player Control Header
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            IconButton(
              onClick = {
                if (!CloudWebPlaybackManager.goBack()) {
                  onOpenHubOverview()
                }
              },
              modifier = Modifier.size(36.dp).testTag("in_app_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                modifier = Modifier.size(20.dp),
              )
            }

            IconButton(
              onClick = { CloudWebPlaybackManager.goForward() },
              enabled = cloudState.canGoForward,
              modifier = Modifier.size(36.dp).testTag("in_app_forward_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.forward),
                modifier = Modifier.size(20.dp),
              )
            }

            IconButton(
              onClick = { CloudWebPlaybackManager.reload() },
              modifier = Modifier.size(36.dp).testTag("in_app_refresh_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.reload_page),
                modifier = Modifier.size(20.dp),
              )
            }

            Column(
              modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
              verticalArrangement = Arrangement.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  color = Color(currentService.badgeColorHex),
                  shape = CircleShape,
                  modifier = Modifier.size(8.dp),
                ) {}
                Text(
                  text = currentService.name,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = cloudState.pageTitle.ifBlank { cloudState.currentUrl },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            // Play/Pause media inside WebView
            IconButton(
              onClick = { CloudWebPlaybackManager.toggleMediaPlayback() },
              modifier = Modifier.size(36.dp).testTag("in_app_play_pause_button"),
            ) {
              Icon(
                imageVector = if (cloudState.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (cloudState.isMediaPlaying) stringResource(R.string.pause_stream) else stringResource(R.string.play_stream),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }

            // Floating PiP video button
            if (supportsPip) {
              IconButton(
                onClick = onEnterPip,
                modifier = Modifier.size(36.dp).testTag("in_app_pip_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PictureInPictureAlt,
                  contentDescription = stringResource(R.string.floating_picture_in_picture_video),
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            // Desktop / Mobile View Toggle
            IconButton(
              onClick = { CloudWebPlaybackManager.toggleDesktopMode() },
              modifier = Modifier.size(36.dp).testTag("in_app_desktop_toggle"),
            ) {
              Icon(
                imageVector = if (cloudState.isDesktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.PhoneAndroid,
                contentDescription = if (cloudState.isDesktopMode) stringResource(R.string.desktop_view_active) else stringResource(R.string.mobile_view_active),
                tint = if (cloudState.isDesktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }

            // Minimize to background (keeps audio/video playing)
            IconButton(
              onClick = onOpenHubOverview,
              modifier = Modifier.size(36.dp).testTag("in_app_minimize_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.minimize_player_to_background),
                modifier = Modifier.size(22.dp),
              )
            }

            // Close and stop playback
            IconButton(
              onClick = { CloudWebPlaybackManager.stopAndCloseSession(context) },
              modifier = Modifier.size(36.dp).testTag("in_app_close_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.stop_playback_and_close_player),
                modifier = Modifier.size(18.dp),
              )
            }
          }

          if (cloudState.pageProgress < 1.0f) {
            LinearProgressIndicator(
              progress = { cloudState.pageProgress },
              modifier = Modifier.fillMaxWidth().height(2.dp),
              color = Color(currentService.badgeColorHex),
            )
          }
        }
      }
    }

    // Persistent WebView / Fullscreen Video Host
    val webBoxModifier = if (showFullUi) {
      Modifier.weight(1f).fillMaxWidth().onSizeChanged { if (!isPipMode) playerSize = it }
    } else if (playerSize != IntSize.Zero) {
      with(LocalDensity.current) { Modifier.requiredSize(playerSize.width.toDp(), playerSize.height.toDp()) }
    } else {
      Modifier.fillMaxSize()
    }
    // Hidden behind another tab: screen readers must not read the page.
    val accessibility = if (showFullUi) {
      View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    } else {
      View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    Box(modifier = webBoxModifier) {
      // Keep the WebView mounted persistently so background audio/video never drops.
      // Keyed on the generation so a WebView recreated after a renderer crash is attached.
      key(cloudState.webViewGeneration) {
        AndroidView(
          factory = { ctx ->
            val wv = CloudWebPlaybackManager.getOrCreateWebView(ctx)
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.onVerticalScrollDirection = onVerticalScrollDirection
            wv
          },
          update = { wv ->
            wv.onVerticalScrollDirection = onVerticalScrollDirection
            wv.importantForAccessibility = accessibility
          },
          modifier = if (cloudState.customFullscreenView != null) {
            Modifier.size(1.dp).alpha(0.01f)
          } else {
            Modifier.fillMaxSize().testTag("in_app_webview")
          },
        )
      }

      val fullscreenView = cloudState.customFullscreenView
      if (fullscreenView != null) {
        AndroidView(
          factory = {
            (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
            fullscreenView
          },
          update = { it.importantForAccessibility = accessibility },
          modifier = Modifier.fillMaxSize().background(Color.Black),
        )
      }
    }
  }
}
