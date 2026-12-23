package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class DetectedEfectibankPayment(
    val amount: Double,
    val amountText: String,
    val senderName: String,
    val note: String,
    val detectedAtMillis: Long = System.currentTimeMillis()
)

object EfectibankPaymentBus {
    const val EXTRA_PREFILL_AMOUNT = "extra_efectibank_amount"
    const val EXTRA_PREFILL_NOTE = "extra_efectibank_note"
    private const val PREFS_NAME = "efectibank_detector_prefs"
    private const val KEY_LAST_SIGNATURE = "last_signature"
    private const val KEY_LAST_TIME = "last_time"
    private const val DEDUPE_WINDOW_MS = 3 * 60 * 1000L

    private val pendingQueue = ArrayDeque<DetectedEfectibankPayment>()
    private val _pendingPayment = MutableStateFlow<DetectedEfectibankPayment?>(null)
    val pendingPayment: StateFlow<DetectedEfectibankPayment?> = _pendingPayment.asStateFlow()

    @Synchronized
    fun emit(payment: DetectedEfectibankPayment) {
        if (_pendingPayment.value == null) {
            _pendingPayment.value = payment
        } else {
            pendingQueue.addLast(payment)
        }
    }

    @Synchronized
    fun emitAll(payments: List<DetectedEfectibankPayment>) {
        payments.forEach { emit(it) }
    }

    fun emitFromIntent(intent: Intent?) {
        if (intent == null) return
        val amountText = intent.getStringExtra(EXTRA_PREFILL_AMOUNT)?.trim().orEmpty()
        val note = intent.getStringExtra(EXTRA_PREFILL_NOTE)?.trim().orEmpty()
        val amount = amountText.toDoubleOrNull() ?: return
        if (amount <= 0.0) return
        emit(
            DetectedEfectibankPayment(
                amount = amount,
                amountText = amountText,
                senderName = "",
                note = note.ifBlank { "Efectibank" }
            )
        )
        intent.removeExtra(EXTRA_PREFILL_AMOUNT)
        intent.removeExtra(EXTRA_PREFILL_NOTE)
    }

    @Synchronized
    fun consume() {
        _pendingPayment.value = pendingQueue.removeFirstOrNull()
    }

    fun isDuplicate(context: Context, signature: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSig = prefs.getString(KEY_LAST_SIGNATURE, null)
        val lastTime = prefs.getLong(KEY_LAST_TIME, 0L)
        val now = System.currentTimeMillis()
        if (lastSig == signature && now - lastTime < DEDUPE_WINDOW_MS) {
            return true
        }
        prefs.edit()
            .putString(KEY_LAST_SIGNATURE, signature)
            .putLong(KEY_LAST_TIME, now)
            .apply()
        return false
    }

    /** Android-level access ("Acceso a notificaciones" in Ajustes). Only the user can grant or remove it. */
    fun isListenerEnabled(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    private const val KEY_READ_NOTIFICATIONS = "read_notifications"

    /**
     * The app's own switch "Por notificaciones". Turning it off stops reading right away, even
     * while Android still grants the access. People who had already given access before this
     * switch existed keep it on (it is never turned off without telling them).
     */
    fun isReadingNotifications(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_READ_NOTIFICATIONS)) return isListenerEnabled(context)
        return prefs.getBoolean(KEY_READ_NOTIFICATIONS, false)
    }

    fun setReadingNotifications(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_READ_NOTIFICATIONS, on)
            .apply()
    }

    /** The switch is shown on only when the app reads AND Android really grants the access. */
    fun isNotificationDetectionOn(context: Context): Boolean =
        isReadingNotifications(context) && isListenerEnabled(context)
}

class EfectibankNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        // The user turned "Por notificaciones" off in the app: stop reading immediately
        if (!EfectibankPaymentBus.isReadingNotifications(applicationContext)) return
        if (sbn.packageName != GMAIL_PACKAGE) return

        val extras = sbn.notification?.extras ?: return
        val parts = buildList {
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.let(::add)
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.let(::add)
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.let(::add)
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let(::add)
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { line ->
                add(line.toString())
            }
        }
        val combinedText = parts.joinToString("\n")
        if (combinedText.isBlank()) return

        val payment = parseEfectibankNotification(combinedText) ?: return
        val signature = "${payment.amountText}|${payment.senderName}"
        if (EfectibankPaymentBus.isDuplicate(applicationContext, signature)) return

        EfectibankPaymentBus.emit(payment)
        postPaymentAlertNotification(payment)
    }

    private fun postPaymentAlertNotification(payment: DetectedEfectibankPayment) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pagos Efectibank (Gmail)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Detecta transferencias recibidas en Gmail de Efectibank para registrarlas en MotoMeta."
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EfectibankPaymentBus.EXTRA_PREFILL_AMOUNT, payment.amountText)
            putExtra(EfectibankPaymentBus.EXTRA_PREFILL_NOTE, payment.note)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            (System.currentTimeMillis() and 0xFFFF).toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (payment.senderName.isNotBlank()) {
            "De ${payment.senderName} • Toca para registrar S/ ${payment.amountText}"
        } else {
            "Recibido S/ ${payment.amountText} • Toca para registrar en MotoMeta"
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Pago Efectibank detectado: S/ ${payment.amountText}")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val GMAIL_PACKAGE = "com.google.android.gm"
        private const val CHANNEL_ID = "efectibank_payments"
        private const val NOTIFICATION_ID = 4102

        private val AMOUNT_REGEX = Regex(
            pattern = """(?:monto\s+recibido\s*:?\s*)?(?:s/|pen)\s*([0-9]+(?:[.,][0-9]{1,2})?)""",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        private val SENDER_REGEX = Regex(
            pattern = """enviado\s+por\s*:?\s*([^\r\n]+?)(?=\s+monto\s+recibido|\r|\n|$)""",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        internal fun parseEfectibankNotification(
            rawText: String,
            requireBrandKeyword: Boolean = true
        ): DetectedEfectibankPayment? {
            if (requireBrandKeyword) {
                val lower = rawText.lowercase(Locale.ROOT)
                val isEfectibank = lower.contains("efectiva.com.pe") ||
                    lower.contains("efectibank") ||
                    (lower.contains("efectiva") && (lower.contains("transferencia") || lower.contains("monto recibido")))
                if (!isEfectibank) return null
            }

            val amountMatch = AMOUNT_REGEX.find(rawText) ?: return null
            val normalizedNumber = amountMatch.groupValues[1].replace(",", "")
            val amount = normalizedNumber.toDoubleOrNull() ?: return null
            if (amount <= 0.0) return null

            val formattedAmount = if (amount % 1.0 == 0.0) {
                amount.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", amount)
            }
            val senderName = SENDER_REGEX.find(rawText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val note = if (senderName.isNotBlank()) {
                "Efectibank • $senderName"
            } else {
                "Pago Efectibank"
            }

            return DetectedEfectibankPayment(
                amount = amount,
                amountText = formattedAmount,
                senderName = senderName,
                note = note
            )
        }
    }
}
