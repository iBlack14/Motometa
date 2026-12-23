package com.example.notifications

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.util.Base64
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

sealed interface GmailSyncOutcome {
    data class Synced(val payments: List<DetectedEfectibankPayment>) : GmailSyncOutcome
    data class NeedsConsent(val intentSender: IntentSender) : GmailSyncOutcome
    data object LaunchedBrowser : GmailSyncOutcome
    data class Failed(val message: String) : GmailSyncOutcome
}

object GmailEfectibankSync {
    private const val GMAIL_READONLY_SCOPE = "https://www.googleapis.com/auth/gmail.readonly"
    private const val ANDROID_CLIENT_PREFIX = "358804154854-rd8rp9l09mtltleke7elflt7e1dhvvfr"
    private const val ANDROID_CLIENT_ID = "$ANDROID_CLIENT_PREFIX.apps.googleusercontent.com"
    const val REDIRECT_SCHEME = "com.googleusercontent.apps.$ANDROID_CLIENT_PREFIX"
    private const val REDIRECT_URI = "$REDIRECT_SCHEME:/oauth2redirect"

    private const val PREFS_NAME = "gmail_efectibank_sync_prefs"
    private const val KEY_LINKED = "gmail_linked"
    private const val KEY_REFRESH_TOKEN = "browser_refresh_token"
    private const val KEY_CODE_VERIFIER = "pkce_code_verifier"
    private const val KEY_PROCESSED_IDS = "processed_message_ids_v2"
    private const val MAX_STORED_IDS = 100

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun isLinked(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LINKED, false)

    fun setLinked(context: Context, linked: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LINKED, linked)
            .apply()
    }

    /**
     * "Por Gmail" off: forgets the Gmail read access kept by the app and stops syncing.
     * It never touches the MotoMeta session or the Google sign-in.
     */
    fun unlink(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LINKED, false)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_CODE_VERIFIER)
            .apply()
    }

    /** Where the user can remove the Gmail permission from their Google account. */
    const val GOOGLE_ACCOUNT_CONNECTIONS_URL = "https://myaccount.google.com/connections"

    private fun getSavedRefreshToken(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_REFRESH_TOKEN, null)
            ?.takeIf { it.isNotBlank() }

    private fun saveRefreshToken(context: Context, token: String?) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REFRESH_TOKEN, token.orEmpty())
            .apply()
    }

    private fun hasGooglePlayServices(context: Context): Boolean =
        runCatching {
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)

    fun buildAuthorizationRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GMAIL_READONLY_SCOPE)))
            .build()

    suspend fun authorizeAndSync(activity: Activity): GmailSyncOutcome {
        val savedRefresh = getSavedRefreshToken(activity)
        if (savedRefresh != null) {
            val token = refreshAccessToken(savedRefresh)
            if (!token.isNullOrBlank()) {
                setLinked(activity, true)
                val payments = syncWithAccessToken(activity, token).getOrElse { err ->
                    return GmailSyncOutcome.Failed(err.message ?: "Error al leer Gmail.")
                }
                return GmailSyncOutcome.Synced(payments)
            }
        }

        if (!hasGooglePlayServices(activity)) {
            return launchBrowserOAuth(activity)
        }

        return try {
            val result = Identity.getAuthorizationClient(activity)
                .authorize(buildAuthorizationRequest())
                .await()
            val pendingIntent = result.pendingIntent
            if (result.hasResolution() && pendingIntent != null) {
                GmailSyncOutcome.NeedsConsent(pendingIntent.intentSender)
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    launchBrowserOAuth(activity)
                } else {
                    setLinked(activity, true)
                    val payments = syncWithAccessToken(activity, token).getOrElse { err ->
                        return GmailSyncOutcome.Failed(err.message ?: "Error al leer Gmail.")
                    }
                    GmailSyncOutcome.Synced(payments)
                }
            }
        } catch (_: Exception) {
            launchBrowserOAuth(activity)
        }
    }

    private fun launchBrowserOAuth(activity: Activity): GmailSyncOutcome {
        return try {
            val verifier = generateCodeVerifier()
            val challenge = generateCodeChallenge(verifier)
            activity.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CODE_VERIFIER, verifier)
                .apply()

            val authUri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth")
                .buildUpon()
                .appendQueryParameter("client_id", ANDROID_CLIENT_ID)
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("scope", GMAIL_READONLY_SCOPE)
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("access_type", "offline")
                .appendQueryParameter("prompt", "consent")
                .build()

            activity.startActivity(Intent(Intent.ACTION_VIEW, authUri))
            GmailSyncOutcome.LaunchedBrowser
        } catch (e: Exception) {
            GmailSyncOutcome.Failed(e.localizedMessage ?: "No se pudo abrir el navegador.")
        }
    }

    suspend fun handleOAuthRedirect(context: Context, uri: Uri?): Result<List<DetectedEfectibankPayment>>? {
        if (uri == null || uri.scheme != REDIRECT_SCHEME) return null
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Autorización cancelada ($error)."))
        }
        val code = uri.getQueryParameter("code")
            ?: return Result.failure(IllegalStateException("No se recibió código de autorización."))
        val verifier = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CODE_VERIFIER, null)
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Falta el verificador PKCE de la sesión."))

        val tokenPair = exchangeCodeForTokens(code, verifier)
            ?: return Result.failure(IllegalStateException("No se pudo intercambiar el código de Google."))

        val (accessToken, refreshToken) = tokenPair
        if (!refreshToken.isNullOrBlank()) {
            saveRefreshToken(context, refreshToken)
        }
        setLinked(context, true)
        return syncWithAccessToken(context, accessToken)
    }

    private suspend fun exchangeCodeForTokens(
        code: String,
        verifier: String
    ): Pair<String, String?>? = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", ANDROID_CLIENT_ID)
                .add("code", code)
                .add("code_verifier", verifier)
                .add("grant_type", "authorization_code")
                .add("redirect_uri", REDIRECT_URI)
                .build()
            val req = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(form)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val access = json.optString("access_token")
                if (access.isBlank()) return@runCatching null
                val refresh = json.optString("refresh_token").takeIf { it.isNotBlank() }
                access to refresh
            }
        }.getOrNull()
    }

    private suspend fun refreshAccessToken(refreshToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", ANDROID_CLIENT_ID)
                .add("refresh_token", refreshToken)
                .add("grant_type", "refresh_token")
                .build()
            val req = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(form)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optString("access_token").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    suspend fun syncWithAccessToken(
        context: Context,
        accessToken: String
    ): Result<List<DetectedEfectibankPayment>> = withContext(Dispatchers.IO) {
        runCatching {
            val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages" +
                "?q=from:notificaciones@efectiva.com.pe%20newer_than:3d&maxResults=5"
            val listJson = getJson(listUrl, accessToken)
            val messagesArray = listJson.optJSONArray("messages") ?: return@runCatching emptyList()

            val processedIds = getProcessedIds(context).toMutableList()
            val detected = mutableListOf<DetectedEfectibankPayment>()

            for (i in 0 until messagesArray.length()) {
                val msgId = messagesArray.getJSONObject(i).optString("id")
                if (msgId.isBlank() || processedIds.contains(msgId)) continue

                val msgUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages/$msgId?format=full"
                val msgJson = getJson(msgUrl, accessToken)
                val bodyText = extractReadableText(msgJson)
                val payment = EfectibankNotificationListener.parseEfectibankNotification(
                    rawText = bodyText,
                    requireBrandKeyword = false
                )
                if (payment != null) {
                    detected.add(payment)
                    processedIds.add(msgId)
                }
            }

            saveProcessedIds(context, processedIds)
            detected
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun getJson(url: String, accessToken: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Gmail API (${response.code}): ${body.take(180)}")
            }
            return JSONObject(body)
        }
    }

    private fun extractReadableText(msgJson: JSONObject): String {
        val snippet = msgJson.optString("snippet")
        val payload = msgJson.optJSONObject("payload") ?: return snippet
        val collected = StringBuilder()
        val headers = payload.optJSONArray("headers")
        if (headers != null) {
            for (i in 0 until headers.length()) {
                val h = headers.optJSONObject(i) ?: continue
                val name = h.optString("name")
                if (name.equals("From", ignoreCase = true) || name.equals("Subject", ignoreCase = true)) {
                    collected.append(h.optString("value")).append('\n')
                }
            }
        }
        collectPayloadText(payload, collected)
        if (collected.isBlank()) {
            collected.append(snippet)
        }
        return collected.toString()
    }

    private fun collectPayloadText(part: JSONObject, out: StringBuilder) {
        val mimeType = part.optString("mimeType")
        val data = part.optJSONObject("body")?.optString("data").orEmpty()
        if (data.isNotBlank() && (mimeType == "text/plain" || mimeType == "text/html" || mimeType.isBlank())) {
            val decoded = decodeBase64Url(data)
            val clean = if (mimeType == "text/html") {
                decoded.replace(Regex("<[^>]+>"), " ")
                    .replace("&nbsp;", " ")
                    .replace(Regex("\\s+"), " ")
            } else {
                decoded
            }
            if (clean.isNotBlank()) {
                if (out.isNotEmpty()) out.append('\n')
                out.append(clean)
            }
        }
        val parts: JSONArray? = part.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                collectPayloadText(parts.getJSONObject(i), out)
            }
        }
    }

    private fun decodeBase64Url(encoded: String): String {
        val bytes = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun getProcessedIds(context: Context): List<String> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROCESSED_IDS, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    private fun saveProcessedIds(context: Context, ids: List<String>) {
        val trimmed = if (ids.size > MAX_STORED_IDS) ids.takeLast(MAX_STORED_IDS) else ids
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROCESSED_IDS, trimmed.joinToString(","))
            .apply()
    }
}
