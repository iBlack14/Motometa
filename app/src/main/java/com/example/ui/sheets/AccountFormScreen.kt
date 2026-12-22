package com.example.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.MAX_ACCOUNT_NAME
import com.example.data.MAX_ACCOUNT_NOTE
import com.example.data.MAX_CUSTOM_SYMBOL_LENGTH
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.PaymentQrHelper
import com.example.data.SelectablePaymentTypes
import com.example.data.accountFormMissing
import com.example.data.cleanAccountNumberInput
import com.example.data.cleanPhoneInput
import com.example.data.formatPhone
import com.example.data.isPhoneWallet
import com.example.data.needsName
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomePhotoPlaceholder
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub
import kotlinx.coroutines.launch

/** What the account form returns. The number is kept as text (leading zeros are never lost). */
data class AccountFormResult(
    val type: PaymentAccountType,
    val label: String,
    val holderName: String,
    val accountNumber: String,
    val interbankCode: String,
    val currencyCode: String,
    val currencySymbol: String,
    val notes: String,
    val qrBase64: String
)

private val CardShape = RoundedCornerShape(22.dp)
private val ChipShape = RoundedCornerShape(18.dp)
private val SelectedChipBg = Color(0xFFE1EEF7)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountFormScreen(
    existing: PaymentAccount?,
    defaultCurrencyCode: String,
    defaultCurrencySymbol: String,
    isSaving: Boolean,
    isLastEfectibank: Boolean,
    onDismiss: () -> Unit,
    onSave: (AccountFormResult) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val startType = existing?.typeEnum ?: PaymentAccountType.YAPE
    var type by rememberSaveable { mutableStateOf(startType) }
    var name by rememberSaveable { mutableStateOf(if (existing != null && startType.needsName) existing.label else "") }
    var number by rememberSaveable {
        mutableStateOf(
            existing?.accountNumber?.let { if (startType.isPhoneWallet) cleanPhoneInput(it) else it.trim() }.orEmpty()
        )
    }
    var holder by rememberSaveable { mutableStateOf(existing?.holderName.orEmpty()) }
    var qrBase64 by rememberSaveable { mutableStateOf(existing?.qrBase64.orEmpty()) }
    var currencyCode by rememberSaveable { mutableStateOf(existing?.currencyCode ?: defaultCurrencyCode) }
    var customSymbol by rememberSaveable {
        mutableStateOf(existing?.currencySymbol?.ifBlank { null } ?: if (defaultCurrencyCode == CUSTOM_CURRENCY_CODE) defaultCurrencySymbol else "")
    }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var qrBusy by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            qrBusy = true
            qrError = null
            scope.launch {
                PaymentQrHelper.encodeQrFromUri(context, uri)
                    .onSuccess { qrBase64 = it }
                    .onFailure { qrError = it.message ?: "No se pudo usar esa imagen." }
                qrBusy = false
            }
        }
    }
    fun pickQr() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    val missing = accountFormMissing(type, name, number, qrBase64.isNotBlank(), currencyCode, customSymbol)

    FullScreenPage(
        title = if (existing == null) "Nueva cuenta" else "Editar cuenta",
        onClose = onDismiss,
        closeTag = "account_form_close",
        bottomBar = {
            PageBottomButton(
                text = missing ?: if (existing == null) "Guardar cuenta" else "Guardar cambios",
                enabled = missing == null,
                loading = isSaving,
                onClick = {
                    onSave(
                        AccountFormResult(
                            type = type,
                            label = if (type.needsName) name.trim() else type.defaultLabel,
                            holderName = holder.trim(),
                            accountNumber = number.trim(),
                            interbankCode = existing?.interbankCode.orEmpty(),
                            currencyCode = currencyCode,
                            currencySymbol = if (currencyCode == CUSTOM_CURRENCY_CODE) customSymbol.trim() else "",
                            notes = notes.trim(),
                            qrBase64 = qrBase64
                        )
                    )
                },
                modifier = Modifier.testTag("save_account_button")
            )
        }
    ) {
        FormLabel("¿Dónde recibes el dinero?")
        // All five visible without sliding sideways
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectablePaymentTypes.forEach { option ->
                TypeChip(option, selected = option == type) {
                    if (option != type) {
                        // Changing the type keeps holder, QR, currency and note; only the number format changes
                        number = if (option.isPhoneWallet) cleanPhoneInput(number) else cleanAccountNumberInput(number)
                        type = option
                    }
                }
            }
        }

        if (type.needsName) {
            FormLabel(if (type == PaymentAccountType.BANK) "Nombre del banco" else "Nombre de la cuenta")
            GoalTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = if (type == PaymentAccountType.BANK) "Ej. BCP, Interbank" else "Ej. Mi billetera",
                maxLength = MAX_ACCOUNT_NAME,
                fieldTag = "account_name_input"
            )
        }

        FormLabel(if (type.isPhoneWallet) "Número de celular" else "Número de cuenta o CCI")
        if (type.isPhoneWallet) {
            GoalTextField(
                value = formatPhone(number),
                onValueChange = { number = cleanPhoneInput(it) },
                placeholder = "999 999 999",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                fieldTag = "account_number_input"
            )
        } else {
            GoalTextField(
                value = number,
                onValueChange = { number = cleanAccountNumberInput(it) },
                placeholder = "Números, espacios o guiones",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                fieldTag = "account_number_input"
            )
        }

        FormLabel("Titular", optional = true)
        GoalTextField(value = holder, onValueChange = { holder = it }, placeholder = "Nombre de quien recibe", maxLength = 80, fieldTag = "account_holder_input")

        FormLabel("Código QR", optional = true)
        QrBlock(
            qrBase64 = qrBase64,
            busy = qrBusy,
            error = qrError,
            onPick = ::pickQr,
            onRemove = { qrBase64 = "" }
        )

        Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Moneda", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextMain, modifier = Modifier.weight(1f))
                    CurrencyPills(currencyCode = currencyCode, onCurrencyChange = { currencyCode = it }, tagPrefix = "account_currency_")
                }
                if (currencyCode == CUSTOM_CURRENCY_CODE) {
                    GoalTextField(
                        value = customSymbol,
                        onValueChange = { customSymbol = it.take(MAX_CUSTOM_SYMBOL_LENGTH) },
                        placeholder = "Símbolo, ej. Bs",
                        maxLength = MAX_CUSTOM_SYMBOL_LENGTH,
                        fieldTag = "account_symbol_input"
                    )
                }
            }
        }

        FormLabel("Nota", optional = true)
        GoalTextField(
            value = notes,
            onValueChange = { notes = it },
            placeholder = "Referencia o detalle",
            singleLine = false,
            maxLength = MAX_ACCOUNT_NOTE,
            showCounterWhileTyping = true,
            fieldTag = "account_note_input"
        )

        if (onDelete != null) {
            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_button")
            ) {
                Text("Eliminar cuenta", color = DangerRed, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color.White,
            title = { Text("¿Eliminar esta cuenta?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    buildString {
                        append("Se borran su número, su QR y su nota. Tus metas y aportes no cambian.")
                        if (isLastEfectibank) {
                            append("\n\nEs tu última cuenta de Efectibank: la app dejará de detectar pagos y se desvincularán Gmail y las notificaciones.")
                        }
                    },
                    color = TextSub
                )
            },
            confirmButton = {
                Button(
                    onClick = { confirmDelete = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 44.dp).testTag("confirm_delete_account")
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Cancelar", color = HomeActionBlue) }
            }
        )
    }
}

@Composable
private fun TypeChip(type: PaymentAccountType, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .clip(ChipShape)
            .background(if (selected) SelectedChipBg else Color.White)
            .then(if (selected) Modifier.border(BorderStroke(2.dp, HomeActionBlue), ChipShape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp)
            .testTag("type_${type.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AccountLogo(type, 28.dp)
        Text(type.labelEs, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextMain)
    }
}

@Composable
private fun QrBlock(qrBase64: String, busy: Boolean, error: String?, onPick: () -> Unit, onRemove: () -> Unit) {
    val qr = remember(qrBase64) { qrBase64.takeIf { it.isNotBlank() }?.let { PaymentQrHelper.decodeQrBitmap(it)?.asImageBitmap() } }
    Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (qr != null) Color.White else HomePhotoPlaceholder)
                    .clickable(role = Role.Button, onClick = onPick),
                contentAlignment = Alignment.Center
            ) {
                if (qr != null) {
                    // Whole QR, never cropped
                    Image(qr, contentDescription = "Tu QR", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                } else {
                    Text("Tu QR", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SecondaryButtonText)
                }
            }
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        busy -> "Preparando la imagen…"
                        error != null -> error
                        qr != null -> "Así se verá al compartirlo."
                        else -> "Sube la captura de tu QR para compartirlo rápido."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error != null) DangerRed else TextSub
                )
                if (qr == null) {
                    SecondaryPhotoButton("Elegir imagen", Icons.Rounded.PhotoLibrary, onPick, Modifier.fillMaxWidth().testTag("pick_qr_button"), enabled = !busy)
                } else {
                    SecondaryPhotoButton("Cambiar imagen", Icons.Rounded.PhotoLibrary, onPick, Modifier.fillMaxWidth(), enabled = !busy)
                    OutlinedButton(
                        onClick = onRemove,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("remove_qr_button")
                    ) { Text("Quitar QR", color = DangerRed, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
