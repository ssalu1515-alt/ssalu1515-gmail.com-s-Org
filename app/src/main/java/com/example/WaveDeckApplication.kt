package com.example

import android.app.Application
import android.content.Context
import com.example.ui.localization.AppLocale

class WaveDeckApplication : Application() {
  override fun attachBaseContext(base: Context) {
    super.attachBaseContext(AppLocale.wrap(base))
  }
}
