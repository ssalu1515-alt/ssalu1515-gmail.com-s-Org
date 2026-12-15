package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
  data object Idle : UpdateCheckResult()
  data object Checking : UpdateCheckResult()
  data class UpToDate(val currentVersion: String) : UpdateCheckResult()
  data class UpdateAvailable(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val downloadUrl: String,
  ) : UpdateCheckResult()

  data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateChecker {

  suspend fun checkFeedUrl(
    feedUrl: String,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckResult = withContext(Dispatchers.IO) {
    val trimmed = feedUrl.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
      !trimmed.startsWith("http://", ignoreCase = true)
    ) {
      return@withContext UpdateCheckResult.Error("Enter a valid https:// update feed JSON URL.")
    }

    var connection: HttpURLConnection? = null
    try {
      val url = URL(trimmed)
      connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/json")
      }
      val code = connection.responseCode
      if (code !in 200..299) {
        return@withContext UpdateCheckResult.Error("Update server returned HTTP $code.")
      }
      val body = connection.inputStream.bufferedReader().use { it.readText() }
      val json = JSONObject(body)
      val remoteCode = json.optInt("versionCode", -1)
      val remoteName = json.optString("versionName", "").trim()
      val notes = json.optString("notes", "Bug fixes and improvements.").trim()
      val downloadUrl = json.optString("downloadUrl", "").trim()

      if (remoteCode <= 0 || remoteName.isEmpty()) {
        return@withContext UpdateCheckResult.Error("Invalid JSON: requires versionCode and versionName.")
      }

      if (remoteCode > currentVersionCode) {
        UpdateCheckResult.UpdateAvailable(
          versionName = remoteName,
          versionCode = remoteCode,
          releaseNotes = notes,
          downloadUrl = downloadUrl,
        )
      } else {
        UpdateCheckResult.UpToDate(currentVersionName)
      }
    } catch (e: Exception) {
      UpdateCheckResult.Error(e.localizedMessage ?: "Unable to reach update server.")
    } finally {
      connection?.disconnect()
    }
  }

  fun openPlayStore(context: Context) {
    val pkg = context.packageName
    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      context.startActivity(marketIntent)
    } catch (_: ActivityNotFoundException) {
      openUrlInBrowser(context, "https://play.google.com/store/apps/details?id=$pkg")
    }
  }

  fun openUrlInBrowser(context: Context, rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true) &&
      !trimmed.startsWith("http://", ignoreCase = true)
    ) {
      return false
    }
    return try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
  }
}
