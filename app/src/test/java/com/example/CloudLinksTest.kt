package com.example

import com.example.audio.CloudLinks
import com.example.ui.screens.buildAllCloudServices
import java.io.File
import java.net.URI
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudLinksTest {

  private val assets = "file:///android_asset/"

  private fun leaves(url: String) = URI(url).let { CloudLinks.leavesWaveDeck(it.scheme, it.host) }

  @Test
  fun `every built-in cloud app opens inside WaveDeck`() {
    val urls = buildAllCloudServices(emptyList()).flatMap { listOf(it.webUrl, it.searchUrl) }
    val (own, web) = urls.partition { it.startsWith(assets) }
    web.forEach { assertFalse(it, leaves(it)) }
    // WaveDeck's own pages: the file ships with the app, and its links stay inside too.
    own.forEach { url ->
      val html = File("src/main/assets/" + url.removePrefix(assets).substringBefore('#')).readText()
      val links = Regex("(?:href|action)=\"([^\"]+)\"").findAll(html).map { it.groupValues[1] }.toList()
      assertTrue(url, links.isNotEmpty())
      links.forEach { assertFalse(it, leaves(it)) }
    }
  }

  @Test
  fun `links that hand over to another app are blocked`() {
    listOf(
      "https://spotify.app.link/?product=open",
      "https://play.google.com/store/apps/details?id=com.spotify.music",
      "https://apps.apple.com/app/id1",
      "market://details?id=com.spotify.music",
      "intent://open.spotify.com/",
      "spotify://track/1",
    ).forEach { assertTrue(it, leaves(it)) }
  }

  @Test
  fun `sign-in pages and lookalike hosts still open`() {
    listOf(
      "https://accounts.google.com/signin",
      "https://accounts.spotify.com/login",
      "https://idmsa.apple.com/appleauth",
      "https://myapp.link/",
    ).forEach { assertFalse(it, leaves(it)) }
  }
}
