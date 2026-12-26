package com.example.audio

import org.json.JSONArray
import org.json.JSONObject

/**
 * The full sound setting for the Cloud hub's web players. They do not use WaveDeck's own player,
 * so `assets/cloud_eq.js` applies this inside the page.
 */
data class CloudSound(
  val dsp: DspConfig = DspConfig(),
  /** 0..1000, as in Android's BassBoost. */
  val bassStrength: Int = 0,
  val loudnessGainMb: Int = 0,
  /** 0..1000, as in Android's Virtualizer. */
  val widenStrength: Int = 0,
) {
  /** What the page script reads: gains in dB, period in seconds, the rest 0..1. */
  fun toJson(): String = JSONObject()
    .put("bands", JSONArray(dsp.bandLevelsMb.map { it / 100.0 }))
    .put("bass", bassStrength * MAX_BASS_DB / 1000.0)
    .put("gain", loudnessGainMb / 100.0)
    .put("wide", widenStrength / 1000.0)
    .put("spatial", dsp.spatial8dEnabled)
    .put("period", dsp.spatial8dPeriodSec.coerceIn(2f, 60f).toDouble())
    .put("depth", dsp.spatial8dDepth.coerceIn(0f, 1f).toDouble())
    .toString()

  private companion object {
    /** Android's BassBoost adds 15 dB at full strength. */
    const val MAX_BASS_DB = 15.0
  }
}
