package com.example.data

import com.example.R
import android.app.Application
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.sso.OAuthProvider
import com.clerk.api.user.User
import com.clerk.api.user.delete
import com.clerk.convex.createClerkConvexClient
import com.example.BuildConfig
import dev.convex.android.AuthState
import dev.convex.android.ConvexClientWithAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeout

/** The signed-in WaveDeck user, as verified by Clerk. */
data class CloudUser(
  val id: String,
  val name: String,
  val email: String,
  val imageUrl: String,
)

/**
 * WaveDeck's real account system.
 *
 * - Sign-in: Clerk, with native "Sign in with Google" (Credential Manager). Google verifies the
 *   account and Clerk issues the session; nothing is trusted from what the user types.
 * - Database: Convex, authenticated with the Clerk session token. The Convex functions read the
 *   user only from that verified token, so one user can never read or write another's data.
 *
 * Keys come from `.env` (git-ignored) through the secrets Gradle plugin:
 * `CLERK_PUBLISHABLE_KEY` and `CONVEX_URL`. Without them the app runs signed out.
 */
object WaveDeckCloud {

  private const val AUTH_WAIT_MS = 15_000L

  private var convex: ConvexClientWithAuth<String>? = null
  /** For translated error messages; set by [initialize]. */
  private lateinit var appRef: Application
  private val _initError = MutableStateFlow<String?>(null)
  val initError: StateFlow<String?> = _initError.asStateFlow()

  val isClerkConfigured: Boolean
    get() = isValidPublishableKey(BuildConfig.CLERK_PUBLISHABLE_KEY)

  private val useGoogleOneTap: Boolean
    get() = BuildConfig.CLERK_GOOGLE_ONE_TAP.trim().equals("true", ignoreCase = true)

  val isConvexConfigured: Boolean
    get() = isValidConvexUrl(BuildConfig.CONVEX_URL)

  /** Call once from [Application.onCreate]. Safe to call when keys are missing. */
  fun initialize(app: Application) {
    appRef = app
    if (!isClerkConfigured) {
      _initError.value = com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.sign_in_is_not_set_up_2)
      return
    }
    try {
      Clerk.initialize(app, publishableKey = BuildConfig.CLERK_PUBLISHABLE_KEY.trim())
      if (isConvexConfigured) {
        // Must come after Clerk.initialize: it follows the Clerk session automatically.
        convex = createClerkConvexClient(BuildConfig.CONVEX_URL.trim(), app)
      }
    } catch (t: Throwable) {
      _initError.value = com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.sign_in_failed_to_start, t.message ?: t.javaClass.simpleName)
    }
  }

  /** Emits the signed-in user, or null when signed out or sign-in isn't set up. */
  val userFlow: Flow<User?>
    get() = if (isClerkConfigured && _initError.value == null) Clerk.userFlow else flowOf(null)

  val isReady: StateFlow<Boolean>
    get() = if (isClerkConfigured && _initError.value == null) Clerk.isInitialized else MutableStateFlow(false)

  fun toCloudUser(user: User): CloudUser {
    val name = listOfNotNull(user.firstName, user.lastName)
      .joinToString(" ")
      .trim()
    val email = user.primaryEmailAddress?.emailAddress.orEmpty()
    return CloudUser(
      id = user.id,
      name = name.ifBlank { email.substringBefore("@") },
      email = email,
      imageUrl = user.imageUrl,
    )
  }

  /** Opens Google's account picker and signs in (or signs up) through Clerk. */
  suspend fun signInWithGoogle(): Result<Unit> {
    if (!isClerkConfigured || _initError.value != null) {
      return Result.failure(IllegalStateException(_initError.value ?: com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.sign_in_is_not_set_up_3)))
    }
    // Native popup needs a Google Web client ID in Clerk; the browser flow works without one.
    val result = if (useGoogleOneTap) {
      Clerk.auth.signInWithGoogleOneTap()
    } else {
      Clerk.auth.signInWithOAuth(OAuthProvider.GOOGLE)
    }
    return when (result) {
      is ClerkResult.Success -> Result.success(Unit)
      is ClerkResult.Failure -> Result.failure(
        IllegalStateException(
          result.error?.errors?.firstOrNull()?.let { it.longMessage ?: it.message }
            ?: result.throwable?.message
            ?: com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.google_sign_in_was_cancelled_or),
        ),
      )
    }
  }

  suspend fun signOut(): Result<Unit> {
    if (!isClerkConfigured || _initError.value != null) return Result.success(Unit)
    return when (val result = Clerk.auth.signOut()) {
      is ClerkResult.Success -> Result.success(Unit)
      is ClerkResult.Failure -> Result.failure(
        IllegalStateException(result.throwable?.message ?: com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.sign_out_failed_2)),
      )
    }
  }

  /**
   * Permanently deletes the account: first the user's WaveDeck data in Convex (while the session
   * can still prove who they are), then the Clerk account itself, which also ends the session.
   * Requires "Allow users to delete their accounts" in the Clerk dashboard (on by default).
   */
  suspend fun deleteAccount(): Result<Unit> {
    if (!isClerkConfigured || _initError.value != null) {
      return Result.failure(IllegalStateException(com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.sign_in_is_not_set_up_3)))
    }
    val user = Clerk.user ?: return Result.failure(IllegalStateException(com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.you_re_not_signed_in)))
    return try {
      if (isConvexConfigured) {
        val client = authedConvex()
          ?: return Result.failure(IllegalStateException(com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.couldn_t_reach_wavedeck_cloud)))
        client.mutation<String?>("users:deleteMe")
      }
      when (val result = user.delete()) {
        is ClerkResult.Success -> {
          // The session is gone with the account; make sure the app forgets it too.
          runCatching { Clerk.auth.signOut() }
          Result.success(Unit)
        }
        is ClerkResult.Failure -> Result.failure(
          IllegalStateException(
            result.error?.errors?.firstOrNull()?.let { it.longMessage ?: it.message }
              ?: result.throwable?.message
              ?: com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.account_deletion_failed_2),
          ),
        )
      }
    } catch (t: Throwable) {
      Result.failure(IllegalStateException(t.message ?: com.example.ui.localization.AppLocale.localized(appRef).getString(R.string.account_deletion_failed_2), t))
    }
  }

  private suspend fun authedConvex():ConvexClientWithAuth<String>? {
    val client = convex ?: return null
    withTimeout(AUTH_WAIT_MS) {
      client.authState.filterIsInstance<AuthState.Authenticated<String>>().first()
    }
    return client
  }

  /** Creates or refreshes the user's profile row in Convex. */
  suspend fun storeProfile(user: CloudUser) {
    val client = authedConvex() ?: return
    client.mutation<String>(
      "users:store",
      args = mapOf("name" to user.name, "email" to user.email, "imageUrl" to user.imageUrl),
    )
  }

  /** The user's backed-up EQ presets (the app's JSON list), or null if none are stored. */
  suspend fun fetchEqPresetsJson(): String? {
    val client = authedConvex() ?: return null
    return client.subscribe<String?>("eqPresets:get").first().getOrThrow()
  }

  suspend fun saveEqPresetsJson(json: String) {
    val client = authedConvex() ?: return
    client.mutation<String?>("eqPresets:save", args = mapOf("presetsJson" to json))
  }

  internal fun isValidPublishableKey(key: String): Boolean {
    val k = key.trim()
    return (k.startsWith("pk_test_") || k.startsWith("pk_live_")) && k.length > 12
  }

  internal fun isValidConvexUrl(url: String): Boolean {
    val u = url.trim()
    return u.startsWith("https://") && u.length > "https://x.convex.cloud".length - 2
  }
}
