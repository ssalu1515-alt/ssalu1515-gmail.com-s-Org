package com.example.ui.components

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.localization.*
import com.example.model.MediaTrackItem
import com.example.model.RepeatModeOption
import java.util.Locale
import kotlin.math.sin

@Composable
fun AudioNowPlayingStage(
  activeTrack: MediaTrackItem?,
  isPlaying: Boolean,
  lowLatencyMode: Boolean,
  lowMotion: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val artworkId = activeTrack?.artworkResId ?: R.drawable.img_deck_hero
  Box(
    modifier = modifier
      .fillMaxWidth()
      .aspectRatio(16f / 10f)
      .clip(MaterialTheme.shapes.large)
      .background(Color.Black),
  ) {
    // Tinted background artwork
    Image(
      painter = painterResource(id = artworkId),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      alpha = 0.42f,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Black.copy(alpha = 0.35f),
              Color.Black.copy(alpha = 0.84f),
            ),
          ),
        ),
    )

    // Centered crisp square album cover
    Surface(
      shape = MaterialTheme.shapes.large,
      shadowElevation = 10.dp,
      border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.18f)),
      modifier = Modifier
        .align(Alignment.Center)
        .padding(bottom = 18.dp)
        .size(134.dp),
    ) {
      Image(
        painter = painterResource(id = artworkId),
        contentDescription = activeTrack?.title ?: stringResource(R.string.album_cover_art),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Live animated music spectrum bars at bottom
    DeckSpectrumOverlay(
      isPlaying = isPlaying && !lowMotion,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(48.dp)
        .padding(horizontal = 20.dp, vertical = 6.dp),
    )

    // Top-left buffer badge
    Surface(
      color = Color.Black.copy(alpha = 0.65f),
      shape = MaterialTheme.shapes.small,
      modifier = Modifier
        .align(Alignment.TopStart)
        .padding(10.dp),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Speed,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = if (lowLatencyMode) stringResource(R.string.low_latency_250ms) else stringResource(R.string.standard_buffer),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }

    // Top-right genre badge
    if (activeTrack != null) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(10.dp),
      ) {
        Text(
          text = activeTrack.genre.uppercase(Locale.US),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@Composable
fun MusicPlayerTransportBar(
  isPlaying: Boolean,
  shuffleEnabled: Boolean,
  repeatMode: RepeatModeOption,
  onToggleShuffle: () -> Unit,
  onSkipPrevious: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onCycleRepeatMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ForceLtr {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onToggleShuffle,
      modifier = Modifier
        .size(48.dp)
        .testTag("shuffle_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Shuffle,
        contentDescription = if (shuffleEnabled) stringResource(R.string.shuffle_on) else stringResource(R.string.shuffle_off),
        tint = if (shuffleEnabled) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      )
    }

    FilledTonalIconButton(
      onClick = onSkipPrevious,
      modifier = Modifier
        .size(50.dp)
        .testTag("skip_previous_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = stringResource(R.string.previous_track),
        modifier = Modifier.size(28.dp),
      )
    }

    FilledIconButton(
      onClick = onTogglePlayPause,
      colors = IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ),
      modifier = Modifier
        .size(64.dp)
        .testTag("media_play_pause_button"),
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
        modifier = Modifier.size(34.dp),
      )
    }

    FilledTonalIconButton(
      onClick = onSkipNext,
      modifier = Modifier
        .size(50.dp)
        .testTag("skip_next_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = stringResource(R.string.next_track),
        modifier = Modifier.size(28.dp),
      )
    }

    IconButton(
      onClick = onCycleRepeatMode,
      modifier = Modifier
        .size(48.dp)
        .testTag("repeat_mode_button"),
    ) {
      val repeatIcon = when (repeatMode) {
        RepeatModeOption.ONE -> Icons.Rounded.RepeatOne
        RepeatModeOption.ALL,
        RepeatModeOption.OFF -> Icons.Rounded.Repeat
      }
      val repeatTint = when (repeatMode) {
        RepeatModeOption.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
        RepeatModeOption.ALL,
        RepeatModeOption.ONE -> MaterialTheme.colorScheme.primary
      }
      Icon(
        imageVector = repeatIcon,
        contentDescription = repeatMode.uiLabel(),
        tint = repeatTint,
      )
    }
  }
  }
}

@Composable
fun MusicUtilityControlsRow(
  playbackSpeed: Float,
  sleepTimerMinutesLeft: Int?,
  onCyclePlaybackSpeed: () -> Unit,
  onCycleSleepTimer: () -> Unit,
  onOpenStreamUrl: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(horizontal = 2.dp),
  ) {
    item {
      val speedText = String.format(Locale.US, "%.2gx", playbackSpeed)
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
        modifier = Modifier.testTag("playback_speed_chip"),
      )
    }

    item {
      val timerText = if (sleepTimerMinutesLeft != null) {
        stringResource(R.string.sleep_m, sleepTimerMinutesLeft)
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
        colors = if (sleepTimerMinutesLeft != null) {
          AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        } else {
          AssistChipDefaults.assistChipColors()
        },
        label = { Text(timerText) },
        modifier = Modifier.testTag("sleep_timer_chip"),
      )
    }

    item {
      AssistChip(
        onClick = onOpenStreamUrl,
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Link,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = { Text(stringResource(R.string.stream_url)) },
        modifier = Modifier.testTag("add_stream_url_button"),
      )
    }
  }
}

@Composable
fun MusicLibraryTrackRow(
  track: MediaTrackItem,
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
      .testTag("track_row_${track.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Album Artwork / Video Thumbnail
      Box(
        modifier = Modifier
          .size(52.dp)
          .clip(MaterialTheme.shapes.small)
          .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
      ) {
        if (!track.isVideo) {
          Image(
            painter = painterResource(id = track.artworkResId ?: R.drawable.img_deck_hero),
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Videocam,
            contentDescription = stringResource(R.string.video),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (isSelected) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = 0.52f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
              contentDescription = if (isPlaying) stringResource(R.string.playing) else stringResource(R.string.ready),
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = track.title,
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
          text = "${track.artist} · ${track.album}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (track.isDeviceFile) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ) {
              Text(
                text = track.sourceLabel,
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
              text = track.genre,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          Text(
            text = track.durationLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier = Modifier
          .size(48.dp)
          .testTag("favorite_track_${track.id}"),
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
fun DeckSpectrumOverlay(
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val phase = if (isPlaying) {
    val transition = rememberInfiniteTransition(label = "spectrum")
    val animatedPhase by transition.animateFloat(
      initialValue = 0f,
      targetValue = 6.283185f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1200, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "phase",
    )
    animatedPhase
  } else {
    0f
  }

  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val barBrush = remember(secondary, primary) {
    Brush.verticalGradient(listOf(secondary, primary))
  }

  Canvas(modifier = modifier) {
    val barCount = 24
    val spacing = size.width / barCount
    val barWidth = spacing * 0.56f
    val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    for (i in 0 until barCount) {
      val amplitude = if (isPlaying) {
        0.25f + 0.72f * ((sin(phase + i * 0.45f) + 1f) * 0.5f) *
          ((sin(phase * 1.7f - i * 0.25f) + 1.4f) / 2.4f)
      } else {
        0.14f
      }
      val barHeight = size.height * amplitude.coerceIn(0.1f, 0.95f)
      val x = i * spacing + (spacing - barWidth) / 2f
      val top = size.height - barHeight
      drawRoundRect(
        brush = barBrush,
        topLeft = Offset(x, top),
        size = Size(barWidth, barHeight),
        cornerRadius = corner,
      )
    }
  }
}
