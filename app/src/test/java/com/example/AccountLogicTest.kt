package com.example

import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.Money
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.ProfileCurrency
import com.example.data.UserProfile
import com.example.data.accountFormMissing
import com.example.data.cleanAccountNumberInput
import com.example.data.cleanPhoneInput
import com.example.data.displayAccountNumber
import com.example.data.formatCurrency
import com.example.data.formatPhone
import com.example.data.isLastEfectibank
import com.example.data.isValidPeruPhone
import com.example.data.showEfectibankCard
import com.example.data.spokenName
import com.example.ui.sheets.monthlyEstimateText
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLogicTest {
    @After fun reset() { ProfileCurrency.customSymbol = "" }

    @Test fun `phone is 9 digits starting with 9, shown 3-3-3, stored as text`() {
        assertEquals("987654321", cleanPhoneInput("987 654 321 55"))
        assertEquals("987 654 321", formatPhone("987654321"))
        assertEquals("987 6", formatPhone("9876"))
        assertTrue(isValidPeruPhone("987654321"))
        assertFalse(isValidPeruPhone("887654321"))
        assertFalse(isValidPeruPhone("98765432"))
    }

    @Test fun `account numbers keep leading zeros, spaces and hyphens`() {
        assertEquals("0011-0123 45", cleanAccountNumberInput("0011-0123 45abc"))
        assertEquals("000 000 000 000", displayAccountNumber(PaymentAccount(type = "EFECTIBANK", accountNumber = " 000 000 000 000 ")))
        assertEquals("999 999 999", displayAccountNumber(PaymentAccount(type = "YAPE", accountNumber = "999999999")))
    }

    @Test fun `button says what is missing`() {
        assertEquals("Escribe tu número de celular", accountFormMissing(PaymentAccountType.YAPE, "", "", false, "PEN", ""))
        assertEquals("El celular tiene 9 dígitos", accountFormMissing(PaymentAccountType.PLIN, "", "9876", false, "PEN", ""))
        assertEquals("El celular empieza en 9", accountFormMissing(PaymentAccountType.PLIN, "", "887654321", false, "PEN", ""))
        assertEquals("Escribe el nombre del banco", accountFormMissing(PaymentAccountType.BANK, "", "123", false, "PEN", ""))
        assertEquals("Escribe tu número de cuenta o sube tu QR", accountFormMissing(PaymentAccountType.EFECTIBANK, "", "", false, "PEN", ""))
        assertEquals("Escribe el símbolo de la moneda", accountFormMissing(PaymentAccountType.EFECTIBANK, "", "123", false, CUSTOM_CURRENCY_CODE, ""))
        // Number OR QR is enough
        assertNull(accountFormMissing(PaymentAccountType.YAPE, "", "987654321", false, "PEN", ""))
        assertNull(accountFormMissing(PaymentAccountType.YAPE, "", "", true, "PEN", ""))
        assertNull(accountFormMissing(PaymentAccountType.BANK, "BCP", "", true, "USD", ""))
    }

    @Test fun `efectibank card only with an account, or when detection is already on`() {
        val yape = PaymentAccount(id = "y", type = "YAPE")
        val efe = PaymentAccount(id = "e", type = "EFECTIBANK")
        assertFalse(showEfectibankCard(emptyList(), detectionOn = false))
        assertFalse(showEfectibankCard(listOf(yape), detectionOn = false))
        assertTrue(showEfectibankCard(listOf(efe), detectionOn = false))
        assertTrue(showEfectibankCard(listOf(yape), detectionOn = true))
        assertTrue(isLastEfectibank(efe, listOf(yape, efe)))
        assertFalse(isLastEfectibank(efe, listOf(efe, efe.copy(id = "e2"))))
        assertFalse(isLastEfectibank(yape, listOf(yape, efe)))
    }

    @Test fun `own main currency uses the profile symbol everywhere`() {
        ProfileCurrency.customSymbol = "Bs"
        assertEquals("Bs 2,500", formatCurrency(2500.0, CUSTOM_CURRENCY_CODE))
        assertEquals(Money(CUSTOM_CURRENCY_CODE, "Bs"), UserProfile(currencyCode = CUSTOM_CURRENCY_CODE, currencySymbol = "Bs").money)
        assertEquals(Money(CUSTOM_CURRENCY_CODE, "Bs"), Money.of(CUSTOM_CURRENCY_CODE))
        assertEquals("soles", Money.of("PEN").spokenName())
        assertEquals("Bs", Money.of(CUSTOM_CURRENCY_CODE, "Bs").spokenName())
    }

    @Test fun `monthly estimate`() {
        assertEquals("Escribe tu meta mensual", monthlyEstimateText(0.0, 33_517.25, true))
        assertEquals("Si cumples este monto, llegas en ~14 meses.", monthlyEstimateText(2_500.0, 33_517.25, true))
        assertEquals("Si cumples este monto, llegas en ~1 mes.", monthlyEstimateText(2_500.0, 100.0, true))
        assertEquals("Crea una meta para saber cuándo llegas.", monthlyEstimateText(2_500.0, 0.0, false))
    }
}
