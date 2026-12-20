package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.CapabilityStatus
import com.example.ui.WaveDeckUiState
import com.example.ui.localization.AppStrings

@Composable
fun SettingsAndSupportScreen(
  state: WaveDeckUiState,
  strings: AppStrings,
  onSelectThemeMode: (AppThemeMode) -> Unit,
  onSelectLanguage: (AppLanguage) -> Unit,
  onSelectTextScale: (Float) -> Unit,
  onToggleReducedMotion: () -> Unit,
  onToggleLowPerfMode: () -> Unit,
  onToggleLowBandwidthRadio: () -> Unit,
  onOpenCarConnect: () -> Unit,
  onOpenUpdates: () -> Unit,
  onRefreshCompatibility: () -> Unit,
  onClearAllUserData: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  var showClearConfirm by remember { mutableStateOf(false) }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Delete Saved Data & Keys?") },
      text = {
        Text("This clears your saved radio favorites, recent stations, FM presets, EQ preferences, and Keystore-encrypted broadcast keys.")
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            onClearAllUserData()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Delete All")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text("Cancel")
        }
      },
    )
  }

  val report = state.compatibilityReport

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Quick Navigation Shortcuts
    item {
      Row(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onOpenCarConnect,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("settings_open_car_connect"),
        ) {
          Icon(imageVector = Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.carConnect, maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenUpdates,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Icon(imageVector = Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Updates", maxLines = 1)
        }
      }
    }

    // Theme & Display Mode (Dark / Light / AMOLED Black)
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(imageVector = Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Display Theme & Text Size", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = state.settings.themeMode == mode,
                onClick = { onSelectThemeMode(mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("theme_mode_${mode.name}"),
              )
            }
          }

          Text("Text Size", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1.0f to "Standard", 1.15f to "Large", 1.3f to "XL").forEach { (scale, label) ->
              FilterChip(
                selected = kotlin.math.abs(state.settings.textScale - scale) < 0.05f,
                onClick = { onSelectTextScale(scale) },
                label = { Text(label) },
              )
            }
          }
        }
      }
    }

    // Multilingual & RTL Selector
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(imageVector = Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Language (LTR & RTL)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppLanguage.entries) { lang ->
              FilterChip(
                selected = state.settings.language == lang,
                onClick = { onSelectLanguage(lang) },
                label = { Text(lang.nativeName) },
                modifier = Modifier.testTag("lang_chip_${lang.code}"),
              )
            }
          }
        }
      }
    }

    // Performance & Backward Compatibility Toggles
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Performance & Older Device Options", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

          SettingSwitchRow(
            title = "Low-Bandwidth Radio Streaming",
            subtitle = "Prefer <=96 kbps radio streams on weak cellular connections",
            checked = state.settings.lowBandwidthRadio,
            onToggle = onToggleLowBandwidthRadio,
          )
          SettingSwitchRow(
            title = "Reduced Motion",
            subtitle = "Minimizes animated spectrum bars and transitions",
            checked = state.settings.reducedMotion,
            onToggle = onToggleReducedMotion,
          )
          SettingSwitchRow(
            title = "Lightweight / Low-RAM Mode",
            subtitle = "Optimized visuals and lower memory footprint for older phones",
            checked = state.settings.lowPerformanceMode,
            onToggle = onToggleLowPerfMode,
          )
        }
      }
    }

    // Hardware Compatibility Matrix Report
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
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
              Icon(imageVector = Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(strings.hardwareReport, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            TextButton(onClick = onRefreshCompatibility) {
              Text("Re-Scan")
            }
          }

          if (report != null) {
            Text(
              text = "${report.manufacturer} ${report.model} · Android ${report.androidVersion} (API ${report.sdkInt}) · ${report.hardware}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.secondary,
            )
            report.capabilities.forEachIndexed { idx, cap ->
              if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(cap.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                  Surface(
                    color = when (cap.status) {
                      CapabilityStatus.SUPPORTED -> MaterialTheme.colorScheme.tertiaryContainer
                      CapabilityStatus.UNSUPPORTED -> MaterialTheme.colorScheme.errorContainer
                      CapabilityStatus.EXTERNAL_HARDWARE_REQUIRED -> MaterialTheme.colorScheme.secondaryContainer
                      CapabilityStatus.PERMISSION_REQUIRED -> MaterialTheme.colorScheme.primaryContainer
                      CapabilityStatus.UNVERIFIED -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Text(
                      text = cap.status.label,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
                Text(
                  text = cap.detail,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // Connection Troubleshooting & Help
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(imageVector = Icons.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Text("Connection Troubleshooting & Support", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          Text(
            text = "• Hearing a 'peeeee' whine on car AUX/FM? Keep Car Anti-Whine ON (82% headroom, 0 dB loudness), unplug the 12V car charger from your phone while testing AUX, or use a $8 3.5mm ground-loop isolator.\n• No FM radio transmit from phone alone? Android phones lack a public FM RF transmit API; use Car Bluetooth, AUX, USB-C, Cabin Boost, or an external 12V/AUX FM modulator.\n• Weak mobile signal? Turn on Low-Bandwidth Radio Streaming above; WaveDeck also automatically retries dropped live streams.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Privacy, Terms & Data Deletion
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(imageVector = Icons.Rounded.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Privacy, Security & Terms (v${BuildConfig.VERSION_NAME})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          Text(
            text = "WaveDeck stores preferences locally in DataStore and encrypts broadcast API keys with Android Keystore AES-256-GCM. Radio directory searches connect directly to Radio Browser HTTPS mirrors without tracking profiles. Microphone access is strictly opt-in during Live Mic Check.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = { showClearConfirm = true },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("clear_all_user_data_button"),
          ) {
            Icon(imageVector = Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Delete Saved Preferences & Keys")
          }
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onBack,
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Text("Back")
      }
    }

    // Developer credit
    item {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 24.dp)
          .testTag("developer_credit"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "Developed by SA Brothers",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "WaveDeck v${BuildConfig.VERSION_NAME}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
      }
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onToggle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(checked = checked, onCheckedChange = { onToggle() })
  }
}
