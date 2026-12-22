package com.example

import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.Money
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.depositCurrencies
import com.example.data.growthLabelsAlwaysShown
import com.example.data.yearProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressMathTest {
    private fun dep(amount: Double, m: Int, d: Int, goal: String = "g", y: Int = 2026) =
        SavingsDeposit(id = "$m-$d-$amount", goalId = goal, amount = amount, year = y.toLong(), month = m.toLong(), day = d.toLong())

    @Test fun `no deposits never divides by zero`() {
        val p = yearProgress(emptyList(), 2500.0)
        assertEquals(0.0, p.total, 0.0)
        assertEquals(0.0, p.averagePerActiveMonth, 0.0)
        assertEquals(0, p.monthsMeetingTarget)
        assertTrue(p.growth.isEmpty())
        assertEquals(12, p.bars.size)
    }

    @Test fun `average is total over months with deposits`() {
        val p = yearProgress(listOf(dep(11.62, 12, 21), dep(1.13, 12, 21), dep(20.0, 12, 21)), 2500.0)
        assertEquals(32.75, p.total, 1e-9)
        assertEquals(32.75, p.averagePerActiveMonth, 1e-9)
        assertEquals(3, p.bars[11].count)
        val q = yearProgress(listOf(dep(100.0, 1, 5), dep(300.0, 3, 5)), 0.0)
        assertEquals(200.0, q.averagePerActiveMonth, 1e-9)
    }

    @Test fun `months meeting and exceeding the target`() {
        val p = yearProgress(listOf(dep(2500.0, 1, 1), dep(3200.0, 2, 1), dep(2499.99, 3, 1)), 2500.0)
        assertEquals(2, p.monthsMeetingTarget)
        assertTrue(p.bars[0].meetsTarget(2500.0))
        assertTrue(p.bars[1].meetsTarget(2500.0))
        assertFalse(p.bars[2].meetsTarget(2500.0))
        assertFalse(p.bars[0].meetsTarget(0.0)) // no target → never "met"
    }

    @Test fun `growth is the running total after each deposit in date order`() {
        val p = yearProgress(listOf(dep(20.0, 12, 21), dep(11.62, 12, 3), dep(1.13, 12, 10)), 0.0)
        assertEquals(listOf(11.62, 12.75, 32.75), p.growth.map { Math.round(it.total * 100) / 100.0 })
        assertEquals(3, p.growth.first().day)
        assertFalse(p.growthGroupedByMonth)
    }

    @Test fun `more than 12 deposits are grouped by month`() {
        val deps = (1..13).map { dep(10.0, if (it <= 7) 1 else 2, it) }
        val p = yearProgress(deps, 0.0)
        assertTrue(p.growthGroupedByMonth)
        assertEquals(2, p.growth.size)
        assertEquals(70.0, p.growth[0].total, 1e-9)
        assertEquals(130.0, p.growth[1].total, 1e-9)
        assertEquals(null, p.growth[0].day)
    }

    @Test fun `labels shown without tapping`() {
        assertEquals(setOf(0), growthLabelsAlwaysShown(1))
        assertEquals(setOf(0, 1, 2, 3), growthLabelsAlwaysShown(4))
        assertEquals(setOf(0, 4), growthLabelsAlwaysShown(5))
    }

    @Test fun `currencies of the deposits, profile currency first`() {
        val goals = listOf(
            SavingsGoal(id = "pen", targetAmount = 1.0),
            SavingsGoal(id = "usd", targetAmount = 1.0, currencyCode = "USD"),
            SavingsGoal(id = "bs", targetAmount = 1.0, currencyCode = CUSTOM_CURRENCY_CODE, currencySymbol = "Bs")
        )
        assertEquals(listOf(Money.of("PEN")), depositCurrencies(emptyList(), goals, "PEN"))
        assertEquals(listOf(Money.of("USD")), depositCurrencies(listOf(dep(1.0, 1, 1, "usd")), goals, "PEN"))
        val all = depositCurrencies(listOf(dep(1.0, 1, 1, "bs"), dep(1.0, 1, 1, "pen"), dep(1.0, 1, 1, "gone")), goals, "PEN")
        assertEquals(listOf(Money.of("PEN"), Money.of(CUSTOM_CURRENCY_CODE, "Bs")), all)
    }
}
