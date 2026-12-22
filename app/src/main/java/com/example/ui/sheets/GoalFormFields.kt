package com.example.ui.sheets

import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AmountText
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.LocalDay
import com.example.data.MAX_CUSTOM_SYMBOL_LENGTH
import com.example.data.countdownLabelEs
import com.example.data.longLabelEs
import com.example.data.reformatAmountInput
import com.example.ui.theme.FieldBorder
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeChipTint
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub

private val FieldShape16 = RoundedCornerShape(16.dp)
private val CardShape20 = RoundedCornerShape(20.dp)
private val FieldTextStyle = TextStyle(fontSize = 16.sp, color = TextMain)

/** Thin border that only changes colour on focus (same 1 dp width, so nothing moves). */
private fun Modifier.formBorder(focused: Boolean, shape: RoundedCornerShape) =
    this.border(1.dp, if (focused) HomeActionBlue else FieldBorder, shape)

@Composable
fun FormLabel(text: String, optional: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextMain)
        if (optional) {
            Text(" (opcional)", style = MaterialTheme.typography.titleSmall, color = TextSub)
        }
    }
}

/**
 * Text field with no focus halo: white box, 1 dp border grey → blue on focus, blue cursor, 16 sp text.
 * [maxLength] is enforced, except that an existing longer text may still be shortened.
 */
@Composable
fun GoalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: Dp = 52.dp,
    maxLength: Int? = null,
    showCounterWhileTyping: Boolean = false,
    imeAction: ImeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
    contentDescription: String = placeholder,
    fieldTag: String = "",
    keyboardOptions: KeyboardOptions? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicTextField(
            value = value,
            onValueChange = { next ->
                if (maxLength == null || next.length <= maxLength || next.length < value.length) onValueChange(next)
            },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            textStyle = FieldTextStyle,
            cursorBrush = SolidColor(HomeActionBlue),
            interactionSource = interaction,
            keyboardOptions = keyboardOptions ?: KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = imeAction
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .semantics { this.contentDescription = contentDescription }
                .testTag(fieldTag),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minHeight)
                        .clip(FieldShape16)
                        .background(Color.White)
                        .formBorder(focused, FieldShape16)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                ) {
                    if (value.isEmpty()) Text(placeholder, style = FieldTextStyle.copy(color = TextSub))
                    inner()
                }
            }
        )
        if (showCounterWhileTyping && focused && maxLength != null) {
            Text(
                "${value.length}/$maxLength",
                style = MaterialTheme.typography.bodySmall,
                color = TextSub,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The currencies offered when creating a goal. */
enum class GoalCurrencyChoice(val code: String, val label: String) {
    PEN("PEN", "S/"), USD("USD", "$"), EUR("EUR", "€"), OTHER(CUSTOM_CURRENCY_CODE, "Otra");

    companion object {
        fun fromCode(code: String): GoalCurrencyChoice = entries.firstOrNull { it.code == code } ?: OTHER
    }
}

/**
 * "¿Cuánto necesitas?" card: title + currency selector on top, symbol + big amount below.
 * Only the card border reacts to focus. Changing the currency keeps the number as it is.
 */
@Composable
fun AmountCard(
    amount: AmountText,
    onAmountChange: (AmountText) -> Unit,
    currencyCode: String,
    onCurrencyChange: (String) -> Unit,
    customSymbol: String,
    onCustomSymbolChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val amountInteraction = remember { MutableInteractionSource() }
    val symbolInteraction = remember { MutableInteractionSource() }
    val amountFocused by amountInteraction.collectIsFocusedAsState()
    val symbolFocused by symbolInteraction.collectIsFocusedAsState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape20)
            .background(Color.White)
            .formBorder(amountFocused || symbolFocused, CardShape20)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "¿Cuánto necesitas?",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextMain,
                modifier = Modifier.weight(1f)
            )
            CurrencyPills(currencyCode = currencyCode, onCurrencyChange = onCurrencyChange)
        }
        BigAmountRow(
            amount = amount,
            onAmountChange = onAmountChange,
            currencyCode = currencyCode,
            customSymbol = customSymbol,
            onCustomSymbolChange = onCustomSymbolChange,
            amountInteraction = amountInteraction,
            symbolInteraction = symbolInteraction,
            amountDescription = "Monto que necesitas",
            amountTag = "goal_amount_input"
        )
    }
}

/** S/ · $ · € · Otra. The selected one is blue with white text. */
@Composable
fun CurrencyPills(currencyCode: String, onCurrencyChange: (String) -> Unit, modifier: Modifier = Modifier, tagPrefix: String = "currency_") {
    val choice = GoalCurrencyChoice.fromCode(currencyCode)
    Row(
        modifier = modifier.clip(CircleShape).background(HomeChipTint).padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GoalCurrencyChoice.entries.forEach { option ->
            val selected = option == choice
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .widthIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(if (selected) HomeActionBlue else Color.Transparent)
                    .clickable(role = Role.RadioButton, onClickLabel = "Moneda ${option.label}") {
                        onCurrencyChange(option.code)
                    }
                    .padding(horizontal = 8.dp)
                    .testTag("$tagPrefix${option.name}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else TextMain,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/** Blue symbol (editable when "Otra") + big amount with live commas; the font shrinks so it always fits. */
@Composable
fun BigAmountRow(
    amount: AmountText,
    onAmountChange: (AmountText) -> Unit,
    currencyCode: String,
    customSymbol: String,
    onCustomSymbolChange: (String) -> Unit,
    amountInteraction: MutableInteractionSource,
    symbolInteraction: MutableInteractionSource,
    amountDescription: String,
    amountTag: String,
    maxFontSize: Float = 36f,
    imeAction: ImeAction = ImeAction.Next,
    symbolEditable: Boolean = true
) {
    val choice = GoalCurrencyChoice.fromCode(currencyCode)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val symbolText = if (choice == GoalCurrencyChoice.OTHER) customSymbol else choice.label
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val available = with(density) { maxWidth.toPx() }
        val shown = amount.text.ifEmpty { "0" }
        val fontSize = remember(shown, symbolText, available, maxFontSize) {
            var size = maxFontSize
            while (size > 16f) {
                val style = TextStyle(fontSize = size.sp, fontWeight = FontWeight.Bold)
                val width = measurer.measure("$symbolText  $shown", style).size.width
                if (width <= available * 0.94f) break
                size -= 1f
            }
            size
        }
        val bigStyle = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (choice == GoalCurrencyChoice.OTHER && symbolEditable) {
                BasicTextField(
                    value = customSymbol,
                    onValueChange = { onCustomSymbolChange(it.replace("\n", "").take(MAX_CUSTOM_SYMBOL_LENGTH)) },
                    singleLine = true,
                    textStyle = bigStyle.copy(color = HomeActionBlue),
                    cursorBrush = SolidColor(HomeActionBlue),
                    interactionSource = symbolInteraction,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .width(symbolFieldWidth(customSymbol, bigStyle))
                        .semantics { contentDescription = "Símbolo de tu moneda, máximo 4 caracteres" }
                        .testTag("custom_symbol_input"),
                    decorationBox = { inner ->
                        Box {
                            if (customSymbol.isEmpty()) Text("Bs", style = bigStyle.copy(color = HomeActionBlue.copy(alpha = 0.35f)))
                            inner()
                        }
                    }
                )
            } else {
                Text(symbolText, style = bigStyle.copy(color = HomeActionBlue))
            }
            Box(Modifier.width(10.dp))
            BasicTextField(
                value = TextFieldValue(amount.text, TextRange(amount.cursor)),
                onValueChange = { tfv ->
                    onAmountChange(reformatAmountInput(amount, tfv.text, tfv.selection.end))
                },
                singleLine = true,
                textStyle = bigStyle.copy(color = TextMain),
                cursorBrush = SolidColor(HomeActionBlue),
                interactionSource = amountInteraction,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = amountDescription }
                    .testTag(amountTag),
                decorationBox = { inner ->
                    Box {
                        if (amount.text.isEmpty()) Text("0", style = bigStyle.copy(color = TextSub))
                        inner()
                    }
                }
            )
        }
    }
}

@Composable
private fun symbolFieldWidth(symbol: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val px = measurer.measure(symbol.ifEmpty { "Bs" }, style).size.width
    return with(density) { px.toDp() + 4.dp } // + room for the cursor
}

/** "¿Para cuándo?" button that opens the calendar. */
@Composable
fun GoalDateButton(day: LocalDay?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape20)
            .background(Color.White)
            .formBorder(false, CardShape20)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("goal_date_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(SecondaryButtonBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = HomeActionBlue)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                day?.longLabelEs() ?: "¿Para cuándo?",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextMain
            )
            Text(
                day?.countdownLabelEs() ?: "Opcional, elige una fecha",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSub
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSub)
    }
}
