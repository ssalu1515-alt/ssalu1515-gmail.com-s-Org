package com.example

import android.net.Uri
import android.webkit.WebResourceRequest
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.VideoLiteStore
import com.example.audio.VideoLiteStore.Data
import com.example.audio.VideoLiteStore.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoLiteStoreTest {

  @Test
  fun `history keeps web pages only, newest first, without repeats`() {
    val data = Data()
      .visited("https://a.com/", "A")
      .visited("https://b.com/", "B")
      .visited(VideoLiteStore.PAGE_URL, "Video Lite")
      .visited("https://a.com/", "A again")
    assertEquals(listOf(Entry("https://a.com/", "A again"), Entry("https://b.com/", "B")), data.history)
    val many = (1..80).fold(Data()) { d, i -> d.visited("https://a.com/$i", "$i") }
    assertEquals(50, many.history.size)
    assertEquals("80", many.history.first().title)
  }

  @Test
  fun `bookmarks survive clearing the history and saving`() {
    val url = "https://a.com/?q=1&x=\"2\""
    val saved = Data().visited(url, "It's </script> \"A\"").command("add-bookmark", url).command("clear-history", null)
    assertTrue(saved.history.isEmpty())
    assertEquals(saved, VideoLiteStore.parse(saved.toJson()))
    assertEquals(1, saved.command("add-bookmark", "https://unknown.com/").bookmarks.size)
    assertTrue(saved.command("remove-bookmark", url).bookmarks.isEmpty())
    assertEquals(Data(), VideoLiteStore.parse("not json"))
  }

  @Test
  fun `page commands change the saved data and other links do not`() {
    val app = RuntimeEnvironment.getApplication()
    val url = "https://a.com/watch?v=1&t=2"
    VideoLiteStore.recordVisit(app, url, "A")
    assertTrue(VideoLiteStore.runCommand(app, Uri.parse("wavedeck://video-lite/add-bookmark?url=" + Uri.encode(url))))
    assertEquals(listOf(Entry(url, "A")), VideoLiteStore.load(app).bookmarks)
    assertFalse(VideoLiteStore.runCommand(app, Uri.parse("https://video-lite/clear-history")))
    VideoLiteStore.clear(app)
    assertEquals(Data(), VideoLiteStore.load(app))
  }

  @Test
  fun `only the Video Lite page can change bookmarks and history`() {
    val app = RuntimeEnvironment.getApplication()
    val site = "https://rumble.com/"
    VideoLiteStore.recordVisit(app, site, "Rumble")
    val web = CloudWebPlaybackManager.getOrCreateWebView(app)
    val client = shadowOf(web).webViewClient
    fun open(link: String) = client.shouldOverrideUrlLoading(web, request(link))

    web.loadUrl(site)
    assertTrue("blocked, not opened", open("wavedeck://video-lite/clear-history"))
    assertEquals(1, VideoLiteStore.load(app).history.size)

    web.loadUrl(VideoLiteStore.PAGE_URL)
    assertTrue(open("wavedeck://video-lite/add-bookmark?url=" + Uri.encode(site)))
    assertEquals(listOf(Entry(site, "Rumble")), VideoLiteStore.load(app).bookmarks)
    assertTrue(shadowOf(web).lastEvaluatedJavascript.startsWith("waveDeckData({"))
    assertFalse("sites open in the player", open(site))
  }

  private fun request(link: String) = object : WebResourceRequest {
    override fun getUrl(): Uri = Uri.parse(link)
    override fun isForMainFrame() = true
    override fun isRedirect() = false
    override fun hasGesture() = true
    override fun getMethod() = "GET"
    override fun getRequestHeaders() = emptyMap<String, String>()
  }
}
