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

  /**
   * Public feed written by the GitHub "Release" workflow on every push to main.
   * GitHub redirects /releases/latest/download/ to the newest release's asset.
   */
  const val DEFAULT_FEED_URL =
    "https://github.com/ssalu1515-alt/wavedeck-releases/releases/latest/download/update.json"

  private const val PLAY_STORE_PACKAGE = "com.android.vending"

  /** Parses an update.json body: {"versionCode", "versionName", "notes", "downloadUrl"}. */
  fun parseFeed(
    body: String,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckResult {
    return try {
      val json = JSONObject(body)
      val remoteCode = json.optInt("versionCode", -1)
      val remoteName = json.optString("versionName", "").trim()
      val notes = json.optString("notes", "").trim().ifBlank { "Bug fixes and improvements." }
      val downloadUrl = json.optString("downloadUrl", "").trim()
      when {
        remoteCode <= 0 || remoteName.isEmpty() ->
          UpdateCheckResult.Error("Invalid JSON: requires versionCode and versionName.")
        // An http:// download could be swapped on the network for a different APK.
        downloadUrl.isNotEmpty() && !downloadUrl.startsWith("https://", ignoreCase = true) ->
          UpdateCheckResult.Error("Update download link must use https://.")
        remoteCode > currentVersionCode ->
          UpdateCheckResult.UpdateAvailable(
            versionName = remoteName,
            versionCode = remoteCode,
            releaseNotes = notes,
            downloadUrl = downloadUrl,
          )
        else -> UpdateCheckResult.UpToDate(currentVersionName)
      }
    } catch (e: Exception) {
      UpdateCheckResult.Error("Invalid update feed: ${e.localizedMessage ?: "unreadable JSON"}")
    }
  }

  /**
   * True when Google Play installed this app. Play policy forbids Play-distributed apps from
   * updating themselves outside Play, so those installs must use [openPlayStore] only.
   */
  fun isInstalledFromPlayStore(context: Context): Boolean {
    return try {
      val pm = context.packageManager
      val installer = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        pm.getInstallSourceInfo(context.packageName).installingPackageName
      } else {
        @Suppress("DEPRECATION")
        pm.getInstallerPackageName(context.packageName)
      }
      installer == PLAY_STORE_PACKAGE
    } catch (_: Exception) {
      false
    }
  }

  suspend fun checkFeedUrl(
    feedUrl: String,
    currentVersionCode: Int,
    currentVersionName: String,
  ): UpdateCheckResult = withContext(Dispatchers.IO) {
    val trimmed = feedUrl.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) {
      return@withContext UpdateCheckResult.Error("Enter a valid https:// update feed JSON URL.")
    }

    var connection: HttpURLConnection? = null
    try {
      val url = URL(trimmed)
      connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        useCaches = false
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
      }
      val code = connection.responseCode
      if (code !in 200..299) {
        return@withContext UpdateCheckResult.Error("Update server returned HTTP $code.")
      }
      val body = connection.inputStream.bufferedReader().use { it.readText() }
      parseFeed(body, currentVersionCode, currentVersionName)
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
    if (!trimmed.startsWith("https://", ignoreCase = true)) {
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
