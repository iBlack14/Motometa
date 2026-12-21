package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import java.io.PrintWriter
import java.io.StringWriter

class MotoMetaApplication : Application() {
    override fun onCreate() {
        installCrashRecorder()
        super.onCreate()
        try {
            val app = if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            } else {
                FirebaseApp.getApps(this).firstOrNull()
            }
            if (app == null) {
                val hasAppId = resources.getIdentifier("google_app_id", "string", packageName) != 0
                val hasApiKey = resources.getIdentifier("google_api_key", "string", packageName) != 0
                val hasProjectId = resources.getIdentifier("project_id", "string", packageName) != 0
                firebaseInitDiagnostic =
                    "FirebaseApp=null (appId=$hasAppId, apiKey=$hasApiKey, projectId=$hasProjectId, pkg=$packageName)"
                Log.e(TAG, firebaseInitDiagnostic!!)
            } else {
                firebaseInitDiagnostic = null
            }
        } catch (t: Throwable) {
            firebaseStartupError = describeError(t)
            firebaseInitDiagnostic = firebaseStartupError
            Log.e(TAG, "Firebase initialization failed", t)
        }
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val summary = describeError(throwable)
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stack = sw.toString().take(1500)
                getSharedPreferences(PREFS_DIAG, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LAST_CRASH_SUMMARY, summary)
                    .putString(KEY_LAST_CRASH_STACK, stack)
                    .putLong(KEY_LAST_CRASH_TIME, System.currentTimeMillis())
                    .commit()
            } catch (_: Throwable) {
                // Never throw inside crash recorder
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        private const val TAG = "MotoMetaApp"
        const val PREFS_DIAG = "motometa_diag"
        const val KEY_LAST_CRASH_SUMMARY = "last_crash_summary"
        const val KEY_LAST_CRASH_STACK = "last_crash_stack"
        const val KEY_LAST_CRASH_TIME = "last_crash_time"

        @Volatile
        var firebaseStartupError: String? = null

        @Volatile
        var firebaseInitDiagnostic: String? = null

        fun describeError(t: Throwable): String {
            val root = generateSequence(t) { it.cause }.lastOrNull() ?: t
            val type = root::class.java.simpleName.ifBlank { "Error" }
            val msg = root.message?.take(220).orEmpty()
            return if (msg.isNotBlank()) "$type: $msg" else type
        }

        fun consumeLastCrash(context: Context): String? {
            return try {
                val prefs = context.getSharedPreferences(PREFS_DIAG, Context.MODE_PRIVATE)
                val summary = prefs.getString(KEY_LAST_CRASH_SUMMARY, null)
                val stack = prefs.getString(KEY_LAST_CRASH_STACK, null)
                if (summary.isNullOrBlank()) null
                else buildString {
                    append(summary)
                    if (!stack.isNullOrBlank()) {
                        val firstAppFrame = stack.lineSequence()
                            .firstOrNull { it.contains("com.example") || it.contains("firebase") || it.contains("credentials") }
                            ?.trim()
                        if (!firstAppFrame.isNullOrBlank()) {
                            append("\n")
                            append(firstAppFrame.take(160))
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }

        fun clearLastCrash(context: Context) {
            try {
                context.getSharedPreferences(PREFS_DIAG, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            } catch (_: Throwable) {
            }
        }
    }
}
