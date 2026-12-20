package com.example.ui.localization

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.example.model.AppLanguage
import java.util.Locale

/**
 * The app's display language. WaveDeck ships English (values/) and Arabic (values-ar/).
 *
 * Android 13+: uses the system per-app language, so the choice also shows in
 * Settings > Apps > WaveDeck > Language and covers notifications and system dialogs.
 * Android 8-12: the choice is kept in SharedPreferences and applied in attachBaseContext.
 * With no choice made, the app follows the phone's language.
 */
object AppLocale {
  val supported: List<AppLanguage> = listOf(AppLanguage.EN, AppLanguage.AR)

  private const val PREFS = "wavedeck_locale"
  private const val KEY = "language"

  /** The language the UI is showing right now. */
  fun current(context: Context): AppLanguage =
    if (context.resources.configuration.locales[0].language == "ar") AppLanguage.AR else AppLanguage.EN

  /** True once the user picked a language for WaveDeck (in the app or in system settings). */
  fun hasExplicitChoice(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      !context.getSystemService(LocaleManager::class.java).applicationLocales.isEmpty
    } else {
      context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(KEY)
    }

  /** Switch the app to [language]. The activity is recreated in the new language. */
  fun set(activity: Activity, language: AppLanguage) {
    val tag = if (language in supported) language.code else AppLanguage.EN.code
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      // The system restarts the activity with the new locale and layout direction.
      activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
      return
    }
    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
    val locale = Locale.forLanguageTag(tag)
    Locale.setDefault(locale)
    // Update the application's resources too: view models and services read strings from it.
    val app = activity.applicationContext
    val config = Configuration(app.resources.configuration).apply {
      setLocale(locale)
      setLayoutDirection(locale)
    }
    @Suppress("DEPRECATION")
    app.resources.updateConfiguration(config, app.resources.displayMetrics)
    activity.recreate()
  }

  @Volatile private var cached: Pair<String, Context>? = null

  /**
   * A context whose resources use the app's chosen language. Use it for text built outside
   * activities (view model messages, services, scanners): the application context can keep the
   * language the process started with after the user switches languages.
   */
  fun localized(context: Context): Context {
    val app = context.applicationContext ?: context
    val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      app.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
    } else {
      app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null).orEmpty()
    }
    if (tag.isEmpty()) return app
    cached?.let { (t, ctx) -> if (t == tag) return ctx }
    val locale = Locale.forLanguageTag(tag.substringBefore(','))
    val config = Configuration(app.resources.configuration).apply {
      setLocale(locale)
      setLayoutDirection(locale)
    }
    return app.createConfigurationContext(config).also { cached = tag to it }
  }

  /** Below Android 13, apply the saved language to [base]. Call from attachBaseContext. */
  fun wrap(base: Context): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
    val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return base
    val locale = Locale.forLanguageTag(tag)
    Locale.setDefault(locale)
    val config = Configuration(base.resources.configuration).apply {
      setLocale(locale)
      setLayoutDirection(locale)
    }
    return base.createConfigurationContext(config)
  }
}
