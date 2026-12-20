package com.example

import android.app.Application
import com.example.data.WaveDeckCloud

class WaveDeckApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    // Clerk must be initialized in Application.onCreate so it can track the current activity
    // for Google's account picker. Does nothing when the keys are not configured.
    WaveDeckCloud.initialize(this)
  }
}
