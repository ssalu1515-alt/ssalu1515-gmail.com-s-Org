package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.CloudServiceDescriptor
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.CloudWebSessionState
import com.example.model.CustomCloudApp
import com.example.ui.WaveDeckUiState

fun buildAllCloudServices(customApps: List<CustomCloudApp>): List<CloudServiceDescriptor> {
  val builtIn = listOf(
    CloudServiceDescriptor(
      id = "youtube",
      name = "YouTube",
      category = "Video & Music Player",
      description = "Watch and stream YouTube videos, live music, channels, and playlists in-app with background play & Google login.",
      webUrl = "https://m.youtube.com",
      searchUrl = "https://m.youtube.com/results?search_query=car+music",
      badgeColorHex = 0xFFFF0000L,
      defaultDesktopMode = false,
      isCustom = false,
    ),
    CloudServiceDescriptor(
      id = "spotify",
      name = "Spotify",
      category = "Mobile Web Player",
      description = "Stream millions of songs, albums, and road trip playlists directly inside WaveDeck with background audio.",
      webUrl = "https://open.spotify.com",
      searchUrl = "https://open.spotify.com/search",
      badgeColorHex = 0xFF1DB954L,
      defaultDesktopMode = false,
      isCustom = false,
    ),
    CloudServiceDescriptor(
      id = "soundcloud",
      name = "SoundCloud",
      category = "Creator & DJ Sets",
      description = "Discover underground sets, DJ mixes, electronic beats, and independent artist tracks in-app.",
      webUrl = "https://m.soundcloud.com",
      searchUrl = "https://m.soundcloud.com/search",
      badgeColorHex = 0xFFFF5500L,
      defaultDesktopMode = false,
      isCustom = false,
    ),
    CloudServiceDescriptor(
      id = "apple_music",
      name = "Apple Music",
      category = "Mobile Web Player",
      description = "Listen to albums, playlists, spatial tracks, and stations directly inside WaveDeck with Apple ID sign-in.",
      webUrl = "https://music.apple.com",
      searchUrl = "https://music.apple.com/us/search",
      badgeColorHex = 0xFFFA243CL,
      defaultDesktopMode = false,
      isCustom = false,
    ),
  )

  val custom = customApps.map { app ->
    CloudServiceDescriptor(
      id = app.id,
      name = app.name,
      category = app.category,
      description = "Custom added cloud app (${app.url}) with mobile view and background audio & video playback.",
      webUrl = app.url,
      searchUrl = app.url,
      badgeColorHex = 0xFF3F8EFCL,
      defaultDesktopMode = false,
      isCustom = true,
    )
  }
  return builtIn + custom
}

private fun artworkForServiceId(id: String): Int = when (id) {
  "youtube" -> R.drawable.img_deck_hero
  "spotify" -> R.drawable.img_album_neon
  "soundcloud" -> R.drawable.img_album_desert
  "apple_music" -> R.drawable.img_album_acoustic
  else -> R.drawable.img_deck_hero
}

@Composable
fun StreamingSyncHubScreen(
  state: WaveDeckUiState,
  cloudState: CloudWebSessionState,
  services: List<CloudServiceDescriptor>,
  supportsPip: Boolean,
  showAddDialog: Boolean,
  onSetShowAddDialog: (Boolean) -> Unit,
  onLaunchService: (CloudServiceDescriptor, String) -> Unit,
  onToggleBackgroundPlay: () -> Unit,
  onToggleAutoPip: () -> Unit,
  onAddCustomApp: (String, String, Boolean, (Boolean, String) -> Unit) -> Unit,
  onRemoveCustomApp: (String) -> Unit,
  onEnterPip: () -> Unit,
  onNavigateToAuth: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val userAccount = state.settings.userAccount
  val isAuthenticated = userAccount.isAuthenticated

  if (showAddDialog) {
    AddCloudAppDialog(
      onDismiss = { onSetShowAddDialog(false) },
      onAdd = { name, url, desktop, cb ->
        onAddCustomApp(name, url, desktop) { ok, msg ->
          cb(ok, msg)
          if (ok) onSetShowAddDialog(false)
        }
      },
    )
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Quick Service Navigation Bar
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        item {
          FilterChip(
            selected = true,
            onClick = {},
            label = { Text("Hub Overview") },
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
          val isRunning = cloudState.activeService?.id == service.id
          FilterChip(
            selected = isRunning,
            onClick = { onLaunchService(service, service.webUrl) },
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
            onClick = { onSetShowAddDialog(true) },
            label = { Text("Add App") },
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

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Active Background Session Banner (if minimized while running)
      val runningService = cloudState.activeService
      if (runningService != null) {
        item {
          Card(
            modifier = Modifier
              .widthIn(max = 640.dp)
              .fillMaxWidth(),
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  color = Color(runningService.badgeColorHex),
                  shape = CircleShape,
                  modifier = Modifier.size(12.dp),
                ) {}
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${runningService.name} · Running in Background",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Text(
                    text = cloudState.pageTitle.ifBlank { cloudState.currentUrl },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { CloudWebPlaybackManager.setPlayerExpanded(true) },
                  modifier = Modifier.weight(1f).testTag("resume_cloud_player_button"),
                ) {
                  Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Open Player")
                }

                OutlinedButton(
                  onClick = { CloudWebPlaybackManager.toggleMediaPlayback() },
                  modifier = Modifier.testTag("bg_card_play_pause_button"),
                ) {
                  Icon(
                    imageVector = if (cloudState.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (cloudState.isMediaPlaying) "Pause" else "Play",
                    modifier = Modifier.size(18.dp),
                  )
                }

                if (supportsPip) {
                  OutlinedButton(
                    onClick = {
                      CloudWebPlaybackManager.setPlayerExpanded(true)
                      onEnterPip()
                    },
                    modifier = Modifier.testTag("bg_card_pip_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PictureInPictureAlt,
                      contentDescription = "Picture in Picture",
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }

                OutlinedButton(
                  onClick = { CloudWebPlaybackManager.stopAndCloseSession(context) },
                  colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                  ),
                  modifier = Modifier.testTag("bg_card_stop_button"),
                ) {
                  Icon(imageVector = Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }

      // Header Banner & Account Card
      item {
        Card(
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
          shape = MaterialTheme.shapes.large,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Surface(
              color = when {
                !isAuthenticated -> MaterialTheme.colorScheme.secondaryContainer
                userAccount.authProvider == "apple" -> Color.Black
                userAccount.authProvider == "google" -> MaterialTheme.colorScheme.surfaceContainerHighest
                else -> MaterialTheme.colorScheme.primaryContainer
              },
              shape = CircleShape,
              modifier = Modifier.size(56.dp),
            ) {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
              ) {
                when {
                  !isAuthenticated -> {
                    Icon(
                      imageVector = Icons.Rounded.Lock,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.size(30.dp),
                    )
                  }
                  userAccount.authProvider == "google" -> {
                    Image(
                      painter = painterResource(id = R.drawable.ic_google_logo),
                      contentDescription = "Google Account",
                      modifier = Modifier.size(28.dp),
                    )
                  }
                  userAccount.authProvider == "apple" -> {
                    Image(
                      painter = painterResource(id = R.drawable.ic_apple_logo),
                      contentDescription = "Apple ID",
                      modifier = Modifier.size(28.dp),
                    )
                  }
                  else -> {
                    Icon(
                      imageVector = Icons.Rounded.VerifiedUser,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(32.dp),
                    )
                  }
                }
              }
            }

            Text(
              text = if (isAuthenticated) {
                "Cloud Streaming & Background Hub · ${userAccount.displayName}"
              } else {
                "In-App Streaming & Account Hub"
              },
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )

            Text(
              text = if (isAuthenticated) {
                "Signed in as ${userAccount.email}. Play YouTube, Spotify, SoundCloud, Apple Music, or any custom cloud app in-app with uninterrupted background audio & video."
              } else {
                "Play original YouTube, Spotify, SoundCloud, Apple Music, and custom cloud apps directly inside WaveDeck with background audio & video. Sign up or sign in to unlock all platforms."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            if (isAuthenticated) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = onNavigateToAuth,
                  modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("manage_account_button"),
                ) {
                  Icon(imageVector = Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Account")
                }

                Button(
                  onClick = { onSetShowAddDialog(true) },
                  modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("add_custom_cloud_app_button"),
                ) {
                  Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Add Cloud App")
                }
              }
            } else {
              Button(
                onClick = onNavigateToAuth,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("streaming_hub_signup_button"),
              ) {
                Icon(imageVector = Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Up / Sign In Required")
              }
            }
          }
        }
      }

      // Background Audio & Video Controls Card
      item {
        Card(
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Background Audio & Video Playback",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleBackgroundPlay() },
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = "Background Play for All Cloud Apps",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                  text = "Keep YouTube, Spotify, SoundCloud, Apple Music & added apps playing across WaveDeck tabs, other apps, and screen off.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = state.settings.cloudBackgroundPlayEnabled,
                onCheckedChange = { onToggleBackgroundPlay() },
                modifier = Modifier.testTag("cloud_background_play_switch"),
              )
            }

            if (supportsPip) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onToggleAutoPip() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                  Text(
                    text = "Auto Picture-in-Picture on Home",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  )
                  Text(
                    text = "Float active cloud video in a PiP window over Maps or other apps when leaving WaveDeck.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = state.settings.cloudAutoPipEnabled,
                  onCheckedChange = { onToggleAutoPip() },
                  modifier = Modifier.testTag("cloud_auto_pip_switch"),
                )
              }
            }
          }
        }
      }

      // Streaming Services List (Built-in + Custom Added)
      items(services, key = { it.id }) { service ->
        StreamingServiceCard(
          service = service,
          isAuthenticated = isAuthenticated,
          isRunning = cloudState.activeService?.id == service.id,
          onLaunch = {
            if (isAuthenticated) {
              onLaunchService(service, service.webUrl)
            } else {
              onNavigateToAuth()
            }
          },
          onSearch = {
            if (isAuthenticated) {
              onLaunchService(service, service.searchUrl)
            } else {
              onNavigateToAuth()
            }
          },
          onRemove = if (service.isCustom) {
            {
              if (cloudState.activeService?.id == service.id) {
                CloudWebPlaybackManager.stopAndCloseSession(context)
              }
              onRemoveCustomApp(service.id)
            }
          } else {
            null
          },
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }
    }
  }
}

@Composable
private fun StreamingServiceCard(
  service: CloudServiceDescriptor,
  isAuthenticated: Boolean,
  isRunning: Boolean,
  onLaunch: () -> Unit,
  onSearch: () -> Unit,
  onRemove: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val badgeColor = Color(service.badgeColorHex)
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(
      width = if (isRunning) 1.5.dp else 1.dp,
      color = if (isRunning) badgeColor else MaterialTheme.colorScheme.outlineVariant,
    ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(MaterialTheme.shapes.medium)
          .background(Color.Black),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = artworkForServiceId(service.id)),
          contentDescription = service.name,
          contentScale = ContentScale.Crop,
          alpha = 0.85f,
          modifier = Modifier.fillMaxSize(),
        )
        Surface(
          color = badgeColor,
          shape = CircleShape,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(4.dp)
            .size(14.dp),
        ) {}
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            color = badgeColor.copy(alpha = 0.2f),
            shape = CircleShape,
          ) {
            Text(
              text = service.category,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = badgeColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }

          if (isRunning) {
            Surface(
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
              shape = CircleShape,
            ) {
              Text(
                text = "Active",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          } else if (isAuthenticated) {
            Surface(
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
              shape = CircleShape,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(10.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                  text = "Bg Play",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        Text(
          text = service.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = service.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (onRemove != null) {
            IconButton(
              onClick = onRemove,
              modifier = Modifier.size(34.dp).testTag("remove_${service.id}_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove ${service.name}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Button(
            onClick = onLaunch,
            colors = if (isAuthenticated) {
              ButtonDefaults.buttonColors()
            } else {
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
              )
            },
            modifier = Modifier
              .height(40.dp)
              .testTag("launch_${service.id}_button"),
          ) {
            Icon(
              imageVector = if (isAuthenticated) Icons.Rounded.PlayArrow else Icons.Rounded.Lock,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (!isAuthenticated) "Unlock" else if (isRunning) "Open" else "Play")
          }
        }

        if (isAuthenticated && !service.isCustom) {
          OutlinedButton(
            onClick = onSearch,
            modifier = Modifier
              .height(34.dp)
              .testTag("search_${service.id}_button"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Search", style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}

@Composable
fun AddCloudAppDialog(
  onDismiss: () -> Unit,
  onAdd: (String, String, Boolean, (Boolean, String) -> Unit) -> Unit,
) {
  var nameText by remember { mutableStateOf("") }
  var urlText by remember { mutableStateOf("") }
  var desktopMode by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val quickPresets = listOf(
    Triple("YouTube Music", "https://music.youtube.com", false),
    Triple("Twitch", "https://m.twitch.tv", false),
    Triple("Mixcloud", "https://www.mixcloud.com", false),
    Triple("Deezer", "https://www.deezer.com", false),
    Triple("Tidal", "https://listen.tidal.com", false),
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Add Cloud Audio / Video App",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Any added cloud streaming site runs inside WaveDeck with persistent login and background audio/video.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(quickPresets) { (presetName, presetUrl, presetDesktop) ->
            FilterChip(
              selected = urlText == presetUrl,
              onClick = {
                nameText = presetName
                urlText = presetUrl
                desktopMode = presetDesktop
                errorText = null
              },
              label = { Text(presetName, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        OutlinedTextField(
          value = nameText,
          onValueChange = {
            nameText = it
            errorText = null
          },
          label = { Text("App Name (e.g. Mixcloud)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("custom_cloud_name_input"),
        )

        OutlinedTextField(
          value = urlText,
          onValueChange = {
            urlText = it
            errorText = null
          },
          label = { Text("Website URL (https://...)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("custom_cloud_url_input"),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { desktopMode = !desktopMode },
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = desktopMode,
            onCheckedChange = { desktopMode = it },
          )
          Text(
            text = "Use Desktop Web Player Mode",
            style = MaterialTheme.typography.bodySmall,
          )
        }

        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onAdd(nameText, urlText, desktopMode) { ok, msg ->
            if (!ok) errorText = msg
          }
        },
        modifier = Modifier.testTag("confirm_add_cloud_app_button"),
      ) {
        Text("Add App")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}
