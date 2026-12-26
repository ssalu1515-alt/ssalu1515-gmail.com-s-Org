package com.example

import com.example.data.WaveDeckCloud
import com.example.model.CustomEqPreset
import com.example.model.CustomEqPresetOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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
  fun keyValidation_acceptsOnlyPublicClientKeys() {
    fun jwt(role: String) = "x." + java.util.Base64.getUrlEncoder().withoutPadding()
      .encodeToString("""{"role":"$role"}""".toByteArray()) + ".y"
    assertTrue(WaveDeckCloud.isValidPublishableKey("sb_publishable_abcdefghijkl"))
    assertTrue(WaveDeckCloud.isValidPublishableKey(jwt("anon")))
    assertFalse(WaveDeckCloud.isValidPublishableKey(jwt("service_role")))
    assertFalse(WaveDeckCloud.isValidPublishableKey("sb_secret_abcdefghijkl"))
    assertFalse(WaveDeckCloud.isValidPublishableKey("not-configured"))
    assertTrue(WaveDeckCloud.isValidUrl("https://abcdefgh.supabase.co"))
    assertFalse(WaveDeckCloud.isValidUrl("http://abcdefgh.supabase.co"))
    assertFalse(WaveDeckCloud.isValidUrl("not-configured"))
  }

  @Test
  fun pkceChallenge_matchesTheRfc7636Example() {
    assertEquals(
      "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
      WaveDeckCloud.challengeFor("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
    )
  }

  @Test
  fun userAndErrors_areReadFromSupabaseResponses() {
    val user = WaveDeckCloud.parseUser(
      org.json.JSONObject("""{"id":"u1","email":"sam@example.com","user_metadata":{"full_name":"Sam Lee"}}"""),
    )
    assertEquals("Sam Lee", user.name)
    val unnamed = WaveDeckCloud.parseUser(org.json.JSONObject("""{"id":"u1","email":"sam@example.com"}"""))
    assertEquals("sam", unnamed.name)
    assertEquals("Bad code", WaveDeckCloud.errorMessage("""{"code":400,"msg":"Bad code"}"""))
    assertEquals(null, WaveDeckCloud.errorMessage("<html>"))
  }
}
