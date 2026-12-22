package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class GoalCategory(val labelEs: String) {
    MOTO("Moto"),
    GEAR("Equipo y casco"),
    ACCESSORIES("Accesorios"),
    EXHAUST("Escape y mods"),
    MAINTENANCE("Mantenimiento"),
    INSURANCE("Seguro y papeles"),
    OTHER("Otros");

    companion object {
        fun fromRaw(raw: String): GoalCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val labelEs: String, val shortLabelEs: String) {
    PEN("PEN", "S/", "PEN • Soles", "S/ Soles"),
    USD("USD", "$", "USD • Dólares", "$ Dólares"),
    MXN("MXN", "$", "MXN • Peso mexicano", "$ MXN"),
    COP("COP", "$", "COP • Peso colombiano", "$ COP"),
    EUR("EUR", "€", "EUR • Euro", "€ EUR"),
    ARS("ARS", "$", "ARS • Peso argentino", "$ ARS"),
    CLP("CLP", "$", "CLP • Peso chileno", "$ CLP");

    companion object {
        val primaryCurrencies: List<CurrencyOption> = listOf(PEN, USD)

        fun fromCode(code: String): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: PEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val monthlyTarget: Double = 500.0,
    val currencyCode: String = CurrencyOption.PEN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L

    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class Motorcycle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val brand: String = "",
    val model: String = "",
    val year: Long = 2026L,
    val engineCc: Long = 0L,
    val targetPrice: Double = 0.0,
    val color: String = "",
    val notes: String = "",
    val photoThumbnailBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L

    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = GoalCategory.MOTO.name,
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val targetDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: GoalCategory
        get() = GoalCategory.fromRaw(category)

    val progressFraction: Float
        get() = if (targetAmount <= 0.0) 0f else (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f)

    val remainingAmount: Double
        get() = (targetAmount - savedAmount).coerceAtLeast(0.0)

    val completed: Boolean
        get() = targetAmount > 0.0 && savedAmount >= targetAmount

    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L

    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class SavingsDeposit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val goalId: String = "",
    val goalTitle: String = "",
    val category: String = GoalCategory.MOTO.name,
    val amount: Double = 0.0,
    val year: Long = 2026L,
    val month: Long = 1L,
    val day: Long = 1L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: GoalCategory
        get() = GoalCategory.fromRaw(category)

    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L

    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

enum class PaymentAccountType(val labelEs: String, val defaultLabel: String) {
    YAPE("Yape", "Yape"),
    PLIN("Plin", "Plin"),
    EFECTIBANK("Efectibank", "Efectibank"),
    BANK("Banco", "Cuenta bancaria"),
    WALLET("Billetera", "Billetera digital"),
    OTHER("Otra", "Otra cuenta");

    companion object {
        fun fromRaw(raw: String): PaymentAccountType =
            entries.firstOrNull { it.name == raw } ?: BANK
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = PaymentAccountType.BANK.name,
    val label: String = "",
    val holderName: String = "",
    val accountNumber: String = "",
    val interbankCode: String = "",
    val currencyCode: String = CurrencyOption.PEN.code,
    val notes: String = "",
    val qrBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: PaymentAccountType
        get() = PaymentAccountType.fromRaw(type)

    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L

    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class PendingPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val source: String = "EFECTIBANK",
    val amount: Double = 0.0,
    val senderName: String = "",
    val note: String = "",
    val rawDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L
}

data class MonthlyPoint(
    val month: Int,
    val shortLabel: String,
    val fullLabel: String,
    val amount: Double,
    val cumulativeAmount: Double,
    val depositCount: Int
)

data class CategoryBreakdown(
    val category: GoalCategory,
    val saved: Double,
    val target: Double,
    val shareFraction: Float
)

private val SPANISH_MONTHS_SHORT = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

private val SPANISH_MONTHS_FULL = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

fun monthShortName(month: Int): String =
    SPANISH_MONTHS_SHORT.getOrElse(month - 1) { "—" }

fun monthFullName(month: Int): String =
    SPANISH_MONTHS_FULL.getOrElse(month - 1) { "—" }

fun formatCurrency(amount: Double, currencyCode: String, showDecimals: Boolean = false): String {
    val currency = CurrencyOption.fromCode(currencyCode)
    val hasDecimals = abs(amount - round(amount)) >= 0.005
    val displayDecimals = showDecimals || hasDecimals
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (displayDecimals) 2 else 0
        minimumFractionDigits = if (displayDecimals) 2 else 0
    }
    val formatted = nf.format(amount)
    return when (currency.code) {
        "EUR" -> "$formatted ${currency.symbol}"
        "PEN" -> "${currency.symbol} $formatted"
        else -> "${currency.symbol}$formatted"
    }
}

fun formatCompactCurrency(amount: Double, currencyCode: String): String {
    val currency = CurrencyOption.fromCode(currencyCode)
    val hasDecimals = abs(amount - round(amount)) >= 0.005
    val suffix = when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fM", amount / 1_000_000.0)
        amount >= 1_000 -> String.format(Locale.US, "%.1fk", amount / 1_000.0).replace(".0k", "k")
        hasDecimals -> String.format(Locale.US, "%.2f", amount)
        else -> String.format(Locale.US, "%.0f", amount)
    }
    return if (currency.code == "EUR") "$suffix${currency.symbol}" else "${currency.symbol}$suffix"
}

/**
 * Formats an existing monetary value for text-field editing without stripping cents.
 */
fun formatEditableAmount(amount: Double): String {
    if (amount <= 0.0) return ""
    return if (abs(amount - round(amount)) >= 0.005) {
        String.format(Locale.US, "%.2f", amount)
    } else {
        round(amount).toLong().toString()
    }
}

fun estimateMonthsRemaining(remaining: Double, monthlyPace: Double): Int? {
    if (remaining <= 0.0) return 0
    if (monthlyPace <= 0.0) return null
    return ceil(remaining / monthlyPace).toInt()
}
