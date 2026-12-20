package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.ForceLtr
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.WaveDeckUiState
import com.example.ui.localization.AppStrings
import java.util.Locale

@Composable
fun DrivingModeScreen(
  state: WaveDeckUiState,
  strings: AppStrings,
  onTogglePlayPause: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onToggleFavoriteActive: () -> Unit,
  onExit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onExit)

  val activeTrack = state.activeTrack
  val freqText = String.format(Locale.US, "\u2066%.1f MHz\u2069", state.settings.frequencyMhz)
  val isFavorite = if (activeTrack?.isLiveRadio == true) {
    val radioUuid = activeTrack.id.removePrefix("radio_")
    state.settings.favoriteRadioStations.any { it.stationUuid == radioUuid }
  } else if (activeTrack != null) {
    state.settings.favoriteTrackIds.contains(activeTrack.id)
  } else {
    false
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top Minimal Status Bar
      Row(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.medium,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DirectionsCar,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text = "$freqText · ${state.diagnostics.activeOutputLabel}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        OutlinedButton(
          onClick = onExit,
          modifier = Modifier
            .height(54.dp)
            .testTag("driving_exit_button"),
        ) {
          Icon(imageVector = Icons.Rounded.Close, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.exitDrivingMode)
        }
      }

      // Giant Center Now Playing Info
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text = when {
              state.playback.isReconnecting -> stringResource(R.string.reconnecting)
              activeTrack?.isLiveRadio == true -> stringResource(R.string.live_radio_250ms)
              activeTrack?.isVideo == true -> stringResource(R.string.video_audio)
              else -> stringResource(R.string.car_music_deck)
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }

        Text(
          text = activeTrack?.title ?: stringResource(R.string.ready_to_play),
          style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("driving_active_title"),
        )

        Text(
          text = state.playback.liveMetadataTitle
            ?: activeTrack?.artist
            ?: stringResource(R.string.wavedeck_cockpit),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Giant Oversized Driving Controls
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        ForceLtr {
Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilledTonalIconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
              .size(76.dp)
              .testTag("driving_prev_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(R.string.previous),
              modifier = Modifier.size(38.dp),
            )
          }

          FilledIconButton(
            onClick = onTogglePlayPause,
            colors = IconButtonDefaults.filledIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
              .size(104.dp)
              .testTag("driving_play_pause_button"),
          ) {
            Icon(
              imageVector = if (state.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (state.playback.isPlaying) stringResource(R.string.pause) else stringResource(R.string.play),
              modifier = Modifier.size(54.dp),
            )
          }

          FilledTonalIconButton(
            onClick = onSkipNext,
            modifier = Modifier
              .size(76.dp)
              .testTag("driving_next_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = stringResource(R.string.next),
              modifier = Modifier.size(38.dp),
            )
          }
        }
}

        Surface(
          onClick = onToggleFavoriteActive,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.large,
          modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .testTag("driving_favorite_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = null,
              tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = if (isFavorite) stringResource(R.string.saved_to_favorites) else stringResource(R.string.save_current_to_favorites),
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      }
    }
  }
}
