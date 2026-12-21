package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.MotoMetaApplication
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import android.content.pm.PackageManager
import android.os.Build
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Volatile
var lastAuthInitError: String? = null

@Volatile
private var attemptedCryptoPrefsRecovery = false

private fun authUnavailableMessage(): String {
    val detail = (lastAuthInitError ?: MotoMetaApplication.firebaseInitDiagnostic)?.take(240)
    return if (!detail.isNullOrBlank()) {
        "No se pudo iniciar el servicio de sesión en este dispositivo.\n$detail"
    } else {
        "No se pudo iniciar el servicio de sesión en este dispositivo."
    }
}

private fun formatAuthInitError(t: Throwable): String {
    val summary = MotoMetaApplication.describeError(t)
    val frame = t.stackTrace.firstOrNull {
        it.className.contains("firebase") ||
            it.className.contains("gms") ||
            it.className.contains("tink") ||
            it.className.contains("keystore", ignoreCase = true)
    }?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
    return if (!frame.isNullOrBlank()) "$summary ($frame)" else summary
}

private fun clearCorruptedFirebaseAuthCryptoPrefs(context: Context): Boolean {
    return try {
        val prefsDir = File(context.dataDir, "shared_prefs")
        val files = prefsDir.listFiles { _, name ->
            name.startsWith("com.google.firebase.auth.api.crypto.") && name.endsWith(".xml")
        } ?: return false
        var clearedAny = false
        for (file in files) {
            val prefName = file.name.removeSuffix(".xml")
            context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            file.delete()
            clearedAny = true
        }
        clearedAny
    } catch (t: Throwable) {
        Log.w("Auth", "Failed clearing crypto prefs: ${t.message}")
        false
    }
}

/**
 * Safely retrieves FirebaseAuth without crashing the process if Firebase failed to initialize
 * (for example, due to Keystore corruption on older Huawei/EMUI firmware or missing config).
 * On first failure, retries after checking FirebaseApp initialization and clearing corrupted
 * Firebase Auth crypto preferences if present.
 */
fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? {
    val appCtx = context?.applicationContext
    if (appCtx != null) {
        try {
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                val app = FirebaseApp.initializeApp(appCtx)
                if (app == null) {
                    val hasAppId = appCtx.resources.getIdentifier("google_app_id", "string", appCtx.packageName) != 0
                    val hasApiKey = appCtx.resources.getIdentifier("google_api_key", "string", appCtx.packageName) != 0
                    val hasProjectId = appCtx.resources.getIdentifier("project_id", "string", appCtx.packageName) != 0
                    lastAuthInitError =
                        "Falta google-services.json en el APK (appId=$hasAppId, apiKey=$hasApiKey, projectId=$hasProjectId). Colócalo en app/ y vuelve a compilar."
                    Log.e("Auth", lastAuthInitError!!)
                    return null
                }
            }
        } catch (t: Throwable) {
            lastAuthInitError = formatAuthInitError(t)
            Log.e("Auth", "FirebaseApp init failed: $lastAuthInitError", t)
            return null
        }
    }

    return try {
        val auth = FirebaseAuth.getInstance()
        lastAuthInitError = null
        auth
    } catch (t: Throwable) {
        val firstError = formatAuthInitError(t)
        Log.e("Auth", "FirebaseAuth unavailable: $firstError", t)

        if (appCtx != null && !attemptedCryptoPrefsRecovery) {
            attemptedCryptoPrefsRecovery = true
            val cleared = clearCorruptedFirebaseAuthCryptoPrefs(appCtx)
            if (cleared) {
                try {
                    val recovered = FirebaseAuth.getInstance()
                    lastAuthInitError = null
                    Log.i("Auth", "FirebaseAuth recovered after clearing corrupted crypto prefs")
                    return recovered
                } catch (retryErr: Throwable) {
                    lastAuthInitError = formatAuthInitError(retryErr)
                    Log.e("Auth", "FirebaseAuth retry failed: $lastAuthInitError", retryErr)
                    return null
                }
            }
        }

        lastAuthInitError = firstError
        null
    }
}

fun safeCreateCredentialManager(context: Context): CredentialManager? {
    if (!isGooglePlayServicesInstalled(context)) return null
    return try {
        CredentialManager.create(context)
    } catch (t: Throwable) {
        Log.w("Auth", "CredentialManager unavailable: ${t.message}", t)
        null
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    if (credentialManager == null) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = getDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (credentialManager == null) {
        onBrowserGoogleSignInClicked(
            context = context,
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError,
            scope = scope,
            onAuthCancelled = onAuthCancelled
        )
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("No se pudo iniciar Google Sign-In sin contexto de pantalla.")
        return
    }
    val clientId = getDefaultWebClientId(context) ?: run {
        onAuthError("Falta la configuración de Google Sign-In (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("No se recibió una credencial válida de Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "No se pudo iniciar sesión con Google.")
        }
    }
}

fun signOutFromFirebase(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    safeFirebaseAuth()?.signOut()
                } catch (_: Throwable) {
                }
                onSignOutComplete()
            }
        }
    }
}

/**
 * Detects whether Google Play Services (GMS) is installed and enabled on the device.
 * Returns false on HMS-only Huawei devices where Credential Manager cannot show Google accounts.
 */
fun isGooglePlayServicesInstalled(context: Context): Boolean {
    return try {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo("com.google.android.gms", PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo("com.google.android.gms", 0)
        }
        info.enabled
    } catch (_: Exception) {
        false
    }
}

/**
 * Checks if this device is likely a Huawei / Honor device without Google Play Services.
 */
fun isHuaweiDevice(): Boolean {
    val mfr = Build.MANUFACTURER.orEmpty()
    val brand = Build.BRAND.orEmpty()
    return mfr.equals("HUAWEI", ignoreCase = true) ||
        brand.equals("HUAWEI", ignoreCase = true) ||
        brand.equals("HONOR", ignoreCase = true)
}

/**
 * Browser-based Google OAuth sign-in via Firebase Auth's OAuthProvider.
 * Works on Huawei / HMS devices that do not ship Google Play Services, using the system browser
 * (such as Huawei Browser) and the already-enabled Google identity provider in Firebase.
 */
fun onBrowserGoogleSignInClicked(
    context: Context,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("No se pudo abrir el navegador desde esta pantalla.")
        return
    }

    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError(authUnavailableMessage())
        return
    }
    val provider = OAuthProvider.newBuilder("google.com")
        .addCustomParameter("prompt", "select_account")
        .build()

    scope.launch {
        try {
            val pending = auth.pendingAuthResult
            if (pending != null) {
                pending.await()
                onAuthSuccess()
                return@launch
            }
            auth.startActivityForSignInWithProvider(activity, provider).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            val code = e.errorCode
            if (code == "ERROR_WEB_CONTEXT_CANCELED" || code == "ERROR_WEB_CONTEXT_ALREADY_PRESENTED") {
                Log.w("Auth", "Browser OAuth cancelled or already active: $code", e)
                onAuthCancelled()
            } else {
                Log.e("Auth", "Browser OAuth failed: $code", e)
                onAuthError(
                    "No se pudo completar el acceso por navegador. Verifica tu conexión o si este dispositivo tiene acceso a Google."
                )
            }
        } catch (e: Exception) {
            Log.e("Auth", "Browser OAuth error", e)
            val msg = e.localizedMessage.orEmpty()
            if (msg.contains("cancel", ignoreCase = true)) {
                onAuthCancelled()
            } else {
                onAuthError("No se pudo abrir el inicio de sesión en el navegador.")
            }
        }
    }
}

/**
 * Completes a pending browser OAuth sign-in if Android recreated the Activity while the browser was open.
 */
fun resumePendingBrowserSignIn(
    context: Context? = null,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val pending = safeFirebaseAuth(context)?.pendingAuthResult ?: return
    scope.launch {
        try {
            pending.await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Pending browser OAuth failed: ${e.message}")
            onAuthError("No se pudo completar el inicio de sesión en el navegador.")
        }
    }
}

/**
 * Signs in an existing user via Firebase Auth Email/Password (works on all Android & Huawei devices without GMS).
 */
fun signInWithEmail(
    email: String,
    password: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    context: Context? = null
) {
    val cleanEmail = email.trim()
    if (!EMAIL_REGEX.matches(cleanEmail)) {
        onAuthError("Ingresa un correo electrónico válido.")
        return
    }
    if (password.isEmpty()) {
        onAuthError("Ingresa tu contraseña.")
        return
    }
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError(authUnavailableMessage())
        return
    }
    scope.launch {
        try {
            auth.signInWithEmailAndPassword(cleanEmail, password).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.w("Auth", "Email sign-in failed: ${e.errorCode}", e)
            onAuthError(mapFirebaseAuthError(e.errorCode))
        } catch (e: Exception) {
            Log.e("Auth", "Email sign-in error", e)
            onAuthError("No se pudo iniciar sesión. Verifica tu conexión e inténtalo de nuevo.")
        }
    }
}

/**
 * Registers a new user via Firebase Auth Email/Password and saves their display name on their Firebase profile.
 */
fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    context: Context? = null
) {
    val cleanName = displayName.trim().take(60)
    val cleanEmail = email.trim()
    when {
        cleanName.length < 2 -> {
            onAuthError("Ingresa tu nombre o apodo (mínimo 2 caracteres).")
            return
        }
        !EMAIL_REGEX.matches(cleanEmail) -> {
            onAuthError("Ingresa un correo electrónico válido.")
            return
        }
        password.length < MIN_PASSWORD_LENGTH -> {
            onAuthError("La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres.")
            return
        }
        password != confirmPassword -> {
            onAuthError("Las contraseñas no coinciden.")
            return
        }
    }
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError(authUnavailableMessage())
        return
    }
    scope.launch {
        try {
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user
            if (user != null) {
                try {
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName)
                        .build()
                    user.updateProfile(profileUpdates).await()
                    user.reload().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to save displayName: ${e.message}")
                }
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.w("Auth", "Email registration failed: ${e.errorCode}", e)
            onAuthError(mapFirebaseAuthError(e.errorCode))
        } catch (e: Exception) {
            Log.e("Auth", "Email registration error", e)
            onAuthError("No se pudo crear la cuenta. Verifica tu conexión e inténtalo de nuevo.")
        }
    }
}

/**
 * Sends a Firebase password reset email.
 */
fun sendPasswordReset(
    email: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope,
    context: Context? = null
) {
    val cleanEmail = email.trim()
    if (!EMAIL_REGEX.matches(cleanEmail)) {
        onError("Ingresa un correo electrónico válido.")
        return
    }
    val auth = safeFirebaseAuth(context) ?: run {
        onError(authUnavailableMessage())
        return
    }
    scope.launch {
        try {
            auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.w("Auth", "Password reset failed: ${e.errorCode}", e)
            onError(mapFirebaseAuthError(e.errorCode))
        } catch (e: Exception) {
            Log.e("Auth", "Password reset error", e)
            onError("No se pudo enviar el correo de recuperación.")
        }
    }
}

private fun mapFirebaseAuthError(errorCode: String): String = when (errorCode) {
    "ERROR_INVALID_EMAIL" -> "El formato del correo electrónico no es válido."
    "ERROR_WRONG_PASSWORD",
    "ERROR_INVALID_CREDENTIAL" -> "Correo o contraseña incorrectos."
    "ERROR_USER_NOT_FOUND" -> "No existe una cuenta registrada con este correo."
    "ERROR_EMAIL_ALREADY_IN_USE" -> "Este correo ya está registrado. Inicia sesión en su lugar."
    "ERROR_WEAK_PASSWORD" -> "La contraseña es muy débil. Usa al menos 8 caracteres."
    "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera un momento e inténtalo de nuevo."
    "ERROR_NETWORK_REQUEST_FAILED" -> "Sin conexión a internet. Verifica tu red."
    "ERROR_USER_DISABLED" -> "Esta cuenta ha sido deshabilitada."
    "ERROR_OPERATION_NOT_ALLOWED" ->
        "El acceso por correo no está activado aún en Firebase Console. Revisa que hayas guardado el cambio."
    else -> "No se pudo completar la autenticación. Inténtalo nuevamente."
}

private const val MIN_PASSWORD_LENGTH = 8
private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

private fun getDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return try {
        context.getString(resId).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }
}
