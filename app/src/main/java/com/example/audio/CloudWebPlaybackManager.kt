package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CloudServiceDescriptor(
  val id: String,
  val name: String,
  val category: String,
  val description: String,
  val webUrl: String,
  val searchUrl: String,
  val badgeColorHex: Long,
  val defaultDesktopMode: Boolean = false,
  val isCustom: Boolean = false,
)

data class CloudWebSessionState(
  val activeService: CloudServiceDescriptor? = null,
  val currentUrl: String = "",
  val pageTitle: String = "",
  val pageProgress: Float = 1.0f,
  val isDesktopMode: Boolean = false,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isMediaPlaying: Boolean = false,
  val isPlayerExpanded: Boolean = true,
  val backgroundPlayEnabled: Boolean = true,
  val customFullscreenView: View? = null,
  /** Bumped whenever the WebView is recreated (e.g. after a renderer crash) so hosts re-attach it. */
  val webViewGeneration: Int = 0,
)

/** Tells links that only hand over to another app from pages WaveDeck can show itself. */
object CloudLinks {
  /** App stores and "Open app" link services: in the web player they end in a store or error page. */
  private val appHandOverHosts = listOf(
    "play.google.com", "apps.apple.com", "itunes.apple.com", "app.link", "onelink.me", "app.goo.gl", "adj.st",
  )

  fun leavesWaveDeck(scheme: String?, host: String?): Boolean {
    // App deep links: intent://, vnd.youtube://, spotify://, market://
    if (scheme?.lowercase() !in setOf("http", "https")) return true
    val name = host?.lowercase() ?: return false
    return appHandOverHosts.any { name == it || name.endsWith(".$it") }
  }
}

/**
 * Custom WebView that keeps Chromium's window visibility active when background playback
 * is enabled so HTML5 audio/video streams keep running when switching tabs, pressing Home,
 * or turning off the screen.
 */
class BackgroundCapableWebView(context: Context) : WebView(context) {
  @Volatile
  var allowBackgroundPlayback: Boolean = true

  var onVerticalScrollDirection: ((isScrollingDown: Boolean) -> Unit)? = null

  private var lastTouchX = 0f
  private var lastTouchY = 0f
  private var accumulatedTouchDy = 0f
  private val scrollTriggerPx = maxOf(
    ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
    resources.displayMetrics.density * 18f,
  )

  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    when (ev.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        lastTouchX = ev.x
        lastTouchY = ev.y
        accumulatedTouchDy = 0f
      }
      MotionEvent.ACTION_MOVE -> {
        val dx = ev.x - lastTouchX
        val dy = ev.y - lastTouchY
        lastTouchX = ev.x
        lastTouchY = ev.y
        if (kotlin.math.abs(dy) > kotlin.math.abs(dx)) {
          if ((dy < 0f && accumulatedTouchDy > 0f) || (dy > 0f && accumulatedTouchDy < 0f)) {
            accumulatedTouchDy = 0f
          }
          accumulatedTouchDy += dy
          if (accumulatedTouchDy <= -scrollTriggerPx) {
            onVerticalScrollDirection?.invoke(true)
            accumulatedTouchDy = 0f
          } else if (accumulatedTouchDy >= scrollTriggerPx) {
            onVerticalScrollDirection?.invoke(false)
            accumulatedTouchDy = 0f
          }
        }
      }
      MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
        accumulatedTouchDy = 0f
      }
    }
    return super.dispatchTouchEvent(ev)
  }

  override fun onWindowVisibilityChanged(visibility: Int) {
    if (allowBackgroundPlayback && visibility != View.VISIBLE) {
      super.onWindowVisibilityChanged(View.VISIBLE)
    } else {
      super.onWindowVisibilityChanged(visibility)
    }
  }
}

object CloudWebPlaybackManager {

  private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
  private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

  private val mainHandler = Handler(Looper.getMainLooper())

  private val _state = MutableStateFlow(CloudWebSessionState())
  val state: StateFlow<CloudWebSessionState> = _state.asStateFlow()

  private var webView: BackgroundCapableWebView? = null
  private var appContext: Context? = null
  private var customViewCallback: WebChromeClient.CustomViewCallback? = null
  private var userRequestedPause: Boolean = false
  private var lastForegroundKey: String? = null
  private var lastRendererRecoveryAtMs: Long = 0L

  var onCloudMediaStarted: (() -> Unit)? = null

  @Volatile
  private var soundJson: String = CloudSound().toJson()

  /** The page script picks this up within a moment (see assets/cloud_eq.js). */
  fun setSound(sound: CloudSound) {
    soundJson = sound.toJson()
  }

  private var equalizerScript: String? = null

  private fun equalizerScript(context: Context): String = equalizerScript
    ?: context.assets.open("cloud_eq.js").bufferedReader().use { it.readText() }
      .also { equalizerScript = it }

  private val backgroundGuardScript = """
    (function() {
      try {
        Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
        Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
        Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
        Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
        document.hasFocus = function() { return true; };
      } catch (e) {}

      if (!window.__wavedeckBgInstalled) {
        window.__wavedeckBgInstalled = true;
        var blockEvent = function(e) {
          e.stopImmediatePropagation();
        };
        document.addEventListener('visibilitychange', blockEvent, true);
        document.addEventListener('webkitvisibilitychange', blockEvent, true);
        document.addEventListener('freeze', blockEvent, true);
        window.addEventListener('pagehide', blockEvent, true);
        window.addEventListener('blur', blockEvent, true);

        var allMedia = function() {
          var media = Array.from(document.querySelectorAll('video, audio'));
          try { return media.concat(window.__wavedeckEq.offPageMedia()); } catch (e) { return media; }
        };
        var pausedByUs = [];

        window.__wavedeckIsMediaPlaying = function() {
          var media = allMedia();
          for (var i = 0; i < media.length; i++) {
            if (!media[i].paused && !media[i].ended) return true;
          }
          return false;
        };

        window.__wavedeckToggleMedia = function() {
          var media = allMedia();
          if (media.length === 0) return 'none';
          var anyPlaying = window.__wavedeckIsMediaPlaying();
          if (anyPlaying) {
            pausedByUs = media.filter(function(m) { return !m.paused && !m.ended; });
          } else {
            // Continue what was paused, not every song or clip the page has loaded.
            var again = pausedByUs.filter(function(m) { return m.paused && media.indexOf(m) >= 0; });
            if (again.length) media = again;
          }
          for (var i = 0; i < media.length; i++) {
            try {
              if (anyPlaying) { media[i].pause(); } else { media[i].play().catch(function() {}); }
            } catch (e) {}
          }
          return anyPlaying ? 'paused' : 'playing';
        };

        window.__wavedeckPauseMedia = function() {
          var media = allMedia();
          for (var i = 0; i < media.length; i++) {
            try { media[i].pause(); } catch (e) {}
          }
        };

        window.__wavedeckResumeMedia = function() {
          var media = document.querySelectorAll('video, audio');
          for (var i = 0; i < media.length; i++) {
            try {
              if (media[i].paused && !media[i].ended && media[i].readyState > 0) {
                media[i].play();
              }
            } catch (e) {}
          }
        };

        var notifyAndroid = function(playing) {
          try {
            if (window.WaveDeckBridge) {
              window.WaveDeckBridge.onMediaStateChanged(!!playing);
            }
          } catch (e) {}
        };
        window.__wavedeckMediaChanged = function(playing) {
          if (playing) { notifyAndroid(true); return; }
          setTimeout(function() { notifyAndroid(window.__wavedeckIsMediaPlaying()); }, 150);
        };
        document.addEventListener('play', function() { notifyAndroid(true); }, true);
        document.addEventListener('playing', function() { notifyAndroid(true); }, true);
        document.addEventListener('pause', function() {
          setTimeout(function() { notifyAndroid(window.__wavedeckIsMediaPlaying()); }, 150);
        }, true);
        document.addEventListener('ended', function() {
          setTimeout(function() { notifyAndroid(window.__wavedeckIsMediaPlaying()); }, 150);
        }, true);
      }
    })();
  """.trimIndent()

  private class JsBridge {
    @JavascriptInterface
    fun soundConfig(): String = soundJson

    @JavascriptInterface
    fun onMediaStateChanged(playing: Boolean) {
      mainHandler.post {
        val ctx = appContext
        val previous = _state.value.isMediaPlaying
        _state.update { it.copy(isMediaPlaying = playing) }
        if (playing) {
          userRequestedPause = false
          if (!previous) {
            onCloudMediaStarted?.invoke()
          }
        }
        ctx?.let { syncForegroundService(it) }
      }
    }
  }

  fun setBackgroundPlayEnabled(context: Context, enabled: Boolean) {
    appContext = context.applicationContext
    webView?.allowBackgroundPlayback = enabled
    _state.update { it.copy(backgroundPlayEnabled = enabled) }
    if (!enabled) {
      lastForegroundKey = null
      CloudMediaForegroundService.stop(context)
    } else {
      syncForegroundService(context)
    }
  }

  fun launchService(
    context: Context,
    service: CloudServiceDescriptor,
    initialUrl: String = service.webUrl,
  ) {
    val ctx = context.applicationContext
    appContext = ctx
    userRequestedPause = false

    val prevService = _state.value.activeService
    val wv = getOrCreateWebView(ctx)
    wv.allowBackgroundPlayback = _state.value.backgroundPlayEnabled
    wv.settings.userAgentString = MOBILE_USER_AGENT

    // Tapping Video Lite again while one of its sites is open goes back to its start page.
    val backToStart = service.id == VideoLiteStore.SERVICE_ID && _state.value.isPlayerExpanded &&
      !VideoLiteStore.isPage(_state.value.currentUrl)
    val shouldLoadUrl = prevService?.id != service.id || backToStart ||
      (initialUrl != _state.value.currentUrl && initialUrl != service.webUrl)

    _state.update {
      it.copy(
        activeService = service,
        currentUrl = if (shouldLoadUrl) initialUrl else it.currentUrl.ifBlank { initialUrl },
        isDesktopMode = false,
        pageProgress = if (shouldLoadUrl) 0.1f else 1.0f,
        isPlayerExpanded = true,
      )
    }

    if (shouldLoadUrl) {
      wv.loadUrl(initialUrl)
    }

    syncForegroundService(ctx)
  }

  private fun showVideoLiteData(view: WebView?) {
    val ctx = appContext ?: return
    view?.evaluateJavascript("waveDeckData(${VideoLiteStore.load(ctx).toJson()})", null)
  }

  fun setPlayerExpanded(expanded: Boolean) {
    _state.update { it.copy(isPlayerExpanded = expanded) }
  }

  fun getOrCreateWebView(context: Context): BackgroundCapableWebView {
    val ctx = context.applicationContext
    appContext = ctx
    webView?.let { return it }

    val created = BackgroundCapableWebView(ctx).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      allowBackgroundPlayback = _state.value.backgroundPlayEnabled

      @SuppressLint("SetJavaScriptEnabled")
      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        mediaPlaybackRequiresUserGesture = false
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        userAgentString = if (_state.value.isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        allowFileAccess = false
        allowContentAccess = false
      }

      val cookieManager = CookieManager.getInstance()
      cookieManager.setAcceptCookie(true)
      cookieManager.setAcceptThirdPartyCookies(this, true)

      addJavascriptInterface(JsBridge(), "WaveDeckBridge")

      // Before any page script runs, and in embedded players (frames) too. Old WebViews that lack
      // this get the script when the page has started, in the main frame only.
      val eqScript = equalizerScript(ctx)
      val eqAtDocumentStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
      if (eqAtDocumentStart) {
        WebViewCompat.addDocumentStartJavaScript(this, eqScript, setOf("*"))
      }

      webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
          view: WebView?,
          request: WebResourceRequest?,
        ): Boolean {
          val url = request?.url ?: return false
          // Bookmark and history buttons: only WaveDeck's own Video Lite page may use them.
          if (request.isForMainFrame && VideoLiteStore.isPage(view?.url) && VideoLiteStore.runCommand(ctx, url)) {
            showVideoLiteData(view)
            return true
          }
          return CloudLinks.leavesWaveDeck(url.scheme, url.host)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
          super.onPageStarted(view, url, favicon)
          view?.evaluateJavascript(backgroundGuardScript, null)
          if (!eqAtDocumentStart) view?.evaluateJavascript(eqScript, null)
          _state.update {
            it.copy(
              currentUrl = url ?: it.currentUrl,
              canGoBack = view?.canGoBack() == true,
              canGoForward = view?.canGoForward() == true,
              // The old page's media ended with it; the new page reports its own.
              isMediaPlaying = false,
            )
          }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          if (VideoLiteStore.isPage(url)) showVideoLiteData(view)
          view?.evaluateJavascript(backgroundGuardScript, null)
          if (!eqAtDocumentStart) view?.evaluateJavascript(eqScript, null)
          _state.update {
            it.copy(
              pageProgress = 1.0f,
              currentUrl = url ?: it.currentUrl,
              pageTitle = view?.title.orEmpty(),
              canGoBack = view?.canGoBack() == true,
              canGoForward = view?.canGoForward() == true,
            )
          }
          CookieManager.getInstance().flush()
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
          // A heavy page crashed or was killed for memory. Returning true keeps WaveDeck alive
          // instead of letting the whole app die with the WebView renderer.
          handleRendererGone(view)
          return true
        }
      }

      webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          // Only publish coarse steps: every state change recomposes the whole app shell.
          val next = newProgress / 100f
          val current = _state.value.pageProgress
          if (newProgress >= 100 || next < current || next - current >= 0.1f) {
            _state.update { it.copy(pageProgress = next) }
          }
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
          super.onReceivedTitle(view, title)
          if (!title.isNullOrBlank()) {
            _state.update { it.copy(pageTitle = title) }
            if (_state.value.activeService?.id == VideoLiteStore.SERVICE_ID) {
              view?.url?.let { VideoLiteStore.recordVisit(ctx, it, title) }
            }
            appContext?.let { syncForegroundService(it) }
          }
        }

        override fun onJsBeforeUnload(
          view: WebView?,
          url: String?,
          message: String?,
          result: JsResult?,
        ): Boolean {
          // Apple Music asks "leave this page?" while it plays. This WebView has no window to ask
          // in, and Android then stays on the page, so the next cloud app never opened.
          result?.confirm()
          return true
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
          if (request == null) return
          // Grant protected media ID (DRM / EME) so Spotify, Apple Music, and YouTube play smoothly in-app
          val protectedResources = request.resources.filter {
            it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
          }.toTypedArray()
          if (protectedResources.isNotEmpty()) {
            request.grant(protectedResources)
          } else {
            request.deny()
          }
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
          super.onShowCustomView(view, callback)
          customViewCallback = callback
          _state.update { it.copy(customFullscreenView = view) }
        }

        override fun onHideCustomView() {
          super.onHideCustomView()
          customViewCallback = null
          _state.update { it.copy(customFullscreenView = null) }
        }
      }
    }

    webView = created
    return created
  }

  fun goBack(): Boolean {
    val wv = webView ?: return false
    return if (wv.canGoBack()) {
      wv.goBack()
      true
    } else {
      false
    }
  }

  fun goForward() {
    val wv = webView ?: return
    if (wv.canGoForward()) {
      wv.goForward()
    }
  }

  fun reload() {
    webView?.reload()
  }

  fun toggleDesktopMode() {
    val nextDesktop = !_state.value.isDesktopMode
    _state.update { it.copy(isDesktopMode = nextDesktop) }
    webView?.let { wv ->
      wv.settings.userAgentString = if (nextDesktop) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
      wv.reload()
    }
  }

  fun toggleMediaPlayback() {
    val wv = webView ?: return
    mainHandler.post {
      wv.evaluateJavascript(backgroundGuardScript, null)
      wv.evaluateJavascript("window.__wavedeckToggleMedia && window.__wavedeckToggleMedia()") { result ->
        val clean = result?.replace("\"", "") ?: ""
        if (clean == "paused") {
          userRequestedPause = true
          _state.update { it.copy(isMediaPlaying = false) }
        } else if (clean == "playing") {
          userRequestedPause = false
          _state.update { it.copy(isMediaPlaying = true) }
        }
        appContext?.let { syncForegroundService(it) }
      }
    }
  }

  fun pauseMediaPlayback(keepUserPauseFalse: Boolean = false) {
    if (!keepUserPauseFalse) {
      userRequestedPause = true
    }
    _state.update { it.copy(isMediaPlaying = false) }
    mainHandler.post {
      webView?.evaluateJavascript("window.__wavedeckPauseMedia && window.__wavedeckPauseMedia()", null)
      appContext?.let { syncForegroundService(it) }
    }
  }

  fun resumeMediaPlayback() {
    userRequestedPause = false
    mainHandler.post {
      webView?.evaluateJavascript(backgroundGuardScript, null)
      webView?.evaluateJavascript("window.__wavedeckResumeMedia && window.__wavedeckResumeMedia()", null)
    }
  }

  fun onHostActivityPaused(context: Context) {
    val current = _state.value
    if (current.activeService == null || !current.backgroundPlayEnabled) return

    // Always re-post when leaving the app so the notification is guaranteed to exist.
    syncForegroundService(context, force = true)
    val wasPlaying = current.isMediaPlaying
    if (wasPlaying && !userRequestedPause) {
      // Re-assert visibility & resume after 300ms in case YouTube/web player tried to pause on background
      mainHandler.postDelayed({
        if (!userRequestedPause && _state.value.backgroundPlayEnabled) {
          webView?.evaluateJavascript(backgroundGuardScript, null)
          webView?.evaluateJavascript("window.__wavedeckResumeMedia && window.__wavedeckResumeMedia()", null)
        }
      }, 300L)
    }
  }

  fun dismissCustomFullscreenView() {
    try {
      customViewCallback?.onCustomViewHidden()
    } catch (_: Throwable) {
    }
    customViewCallback = null
    _state.update { it.copy(customFullscreenView = null) }
  }

  fun stopAndCloseSession(context: Context) {
    val ctx = context.applicationContext
    userRequestedPause = true
    dismissCustomFullscreenView()
    lastForegroundKey = null
    CloudMediaForegroundService.stop(ctx)

    mainHandler.post {
      webView?.let { wv ->
        try {
          wv.evaluateJavascript("window.__wavedeckPauseMedia && window.__wavedeckPauseMedia()", null)
          (wv.parent as? ViewGroup)?.removeView(wv)
          wv.stopLoading()
          wv.loadUrl("about:blank")
          wv.destroy()
        } catch (_: Throwable) {
        }
      }
      webView = null
      _state.update {
        CloudWebSessionState(backgroundPlayEnabled = it.backgroundPlayEnabled)
      }
    }
  }

  /**
   * Starts or refreshes the background-playback notification only when what it shows has
   * changed. Page events fire constantly; re-posting the foreground notification on each one
   * made the UI stutter.
   *
   * Audio focus is deliberately left to the WebView: Chromium requests focus itself when a page
   * plays media. Requesting a second focus from WaveDeck took focus away from the WebView, which
   * paused the stream right after it started.
   */
  private fun syncForegroundService(context: Context, force: Boolean = false) {
    val current = _state.value
    val service = current.activeService
    if (!current.backgroundPlayEnabled || service == null) return
    val key = "${service.id}|${current.pageTitle}|${current.isMediaPlaying}"
    if (!force && key == lastForegroundKey) return
    lastForegroundKey = key
    CloudMediaForegroundService.startOrUpdate(context)
  }

  private fun handleRendererGone(view: WebView?) {
    val ctx = appContext
    val current = _state.value
    val dead = view ?: webView
    try {
      (dead?.parent as? ViewGroup)?.removeView(dead)
      dead?.destroy()
    } catch (_: Throwable) {
    }
    if (dead === webView) webView = null
    customViewCallback = null

    val now = SystemClock.elapsedRealtime()
    val service = current.activeService
    val recentlyRecovered = now - lastRendererRecoveryAtMs < RENDERER_RETRY_WINDOW_MS
    if (ctx == null || service == null || recentlyRecovered) {
      // Crashed again straight after a recovery: close the session instead of looping.
      lastForegroundKey = null
      ctx?.let { CloudMediaForegroundService.stop(it) }
      _state.update { CloudWebSessionState(backgroundPlayEnabled = it.backgroundPlayEnabled) }
      return
    }
    lastRendererRecoveryAtMs = now
    val url = current.currentUrl.ifBlank { service.webUrl }
    val fresh = getOrCreateWebView(ctx)
    fresh.settings.userAgentString = if (current.isDesktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
    _state.update {
      it.copy(
        isMediaPlaying = false,
        customFullscreenView = null,
        pageProgress = 0.1f,
        webViewGeneration = it.webViewGeneration + 1,
      )
    }
    fresh.loadUrl(url)
  }

  private const val RENDERER_RETRY_WINDOW_MS = 30_000L
}
