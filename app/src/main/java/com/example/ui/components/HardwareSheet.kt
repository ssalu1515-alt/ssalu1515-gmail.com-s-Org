package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HardwareDiagnostics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HardwareDiagnosticsSheet(
  diagnostics: HardwareDiagnostics,
  isDspAttached: Boolean,
  lowLatencyMode: Boolean,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Radio,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
        Text(
          text = stringResource(R.string.hardware_check_title),
          style = MaterialTheme.typography.titleLarge,
        )
      }

      Surface(
        color = if (diagnostics.hasInternalFmTransmitter) {
          MaterialTheme.colorScheme.tertiaryContainer
        } else {
          MaterialTheme.colorScheme.primaryContainer
        },
        shape = MaterialTheme.shapes.medium,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = if (diagnostics.hasInternalFmTransmitter) {
              Icons.Rounded.CheckCircle
            } else {
              Icons.Rounded.WarningAmber
            },
            contentDescription = null,
            tint = if (diagnostics.hasInternalFmTransmitter) {
              MaterialTheme.colorScheme.onTertiaryContainer
            } else {
              MaterialTheme.colorScheme.onPrimaryContainer
            },
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = if (diagnostics.hasInternalFmTransmitter) {
                stringResource(R.string.internal_fm_transmitter_feature_found)
              } else {
                stringResource(R.string.hardware_no_tx_badge)
              },
              style = MaterialTheme.typography.titleMedium,
              color = if (diagnostics.hasInternalFmTransmitter) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            )
            Text(
              text = stringResource(R.string.hardware_no_tx_detail),
              style = MaterialTheme.typography.bodyMedium,
              color = if (diagnostics.hasInternalFmTransmitter) {
                MaterialTheme.colorScheme.onTertiaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            )
          }
        }
      }

      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          DiagnosticRow(
            icon = Icons.Rounded.Speaker,
            label = stringResource(R.string.active_audio_route),
            value = diagnostics.activeOutputLabel,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.Speed,
            label = stringResource(R.string.audio_engine),
            value = stringResource(R.string.hz_frames, diagnostics.audioSampleRateHz, diagnostics.bufferFrames),
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.Info,
            label = stringResource(R.string.low_latency_path),
            value = when {
              diagnostics.lowLatencySupported && lowLatencyMode -> stringResource(R.string.hardware_250ms_buffer)
              lowLatencyMode -> stringResource(R.string.t_250ms_buffer_active)
              else -> stringResource(R.string.standard_buffering)
            },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.CheckCircle,
            label = stringResource(R.string.t_5_band_dsp_equalizer),
            value = if (isDspAttached) stringResource(R.string.attached_to_audio_session) else stringResource(R.string.standby_press_play),
          )
        }
      }

      Text(
        text = stringResource(R.string.platform_note_this_project_is_built),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = onDismiss,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("close_diagnostics_button"),
      ) {
        Text(stringResource(R.string.got_it))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarSetupGuideSheet(
  activeOutputLabel: String,
  onActivateCabinBoost: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.connect_to_your_car),
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = stringResource(R.string.current_audio_output_phones_cannot_emit, activeOutputLabel),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      GuideOptionCard(
        badge = stringResource(R.string.no_extra_gear_0),
        title = stringResource(R.string.phone_speaker_car_cabin_mode),
        description = stringResource(R.string.no_bluetooth_no_cable_and_no),
      )

      GuideOptionCard(
        badge = stringResource(R.string.for_fm_only_cars_10),
        title = stringResource(R.string.t_12v_cigarette_lighter_or_usb_c),
        description = stringResource(R.string.to_hear_audio_through_an_older),
      )

      GuideOptionCard(
        badge = stringResource(R.string.best_sound_quality),
        title = stringResource(R.string.t_3_5mm_aux_cassette_adapter_car),
        description = stringResource(R.string.plug_into_the_car_s_aux),
      )

      GuideOptionCard(
        badge = stringResource(R.string.stop_peeeee_whine_or_buzz),
        title = stringResource(R.string.car_charger_aux_ground_loop_tip),
        description = stringResource(R.string.keep_car_anti_whine_on_82),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        androidx.compose.material3.OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .height(50.dp),
        ) {
          Text(stringResource(R.string.close))
        }
        Button(
          onClick = {
            onActivateCabinBoost()
            onDismiss()
          },
          modifier = Modifier
            .weight(1.4f)
            .height(50.dp)
            .testTag("guide_activate_cabin_boost"),
        ) {
          Text(stringResource(R.string.use_cabin_boost_now))
        }
      }
    }
  }
}

@Composable
private fun GuideOptionCard(
  badge: String,
  title: String,
  description: String,
) {
  Card(
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = badge,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DiagnosticRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
