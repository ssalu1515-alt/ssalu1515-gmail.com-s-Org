package com.example.data

import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.RadioStation
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TunerAudioSource(val label: String) {
  LIVE_FM("Live FM"),
  DECK_AUDIO("Deck Audio"),
}

/**
 * Maps an FM dial frequency, region, and user presets onto real live stations
 * fetched from RadioBrowserRepository. Never fabricates URLs or stations.
 */
object FmTunerResolver {

  fun countryCodeForRegion(region: FmRegion): String? = when (region) {
    FmRegion.SAUDI_ARABIA -> "SA"
    FmRegion.NORTH_AMERICA -> "US"
    FmRegion.JAPAN -> "JP"
    FmRegion.EUROPE_GLOBAL -> null
  }

  fun resolveStationForFrequency(
    frequencyMhz: Double,
    region: FmRegion,
    presets: List<FmPresetSlot>,
    stationPool: List<RadioStation>,
  ): RadioStation? {
    if (stationPool.isEmpty()) return null

    val matchingPreset = presets.firstOrNull { slot ->
      abs(slot.frequencyMhz - frequencyMhz) < 0.05 &&
        !isGenericPresetLabel(slot.stationLabel)
    }

    if (matchingPreset != null) {
      val matched = findBestPresetMatch(matchingPreset.stationLabel, stationPool)
      if (matched != null) return matched
    }

    val safeStepMhz = region.stepMhz.takeIf { it > 0.0 } ?: 0.1
    val stepIndex = ((frequencyMhz - region.minFreqMhz) / safeStepMhz)
      .roundToInt()
      .coerceAtLeast(0)
    return stationPool[stepIndex % stationPool.size]
  }

  private fun isGenericPresetLabel(label: String): Boolean {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return true
    return trimmed.matches(Regex("^(CH|PRESET|SLOT)\\s*\\d+$", RegexOption.IGNORE_CASE))
  }

  private fun findBestPresetMatch(
    label: String,
    stationPool: List<RadioStation>,
  ): RadioStation? {
    val tokens = label.lowercase()
      .split(Regex("[^a-z0-9\\u0600-\\u06FF]+"))
      .filter { it.length >= 2 }

    if (tokens.isEmpty()) return null

    val expandedTokens = tokens.map { token ->
      when (token) {
        "riy" -> "riyadh"
        "jed" -> "jeddah"
        else -> token
      }
    }

    val nonGeneric = expandedTokens.filterNot { it == "fm" || it == "am" || it == "radio" }
    val searchTerms = if (nonGeneric.isNotEmpty()) nonGeneric else expandedTokens

    var bestStation: RadioStation? = null
    var bestScore = 0

    for (station in stationPool) {
      val haystack = buildString {
        append(station.name.lowercase())
        append(' ')
        append(station.tags.lowercase())
        append(' ')
        append(station.country.lowercase())
      }

      var score = 0
      for (term in searchTerms) {
        if (haystack.contains(term)) {
          score += if (term == "riyadh" || term == "jeddah") 1 else 3
        }
      }
      if (score > bestScore) {
        bestScore = score
        bestStation = station
      }
    }

    return if (bestScore > 0) bestStation else null
  }
}
