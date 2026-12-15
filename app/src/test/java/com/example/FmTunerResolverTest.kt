package com.example

import com.example.data.FmTunerResolver
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.RadioStation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FmTunerResolverTest {

  @Test
  fun `matches named presets and maps dial frequencies deterministically`() {
    val stations = listOf(
      RadioStation("s1", "BBC World Service", "United Kingdom", "GB", "English", "news", "https://stream.example.com/bbc"),
      RadioStation("s2", "Rotana FM 88.0", "Saudi Arabia", "SA", "Arabic", "pop", "https://stream.example.com/rotana"),
      RadioStation("s3", "Quran Radio Riyadh", "Saudi Arabia", "SA", "Arabic", "islam", "https://stream.example.com/quran"),
      RadioStation("s4", "MBC FM Jeddah", "Saudi Arabia", "SA", "Arabic", "arabic", "https://stream.example.com/mbc"),
    )
    val ksaPresets = listOf(
      FmPresetSlot(0, 88.0, "Rotana FM"),
      FmPresetSlot(3, 100.0, "Quran Riy"),
      FmPresetSlot(5, 103.0, "MBC Jed"),
    )

    assertEquals("s2", FmTunerResolver.resolveStationForFrequency(88.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)?.stationUuid)
    assertEquals("s3", FmTunerResolver.resolveStationForFrequency(100.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)?.stationUuid)
    assertEquals("s4", FmTunerResolver.resolveStationForFrequency(103.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)?.stationUuid)

    val dialA = FmTunerResolver.resolveStationForFrequency(98.1, FmRegion.EUROPE_GLOBAL, emptyList(), stations)
    val dialB = FmTunerResolver.resolveStationForFrequency(98.2, FmRegion.EUROPE_GLOBAL, emptyList(), stations)
    val dialARepeat = FmTunerResolver.resolveStationForFrequency(98.1, FmRegion.EUROPE_GLOBAL, emptyList(), stations)
    assertEquals(dialA?.stationUuid, dialARepeat?.stationUuid)
    assertTrue(dialA != null && dialB != null && dialA.stationUuid != dialB.stationUuid)

    assertNull(FmTunerResolver.resolveStationForFrequency(98.1, FmRegion.EUROPE_GLOBAL, ksaPresets, emptyList()))
    assertEquals("SA", FmTunerResolver.countryCodeForRegion(FmRegion.SAUDI_ARABIA))
    assertEquals("US", FmTunerResolver.countryCodeForRegion(FmRegion.NORTH_AMERICA))
    assertEquals("JP", FmTunerResolver.countryCodeForRegion(FmRegion.JAPAN))
    assertNull(FmTunerResolver.countryCodeForRegion(FmRegion.EUROPE_GLOBAL))
  }
}
