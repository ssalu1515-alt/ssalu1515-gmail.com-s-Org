package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.localization.*
import com.example.audio.PlaybackProgress
import com.example.model.MediaTrackItem
import com.example.model.VideoFilter
import com.example.model.VideoResizeOption
import com.example.ui.WaveDeckUiState
import com.example.ui.components.MusicPlayerTransportBar
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun VideoDeckScreen(
  state: WaveDeckUiState,
  progressFlow: StateFlow<PlaybackProgress>,
  player: ExoPlayer,
  onSelectFilter: (VideoFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onAddVideoUrl: (String) -> Unit,
  onSelectVideo: (MediaTrackItem) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekRelative: (Long) -> Unit,
  onSkipVideo: (Int) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  onCyclePlaybackSpeed: () -> Unit,
  onCycleSleepTimer: () -> Unit,
  onCycleResizeMode: () -> Unit,
  onToggleFavorite: (String) -> Unit,
  onPlayAllVideos: () -> Unit,
  onShuffleAllVideos: () -> Unit,
  onToggleFullscreen: (Boolean) -> Unit,
  onLinkFolderUri: (Uri) -> Unit,
  onPickVideos: (List<Uri>) -> Unit,
  onRefreshDeviceMedia: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showVideoUrlDialog by remember { mutableStateOf(false) }

  val videoFolderSyncLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { uri ->
    if (uri != null) {
      onLinkFolderUri(uri)
    }
  }

  val videoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(50),
  ) { uris ->
    if (uris.isNotEmpty()) {
      onPickVideos(uris)
    }
  }

  val isVideoLoadedInPlayer = state.activeTrack?.isVideo == true
  val displayedVideo = state.activeVideoTrack
  val isPlayingThisVideo = state.isVideoPlaying
  val isActiveFavorite = displayedVideo != null &&
    state.settings.favoriteTrackIds.contains(displayedVideo.id)

  val exoResizeMode = when (state.videoResizeMode) {
    VideoResizeOption.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoResizeOption.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    VideoResizeOption.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
  }

  if (state.isVideoFullscreen && isVideoLoadedInPlayer) {
    BackHandler { onToggleFullscreen(false) }
    Dialog(
      onDismissRequest = { onToggleFullscreen(false) },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black),
      ) {
        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              this.player = player
              this.resizeMode = exoResizeMode
              useController = true
              layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            }
          },
          update = { view ->
            if (view.player !== player) {
              view.player = player
            }
            if (view.resizeMode != exoResizeMode) {
              view.resizeMode = exoResizeMode
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
        FilledTonalIconButton(
          onClick = { onToggleFullscreen(false) },
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(18.dp)
            .testTag("video_close_fullscreen_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.exit_fullscreen_video),
          )
        }
      }
    }
  }

  if (showVideoUrlDialog) {
    AddVideoStreamDialog(
      onDismiss = { showVideoUrlDialog = false },
      onConfirm = { url ->
        onAddVideoUrl(url)
        showVideoUrlDialog = false
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Video Player Stage Card
    item(key = "video_stage_card", contentType = "video_stage_card") {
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
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(MaterialTheme.shapes.large)
              .background(Color.Black),
          ) {
            if (isVideoLoadedInPlayer && !state.isVideoFullscreen) {
              AndroidView(
                factory = { ctx ->
                  PlayerView(ctx).apply {
                    this.player = player
                    this.resizeMode = exoResizeMode
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                      ViewGroup.LayoutParams.MATCH_PARENT,
                      ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                  }
                },
                update = { view ->
                  if (view.player !== player) {
                    view.player = player
                  }
                  if (view.resizeMode != exoResizeMode) {
                    view.resizeMode = exoResizeMode
                  }
                },
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Image(
                painter = painterResource(id = displayedVideo?.artworkResId ?: R.drawable.img_deck_hero),
                contentDescription = displayedVideo?.title ?: stringResource(R.string.video_preview),
                contentScale = ContentScale.Crop,
                alpha = 0.72f,
                modifier = Modifier.fillMaxSize(),
              )
              FilledTonalIconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                  .align(Alignment.Center)
                  .size(64.dp)
                  .testTag("video_stage_play_overlay"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(R.string.play_video),
                  modifier = Modifier.size(36.dp),
                )
              }
            }

            // Top-left Buffer / Quality Pill
            Surface(
              color = Color.Black.copy(alpha = 0.68f),
              shape = MaterialTheme.shapes.small,
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            ) {
              Text(
                text = if (state.settings.lowLatencyMode) stringResource(R.string.hd_video_250ms) else stringResource(R.string.hd_video),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }

            // Top-right Fullscreen & Resize buttons
            Row(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(
                onClick = onCycleResizeMode,
                color = Color.Black.copy(alpha = 0.65f),
                shape = CircleShape,
                modifier = Modifier.testTag("video_resize_overlay_button"),
              ) {
                Text(
                  text = state.videoResizeMode.uiLabel().uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
              if (isVideoLoadedInPlayer) {
                IconButton(
                  onClick = { onToggleFullscreen(true) },
                  modifier = Modifier
                    .size(36.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                    .testTag("video_fullscreen_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = stringResource(R.string.fullscreen_video),
                    tint = Color.White,
                  )
                }
              }
            }
          }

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
                  text = displayedVideo?.title ?: stringResource(R.string.no_video_selected),
                  style = MaterialTheme.typography.titleLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("active_video_title"),
                )
                Text(
                  text = if (displayedVideo != null) {
                    "${displayedVideo.artist} · ${displayedVideo.album}"
                  } else {
                    stringResource(R.string.pick_a_built_in_video_below)
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (displayedVideo != null) {
                IconButton(
                  onClick = { onToggleFavorite(displayedVideo.id) },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("active_video_favorite_button"),
                ) {
                  Icon(
                    imageVector = if (isActiveFavorite) {
                      Icons.Rounded.Favorite
                    } else {
                      Icons.Outlined.FavoriteBorder
                    },
                    contentDescription = if (isActiveFavorite) {
                      stringResource(R.string.remove_video_from_favorites)
                    } else {
                      stringResource(R.string.add_video_to_favorites)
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

            AnimatedVisibility(visible = isVideoLoadedInPlayer && state.playback.errorMessage != null) {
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

            VideoSeekBarSection(
              progressFlow = progressFlow,
              isVideoLoadedInPlayer = isVideoLoadedInPlayer,
              fallbackDurationLabel = displayedVideo?.durationLabel ?: "00:14",
              onSeekTo = onSeekTo,
            )

            MusicPlayerTransportBar(
              isPlaying = isPlayingThisVideo,
              shuffleEnabled = state.settings.shuffleEnabled,
              repeatMode = state.settings.repeatMode,
              onToggleShuffle = onToggleShuffle,
              onSkipPrevious = { onSkipVideo(-1) },
              onTogglePlayPause = onTogglePlayPause,
              onSkipNext = { onSkipVideo(1) },
              onCycleRepeatMode = onCycleRepeatMode,
            )

            // Video Player Utility Chips: -10s, +10s, Aspect, Speed, Sleep, Video URL
            LazyRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              item {
                AssistChip(
                  onClick = { onSeekRelative(-10_000L) },
                  enabled = isVideoLoadedInPlayer,
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Replay10,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text("\u2066-10s\u2069") },
                  modifier = Modifier.testTag("video_replay_10_chip"),
                )
              }
              item {
                AssistChip(
                  onClick = { onSeekRelative(10_000L) },
                  enabled = isVideoLoadedInPlayer,
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Forward10,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text("\u2066+10s\u2069") },
                  modifier = Modifier.testTag("video_forward_10_chip"),
                )
              }
              item {
                AssistChip(
                  onClick = onCycleResizeMode,
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.AspectRatio,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(state.videoResizeMode.uiLabel()) },
                  modifier = Modifier.testTag("video_aspect_chip"),
                )
              }
              item {
                val speedText = String.format(Locale.US, "%.2gx", state.settings.playbackSpeed)
                AssistChip(
                  onClick = onCyclePlaybackSpeed,
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Speed,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(stringResource(R.string.speed, speedText)) },
                  modifier = Modifier.testTag("video_speed_chip"),
                )
              }
              item {
                val timerText = if (state.sleepTimerMinutesLeft != null) {
                  stringResource(R.string.sleep_m, state.sleepTimerMinutesLeft)
                } else {
                  stringResource(R.string.sleep_timer)
                }
                AssistChip(
                  onClick = onCycleSleepTimer,
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Bedtime,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  colors = if (state.sleepTimerMinutesLeft != null) {
                    AssistChipDefaults.assistChipColors(
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  } else {
                    AssistChipDefaults.assistChipColors()
                  },
                  label = { Text(timerText) },
                  modifier = Modifier.testTag("video_sleep_timer_chip"),
                )
              }
              item {
                AssistChip(
                  onClick = { showVideoUrlDialog = true },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Link,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(stringResource(R.string.video_url)) },
                  modifier = Modifier.testTag("add_video_url_button"),
                )
              }
            }
          }
        }
      }
    }

    // Video Library Section + Mobile Downloads Auto-Sync
    item(key = "video_library_header", contentType = "video_library_header") {
      val allVideosCount = state.tracks.count { it.isVideo }
      val mobileVideosCount = state.deviceVideoCount
      val favVideosCount = state.tracks.count {
        it.isVideo && state.settings.favoriteTrackIds.contains(it.id)
      }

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
              text = stringResource(R.string.video_library),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.mobile_built_in, mobileVideosCount, allVideosCount - mobileVideosCount),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onRefreshDeviceMedia,
            modifier = Modifier
              .size(48.dp)
              .testTag("refresh_video_library_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.refresh_mobile_videos_and_downloads),
            )
          }
        }

        // Mobile Videos & Downloads Auto-Sync Card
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
              text = stringResource(R.string.mobile_videos_downloads),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = stringResource(R.string.link_your_downloads_or_movies_folder),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = { videoFolderSyncLauncher.launch(null) },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("sync_video_folder_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.FolderOpen,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.sync_folder), maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = {
                  videoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("pick_mobile_videos_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.VideoLibrary,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.pick_videos), maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          FilledTonalButton(
            onClick = onPlayAllVideos,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("play_all_videos_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.play_all_videos))
          }
          OutlinedButton(
            onClick = onShuffleAllVideos,
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("shuffle_all_videos_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shuffle,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.shuffle_videos))
          }
        }

        OutlinedTextField(
          value = state.videoSearchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(stringResource(R.string.filter_videos_visuals_or_genres)) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
            )
          },
          trailingIcon = {
            if (state.videoSearchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(
                  imageVector = Icons.Rounded.Clear,
                  contentDescription = stringResource(R.string.clear_video_search),
                )
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("video_library_search_input"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(VideoFilter.entries) { filter ->
            val count = when (filter) {
              VideoFilter.ALL -> allVideosCount
              VideoFilter.DEVICE -> mobileVideosCount
              VideoFilter.FAVORITES -> favVideosCount
            }
            val selected = state.videoFilter == filter
            FilterChip(
              selected = selected,
              onClick = { onSelectFilter(filter) },
              label = { Text("${filter.uiLabel()} ($count)") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("video_filter_${filter.name.lowercase(Locale.US)}"),
            )
          }
        }
      }
    }

    if (state.videoLibraryTracks.isEmpty()) {
      item(key = "video_empty_card", contentType = "empty_card") {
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
              imageVector = Icons.Rounded.Videocam,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = if (state.videoFilter == VideoFilter.FAVORITES) {
                stringResource(R.string.no_favorite_videos_yet)
              } else {
                stringResource(R.string.no_matching_videos_found)
              },
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = if (state.videoFilter == VideoFilter.FAVORITES) {
                stringResource(R.string.tap_the_heart_icon_on_any)
              } else {
                stringResource(R.string.clear_the_filter_text_or_switch)
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(
        items = state.videoLibraryTracks,
        key = { it.id },
        contentType = { "video_row" },
      ) { video ->
        val selected = isVideoLoadedInPlayer && video.id == state.activeTrack?.id
        val isFav = state.settings.favoriteTrackIds.contains(video.id)
        VideoLibraryRow(
          video = video,
          isSelected = selected,
          isPlaying = isPlayingThisVideo && selected,
          isFavorite = isFav,
          onSelect = { onSelectVideo(video) },
          onToggleFavorite = { onToggleFavorite(video.id) },
          modifier = Modifier.widthIn(max = 640.dp),
        )
      }
    }
  }
}

@Composable
private fun VideoSeekBarSection(
  progressFlow: StateFlow<PlaybackProgress>,
  isVideoLoadedInPlayer: Boolean,
  fallbackDurationLabel: String,
  onSeekTo: (Long) -> Unit,
) {
  ForceLtr {
  val progress by progressFlow.collectAsStateWithLifecycle()
  // 0 while loading: a full bar at 00:00 would be wrong.
  val hasDuration = isVideoLoadedInPlayer && progress.durationMs > 0L
  val duration = if (hasDuration) {
    progress.durationMs.coerceAtLeast(1L)
  } else {
    14_000L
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
      modifier = Modifier.testTag("video_seek_slider"),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = formatVideoDuration(currentPos),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = if (hasDuration) {
          formatVideoDuration(progress.durationMs)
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
private fun VideoLibraryRow(
  video: MediaTrackItem,
  isSelected: Boolean,
  isPlaying: Boolean,
  isFavorite: Boolean,
  onSelect: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (isSelected) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(
      1.dp,
      if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onSelect)
      .testTag("video_row_${video.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // 16:9 Widescreen Video Thumbnail
      Box(
        modifier = Modifier
          .width(88.dp)
          .height(52.dp)
          .clip(MaterialTheme.shapes.small)
          .background(Color.Black),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = video.artworkResId ?: R.drawable.img_deck_hero),
          contentDescription = video.title,
          contentScale = ContentScale.Crop,
          alpha = if (isSelected) 0.55f else 0.85f,
          modifier = Modifier.fillMaxSize(),
        )
        Icon(
          imageVector = if (isSelected && isPlaying) {
            Icons.Rounded.GraphicEq
          } else {
            Icons.Rounded.PlayArrow
          },
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier
            .size(24.dp)
            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            .padding(3.dp),
        )
        Surface(
          color = Color.Black.copy(alpha = 0.78f),
          shape = MaterialTheme.shapes.extraSmall,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(3.dp),
        ) {
          Text(
            text = video.durationLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = video.title,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
          ),
          color = if (isSelected) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurface
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${video.artist} · ${video.album}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (video.isDeviceFile) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ) {
              Text(
                text = video.sourceLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            shape = CircleShape,
          ) {
            Text(
              text = video.genre,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier
          .size(48.dp)
          .testTag("favorite_video_${video.id}"),
      ) {
        Icon(
          imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = if (isFavorite) stringResource(R.string.remove_from_favorites) else stringResource(R.string.add_to_favorites),
          tint = if (isFavorite) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
      }
    }
  }
}

@Composable
private fun AddVideoStreamDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var urlText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.add_video_stream_url)) },
    text = {
      OutlinedTextField(
        value = urlText,
        onValueChange = { urlText = it },
        label = { Text(stringResource(R.string.direct_video_url_mp4_hls)) },
        placeholder = { Text("https://...") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("video_stream_url_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(urlText) },
        enabled = urlText.trim().startsWith("http", ignoreCase = true),
        modifier = Modifier.testTag("confirm_video_stream_url_button"),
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

private fun formatVideoDuration(ms: Long): String {
  if (ms <= 0L) return "00:00"
  val totalSeconds = ms / 1000L
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
