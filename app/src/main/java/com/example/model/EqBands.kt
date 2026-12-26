package com.example.model

import kotlin.math.ln
import kotlin.math.roundToInt

/** The six equalizer bands WaveDeck shows and processes, the same on every phone. */
object EqBands {
  val FREQS_HZ: List<Int> = listOf(60, 150, 400, 1000, 2400, 15000)
  const val MIN_LEVEL_MB = -1500
  const val MAX_LEVEL_MB = 1500

  /** Bands of Android's usual 5-band equalizer, which WaveDeck used before. */
  private val LEGACY_FREQS_HZ = listOf(60, 230, 910, 3600, 14000)

  /**
   * Converts levels saved for a phone's own equalizer bands to [FREQS_HZ], keeping the shape of
   * the curve. Levels that already have six bands, and empty lists, are returned unchanged.
   */
  fun migrate(levelsMb: List<Int>): List<Int> {
    if (levelsMb.isEmpty() || levelsMb.size == FREQS_HZ.size) return levelsMb
    if (levelsMb.size == 1) return FREQS_HZ.map { levelsMb[0] }
    val source = if (levelsMb.size == LEGACY_FREQS_HZ.size) {
      LEGACY_FREQS_HZ.map { ln(it.toDouble()) }
    } else {
      val lo = ln(60.0)
      val hi = ln(14000.0)
      levelsMb.indices.map { lo + (hi - lo) * it / (levelsMb.size - 1) }
    }
    return FREQS_HZ.map { hz ->
      val x = ln(hz.toDouble())
      when {
        x <= source.first() -> levelsMb.first()
        x >= source.last() -> levelsMb.last()
        else -> {
          val i = source.indexOfLast { it <= x }
          val t = (x - source[i]) / (source[i + 1] - source[i])
          (levelsMb[i] + (levelsMb[i + 1] - levelsMb[i]) * t).roundToInt()
        }
      }
    }
  }
}
