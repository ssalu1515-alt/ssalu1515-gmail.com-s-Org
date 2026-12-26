package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.example.data.WaveDeckCloud
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Receives the browser's link after Google sign-in, then returns to the open WaveDeck screen. */
class AuthRedirectActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val link = intent?.data
    if (link != null) {
      // Must outlive this activity, which closes at once.
      CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
        WaveDeckCloud.handleRedirect(applicationContext, link)
      }
    }
    startActivity(
      Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    finish()
  }
}
