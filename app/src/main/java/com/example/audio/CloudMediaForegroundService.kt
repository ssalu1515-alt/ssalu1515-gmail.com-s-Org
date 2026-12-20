package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground service that keeps cloud web audio and video streams (YouTube, Spotify,
 * SoundCloud, Apple Music, and user-added cloud apps) running smoothly in the background
 * across app switches and screen-off states.
 */
class CloudMediaForegroundService : Service() {
  override fun attachBaseContext(newBase: android.content.Context) {
    super.attachBaseContext(com.example.ui.localization.AppLocale.wrap(newBase))
  }


  companion object {
    const val CHANNEL_ID = "wavedeck_cloud_playback"
    const val NOTIFICATION_ID = 4401

    const val ACTION_START_OR_UPDATE = "com.example.action.CLOUD_START_OR_UPDATE"
    const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.CLOUD_TOGGLE_PLAY_PAUSE"
    const val ACTION_STOP = "com.example.action.CLOUD_STOP"
    const val EXTRA_OPEN_CLOUD_HUB = "extra_open_cloud_hub"

    fun startOrUpdate(context: Context) {
      val appCtx = context.applicationContext
      val intent = Intent(appCtx, CloudMediaForegroundService::class.java).apply {
        action = ACTION_START_OR_UPDATE
      }
      try {
        ContextCompat.startForegroundService(appCtx, intent)
      } catch (_: Throwable) {
        // Ignore if blocked by OS background start constraints
      }
    }

    fun stop(context: Context) {
      val appCtx = context.applicationContext
      try {
        appCtx.stopService(Intent(appCtx, CloudMediaForegroundService::class.java))
      } catch (_: Throwable) {
        // Ignore
      }
    }
  }

  private var wakeLock: PowerManager.WakeLock? = null
  private var wifiLock: WifiManager.WifiLock? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    acquireLocks()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_TOGGLE_PLAY_PAUSE -> {
        CloudWebPlaybackManager.toggleMediaPlayback()
        updateForegroundNotification()
      }
      ACTION_STOP -> {
        CloudWebPlaybackManager.stopAndCloseSession(applicationContext)
        stopSelf()
        return START_NOT_STICKY
      }
      else -> {
        updateForegroundNotification()
      }
    }
    return START_STICKY
  }

  private fun updateForegroundNotification() {
    val notification = buildNotification()
    val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
    } else {
      0
    }
    try {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    } catch (_: Throwable) {
      // Fallback if FGS type cannot start in restricted state
    }
  }

  private fun buildNotification(): Notification {
    val state = CloudWebPlaybackManager.state.value
    val serviceName = state.activeService?.name ?: com.example.ui.localization.AppLocale.localized(this).getString(R.string.cloud_stream)
    val titleText = state.pageTitle.ifBlank { serviceName }
    val statusText = if (state.isMediaPlaying) {
      com.example.ui.localization.AppLocale.localized(this).getString(R.string.background_audio_video_active, serviceName)
    } else {
      com.example.ui.localization.AppLocale.localized(this).getString(R.string.session_ready_in_background, serviceName)
    }

    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_OPEN_CLOUD_HUB, true)
    }
    val openPendingIntent = PendingIntent.getActivity(
      this,
      100,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val toggleIntent = Intent(this, CloudMediaForegroundService::class.java).apply {
      action = ACTION_TOGGLE_PLAY_PAUSE
    }
    val togglePendingIntent = PendingIntent.getService(
      this,
      101,
      toggleIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val stopIntent = Intent(this, CloudMediaForegroundService::class.java).apply {
      action = ACTION_STOP
    }
    val stopPendingIntent = PendingIntent.getService(
      this,
      102,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val playPauseLabel = if (state.isMediaPlaying) com.example.ui.localization.AppLocale.localized(this).getString(R.string.pause) else com.example.ui.localization.AppLocale.localized(this).getString(R.string.play)
    val playPauseIcon = if (state.isMediaPlaying) {
      android.R.drawable.ic_media_pause
    } else {
      android.R.drawable.ic_media_play
    }

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(titleText)
      .setContentText(statusText)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setContentIntent(openPendingIntent)
      .addAction(playPauseIcon, playPauseLabel, togglePendingIntent)
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.example.ui.localization.AppLocale.localized(this).getString(R.string.stop), stopPendingIntent)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val existing = manager.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          com.example.ui.localization.AppLocale.localized(this).getString(R.string.cloud_streaming_background_playback),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = com.example.ui.localization.AppLocale.localized(this@CloudMediaForegroundService).getString(R.string.keeps_youtube_spotify_soundcloud_apple_music)
          setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
      }
    }
  }

  private fun acquireLocks() {
    try {
      val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
      wakeLock = powerManager?.newWakeLock(
        PowerManager.PARTIAL_WAKE_LOCK,
        "WaveDeck::CloudMediaWakeLock",
      )?.apply {
        setReferenceCounted(false)
        acquire(6 * 60 * 60 * 1000L) // Up to 6 hours safe timeout
      }
    } catch (_: Throwable) {
      // Ignore if wake lock unavailable
    }

    try {
      val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
      val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        WifiManager.WIFI_MODE_FULL_LOW_LATENCY
      } else {
        @Suppress("DEPRECATION")
        WifiManager.WIFI_MODE_FULL_HIGH_PERF
      }
      wifiLock = wifiManager?.createWifiLock(lockMode, "WaveDeck::CloudMediaWifiLock")?.apply {
        setReferenceCounted(false)
        acquire()
      }
    } catch (_: Throwable) {
      // Ignore if wifi lock unavailable
    }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (!CloudWebPlaybackManager.state.value.backgroundPlayEnabled) {
      CloudWebPlaybackManager.stopAndCloseSession(applicationContext)
      stopSelf()
    }
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    try {
      if (wakeLock?.isHeld == true) wakeLock?.release()
    } catch (_: Throwable) {
    }
    try {
      if (wifiLock?.isHeld == true) wifiLock?.release()
    } catch (_: Throwable) {
    }
    wakeLock = null
    wifiLock = null
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}
