package com.example.data

import java.util.Calendar
import java.util.Locale

/**
 * Calendar-only dates (no time, no time zone) for goal target dates, stored as "AAAA-MM-DD".
 * Pure arithmetic so a date never shifts by a day because of the phone's time zone.
 */
data class LocalDay(val year: Int, val month: Int, val day: Int) : Comparable<LocalDay> {

    /** Days since 1970-01-01 (proleptic Gregorian). */
    val epochDay: Long
        get() {
            val y = if (month <= 2) year - 1L else year.toLong()
            val era = Math.floorDiv(y, 400L)
            val yoe = y - era * 400
            val mp = (month + 9) % 12
            val doy = (153 * mp + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * 146_097 + doe - 719_468
        }

    /** 0 = lunes … 6 = domingo. */
    val dayOfWeekMondayFirst: Int
        get() = Math.floorMod(epochDay + 3, 7L).toInt()

    fun toIso(): String = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)

    override fun compareTo(other: LocalDay): Int = epochDay.compareTo(other.epochDay)

    companion object {
        fun today(calendar: Calendar = Calendar.getInstance()): LocalDay =
            LocalDay(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))

        fun parseIso(iso: String): LocalDay? {
            val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(iso.trim()) ?: return null
            val (y, mo, d) = m.destructured
            val day = LocalDay(y.toInt(), mo.toInt(), d.toInt())
            return day.takeIf { mo.toInt() in 1..12 && d.toInt() in 1..daysInMonth(y.toInt(), mo.toInt()) }
        }
    }
}

fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

fun daysInMonth(year: Int, month: Int): Int = when (month) {
    2 -> if (isLeapYear(year)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

private val WEEKDAYS_ES = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

/** "15 de julio de 2027" */
fun LocalDay.longLabelEs(): String = "$day de ${monthFullName(month).lowercase()} de $year"

/** "15 jul 2027" */
fun LocalDay.shortLabelEs(): String = "$day ${monthShortName(month).lowercase()} $year"

/** "Es jueves, faltan 205 días" (or "Es mañana" / "Ya pasó"). */
fun LocalDay.countdownLabelEs(today: LocalDay = LocalDay.today()): String {
    val weekday = WEEKDAYS_ES[dayOfWeekMondayFirst]
    val diff = epochDay - today.epochDay
    return when {
        diff < 0 -> "Era $weekday, ya pasó"
        diff == 0L -> "Es $weekday, es hoy"
        diff == 1L -> "Es $weekday, falta 1 día"
        else -> "Es $weekday, faltan ${String.format(java.util.Locale.US, "%,d", diff)} días"
    }
}

/** "Hoy, 22 dic", "Ayer, 21 dic", "18 dic" or "18 dic 2025". */
fun relativeDepositDate(deposit: SavingsDeposit, today: Calendar = Calendar.getInstance()): String {
    val y = deposit.year.toInt()
    val m = deposit.month.toInt()
    val d = deposit.day.toInt()
    val base = "$d ${monthShortName(m).lowercase(Locale.forLanguageTag("es"))}"
    val depositDay = Calendar.getInstance().apply {
        clear()
        set(y, m - 1, d)
    }
    val todayStart = (today.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val diffDays = Math.round((todayStart.timeInMillis - depositDay.timeInMillis) / 86_400_000.0)
    return when {
        diffDays == 0L -> "Hoy, $base"
        diffDays == 1L -> "Ayer, $base"
        y != today.get(Calendar.YEAR) -> "$base $y"
        else -> base
    }
}
