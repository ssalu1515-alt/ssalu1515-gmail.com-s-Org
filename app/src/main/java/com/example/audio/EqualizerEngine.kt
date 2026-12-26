package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.model.EqBandState
import com.example.model.EqBands
import com.example.model.EqPreset
import com.example.model.SpeakerProfile
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * WaveDeck's sound engine. The 6-band equalizer and 8D rotation run inside the player
 * ([createAudioProcessor]), so they work the same on every phone. Bass boost, 3D surround and
 * loudness use Android's built-in effects on the player's audio session.
 */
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

  private var bassBoost: BassBoost? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var virtualizer: Virtualizer? = null
  private var attachedSessionId: Int = 0

  @Volatile
  private var dspConfig = DspConfig()

  /** Told about every sound change, so the Cloud hub's web players can follow it. */
  @Volatile
  var onSoundChanged: ((CloudSound) -> Unit)? = null

  private var cloudSound = CloudSound()

  private fun publishCloudSoundLocked(next: CloudSound) {
    cloudSound = next
    onSoundChanged?.invoke(next)
  }

  /** A new processor for each player; all of them follow this engine's live settings. */
  fun createAudioProcessor(): WaveDeckAudioProcessor = WaveDeckAudioProcessor { dspConfig }

  /** Turns 8D audio on or off. Independent of the equalizer switch. */
  fun setSpatial8d(enabled: Boolean, periodSec: Int, depthPct: Int) {
    synchronized(dspLock) {
      dspConfig = dspConfig.copy(
        spatial8dEnabled = enabled,
        spatial8dPeriodSec = periodSec.toFloat(),
        spatial8dDepth = depthPct / 100f,
      )
      publishCloudSoundLocked(cloudSound.copy(dsp = dspConfig))
    }
  }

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
      if (attachedSessionId != audioSessionId) {
        releaseLocked()
        attachedSessionId = audioSessionId
        isDspAttached = true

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
      return defaultBands(bandLevelsMb)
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
    dspConfig = dspConfig.copy(
      bandLevelsMb = EqBands.FREQS_HZ.mapIndexed { i, hz ->
        computeEffectiveBandLevelMb(
          baseLevelMb = bandLevelsMb.getOrElse(i) { 0 },
          centerFreqHz = hz,
          minLevelMb = EqBands.MIN_LEVEL_MB,
          maxLevelMb = EqBands.MAX_LEVEL_MB,
          eqEnabled = eqEnabled,
          speakerProfile = speakerProfile,
          warmthBoostPct = warmthBoostPct,
          clarityBoostPct = clarityBoostPct,
          bassStrength = bassStrength,
          bassGuardEnabled = bassGuardEnabled,
          antiWhineActive = antiWhineActive,
        )
      },
    )
    publishCloudSoundLocked(
      CloudSound(
        dsp = dspConfig,
        bassStrength = if (eqEnabled) {
          computeEffectiveBassStrength(bassStrength, speakerProfile, bassGuardEnabled)
        } else {
          0
        },
        // Same rule as LoudnessEnhancer below: never any extra gain while Anti-Whine is on.
        loudnessGainMb = if (eqEnabled && !antiWhineActive) loudnessGainMb.coerceIn(0, 1000) else 0,
        widenStrength = if (eqEnabled) virtualizerStrength.coerceIn(0, 1000) else 0,
      ),
    )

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

  fun readBands(fallbackLevels: List<Int>): List<EqBandState> = defaultBands(fallbackLevels)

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
    bassBoost = null
    virtualizer = null
    loudnessEnhancer = null
    attachedSessionId = 0
    isDspAttached = false
  }

  private fun defaultBands(levels: List<Int>): List<EqBandState> =
    EqBands.FREQS_HZ.mapIndexed { idx, hz ->
      EqBandState(
        bandIndex = idx,
        centerFreqHz = hz,
        levelMb = levels.getOrElse(idx) { 0 }.coerceIn(EqBands.MIN_LEVEL_MB, EqBands.MAX_LEVEL_MB),
        minLevelMb = EqBands.MIN_LEVEL_MB,
        maxLevelMb = EqBands.MAX_LEVEL_MB,
      )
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
          centerFreqHz in 700..2399 -> (clarity * 3.5f).roundToInt()
          centerFreqHz in 2400..6500 -> (clarity * 4.5f).roundToInt()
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

      val finalLevel = if (antiWhineActive && centerFreqHz >= 2400) {
        // Notch out high-pitched car AUX/FM alternator & hiss whine (3-14 kHz)
        (combined - 350).coerceAtMost(-250)
      } else {
        combined
      }

      return finalLevel.coerceIn(minLevelMb, maxLevelMb)
    }
  }
}
