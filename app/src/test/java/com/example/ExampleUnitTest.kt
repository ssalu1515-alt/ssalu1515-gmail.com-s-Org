package com.example

import com.example.audio.EqualizerEngine
import com.example.data.PersistedSettings
import com.example.model.EqPreset
import com.example.model.SpeakerProfile
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun equalizer_preset_scales_within_band_bounds() {
    val engine = EqualizerEngine()
    val bands = engine.readBands(emptyList())
    EqPreset.entries.forEach { preset ->
      val levels = engine.computePresetLevels(preset, bands)
      assertEquals(bands.size, levels.size)
      levels.forEachIndexed { idx, level ->
        assertTrue(level in bands[idx].minLevelMb..bands[idx].maxLevelMb)
      }
    }
    val bassLevels = engine.computePresetLevels(EqPreset.CAR_BASS, bands)
    assertTrue(bassLevels[0] > 0)
  }

  @Test
  fun speaker_profiles_and_bass_guard_shape_old_and_good_speakers_safely() {
    val oldSub = EqualizerEngine.computeEffectiveBandLevelMb(
      baseLevelMb = 0,
      centerFreqHz = 60,
      minLevelMb = -1500,
      maxLevelMb = 1500,
      eqEnabled = true,
      speakerProfile = SpeakerProfile.OLD_LOW_SPEAKER,
      warmthBoostPct = 60,
      clarityBoostPct = 50,
      bassStrength = 800,
      bassGuardEnabled = true,
      antiWhineActive = false,
    )
    val oldMidPunch = EqualizerEngine.computeEffectiveBandLevelMb(
      baseLevelMb = 0,
      centerFreqHz = 230,
      minLevelMb = -1500,
      maxLevelMb = 1500,
      eqEnabled = true,
      speakerProfile = SpeakerProfile.OLD_LOW_SPEAKER,
      warmthBoostPct = 60,
      clarityBoostPct = 50,
      bassStrength = 800,
      bassGuardEnabled = true,
      antiWhineActive = false,
    )
    assertTrue("Old speaker should emphasize warm punch over sub-bass rattle", oldMidPunch > oldSub)
    assertEquals(650, EqualizerEngine.computeEffectiveBassStrength(950, SpeakerProfile.OLD_LOW_SPEAKER, true))

    val hifiSub = EqualizerEngine.computeEffectiveBandLevelMb(
      baseLevelMb = 300,
      centerFreqHz = 60,
      minLevelMb = -1500,
      maxLevelMb = 1500,
      eqEnabled = true,
      speakerProfile = SpeakerProfile.GOOD_HIFI,
      warmthBoostPct = 40,
      clarityBoostPct = 50,
      bassStrength = 800,
      bassGuardEnabled = true,
      antiWhineActive = false,
    )
    assertTrue(hifiSub > 500)

    val antiWhineHigh = EqualizerEngine.computeEffectiveBandLevelMb(
      baseLevelMb = 400,
      centerFreqHz = 3600,
      minLevelMb = -1500,
      maxLevelMb = 1500,
      eqEnabled = true,
      speakerProfile = SpeakerProfile.GOOD_HIFI,
      warmthBoostPct = 0,
      clarityBoostPct = 100,
      bassStrength = 200,
      bassGuardEnabled = true,
      antiWhineActive = true,
    )
    assertTrue(antiWhineHigh <= -250)

    val defaults = PersistedSettings()
    assertEquals(EqPreset.CAR_CLEAN, defaults.eqPreset)
    assertTrue(defaults.antiWhineEnabled)
    assertEquals(0, defaults.loudnessGainMb)
    assertEquals(200, defaults.bassBoostStrength)
  }

  @Test
  fun custom_eq_preset_creation_and_update_behavior() {
    val preset = com.example.model.CustomEqPreset(
      id = "custom_test_1",
      name = "Sub Bass Club",
      bandLevelsMb = listOf(600, 300, 0, 100, 250),
      bassBoost = 750,
      warmthBoost = 40,
      clarityBoost = 60,
      virtualizerStrength = 500,
      loudnessGainMb = 150,
      speakerProfile = SpeakerProfile.GOOD_HIFI,
    )
    assertEquals("Sub Bass Club", preset.name)
    assertEquals(750, preset.bassBoost)
    assertEquals(5, preset.bandLevelsMb.size)
    assertEquals(SpeakerProfile.GOOD_HIFI, preset.speakerProfile)

    val renamed = preset.copy(name = "Extreme Bass V2")
    assertEquals("Extreme Bass V2", renamed.name)
    assertEquals(preset.id, renamed.id)

    val updatedSettings = preset.copy(
      name = "Extreme Bass V2",
      bandLevelsMb = listOf(800, 400, -100, 200, 300),
      bassBoost = 900,
    )
    assertEquals(900, updatedSettings.bassBoost)
    assertEquals(800, updatedSettings.bandLevelsMb[0])

    // Test unlimited presets collection with distinct names
    val presetsList = mutableListOf<com.example.model.CustomEqPreset>()
    for (i in 1..25) {
      presetsList.add(
        com.example.model.CustomEqPreset(
          id = "custom_$i",
          name = "Preset $i",
          bandLevelsMb = listOf(i * 10, i * 5, 0, -i * 5, -i * 10),
          bassBoost = i * 20,
        ),
      )
    }
    assertEquals(25, presetsList.size)
    assertEquals("Preset 25", presetsList.last().name)

    // Test editing and re-saving an existing preset by ID in the unlimited list
    val targetId = "custom_10"
    val updatedList = presetsList.map {
      if (it.id == targetId) {
        it.copy(name = "Preset 10 Re-saved", bassBoost = 999, clarityBoost = 85)
      } else {
        it
      }
    }
    val editedItem = updatedList.first { it.id == targetId }
    assertEquals("Preset 10 Re-saved", editedItem.name)
    assertEquals(999, editedItem.bassBoost)
    assertEquals(85, editedItem.clarityBoost)
    assertEquals(25, updatedList.size)
  }
}
