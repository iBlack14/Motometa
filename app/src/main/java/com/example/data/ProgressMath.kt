package com.example.data

/**
 * Pure calculations for the "Progreso" screen. Everything here works on ONE currency at a time:
 * amounts in different currencies are never added together.
 */

/** The currency a deposit is in: its goal's currency, or the profile's when the goal is gone. */
fun SavingsDeposit.money(goalsById: Map<String, SavingsGoal>, defaultCode: String): Money =
    goalsById[goalId]?.money(defaultCode) ?: Money.of(defaultCode)

/** Currencies that have at least one deposit; the profile's currency always comes first. */
fun depositCurrencies(deposits: List<SavingsDeposit>, goals: List<SavingsGoal>, defaultCode: String): List<Money> {
    val byId = goals.associateBy { it.id }
    val primary = Money.of(defaultCode)
    val found = deposits.map { it.money(byId, defaultCode) }.distinct()
    if (found.isEmpty()) return listOf(primary)
    return found.sortedBy { if (it == primary) 0 else 1 }
}

data class MonthBar(val month: Int, val amount: Double, val count: Int) {
    fun meetsTarget(target: Double) = target > 0.0 && amount >= target
}

/** One point of "Así crece tu ahorro": the running total after a deposit (or after a month). */
data class GrowthPoint(val total: Double, val year: Int, val month: Int, val day: Int?)

data class YearProgress(
    val bars: List<MonthBar>,
    val total: Double,
    /** Total / months with at least one deposit; 0 when there are none (never divides by zero). */
    val averagePerActiveMonth: Double,
    val monthsMeetingTarget: Int,
    val growth: List<GrowthPoint>,
    val growthGroupedByMonth: Boolean
)

const val MAX_GROWTH_POINTS = 12

private val depositOrder = compareBy<SavingsDeposit>({ it.year }, { it.month }, { it.day }, { it.createdAtMillis })

fun yearProgress(yearDeposits: List<SavingsDeposit>, monthlyTarget: Double): YearProgress {
    val bars = (1..12).map { m ->
        val list = yearDeposits.filter { it.month.toInt() == m }
        MonthBar(m, list.sumOf { it.amount }, list.size)
    }
    val total = bars.sumOf { it.amount }
    val active = bars.count { it.count > 0 }
    val sorted = yearDeposits.sortedWith(depositOrder)
    var running = 0.0
    val perDeposit = sorted.map {
        running += it.amount
        GrowthPoint(running, it.year.toInt(), it.month.toInt(), it.day.toInt())
    }
    val grouped = perDeposit.size > MAX_GROWTH_POINTS
    val growth = if (!grouped) perDeposit else {
        // Keep the last point of every month: the total at the end of that month
        perDeposit.groupBy { it.month }.values.map { it.last().copy(day = null) }
    }
    return YearProgress(
        bars = bars,
        total = total,
        averagePerActiveMonth = if (active > 0) total / active else 0.0,
        monthsMeetingTarget = bars.count { it.meetsTarget(monthlyTarget) },
        growth = growth,
        growthGroupedByMonth = grouped
    )
}

/** Which growth points show their amount and date without being tapped. */
fun growthLabelsAlwaysShown(count: Int): Set<Int> =
    if (count <= 4) (0 until count).toSet() else setOf(0, count - 1)
