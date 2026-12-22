package com.example.data

/** Text of the amount field plus where the cursor is. */
data class AmountText(val text: String, val cursor: Int) {
    /** The number typed, or 0 when empty / just ".". */
    val value: Double get() = text.replace(",", "").toDoubleOrNull() ?: 0.0
}

private const val MAX_INTEGER_DIGITS = 9
private const val MAX_DECIMALS = 2

private fun Char.isAmountChar() = isDigit() || this == '.'

/**
 * Re-formats what the user typed with thousands commas ("1650.5" → "1,650.5"), at most 2 decimals
 * and 9 integer digits, keeping the cursor next to the same digit it was next to.
 *
 * A comma typed by the user (single character inserted) is taken as the decimal point, since commas
 * are added automatically.
 */
fun reformatAmountInput(previous: AmountText, typedText: String, typedCursor: Int): AmountText {
    var text = typedText
    val cursor = typedCursor.coerceIn(0, text.length)
    // A single inserted ',' means "decimal point" (some keyboards only offer the comma).
    if (text.length == previous.text.length + 1 && cursor > 0 && text[cursor - 1] == ',' && !previous.text.contains('.')) {
        text = text.substring(0, cursor - 1) + "." + text.substring(cursor)
    }
    // Deleting a comma deletes the digit before it instead (otherwise the comma just comes back).
    if (text.length == previous.text.length - 1 && previous.cursor > 0 &&
        previous.text.getOrNull(previous.cursor - 1) == ',' && cursor == previous.cursor - 1
    ) {
        val before = text.substring(0, cursor)
        val digitIndex = before.indexOfLast { it.isDigit() }
        if (digitIndex >= 0) {
            text = text.removeRange(digitIndex, digitIndex + 1)
            return build(text, digitIndex)
        }
    }
    return build(text, cursor)
}

/** Formats a stored amount for editing ("1650.5" → "1,650.5"), cursor at the end. */
fun amountTextOf(amount: Double): AmountText {
    val raw = formatEditableAmount(amount)
    return build(raw, raw.length).let { it.copy(cursor = it.text.length) }
}

private fun build(text: String, cursor: Int): AmountText {
    val significantBeforeCursor = text.take(cursor.coerceIn(0, text.length)).count { it.isAmountChar() }

    // 1) keep digits and the first dot, within the digit limits
    val kept = StringBuilder()
    var keptBeforeCursor = 0
    var seenDot = false
    var intDigits = 0
    var decimals = 0
    var significantIndex = 0
    for (c in text) {
        if (!c.isAmountChar()) continue
        val accept = when {
            c == '.' -> !seenDot.also { seenDot = true }
            seenDot -> decimals < MAX_DECIMALS
            else -> intDigits < MAX_INTEGER_DIGITS
        }
        if (accept) {
            if (c.isDigit()) { if (seenDot) decimals++ else intDigits++ }
            kept.append(c)
            if (significantIndex < significantBeforeCursor) keptBeforeCursor++
        }
        significantIndex++
    }

    // 2) drop leading zeros of the integer part ("007" → "7", ".5" → "0.5")
    var clean = kept.toString()
    val dot = clean.indexOf('.')
    val intPart = if (dot >= 0) clean.substring(0, dot) else clean
    val trimmed = intPart.trimStart('0')
    val newInt = when {
        trimmed.isNotEmpty() -> trimmed
        intPart.isNotEmpty() || dot >= 0 -> "0"
        else -> ""
    }
    val shift = intPart.length - newInt.length
    clean = newInt + (if (dot >= 0) clean.substring(dot) else "")
    val target = (keptBeforeCursor - shift).coerceIn(0, clean.length)

    // 3) thousands separators
    val intOut = newInt.reversed().chunked(3).joinToString(",").reversed()
    val formatted = intOut + (if (dot >= 0) clean.substring(newInt.length) else "")

    // 4) cursor after the same number of digits/dot
    var seen = 0
    var pos = 0
    while (pos < formatted.length && seen < target) {
        if (formatted[pos].isAmountChar()) seen++
        pos++
    }
    return AmountText(formatted, pos)
}
