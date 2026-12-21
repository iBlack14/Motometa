package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyFirestoreMessage(error: Throwable, fallback: String): String {
    val root = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull() ?: error
    val msg = root.message.orEmpty()
    return when {
        root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "No tienes permiso para acceder a estos datos. Verifica tu sesión."
        root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Sin conexión con la nube. Verifica tu internet e inténtalo de nuevo."
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "Se alcanzó el límite diario de consultas en la nube. Intenta mañana."
        error is IllegalArgumentException && !error.message.isNullOrBlank() ->
            error.message!!
        error is IllegalStateException && !error.message.isNullOrBlank() ->
            error.message!!
        else -> fallback
    }
}
