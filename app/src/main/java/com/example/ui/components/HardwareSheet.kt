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
                "Internal FM Transmitter Feature Found"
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
            label = "Active Audio Route",
            value = diagnostics.activeOutputLabel,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.Speed,
            label = "Audio Engine",
            value = "${diagnostics.audioSampleRateHz} Hz · ${diagnostics.bufferFrames} frames",
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.Info,
            label = "Low-Latency Path",
            value = when {
              diagnostics.lowLatencySupported && lowLatencyMode -> "Hardware + 250ms Buffer"
              lowLatencyMode -> "250ms Buffer Active"
              else -> "Standard Buffering"
            },
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          DiagnosticRow(
            icon = Icons.Rounded.CheckCircle,
            label = "5-Band DSP Equalizer",
            value = if (isDspAttached) "Attached to Audio Session" else "Standby (Press Play)",
          )
        }
      }

      Text(
        text = "Platform note: This project is built natively for Android (Kotlin & Jetpack Compose). Car FM RF broadcast without Bluetooth or cables requires an external FM RF modulator connected to the audio output.",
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
        Text("Got It")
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
        text = "Connect to Your Car",
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = "Current audio output: $activeOutputLabel. Phones cannot emit FM radio waves in software, so choose the setup that matches what you have right now:",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      GuideOptionCard(
        badge = "NO EXTRA GEAR ($0)",
        title = "Phone Speaker Car Cabin Mode",
        description = "No Bluetooth, no cable, and no FM adapter? Mount your phone on the dash and enable Car Cabin Boost (+8.5 dB Loudness + Highway EQ) to play music & video clearly from your phone.",
      )

      GuideOptionCard(
        badge = "FOR FM-ONLY CARS (~$10)",
        title = "12V Cigarette-Lighter or USB-C FM Modulator",
        description = "To hear audio through an older car's FM radio, plug a small FM transmitter adapter into the 12V port or phone USB-C/AUX port, and match its frequency to WaveDeck's tuner.",
      )

      GuideOptionCard(
        badge = "BEST SOUND QUALITY",
        title = "3.5mm AUX / Cassette Adapter / Car Bluetooth",
        description = "Plug into the car's AUX jack, tape deck adapter, or pair Bluetooth once—WaveDeck detects the audio route automatically and keeps Anti-Whine clean headroom active.",
      )

      GuideOptionCard(
        badge = "STOP 'PEEEEE' WHINE OR BUZZ",
        title = "Car Charger & AUX Ground-Loop Tip",
        description = "Keep Car Anti-Whine ON (82% headroom, 0 dB loudness). If you still hear a faint whistle while charging, unplug the cigarette-lighter charger from the phone during AUX playback or add a $8 3.5mm ground-loop noise isolator, and raise volume on the car stereo rather than maxing phone loudness.",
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
          Text("Close")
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
          Text("Use Cabin Boost Now")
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
