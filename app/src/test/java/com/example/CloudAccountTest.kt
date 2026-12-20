package com.example

import com.example.data.WaveDeckCloud
import com.example.model.CustomEqPreset
import com.example.model.CustomEqPresetOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudAccountTest {

  private fun preset(id: String, name: String, bass: Int = 200) =
    CustomEqPreset(id = id, name = name, bandLevelsMb = listOf(0, 100, -100), bassBoost = bass)

  @Test
  fun mergeBackup_keepsLocalEdits_andAddsMissingPresets() {
    val local = listOf(preset("a", "Highway", bass = 600))
    val cloud = listOf(preset("a", "Highway", bass = 200), preset("b", "City"))
    val merged = CustomEqPresetOps.mergeBackup(local, cloud)
    assertEquals(listOf("a", "b"), merged.map { it.id })
    assertEquals(600, merged.first { it.id == "a" }.bassBoost)
  }

  @Test
  fun mergeBackup_renamesClashingNames_insteadOfReplacing() {
    val local = listOf(preset("a", "Night"))
    val cloud = listOf(preset("z", "Night"))
    val merged = CustomEqPresetOps.mergeBackup(local, cloud)
    assertEquals(listOf("Night", "Night (2)"), merged.map { it.name })
  }

  @Test
  fun mergeBackup_withNoBackup_changesNothing() {
    val local = listOf(preset("a", "Highway"))
    assertEquals(local, CustomEqPresetOps.mergeBackup(local, emptyList()))
  }

  @Test
  fun keyValidation_rejectsMissingOrMalformedConfig() {
    assertTrue(WaveDeckCloud.isValidPublishableKey("pk_test_Y2xlcmsuZXhhbXBsZS5jb20k"))
    assertFalse(WaveDeckCloud.isValidPublishableKey(""))
    assertFalse(WaveDeckCloud.isValidPublishableKey("sk_test_secretkeymustneverbehere"))
    assertTrue(WaveDeckCloud.isValidConvexUrl("https://happy-otter-123.convex.cloud"))
    assertFalse(WaveDeckCloud.isValidConvexUrl("http://happy-otter-123.convex.cloud"))
    assertFalse(WaveDeckCloud.isValidConvexUrl(""))
  }
}
