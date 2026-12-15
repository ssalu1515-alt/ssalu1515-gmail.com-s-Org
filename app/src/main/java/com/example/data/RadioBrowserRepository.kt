package com.example.data

import android.content.Context
import com.example.model.RadioCategory
import com.example.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

sealed class RadioDirectoryResult {
  data object Loading : RadioDirectoryResult()
  data class Success(val stations: List<RadioStation>, val mirrorHost: String) : RadioDirectoryResult()
  data class Error(val message: String) : RadioDirectoryResult()
}

/**
 * Queries the real open-source Radio Browser API across redundant HTTPS mirrors.
 * Caches previously fetched real station payloads locally for instant cold starts.
 */
object RadioBrowserRepository {

  private val API_MIRRORS = listOf(
    "https://de1.api.radio-browser.info",
    "https://fr1.api.radio-browser.info",
    "https://nl1.api.radio-browser.info",
    "https://at1.api.radio-browser.info",
  )

  private const val USER_AGENT = "WaveDeck-Android/1.0 (Car Audio & Radio)"
  private const val CACHE_PREFS = "wavedeck_radio_cache"

  @Volatile
  private var preferredMirrorIndex: Int = 0

  private val memoryCache = ConcurrentHashMap<String, List<RadioStation>>()

  fun loadCachedStations(
    context: Context,
    cacheKey: String,
    lowBandwidthMode: Boolean = false,
  ): List<RadioStation> {
    memoryCache[cacheKey]?.let { if (it.isNotEmpty()) return it }
    return try {
      val prefs = context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
      val rawJson = prefs.getString(cacheKey, null) ?: return emptyList()
      val parsed = parseStationsJson(rawJson, lowBandwidthMode)
      if (parsed.isNotEmpty()) {
        memoryCache[cacheKey] = parsed
      }
      parsed
    } catch (_: Throwable) {
      emptyList()
    }
  }

  private fun saveCachedStations(
    context: Context,
    cacheKey: String,
    rawJson: String,
    stations: List<RadioStation>,
  ) {
    if (stations.isEmpty()) return
    memoryCache[cacheKey] = stations
    try {
      context.applicationContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(cacheKey, rawJson)
        .apply()
    } catch (_: Throwable) {
    }
  }

  private fun orderedMirrorIndices(): List<Int> {
    val start = preferredMirrorIndex.coerceIn(0, API_MIRRORS.lastIndex)
    return List(API_MIRRORS.size) { offset -> (start + offset) % API_MIRRORS.size }
  }

  suspend fun fetchStations(
    query: String = "",
    category: RadioCategory = RadioCategory.TRENDING,
    countryCodeOverride: String? = null,
    lowBandwidthMode: Boolean = false,
    cacheContext: Context? = null,
    cacheKey: String? = null,
  ): RadioDirectoryResult = withContext(Dispatchers.IO) {
    val path = buildQueryPath(
      query = query,
      category = category,
      countryCodeOverride = countryCodeOverride,
      lowBandwidthMode = lowBandwidthMode,
    )

    var lastError = "Unable to connect to worldwide radio directory."
    for (idx in orderedMirrorIndices()) {
      val base = API_MIRRORS[idx]
      var conn: HttpURLConnection? = null
      try {
        val url = URL("$base$path")
        conn = (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 3500
          readTimeout = 4500
          setRequestProperty("User-Agent", USER_AGENT)
          setRequestProperty("Accept", "application/json")
        }
        val status = conn.responseCode
        if (status !in 200..299) {
          lastError = "Directory mirror returned HTTP $status."
          continue
        }
        val rawJson = conn.inputStream.bufferedReader().use { it.readText() }
        val parsed = parseStationsJson(rawJson, lowBandwidthMode)
        preferredMirrorIndex = idx
        if (cacheContext != null && !cacheKey.isNullOrBlank() && parsed.isNotEmpty()) {
          saveCachedStations(cacheContext, cacheKey, rawJson, parsed)
        }
        return@withContext RadioDirectoryResult.Success(parsed, base)
      } catch (e: Exception) {
        lastError = e.localizedMessage ?: "Network timeout reaching radio directory."
      } finally {
        conn?.disconnect()
      }
    }
    RadioDirectoryResult.Error(lastError)
  }

  suspend fun registerStationClick(stationUuid: String) = withContext(Dispatchers.IO) {
    if (stationUuid.isBlank()) return@withContext
    for (idx in orderedMirrorIndices().take(2)) {
      val base = API_MIRRORS[idx]
      var conn: HttpURLConnection? = null
      try {
        val url = URL("$base/json/url/${URLEncoder.encode(stationUuid, "UTF-8")}")
        conn = (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 2500
          readTimeout = 2500
          setRequestProperty("User-Agent", USER_AGENT)
        }
        if (conn.responseCode in 200..299) return@withContext
      } catch (_: Throwable) {
      } finally {
        conn?.disconnect()
      }
    }
  }

  internal fun buildQueryPath(
    query: String,
    category: RadioCategory,
    countryCodeOverride: String?,
    lowBandwidthMode: Boolean,
  ): String {
    val trimmed = query.trim()
    val effectiveCountry = countryCodeOverride?.takeIf { it.isNotBlank() } ?: category.countryCode
    val effectiveTag = category.tagQuery

    val useSearchEndpoint = trimmed.isNotEmpty() ||
      effectiveCountry != null ||
      effectiveTag != null ||
      lowBandwidthMode

    if (!useSearchEndpoint) {
      return "/json/stations/topclick/50"
    }

    val params = mutableListOf(
      "hidebroken=true",
      "order=clickcount",
      "reverse=true",
      "limit=50",
    )
    if (trimmed.isNotEmpty()) {
      params.add("name=${URLEncoder.encode(trimmed, "UTF-8")}")
    }
    if (effectiveCountry != null) {
      params.add("countrycode=${URLEncoder.encode(effectiveCountry, "UTF-8")}")
    }
    if (effectiveTag != null) {
      params.add("tag=${URLEncoder.encode(effectiveTag, "UTF-8")}")
    }
    if (lowBandwidthMode) {
      params.add("bitrateMax=96")
    }
    return "/json/stations/search?${params.joinToString("&")}"
  }

  internal fun parseStationsJson(rawJson: String, lowBandwidthMode: Boolean = false): List<RadioStation> {
    val array = JSONArray(rawJson)
    val result = mutableListOf<RadioStation>()
    val seenUrls = HashSet<String>()

    for (i in 0 until array.length()) {
      val obj = array.optJSONObject(i) ?: continue
      val resolved = obj.optString("url_resolved", "").trim()
      val fallback = obj.optString("url", "").trim()
      val streamUrl = resolved.ifEmpty { fallback }
      if (!SecureCredentialStore.isValidStreamUrl(streamUrl)) continue
      if (!seenUrls.add(streamUrl)) continue

      val uuid = obj.optString("stationuuid", "").trim().ifEmpty { streamUrl.hashCode().toString() }
      val name = obj.optString("name", "").trim().ifEmpty { "Live Radio Station" }
      val country = obj.optString("country", "").trim()
      val countryCode = obj.optString("countrycode", "").trim()
      val language = obj.optString("language", "").trim()
      val tags = obj.optString("tags", "").trim()
      val homepage = obj.optString("homepage", "").trim()
      val favicon = obj.optString("favicon", "").trim()
      val codec = obj.optString("codec", "MP3").trim().ifEmpty { "MP3" }
      val bitrate = obj.optInt("bitrate", 128).coerceAtLeast(0)
      val votes = obj.optInt("votes", 0)
      val clicks = obj.optInt("clickcount", 0)

      result.add(
        RadioStation(
          stationUuid = uuid,
          name = name,
          country = country,
          countryCode = countryCode,
          language = language,
          tags = tags,
          streamUrl = streamUrl,
          homepage = homepage,
          faviconUrl = favicon,
          codec = codec,
          bitrateKbps = if (bitrate == 0) 128 else bitrate,
          votes = votes,
          clickCount = clicks,
        ),
      )
    }

    return if (lowBandwidthMode) {
      result.sortedWith(compareBy<RadioStation> { it.bitrateKbps }.thenByDescending { it.clickCount })
    } else {
      result
    }
  }
}
