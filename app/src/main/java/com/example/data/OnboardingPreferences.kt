package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "motometa_prefs"
)

class OnboardingPreferences(context: Context) {
    private val appContext = context.applicationContext

    suspend fun hasCompletedOnboarding(): Boolean =
        appContext.appPrefsDataStore.data
            .map { prefs -> prefs[KEY_ONBOARDING_COMPLETED] ?: false }
            .first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        appContext.appPrefsDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
