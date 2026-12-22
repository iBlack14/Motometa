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

/**
 * Category values that old goals and deposits may still carry. The app no longer shows or asks for a
 * category, but Firestore rules still require the field, so a neutral value keeps being written.
 */
object LegacyCategory {
    const val MOTO = "MOTO"
    const val DEFAULT = "OTHER"
    private val KNOWN = setOf("MOTO", "GEAR", "ACCESSORIES", "EXHAUST", "MAINTENANCE", "INSURANCE", "OTHER")
    fun sanitize(raw: String?): String = raw?.takeIf { it in KNOWN } ?: DEFAULT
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
    /** Only used when [currencyCode] is "OTHER": the user's own symbol (max 4). */
    val currencySymbol: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val money: Money get() = Money.of(currencyCode, currencySymbol)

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
    /** Legacy, hidden. Kept only so old documents still load. */
    val category: String = LegacyCategory.DEFAULT,
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val targetDate: String = "",
    val notes: String = "",
    /** "PEN", "USD", "EUR", [CUSTOM_CURRENCY_CODE] or "" for old goals (= the profile's currency). */
    val currencyCode: String = "",
    /** Only used with [CUSTOM_CURRENCY_CODE]: the user's own symbol, up to 4 characters. */
    val currencySymbol: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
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
    /** Legacy, hidden. */
    val category: String = LegacyCategory.DEFAULT,
    val amount: Double = 0.0,
    val year: Long = 2026L,
    val month: Long = 1L,
    val day: Long = 1L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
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
    /** Only used when [currencyCode] is "OTHER". */
    val currencySymbol: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val money: Money get() = Money.of(currencyCode, currencySymbol)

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
    val hasDecimals = abs(amount - round(amount)) >= 0.005
    val displayDecimals = showDecimals || hasDecimals
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (displayDecimals) 2 else 0
        minimumFractionDigits = if (displayDecimals) 2 else 0
    }
    val formatted = nf.format(amount)
    // "Otra" as the main currency: the profile's own symbol
    if (currencyCode == CUSTOM_CURRENCY_CODE) return "${ProfileCurrency.customSymbol.ifBlank { "¤" }} $formatted"
    val currency = CurrencyOption.fromCode(currencyCode)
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

/**
 * Time estimate derived only from the user's real deposits.
 *
 * average = total deposited / months since the first deposit (current month included, min 1)
 * months  = ceil(remaining / average)
 */
sealed interface SavingsEstimate {
    /** No deposits yet: nothing to average. */
    data object NoDeposits : SavingsEstimate
    /** Everything is saved. */
    data class Completed(val monthlyAverage: Double) : SavingsEstimate
    data class OnTrack(val monthlyAverage: Double, val monthsLeft: Int) : SavingsEstimate
}

/** Months between (fromYear, fromMonth) and (toYear, toMonth), both included, never below 1. */
fun monthsInclusive(fromYear: Int, fromMonth: Int, toYear: Int, toMonth: Int): Int =
    ((toYear * 12 + toMonth) - (fromYear * 12 + fromMonth) + 1).coerceAtLeast(1)

fun computeSavingsEstimate(
    deposits: List<SavingsDeposit>,
    totalTarget: Double,
    totalSaved: Double,
    currentYear: Int,
    currentMonth: Int
): SavingsEstimate {
    val valid = deposits.filter { it.amount > 0.0 }
    val remaining = (totalTarget - totalSaved).coerceAtLeast(0.0)
    if (totalTarget > 0.0 && remaining <= 0.0) {
        val avg = averageMonthly(valid, currentYear, currentMonth)
        return SavingsEstimate.Completed(avg)
    }
    if (valid.isEmpty()) return SavingsEstimate.NoDeposits
    val average = averageMonthly(valid, currentYear, currentMonth)
    if (average <= 0.0) return SavingsEstimate.NoDeposits
    return SavingsEstimate.OnTrack(average, ceil(remaining / average).toInt().coerceAtLeast(1))
}

private fun averageMonthly(deposits: List<SavingsDeposit>, currentYear: Int, currentMonth: Int): Double {
    if (deposits.isEmpty()) return 0.0
    val first = deposits.minWith(compareBy<SavingsDeposit> { it.year }.thenBy { it.month })
    val months = monthsInclusive(first.year.toInt(), first.month.toInt(), currentYear, currentMonth)
    return deposits.sumOf { it.amount } / months
}

/** "0.1%", "12.5%", "100%" — one decimal, trailing ".0" dropped; "<0.1%" for tiny non-zero values. */
fun formatPercentOneDecimal(fraction: Double): String {
    val pct = (fraction * 100.0).coerceIn(0.0, 100.0)
    if (pct > 0.0 && pct < 0.1) return "<0.1%"
    val text = String.format(Locale.US, "%.1f", pct)
    return (if (text.endsWith(".0")) text.dropLast(2) else text) + "%"
}


// ---------------------------------------------------------------------------
// Per-goal currency
// ---------------------------------------------------------------------------

const val CUSTOM_CURRENCY_CODE = "OTHER"
const val MAX_CUSTOM_SYMBOL_LENGTH = 4

/** A currency as shown to the user: its code plus the symbol to print. */
data class Money(val code: String, val symbol: String) {
    val isCustom: Boolean get() = code == CUSTOM_CURRENCY_CODE

    companion object {
        /** A blank custom symbol means "the profile's own symbol". */
        fun of(code: String, customSymbol: String = ""): Money =
            if (code == CUSTOM_CURRENCY_CODE) Money(
                CUSTOM_CURRENCY_CODE,
                customSymbol.trim().ifBlank { ProfileCurrency.customSymbol }.take(MAX_CUSTOM_SYMBOL_LENGTH)
            )
            else CurrencyOption.fromCode(code).let { Money(it.code, it.symbol) }
    }
}

/** The goal's currency; old goals without one use the profile's currency. */
fun SavingsGoal.money(defaultCode: String): Money =
    if (currencyCode.isBlank()) Money.of(defaultCode) else Money.of(currencyCode, currencySymbol)

/** "S/ 31,867.25", "$ 1,650", "€ 20", "Bs 1,200.50" — commas and up to 2 decimals. */
fun formatMoney(amount: Double, money: Money): String {
    if (!money.isCustom) return formatCurrency(amount, money.code)
    val hasDecimals = abs(amount - round(amount)) >= 0.005
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (hasDecimals) 2 else 0
        minimumFractionDigits = if (hasDecimals) 2 else 0
    }
    val symbol = money.symbol.ifBlank { "¤" }
    return "$symbol ${nf.format(amount)}"
}

/** Totals of a set of goals in one currency. Different currencies are never added together. */
data class CurrencyTotal(val money: Money, val saved: Double, val target: Double, val goalsCount: Int) {
    val remaining: Double get() = (target - saved).coerceAtLeast(0.0)
    val fraction: Double get() = if (target > 0.0) (saved / target).coerceIn(0.0, 1.0) else 0.0
}

/** One total per currency, the [defaultCode] currency first, then by number of goals. */
fun totalsByCurrency(goals: List<SavingsGoal>, defaultCode: String): List<CurrencyTotal> =
    goals.groupBy { it.money(defaultCode) }
        .map { (money, list) -> CurrencyTotal(money, list.sumOf { it.savedAmount }, list.sumOf { it.targetAmount }, list.size) }
        .sortedWith(compareByDescending<CurrencyTotal> { it.money.code == defaultCode && !it.money.isCustom }.thenByDescending { it.goalsCount })

/**
 * The profile's own symbol when its main currency is "Otra". Set by the ViewModel whenever the
 * profile loads, so every amount shown in the main currency uses it.
 */
object ProfileCurrency {
    @Volatile var customSymbol: String = ""
}

/** "soles", "dólares", "euros" or the custom symbol, for texts like "Timmy, en soles". */
fun Money.spokenName(): String = when (code) {
    "PEN" -> "soles"
    "USD" -> "dólares"
    "EUR" -> "euros"
    CUSTOM_CURRENCY_CODE -> symbol.ifBlank { "otra moneda" }
    else -> CurrencyOption.fromCode(code).labelEs.substringAfter("• ").lowercase()
}
