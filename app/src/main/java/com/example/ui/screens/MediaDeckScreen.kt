package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.*
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.DeviceMediaScanner
import com.example.audio.PlaybackProgress
import com.example.model.MediaFilter
import com.example.model.MediaTrackItem
import com.example.ui.WaveDeckUiState
import com.example.ui.components.AudioNowPlayingStage
import com.example.ui.components.MusicLibraryTrackRow
import com.example.ui.components.MusicPlayerTransportBar
import com.example.ui.components.MusicUtilityControlsRow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun MediaDeckScreen(
  state: WaveDeckUiState,
  progressFlow: StateFlow<PlaybackProgress>,
  onSelectFilter: (MediaFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onAddStreamUrl: (String) -> Unit,
  onSelectTrack: (MediaTrackItem) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSkipTrack: (Int) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onCyclePlaybackSpeed: () -> Unit,
  onCycleSleepTimer: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onPlayAllAudio: () -> Unit,
  onShuffleAllAudio: () -> Unit,
  onAudioPermissionResult: () -> Unit,
  onLinkFolderUri: (Uri) -> Unit,
  onRefreshDeviceMedia: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showUrlDialog by remember { mutableStateOf(false) }

  val audioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    onAudioPermissionResult()
  }

  val folderSyncLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { uri ->
    if (uri != null) {
      onLinkFolderUri(uri)
    }
  }

  if (showUrlDialog) {
    AddAudioStreamDialog(
      onDismiss = { showUrlDialog = false },
      onConfirm = { url ->
        onAddStreamUrl(url)
        showUrlDialog = false
      },
    )
  }

  val isAudioLoadedInPlayer = state.activeTrack?.let { !it.isVideo && !it.isLiveRadio } == true
  val displayedAudio = state.activeAudioTrack
  val isPlayingThisAudio = state.isAudioPlaying
  val isActiveFavorite = displayedAudio != null &&
    state.settings.favoriteTrackIds.contains(displayedAudio.id)

  val audioFilters = remember {
    listOf(MediaFilter.ALL, MediaFilter.DEVICE, MediaFilter.FAVORITES)
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Now Playing Mobile Music Player Card
    item(key = "audio_now_playing_card", contentType = "now_playing_card") {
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
        Column(modifier = Modifier.fillMaxWidth()) {
          AudioNowPlayingStage(
            activeTrack = displayedAudio,
            isPlaying = isPlayingThisAudio,
            lowLatencyMode = state.settings.lowLatencyMode,
            lowMotion = state.settings.reducedMotion || state.settings.lowPerformanceMode,
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = displayedAudio?.title ?: stringResource(R.string.no_music_selected),
                  style = MaterialTheme.typography.titleLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("active_track_title"),
                )
                Text(
                  text = if (displayedAudio != null) {
                    "${displayedAudio.artist} · ${displayedAudio.album}"
                  } else {
                    stringResource(R.string.pick_a_built_in_song_below)
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (displayedAudio != null) {
                IconButton(
                  onClick = { onToggleFavorite(displayedAudio.id) },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("active_track_favorite_button"),
                ) {
                  Icon(
                    imageVector = if (isActiveFavorite) {
                      Icons.Rounded.Favorite
                    } else {
                      Icons.Outlined.FavoriteBorder
                    },
                    contentDescription = if (isActiveFavorite) {
                      stringResource(R.string.remove_active_track_from_favorites)
                    } else {
                      stringResource(R.string.add_active_track_to_favorites)
                    },
                    tint = if (isActiveFavorite) {
                      MaterialTheme.colorScheme.error
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
              }
            }

            AnimatedVisibility(visible = isAudioLoadedInPlayer && state.playback.errorMessage != null) {
              state.playback.errorMessage?.let { err ->
                Surface(
                  color = MaterialTheme.colorScheme.errorContainer,
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(10.dp),
                  )
                }
              }
            }

            AudioSeekBarSection(
              progressFlow = progressFlow,
              isAudioLoadedInPlayer = isAudioLoadedInPlayer,
              fallbackDurationLabel = displayedAudio?.durationLabel ?: "00:16",
              onSeekTo = onSeekTo,
            )

            MusicPlayerTransportBar(
              isPlaying = isPlayingThisAudio,
              shuffleEnabled = state.settings.shuffleEnabled,
              repeatMode = state.settings.repeatMode,
              onToggleShuffle = onToggleShuffle,
              onSkipPrevious = { onSkipTrack(-1) },
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = { onSkipTrack(1) },
              onCycleRepeatMode = onCycleRepeatMode,
            )

            MusicUtilityControlsRow(
              playbackSpeed = state.settings.playbackSpeed,
              sleepTimerMinutesLeft = state.sleepTimerMinutesLeft,
              onCyclePlaybackSpeed = onCyclePlaybackSpeed,
              onCycleSleepTimer = onCycleSleepTimer,
              onOpenStreamUrl = { showUrlDialog = true },
            )
          }
        }
      }
    }

    // Music Library Header + Mobile Music Sync + Play All / Shuffle + Search
    item(key = "music_library_header", contentType = "library_header") {
      val allAudioCount = state.tracks.count { !it.isVideo && !it.isLiveRadio }
      val mobileAudioCount = state.deviceAudioCount
      val favAudioCount = state.tracks.count {
        !it.isVideo && !it.isLiveRadio && state.settings.favoriteTrackIds.contains(it.id)
      }
      val needsAudioPerm = DeviceMediaScanner.requiresRuntimeAudioPermission() && !state.hasAudioPermission

      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.music_library),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.mobile_built_in, mobileAudioCount, allAudioCount - mobileAudioCount),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onRefreshDeviceMedia,
            modifier = Modifier
              .size(48.dp)
              .testTag("refresh_audio_library_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.refresh_mobile_audio_and_downloads),
            )
          }
        }

        // Mobile & Downloaded Audio Auto-Scan Card
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = if (needsAudioPerm) {
                stringResource(R.string.show_all_mobile_songs_new_downloads)
              } else {
                stringResource(R.string.mobile_music_downloads_synced)
              },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = if (needsAudioPerm) {
                stringResource(R.string.allow_audio_access_once_to_list)
              } else {
                stringResource(R.string.new_songs_downloaded_to_your_phone)
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (needsAudioPerm) {
                Button(
                  onClick = {
                    audioPermissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
                  },
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("grant_audio_permission_button"),
                ) {
                  Text(stringResource(R.string.allow_mobile_audio), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
              OutlinedButton(
                onClick = { folderSyncLauncher.launch(null) },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("sync_audio_folder_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.FolderOpen,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.sync_folder), maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = onPlayAllAudio,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("play_all_music_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.play_all_music))
          }
          OutlinedButton(
            onClick = onShuffleAllAudio,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("shuffle_all_music_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shuffle,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.shuffle_music))
          }
        }

        OutlinedTextField(
          value = state.mediaSearchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(stringResource(R.string.filter_songs_artists_or_genres)) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
            )
          },
          trailingIcon = {
            if (state.mediaSearchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(
                  imageVector = Icons.Rounded.Clear,
                  contentDescription = stringResource(R.string.clear_search),
                )
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("music_library_search_input"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(audioFilters) { filter ->
            val count = when (filter) {
              MediaFilter.ALL -> allAudioCount
              MediaFilter.DEVICE -> mobileAudioCount
              MediaFilter.FAVORITES -> favAudioCount
              else -> allAudioCount
            }
            val selected = when (filter) {
              MediaFilter.FAVORITES -> state.mediaFilter == MediaFilter.FAVORITES
              MediaFilter.DEVICE -> state.mediaFilter == MediaFilter.DEVICE
              else -> state.mediaFilter != MediaFilter.FAVORITES && state.mediaFilter != MediaFilter.DEVICE
            }
            val labelText = when (filter) {
              MediaFilter.ALL -> stringResource(R.string.all_songs, count)
              MediaFilter.DEVICE -> stringResource(R.string.mobile, count)
              MediaFilter.FAVORITES -> stringResource(R.string.favorites, count)
              else -> "${filter.uiLabel()} ($count)"
            }
            FilterChip(
              selected = selected,
              onClick = { onSelectFilter(filter) },
              label = { Text(labelText) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("media_filter_${filter.name.lowercase(Locale.US)}"),
            )
          }
        }
      }
    }

    if (state.audioLibraryTracks.isEmpty()) {
      item(key = "music_empty_card", contentType = "empty_card") {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = if (state.mediaFilter == MediaFilter.FAVORITES) {
                stringResource(R.string.no_favorite_songs_yet)
              } else {
                stringResource(R.string.no_matching_songs_found)
              },
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = if (state.mediaFilter == MediaFilter.FAVORITES) {
                stringResource(R.string.tap_the_heart_icon_on_any_2)
              } else {
                stringResource(R.string.clear_the_filter_text_or_switch_2)
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(
        items = state.audioLibraryTracks,
        key = { it.id },
        contentType = { "music_track_row" },
      ) { track ->
        val selected = isAudioLoadedInPlayer && track.id == state.activeTrack?.id
        val isFav = state.settings.favoriteTrackIds.contains(track.id)
        MusicLibraryTrackRow(
          track = track,
          isSelected = selected,
          isPlaying = isPlayingThisAudio && selected,
          isFavorite = isFav,
          onSelect = { onSelectTrack(track) },
          onToggleFavorite = { onToggleFavorite(track.id) },
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }
    }
  }
}

@Composable
private fun AudioSeekBarSection(
  progressFlow: StateFlow<PlaybackProgress>,
  isAudioLoadedInPlayer: Boolean,
  fallbackDurationLabel: String,
  onSeekTo: (Long) -> Unit,
) {
  ForceLtr {
  val progress by progressFlow.collectAsStateWithLifecycle()
  // 0 while loading: a full bar at 00:00 would be wrong.
  val hasDuration = isAudioLoadedInPlayer && progress.durationMs > 0L
  val duration = if (hasDuration) {
    progress.durationMs.coerceAtLeast(1L)
  } else {
    16_000L
  }
  val currentPos = if (hasDuration) {
    progress.currentPositionMs.coerceIn(0L, duration)
  } else {
    0L
  }
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  val sliderValue = if (isDragging) {
    dragFraction
  } else {
    currentPos.toFloat() / duration.toFloat()
  }

  Column {
    Slider(
      value = sliderValue.coerceIn(0f, 1f),
      enabled = hasDuration,
      onValueChange = { fraction ->
        isDragging = true
        dragFraction = fraction
      },
      onValueChangeFinished = {
        onSeekTo((dragFraction * duration).toLong())
        isDragging = false
      },
      colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
      ),
      modifier = Modifier.testTag("media_seek_slider"),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = formatDuration(currentPos),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = if (hasDuration) {
          formatDuration(progress.durationMs)
        } else {
          fallbackDurationLabel
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
  }
}

@Composable
private fun AddAudioStreamDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var urlText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.add_audio_stream_url)) },
    text = {
      OutlinedTextField(
        value = urlText,
        onValueChange = { urlText = it },
        label = { Text(stringResource(R.string.direct_audio_url_mp3_aac_hls)) },
        placeholder = { Text("https://...") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("stream_url_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(urlText) },
        enabled = urlText.trim().startsWith("http", ignoreCase = true),
        modifier = Modifier.testTag("confirm_stream_url_button"),
      ) {
        Text(stringResource(R.string.load))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

private fun formatDuration(ms: Long): String {
  if (ms <= 0L) return "00:00"
  val totalSeconds = ms / 1000L
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
