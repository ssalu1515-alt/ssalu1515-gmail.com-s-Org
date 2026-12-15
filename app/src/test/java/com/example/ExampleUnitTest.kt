package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun equalizer_preset_scales_within_band_bounds() {
    val engine = com.example.audio.EqualizerEngine()
    val bands = engine.readBands(emptyList())
    val bassLevels = engine.computePresetLevels(com.example.model.EqPreset.CAR_BASS, bands)
    assertEquals(5, bassLevels.size)
    assertTrue(bassLevels[0] > 0)
  }
}
