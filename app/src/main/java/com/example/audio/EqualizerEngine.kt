package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.model.SpeakerProfile
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

class EqualizerEngine {

  private data class PendingDspConfig(
    val eqEnabled: Boolean,
    val bandLevelsMb: List<Int>,
    val bassStrength: Int,
    val loudnessGainMb: Int,
    val antiWhineActive: Boolean,
    val speakerProfile: SpeakerProfile,
    val virtualizerStrength: Int,
    val warmthBoostPct: Int,
    val clarityBoostPct: Int,
    val bassGuardEnabled: Boolean,
  )

  private val dspLock = Any()
  private val dspExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "WaveDeck-DSP").apply {
      priority = Thread.NORM_PRIORITY + 1
      isDaemon = true
    }
  }
  private val applyScheduled = AtomicBoolean(false)

  @Volatile
  private var pendingConfig: PendingDspConfig? = null

  private var equalizer: Equalizer? = null
  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var virtualizer: Virtualizer? = null
  private var attachedSessionId: Int = 0
  private var cachedBandCount: Int = 5
  private var cachedMinLevelMb: Int = -1500
  private var cachedMaxLevelMb: Int = 1500
  private var cachedCenterFreqsHz: IntArray = intArrayOf(60, 230, 910, 3600, 14000)

  @Volatile
  var isDspAttached: Boolean = false
    private set

  fun attachToAudioSession(
    audioSessionId: Int,
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
    speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
    virtualizerStrength: Int = 0,
    warmthBoostPct: Int = 0,
    clarityBoostPct: Int = 0,
    bassGuardEnabled: Boolean = true,
  ): List<EqBandState> {
    if (audioSessionId <= 0) {
      return defaultBands(bandLevelsMb)
    }
    synchronized(dspLock) {
      if (attachedSessionId != audioSessionId || equalizer == null) {
        releaseLocked()
        attachedSessionId = audioSessionId
        try {
          val eq = Equalizer(0, audioSessionId).apply {
            enabled = eqEnabled || antiWhineActive
          }
          equalizer = eq
          val count = eq.numberOfBands.toInt().coerceAtLeast(1)
          val range = eq.bandLevelRange
          cachedBandCount = count
          cachedMinLevelMb = range[0].toInt()
          cachedMaxLevelMb = range[1].toInt()
          cachedCenterFreqsHz = IntArray(count) { idx ->
            (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
          }
          isDspAttached = true
        } catch (_: Throwable) {
          equalizer = null
          isDspAttached = false
        }

        try {
          val effectiveBass = computeEffectiveBassStrength(bassStrength, speakerProfile, bassGuardEnabled)
          bassBoost = BassBoost(0, audioSessionId).apply {
            enabled = eqEnabled && effectiveBass > 0
            if (strengthSupported) {
              setStrength(effectiveBass.toShort())
            }
          }
        } catch (_: Throwable) {
          bassBoost = null
        }

        try {
          val clampedVirt = virtualizerStrength.coerceIn(0, 1000)
          virtualizer = Virtualizer(0, audioSessionId).apply {
            enabled = eqEnabled && clampedVirt > 0
            if (strengthSupported) {
              setStrength(clampedVirt.toShort())
            }
          }
        } catch (_: Throwable) {
          virtualizer = null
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

      applySettingsLocked(
        eqEnabled = eqEnabled,
        bandLevelsMb = bandLevelsMb,
        bassStrength = bassStrength,
        loudnessGainMb = loudnessGainMb,
        antiWhineActive = antiWhineActive,
        speakerProfile = speakerProfile,
        virtualizerStrength = virtualizerStrength,
        warmthBoostPct = warmthBoostPct,
        clarityBoostPct = clarityBoostPct,
        bassGuardEnabled = bassGuardEnabled,
      )
      return buildBandStatesLocked(bandLevelsMb)
    }
  }

  /**
   * Coalesces rapid Equalizer / Bass / Virtualizer / Clarity slider changes onto a dedicated worker
   * thread so AudioEffect binder IPC never blocks Compose UI frames.
   */
  fun applySettingsAsync(
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
    speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
    virtualizerStrength: Int = 0,
    warmthBoostPct: Int = 0,
    clarityBoostPct: Int = 0,
    bassGuardEnabled: Boolean = true,
  ) {
    pendingConfig = PendingDspConfig(
      eqEnabled = eqEnabled,
      bandLevelsMb = bandLevelsMb.toList(),
      bassStrength = bassStrength,
      loudnessGainMb = loudnessGainMb,
      antiWhineActive = antiWhineActive,
      speakerProfile = speakerProfile,
      virtualizerStrength = virtualizerStrength,
      warmthBoostPct = warmthBoostPct,
      clarityBoostPct = clarityBoostPct,
      bassGuardEnabled = bassGuardEnabled,
    )
    if (applyScheduled.compareAndSet(false, true)) {
      dspExecutor.execute {
        while (true) {
          applyScheduled.set(false)
          val config = pendingConfig ?: break
          pendingConfig = null
          synchronized(dspLock) {
            applySettingsLocked(
              eqEnabled = config.eqEnabled,
              bandLevelsMb = config.bandLevelsMb,
              bassStrength = config.bassStrength,
              loudnessGainMb = config.loudnessGainMb,
              antiWhineActive = config.antiWhineActive,
              speakerProfile = config.speakerProfile,
              virtualizerStrength = config.virtualizerStrength,
              warmthBoostPct = config.warmthBoostPct,
              clarityBoostPct = config.clarityBoostPct,
              bassGuardEnabled = config.bassGuardEnabled,
            )
          }
          if (pendingConfig == null || !applyScheduled.compareAndSet(false, true)) {
            break
          }
        }
      }
    }
  }

  fun applySettings(
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
    speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
    virtualizerStrength: Int = 0,
    warmthBoostPct: Int = 0,
    clarityBoostPct: Int = 0,
    bassGuardEnabled: Boolean = true,
  ) {
    applySettingsAsync(
      eqEnabled = eqEnabled,
      bandLevelsMb = bandLevelsMb,
      bassStrength = bassStrength,
      loudnessGainMb = loudnessGainMb,
      antiWhineActive = antiWhineActive,
      speakerProfile = speakerProfile,
      virtualizerStrength = virtualizerStrength,
      warmthBoostPct = warmthBoostPct,
      clarityBoostPct = clarityBoostPct,
      bassGuardEnabled = bassGuardEnabled,
    )
  }

  private fun applySettingsLocked(
    eqEnabled: Boolean,
    bandLevelsMb: List<Int>,
    bassStrength: Int,
    loudnessGainMb: Int,
    antiWhineActive: Boolean = false,
    speakerProfile: SpeakerProfile = SpeakerProfile.BALANCED,
    virtualizerStrength: Int = 0,
    warmthBoostPct: Int = 0,
    clarityBoostPct: Int = 0,
    bassGuardEnabled: Boolean = true,
  ) {
    equalizer?.let { eq ->
      try {
        val shouldEnableEq = eqEnabled || antiWhineActive
        if (eq.enabled != shouldEnableEq) {
          eq.enabled = shouldEnableEq
        }
        val count = cachedBandCount
        val min = cachedMinLevelMb
        val max = cachedMaxLevelMb
        for (i in 0 until count) {
          val baseLevel = bandLevelsMb.getOrElse(i) { 0 }
          val centerHz = cachedCenterFreqsHz.getOrElse(i) { 1000 }
          val effective = computeEffectiveBandLevelMb(
            baseLevelMb = baseLevel,
            centerFreqHz = centerHz,
            minLevelMb = min,
            maxLevelMb = max,
            eqEnabled = eqEnabled,
            speakerProfile = speakerProfile,
            warmthBoostPct = warmthBoostPct,
            clarityBoostPct = clarityBoostPct,
            bassStrength = bassStrength,
            bassGuardEnabled = bassGuardEnabled,
            antiWhineActive = antiWhineActive,
          )
          eq.setBandLevel(i.toShort(), effective.toShort())
        }
      } catch (_: Throwable) {
      }
    }

    bassBoost?.let { bb ->
      try {
        val effectiveBass = computeEffectiveBassStrength(bassStrength, speakerProfile, bassGuardEnabled)
        val shouldEnableBb = eqEnabled && effectiveBass > 0
        if (bb.enabled != shouldEnableBb) {
          bb.enabled = shouldEnableBb
        }
        if (bb.strengthSupported) {
          bb.setStrength(effectiveBass.toShort())
        }
      } catch (_: Throwable) {
      }
    }

    virtualizer?.let { virt ->
      try {
        val clampedVirt = virtualizerStrength.coerceIn(0, 1000)
        val shouldEnableVirt = eqEnabled && clampedVirt > 0
        if (virt.enabled != shouldEnableVirt) {
          virt.enabled = shouldEnableVirt
        }
        if (virt.strengthSupported) {
          virt.setStrength(clampedVirt.toShort())
        }
      } catch (_: Throwable) {
      }
    }

    loudnessEnhancer?.let { le ->
      try {
        // Prevent LoudnessEnhancer preamp clipping/whine when Anti-Whine filter is active
        val effectiveGain = if (antiWhineActive) 0 else loudnessGainMb.coerceIn(0, 1000)
        val shouldEnableLe = eqEnabled && effectiveGain > 0
        if (le.enabled != shouldEnableLe) {
          le.enabled = shouldEnableLe
        }
        le.setTargetGain(effectiveGain)
      } catch (_: Throwable) {
      }
    }
  }

  fun readBands(fallbackLevels: List<Int>): List<EqBandState> {
    synchronized(dspLock) {
      return buildBandStatesLocked(fallbackLevels)
    }
  }

  private fun buildBandStatesLocked(fallbackLevels: List<Int>): List<EqBandState> {
    val eq = equalizer ?: return defaultBands(fallbackLevels)
    return try {
      val count = cachedBandCount
      val min = cachedMinLevelMb
      val max = cachedMaxLevelMb
      (0 until count).map { idx ->
        val centerHz = cachedCenterFreqsHz.getOrElse(idx) {
          (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
        }
        val level = if (idx < fallbackLevels.size) {
          fallbackLevels[idx].coerceIn(min, max)
        } else {
          eq.getBandLevel(idx.toShort()).toInt()
        }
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
    synchronized(dspLock) {
      pendingConfig = null
      releaseLocked()
    }
  }

  private fun releaseLocked() {
    try {
      equalizer?.release()
    } catch (_: Throwable) {
    }
    try {
      bassBoost?.release()
    } catch (_: Throwable) {
    }
    try {
      virtualizer?.release()
    } catch (_: Throwable) {
    }
    try {
      loudnessEnhancer?.release()
    } catch (_: Throwable) {
    }
    equalizer = null
    bassBoost = null
    virtualizer = null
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

  companion object {
    fun computeEffectiveBassStrength(
      bassStrength: Int,
      speakerProfile: SpeakerProfile,
      bassGuardEnabled: Boolean,
    ): Int {
      val clamped = bassStrength.coerceIn(0, 1000)
      return if (bassGuardEnabled) {
        clamped.coerceAtMost(speakerProfile.bassCapStrength)
      } else {
        clamped
      }
    }

    fun computeEffectiveBandLevelMb(
      baseLevelMb: Int,
      centerFreqHz: Int,
      minLevelMb: Int,
      maxLevelMb: Int,
      eqEnabled: Boolean,
      speakerProfile: SpeakerProfile,
      warmthBoostPct: Int,
      clarityBoostPct: Int,
      bassStrength: Int,
      bassGuardEnabled: Boolean,
      antiWhineActive: Boolean,
    ): Int {
      if (!eqEnabled && !antiWhineActive) return 0

      val base = if (eqEnabled) baseLevelMb else 0
      val profileOffset = if (!eqEnabled) {
        0
      } else {
        when (speakerProfile) {
          SpeakerProfile.BALANCED -> 0
          SpeakerProfile.OLD_LOW_SPEAKER -> when {
            centerFreqHz <= 95 -> -220
            centerFreqHz <= 380 -> 320
            centerFreqHz <= 1600 -> 140
            centerFreqHz <= 5500 -> 260
            else -> 80
          }
          SpeakerProfile.GOOD_HIFI -> when {
            centerFreqHz <= 95 -> 220
            centerFreqHz <= 380 -> 110
            centerFreqHz <= 1600 -> -40
            centerFreqHz <= 5500 -> 120
            else -> 240
          }
          SpeakerProfile.CAR_CABIN -> when {
            centerFreqHz <= 95 -> 140
            centerFreqHz <= 380 -> 180
            centerFreqHz <= 1600 -> 40
            centerFreqHz <= 5500 -> 120
            else -> 60
          }
        }
      }

      val warmth = warmthBoostPct.coerceIn(0, 100)
      val warmthOffset = if (!eqEnabled || warmth == 0) {
        0
      } else {
        when {
          centerFreqHz <= 95 -> {
            if (speakerProfile == SpeakerProfile.OLD_LOW_SPEAKER) {
              (warmth * 0.8f).roundToInt()
            } else {
              (warmth * 2.4f).roundToInt()
            }
          }
          centerFreqHz <= 380 -> (warmth * 4.5f).roundToInt()
          else -> 0
        }
      }

      val clarity = clarityBoostPct.coerceIn(0, 100)
      val clarityOffset = if (!eqEnabled || clarity == 0) {
        0
      } else {
        when {
          centerFreqHz in 700..2499 -> (clarity * 3.5f).roundToInt()
          centerFreqHz in 2500..6500 -> (clarity * 4.5f).roundToInt()
          centerFreqHz > 6500 -> (clarity * 3.4f).roundToInt()
          else -> 0
        }
      }

      var combined = base + profileOffset + warmthOffset + clarityOffset

      // Prevent sub-bass overload & cone rattle when Bass Guard is ON
      if (eqEnabled && bassGuardEnabled && centerFreqHz <= 95) {
        val softCeiling = if (speakerProfile == SpeakerProfile.OLD_LOW_SPEAKER) 450 else 950
        if (combined > softCeiling) {
          combined = softCeiling + ((combined - softCeiling) * 0.35f).roundToInt()
        }
        if (speakerProfile == SpeakerProfile.OLD_LOW_SPEAKER && bassStrength >= 500) {
          combined -= ((bassStrength - 500) * 0.3f).roundToInt()
        }
      }

      val finalLevel = if (antiWhineActive && centerFreqHz >= 2500) {
        // Notch out high-pitched car AUX/FM alternator & hiss whine (3-14 kHz)
        (combined - 350).coerceAtMost(-250)
      } else {
        combined
      }

      return finalLevel.coerceIn(minLevelMb, maxLevelMb)
    }
  }
}
