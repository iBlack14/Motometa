package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "motometa_prefs"
)

class OnboardingPreferences(context: Context) {
    private val appContext = context.applicationContext

    suspend fun hasCompletedOnboarding(): Boolean = try {
        appContext.appPrefsDataStore.data
            .map { prefs -> prefs[KEY_ONBOARDING_COMPLETED] ?: false }
            .first()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("OnboardingPrefs", "Failed to read onboarding flag: ${e.message}")
        false
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        try {
            appContext.appPrefsDataStore.edit { prefs ->
                prefs[KEY_ONBOARDING_COMPLETED] = completed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("OnboardingPrefs", "Failed to write onboarding flag: ${e.message}")
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
