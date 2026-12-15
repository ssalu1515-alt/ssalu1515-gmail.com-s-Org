package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.ui.WaveDeckUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
  state: WaveDeckUiState,
  onToggleEq: () -> Unit,
  onSelectPreset: (EqPreset) -> Unit,
  onSetBandLevel: (Int, Int) -> Unit,
  onSetBassBoost: (Int) -> Unit,
  onSetLoudnessGain: (Int) -> Unit,
  onToggleAntiWhine: () -> Unit,
  onResetEq: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bands = state.eqBands
  val eqEnabled = state.settings.eqEnabled

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Master EQ Header & DSP Status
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
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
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
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
              )
              Column {
                Text(
                  text = "Hardware Audio Equalizer",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = when {
                    !eqEnabled -> "Bypassed · Flat Output"
                    state.isDspAttached -> "DSP Active · Audio Session #${state.playback.audioSessionId}"
                    else -> "Ready · Start playback to engage DSP"
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (state.isDspAttached && eqEnabled) {
                    MaterialTheme.colorScheme.tertiary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                )
              }
            }
            Switch(
              checked = eqEnabled,
              onCheckedChange = { onToggleEq() },
              modifier = Modifier.testTag("eq_master_switch"),
            )
          }

          EqResponseCurveCanvas(
            bands = bands,
            enabled = eqEnabled,
            modifier = Modifier
              .fillMaxWidth()
              .height(130.dp),
          )
        }
      }
    }

    // Preset Chips
    item {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Sound Profiles",
            style = MaterialTheme.typography.titleMedium,
          )
          OutlinedButton(
            onClick = onResetEq,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("eq_reset_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Reset Flat", style = MaterialTheme.typography.labelMedium)
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(EqPreset.entries) { preset ->
            val selected = preset == state.settings.eqPreset
            FilterChip(
              selected = selected,
              enabled = eqEnabled,
              onClick = { onSelectPreset(preset) },
              label = { Text(preset.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("eq_preset_${preset.name.lowercase(Locale.US)}"),
            )
          }
        }
      }
    }

    // 5-Band Sliders
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Frequency Bands",
            style = MaterialTheme.typography.titleMedium,
          )
          bands.forEach { band ->
            val dbValue = band.levelMb / 100f
            val dbText = String.format(Locale.US, "%+.1f dB", dbValue)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = formatFrequencyLabel(band.centerFreqHz),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = MaterialTheme.shapes.small,
                ) {
                  Text(
                    text = dbText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (band.levelMb >= 0) {
                      MaterialTheme.colorScheme.secondary
                    } else {
                      MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
              Slider(
                value = band.levelMb.toFloat(),
                onValueChange = { value ->
                  onSetBandLevel(band.bandIndex, value.roundToInt())
                },
                valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                enabled = eqEnabled,
                colors = SliderDefaults.colors(
                  thumbColor = MaterialTheme.colorScheme.secondary,
                  activeTrackColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier.testTag("eq_band_slider_${band.bandIndex}"),
              )
            }
          }
        }
      }
    }

    // Bass Boost & Loudness Gain
    item {
      Card(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.large,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Bass Boost
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                  imageVector = Icons.Rounded.Speaker,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text("Dynamic Bass Boost", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text = "${(state.settings.bassBoostStrength / 10)}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = state.settings.bassBoostStrength.toFloat(),
              onValueChange = { onSetBassBoost(it.roundToInt()) },
              valueRange = 0f..1000f,
              enabled = eqEnabled,
              colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("bass_boost_slider"),
            )
          }

          // Loudness Enhancer
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                  imageVector = Icons.Rounded.VolumeUp,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                )
                Text("Cabin Loudness Gain", style = MaterialTheme.typography.titleMedium)
              }
              Text(
                text = String.format(Locale.US, "+%.1f dB", state.settings.loudnessGainMb / 100f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            Slider(
              value = state.settings.loudnessGainMb.toFloat(),
              onValueChange = { onSetLoudnessGain(it.roundToInt()) },
              valueRange = 0f..1000f,
              enabled = eqEnabled && !state.settings.antiWhineEnabled,
              colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.secondary,
                activeTrackColor = MaterialTheme.colorScheme.secondary,
              ),
              modifier = Modifier.testTag("loudness_gain_slider"),
            )
            if (state.settings.antiWhineEnabled) {
              Text(
                text = "Locked at 0 dB while Car Anti-Whine is ON to prevent AUX/FM squeal.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
          }
        }
      }
    }

    // Car Anti-Whine Protection Card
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
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Car Anti-Whine Filter",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Notches 3–14 kHz whine, disables Loudness clipping, and sets 82% clean headroom.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = state.settings.antiWhineEnabled,
            onCheckedChange = { onToggleAntiWhine() },
            modifier = Modifier.testTag("eq_anti_whine_switch"),
          )
        }
      }
    }
  }
}

@Composable
private fun EqResponseCurveCanvas(
  bands: List<EqBandState>,
  enabled: Boolean,
  modifier: Modifier = Modifier,
) {
  val lineColor = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
  val nodeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val bgColor = MaterialTheme.colorScheme.surfaceVariant

  Canvas(modifier = modifier) {
    drawRoundRect(
      color = bgColor,
      cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx(), 14.dp.toPx()),
    )

    val padX = 18.dp.toPx()
    val padY = 16.dp.toPx()
    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
    val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
    val midY = padY + usableH / 2f

    // Grid lines (-50%, 0dB, +50%)
    drawLine(gridColor, Offset(padX, midY), Offset(size.width - padX, midY), strokeWidth = 2f)
    drawLine(gridColor.copy(alpha = 0.5f), Offset(padX, padY + usableH * 0.25f), Offset(size.width - padX, padY + usableH * 0.25f), strokeWidth = 1f)
    drawLine(gridColor.copy(alpha = 0.5f), Offset(padX, padY + usableH * 0.75f), Offset(size.width - padX, padY + usableH * 0.75f), strokeWidth = 1f)

    if (bands.isEmpty()) return@Canvas

    val points = bands.mapIndexed { idx, band ->
      val x = if (bands.size == 1) {
        size.width / 2f
      } else {
        padX + (idx.toFloat() / (bands.size - 1)) * usableW
      }
      val span = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1).toFloat()
      val normalized = ((band.levelMb - band.minLevelMb) / span).coerceIn(0f, 1f)
      val y = padY + (1f - normalized) * usableH
      Offset(x, y)
    }

    val curvePath = Path().apply {
      moveTo(points.first().x, points.first().y)
      for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val controlX = (p0.x + p1.x) / 2f
        cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
      }
    }

    val fillPath = Path().apply {
      addPath(curvePath)
      lineTo(points.last().x, size.height - padY)
      lineTo(points.first().x, size.height - padY)
      close()
    }

    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(
        colors = listOf(lineColor.copy(alpha = 0.34f), Color.Transparent),
      ),
    )

    drawPath(
      path = curvePath,
      color = lineColor,
      style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
    )

    points.forEach { pt ->
      drawCircle(color = bgColor, radius = 6.dp.toPx(), center = pt)
      drawCircle(color = nodeColor, radius = 4.5.dp.toPx(), center = pt)
    }
  }
}

private fun formatFrequencyLabel(hz: Int): String {
  return if (hz >= 1000) {
    val khz = hz / 1000f
    if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
  } else {
    "$hz Hz"
  }
}
