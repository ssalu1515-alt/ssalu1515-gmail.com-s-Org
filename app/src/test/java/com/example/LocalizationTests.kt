package com.example

import com.example.model.EqPreset
import com.example.model.VehicleStereoType
import com.example.ui.localization.labelRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalizationTests {

  private fun names(path: String): Map<String, String> {
    val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
    val nodes = doc.getElementsByTagName("string")
    return (0 until nodes.length).associate { i ->
      val n = nodes.item(i)
      n.attributes.getNamedItem("name").nodeValue to n.textContent
    }
  }

  @Test
  fun `every English text has an Arabic translation with the same placeholders`() {
    val en = names("src/main/res/values/strings_i18n.xml")
    val ar = names("src/main/res/values-ar/strings_i18n.xml")
    assertTrue("expected the app's texts", en.size > 500)
    assertEquals(en.keys, ar.keys)
    val placeholder = Regex("%\\d\\\$s")
    en.forEach { (key, value) ->
      assertEquals(key, placeholder.findAll(value).map { it.value }.toSet(), placeholder.findAll(ar.getValue(key)).map { it.value }.toSet())
    }
  }

  @Test
  @Config(qualifiers = "ar")
  fun `arabic locale shows arabic text and right-to-left layout`() {
    val app = RuntimeEnvironment.getApplication()
    assertEquals("إلغاء", app.getString(R.string.cancel))
    assertEquals("مسطّح", app.getString(EqPreset.FLAT.labelRes))
    assertEquals(android.view.View.LAYOUT_DIRECTION_RTL, app.resources.configuration.layoutDirection)
    val plans = com.example.audio.HardwareDiagnosticsHelper.recommendCarConnectionPlans(
      context = app,
      stereoType = VehicleStereoType.FM_ONLY,
      diagnostics = com.example.model.HardwareDiagnostics(false, "x", "Speaker", 48000, 256, false),
      frequencyMhz = 102.0,
    )
    assertTrue(plans.any { it.methodTitle.contains("102.0") && it.methodTitle.contains("مُرسِل") })
  }

  @Test
  fun `english stays the default`() {
    val app = RuntimeEnvironment.getApplication()
    assertEquals("Cancel", app.getString(R.string.cancel))
    assertEquals("Flat", app.getString(EqPreset.FLAT.labelRes))
  }
}
