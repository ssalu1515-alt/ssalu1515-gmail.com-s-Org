package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.EqBands
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Immutable sound settings; the audio thread picks up a new one at the next block. */
data class DspConfig(
  /** Final gain of each [EqBands.FREQS_HZ] band, in millibels. */
  val bandLevelsMb: List<Int> = List(EqBands.FREQS_HZ.size) { 0 },
  val spatial8dEnabled: Boolean = false,
  /** Seconds for the sound to travel once around the listener. */
  val spatial8dPeriodSec: Float = 10f,
  /** 0..1: how far to the sides the sound travels. */
  val spatial8dDepth: Float = 0.8f,
)

/** One second-order filter section (RBJ cookbook), with separate memory per channel. */
internal class Biquad(channels: Int) {
  private var b0 = 1.0
  private var b1 = 0.0
  private var b2 = 0.0
  private var a1 = 0.0
  private var a2 = 0.0
  private val z1 = DoubleArray(channels)
  private val z2 = DoubleArray(channels)

  fun setPeaking(sampleRate: Int, freqHz: Double, q: Double, gainDb: Double) {
    val a = 10.0.pow(gainDb / 40.0)
    val w = 2.0 * PI * freqHz / sampleRate
    val alpha = sin(w) / (2.0 * q)
    val c = cos(w)
    set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
  }

  fun setHighShelf(sampleRate: Int, freqHz: Double, q: Double, gainDb: Double) {
    val a = 10.0.pow(gainDb / 40.0)
    val w = 2.0 * PI * freqHz / sampleRate
    val c = cos(w)
    val k = 2.0 * sqrt(a) * sin(w) / (2.0 * q)
    set(
      a * ((a + 1) + (a - 1) * c + k),
      -2 * a * ((a - 1) + (a + 1) * c),
      a * ((a + 1) + (a - 1) * c - k),
      (a + 1) - (a - 1) * c + k,
      2 * ((a - 1) - (a + 1) * c),
      (a + 1) - (a - 1) * c - k,
    )
  }

  private fun set(nb0: Double, nb1: Double, nb2: Double, na0: Double, na1: Double, na2: Double) {
    b0 = nb0 / na0
    b1 = nb1 / na0
    b2 = nb2 / na0
    a1 = na1 / na0
    a2 = na2 / na0
  }

  fun process(ch: Int, x: Double): Double {
    val y = b0 * x + z1[ch]
    z1[ch] = b1 * x - a1 * y + z2[ch]
    z2[ch] = b2 * x - a2 * y
    return y
  }

  fun reset() {
    z1.fill(0.0)
    z2.fill(0.0)
  }
}

/**
 * The 6-band equalizer, the 8D rotation and a peak limiter that stops boosted bands from
 * clipping. Works on interleaved samples in -1..1. No Android classes, so it can be unit tested.
 */
class WaveDeckDspCore(private val sampleRate: Int, private val channels: Int) {

  private val bandCount = EqBands.FREQS_HZ.size
  private val filters = Array(bandCount) { Biquad(channels) }
  private val currentDb = DoubleArray(bandCount)
  private val smoothing = 1.0 - exp(-BLOCK_FRAMES / (sampleRate * 0.03))

  private var wet = 0.0
  private var depth = 0.8
  private var phase = 0.0
  private val delayMask: Int
  private val delayLine: DoubleArray
  private var delayPos = 0
  private val maxDelay = sampleRate * MAX_EAR_DELAY_SEC
  private var lowLeft = 0.0
  private var lowRight = 0.0
  private val earLowPass = 1.0 - exp(-2.0 * PI * 2500.0 / sampleRate)

  private var limiterGain = 1.0
  private val limiterRelease = 1.0 - exp(-1.0 / (sampleRate * 0.15))
  private val limiterHoldFrames = (sampleRate * 0.025).toInt()
  private var limiterHold = 0

  init {
    var size = 16
    while (size < maxDelay + 4) size *= 2
    delayLine = DoubleArray(size)
    delayMask = size - 1
    updateFilters()
  }

  /** True when the output would equal the input, so the caller can copy instead. */
  fun isNeutral(config: DspConfig): Boolean =
    config.bandLevelsMb.all { it == 0 } && currentDb.all { it == 0.0 } &&
      !(config.spatial8dEnabled && channels == 2) && wet == 0.0 && limiterGain == 1.0

  /** Processes [frames] frames of [samples] in place. */
  fun process(samples: FloatArray, frames: Int, config: DspConfig) {
    var start = 0
    while (start < frames) {
      val end = minOf(start + BLOCK_FRAMES, frames)
      advanceBands(config)
      val use8d = advanceSpatial(config)
      val phaseStep = 2.0 * PI / (config.spatial8dPeriodSec.coerceIn(2f, 60f) * sampleRate)
      for (f in start until end) {
        val base = f * channels
        for (ch in 0 until channels) {
          var x = samples[base + ch].toDouble()
          for (filter in filters) x = filter.process(ch, x)
          samples[base + ch] = x.toFloat()
        }
        if (use8d) {
          rotate(samples, base)
          phase += phaseStep
          if (phase > 2.0 * PI) phase -= 2.0 * PI
        }
        limit(samples, base)
      }
      start = end
    }
  }

  fun reset() {
    filters.forEach { it.reset() }
    delayLine.fill(0.0)
    lowLeft = 0.0
    lowRight = 0.0
    limiterGain = 1.0
    limiterHold = 0
  }

  /** Glides band gains toward their targets so dragging a dot never clicks. */
  private fun advanceBands(config: DspConfig) {
    var changed = false
    for (i in 0 until bandCount) {
      val target = config.bandLevelsMb.getOrElse(i) { 0 } / 100.0
      val diff = target - currentDb[i]
      if (diff == 0.0) continue
      currentDb[i] = if (abs(diff) < 0.02) target else currentDb[i] + diff * smoothing
      changed = true
    }
    if (changed) updateFilters()
  }

  private fun updateFilters() {
    val nyquistGuard = sampleRate * 0.45
    for (i in 0 until bandCount) {
      if (i == bandCount - 1) {
        // The top band is a shelf, so it also covers the treble between 2.4 and 15 kHz.
        filters[i].setHighShelf(sampleRate, minOf(TREBLE_SHELF_HZ, sampleRate * 0.4), 0.6, currentDb[i])
      } else {
        val hz = EqBands.FREQS_HZ[i].toDouble()
        filters[i].setPeaking(sampleRate, minOf(hz, nyquistGuard), 0.9, currentDb[i])
      }
    }
  }

  private fun advanceSpatial(config: DspConfig): Boolean {
    if (channels != 2) return false
    val target = if (config.spatial8dEnabled) 1.0 else 0.0
    if (wet == 0.0 && target == 1.0) phase = 0.0 // always start in front of the listener
    val diff = target - wet
    wet = if (abs(diff) < 0.001) target else wet + diff * smoothing
    depth += (config.spatial8dDepth.coerceIn(0f, 1f) - depth) * smoothing
    return wet > 0.0
  }

  /**
   * Places the sound on a circle around the head. The ear facing away hears it quieter, slightly
   * later and duller, and sound behind the listener is duller in both ears.
   */
  private fun rotate(samples: FloatArray, base: Int) {
    val inL = samples[base].toDouble()
    val inR = samples[base + 1].toDouble()
    val mid = (inL + inR) * 0.5
    val side = (inL - inR) * 0.5 * (1.0 - 0.6 * depth)
    delayLine[delayPos] = mid

    val pan = sin(phase) * depth // -1 left .. 1 right
    val behind = (-cos(phase)).coerceAtLeast(0.0) * depth
    val angle = (pan * 0.88 + 1.0) * PI / 4.0
    val gainL = cos(angle) * SQRT2
    val gainR = sin(angle) * SQRT2

    var left = delayed(if (pan > 0) pan * maxDelay else 0.0) * gainL + side
    var right = delayed(if (pan < 0) -pan * maxDelay else 0.0) * gainR - side
    delayPos = (delayPos + 1) and delayMask

    lowLeft += (left - lowLeft) * earLowPass
    lowRight += (right - lowRight) * earLowPass
    val dullL = (pan.coerceAtLeast(0.0) * 0.6 + behind * 0.35).coerceAtMost(0.8)
    val dullR = ((-pan).coerceAtLeast(0.0) * 0.6 + behind * 0.35).coerceAtMost(0.8)
    left += (lowLeft - left) * dullL
    right += (lowRight - right) * dullR

    samples[base] = (inL + (left - inL) * wet).toFloat()
    samples[base + 1] = (inR + (right - inR) * wet).toFloat()
  }

  private fun delayed(delay: Double): Double {
    val whole = delay.toInt()
    val frac = delay - whole
    val a = delayLine[(delayPos - whole) and delayMask]
    val b = delayLine[(delayPos - whole - 1) and delayMask]
    return a + (b - a) * frac
  }

  /** Turns all channels down together the moment one would exceed full scale, then recovers. */
  private fun limit(samples: FloatArray, base: Int) {
    var peak = 0.0
    for (ch in 0 until channels) peak = maxOf(peak, abs(samples[base + ch].toDouble()))
    if (peak * limiterGain > 1.0) limiterGain = 1.0 / peak
    if (limiterGain < 1.0 && peak * limiterGain > 0.98) {
      // Hold through the next bass wave: recovering between waves distorts deep bass.
      limiterHold = limiterHoldFrames
    } else if (limiterHold > 0) {
      limiterHold--
    } else if (limiterGain < 1.0) {
      limiterGain += (1.0 - limiterGain) * limiterRelease
      if (limiterGain > 0.9999) limiterGain = 1.0
      if (peak * limiterGain > 1.0) limiterGain = 1.0 / peak
    }
    if (limiterGain != 1.0) {
      for (ch in 0 until channels) samples[base + ch] = (samples[base + ch] * limiterGain).toFloat()
    }
  }

  private companion object {
    const val BLOCK_FRAMES = 64
    const val MAX_EAR_DELAY_SEC = 0.0006
    const val TREBLE_SHELF_HZ = 5000.0
    val SQRT2 = sqrt(2.0)
  }
}

/** Runs [WaveDeckDspCore] inside ExoPlayer, for radio, music and video alike. */
@OptIn(UnstableApi::class)
class WaveDeckAudioProcessor(private val config: () -> DspConfig) : BaseAudioProcessor() {

  private var core: WaveDeckDspCore? = null
  private var scratch = FloatArray(0)

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
      throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
    }
    // Mono radio is played as stereo so 8D can move it between the ears.
    val outChannels = if (inputAudioFormat.channelCount == 1) 2 else inputAudioFormat.channelCount
    return AudioFormat(inputAudioFormat.sampleRate, outChannels, C.ENCODING_PCM_16BIT)
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val dsp = core ?: return
    val inChannels = inputAudioFormat.channelCount
    val outChannels = outputAudioFormat.channelCount
    val frames = inputBuffer.remaining() / inputAudioFormat.bytesPerFrame
    if (frames == 0) return
    val out = replaceOutputBuffer(frames * outputAudioFormat.bytesPerFrame)
    val current = config()

    if (dsp.isNeutral(current)) {
      if (inChannels == outChannels) {
        out.put(inputBuffer)
      } else {
        repeat(frames) {
          val s = inputBuffer.short
          out.putShort(s)
          out.putShort(s)
        }
      }
    } else {
      val total = frames * outChannels
      if (scratch.size < total) scratch = FloatArray(total)
      if (inChannels == outChannels) {
        for (i in 0 until total) scratch[i] = inputBuffer.short / 32768f
      } else {
        for (f in 0 until frames) {
          val s = inputBuffer.short / 32768f
          scratch[f * 2] = s
          scratch[f * 2 + 1] = s
        }
      }
      dsp.process(scratch, frames, current)
      for (i in 0 until total) {
        out.putShort((scratch[i] * 32768f).toInt().coerceIn(-32768, 32767).toShort())
      }
    }
    out.flip()
  }

  override fun onFlush() {
    val format = outputAudioFormat
    core = if (format.sampleRate > 0 && format.channelCount > 0) {
      WaveDeckDspCore(format.sampleRate, format.channelCount)
    } else {
      null
    }
  }

  override fun onReset() {
    core = null
    scratch = FloatArray(0)
  }
}
