package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.SystemClock
import com.example.BuildConfig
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
 * - Skipped on the very first launch, so a new user sees the app before any ad.
 * - Asks for ad consent first where the law requires it (Google's consent form, EEA/UK).
 * - If the ad isn't ready within [MAX_WAIT_MS] it's dropped, so a slow network never holds the
 *   user on an ad later.
 */
object LaunchAd {
  private const val PREFS = "wavedeck_ads"
  private const val KEY_LAUNCHES = "launch_count"
  private const val MAX_WAIT_MS = 4_000L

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

  private val adUnitId: String
    get() = BuildConfig.ADMOB_APP_OPEN_ID

  fun onActivityCreated(activity: Activity, isFreshStart: Boolean) {
    if (!isFreshStart || isRobolectric()) return
    if (!handledThisProcess.compareAndSet(false, true)) return
    if (adUnitId.isBlank()) return

    val launches = countLaunch(activity)
    val consent = UserMessagingPlatform.getConsentInformation(activity)
    try {
      consent.requestConsentInfoUpdate(
        activity,
        ConsentRequestParameters.Builder().build(),
        {
          UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
            if (consent.canRequestAds() && launches > 1) loadAndShow(activity)
          }
        },
        { _ -> if (consent.canRequestAds() && launches > 1) loadAndShow(activity) },
      )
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
            if (tooLate || activity.isFinishing || activity.isDestroyed || !activity.hasWindowFocus()) {
              return
            }
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
              override fun onAdFailedToShowFullScreenContent(error: AdError) = Unit
            }
            ad.show(activity)
          }

          override fun onAdFailedToLoad(error: LoadAdError) = Unit
        },
      )
    } catch (_: Throwable) {
      // Ads are optional: never let them affect the app.
    }
  }

  /** True where the law requires a way to change ad consent later (EEA/UK); shows the Settings button. */
  fun privacyOptionsRequired(context: Context): Boolean = try {
    UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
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
