package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.HardwareDiagnosticsHelper
import com.example.model.VehicleStereoType
import com.example.ui.WaveDeckUiState

@Composable
fun CarConnectWizardScreen(
  state: WaveDeckUiState,
  onSelectStereoType: (VehicleStereoType) -> Unit,
  onRefreshRoute: () -> Unit,
  onActivateCabinBoost: () -> Unit,
  onOpenDrivingMode: () -> Unit,
  onOpenHardwareReport: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val plans = HardwareDiagnosticsHelper.recommendCarConnectionPlans(
    context = androidx.compose.ui.platform.LocalContext.current,
    stereoType = state.selectedVehicleStereo,
    diagnostics = state.diagnostics,
    frequencyMhz = state.settings.frequencyMhz,
  )

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Step 1: Real-time Detected Output Route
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
              Icon(
                imageVector = Icons.Rounded.DirectionsCar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = stringResource(R.string.car_connect_wizard),
                style = MaterialTheme.typography.titleLarge,
              )
            }
            OutlinedButton(
              onClick = onRefreshRoute,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.verify))
            }
          }

          Surface(
            color = if (state.diagnostics.isExternalCarRoute) {
              MaterialTheme.colorScheme.tertiaryContainer
            } else {
              MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Speaker,
                contentDescription = null,
                tint = if (state.diagnostics.isExternalCarRoute) {
                  MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                  MaterialTheme.colorScheme.primary
                },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.active_route, state.diagnostics.activeOutputLabel),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                  text = if (state.settings.antiWhineEnabled) {
                    stringResource(R.string.car_anti_whine_protection_on_82)
                  } else {
                    stringResource(R.string.anti_whine_off_full_gain_output)
                  },
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = onOpenDrivingMode,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("wizard_open_driving_mode"),
            ) {
              Text(stringResource(R.string.driving_mode))
            }
            OutlinedButton(
              onClick = onOpenHardwareReport,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("wizard_open_hw_report"),
            ) {
              Text(stringResource(R.string.hardware_matrix))
            }
          }
        }
      }
    }

    // Step 2: Vehicle & Stereo Type Selector
    item {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.t_1_select_your_vehicle_stereo_type),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
        VehicleStereoType.entries.forEach { type ->
          val selected = state.selectedVehicleStereo == type
          Surface(
            color = if (selected) {
              MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
              MaterialTheme.colorScheme.surfaceContainer
            },
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
              1.dp,
              if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onSelectStereoType(type) }
              .testTag("stereo_type_${type.name}"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(type.uiLabel(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                  text = type.uiSubtitle(),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = stringResource(R.string.selected),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }

    // Step 3: Prioritized Connection Plans
    item {
      Text(
        text = stringResource(R.string.t_2_recommended_connection_steps),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
      )
    }

    items(plans) { plan ->
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
          1.dp,
          if (plan.isRecommended) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        ),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = plan.methodTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              modifier = Modifier.weight(1f),
            )
            Surface(
              color = if (plan.requiresExtraHardware) {
                MaterialTheme.colorScheme.secondaryContainer
              } else {
                MaterialTheme.colorScheme.tertiaryContainer
              },
              shape = MaterialTheme.shapes.small,
            ) {
              Text(
                text = plan.statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          plan.steps.forEachIndexed { idx, step ->
            Text(
              text = "${idx + 1}. $step",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onBack,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Text(stringResource(R.string.back))
        }
        Button(
          onClick = onActivateCabinBoost,
          modifier = Modifier
            .weight(1.4f)
            .height(48.dp),
        ) {
          Icon(
            imageVector = if (state.diagnostics.isExternalCarRoute) Icons.Rounded.Shield else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (state.diagnostics.isExternalCarRoute) stringResource(R.string.apply_car_clean_eq) else stringResource(R.string.use_cabin_boost))
        }
      }
    }
  }
}
