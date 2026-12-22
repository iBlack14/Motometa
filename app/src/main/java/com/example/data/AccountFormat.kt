package com.example.data

/** Pure rules for "Nueva cuenta" and "Mis cuentas y QR" (no Android, easy to test). */

const val PHONE_DIGITS = 9
const val MAX_ACCOUNT_NUMBER = 40
const val MAX_ACCOUNT_NOTE = 180
const val MAX_ACCOUNT_NAME = 50

/** The types offered in the form, in order. WALLET is kept only so old accounts still show. */
val SelectablePaymentTypes = listOf(
    PaymentAccountType.YAPE,
    PaymentAccountType.PLIN,
    PaymentAccountType.EFECTIBANK,
    PaymentAccountType.BANK,
    PaymentAccountType.OTHER
)

val PaymentAccountType.isPhoneWallet: Boolean
    get() = this == PaymentAccountType.YAPE || this == PaymentAccountType.PLIN

/** Banco and Otra ask for a name; Yape, Plin and Efectibank already have one. */
val PaymentAccountType.needsName: Boolean
    get() = this == PaymentAccountType.BANK || this == PaymentAccountType.OTHER || this == PaymentAccountType.WALLET

/** Keeps only digits, max 9: what is stored for Yape/Plin (as text, so nothing is lost). */
fun cleanPhoneInput(raw: String): String = raw.filter { it.isDigit() }.take(PHONE_DIGITS)

/** "999999999" → "999 999 999" (also works while typing: "9999" → "999 9"). */
fun formatPhone(digits: String): String =
    digits.chunked(3).joinToString(" ")

fun isValidPeruPhone(digits: String): Boolean =
    digits.length == PHONE_DIGITS && digits.first() == '9'

/** Account numbers / CCI: digits, spaces and hyphens only. Stored as text so leading zeros stay. */
fun cleanAccountNumberInput(raw: String): String =
    raw.filter { it.isDigit() || it == ' ' || it == '-' }.take(MAX_ACCOUNT_NUMBER)

/** What the bottom button says while something is missing; null when it can be saved. */
fun accountFormMissing(
    type: PaymentAccountType,
    name: String,
    number: String,
    hasQr: Boolean,
    currencyCode: String,
    customSymbol: String
): String? {
    if (type.needsName && name.isBlank()) {
        return if (type == PaymentAccountType.BANK) "Escribe el nombre del banco" else "Escribe el nombre de la cuenta"
    }
    val digits = number.filter { it.isDigit() }
    if (type.isPhoneWallet) {
        if (digits.isEmpty() && !hasQr) return "Escribe tu número de celular"
        if (digits.isNotEmpty() && digits.length < PHONE_DIGITS) return "El celular tiene 9 dígitos"
        if (digits.isNotEmpty() && digits.first() != '9') return "El celular empieza en 9"
    } else if (digits.isEmpty() && !hasQr) {
        return "Escribe tu número de cuenta o sube tu QR"
    }
    if (currencyCode == CUSTOM_CURRENCY_CODE && customSymbol.isBlank()) return "Escribe el símbolo de la moneda"
    return null
}

/** How the number is shown on the card: phones grouped 3-3-3, the rest as typed. */
fun displayAccountNumber(account: PaymentAccount): String =
    if (account.typeEnum.isPhoneWallet) formatPhone(cleanPhoneInput(account.accountNumber)) else account.accountNumber.trim()

/** The name shown on the card. */
fun PaymentAccount.displayName(): String =
    if (typeEnum.needsName) label.ifBlank { typeEnum.defaultLabel } else typeEnum.labelEs

fun hasEfectibankAccount(accounts: List<PaymentAccount>): Boolean =
    accounts.any { it.typeEnum == PaymentAccountType.EFECTIBANK }

/**
 * The "Detectar pagos de Efectibank" card shows only with an Efectibank account, or when the
 * detection is already on without one (then it warns, instead of silently turning it off).
 */
fun showEfectibankCard(accounts: List<PaymentAccount>, detectionOn: Boolean): Boolean =
    hasEfectibankAccount(accounts) || detectionOn

/** Deleting this account leaves no Efectibank account: the detection must stop and be unlinked. */
fun isLastEfectibank(account: PaymentAccount, accounts: List<PaymentAccount>): Boolean =
    account.typeEnum == PaymentAccountType.EFECTIBANK &&
        accounts.none { it.id != account.id && it.typeEnum == PaymentAccountType.EFECTIBANK }
