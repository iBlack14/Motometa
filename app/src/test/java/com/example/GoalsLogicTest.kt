package com.example

import com.example.data.AmountText
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.LocalDay
import com.example.data.Money
import com.example.data.SavingsGoal
import com.example.data.amountTextOf
import com.example.data.countdownLabelEs
import com.example.data.daysInMonth
import com.example.data.formatMoney
import com.example.data.longLabelEs
import com.example.data.money
import com.example.data.reformatAmountInput
import com.example.data.shortLabelEs
import com.example.data.totalsByCurrency
import com.example.ui.sheets.goalFormMissing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalsLogicTest {

    /** Types [text] one character at a time at the end, like a user would. */
    private fun type(text: String, start: AmountText = AmountText("", 0)): AmountText =
        text.fold(start) { acc, c ->
            val typed = acc.text.substring(0, acc.cursor) + c + acc.text.substring(acc.cursor)
            reformatAmountInput(acc, typed, acc.cursor + 1)
        }

    @Test fun `adds thousands commas while typing`() {
        val r = type("1650")
        assertEquals("1,650", r.text)
        assertEquals(5, r.cursor)
        assertEquals(1650.0, r.value, 0.0)
        assertEquals("31,867.25", type("31867.25").text)
        assertEquals("1,234,567", type("1234567").text)
    }

    @Test fun `max two decimals and nine integer digits`() {
        assertEquals("12.34", type("12.345").text)
        assertEquals("123,456,789", type("1234567890").text)
    }

    @Test fun `comma typed works as decimal point and leading zeros go away`() {
        assertEquals("12.5", type("12,5").text)
        assertEquals("0.5", type(".5").text)
        assertEquals("7", type("007").text)
    }

    @Test fun `cursor stays next to the same digit when typing in the middle`() {
        // "1,650" with the cursor after "1" → type "2" → "12,650", cursor after the 2
        val start = AmountText("1,650", 1)
        val r = reformatAmountInput(start, "12,650", 2)
        assertEquals("12,650", r.text)
        assertEquals(2, r.cursor)
        // "12,650" cursor after "1" → type "0" → "102,650": cursor after "10"
        val r2 = reformatAmountInput(AmountText("12,650", 1), "102,650", 2)
        assertEquals("102,650", r2.text)
        assertEquals(2, r2.cursor)
    }

    @Test fun `deleting a comma deletes the digit before it`() {
        // "1,650" with cursor after the comma; backspace removes the comma → we remove "1"
        val r = reformatAmountInput(AmountText("1,650", 2), "1650", 1)
        assertEquals("650", r.text)
        assertEquals(0, r.cursor)
    }

    @Test fun `editing an existing amount`() {
        assertEquals("1,650.50", amountTextOf(1650.5).text)
        assertEquals("31,900", amountTextOf(31900.0).text)
    }

    @Test fun `money per goal`() {
        assertEquals("S/ 31,867.25", formatMoney(31867.25, Money.of("PEN")))
        assertEquals("$1,650", formatMoney(1650.0, Money.of("USD")))
        assertEquals("1,650 €", formatMoney(1650.0, Money.of("EUR")))
        assertEquals("Bs 1,200.50", formatMoney(1200.5, Money.of(CUSTOM_CURRENCY_CODE, "Bs")))
        // Old goal without currency uses the profile's
        assertEquals(Money.of("PEN"), SavingsGoal(targetAmount = 1.0).money("PEN"))
    }

    @Test fun `totals never mix currencies`() {
        val goals = listOf(
            SavingsGoal(id = "a", targetAmount = 31_900.0, savedAmount = 32.75),
            SavingsGoal(id = "b", targetAmount = 1_650.0, savedAmount = 0.0, currencyCode = "PEN"),
            SavingsGoal(id = "c", targetAmount = 500.0, savedAmount = 100.0, currencyCode = "USD"),
            SavingsGoal(id = "d", targetAmount = 80.0, savedAmount = 80.0, currencyCode = CUSTOM_CURRENCY_CODE, currencySymbol = "Bs")
        )
        val totals = totalsByCurrency(goals, "PEN")
        assertEquals(3, totals.size)
        assertEquals(Money.of("PEN"), totals[0].money)
        assertEquals(33_550.0, totals[0].target, 0.0)
        assertEquals(32.75, totals[0].saved, 0.0)
        assertEquals(400.0, totals.first { it.money.code == "USD" }.remaining, 0.0)
    }

    @Test fun `dates without time zone`() {
        val d = LocalDay(2027, 7, 15)
        assertEquals("15 de julio de 2027", d.longLabelEs())
        assertEquals("15 jul 2027", d.shortLabelEs())
        assertEquals(3, d.dayOfWeekMondayFirst) // jueves
        assertEquals("Es jueves, faltan 205 días", d.countdownLabelEs(LocalDay(2026, 12, 22)))
        assertEquals(d, LocalDay.parseIso("2027-07-15"))
        assertEquals("2027-07-15", d.toIso())
        assertEquals(0L, LocalDay(1970, 1, 1).epochDay)
    }

    @Test fun `february 29 and year change`() {
        assertEquals(29, daysInMonth(2028, 2))
        assertEquals(28, daysInMonth(2027, 2))
        assertEquals(28, daysInMonth(2100, 2))
        assertEquals(29, daysInMonth(2000, 2))
        assertEquals(LocalDay(2028, 2, 29), LocalDay.parseIso("2028-02-29"))
        assertNull(LocalDay.parseIso("2027-02-29"))
        assertEquals(1L, LocalDay(2028, 1, 1).epochDay - LocalDay(2027, 12, 31).epochDay)
        // 2027-03-01 is a Monday
        assertEquals(0, LocalDay(2027, 3, 1).dayOfWeekMondayFirst)
    }

    @Test fun `form says what is missing`() {
        assertEquals("Escribe el nombre de tu meta", goalFormMissing("", 0.0, "PEN", ""))
        assertEquals("Escribe cuánto necesitas", goalFormMissing("Casco", 0.0, "PEN", ""))
        assertEquals("Escribe el símbolo de tu moneda", goalFormMissing("Casco", 10.0, CUSTOM_CURRENCY_CODE, " "))
        assertNull(goalFormMissing("Casco", 10.0, "PEN", ""))
    }
}
