package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.TunerAudioSource
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.ui.WaveDeckUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TunerScreen(
  state: WaveDeckUiState,
  onStepFrequency: (Int) -> Unit,
  onSetFrequency: (Double) -> Unit,
  onSelectRegion: (FmRegion) -> Unit,
  onSelectTunerSource: (TunerAudioSource) -> Unit,
  onSeekClearChannel: () -> Unit,
  onRecallPreset: (FmPresetSlot) -> Unit,
  onSavePreset: (Int) -> Unit,
  onToggleLowLatency: () -> Unit,
  onToggleAntiWhine: () -> Unit,
  onToggleKeepScreenAwake: () -> Unit,
  onActivateCabinBoost: () -> Unit,
  onOpenConnectionGuide: () -> Unit,
  onLoadKsaPresets: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onOpenDiagnostics: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenUpdates: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val region = state.settings.region
  val freqText = String.format(Locale.US, "%.1f", state.settings.frequencyMhz)
  val tunedStation = state.tunedFmStation
  val isLiveFmMode = state.tunerAudioSource == TunerAudioSource.LIVE_FM
  val isTunerActive = state.isTunerPlaying

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Hardware honesty banner
    item {
      Surface(
        onClick = onOpenDiagnostics,
        color = if (state.diagnostics.hasInternalFmTransmitter) {
          MaterialTheme.colorScheme.tertiaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
          1.dp,
          if (state.diagnostics.hasInternalFmTransmitter) {
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
          } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          },
        ),
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .testTag("tuner_hardware_banner"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = stringResource(R.string.hardware_status_details),
            tint = MaterialTheme.colorScheme.primary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (state.diagnostics.hasInternalFmTransmitter) {
                stringResource(R.string.internal_fm_tx_hardware_detected)
              } else {
                stringResource(R.string.companion_tuner_mode_no_internal_fm)
              },
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.phones_cannot_broadcast_rf_radio_waves, state.diagnostics.activeOutputLabel),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Main FM Radio Dial Card
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Top Region & Output Pill Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = MaterialTheme.shapes.small,
            ) {
              Text(
                text = stringResource(R.string.fm_radio, region.uiLabel().uppercase()),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
            val badgeText = when {
              isLiveFmMode && state.playback.isReconnecting -> stringResource(R.string.reconnecting_2)
              isLiveFmMode && state.playback.isBuffering && state.activeTrack?.isLiveRadio == true -> stringResource(R.string.buffering)
              isLiveFmMode && isTunerActive -> stringResource(R.string.live_fm)
              isLiveFmMode && state.isLoadingTunerFm -> stringResource(R.string.tuning)
              !isLiveFmMode && isTunerActive -> stringResource(R.string.deck_audio)
              else -> stringResource(R.string.standby)
            }
            Surface(
              color = if (isTunerActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
              } else {
                MaterialTheme.colorScheme.secondaryContainer
              },
              shape = MaterialTheme.shapes.small,
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isTunerActive) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          // Live FM vs Deck Audio mode switcher
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TunerAudioSource.entries.forEach { source ->
              val selected = state.tunerAudioSource == source
              FilterChip(
                selected = selected,
                onClick = { onSelectTunerSource(source) },
                leadingIcon = {
                  Icon(
                    imageVector = if (source == TunerAudioSource.LIVE_FM) {
                      Icons.Rounded.Radio
                    } else {
                      Icons.Rounded.MusicNote
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = {
                  Text(
                    text = if (source == TunerAudioSource.LIVE_FM) stringResource(R.string.live_fm_stations) else stringResource(R.string.deck_audio_2),
                    style = MaterialTheme.typography.labelMedium,
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("tuner_source_${source.name.lowercase(Locale.US)}"),
              )
            }
          }

          // Giant Frequency Readout
          Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 2.dp),
          ) {
            Text(
              text = freqText,
              style = MaterialTheme.typography.displayLarge.copy(
                color = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("frequency_readout"),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.mhz),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(bottom = 8.dp),
            )
          }

          // Tuned Station / RDS Info Pill
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
              1.dp,
              if (isTunerActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
              } else {
                MaterialTheme.colorScheme.outlineVariant
              },
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("tuned_station_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = if (isLiveFmMode) Icons.Rounded.Radio else Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (isTunerActive) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.size(20.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                val primaryText = if (isLiveFmMode) {
                  when {
                    tunedStation != null -> tunedStation.name
                    state.isLoadingTunerFm -> stringResource(R.string.finding_live_fm_stations)
                    else -> stringResource(R.string.offline_deck_audio_fallback_ready)
                  }
                } else {
                  state.activeAudioTrack?.title ?: stringResource(R.string.deck_audio_2)
                }
                val secondaryText = if (isLiveFmMode) {
                  when {
                    state.playback.errorMessage != null && state.activeTrack?.isLiveRadio == true ->
                      state.playback.errorMessage ?: stringResource(R.string.stream_error_tap_for_next_station)
                    !state.playback.liveMetadataTitle.isNullOrBlank() && isTunerActive ->
                      "♪ ${state.playback.liveMetadataTitle}"
                    tunedStation != null -> {
                      val place = tunedStation.country.ifBlank { region.uiLabel() }
                      "$place · ${tunedStation.codec} ${tunedStation.bitrateKbps} kbps · ${state.diagnostics.activeOutputLabel}"
                    }
                    state.isLoadingTunerFm -> stringResource(R.string.connecting_to_regional_fm_directory)
                    else -> stringResource(R.string.tap_play_to_play_built_in, state.diagnostics.activeOutputLabel)
                  }
                } else {
                  stringResource(R.string.playing_through_bluetooth_aux_fm_adapter, state.diagnostics.activeOutputLabel)
                }
                Text(
                  text = primaryText,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = secondaryText,
                  style = MaterialTheme.typography.bodySmall,
                  color = if (state.playback.errorMessage != null && state.activeTrack?.isLiveRadio == true) {
                    MaterialTheme.colorScheme.error
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          // Interactive FM Ruler / Dial Canvas
          FmScaleDial(
            frequencyMhz = state.settings.frequencyMhz,
            region = region,
            onFrequencyChange = onSetFrequency,
          )

          // Step - / Play / Step + Controls
          ForceLtr {
Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilledTonalIconButton(
              onClick = { onStepFrequency(-1) },
              modifier = Modifier
                .size(54.dp)
                .testTag("freq_step_down_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.tune_frequency_down),
                modifier = Modifier.size(30.dp),
              )
            }

            Button(
              onClick = onTogglePlayPause,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (isTunerActive) {
                  MaterialTheme.colorScheme.secondary
                } else {
                  MaterialTheme.colorScheme.primary
                },
                contentColor = if (isTunerActive) {
                  MaterialTheme.colorScheme.onSecondary
                } else {
                  MaterialTheme.colorScheme.onPrimary
                },
              ),
              modifier = Modifier
                .height(54.dp)
                .weight(1f)
                .padding(horizontal = 14.dp)
                .testTag("tuner_play_pause_button"),
            ) {
              Icon(
                imageVector = if (isTunerActive) {
                  Icons.Rounded.Pause
                } else {
                  Icons.Rounded.PlayArrow
                },
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(8.dp))
              val playButtonLabel = when {
                isLiveFmMode && isTunerActive -> stringResource(R.string.pause_fm)
                isLiveFmMode && state.playback.isBuffering && state.activeTrack?.isLiveRadio == true -> stringResource(R.string.buffering_fm)
                isLiveFmMode && state.isLoadingTunerFm && tunedStation == null -> stringResource(R.string.tuning_fm)
                isLiveFmMode -> stringResource(R.string.play_fm_radio)
                isTunerActive -> stringResource(R.string.pause_deck)
                else -> stringResource(R.string.play_deck_audio)
              }
              Text(
                text = playButtonLabel,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            FilledTonalIconButton(
              onClick = { onStepFrequency(1) },
              modifier = Modifier
                .size(54.dp)
                .testTag("freq_step_up_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.tune_frequency_up),
                modifier = Modifier.size(30.dp),
              )
            }
          }
}

          // Guard band helper + Equalizer shortcut
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onSeekClearChannel,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("clear_channel_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.clear_channel), maxLines = 1)
            }
            FilledTonalButton(
              onClick = onOpenEqualizer,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("open_eq_shortcut_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.tune_eq), maxLines = 1)
            }
          }
        }
      }
    }

    // Region Band Selector
    item {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.fm_band_region),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(FmRegion.entries) { itemRegion ->
            val selected = itemRegion == region
            FilterChip(
              selected = selected,
              onClick = { onSelectRegion(itemRegion) },
              label = {
                Text(
                  "${itemRegion.uiLabel()} (\u2066${itemRegion.minFreqMhz}–${itemRegion.maxFreqMhz}\u2069)",
                  style = MaterialTheme.typography.labelMedium,
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("region_chip_${itemRegion.name.lowercase(Locale.US)}"),
            )
          }
        }
      }
    }

    // 6 Preset Car Slots
    item {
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
              text = stringResource(R.string.car_station_presets),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.tap_to_tune_play_long_press),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (region == FmRegion.SAUDI_ARABIA) {
            FilledTonalButton(
              onClick = onLoadKsaPresets,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("load_ksa_presets_button"),
            ) {
              Text(stringResource(R.string.load_ksa_fm), style = MaterialTheme.typography.labelMedium)
            }
          }
        }

        val rows = state.settings.presets.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          rows.forEach { rowSlots ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              rowSlots.forEach { slot ->
                val isCurrent = abs(slot.frequencyMhz - state.settings.frequencyMhz) < 0.05
                PresetTile(
                  slot = slot,
                  isActive = isCurrent,
                  onRecall = { onRecallPreset(slot) },
                  onSave = { onSavePreset(slot.slotIndex) },
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }

    // Audio Output & Low-Latency Engine Card
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Column {
                Text(
                  text = stringResource(R.string.low_latency_audio_pipeline),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.t_250_ms_playback_buffer_for_responsive),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = state.settings.lowLatencyMode,
              onCheckedChange = { onToggleLowLatency() },
              modifier = Modifier.testTag("low_latency_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
              )
              Column {
                Text(
                  text = stringResource(R.string.car_anti_whine_filter),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.stops_high_pitched_aux_fm_peeee),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = state.settings.antiWhineEnabled,
              onCheckedChange = { onToggleAntiWhine() },
              modifier = Modifier.testTag("anti_whine_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Speaker,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.output_route, state.diagnostics.activeOutputLabel),
                style = MaterialTheme.typography.labelLarge,
              )
              Text(
                text = stringResource(R.string.hz_frames_buf, state.diagnostics.audioSampleRateHz, state.diagnostics.bufferFrames),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // No-Accessory Car Cabin Mode Card
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.DirectionsCar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column {
                Text(
                  text = stringResource(R.string.no_adapter_car_cabin_mode),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.keep_screen_awake_on_dash_boost),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = state.settings.keepScreenAwake,
              onCheckedChange = { onToggleKeepScreenAwake() },
              modifier = Modifier.testTag("keep_screen_awake_switch"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilledTonalButton(
              onClick = onActivateCabinBoost,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("cabin_boost_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.cabin_boost), maxLines = 1)
            }
            OutlinedButton(
              onClick = onOpenConnectionGuide,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("car_setup_guide_button"),
            ) {
              Text(stringResource(R.string.car_setup_guide), maxLines = 1)
            }
          }
        }
      }
    }

    // App Version & Updates Card
    item {
      Surface(
        onClick = onOpenUpdates,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .testTag("open_updates_card_button"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = stringResource(R.string.app_updates),
            tint = MaterialTheme.colorScheme.secondary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_updates_2),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = stringResource(R.string.v_build, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) +
                if (BuildConfig.PLAY_STORE_BUILD) stringResource(R.string.updates_through_google_play) else stringResource(R.string.check_google_play_or_release_feed),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              text = stringResource(R.string.check),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }
      }
    }

    item {
      AnimatedVisibility(visible = state.statusBannerMessage != null) {
        state.statusBannerMessage?.let { msg ->
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
              .widthIn(max = 640.dp)
              .fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = msg,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FmScaleDial(
  frequencyMhz: Double,
  region: FmRegion,
  onFrequencyChange: (Double) -> Unit,
) {
  val primaryColor = MaterialTheme.colorScheme.primary
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
  val wholeTickColor = remember(secondaryColor) { secondaryColor.copy(alpha = 0.85f) }
  val needleBrush = remember(primaryColor) {
    Brush.verticalGradient(colors = listOf(primaryColor, Color.Transparent))
  }
  val trackBg = MaterialTheme.colorScheme.surfaceVariant
  val haptic = LocalHapticFeedback.current

  val currentFrequency by rememberUpdatedState(frequencyMhz)
  val currentOnFrequencyChange by rememberUpdatedState(onFrequencyChange)
  var dragAccumulator by remember { mutableFloatStateOf(0f) }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(78.dp)
      .pointerInput(region) {
        detectHorizontalDragGestures(
          onDragStart = { dragAccumulator = 0f },
          onHorizontalDrag = { _, dragAmount ->
            dragAccumulator += dragAmount
            val pxPerStep = 24f
            if (abs(dragAccumulator) >= pxPerStep) {
              val stepDelta = (-dragAccumulator / pxPerStep).toInt()
              dragAccumulator += stepDelta * pxPerStep
              if (stepDelta != 0) {
                val updated = (currentFrequency + stepDelta * region.stepMhz)
                  .coerceIn(region.minFreqMhz, region.maxFreqMhz)
                currentOnFrequencyChange(updated)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
          },
        )
      }
      .testTag("fm_scale_dial"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val width = size.width
      val height = size.height
      val centerX = width / 2f

      drawRoundRect(
        color = trackBg,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx()),
      )

      // Visible span of +/- 3.0 MHz around current frequency
      val pxPerMhz = width / 6.0f
      val minVisible = ((frequencyMhz - 3.2) * 10).roundToInt()
      val maxVisible = ((frequencyMhz + 3.2) * 10).roundToInt()

      for (tenths in minVisible..maxVisible) {
        val f = tenths / 10.0
        if (f < region.minFreqMhz || f > region.maxFreqMhz) continue
        val x = centerX + ((f - frequencyMhz) * pxPerMhz).toFloat()
        if (x < 12f || x > width - 12f) continue

        val isWholeMhz = tenths % 10 == 0
        val isHalfMhz = tenths % 5 == 0
        val tickHeight = when {
          isWholeMhz -> height * 0.48f
          isHalfMhz -> height * 0.34f
          else -> height * 0.20f
        }
        val tickColorFinal = if (isWholeMhz) wholeTickColor else tickColor
        drawLine(
          color = tickColorFinal,
          start = Offset(x, height - tickHeight - 8f),
          end = Offset(x, height - 8f),
          strokeWidth = if (isWholeMhz) 3f else 1.8f,
          cap = StrokeCap.Round,
        )
      }

      // Glowing center indicator needle
      drawLine(
        brush = needleBrush,
        start = Offset(centerX, 8f),
        end = Offset(centerX, height - 4f),
        strokeWidth = 5f,
        cap = StrokeCap.Round,
      )
      drawCircle(
        color = primaryColor,
        radius = 6.dp.toPx(),
        center = Offset(centerX, 14f),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetTile(
  slot: FmPresetSlot,
  isActive: Boolean,
  onRecall: () -> Unit,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val freqLabel = String.format(Locale.US, "%.1f", slot.frequencyMhz)
  Surface(
    color = if (isActive) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    border = BorderStroke(
      width = if (isActive) 1.5.dp else 1.dp,
      color = if (isActive) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.outlineVariant
      },
    ),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier
      .height(74.dp)
      .combinedClickable(
        onClick = onRecall,
        onLongClick = onSave,
      )
      .testTag("preset_tile_${slot.slotIndex}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = slot.stationLabel,
          style = MaterialTheme.typography.labelSmall,
          color = if (isActive) {
            MaterialTheme.colorScheme.onPrimaryContainer
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
        Icon(
          imageVector = Icons.Rounded.BookmarkAdd,
          contentDescription = stringResource(R.string.long_press_to_save_current_frequency),
          tint = if (isActive) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
          },
          modifier = Modifier.size(14.dp),
        )
      }
      Text(
        text = freqLabel,
        style = MaterialTheme.typography.titleLarge.copy(
          fontFamily = MaterialTheme.typography.displayLarge.fontFamily,
          fontWeight = FontWeight.Bold,
        ),
        color = if (isActive) {
          MaterialTheme.colorScheme.onPrimaryContainer
        } else {
          MaterialTheme.colorScheme.onSurface
        },
      )
    }
  }
}

