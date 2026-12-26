package com.example

import com.example.audio.CloudSound
import com.example.audio.EqualizerEngine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class CloudSoundTest {

  private fun soundFor(eqEnabled: Boolean, antiWhine: Boolean): JSONObject {
    val engine = EqualizerEngine()
    val done = CountDownLatch(1)
    var latest = CloudSound()
    engine.setSpatial8d(enabled = true, periodSec = 8, depthPct = 50)
    engine.onSoundChanged = {
      latest = it
      done.countDown()
    }
    engine.applySettingsAsync(
      eqEnabled = eqEnabled,
      bandLevelsMb = listOf(600, 0, 0, 0, 0, -300),
      bassStrength = 200,
      loudnessGainMb = 500,
      antiWhineActive = antiWhine,
      virtualizerStrength = 400,
    )
    assertTrue(done.await(5, TimeUnit.SECONDS))
    return JSONObject(latest.toJson())
  }

  @Test
  fun `web players get the same curve and effects as the built-in player`() {
    val json = soundFor(eqEnabled = true, antiWhine = false)
    val bands = json.getJSONArray("bands")
    assertEquals(6, bands.length())
    assertEquals(6.0, bands.getDouble(0), 0.001)
    assertEquals(-3.0, bands.getDouble(5), 0.001)
    assertEquals(3.0, json.getDouble("bass"), 0.001)
    assertEquals(5.0, json.getDouble("gain"), 0.001)
    assertEquals(0.4, json.getDouble("wide"), 0.001)
    assertTrue(json.getBoolean("spatial"))
    assertEquals(8.0, json.getDouble("period"), 0.001)
    assertEquals(0.5, json.getDouble("depth"), 0.001)
  }

  @Test
  fun `anti-whine never adds loudness in web players`() {
    assertEquals(0.0, soundFor(eqEnabled = true, antiWhine = true).getDouble("gain"), 0.0)
  }

  @Test
  fun `turning the equalizer off flattens web players but keeps 8D`() {
    val json = soundFor(eqEnabled = false, antiWhine = false)
    val bands = json.getJSONArray("bands")
    for (i in 0 until bands.length()) assertEquals(0.0, bands.getDouble(i), 0.0)
    assertEquals(0.0, json.getDouble("bass"), 0.0)
    assertEquals(0.0, json.getDouble("wide"), 0.0)
    assertTrue(json.getBoolean("spatial"))
  }
}
