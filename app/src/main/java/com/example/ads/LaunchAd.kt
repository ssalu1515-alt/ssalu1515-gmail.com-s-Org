package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.BuildConfig
import com.example.audio.CloudWebPlaybackManager
import com.example.audio.WaveDeckMediaSessionHolder
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One full-screen AdMob "App Open" ad when WaveDeck is opened, and never again until the app is
 * closed and opened again. Nothing is shown during playback or driving: the ad only appears while
 * the app is starting.
 *
 * - Only in the Google Play version. The GitHub version includes the Cloud apps (YouTube and others),
 *   and ads beside them could put the AdMob account at risk.
 * - Skipped on the very first launch, so a new user sees the app before any ad.
 * - Asks for ad consent first where the law requires it (Google's consent form, EEA/UK).
 * - The ad is requested at once when consent is already known, so it appears while the app opens.
 * - If the ad isn't ready within [MAX_WAIT_MS] it's dropped, so a slow network never holds the
 *   user on an ad later. It's also dropped when something is already playing.
 */
object LaunchAd {
  private const val TAG = "WaveDeckAds"
  private const val PREFS = "wavedeck_ads"
  private const val KEY_LAUNCHES = "launch_count"
  private const val MAX_WAIT_MS = 6_000L

  /**
   * The developer's own phones always get Google's test ads, so a live ad is never tapped by
   * accident (AdMob bans accounts for clicks on their own ads). The hashed ID is printed by the
   * Ads SDK in logcat ("Use RequestConfiguration.Builder().setTestDeviceIds(...)").
   */
  private val TEST_DEVICE_IDS = listOf(
    "FEB61EE17BA4D2BB4EBB57AC8CE884F9", // Honor ELI-NX9
  )

  /** Once per process: a language switch or rotation recreates the activity but isn't a new open. */
  private val handledThisProcess = AtomicBoolean(false)
  private val requested = AtomicBoolean(false)

  private val adUnitId: String
    get() = BuildConfig.ADMOB_APP_OPEN_ID

  fun onActivityCreated(activity: Activity, isFreshStart: Boolean) {
    if (!BuildConfig.PLAY_STORE_BUILD || !isFreshStart || isRobolectric()) return
    if (!handledThisProcess.compareAndSet(false, true)) return
    if (adUnitId.isBlank()) return

    val launches = countLaunch(activity)
    try {
      val consent = UserMessagingPlatform.getConsentInformation(activity)
      fun loadIfAllowed() {
        if (launches > 1 && consent.canRequestAds() && requested.compareAndSet(false, true)) loadAndShow(activity)
      }
      consent.requestConsentInfoUpdate(
        activity,
        ConsentRequestParameters.Builder().build(),
        {
          UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> loadIfAllowed() }
        },
        { _ -> loadIfAllowed() },
      )
      // Consent from an earlier launch still counts, so there is no need to wait for the update.
      loadIfAllowed()
    } catch (_: Throwable) {
      // Ads are optional: never let them affect the app.
    }
  }

  private fun loadAndShow(activity: Activity) {
    val app = activity.applicationContext
    val requestedAt = SystemClock.elapsedRealtime()
    try {
      MobileAds.setRequestConfiguration(
        RequestConfiguration.Builder().setTestDeviceIds(TEST_DEVICE_IDS).build()
      )
      MobileAds.initialize(app) {}
      AppOpenAd.load(
        app,
        adUnitId,
        AdRequest.Builder().build(),
        object : AppOpenAd.AppOpenAdLoadCallback() {
          override fun onAdLoaded(ad: AppOpenAd) {
            val tooLate = SystemClock.elapsedRealtime() - requestedAt > MAX_WAIT_MS
            val playing = WaveDeckMediaSessionHolder.activePlayer?.playWhenReady == true ||
              CloudWebPlaybackManager.state.value.isMediaPlaying
            if (tooLate || playing || activity.isFinishing || activity.isDestroyed || !activity.hasWindowFocus()) {
              Log.i(TAG, "Launch ad ready but not shown (tooLate=$tooLate, playing=$playing)")
              return
            }
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
              override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Launch ad could not be shown: ${error.message}")
              }
            }
            ad.show(activity)
          }

          override fun onAdFailedToLoad(error: LoadAdError) {
            // Code 3 (no fill) is normal while the AdMob account or app is still in review.
            Log.w(TAG, "Launch ad not loaded: ${error.code} ${error.message}")
          }
        },
      )
    } catch (_: Throwable) {
      // Ads are optional: never let them affect the app.
    }
  }

  /** True where the law requires a way to change ad consent later (EEA/UK); shows the Settings button. */
  fun privacyOptionsRequired(context: Context): Boolean = try {
    BuildConfig.PLAY_STORE_BUILD && UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
      ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
  } catch (_: Throwable) {
    false
  }

  fun showPrivacyOptions(activity: Activity) {
    try {
      UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> }
    } catch (_: Throwable) {
    }
  }

  private fun countLaunch(context: Context): Int {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val count = prefs.getInt(KEY_LAUNCHES, 0) + 1
    prefs.edit().putInt(KEY_LAUNCHES, count).apply()
    return count
  }

  private fun isRobolectric(): Boolean = Build.FINGERPRINT == "robolectric"
}
