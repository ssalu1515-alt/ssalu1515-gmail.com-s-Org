package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.platform.LocalContext
import com.example.ui.localization.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
@OptIn(ExperimentalLayoutApi::class)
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
      title = { Text(stringResource(R.string.delete_saved_data_keys)) },
      text = {
        Text(stringResource(R.string.this_clears_your_saved_radio_favorites))
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirm = false
            onClearAllUserData()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.delete_all))
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text(stringResource(R.string.cancel))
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
          Text(stringResource(R.string.updates), maxLines = 1)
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
            Text(stringResource(R.string.display_theme_text_size), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = state.settings.themeMode == mode,
                onClick = { onSelectThemeMode(mode) },
                label = { Text(mode.uiLabel()) },
                modifier = Modifier.testTag("theme_mode_${mode.name}"),
              )
            }
          }

          Text(stringResource(R.string.text_size), style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1.0f to stringResource(R.string.standard), 1.15f to stringResource(R.string.large), 1.3f to stringResource(R.string.xl)).forEach { (scale, label) ->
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
            Text(stringResource(R.string.language_ltr_rtl), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          val currentLanguage = AppLocale.current(LocalContext.current)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AppLocale.supported) { lang ->
              FilterChip(
                selected = currentLanguage == lang,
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
          Text(stringResource(R.string.performance_older_device_options), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

          SettingSwitchRow(
            title = stringResource(R.string.low_bandwidth_radio_streaming),
            subtitle = stringResource(R.string.prefer_96_kbps_radio_streams_on),
            checked = state.settings.lowBandwidthRadio,
            onToggle = onToggleLowBandwidthRadio,
          )
          SettingSwitchRow(
            title = stringResource(R.string.reduced_motion),
            subtitle = stringResource(R.string.minimizes_animated_spectrum_bars_and_transitions),
            checked = state.settings.reducedMotion,
            onToggle = onToggleReducedMotion,
          )
          SettingSwitchRow(
            title = stringResource(R.string.lightweight_low_ram_mode),
            subtitle = stringResource(R.string.optimized_visuals_and_lower_memory_footprint),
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
              Text(stringResource(R.string.re_scan))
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
                      text = cap.status.uiLabel(),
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
            Text(stringResource(R.string.connection_troubleshooting_support), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          Text(
            text = stringResource(R.string.hearing_a_peeeee_whine_on_car),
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
            Text(stringResource(R.string.privacy_security_terms_v, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          }
          Text(
            text = stringResource(R.string.wavedeck_stores_preferences_locally_in_datastore),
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
            Text(stringResource(R.string.delete_saved_preferences_keys))
          }
          val adContext = LocalContext.current
          val adActivity = adContext as? android.app.Activity
          if (adActivity != null && remember { com.example.ads.LaunchAd.privacyOptionsRequired(adContext) }) {
            OutlinedButton(
              onClick = { com.example.ads.LaunchAd.showPrivacyOptions(adActivity) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ad_privacy_choices_button"),
            ) {
              Icon(imageVector = Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.ad_privacy_choices))
            }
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
        Text(stringResource(R.string.back))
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
          text = stringResource(R.string.developed_by_sa_brothers),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.wavedeck_v, BuildConfig.VERSION_NAME),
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
