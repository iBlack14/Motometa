package com.example.data

import android.content.Context
import android.util.Patterns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "motometa_session")

data class ActiveSessionUser(
    val id: String,
    val displayName: String,
    val email: String
)

class LocalAuthRepository(
    private val context: Context,
    private val db: MotoMetaDatabase
) {
    private val appContext = context.applicationContext
    private val userDao = db.userDao()
    private val sessionUserIdKey = stringPreferencesKey("active_user_id")
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_completed")

    val currentUser: Flow<ActiveSessionUser?> = appContext.sessionDataStore.data
        .map { prefs -> prefs[sessionUserIdKey] }
        .distinctUntilChanged()
        .map { userId ->
            if (userId.isNullOrBlank()) null
            else userDao.getById(userId)?.let { entity ->
                ActiveSessionUser(
                    id = entity.id,
                    displayName = entity.displayName,
                    email = entity.email
                )
            }
        }

    suspend fun register(
        displayName: String,
        email: String,
        password: String,
        confirmPassword: String,
        keepSignedIn: Boolean = true
    ): Result<ActiveSessionUser> = try {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        require(cleanName.length in 2..60) {
            "Ingresa tu nombre (entre 2 y 60 caracteres)."
        }
        require(cleanEmail.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            "Ingresa un correo electrónico válido."
        }
        require(password.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            "La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."
        }
        require(password == confirmPassword) {
            "Las contraseñas no coinciden."
        }
        if (userDao.getByEmail(cleanEmail) != null) {
            return Result.failure(IllegalStateException("Ya existe una cuenta registrada con este correo."))
        }

        val digest = PasswordHasher.hashPassword(password)
        val now = System.currentTimeMillis()
        val entity = UserAccountEntity(
            id = UUID.randomUUID().toString(),
            displayName = cleanName,
            email = cleanEmail,
            passwordSalt = digest.saltBase64,
            passwordHash = digest.hashBase64,
            monthlyTarget = 500.0,
            currencyCode = CurrencyOption.USD.code,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        userDao.insert(entity)
        if (keepSignedIn) {
            persistSessionUserId(entity.id)
        }
        Result.success(ActiveSessionUser(entity.id, entity.displayName, entity.email))
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun login(
        email: String,
        password: String,
        keepSignedIn: Boolean = true
    ): Result<ActiveSessionUser> = try {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        require(cleanEmail.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            "Ingresa un correo electrónico válido."
        }
        require(password.isNotEmpty()) {
            "Ingresa tu contraseña."
        }

        val entity = userDao.getByEmail(cleanEmail)
            ?: return Result.failure(IllegalStateException("Correo o contraseña incorrectos."))

        val valid = PasswordHasher.verifyPassword(
            password = password,
            saltBase64 = entity.passwordSalt,
            expectedHashBase64 = entity.passwordHash
        )
        if (!valid) {
            return Result.failure(IllegalStateException("Correo o contraseña incorrectos."))
        }

        if (keepSignedIn) {
            persistSessionUserId(entity.id)
        } else {
            clearSession()
        }
        Result.success(ActiveSessionUser(entity.id, entity.displayName, entity.email))
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun changePassword(
        userId: String,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> = try {
        require(newPassword.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            "La nueva contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."
        }
        require(newPassword == confirmPassword) {
            "Las contraseñas nuevas no coinciden."
        }
        val entity = userDao.getById(userId)
            ?: return Result.failure(IllegalStateException("Cuenta no encontrada."))

        val valid = PasswordHasher.verifyPassword(
            password = currentPassword,
            saltBase64 = entity.passwordSalt,
            expectedHashBase64 = entity.passwordHash
        )
        if (!valid) {
            return Result.failure(IllegalStateException("La contraseña actual no es correcta."))
        }

        val digest = PasswordHasher.hashPassword(newPassword)
        userDao.updatePassword(
            userId = userId,
            salt = digest.saltBase64,
            hash = digest.hashBase64,
            updatedAt = System.currentTimeMillis()
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateDisplayName(userId: String, displayName: String): Result<ActiveSessionUser> = try {
        val cleanName = displayName.trim()
        require(cleanName.length in 2..60) {
            "El nombre debe tener entre 2 y 60 caracteres."
        }
        userDao.updateDisplayName(userId, cleanName, System.currentTimeMillis())
        val updated = userDao.getById(userId)
            ?: return Result.failure(IllegalStateException("Cuenta no encontrada."))
        Result.success(ActiveSessionUser(updated.id, updated.displayName, updated.email))
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getPersistedSessionUser(): ActiveSessionUser? {
        val userId = appContext.sessionDataStore.data.first()[sessionUserIdKey]
        if (userId.isNullOrBlank()) return null
        return userDao.getById(userId)?.let {
            ActiveSessionUser(it.id, it.displayName, it.email)
        }
    }

    suspend fun hasCompletedOnboarding(): Boolean {
        return appContext.sessionDataStore.data.first()[onboardingDoneKey] == true
    }

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        appContext.sessionDataStore.edit { prefs ->
            prefs[onboardingDoneKey] = completed
        }
    }

    suspend fun signOut() {
        clearSession()
    }

    private suspend fun persistSessionUserId(userId: String) {
        appContext.sessionDataStore.edit { prefs ->
            prefs[sessionUserIdKey] = userId
        }
    }

    private suspend fun clearSession() {
        appContext.sessionDataStore.edit { prefs ->
            prefs.remove(sessionUserIdKey)
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 8
        const val MAX_PASSWORD_LENGTH = 128
    }
}
