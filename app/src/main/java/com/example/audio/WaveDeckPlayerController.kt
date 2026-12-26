package com.example.audio

import com.example.R
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.example.model.MediaTrackItem
import androidx.media3.datasource.RawResourceDataSource
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackProgress(
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
)

data class PlaybackSnapshot(
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val isReconnecting: Boolean = false,
  val reconnectAttempt: Int = 0,
  val audioSessionId: Int = 0,
  val hasVideoSurface: Boolean = false,
  val liveMetadataTitle: String? = null,
  val errorMessage: String? = null,
)

class WaveDeckPlayerController(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onAudioSessionReady: (Int) -> Unit,
  private val onTrackCompleted: () -> Unit = {},
  private val onStreamUnreachable: (MediaTrackItem) -> Boolean = { false },
  private val createAudioProcessor: () -> WaveDeckAudioProcessor,
) {

  private var player: ExoPlayer? = null
  private var lowLatencyEnabled: Boolean = true
  private var repeatOneEnabled: Boolean = false
  private var currentSpeed: Float = 1.0f
  private var cleanHeadroomEnabled: Boolean = true
  private var progressJob: Job? = null
  private var reconnectJob: Job? = null
  private var currentTrack: MediaTrackItem? = null
  private var autoRetryCount: Int = 0

  private val _snapshot = MutableStateFlow(PlaybackSnapshot())
  val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

  private val _progress = MutableStateFlow(PlaybackProgress())
  val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

  fun getOrCreatePlayer(lowLatency: Boolean): ExoPlayer {
    if (player != null && lowLatencyEnabled == lowLatency) {
      return player!!
    }
    val wasPlaying = player?.isPlaying == true
    val currentMedia = player?.currentMediaItem
    val currentPos = player?.currentPosition ?: 0L

    releasePlayerOnly()
    lowLatencyEnabled = lowLatency

    val created = buildExoPlayer(lowLatency)
    player = created
    WaveDeckMediaSessionHolder.activePlayer = created

    if (currentMedia != null) {
      created.setMediaItem(currentMedia)
      if (currentPos > 0L && currentMedia.localConfiguration?.uri?.scheme != "http" &&
        currentMedia.localConfiguration?.uri?.scheme != "https"
      ) {
        created.seekTo(currentPos)
      }
      created.playWhenReady = wasPlaying
      created.prepare()
    }
    return created
  }

  @OptIn(UnstableApi::class)
  private fun buildExoPlayer(lowLatency: Boolean): ExoPlayer {
    val loadControl = if (lowLatency) {
      DefaultLoadControl.Builder()
        .setBufferDurationsMs(
          /* minBufferMs = */ 1500,
          /* maxBufferMs = */ 4500,
          /* bufferForPlaybackMs = */ 250,
          /* bufferForPlaybackAfterRebufferMs = */ 500,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()
    } else {
      DefaultLoadControl.Builder().build()
    }

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

    val audioProcessor = createAudioProcessor()
    val renderersFactory = object : DefaultRenderersFactory(context) {
      override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
      ): AudioSink = DefaultAudioSink.Builder(context)
        // 16-bit output keeps every stream going through the equalizer and 8D processor.
        .setEnableFloatOutput(false)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .setAudioProcessors(arrayOf(audioProcessor))
        .build()
    }

    return ExoPlayer.Builder(context, renderersFactory)
      .setLoadControl(loadControl)
      .build()
      .apply {
        setAudioAttributes(audioAttributes, true)
        setHandleAudioBecomingNoisy(true)
        setWakeMode(C.WAKE_MODE_NETWORK)
        repeatMode = if (repeatOneEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        setPlaybackSpeed(currentSpeed)
        volume = if (cleanHeadroomEnabled) 0.82f else 1.0f
        addListener(playerListener)
        val sessionId = audioSessionId
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
          _snapshot.update { it.copy(audioSessionId = sessionId) }
          onAudioSessionReady(sessionId)
        }
      }
  }

  private val playerListener = object : Player.Listener {
    @OptIn(UnstableApi::class)
    override fun onAudioSessionIdChanged(audioSessionId: Int) {
      if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
        _snapshot.update { it.copy(audioSessionId = audioSessionId) }
        onAudioSessionReady(audioSessionId)
      }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      if (isPlaying) {
        autoRetryCount = 0
        reconnectJob?.cancel()
        WaveDeckMediaSessionHolder.syncPlaybackService(context, true)
      }
      _snapshot.update {
        it.copy(
          isPlaying = isPlaying,
          isReconnecting = if (isPlaying) false else it.isReconnecting,
          reconnectAttempt = if (isPlaying) 0 else it.reconnectAttempt,
          errorMessage = if (isPlaying) null else it.errorMessage,
        )
      }
      if (isPlaying) startProgressLoop() else stopProgressLoop()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      val activePlayer = player ?: return
      _progress.value = PlaybackProgress(
        currentPositionMs = activePlayer.currentPosition.coerceAtLeast(0L),
        durationMs = activePlayer.duration.coerceAtLeast(0L),
      )
      _snapshot.update {
        it.copy(
          isBuffering = playbackState == Player.STATE_BUFFERING,
        )
      }
      if (playbackState == Player.STATE_ENDED && !repeatOneEnabled) {
        onTrackCompleted()
      }
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
      val rawTitle = mediaMetadata.title?.toString()?.trim()
      val rawArtist = mediaMetadata.artist?.toString()?.trim()
      val combined = listOfNotNull(
        rawArtist?.takeIf { it.isNotEmpty() },
        rawTitle?.takeIf { it.isNotEmpty() },
      ).joinToString(" — ").ifEmpty { null }
      if (combined != null) {
        _snapshot.update { it.copy(liveMetadataTitle = combined) }
      }
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
      _snapshot.update {
        it.copy(hasVideoSurface = videoSize.width > 0 && videoSize.height > 0)
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      val track = currentTrack
      val isNetworkStream = track != null &&
        (track.uriString.startsWith("http://", ignoreCase = true) ||
          track.uriString.startsWith("https://", ignoreCase = true))

      if (isNetworkStream && autoRetryCount < 1) {
        autoRetryCount += 1
        val attempt = autoRetryCount
        _snapshot.update {
          it.copy(
            isPlaying = false,
            isBuffering = true,
            isReconnecting = true,
            reconnectAttempt = attempt,
            errorMessage = com.example.ui.localization.AppLocale.localized(context).getString(R.string.reconnecting_stream),
          )
        }
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
          delay(600L)
          val exo = player ?: return@launch
          exo.playWhenReady = true
          exo.prepare()
        }
      } else {
        if (isNetworkStream && track != null && onStreamUnreachable(track)) {
          return
        }
        _snapshot.update {
          it.copy(
            isPlaying = false,
            isBuffering = false,
            isReconnecting = false,
            errorMessage = error.localizedMessage ?: com.example.ui.localization.AppLocale.localized(context).getString(R.string.unable_to_play_this_media_source),
          )
        }
      }
    }
  }

  @OptIn(UnstableApi::class)
  fun loadAndPlay(track: MediaTrackItem, lowLatency: Boolean, autoPlay: Boolean = true) {
    reconnectJob?.cancel()
    autoRetryCount = 0
    currentTrack = track

    val exo = getOrCreatePlayer(lowLatency)
    val uri = if (track.isBuiltInTone) {
      val resId = track.uriString.substringAfterLast('/').toIntOrNull() ?: 0
      if (resId > 0) {
        RawResourceDataSource.buildRawResourceUri(resId)
      } else {
        Uri.parse(track.uriString)
      }
    } else {
      val parsed = Uri.parse(track.uriString)
      if (parsed.scheme == "content") {
        try {
          context.contentResolver.takePersistableUriPermission(
            parsed,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Throwable) {}
      }
      parsed
    }
    val metadata = MediaMetadata.Builder()
      .setTitle(track.title)
      .setArtist(track.artist)
      .setAlbumTitle(track.album)
      .build()
    val mediaItem = MediaItem.Builder()
      .setUri(uri)
      .setMediaId(track.id)
      .setMediaMetadata(metadata)
      .build()

    _progress.value = PlaybackProgress(
      currentPositionMs = 0L,
      durationMs = _progress.value.durationMs,
    )
    _snapshot.update {
      it.copy(
        hasVideoSurface = track.isVideo,
        errorMessage = null,
        liveMetadataTitle = null,
        isReconnecting = false,
        reconnectAttempt = 0,
      )
    }

    exo.setMediaItem(mediaItem)
    exo.playWhenReady = autoPlay
    exo.prepare()
    if (autoPlay) {
      WaveDeckMediaSessionHolder.syncPlaybackService(context, true)
    }
  }

  fun togglePlayPause() {
    val exo = player ?: return
    if (exo.isPlaying) {
      reconnectJob?.cancel()
      exo.pause()
    } else {
      if (exo.playbackState == Player.STATE_IDLE) {
        exo.prepare()
      } else if (exo.playbackState == Player.STATE_ENDED) {
        exo.seekTo(0L)
      }
      exo.play()
      WaveDeckMediaSessionHolder.syncPlaybackService(context, true)
    }
  }

  fun pause() {
    reconnectJob?.cancel()
    player?.pause()
  }

  fun seekTo(positionMs: Long) {
    val exo = player ?: return
    val target = positionMs.coerceAtLeast(0L)
    exo.seekTo(target)
    _progress.update { it.copy(currentPositionMs = target) }
  }

  fun setRepeatOneMode(repeatOne: Boolean) {
    repeatOneEnabled = repeatOne
    player?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.75f, 1.5f)
    currentSpeed = clamped
    player?.setPlaybackSpeed(clamped)
  }

  fun setCleanHeadroom(enabled: Boolean) {
    cleanHeadroomEnabled = enabled
    player?.volume = if (enabled) 0.82f else 1.0f
  }

  private fun startProgressLoop() {
    progressJob?.cancel()
    progressJob = scope.launch {
      while (true) {
        val exo = player
        if (exo != null) {
          val pos = exo.currentPosition.coerceAtLeast(0L)
          val dur = exo.duration.coerceAtLeast(0L)
          val prev = _progress.value
          if (prev.currentPositionMs != pos || prev.durationMs != dur) {
            _progress.value = PlaybackProgress(currentPositionMs = pos, durationMs = dur)
          }
        }
        delay(250L)
      }
    }
  }

  private fun stopProgressLoop() {
    progressJob?.cancel()
    progressJob = null
  }

  private fun releasePlayerOnly() {
    reconnectJob?.cancel()
    stopProgressLoop()
    player?.removeListener(playerListener)
    if (WaveDeckMediaSessionHolder.activePlayer === player) {
      WaveDeckMediaSessionHolder.activePlayer = null
    }
    player?.release()
    player = null
  }

  fun release() {
    releasePlayerOnly()
  }
}
