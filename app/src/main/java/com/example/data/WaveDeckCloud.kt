package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.annotation.StringRes
import com.example.BuildConfig
import com.example.R
import com.example.ui.localization.AppLocale
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The signed-in WaveDeck user, as verified by Supabase. */
data class CloudUser(
  val id: String,
  val name: String,
  val email: String,
)

/**
 * WaveDeck's account system, on Supabase.
 *
 * - Sign-in: Google in the browser (OAuth with PKCE). Google verifies the account and Supabase
 *   issues the session; the refresh token is kept encrypted with the Android Keystore.
 * - Database: one row of EQ presets per user. Row level security in the database (see
 *   `supabase/migrations`) lets a user read and write only their own row.
 *
 * Keys come from `.env` (git-ignored) through the secrets Gradle plugin: `SUPABASE_URL` and
 * `SUPABASE_PUBLISHABLE_KEY`. Without them the app runs signed out.
 */
object WaveDeckCloud {

  private const val SECRET_SESSION = "supabase_session"
  private const val SECRET_VERIFIER = "supabase_pkce_verifier"
  private const val EXPIRY_MARGIN_MS = 60_000L

  private class HttpError(val status: Int, message: String) : IOException(message)

  private data class Session(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val user: CloudUser,
  )

  private lateinit var appContext: Context
  private val sessionMutex = Mutex()

  @Volatile
  private var session: Session? = null

  @Volatile
  private var pendingSignIn: CompletableDeferred<Result<Unit>>? = null

  private val _user = MutableStateFlow<CloudUser?>(null)

  /** The signed-in user, or null when signed out or sign-in isn't set up. */
  val user: StateFlow<CloudUser?> = _user.asStateFlow()

  val isConfigured: Boolean
    get() = isValidUrl(BuildConfig.SUPABASE_URL) && isValidPublishableKey(BuildConfig.SUPABASE_PUBLISHABLE_KEY)

  private val baseUrl: String get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
  private val redirectUrl: String get() = "${BuildConfig.APPLICATION_ID}://auth-callback"

  /** Restores the saved session. Call before reading [user]; safe when keys are missing. */
  suspend fun restore(context: Context) = withContext(Dispatchers.IO) {
    appContext = context.applicationContext
    if (!isConfigured) return@withContext
    val saved = SecureCredentialStore.readSecret(appContext, SECRET_SESSION)
    if (saved.isNotEmpty() && session == null) {
      runCatching { parseSaved(JSONObject(saved)) }.onSuccess { setSession(it, save = false) }
    }
  }

  /**
   * Opens Google sign-in with [openUrl] and waits until the browser returns to the app. The code
   * that comes back is useless to any other app without the verifier stored here (PKCE).
   */
  suspend fun signInWithGoogle(openUrl: (String) -> Boolean): Result<Unit> {
    if (!isConfigured) return failure(R.string.sign_in_is_not_set_up_3)
    val verifier = newVerifier()
    SecureCredentialStore.saveSecret(appContext, SECRET_VERIFIER, verifier)
    val waiting = CompletableDeferred<Result<Unit>>()
    pendingSignIn?.complete(failure(R.string.google_sign_in_was_cancelled_or))
    pendingSignIn = waiting
    val url = "$baseUrl/auth/v1/authorize?provider=google" +
      "&redirect_to=${encode(redirectUrl)}" +
      "&code_challenge=${challengeFor(verifier)}&code_challenge_method=s256"
    if (!openUrl(url)) {
      pendingSignIn = null
      return failure(R.string.google_sign_in_failed)
    }
    return waiting.await()
  }

  /** The user came back to the app without finishing in the browser. */
  fun cancelPendingSignIn() {
    pendingSignIn?.complete(failure(R.string.google_sign_in_was_cancelled_or))
    pendingSignIn = null
  }

  /** Finishes sign-in from the link the browser opened. */
  suspend fun handleRedirect(context: Context, uri: Uri) {
    appContext = context.applicationContext
    val waiting = pendingSignIn
    pendingSignIn = null // from here on, returning to the app no longer means "cancelled"
    val verifier = SecureCredentialStore.readSecret(appContext, SECRET_VERIFIER)
    SecureCredentialStore.saveSecret(appContext, SECRET_VERIFIER, "")
    val code = uri.getQueryParameter("code")
    val result: Result<Unit> = if (!isConfigured || code.isNullOrBlank() || verifier.isEmpty()) {
      failure(R.string.google_sign_in_was_cancelled_or)
    } else {
      attempt {
        val body = JSONObject().put("auth_code", code).put("code_verifier", verifier)
        val json = JSONObject(request("POST", "/auth/v1/token?grant_type=pkce", body.toString()))
        setSession(parseTokenResponse(json, System.currentTimeMillis()))
      }
    }
    waiting?.complete(result)
  }

  /** Signs out of this phone. Always works, even offline. */
  suspend fun signOut() {
    val token = session?.accessToken
    setSession(null)
    if (token != null) attempt { request("POST", "/auth/v1/logout?scope=local", token = token) }
  }

  /** Permanently deletes the account; the database removes its EQ backup with it. */
  suspend fun deleteAccount(): Result<Unit> {
    if (!isConfigured) return failure(R.string.sign_in_is_not_set_up_3)
    if (session == null) return failure(R.string.you_re_not_signed_in)
    return attempt {
      authed("POST", "/rest/v1/rpc/delete_my_account", "{}")
      setSession(null)
    }
  }

  /** The user's backed-up EQ presets (the app's JSON list), or null if none are stored. */
  suspend fun fetchEqPresetsJson(): String? {
    val rows = JSONArray(authed("GET", "/rest/v1/eq_presets?select=presets"))
    return rows.optJSONObject(0)?.optJSONArray("presets")?.toString()
  }

  suspend fun saveEqPresetsJson(json: String) {
    val row = JSONObject()
      .put("presets", JSONArray(json))
      .put("updated_at", java.time.Instant.now().toString())
    authed(
      "POST",
      "/rest/v1/eq_presets?on_conflict=user_id",
      row.toString(),
      prefer = "resolution=merge-duplicates,return=minimal",
    )
  }

  private suspend fun authed(method: String, path: String, body: String? = null, prefer: String? = null): String =
    request(method, path, body, token = freshToken(), prefer = prefer)

  private suspend fun freshToken(): String = sessionMutex.withLock {
    val current = session ?: throw IOException(text(R.string.you_re_not_signed_in))
    if (current.expiresAtMs - EXPIRY_MARGIN_MS > System.currentTimeMillis()) return current.accessToken
    val renewed = try {
      val body = JSONObject().put("refresh_token", current.refreshToken)
      val json = JSONObject(request("POST", "/auth/v1/token?grant_type=refresh_token", body.toString()))
      parseTokenResponse(json, System.currentTimeMillis())
    } catch (e: HttpError) {
      // Supabase refused the session (signed out or deleted elsewhere). Being offline or a server
      // fault must not sign the user out, so only these statuses do.
      if (e.status in listOf(400, 401, 403)) setSession(null)
      throw e
    }
    if (session !== current) throw IOException(text(R.string.you_re_not_signed_in)) // signed out meanwhile
    setSession(renewed)
    renewed.accessToken
  }

  private fun setSession(value: Session?, save: Boolean = true) {
    session = value
    if (save) SecureCredentialStore.saveSecret(appContext, SECRET_SESSION, value?.let(::toSaved)?.toString().orEmpty())
    _user.value = value?.user
  }

  private suspend fun request(
    method: String,
    path: String,
    body: String? = null,
    token: String? = null,
    prefer: String? = null,
  ): String = withContext(Dispatchers.IO) {
    val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
    try {
      connection.requestMethod = method
      connection.connectTimeout = 15_000
      connection.readTimeout = 15_000
      connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim())
      if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
      if (prefer != null) connection.setRequestProperty("Prefer", prefer)
      if (body != null) {
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(body.toByteArray()) }
      }
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (status !in 200..299) throw HttpError(status, errorMessage(response) ?: "HTTP $status")
      response
    } finally {
      connection.disconnect()
    }
  }

  private suspend fun attempt(block: suspend () -> Unit): Result<Unit> = try {
    block()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Result.failure(e)
  }

  private fun text(@StringRes id: Int): String = AppLocale.localized(appContext).getString(id)

  private fun failure(@StringRes id: Int): Result<Unit> = Result.failure(IllegalStateException(text(id)))

  private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun base64Url(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

  private fun newVerifier(): String = base64Url(ByteArray(48).also { SecureRandom().nextBytes(it) })

  internal fun challengeFor(verifier: String): String =
    base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

  internal fun errorMessage(response: String): String? = runCatching {
    val json = JSONObject(response)
    listOf("msg", "message", "error_description", "error")
      .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
  }.getOrNull()

  internal fun parseUser(json: JSONObject): CloudUser {
    val email = json.optString("email")
    val meta = json.optJSONObject("user_metadata")
    val name = meta?.optString("full_name").orEmpty().ifBlank { meta?.optString("name").orEmpty() }
    return CloudUser(id = json.getString("id"), name = name.ifBlank { email.substringBefore("@") }, email = email)
  }

  private fun parseTokenResponse(json: JSONObject, nowMs: Long) = Session(
    accessToken = json.getString("access_token"),
    refreshToken = json.getString("refresh_token"),
    expiresAtMs = nowMs + json.optLong("expires_in", 3600) * 1000,
    user = parseUser(json.getJSONObject("user")),
  )

  private fun toSaved(s: Session): JSONObject = JSONObject()
    .put("access", s.accessToken)
    .put("refresh", s.refreshToken)
    .put("expires", s.expiresAtMs)
    .put("id", s.user.id)
    .put("name", s.user.name)
    .put("email", s.user.email)

  private fun parseSaved(json: JSONObject) = Session(
    accessToken = json.getString("access"),
    refreshToken = json.getString("refresh"),
    expiresAtMs = json.getLong("expires"),
    user = CloudUser(json.getString("id"), json.getString("name"), json.getString("email")),
  )

  internal fun isValidUrl(url: String): Boolean {
    val u = url.trim()
    return u.startsWith("https://") && u.length > "https://a.co".length && !u.contains(' ')
  }

  /**
   * Accepts Supabase's publishable key, or the older "anon" key. Refuses secret and service_role
   * keys: those skip row level security and must never be inside an app.
   */
  internal fun isValidPublishableKey(key: String): Boolean {
    val k = key.trim()
    if (k.startsWith("sb_publishable_")) return k.length > 20
    val payload = k.split(".").takeIf { it.size == 3 }?.get(1) ?: return false
    return runCatching {
      JSONObject(String(Base64.decode(payload, Base64.URL_SAFE))).optString("role") == "anon"
    }.getOrDefault(false)
  }
}
