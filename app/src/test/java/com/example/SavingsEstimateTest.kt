package com.example

import com.example.data.SavingsDeposit
import com.example.data.SavingsEstimate
import com.example.data.computeSavingsEstimate
import com.example.data.formatCurrency
import com.example.data.formatPercentOneDecimal
import com.example.data.monthsInclusive
import com.example.ui.screens.relativeDepositDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SavingsEstimateTest {

    private fun dep(amount: Double, y: Int, m: Int, d: Int = 1) =
        SavingsDeposit(amount = amount, year = y.toLong(), month = m.toLong(), day = d.toLong())

    @Test
    fun `no deposits never divides by zero`() {
        val e = computeSavingsEstimate(emptyList(), totalTarget = 33_550.0, totalSaved = 0.0, currentYear = 2026, currentMonth = 12)
        assertEquals(SavingsEstimate.NoDeposits, e)
    }

    @Test
    fun `first deposit this month counts as one month`() {
        val e = computeSavingsEstimate(
            listOf(dep(20.0, 2026, 12), dep(1.13, 2026, 12), dep(11.62, 2026, 12)),
            totalTarget = 33_550.0, totalSaved = 32.75, currentYear = 2026, currentMonth = 12
        ) as SavingsEstimate.OnTrack
        assertEquals(32.75, e.monthlyAverage, 0.0001)
        // ceil((33550 - 32.75) / 32.75) = ceil(1023.43) = 1024
        assertEquals(1024, e.monthsLeft)
    }

    @Test
    fun `average uses months since first deposit including current`() {
        // First deposit in Oct -> Oct, Nov, Dec = 3 months; 300 / 3 = 100 per month
        val e = computeSavingsEstimate(
            listOf(dep(200.0, 2026, 10), dep(100.0, 2026, 12)),
            totalTarget = 1_000.0, totalSaved = 300.0, currentYear = 2026, currentMonth = 12
        ) as SavingsEstimate.OnTrack
        assertEquals(100.0, e.monthlyAverage, 0.0001)
        assertEquals(7, e.monthsLeft)
    }

    @Test
    fun `months across years and minimum one`() {
        assertEquals(3, monthsInclusive(2025, 11, 2026, 1))
        assertEquals(1, monthsInclusive(2026, 12, 2026, 12))
        assertEquals(1, monthsInclusive(2027, 1, 2026, 12)) // future-dated deposit still counts as 1
    }

    @Test
    fun `completed goal`() {
        val e = computeSavingsEstimate(listOf(dep(500.0, 2026, 12)), 500.0, 500.0, 2026, 12)
        assertTrue(e is SavingsEstimate.Completed)
    }

    @Test
    fun `deleting a deposit recalculates`() {
        val all = listOf(dep(100.0, 2026, 12), dep(100.0, 2026, 12))
        val before = computeSavingsEstimate(all, 1_000.0, 200.0, 2026, 12) as SavingsEstimate.OnTrack
        val after = computeSavingsEstimate(all.drop(1), 1_000.0, 100.0, 2026, 12) as SavingsEstimate.OnTrack
        assertEquals(4, before.monthsLeft)
        assertEquals(9, after.monthsLeft)
    }

    @Test
    fun `formats soles and percents`() {
        assertEquals("S/ 2,467.25", formatCurrency(2467.25, "PEN"))
        assertEquals("S/ 33,550", formatCurrency(33550.0, "PEN"))
        assertEquals("<0.1%", formatPercentOneDecimal(32.75 / 33_550.0))
        assertEquals("0.1%", formatPercentOneDecimal(0.001))
        assertEquals("0%", formatPercentOneDecimal(0.0))
        assertEquals("12.5%", formatPercentOneDecimal(0.125))
        assertEquals("100%", formatPercentOneDecimal(1.0))
    }

    @Test
    fun `relative dates`() {
        val today = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 22, 15, 30) }
        assertEquals("Hoy, 22 dic", relativeDepositDate(dep(1.0, 2026, 12, 22), today))
        assertEquals("Ayer, 21 dic", relativeDepositDate(dep(1.0, 2026, 12, 21), today))
        assertEquals("18 dic", relativeDepositDate(dep(1.0, 2026, 12, 18), today))
        assertEquals("30 dic 2025", relativeDepositDate(dep(1.0, 2025, 12, 30), today))
    }
}
