package com.example.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity

/**
 * Holds the active MediaSession player reference and manages WaveDeckMediaService lifecycle
 * so lock-screen controls, Bluetooth AVRCP car buttons, and background radio keep working
 * while sharing the exact same 250 ms low-latency ExoPlayer instance.
 */
object WaveDeckMediaSessionHolder {
  @Volatile
  var activePlayer: Player? = null

  fun syncPlaybackService(context: Context, isPlaying: Boolean) {
    val player = activePlayer ?: return
    if (!isPlaying && player.playbackState == Player.STATE_IDLE) return
    val intent = Intent(context.applicationContext, WaveDeckMediaService::class.java)
    try {
      if (isPlaying) {
        context.applicationContext.startService(intent)
      }
    } catch (_: Throwable) {
      // Ignore background start restriction if triggered while app is backgrounded
    }
  }
}

@OptIn(UnstableApi::class)
class WaveDeckMediaService : MediaSessionService() {

  private var mediaSession: MediaSession? = null

  override fun onCreate() {
    super.onCreate()
    ensureSession()
  }

  private fun ensureSession(): MediaSession? {
    val existing = mediaSession
    val player = WaveDeckMediaSessionHolder.activePlayer ?: return existing
    if (existing != null && existing.player === player) {
      return existing
    }
    existing?.release()

    val launchIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      this,
      0,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val created = MediaSession.Builder(this, player)
      .setSessionActivity(pendingIntent)
      .build()
    mediaSession = created
    return created
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return ensureSession()
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    mediaSession?.release()
    mediaSession = null
    super.onDestroy()
  }
}
