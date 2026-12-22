package com.example.ui.sheets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.data.AmountText
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.GoalPhotoChange
import com.example.data.LocalDay
import com.example.data.Money
import com.example.data.Motorcycle
import com.example.data.SavingsGoal
import com.example.data.amountTextOf
import com.example.data.formatMoney
import com.example.data.money
import com.example.ui.components.AddPhotoPlaceholder
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.isMotoGoal
import com.example.ui.components.rememberGoalPhoto
import com.example.ui.theme.DisabledButtonBg
import com.example.ui.theme.FormBackground
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeChipTint
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub

const val MAX_GOAL_TITLE = 40
const val MAX_GOAL_NOTES = 240

/** Everything the form hands back when saved. */
data class GoalFormResult(
    val title: String,
    val amount: Double,
    val targetDateIso: String,
    val notes: String,
    val currencyCode: String,
    val currencySymbol: String,
    val photoChange: GoalPhotoChange
)

/** What is still missing, in the order the user fills the form; null when ready. */
fun goalFormMissing(title: String, amount: Double, currencyCode: String, customSymbol: String): String? = when {
    title.isBlank() -> "Escribe el nombre de tu meta"
    amount <= 0.0 -> "Escribe cuánto necesitas"
    currencyCode == CUSTOM_CURRENCY_CODE && customSymbol.isBlank() -> "Escribe el símbolo de tu moneda"
    else -> null
}

/**
 * Full-screen "Nueva meta" / "Editar meta" form. The save button stays fixed at the bottom, above the
 * keyboard and the system bar. Closing with changes asks first.
 */
@Composable
fun GoalFormScreen(
    existing: SavingsGoal?,
    defaultCurrencyCode: String,
    userId: String,
    motorcycle: Motorcycle?,
    isSaving: Boolean,
    existingDepositsCount: Int,
    existingDepositsTotal: String?,
    onDismiss: () -> Unit,
    onSave: (GoalFormResult) -> Unit,
    onDelete: (() -> Unit)?,
    onEditMotoPhoto: (() -> Unit)?
) {
    val initialMoney = existing?.money(defaultCurrencyCode) ?: Money.of(defaultCurrencyCode)
    val initialCode = GoalCurrencyChoice.fromCode(initialMoney.code).code
    // A goal in a currency the selector does not list (e.g. an old "MXN" goal) shows as "Otra" with its symbol.
    val initialSymbol = if (initialCode == CUSTOM_CURRENCY_CODE) initialMoney.symbol else ""
    val initialAmount = existing?.targetAmount?.let { amountTextOf(it) } ?: AmountText("", 0)

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amount by remember(existing) { mutableStateOf(initialAmount) }
    var currencyCode by remember(existing) { mutableStateOf(initialCode) }
    var customSymbol by remember(existing) { mutableStateOf(initialSymbol) }
    var date by remember(existing) { mutableStateOf(existing?.targetDate?.let { LocalDay.parseIso(it) }) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var photoChange by remember(existing) { mutableStateOf<GoalPhotoChange>(GoalPhotoChange.Keep) }
    var showCalendar by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val dirty = title != (existing?.title ?: "") ||
        amount.value != (existing?.targetAmount ?: 0.0) ||
        currencyCode != initialCode ||
        customSymbol != initialSymbol ||
        date?.toIso().orEmpty() != (existing?.targetDate?.let { LocalDay.parseIso(it)?.toIso() } ?: "") ||
        notes != (existing?.notes ?: "") ||
        photoChange != GoalPhotoChange.Keep

    val requestClose = { if (dirty) confirmDiscard = true else onDismiss() }
    val missing = goalFormMissing(title, amount.value, currencyCode, customSymbol)
    val money = Money.of(currencyCode, customSymbol)

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Let the keyboard resize the window so the bottom button stays visible on every Android version.
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        Box(modifier = Modifier.fillMaxSize().background(FormBackground)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .testTag("goal_form")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (existing == null) "Nueva meta" else "Editar meta",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextMain,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = requestClose,
                        colors = IconButtonDefaults.iconButtonColors(containerColor = HomeChipTint, contentColor = TextMain),
                        modifier = Modifier.size(48.dp).testTag("goal_form_close")
                    ) { Icon(Icons.Rounded.Close, contentDescription = "Cerrar") }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (existing != null && isMotoGoal(existing, motorcycle)) {
                        MotoGoalPhotoBlock(existing, motorcycle, userId, onEditMotoPhoto)
                    } else {
                        GoalPhotoPicker(
                            currentPhoto = existing?.let { rememberGoalPhoto(it, motorcycle, userId) },
                            change = photoChange,
                            onChange = { photoChange = it }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormLabel("¿Qué quieres lograr?")
                        GoalTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "Escribe el nombre",
                            maxLength = MAX_GOAL_TITLE,
                            fieldTag = "goal_title_input"
                        )
                    }

                    AmountCard(
                        amount = amount,
                        onAmountChange = { amount = it },
                        currencyCode = currencyCode,
                        onCurrencyChange = { currencyCode = it },
                        customSymbol = customSymbol,
                        onCustomSymbolChange = { customSymbol = it }
                    )

                    GoalDateButton(day = date, onClick = { showCalendar = true })

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FormLabel("Notas", optional = true)
                        GoalTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            placeholder = "Tienda, talla, color…",
                            singleLine = false,
                            minHeight = 96.dp,
                            maxLength = MAX_GOAL_NOTES,
                            showCounterWhileTyping = true,
                            imeAction = ImeAction.Default,
                            fieldTag = "goal_notes_input"
                        )
                    }

                    if (existing != null && onDelete != null) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_goal_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Eliminar meta", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }

                // Fixed bottom button: always visible, says what is missing.
                HorizontalDivider(color = Color(0xFFDCE6EE))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FormBackground)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            if (missing == null && !isSaving) {
                                onSave(
                                    GoalFormResult(
                                        title = title.trim(),
                                        amount = amount.value,
                                        targetDateIso = date?.toIso().orEmpty(),
                                        notes = notes.trim(),
                                        currencyCode = currencyCode,
                                        currencySymbol = if (currencyCode == CUSTOM_CURRENCY_CODE) customSymbol.trim() else "",
                                        photoChange = photoChange
                                    )
                                )
                            }
                        },
                        enabled = missing == null && !isSaving,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HomeActionBlue, contentColor = Color.White,
                            disabledContainerColor = DisabledButtonBg, disabledContentColor = TextSub
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("save_goal_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(color = TextSub, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                text = missing ?: if (existing == null) "Crear meta de ${formatMoney(amount.value, money)}" else "Guardar cambios",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            MonthCalendarPanel(
                visible = showCalendar,
                initial = date,
                onDismiss = { showCalendar = false },
                onConfirm = { picked ->
                    date = picked
                    showCalendar = false
                }
            )
        }

        if (confirmDiscard) {
            AlertDialog(
                onDismissRequest = { confirmDiscard = false },
                title = { Text("¿Descartar cambios?") },
                text = { Text("Lo que escribiste en esta meta no se guardará.") },
                confirmButton = {
                    TextButton(onClick = { confirmDiscard = false; onDismiss() }) { Text("Descartar") }
                },
                dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Seguir editando") } }
            )
        }
        if (confirmDelete && existing != null && onDelete != null) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("¿Eliminar \"${existing.title}\"?") },
                text = {
                    Text(
                        if (existingDepositsCount > 0) {
                            "También se borrarán sus $existingDepositsCount " +
                                (if (existingDepositsCount == 1) "aporte" else "aportes") +
                                (existingDepositsTotal?.let { " ($it en total)" } ?: "") +
                                " y dejarán de contar en tu avance. No se puede deshacer."
                        } else {
                            "Esta meta no tiene aportes. No se puede deshacer."
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { confirmDelete = false; onDelete() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Eliminar") }
                },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
            )
        }
    }
}

/** The moto goal shows the moto's own photo; it is changed from the moto's form. */
@Composable
private fun MotoGoalPhotoBlock(goal: SavingsGoal, motorcycle: Motorcycle?, userId: String, onEditMotoPhoto: (() -> Unit)?) {
    val photo = rememberGoalPhoto(goal, motorcycle, userId)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val boxModifier = Modifier.fillMaxWidth().height(142.dp)
        if (photo != null) {
            GoalPhotoImage(model = photo, contentDescription = "Foto de tu moto", shape = RoundedCornerShape(20.dp), modifier = boxModifier)
        } else {
            AddPhotoPlaceholder(onClick = onEditMotoPhoto, shape = RoundedCornerShape(20.dp), label = "Foto de tu moto", modifier = boxModifier)
        }
        if (onEditMotoPhoto != null) {
            SecondaryPhotoButton(
                label = if (photo != null) "Cambiar foto de la moto" else "Agregar foto de la moto",
                icon = Icons.Rounded.PhotoCamera,
                onClick = onEditMotoPhoto,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text("Es la misma foto de tu moto en Inicio.", style = MaterialTheme.typography.bodySmall, color = TextSub)
    }
}
