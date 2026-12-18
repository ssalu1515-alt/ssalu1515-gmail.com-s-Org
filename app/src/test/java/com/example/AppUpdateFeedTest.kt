package com.example

import com.example.data.AppUpdateChecker
import com.example.data.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateFeedTest {

  // Same shape the GitHub Release workflow writes to update.json.
  private val feed = """
    {"versionCode": 12, "versionName": "1.0.11",
     "notes": "feat(eq): presets",
     "downloadUrl": "https://github.com/ssalu1515-alt/wavedeck-releases/releases/download/v1.0.11/WaveDeck-1.0.11.apk"}
  """.trimIndent()

  @Test
  fun newerVersion_isUpdateAvailable_withDownloadUrl() {
    val result = AppUpdateChecker.parseFeed(feed, currentVersionCode = 1, currentVersionName = "1.0")
    assertTrue(result is UpdateCheckResult.UpdateAvailable)
    result as UpdateCheckResult.UpdateAvailable
    assertEquals(12, result.versionCode)
    assertEquals("1.0.11", result.versionName)
    assertTrue(result.downloadUrl.endsWith("WaveDeck-1.0.11.apk"))
  }

  @Test
  fun sameOrOlderVersion_isUpToDate() {
    assertTrue(AppUpdateChecker.parseFeed(feed, 12, "1.0.11") is UpdateCheckResult.UpToDate)
    assertTrue(AppUpdateChecker.parseFeed(feed, 20, "1.0.19") is UpdateCheckResult.UpToDate)
  }

  @Test
  fun badFeed_isError_notCrash() {
    assertTrue(AppUpdateChecker.parseFeed("not json", 1, "1.0") is UpdateCheckResult.Error)
    assertTrue(AppUpdateChecker.parseFeed("{}", 1, "1.0") is UpdateCheckResult.Error)
  }

  @Test
  fun defaultFeed_pointsAtPublicReleasesRepo() {
    assertTrue(AppUpdateChecker.DEFAULT_FEED_URL.startsWith("https://github.com/ssalu1515-alt/wavedeck-releases/"))
  }

  @Test
  fun httpDownloadUrl_isRejected() {
    val insecure = feed.replace("https://github.com", "http://github.com")
    val result = AppUpdateChecker.parseFeed(insecure, currentVersionCode = 1, currentVersionName = "1.0")
    assertTrue(result is UpdateCheckResult.Error)
  }
}
