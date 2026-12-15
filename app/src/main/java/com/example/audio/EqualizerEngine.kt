package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.model.EqBandState
import com.example.model.EqPreset
import kotlin.math.roundToInt

class EqualizerEngine {

  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var attachedSessionId: Int = 0

  var isDspAttached: Boolean = false
    private set

  fun attachToAudioSession(
    audioSessionId: Int,
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
  ): List<EqBandState> {
    if (audioSessionId <= 0) {
      return defaultBands(bandLevelsMb)
    }
    if (attachedSessionId != audioSessionId || equalizer == null) {
      release()
      attachedSessionId = audioSessionId
      try {
        equalizer = Equalizer(0, audioSessionId).apply {
          enabled = eqEnabled || antiWhineActive
        }
        isDspAttached = true
      } catch (_: Throwable) {
        equalizer = null
        isDspAttached = false
      }

      try {
        bassBoost = BassBoost(0, audioSessionId).apply {
          enabled = eqEnabled && bassStrength > 0
          if (strengthSupported) {
            setStrength(bassStrength.coerceIn(0, 1000).toShort())
          }
        }
      } catch (_: Throwable) {
        bassBoost = null
      }

      try {
        val effectiveGain = if (antiWhineActive) 0 else loudnessGainMb.coerceIn(0, 1000)
        loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
          enabled = eqEnabled && effectiveGain > 0
          setTargetGain(effectiveGain)
        }
      } catch (_: Throwable) {
        loudnessEnhancer = null
      }
    }

    applySettings(eqEnabled, bandLevelsMb, bassStrength, loudnessGainMb, antiWhineActive)
    return readBands(bandLevelsMb)
  }

  fun applySettings(
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
  ) {
    equalizer?.let { eq ->
      try {
        eq.enabled = eqEnabled || antiWhineActive
        val count = eq.numberOfBands.toInt()
        val range = eq.bandLevelRange
        val min = range[0].toInt()
        val max = range[1].toInt()
        for (i in 0 until count) {
          val baseLevel = if (eqEnabled) bandLevelsMb.getOrElse(i) { 0 } else 0
          val centerHz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20)
          val adjusted = if (antiWhineActive && centerHz >= 2500) {
            // Notch out high-pitched car AUX/FM alternator & hiss whine (3-14 kHz)
            (baseLevel - 350).coerceAtMost(-250)
          } else {
            baseLevel
          }
          eq.setBandLevel(i.toShort(), adjusted.coerceIn(min, max).toShort())
        }
      } catch (_: Throwable) {
      }
    }

    bassBoost?.let { bb ->
      try {
        bb.enabled = eqEnabled && bassStrength > 0
        if (bb.strengthSupported) {
          bb.setStrength(bassStrength.coerceIn(0, 1000).toShort())
        }
      } catch (_: Throwable) {
      }
    }

    loudnessEnhancer?.let { le ->
      try {
        // Prevent LoudnessEnhancer preamp clipping/whine when Anti-Whine filter is active
        val effectiveGain = if (antiWhineActive) 0 else loudnessGainMb.coerceIn(0, 1000)
        le.enabled = eqEnabled && effectiveGain > 0
        le.setTargetGain(effectiveGain)
      } catch (_: Throwable) {
      }
    }
  }

  fun readBands(fallbackLevels: List<Int>): List<EqBandState> {
    val eq = equalizer ?: return defaultBands(fallbackLevels)
    return try {
      val count = eq.numberOfBands.toInt()
      val range = eq.bandLevelRange
      val min = range[0].toInt()
      val max = range[1].toInt()
      (0 until count).map { idx ->
        val centerHz = (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
        val level = eq.getBandLevel(idx.toShort()).toInt()
        EqBandState(
          bandIndex = idx,
          centerFreqHz = centerHz,
          levelMb = level,
          minLevelMb = min,
          maxLevelMb = max,
        )
      }
    } catch (_: Throwable) {
      defaultBands(fallbackLevels)
    }
  }

  fun computePresetLevels(preset: EqPreset, bands: List<EqBandState>): List<Int> {
    if (preset == EqPreset.CUSTOM) return bands.map { it.levelMb }
    return bands.mapIndexed { idx, band ->
      val ratio = preset.bandRatios.getOrElse(idx) { 0f }
      if (ratio >= 0f) {
        (band.maxLevelMb * ratio).roundToInt()
      } else {
        (band.minLevelMb * (-ratio)).roundToInt()
      }
    }
  }

  fun release() {
    try {
      equalizer?.release()
    } catch (_: Throwable) {
    }
    try {
      bassBoost?.release()
    } catch (_: Throwable) {
    }
    try {
      loudnessEnhancer?.release()
    } catch (_: Throwable) {
    }
    equalizer = null
    bassBoost = null
    loudnessEnhancer = null
    attachedSessionId = 0
    isDspAttached = false
  }

  private fun defaultBands(levels: List<Int>): List<EqBandState> {
    val freqs = listOf(60, 230, 910, 3600, 14000)
    return freqs.mapIndexed { idx, hz ->
      EqBandState(
        bandIndex = idx,
        centerFreqHz = hz,
        levelMb = levels.getOrElse(idx) { 0 }.coerceIn(-1500, 1500),
        minLevelMb = -1500,
        maxLevelMb = 1500,
      )
    }
  }
}
