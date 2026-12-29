package com.example.audio

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * History and bookmarks for the Cloud hub's Video Lite page (assets/video_lite.html). Kept on this
 * phone only, and handed to that page alone: websites opened from it can't read or change them.
 */
object VideoLiteStore {
  const val SERVICE_ID = "video_lite"
  const val PAGE_URL = "file:///android_asset/video_lite.html"
  const val PREFS_NAME = "wavedeck_video_lite"
  private const val MAX_HISTORY = 50
  private const val MAX_BOOKMARKS = 100

  data class Entry(val url: String, val title: String)

  data class Data(val history: List<Entry> = emptyList(), val bookmarks: List<Entry> = emptyList()) {
    /** Newest first; a page seen again moves to the top with its latest title. */
    fun visited(url: String, title: String): Data =
      if (!isWebPage(url) || title.isBlank()) this
      else copy(history = (listOf(Entry(url, title.take(200))) + history.filterNot { it.url == url }).take(MAX_HISTORY))

    /** Applies a command link from the page, such as wavedeck://video-lite/clear-history. */
    fun command(name: String, url: String?): Data = when (name) {
      "clear-history" -> copy(history = emptyList())
      "add-bookmark" -> {
        val entry = history.firstOrNull { it.url == url }
        if (entry == null || bookmarks.any { it.url == url }) this
        else copy(bookmarks = (listOf(entry) + bookmarks).take(MAX_BOOKMARKS))
      }
      "remove-bookmark" -> copy(bookmarks = bookmarks.filterNot { it.url == url })
      else -> this
    }

    fun toJson(): String = JSONObject()
      .put("history", toArray(history)).put("bookmarks", toArray(bookmarks)).toString()
  }

  fun parse(raw: String?): Data = try {
    val obj = JSONObject(raw.orEmpty())
    Data(fromArray(obj.optJSONArray("history")), fromArray(obj.optJSONArray("bookmarks")))
  } catch (_: org.json.JSONException) {
    Data()
  }

  fun isPage(url: String?): Boolean = url?.substringBefore('#') == PAGE_URL

  fun load(context: Context): Data = parse(prefs(context).getString("data", null))

  fun recordVisit(context: Context, url: String, title: String) =
    save(context, load(context).visited(url, title))

  /** Returns false when [link] is not one of the page's commands. */
  fun runCommand(context: Context, link: Uri): Boolean {
    if (link.scheme != "wavedeck" || link.host != "video-lite") return false
    save(context, load(context).command(link.lastPathSegment.orEmpty(), link.getQueryParameter("url")))
    return true
  }

  fun clear(context: Context) = prefs(context).edit().clear().apply()

  private fun save(context: Context, data: Data) =
    prefs(context).edit().putString("data", data.toJson()).apply()

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun isWebPage(url: String) = url.startsWith("https://") || url.startsWith("http://")

  private fun toArray(entries: List<Entry>) = JSONArray().apply {
    entries.forEach { put(JSONObject().put("url", it.url).put("title", it.title)) }
  }

  private fun fromArray(array: JSONArray?): List<Entry> = (0 until (array?.length() ?: 0)).mapNotNull { i ->
    val obj = array?.optJSONObject(i) ?: return@mapNotNull null
    Entry(obj.optString("url"), obj.optString("title")).takeIf { isWebPage(it.url) }
  }
}
