package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.example.model.CustomEqPreset
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.EqualizerEngine
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.model.QuickSoundMode
import com.example.model.SpeakerProfile
import com.example.ui.WaveDeckUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
  state: WaveDeckUiState,
  onToggleEq: () -> Unit,
  onSelectPreset: (EqPreset) -> Unit,
  onSelectSpeakerProfile: (SpeakerProfile) -> Unit,
  onApplyQuickMode: (QuickSoundMode) -> Unit,
  onPreviewBandLevels: (List<Int>) -> Unit,
  onCommitBandLevels: (List<Int>) -> Unit,
  onPreviewBassBoost: (Int) -> Unit,
  onCommitBassBoost: (Int) -> Unit,
  onPreviewWarmthBoost: (Int) -> Unit,
  onCommitWarmthBoost: (Int) -> Unit,
  onPreviewClarityBoost: (Int) -> Unit,
  onCommitClarityBoost: (Int) -> Unit,
  onPreviewVirtualizer: (Int) -> Unit,
  onCommitVirtualizer: (Int) -> Unit,
  onPreviewLoudnessGain: (Int) -> Unit,
  onCommitLoudnessGain: (Int) -> Unit,
  onToggleBassGuard: () -> Unit,
  onToggleAntiWhine: () -> Unit,
  onResetEq: () -> Unit,
  onSaveCustomPresetName: (String) -> Unit,
  onSaveCustomPresetCopy: (String) -> Unit,
  onUpdateCustomPreset: (id: String, newName: String, overwriteWithCurrent: Boolean) -> Unit,
  onResaveActiveCustomPreset: () -> Unit,
  onApplyCustomPreset: (CustomEqPreset) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val eqEnabled = state.settings.eqEnabled
  val speakerProfile = state.settings.speakerProfile
  val bassGuard = state.settings.bassGuardEnabled
  val antiWhine = state.settings.antiWhineEnabled

  var showSaveDialog by remember { mutableStateOf(false) }
  var presetNameInput by remember { mutableStateOf("") }

  var showEditDialog by remember { mutableStateOf(false) }
  var presetToEdit by remember { mutableStateOf<CustomEqPreset?>(null) }
  var editPresetNameInput by remember { mutableStateOf("") }
  var customPresetSearchQuery by remember { mutableStateOf("") }
  var presetPendingDelete by remember { mutableStateOf<CustomEqPreset?>(null) }
  val hasUnsavedPresetChanges = state.activeCustomEqPresetHasUnsavedChanges

  val filteredCustomPresets = remember(state.settings.customEqPresets, customPresetSearchQuery) {
    val q = customPresetSearchQuery.trim()
    if (q.isEmpty()) {
      state.settings.customEqPresets
    } else {
      state.settings.customEqPresets.filter { it.name.contains(q, ignoreCase = true) }
    }
  }

  var localBands by remember { mutableStateOf(state.eqBands) }
  var isDraggingBand by remember { mutableStateOf(false) }

  var localBassBoost by remember { mutableIntStateOf(state.settings.bassBoostStrength) }
  var isDraggingBass by remember { mutableStateOf(false) }

  var localWarmth by remember { mutableIntStateOf(state.settings.warmthBoostPct) }
  var isDraggingWarmth by remember { mutableStateOf(false) }

  var localClarity by remember { mutableIntStateOf(state.settings.clarityBoostPct) }
  var isDraggingClarity by remember { mutableStateOf(false) }

  var localVirtualizer by remember { mutableIntStateOf(state.settings.virtualizerStrength) }
  var isDraggingVirtualizer by remember { mutableStateOf(false) }

  var localLoudness by remember { mutableIntStateOf(state.settings.loudnessGainMb) }
  var isDraggingLoudness by remember { mutableStateOf(false) }

  LaunchedEffect(state.eqBands) {
    if (!isDraggingBand) localBands = state.eqBands
  }
  LaunchedEffect(state.settings.bassBoostStrength) {
    if (!isDraggingBass) localBassBoost = state.settings.bassBoostStrength
  }
  LaunchedEffect(state.settings.warmthBoostPct) {
    if (!isDraggingWarmth) localWarmth = state.settings.warmthBoostPct
  }
  LaunchedEffect(state.settings.clarityBoostPct) {
    if (!isDraggingClarity) localClarity = state.settings.clarityBoostPct
  }
  LaunchedEffect(state.settings.virtualizerStrength) {
    if (!isDraggingVirtualizer) localVirtualizer = state.settings.virtualizerStrength
  }
  LaunchedEffect(state.settings.loudnessGainMb) {
    if (!isDraggingLoudness) localLoudness = state.settings.loudnessGainMb
  }

  val effectiveBands = remember(
    localBands,
    eqEnabled,
    speakerProfile,
    localWarmth,
    localClarity,
    localBassBoost,
    bassGuard,
    antiWhine,
  ) {
    localBands.map { band ->
      val effectiveMb = EqualizerEngine.computeEffectiveBandLevelMb(
        baseLevelMb = band.levelMb,
        centerFreqHz = band.centerFreqHz,
        minLevelMb = band.minLevelMb,
        maxLevelMb = band.maxLevelMb,
        eqEnabled = eqEnabled,
        speakerProfile = speakerProfile,
        warmthBoostPct = localWarmth,
        clarityBoostPct = localClarity,
        bassStrength = localBassBoost,
        bassGuardEnabled = bassGuard,
        antiWhineActive = antiWhine,
      )
      band.copy(levelMb = effectiveMb)
    }
  }

  val effectiveBassStrength = EqualizerEngine.computeEffectiveBassStrength(
    bassStrength = localBassBoost,
    speakerProfile = speakerProfile,
    bassGuardEnabled = bassGuard,
  )

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Master EQ Header & Live Dual Response Curve
    item(key = "eq_header", contentType = "eq_header") {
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
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp),
              )
              Column {
                Text(
                  text = "Studio Sound & Speaker EQ",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = when {
                    !eqEnabled -> "Bypassed · Flat Output"
                    state.isDspAttached -> "DSP Active · ${speakerProfile.label} · ${state.settings.eqPreset.label}"
                    else -> "Ready (${speakerProfile.label}) · Play audio to engage DSP"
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
            rawBands = localBands,
            effectiveBands = effectiveBands,
            enabled = eqEnabled,
            modifier = Modifier
              .fillMaxWidth()
              .height(136.dp),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Cyan: Final speaker output curve",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = if (bassGuard) "Bass Guard ON" else "Uncapped Bass",
              style = MaterialTheme.typography.labelSmall,
              color = if (bassGuard) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    // One-Tap Quick Fix Modes for Old/Low & Good Speakers
    item(key = "eq_quick_modes", contentType = "eq_quick_modes") {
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
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoFixHigh,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Column {
              Text(
                text = "One-Tap Speaker Boosters",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Instant bass & clarity presets tuned for old/weak or high-power speakers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickSoundMode.entries.chunked(2).forEach { rowModes ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                rowModes.forEach { mode ->
                  val isActive = when (mode) {
                    QuickSoundMode.OLD_LOW_SPEAKER_BOOST ->
                      speakerProfile == SpeakerProfile.OLD_LOW_SPEAKER && state.settings.eqPreset == EqPreset.OLD_SPEAKER_PRO
                    QuickSoundMode.DEEP_BASS_CLEAN ->
                      speakerProfile == SpeakerProfile.GOOD_HIFI && state.settings.eqPreset == EqPreset.DEEP_BASS
                    QuickSoundMode.HIFI_CRISP ->
                      speakerProfile == SpeakerProfile.GOOD_HIFI && state.settings.eqPreset == EqPreset.HIFI_STUDIO
                    QuickSoundMode.CAR_CLEAN_SAFE ->
                      speakerProfile == SpeakerProfile.CAR_CABIN && state.settings.eqPreset == EqPreset.CAR_CLEAN
                  }
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) {
                      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    } else {
                      MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                      1.dp,
                      if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                      .weight(1f)
                      .clickable {
                        isDraggingBand = false
                        isDraggingBass = false
                        isDraggingWarmth = false
                        isDraggingClarity = false
                        isDraggingVirtualizer = false
                        isDraggingLoudness = false
                        onApplyQuickMode(mode)
                      }
                      .testTag("eq_quick_${mode.name.lowercase(Locale.US)}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(12.dp),
                      verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isActive) {
                          MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                          MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = mode.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) {
                          MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Speaker Calibration Selector (Old/Low vs Good/Hi-Fi vs Car)
    item(key = "eq_speaker_profile", contentType = "eq_speaker_profile") {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Speaker Calibration",
            style = MaterialTheme.typography.titleMedium,
          )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(SpeakerProfile.entries, key = { it.name }) { profile ->
            val selected = profile == speakerProfile
            FilterChip(
              selected = selected,
              enabled = eqEnabled,
              onClick = { onSelectSpeakerProfile(profile) },
              label = { Text(profile.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("speaker_profile_${profile.name.lowercase(Locale.US)}"),
            )
          }
        }
        Text(
          text = speakerProfile.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Sound Profiles (14+ Presets)
    item(key = "eq_presets", contentType = "eq_presets") {
      Column(
        modifier = Modifier
          .widthIn(max = 640.dp)
          .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Title on its own line, action buttons on the next, so "Save Changes" and "Save As..."
        // always have room even on narrow phones.
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Equalizer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Sound Profiles (${EqPreset.entries.size - 1})",
              style = MaterialTheme.typography.titleMedium,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedButton(
              onClick = {
                isDraggingBand = false
                isDraggingBass = false
                isDraggingWarmth = false
                isDraggingClarity = false
                isDraggingVirtualizer = false
                isDraggingLoudness = false
                onResetEq()
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier.testTag("eq_reset_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Reset", style = MaterialTheme.typography.labelMedium)
            }
            if (state.activeCustomEqPreset != null) {
              FilledTonalButton(
                onClick = onResaveActiveCustomPreset,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.primaryContainer,
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("resave_active_preset_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  if (hasUnsavedPresetChanges) "Save Changes" else "Re-save",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
            FilledTonalButton(
              onClick = { showSaveDialog = true },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier.testTag("save_custom_preset_button"),
            ) {
              Icon(
                imageVector = if (state.activeCustomEqPreset != null) Icons.Rounded.Add else Icons.Rounded.BookmarkAdd,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                if (state.activeCustomEqPreset != null) "Save As..." else "Save Custom",
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(EqPreset.entries, key = { it.name }) { preset ->
            val selected = preset == state.settings.eqPreset
            FilterChip(
              selected = selected,
              enabled = eqEnabled,
              onClick = {
                isDraggingBand = false
                onSelectPreset(preset)
              },
              label = { Text(preset.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              modifier = Modifier.testTag("eq_preset_${preset.name.lowercase(Locale.US)}"),
            )
          }
        }

        // Custom Presets Section (Unlimited presets support + search filter)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Your Saved Presets (${state.settings.customEqPresets.size})",
              style = MaterialTheme.typography.titleSmall,
            )
            if (customPresetSearchQuery.isNotBlank()) {
              Text(
                text = "${filteredCustomPresets.size} of ${state.settings.customEqPresets.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            } else {
              state.activeCustomEqPreset?.let { active ->
                Text(
                  text = "Active: ${active.name}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }

          if (state.settings.customEqPresets.size >= 4) {
            OutlinedTextField(
              value = customPresetSearchQuery,
              onValueChange = { customPresetSearchQuery = it },
              placeholder = { Text("Search your ${state.settings.customEqPresets.size} saved presets...") },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Search,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
              trailingIcon = {
                if (customPresetSearchQuery.isNotEmpty()) {
                  IconButton(
                    onClick = { customPresetSearchQuery = "" },
                    modifier = Modifier.size(24.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = "Clear search",
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_preset_search_input"),
            )
          }

          if (state.settings.customEqPresets.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.BookmarkAdd,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "Save unlimited custom EQ presets! Dial in your frequencies, bass, and warmth below, then tap 'Save Custom' to name and store your settings.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else if (filteredCustomPresets.isEmpty()) {
            Text(
              text = "No custom presets match \"$customPresetSearchQuery\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 4.dp),
            )
          } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(filteredCustomPresets, key = { it.id }) { cp ->
                val isSelected = cp.id == state.activeCustomEqPresetId
                FilterChip(
                  selected = isSelected,
                  enabled = eqEnabled,
                  onClick = { onApplyCustomPreset(cp) },
                  label = {
                    Text(if (isSelected && hasUnsavedPresetChanges) "${cp.name} •" else cp.name)
                  },
                  trailingIcon = {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit or re-save ${cp.name}",
                        modifier = Modifier
                          .size(16.dp)
                          .clickable {
                            presetToEdit = cp
                            editPresetNameInput = cp.name
                            showEditDialog = true
                          },
                      )
                      Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete ${cp.name}",
                        modifier = Modifier
                          .size(16.dp)
                          .clickable { presetPendingDelete = cp },
                      )
                    }
                  },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                  ),
                  modifier = Modifier.testTag("custom_preset_chip_${cp.id}"),
                )
              }
            }
          }
        }
      }
    }

    if (state.activeCustomEqPreset != null) {
      val activePreset = state.activeCustomEqPreset!!
      item(key = "active_custom_preset_banner", contentType = "active_custom_preset_banner") {
        Card(
          modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
          ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
          shape = MaterialTheme.shapes.large,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Active Preset: ${activePreset.name}",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (hasUnsavedPresetChanges) {
                  Text(
                    text = "Unsaved changes",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.testTag("active_preset_unsaved_label"),
                  )
                } else {
                  Text(
                    text = "Saved · Speaker: ${activePreset.speakerProfile.label} · Bass ${activePreset.bassBoost / 10}% · Warmth ${activePreset.warmthBoost}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilledTonalButton(
                onClick = onResaveActiveCustomPreset,
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("active_banner_resave_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  if (hasUnsavedPresetChanges) "Save Changes" else "Re-save",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
              OutlinedButton(
                onClick = {
                  presetToEdit = activePreset
                  editPresetNameInput = activePreset.name
                  showEditDialog = true
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("active_banner_edit_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit", style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }

    item(key = "custom_eq_save_dialog_slot") {
      if (showSaveDialog) {
        val existingMatch = state.settings.customEqPresets.firstOrNull {
          it.name.equals(presetNameInput.trim(), ignoreCase = true)
        }
        AlertDialog(
          onDismissRequest = { showSaveDialog = false },
          title = { Text("Save Custom Equalizer Preset") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "Save unlimited equalizer presets with unique names to match your car, speakers, or music genres.",
                style = MaterialTheme.typography.bodyMedium,
              )
              OutlinedTextField(
                value = presetNameInput,
                onValueChange = { presetNameInput = it },
                label = { Text("Preset Name") },
                placeholder = { Text("e.g. Bass Boost Pro, Old Speaker Warmth") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("custom_preset_name_input"),
              )
              if (existingMatch != null) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = "A preset named '${existingMatch.name}' already exists. Saving will update and re-save it with your current slider settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(8.dp),
                  )
                }
              }
            }
          },
          confirmButton = {
            Button(
              onClick = {
                onSaveCustomPresetName(presetNameInput.ifBlank { "Custom Preset" })
                showSaveDialog = false
                presetNameInput = ""
              },
              modifier = Modifier.testTag("save_custom_preset_confirm_button"),
            ) {
              Text(if (existingMatch != null) "Update & Re-save" else "Save Preset")
            }
          },
          dismissButton = {
            OutlinedButton(onClick = { showSaveDialog = false }) {
              Text("Cancel")
            }
          },
        )
      }
    }

    item(key = "custom_eq_edit_dialog_slot") {
      val target = presetToEdit
      if (showEditDialog && target != null) {
        AlertDialog(
          onDismissRequest = {
            showEditDialog = false
            presetToEdit = null
          },
          title = { Text("Edit & Re-save Preset") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "Modify '${target.name}'. You can re-save it with your current equalizer adjustments, save as a new copy, or update the name only:",
                style = MaterialTheme.typography.bodyMedium,
              )
              OutlinedTextField(
                value = editPresetNameInput,
                onValueChange = { editPresetNameInput = it },
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("edit_preset_name_input"),
              )
              val nameClash = state.settings.customEqPresets.firstOrNull {
                it.id != target.id && it.name.trim().equals(editPresetNameInput.trim(), ignoreCase = true)
              }
              if (nameClash != null) {
                Text(
                  text = "'${nameClash.name}' is already used by another preset. A number will be added to keep names unique.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.tertiary,
                )
              }

              FilledTonalButton(
                onClick = {
                  onUpdateCustomPreset(target.id, editPresetNameInput, true)
                  showEditDialog = false
                  presetToEdit = null
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("resave_with_current_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Sync,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Current Sliders to This Preset")
              }

              OutlinedButton(
                onClick = {
                  val typed = editPresetNameInput.trim()
                  val copyName = if (typed.isBlank() || typed.equals(target.name.trim(), ignoreCase = true)) {
                    "${target.name} Copy"
                  } else {
                    typed
                  }
                  onSaveCustomPresetCopy(copyName)
                  showEditDialog = false
                  presetToEdit = null
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("save_as_new_copy_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save as New Preset Copy")
              }
            }
          },
          confirmButton = {
            Button(
              onClick = {
                onUpdateCustomPreset(target.id, editPresetNameInput, false)
                showEditDialog = false
                presetToEdit = null
              },
              modifier = Modifier.testTag("save_edited_preset_confirm_button"),
            ) {
              Text("Save Name Only")
            }
          },
          dismissButton = {
            OutlinedButton(
              onClick = {
                showEditDialog = false
                presetToEdit = null
              },
            ) {
              Text("Cancel")
            }
          },
        )
      }
    }

    item(key = "custom_eq_delete_dialog_slot") {
      val toDelete = presetPendingDelete
      if (toDelete != null) {
        AlertDialog(
          onDismissRequest = { presetPendingDelete = null },
          title = { Text("Delete preset?") },
          text = { Text("'${toDelete.name}' will be removed. This can't be undone.") },
          confirmButton = {
            Button(
              onClick = {
                onDeleteCustomPreset(toDelete.id)
                presetPendingDelete = null
              },
              modifier = Modifier.testTag("confirm_delete_preset_button"),
            ) {
              Text("Delete")
            }
          },
          dismissButton = {
            OutlinedButton(onClick = { presetPendingDelete = null }) {
              Text("Cancel")
            }
          },
        )
      }
    }

    // Bass, Warmth, Clarity, 3D Surround & Loudness Controls
    item(key = "eq_bass_loudness", contentType = "eq_bass_loudness") {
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
          Text(
            text = "Bass, Clarity & Spatial Enhancement",
            style = MaterialTheme.typography.titleMedium,
          )

          // Dynamic Bass Boost
          DspEffectSlider(
            icon = Icons.Rounded.Speaker,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Dynamic Bass Boost",
            subtitle = if (bassGuard && effectiveBassStrength < localBassBoost) {
              "Active cap ${effectiveBassStrength / 10}% (${speakerProfile.label} rattle guard)"
            } else {
              "Deep sub-bass drive"
            },
            valueText = "${localBassBoost / 10}%",
            value = localBassBoost.toFloat(),
            valueRange = 0f..1000f,
            enabled = eqEnabled,
            accentColor = MaterialTheme.colorScheme.primary,
            testTag = "bass_boost_slider",
            onValueChange = { raw ->
              isDraggingBass = true
              val snapped = raw.roundToInt().coerceIn(0, 1000)
              if (snapped != localBassBoost) {
                localBassBoost = snapped
                onPreviewBassBoost(snapped)
              }
            },
            onValueChangeFinished = {
              isDraggingBass = false
              onCommitBassBoost(localBassBoost)
            },
          )

          // Punchy Bass Warmth (great for old/small speakers!)
          DspEffectSlider(
            icon = Icons.Rounded.Whatshot,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Punchy Bass Warmth",
            subtitle = "Boosts 120–300 Hz punch so old/small speakers sound rich without buzzing",
            valueText = "$localWarmth%",
            value = localWarmth.toFloat(),
            valueRange = 0f..100f,
            enabled = eqEnabled,
            accentColor = MaterialTheme.colorScheme.primary,
            testTag = "warmth_boost_slider",
            onValueChange = { raw ->
              isDraggingWarmth = true
              val snapped = raw.roundToInt().coerceIn(0, 100)
              if (snapped != localWarmth) {
                localWarmth = snapped
                onPreviewWarmthBoost(snapped)
              }
            },
            onValueChangeFinished = {
              isDraggingWarmth = false
              onCommitWarmthBoost(localWarmth)
            },
          )

          // Vocal & Treble Clarity
          DspEffectSlider(
            icon = Icons.Rounded.Hearing,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Vocal & Treble Clarity",
            subtitle = "Lifts voice presence and crisp detail through muffled speakers",
            valueText = "$localClarity%",
            value = localClarity.toFloat(),
            valueRange = 0f..100f,
            enabled = eqEnabled,
            accentColor = MaterialTheme.colorScheme.secondary,
            testTag = "clarity_boost_slider",
            onValueChange = { raw ->
              isDraggingClarity = true
              val snapped = raw.roundToInt().coerceIn(0, 100)
              if (snapped != localClarity) {
                localClarity = snapped
                onPreviewClarityBoost(snapped)
              }
            },
            onValueChangeFinished = {
              isDraggingClarity = false
              onCommitClarityBoost(localClarity)
            },
          )

          // 3D Stereo Surround (Virtualizer)
          DspEffectSlider(
            icon = Icons.Rounded.SurroundSound,
            iconTint = MaterialTheme.colorScheme.tertiary,
            title = "3D Stereo Surround",
            subtitle = "Widens stereo soundstage on phone, car, and headphones",
            valueText = "${localVirtualizer / 10}%",
            value = localVirtualizer.toFloat(),
            valueRange = 0f..1000f,
            enabled = eqEnabled,
            accentColor = MaterialTheme.colorScheme.tertiary,
            testTag = "virtualizer_slider",
            onValueChange = { raw ->
              isDraggingVirtualizer = true
              val snapped = raw.roundToInt().coerceIn(0, 1000)
              if (snapped != localVirtualizer) {
                localVirtualizer = snapped
                onPreviewVirtualizer(snapped)
              }
            },
            onValueChangeFinished = {
              isDraggingVirtualizer = false
              onCommitVirtualizer(localVirtualizer)
            },
          )

          // Cabin Loudness Gain
          DspEffectSlider(
            icon = Icons.AutoMirrored.Rounded.VolumeUp,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Cabin Loudness Gain",
            subtitle = if (antiWhine) {
              "Locked at 0 dB while Car Anti-Whine is ON to prevent AUX/FM squeal"
            } else {
              "Clean output boost for quiet tracks or weak phone speakers"
            },
            valueText = String.format(Locale.US, "+%.1f dB", localLoudness / 100f),
            value = localLoudness.toFloat(),
            valueRange = 0f..1000f,
            enabled = eqEnabled && !antiWhine,
            accentColor = MaterialTheme.colorScheme.secondary,
            testTag = "loudness_gain_slider",
            onValueChange = { raw ->
              isDraggingLoudness = true
              val snapped = raw.roundToInt().coerceIn(0, 1000)
              if (snapped != localLoudness) {
                localLoudness = snapped
                onPreviewLoudnessGain(snapped)
              }
            },
            onValueChangeFinished = {
              isDraggingLoudness = false
              onCommitLoudnessGain(localLoudness)
            },
          )
        }
      }
    }

    // 5-Band Frequency Sliders
    item(key = "eq_bands", contentType = "eq_bands") {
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
            text = "5-Band Precision Frequency Sculpting",
            style = MaterialTheme.typography.titleMedium,
          )
          localBands.forEachIndexed { idx, band ->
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
                  isDraggingBand = true
                  val snapped = value.roundToInt().coerceIn(band.minLevelMb, band.maxLevelMb)
                  if (snapped != band.levelMb) {
                    val updated = localBands.mapIndexed { i, b ->
                      if (i == idx) b.copy(levelMb = snapped) else b
                    }
                    localBands = updated
                    onPreviewBandLevels(updated.map { it.levelMb })
                  }
                },
                onValueChangeFinished = {
                  isDraggingBand = false
                  onCommitBandLevels(localBands.map { it.levelMb })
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

    // Speaker & Car Protection Toggles
    item(key = "eq_anti_whine", contentType = "eq_anti_whine") {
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
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Anti-Clip Bass Guard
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
                imageVector = Icons.Rounded.Speaker,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Anti-Clip Bass Guard",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Prevents bass buzz and cone distortion on old or weak speakers while preserving punch.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = bassGuard,
              onCheckedChange = { onToggleBassGuard() },
              modifier = Modifier.testTag("eq_bass_guard_switch"),
            )
          }

          // Car Anti-Whine Protection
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
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Car Anti-Whine Filter",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Notches 3–14 kHz whine, disables Loudness clipping, and sets 82% clean headroom.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = antiWhine,
              onCheckedChange = { onToggleAntiWhine() },
              modifier = Modifier.testTag("eq_anti_whine_switch"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DspEffectSlider(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  enabled: Boolean,
  accentColor: Color,
  testTag: String,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onValueChange,
      onValueChangeFinished = onValueChangeFinished,
      valueRange = valueRange,
      enabled = enabled,
      colors = SliderDefaults.colors(
        thumbColor = accentColor,
        activeTrackColor = accentColor,
      ),
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun EqResponseCurveCanvas(
  rawBands: List<EqBandState>,
  effectiveBands: List<EqBandState>,
  enabled: Boolean,
  modifier: Modifier = Modifier,
) {
  val lineColor = if (enabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
  val rawGuideColor = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.48f else 0.25f)
  val nodeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val bgColor = MaterialTheme.colorScheme.surfaceVariant

  Box(
    modifier = modifier.drawWithCache {
      val cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
      val padX = 18.dp.toPx()
      val padY = 16.dp.toPx()
      val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
      val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
      val midY = padY + usableH / 2f
      val upperGridY = padY + usableH * 0.25f
      val lowerGridY = padY + usableH * 0.75f
      val subGridColor = gridColor.copy(alpha = 0.5f)
      val curveStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
      val rawStroke = Stroke(
        width = 1.8.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
      )
      val outerNodeRadius = 6.dp.toPx()
      val innerNodeRadius = 4.5.dp.toPx()

      fun mapPoints(list: List<EqBandState>): List<Offset> {
        if (list.isEmpty()) return emptyList()
        return list.mapIndexed { idx, band ->
          val x = if (list.size == 1) {
            size.width / 2f
          } else {
            padX + (idx.toFloat() / (list.size - 1)) * usableW
          }
          val span = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1).toFloat()
          val normalized = ((band.levelMb - band.minLevelMb) / span).coerceIn(0f, 1f)
          val y = padY + (1f - normalized) * usableH
          Offset(x, y)
        }
      }

      fun buildSpline(pts: List<Offset>): Path? {
        if (pts.isEmpty()) return null
        return Path().apply {
          moveTo(pts.first().x, pts.first().y)
          for (i in 0 until pts.size - 1) {
            val p0 = pts[i]
            val p1 = pts[i + 1]
            val controlX = (p0.x + p1.x) / 2f
            cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
          }
        }
      }

      val points = mapPoints(effectiveBands)
      val rawPoints = mapPoints(rawBands)
      val curvePath = buildSpline(points)
      val rawPath = buildSpline(rawPoints)

      val fillPath = if (curvePath != null && points.isNotEmpty()) {
        Path().apply {
          addPath(curvePath)
          lineTo(points.last().x, size.height - padY)
          lineTo(points.first().x, size.height - padY)
          close()
        }
      } else {
        null
      }

      val fillBrush = Brush.verticalGradient(
        colors = listOf(lineColor.copy(alpha = 0.34f), Color.Transparent),
      )

      onDrawBehind {
        drawRoundRect(
          color = bgColor,
          cornerRadius = cornerRadius,
        )
        drawLine(gridColor, Offset(padX, midY), Offset(size.width - padX, midY), strokeWidth = 2f)
        drawLine(subGridColor, Offset(padX, upperGridY), Offset(size.width - padX, upperGridY), strokeWidth = 1f)
        drawLine(subGridColor, Offset(padX, lowerGridY), Offset(size.width - padX, lowerGridY), strokeWidth = 1f)

        if (rawPath != null) {
          drawPath(path = rawPath, color = rawGuideColor, style = rawStroke)
        }
        if (curvePath != null && fillPath != null) {
          drawPath(path = fillPath, brush = fillBrush)
          drawPath(path = curvePath, color = lineColor, style = curveStroke)
          for (pt in points) {
            drawCircle(color = bgColor, radius = outerNodeRadius, center = pt)
            drawCircle(color = nodeColor, radius = innerNodeRadius, center = pt)
          }
        }
      }
    },
  )
}

private fun formatFrequencyLabel(hz: Int): String {
  return if (hz >= 1000) {
    val khz = hz / 1000f
    if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
  } else {
    "$hz Hz"
  }
}
