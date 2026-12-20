package com.example.model

/**
 * Pure helpers for the user's named custom EQ presets. There is no cap on how many presets
 * can be stored; these keep names unique and make add/edit/delete predictable.
 */
object CustomEqPresetOps {

  /** Inserts [preset], or replaces the stored preset with the same id in place (keeps list order). */
  fun upsert(presets: List<CustomEqPreset>, preset: CustomEqPreset): List<CustomEqPreset> {
    val idx = presets.indexOfFirst { it.id == preset.id }
    return if (idx < 0) presets + preset else presets.toMutableList().also { it[idx] = preset }
  }

  fun remove(presets: List<CustomEqPreset>, id: String): List<CustomEqPreset> =
    presets.filterNot { it.id == id }

  /** Finds a preset (other than [excludeId]) whose name equals [name], ignoring case and outer spaces. */
  fun findByName(presets: List<CustomEqPreset>, name: String, excludeId: String? = null): CustomEqPreset? {
    val wanted = name.trim()
    return presets.firstOrNull { it.id != excludeId && it.name.trim().equals(wanted, ignoreCase = true) }
  }

  /**
   * Returns [base] if no other preset uses it, otherwise "base (2)", "base (3)", ... so two
   * presets never end up sharing a name.
   */
  fun uniqueName(presets: List<CustomEqPreset>, base: String, excludeId: String? = null): String {
    val trimmed = base.trim().ifBlank { "Custom Preset" }
    if (findByName(presets, trimmed, excludeId) == null) return trimmed
    val stem = trimmed.replace(Regex("""\s*\(\d+\)$"""), "").ifBlank { trimmed }
    var n = 2
    while (findByName(presets, "$stem ($n)", excludeId) != null) n++
    return "$stem ($n)"
  }

  /** Generates an id that is not already used by any stored preset. */
  fun newId(presets: List<CustomEqPreset>, nowMs: Long = System.currentTimeMillis()): String {
    var candidate = nowMs
    while (presets.any { it.id == "custom_$candidate" }) candidate++
    return "custom_$candidate"
  }

  /** True when the live equalizer differs from what is stored in [preset]. */
  fun hasUnsavedChanges(
    preset: CustomEqPreset,
    bandLevelsMb: List<Int>,
    bassBoost: Int,
    warmthBoost: Int,
    clarityBoost: Int,
    virtualizerStrength: Int,
    loudnessGainMb: Int,
    speakerProfile: SpeakerProfile,
  ): Boolean {
    val bandsDiffer = bandLevelsMb.isNotEmpty() &&
      bandLevelsMb.indices.any { i -> bandLevelsMb[i] != preset.bandLevelsMb.getOrElse(i) { 0 } }
    return bandsDiffer ||
      preset.bassBoost != bassBoost ||
      preset.warmthBoost != warmthBoost ||
      preset.clarityBoost != clarityBoost ||
      preset.virtualizerStrength != virtualizerStrength ||
      preset.loudnessGainMb != loudnessGainMb ||
      preset.speakerProfile != speakerProfile
  }

  /**
   * Restores a cloud backup into this phone's presets: every local preset is kept as is, and
   * backed-up presets this phone doesn't have are added after them. A backed-up preset whose
   * name clashes with a different local preset gets a numbered name instead of replacing it.
   */
  fun mergeBackup(local: List<CustomEqPreset>, cloud: List<CustomEqPreset>): List<CustomEqPreset> {
    var merged = local
    for (preset in cloud) {
      if (merged.any { it.id == preset.id }) continue
      val name = uniqueName(merged, preset.name)
      merged = merged + preset.copy(name = name)
    }
    return merged
  }
}
