package com.example

import com.example.model.CustomEqPreset
import com.example.model.CustomEqPresetOps
import com.example.model.SpeakerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomEqPresetOpsTest {

  private fun preset(id: String, name: String, bands: List<Int> = listOf(0, 100, 200)) =
    CustomEqPreset(id = id, name = name, bandLevelsMb = bands)

  @Test
  fun upsert_appendsWithoutLimit_andReplacesInPlace() {
    var list = emptyList<CustomEqPreset>()
    repeat(250) { i -> list = CustomEqPresetOps.upsert(list, preset("id$i", "Preset $i")) }
    assertEquals(250, list.size)

    val edited = preset("id10", "Renamed", bands = listOf(300, 300, 300))
    list = CustomEqPresetOps.upsert(list, edited)
    assertEquals(250, list.size)
    assertEquals(10, list.indexOfFirst { it.id == "id10" })
    assertEquals(edited, list[10])
  }

  @Test
  fun remove_dropsOnlyMatchingId() {
    val list = listOf(preset("a", "A"), preset("b", "B"))
    assertEquals(listOf("b"), CustomEqPresetOps.remove(list, "a").map { it.id })
  }

  @Test
  fun uniqueName_addsNumberOnClash_ignoringCase() {
    val list = listOf(preset("a", "Bass Pro"), preset("b", "bass pro (2)"))
    assertEquals("Highway", CustomEqPresetOps.uniqueName(list, "  Highway "))
    assertEquals("BASS PRO (3)", CustomEqPresetOps.uniqueName(list, "BASS PRO"))
    // Renaming a preset to its own name is not a clash.
    assertEquals("Bass Pro", CustomEqPresetOps.uniqueName(list, "Bass Pro", excludeId = "a"))
  }

  @Test
  fun newId_neverCollides() {
    val list = listOf(preset("custom_100", "A"), preset("custom_101", "B"))
    val id = CustomEqPresetOps.newId(list, nowMs = 100)
    assertEquals("custom_102", id)
    assertNotEquals(list.map { it.id }, list.map { it.id } + id)
  }

  @Test
  fun hasUnsavedChanges_detectsSliderEdits() {
    val p = preset("a", "A").copy(bassBoost = 200, speakerProfile = SpeakerProfile.BALANCED)
    fun dirty(bands: List<Int> = p.bandLevelsMb, bass: Int = 200, profile: SpeakerProfile = SpeakerProfile.BALANCED) =
      CustomEqPresetOps.hasUnsavedChanges(p, bands, bass, 0, 0, 0, 0, profile)

    assertFalse(dirty())
    assertTrue(dirty(bands = listOf(0, 150, 200)))
    assertTrue(dirty(bass = 400))
    assertFalse(dirty(bands = emptyList()))
  }
}
