package com.example

import com.example.audio.DspConfig
import com.example.audio.EqualizerEngine
import com.example.audio.WaveDeckDspCore
import com.example.model.EqBands
import com.example.model.EqPreset
import com.example.model.SpeakerProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveDeckDspTest {
  private val rate = 48_000

  /** Gain in dB for a steady tone, measured after the filters have settled. */
  private fun gainDb(hz: Double, levels: List<Int>, amplitude: Double = 0.05, fs: Int = rate): Double {
    val core = WaveDeckDspCore(fs, 2)
    val frames = fs
    val buf = FloatArray(frames * 2) { (sin(2 * PI * hz * (it / 2) / fs) * amplitude).toFloat() }
    core.process(buf, frames, DspConfig(bandLevelsMb = levels))
    var sum = 0.0
    for (f in frames / 2 until frames) sum += buf[f * 2].toDouble() * buf[f * 2]
    return 20 * log10(sqrt(sum / (frames / 2)) * sqrt(2.0) / amplitude)
  }

  @Test
  fun eachBand_boostsItsOwnFrequency() {
    EqBands.FREQS_HZ.forEachIndexed { i, hz ->
      val levels = List(6) { if (it == i) 1000 else 0 }
      assertEquals("$hz Hz", 10.0, gainDb(hz.toDouble(), levels), 1.0)
    }
    // A bass boost leaves the treble alone.
    assertEquals(0.0, gainDb(5000.0, listOf(1000, 0, 0, 0, 0, 0)), 0.2)
  }

  @Test
  fun antiWhine_attenuatesTheWhole3To14kHzRange() {
    val levels = EqBands.FREQS_HZ.map { hz ->
      EqualizerEngine.computeEffectiveBandLevelMb(
        baseLevelMb = 0, centerFreqHz = hz, minLevelMb = -1500, maxLevelMb = 1500, eqEnabled = false,
        speakerProfile = SpeakerProfile.BALANCED, warmthBoostPct = 0, clarityBoostPct = 0,
        bassStrength = 0, bassGuardEnabled = true, antiWhineActive = true,
      )
    }
    for (hz in listOf(3000.0, 4000.0, 5000.0, 7000.0, 10000.0, 14000.0)) {
      val g = gainDb(hz, levels)
      assertTrue("$hz Hz was $g dB", g <= -2.5)
    }
  }

  @Test
  fun fullBoost_neverClips_andLowSampleRatesStayStable() {
    for (fs in listOf(8_000, 22_050, 44_100, 96_000)) {
      val core = WaveDeckDspCore(fs, 2)
      val buf = FloatArray(fs * 2) { (sin(2 * PI * 100 * (it / 2) / fs) * 0.95).toFloat() }
      core.process(buf, fs, DspConfig(List(6) { 1500 }, spatial8dEnabled = true, spatial8dDepth = 1f))
      assertTrue("$fs", buf.all { it.isFinite() && abs(it) <= 1.0001f })
    }
  }

  @Test
  fun spatial8d_movesSoundRightThenLeft() {
    val core = WaveDeckDspCore(rate, 2)
    val frames = rate * 4
    val buf = FloatArray(frames * 2) { (sin(2 * PI * 500 * (it / 2) / rate) * 0.3).toFloat() }
    core.process(buf, frames, DspConfig(spatial8dEnabled = true, spatial8dPeriodSec = 4f, spatial8dDepth = 1f))
    fun energy(sec: Double, ch: Int): Double {
      val from = (sec * rate).toInt()
      return (from until from + 4800).sumOf { buf[it * 2 + ch].toDouble().let { v -> v * v } }
    }
    assertTrue(energy(1.0, 1) > energy(1.0, 0) * 4)
    assertTrue(energy(3.0, 0) > energy(3.0, 1) * 4)
    assertEquals(1.0, energy(2.0, 0) / energy(2.0, 1), 0.4)
  }

  @Test
  fun flatSettings_areNeutral() {
    val core = WaveDeckDspCore(rate, 2)
    assertTrue(core.isNeutral(DspConfig()))
    assertTrue(!core.isNeutral(DspConfig(spatial8dEnabled = true)))
  }

  @Test
  fun presets_haveSixBands_andOldLevelsAreConverted() {
    EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { assertEquals(it.name, 6, it.bandRatios.size) }
    val old = listOf(600, 300, 0, 100, 250)
    val migrated = EqBands.migrate(old)
    assertEquals(6, migrated.size)
    assertEquals(600, migrated.first())
    assertEquals(250, migrated.last())
    assertTrue(migrated[1] in 300..600)
    assertEquals(migrated, EqBands.migrate(migrated))
  }

  @Test
  fun `loud boosted bass is turned down without distortion`() {
    val rate = 48_000
    for (hz in listOf(30.0, 60.0, 100.0)) {
      val core = WaveDeckDspCore(rate, 2)
      val frames = rate * 2
      val s = FloatArray(frames * 2) { (0.82 * kotlin.math.sin(2 * Math.PI * hz * (it / 2) / rate)).toFloat() }
      core.process(s, frames, DspConfig(listOf(1200, 600, 0, 0, 0, 0)))
      var c = 0.0
      var d = 0.0
      var power = 0.0
      for (i in rate until frames) {
        val x = s[i * 2].toDouble()
        val w = 2 * Math.PI * hz * i / rate
        c += x * kotlin.math.cos(w)
        d += x * kotlin.math.sin(w)
        power += x * x
      }
      val total = power / rate
      val tone = 2 * (c * c + d * d) / rate / rate
      val distortion = kotlin.math.sqrt(maxOf(0.0, total - tone) / total)
      org.junit.Assert.assertTrue("$hz Hz: $distortion", distortion < 0.01)
      org.junit.Assert.assertTrue(s.all { kotlin.math.abs(it) <= 1f })
    }
  }
}
