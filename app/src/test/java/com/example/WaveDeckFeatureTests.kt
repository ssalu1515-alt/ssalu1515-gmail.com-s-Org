package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.DeviceMediaScanner
import com.example.audio.HardwareDiagnosticsHelper
import com.example.data.FmTunerResolver
import com.example.data.PersistedSettings
import com.example.data.PersonalBroadcastRepository
import com.example.data.RadioBrowserRepository
import com.example.data.SecureCredentialStore
import com.example.model.BroadcastServerType
import com.example.model.CapabilityStatus
import com.example.model.EqPreset
import com.example.model.FmPresetSlot
import com.example.model.FmRegion
import com.example.model.HardwareDiagnostics
import com.example.model.RadioCategory
import com.example.model.RadioStation
import com.example.model.VehicleStereoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WaveDeckFeatureTests {

  @Test
  fun `preserved settings defaults remain intact for car anti-whine and low latency`() {
    val defaults = PersistedSettings()
    assertEquals(EqPreset.CAR_CLEAN, defaults.eqPreset)
    assertTrue(defaults.antiWhineEnabled)
    assertTrue(defaults.lowLatencyMode)
    assertEquals(0, defaults.loudnessGainMb)
    assertEquals(200, defaults.bassBoostStrength)
  }

  @Test
  fun `radio browser search query builds expected low bandwidth and country params`() {
    val path = RadioBrowserRepository.buildQueryPath(
      query = "Quran",
      category = RadioCategory.SAUDI_ARABIA,
      countryCodeOverride = "SA",
      lowBandwidthMode = true,
    )
    assertTrue(path.contains("countrycode=SA"))
    assertTrue(path.contains("name=Quran"))
    assertTrue(path.contains("bitrateMax=96"))
  }

  @Test
  fun `radio browser parser skips invalid urls and sorts lowest bitrate first in low bandwidth mode`() {
    val json = """
      [
        {"stationuuid":"1","name":"High Rate","country":"SA","url_resolved":"https://stream1.example.com/live.mp3","codec":"MP3","bitrate":192,"clickcount":50},
        {"stationuuid":"2","name":"Bad Scheme","country":"SA","url_resolved":"javascript:alert(1)","codec":"MP3","bitrate":64,"clickcount":99},
        {"stationuuid":"3","name":"Low Data AAC","country":"SA","url_resolved":"https://stream2.example.com/live.aac","codec":"AAC","bitrate":48,"clickcount":10}
      ]
    """.trimIndent()
    val stations = RadioBrowserRepository.parseStationsJson(json, lowBandwidthMode = true)
    assertEquals(2, stations.size)
    assertEquals("Low Data AAC", stations.first().name)
    assertEquals(48, stations.first().bitrateKbps)
  }

  @Test
  fun `personal broadcast parser handles azuracast and icecast payloads`() {
    val azura = """
      {
        "is_online": true,
        "listeners": {"current": 42},
        "now_playing": {"song": {"text": "WaveDeck Night Mix"}}
      }
    """.trimIndent()
    val azuraStatus = PersonalBroadcastRepository.parseStatusJson(BroadcastServerType.AZURACAST, azura)
    assertTrue(azuraStatus.isReachable)
    assertTrue(azuraStatus.isLive)
    assertEquals(42, azuraStatus.listeners)
    assertEquals("WaveDeck Night Mix", azuraStatus.currentTrackTitle)

    val icecast = """
      {
        "icestats": {
          "source": {"listeners": 17, "bitrate": 128, "title": "Riyadh Cruise"}
        }
      }
    """.trimIndent()
    val iceStatus = PersonalBroadcastRepository.parseStatusJson(BroadcastServerType.ICECAST, icecast)
    assertTrue(iceStatus.isLive)
    assertEquals(17, iceStatus.listeners)
    assertEquals(128, iceStatus.detectedBitrateKbps)
    assertEquals("Riyadh Cruise", iceStatus.currentTrackTitle)
  }

  @Test
  fun `url validation blocks unsafe schemes and accepts valid radio urls`() {
    assertTrue(SecureCredentialStore.isValidStreamUrl("https://stream.radio.example/live.mp3"))
    assertTrue(SecureCredentialStore.isValidStreamUrl("http://icecast.example.org:8000/mount"))
    assertFalse(SecureCredentialStore.isValidStreamUrl("file:///etc/passwd"))
    assertFalse(SecureCredentialStore.isValidStreamUrl("javascript:alert(1)"))
    assertFalse(SecureCredentialStore.isValidHttpsUrl("http://insecure.example.com/feed.json"))
  }

  @Test
  fun `hardware matrix never fabricates native fm transmitter support`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val report = HardwareDiagnosticsHelper.buildCompatibilityReport(context)
    val fmTx = report.capabilities.first { it.id == "fm_tx" }
    assertEquals(CapabilityStatus.UNSUPPORTED, fmTx.status)
    assertTrue(report.capabilities.size >= 8)
  }

  @Test
  fun `car connect wizard prioritizes zero hardware options first`() {
    val diag = HardwareDiagnostics(
      hasInternalFmTransmitter = false,
      activeOutputLabel = "Phone Speaker",
      outputRouteType = "Speaker",
      audioSampleRateHz = 48000,
      bufferFrames = 256,
      lowLatencySupported = false,
      isExternalCarRoute = false,
    )
    val fmPlans = HardwareDiagnosticsHelper.recommendCarConnectionPlans(
      context = org.robolectric.RuntimeEnvironment.getApplication(),
      stereoType = VehicleStereoType.FM_ONLY,
      diagnostics = diag,
      frequencyMhz = 102.0,
    )
    assertFalse(fmPlans.first().requiresExtraHardware)
    assertTrue(fmPlans.any { it.requiresExtraHardware && it.methodTitle.contains("102.0") })
  }

  @Test
  fun `device media scanner classifies downloaded audio and video files accurately`() {
    assertEquals(
      DeviceMediaScanner.MediaKind.AUDIO,
      DeviceMediaScanner.classifyMediaFile("new_download.mp3", "audio/mpeg"),
    )
    assertEquals(
      DeviceMediaScanner.MediaKind.AUDIO,
      DeviceMediaScanner.classifyMediaFile("voice_track.m4a", ""),
    )
    assertEquals(
      DeviceMediaScanner.MediaKind.AUDIO,
      DeviceMediaScanner.classifyMediaFile("lossless.flac", "application/octet-stream"),
    )
    assertEquals(
      DeviceMediaScanner.MediaKind.VIDEO,
      DeviceMediaScanner.classifyMediaFile("car_dashcam.mp4", "video/mp4"),
    )
    assertEquals(
      DeviceMediaScanner.MediaKind.VIDEO,
      DeviceMediaScanner.classifyMediaFile("music_clip.mkv", ""),
    )
    assertNull(DeviceMediaScanner.classifyMediaFile("invoice.pdf", "application/pdf"))
    assertNull(DeviceMediaScanner.classifyMediaFile("album_art.jpg", "image/jpeg"))
    assertEquals("track_name", DeviceMediaScanner.stripExtension("track_name.mp3"))
    assertEquals("mp4", DeviceMediaScanner.extensionOf("holiday.clip.mp4"))
  }

  @Test
  fun `persisted settings include empty defaults for mobile folder sync and picked media`() {
    val defaults = PersistedSettings()
    assertTrue(defaults.linkedFolderUris.isEmpty())
    assertTrue(defaults.pickedMediaEntries.isEmpty())
  }

  @Test
  fun `fm tuner resolver matches named presets and maps dial frequencies deterministically`() {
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

    val rotana = FmTunerResolver.resolveStationForFrequency(88.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)
    val quran = FmTunerResolver.resolveStationForFrequency(100.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)
    val mbc = FmTunerResolver.resolveStationForFrequency(103.0, FmRegion.SAUDI_ARABIA, ksaPresets, stations)
    assertEquals("s2", rotana?.stationUuid)
    assertEquals("s3", quran?.stationUuid)
    assertEquals("s4", mbc?.stationUuid)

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
