package com.example

import android.app.Application
import android.content.Context
import com.example.ui.localization.AppLocale
import com.example.data.WaveDeckCloud

class WaveDeckApplication : Application() {
  override fun attachBaseContext(base: Context) {
    super.attachBaseContext(AppLocale.wrap(base))
  }

  override fun onCreate() {
    super.onCreate()
    // Clerk must be initialized in Application.onCreate so it can track the current activity
    // for Google's account picker. Does nothing when the keys are not configured.
    WaveDeckCloud.initialize(this)
  }
}
