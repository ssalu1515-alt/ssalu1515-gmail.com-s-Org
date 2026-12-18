package com.example.data

import com.example.model.BroadcastServerType
import com.example.model.PersonalStationLiveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks real Icecast (/status-json.xsl) or AzuraCast (/api/nowplaying/{station})
 * server endpoints for listener counts, live status, and track metadata.
 */
object PersonalBroadcastRepository {

  suspend fun checkLiveStatus(
    serverType: BroadcastServerType,
    statusApiUrl: String,
    apiKey: String = "",
  ): PersonalStationLiveStatus = withContext(Dispatchers.IO) {
    val trimmed = statusApiUrl.trim()
    if (!SecureCredentialStore.isValidStreamUrl(trimmed)) {
      return@withContext PersonalStationLiveStatus(
        isChecking = false,
        isReachable = false,
        isLive = false,
        message = "Enter a valid https:// or http:// AzuraCast / Icecast status JSON URL.",
      )
    }

    if (apiKey.isNotBlank() && !trimmed.startsWith("https://", ignoreCase = true)) {
      return@withContext PersonalStationLiveStatus(
        isChecking = false,
        isReachable = false,
        isLive = false,
        message = "Use an https:// status URL when an API key is set, so the key is not sent unencrypted.",
      )
    }

    var conn: HttpURLConnection? = null
    try {
      val url = URL(trimmed)
      conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 7000
        readTimeout = 7000
        setRequestProperty("Accept", "application/json")
        if (apiKey.isNotBlank()) {
          setRequestProperty("X-API-Key", apiKey.trim())
        }
      }
      val code = conn.responseCode
      if (code !in 200..299) {
        return@withContext PersonalStationLiveStatus(
          isReachable = false,
          isLive = false,
          message = "Broadcast server returned HTTP $code.",
        )
      }
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      parseStatusJson(serverType, body)
    } catch (e: Exception) {
      PersonalStationLiveStatus(
        isReachable = false,
        isLive = false,
        message = e.localizedMessage ?: "Unable to connect to broadcast server.",
      )
    } finally {
      conn?.disconnect()
    }
  }

  internal fun parseStatusJson(
    serverType: BroadcastServerType,
    rawJson: String,
  ): PersonalStationLiveStatus {
    val root = JSONObject(rawJson)
    return when (serverType) {
      BroadcastServerType.AZURACAST -> {
        val listenersObj = root.optJSONObject("listeners")
        val listeners = listenersObj?.optInt("current", 0) ?: root.optInt("listeners", 0)
        val isOnline = root.optBoolean("is_online", true)
        val nowPlaying = root.optJSONObject("now_playing")
        val song = nowPlaying?.optJSONObject("song")
        val trackText = song?.optString("text", "")?.trim().orEmpty()
        val liveObj = root.optJSONObject("live")
        val isLiveDj = liveObj?.optBoolean("is_live", false) ?: false
        PersonalStationLiveStatus(
          isReachable = true,
          isLive = isOnline,
          listeners = listeners,
          currentTrackTitle = trackText.ifEmpty { if (isLiveDj) "Live Broadcast" else "24/7 AutoDJ" },
          message = if (isOnline) "AzuraCast server online · $listeners active listeners" else "AzuraCast station offline",
        )
      }

      BroadcastServerType.ICECAST -> {
        val icestats = root.optJSONObject("icestats") ?: root
        val sourceObj = icestats.optJSONObject("source")
          ?: icestats.optJSONArray("source")?.optJSONObject(0)
        val listeners = sourceObj?.optInt("listeners", 0) ?: 0
        val bitrate = sourceObj?.optInt("bitrate", 0) ?: 0
        val title = sourceObj?.optString("title", "")?.trim().orEmpty()
        val isLive = sourceObj != null
        PersonalStationLiveStatus(
          isReachable = true,
          isLive = isLive,
          listeners = listeners,
          currentTrackTitle = title.ifEmpty { "Icecast Mount Active" },
          detectedBitrateKbps = bitrate,
          message = if (isLive) "Icecast stream online · $listeners listeners" else "Icecast server reachable, no active mount",
        )
      }
    }
  }
}
