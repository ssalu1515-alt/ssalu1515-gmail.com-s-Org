package com.example.ui.screens

import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.localization.*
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
                  text = stringResource(R.string.studio_sound_speaker_eq),
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = when {
                    !eqEnabled -> stringResource(R.string.bypassed_flat_output)
                    state.isDspAttached -> stringResource(R.string.dsp_active, speakerProfile.uiLabel(), state.settings.eqPreset.uiLabel())
                    else -> stringResource(R.string.ready_play_audio_to_engage_dsp, speakerProfile.uiLabel())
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
              text = stringResource(R.string.cyan_final_speaker_output_curve),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = if (bassGuard) stringResource(R.string.bass_guard_on) else stringResource(R.string.uncapped_bass),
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
                text = stringResource(R.string.one_tap_speaker_boosters),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stringResource(R.string.instant_bass_clarity_presets_tuned_for),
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
                        text = mode.uiLabel(),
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
                        text = mode.uiSubtitle(),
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
            text = stringResource(R.string.speaker_calibration),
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
              label = { Text(profile.uiLabel()) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              modifier = Modifier.testTag("speaker_profile_${profile.name.lowercase(Locale.US)}"),
            )
          }
        }
        Text(
          text = speakerProfile.uiSubtitle(),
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
              text = stringResource(R.string.sound_profiles, EqPreset.entries.size - 1),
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
              Text(stringResource(R.string.reset), style = MaterialTheme.typography.labelMedium)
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
                  if (hasUnsavedPresetChanges) stringResource(R.string.save_changes) else stringResource(R.string.re_save),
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
                if (state.activeCustomEqPreset != null) stringResource(R.string.save_as) else stringResource(R.string.save_custom),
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
              label = { Text(preset.uiLabel()) },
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
              text = stringResource(R.string.your_saved_presets, state.settings.customEqPresets.size),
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
                  text = stringResource(R.string.active, active.name),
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
              placeholder = { Text(stringResource(R.string.search_your_saved_presets, state.settings.customEqPresets.size)) },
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
                      contentDescription = stringResource(R.string.clear_search),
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
                  text = stringResource(R.string.save_unlimited_custom_eq_presets_dial),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          } else if (filteredCustomPresets.isEmpty()) {
            Text(
              text = stringResource(R.string.no_custom_presets_match, customPresetSearchQuery),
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
                        contentDescription = stringResource(R.string.edit_or_re_save, cp.name),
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
                        contentDescription = stringResource(R.string.delete_2, cp.name),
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
                  text = stringResource(R.string.active_preset, activePreset.name),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (hasUnsavedPresetChanges) {
                  Text(
                    text = stringResource(R.string.unsaved_changes),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.testTag("active_preset_unsaved_label"),
                  )
                } else {
                  Text(
                    text = stringResource(R.string.saved_speaker_bass_warmth, activePreset.speakerProfile.uiLabel(), activePreset.bassBoost / 10, activePreset.warmthBoost),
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
                  if (hasUnsavedPresetChanges) stringResource(R.string.save_changes) else stringResource(R.string.re_save),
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
                Text(stringResource(R.string.edit), style = MaterialTheme.typography.labelMedium)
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
          title = { Text(stringResource(R.string.save_custom_equalizer_preset)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = stringResource(R.string.save_unlimited_equalizer_presets_with_unique),
                style = MaterialTheme.typography.bodyMedium,
              )
              OutlinedTextField(
                value = presetNameInput,
                onValueChange = { presetNameInput = it },
                label = { Text(stringResource(R.string.preset_name)) },
                placeholder = { Text(stringResource(R.string.e_g_bass_boost_pro_old)) },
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
                    text = stringResource(R.string.a_preset_named_already_exists_saving, existingMatch.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(8.dp),
                  )
                }
              }
            }
          },
          confirmButton = {
            val defaultPresetName = stringResource(R.string.custom_preset)
            Button(
              onClick = {
                onSaveCustomPresetName(presetNameInput.ifBlank { defaultPresetName })
                showSaveDialog = false
                presetNameInput = ""
              },
              modifier = Modifier.testTag("save_custom_preset_confirm_button"),
            ) {
              Text(if (existingMatch != null) stringResource(R.string.update_re_save) else stringResource(R.string.save_preset))
            }
          },
          dismissButton = {
            OutlinedButton(onClick = { showSaveDialog = false }) {
              Text(stringResource(R.string.cancel))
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
          title = { Text(stringResource(R.string.edit_re_save_preset)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = stringResource(R.string.modify_you_can_re_save_it, target.name),
                style = MaterialTheme.typography.bodyMedium,
              )
              OutlinedTextField(
                value = editPresetNameInput,
                onValueChange = { editPresetNameInput = it },
                label = { Text(stringResource(R.string.preset_name)) },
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
                  text = stringResource(R.string.is_already_used_by_another_preset, nameClash.name),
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
                Text(stringResource(R.string.save_current_sliders_to_this_preset))
              }

              val copySuggestion = stringResource(R.string.copy, target.name)
              OutlinedButton(
                onClick = {
                  val typed = editPresetNameInput.trim()
                  val copyName = if (typed.isBlank() || typed.equals(target.name.trim(), ignoreCase = true)) {
                    copySuggestion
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
                Text(stringResource(R.string.save_as_new_preset_copy))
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
              Text(stringResource(R.string.save_name_only))
            }
          },
          dismissButton = {
            OutlinedButton(
              onClick = {
                showEditDialog = false
                presetToEdit = null
              },
            ) {
              Text(stringResource(R.string.cancel))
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
          title = { Text(stringResource(R.string.delete_preset)) },
          text = { Text(stringResource(R.string.will_be_removed_this_can_t, toDelete.name)) },
          confirmButton = {
            Button(
              onClick = {
                onDeleteCustomPreset(toDelete.id)
                presetPendingDelete = null
              },
              modifier = Modifier.testTag("confirm_delete_preset_button"),
            ) {
              Text(stringResource(R.string.delete))
            }
          },
          dismissButton = {
            OutlinedButton(onClick = { presetPendingDelete = null }) {
              Text(stringResource(R.string.cancel))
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
            text = stringResource(R.string.bass_clarity_spatial_enhancement),
            style = MaterialTheme.typography.titleMedium,
          )

          // Dynamic Bass Boost
          DspEffectSlider(
            icon = Icons.Rounded.Speaker,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.dynamic_bass_boost),
            subtitle = if (bassGuard && effectiveBassStrength < localBassBoost) {
              stringResource(R.string.active_cap_rattle_guard, effectiveBassStrength / 10, speakerProfile.uiLabel())
            } else {
              stringResource(R.string.deep_sub_bass_drive)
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
            title = stringResource(R.string.punchy_bass_warmth),
            subtitle = stringResource(R.string.boosts_120_300_hz_punch_so),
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
            title = stringResource(R.string.vocal_treble_clarity),
            subtitle = stringResource(R.string.lifts_voice_presence_and_crisp_detail),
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
            title = stringResource(R.string.t_3d_stereo_surround),
            subtitle = stringResource(R.string.widens_stereo_soundstage_on_phone_car),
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
            title = stringResource(R.string.cabin_loudness_gain),
            subtitle = if (antiWhine) {
              stringResource(R.string.locked_at_0_db_while_car)
            } else {
              stringResource(R.string.clean_output_boost_for_quiet_tracks)
            },
            valueText = String.format(Locale.US, "\u2066+%.1f dB\u2069", localLoudness / 100f),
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
            text = stringResource(R.string.t_5_band_precision_frequency_sculpting),
            style = MaterialTheme.typography.titleMedium,
          )
          localBands.forEachIndexed { idx, band ->
            val dbValue = band.levelMb / 100f
            val dbText = String.format(Locale.US, "\u2066%+.1f dB\u2069", dbValue)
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
                  text = stringResource(R.string.anti_clip_bass_guard),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.prevents_bass_buzz_and_cone_distortion),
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
                  text = stringResource(R.string.car_anti_whine_filter),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.notches_3_14_khz_whine_disables),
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
    if (khz % 1f == 0f) "\u2066${khz.toInt()} kHz\u2069" else String.format(Locale.US, "\u2066%.1f kHz\u2069", khz)
  } else {
    "\u2066$hz Hz\u2069"
  }
}
