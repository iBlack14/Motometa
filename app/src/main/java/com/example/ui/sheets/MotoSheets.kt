package com.example.ui.sheets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.Money
import com.example.data.formatMoney
import com.example.data.formatPercentOneDecimal
import com.example.data.money
import com.example.ui.theme.HomeProgressOrange
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.formatEditableAmount
import com.example.ui.components.DepositRow
import com.example.ui.components.AddPhotoPlaceholder
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.rememberGoalPhoto
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import kotlin.math.ceil

// ===========================================================================
// Motorcycle editor
// ===========================================================================

@Composable
fun MotorcycleEditorSheet(
    userId: String,
    existing: Motorcycle?,
    currencyCode: String = CurrencyOption.PEN.code,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        brand: String,
        model: String,
        year: Long,
        engineCc: Long,
        targetPrice: Double,
        color: String,
        notes: String,
        photoThumbBase64: String?,
        currencyCode: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxYear = remember { Calendar.getInstance().get(Calendar.YEAR) + 2 }

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var yearText by remember(existing) {
        mutableStateOf((existing?.year ?: Calendar.getInstance().get(Calendar.YEAR).toLong()).toString())
    }
    var priceText by remember(existing) {
        mutableStateOf(existing?.targetPrice?.let { formatEditableAmount(it) } ?: "")
    }
    var selectedCurrency by remember(currencyCode) { mutableStateOf(CurrencyOption.fromCode(currencyCode).code) }
    var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingThumbBase64 by remember { mutableStateOf<String?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var showErrors by remember { mutableStateOf(false) }

    val localPhotoFile = remember(userId) { PhotoStorage.getLocalPhotoFile(context, userId) }
    val remoteThumbBitmap = remember(existing?.photoThumbnailBase64) {
        existing?.photoThumbnailBase64?.takeIf { it.isNotBlank() }?.let { PhotoStorage.decodeBase64ToBitmap(it) }
    }
    val hasRealPhoto = previewUri != null || localPhotoFile.exists() || remoteThumbBitmap != null

    val parsedYear = yearText.toLongOrNull()
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val nameError = if (showErrors && name.isBlank()) "Ponle un nombre a tu moto" else null
    val yearError = if (showErrors && (parsedYear == null || parsedYear !in 1950L..maxYear.toLong())) {
        "1950 – $maxYear"
    } else null
    val priceError = if (showErrors && parsedPrice <= 0.0) "Ingresa el precio de la moto" else null
    val hasErrors = listOf(nameError, yearError, priceError).any { it != null }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processingPhoto = true
            photoError = null
            scope.launch {
                val res = PhotoStorage.savePickedPhoto(context, userId, uri)
                processingPhoto = false
                res.onSuccess { processed ->
                    previewUri = Uri.fromFile(File(processed.localPath))
                    pendingThumbBase64 = processed.thumbnailBase64
                }.onFailure { err ->
                    photoError = err.message ?: "No se pudo procesar la foto."
                }
            }
        }
    }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                icon = Icons.Rounded.TwoWheeler,
                title = if (existing == null) "Configura tu moto" else "Editar tu moto",
                subtitle = "La moto que estás ahorrando para tener",
                onClose = onDismiss
            )
        },
        bottomBar = {
            FormError(
                if (showErrors && hasErrors) "Revisa los campos marcados en rojo." else photoError
            )
            SheetPrimaryButton(
                text = if (existing == null) "Guardar mi moto" else "Guardar cambios",
                icon = Icons.Rounded.CheckCircle,
                loading = isSaving,
                enabled = !processingPhoto,
                onClick = {
                    showErrors = true
                    val valid = name.isNotBlank() &&
                        parsedYear != null && parsedYear in 1950L..maxYear.toLong() &&
                        parsedPrice > 0.0
                    if (valid) {
                        val cleanName = name.trim()
                        val fallbackBrand = existing?.brand?.takeIf { it.isNotBlank() } ?: "Moto"
                        val fallbackModel = existing?.model?.takeIf { it.isNotBlank() } ?: cleanName.take(50)
                        val fallbackCc = existing?.engineCc ?: 0L
                        val fallbackColor = existing?.color.orEmpty()
                        onSave(
                            cleanName, fallbackBrand, fallbackModel, parsedYear, fallbackCc,
                            parsedPrice, fallbackColor, notesText.trim(), pendingThumbBase64,
                            selectedCurrency
                        )
                    }
                },
                modifier = Modifier.testTag("save_moto_button")
            )
        }
    ) {
        // Photo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(enabled = !processingPhoto) {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                .testTag("pick_moto_photo_button"),
            contentAlignment = Alignment.Center
        ) {
            val imgModifier = Modifier.fillMaxSize()
            when {
                previewUri != null -> AsyncImage(
                    model = previewUri,
                    contentDescription = "Foto seleccionada de la moto",
                    modifier = imgModifier,
                    contentScale = ContentScale.Crop
                )
                localPhotoFile.exists() -> AsyncImage(
                    model = localPhotoFile,
                    contentDescription = "Foto guardada de la moto",
                    modifier = imgModifier,
                    contentScale = ContentScale.Crop
                )
                remoteThumbBitmap != null -> Image(
                    bitmap = remoteThumbBitmap.asImageBitmap(),
                    contentDescription = "Foto sincronizada de la moto",
                    modifier = imgModifier,
                    contentScale = ContentScale.Crop
                )
                else -> Image(
                    painter = painterResource(id = R.drawable.img_moto_hero),
                    contentDescription = "Foto de referencia",
                    modifier = imgModifier,
                    contentScale = ContentScale.Crop,
                    alpha = 0.55f
                )
            }

            // Bottom gradient so the action pill stays legible over any photo
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.45f)
                        )
                    )
            )

            if (processingPhoto) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(if (hasRealPhoto) Alignment.BottomEnd else Alignment.Center)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (hasRealPhoto) Icons.Rounded.Edit else Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hasRealPhoto) "Cambiar foto" else "Agregar foto de tu moto",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        FormSection(title = "Identidad") {
            MotoTextField(
                value = name,
                onValueChange = { name = it },
                label = "Nombre o apodo",
                placeholder = "Ej. Mi MT-07",
                leadingIcon = Icons.Rounded.TwoWheeler,
                maxLength = 60,
                errorText = nameError,
                capitalization = KeyboardCapitalization.Words,
                modifier = Modifier.testTag("moto_name_input")
            )
            MotoTextField(
                value = yearText,
                onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                label = "Año",
                leadingIcon = Icons.Rounded.CalendarMonth,
                keyboardType = KeyboardType.Number,
                errorText = yearError
            )
        }

        FormSection(title = "Precio objetivo", hint = "Será tu meta principal en el inicio") {
            CurrencySelector(selectedCode = selectedCurrency, onSelect = { selectedCurrency = it })
            AmountInput(
                value = priceText,
                onValueChange = { priceText = it },
                currencyCode = selectedCurrency,
                label = "Precio de la moto",
                errorText = priceError,
                imeAction = ImeAction.Next,
                modifier = Modifier.testTag("moto_price_input")
            )
        }

        FormSection(title = "Notas", hint = "Opcional") {
            MotoTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = "Extras deseados",
                placeholder = "Ej. Slider, escape, maletero…",
                leadingIcon = Icons.Rounded.EditNote,
                singleLine = false,
                minLines = 2,
                maxLength = 300
            )
        }
    }
}

// ===========================================================================
// Deposit sheet
// ===========================================================================

@Composable
fun DepositSheet(
    goals: List<SavingsGoal>,
    preselectedGoalId: String?,
    currencyCode: String,
    isSaving: Boolean,
    userId: String = "",
    motorcycle: Motorcycle? = null,
    initialAmount: String = "",
    initialNote: String = "",
    onDismiss: () -> Unit,
    onCreateGoalRequested: () -> Unit,
    onSave: (goalId: String, amount: Double, year: Int, month: Int, day: Int, note: String) -> Unit
) {
    // With no goal given ("+ Ahorrar"), the user picks one; a single goal is chosen for them.
    var selectedGoalId by remember(preselectedGoalId) {
        mutableStateOf(preselectedGoalId ?: goals.singleOrNull()?.id ?: "")
    }
    var amountText by remember(initialAmount) { mutableStateOf(initialAmount) }
    var dateIso by remember { mutableStateOf(utcMillisToIsoDate(todayUtcMillis())) }
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    var showErrors by remember { mutableStateOf(false) }

    val selectedGoal = goals.firstOrNull { it.id == selectedGoalId }
    val accent = MaterialTheme.colorScheme.primary
    // Amounts use the chosen goal's own currency.
    val goalMoney = selectedGoal?.money(currencyCode) ?: Money.of(currencyCode)
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val amountError = if (showErrors && parsedAmount <= 0.0) "Ingresa un monto mayor a 0" else null

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                icon = Icons.Rounded.Savings,
                title = "Registrar ahorro",
                subtitle = "Suma un aporte a una de tus metas",
                accent = accent,
                onClose = onDismiss
            )
        },
        bottomBar = if (goals.isEmpty()) null else {
            {
                FormError(
                    when {
                        showErrors && selectedGoal == null -> "Elige para qué meta es este ahorro."
                        amountError != null -> amountError
                        else -> null
                    }
                )
                SheetPrimaryButton(
                    text = when {
                        selectedGoal == null -> "Elige una meta"
                        parsedAmount > 0 -> "Guardar ${formatMoney(parsedAmount, goalMoney)}"
                        else -> "Confirmar ahorro"
                    },
                    icon = Icons.Rounded.CheckCircle,
                    loading = isSaving,
                    onClick = {
                        showErrors = true
                        val millis = isoDateToUtcMillis(dateIso) ?: todayUtcMillis()
                        val c = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
                        if (selectedGoal != null && parsedAmount > 0.0) {
                            onSave(
                                selectedGoal.id,
                                parsedAmount,
                                c.get(Calendar.YEAR),
                                c.get(Calendar.MONTH) + 1,
                                c.get(Calendar.DAY_OF_MONTH),
                                noteText.trim()
                            )
                        }
                    },
                    modifier = Modifier.testTag("save_deposit_button")
                )
            }
        }
    ) {
        if (goals.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Text("Aún no tienes metas", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Crea una meta primero para empezar a registrar tus ahorros.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SheetPrimaryButton(
                        text = "Crear mi primera meta",
                        icon = Icons.Rounded.Add,
                        onClick = onCreateGoalRequested
                    )
                }
            }
            return@MotoFormSheet
        }

        FormSection(title = "¿Para qué meta es?") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                goals.sortedBy { it.completed }.forEach { goal ->
                    GoalSelectCard(
                        goal = goal,
                        money = goal.money(currencyCode),
                        selected = goal.id == selectedGoalId,
                        userId = userId,
                        motorcycle = motorcycle,
                        onClick = { selectedGoalId = goal.id }
                    )
                }
            }
        }

        FormSection(title = "Monto") {
            AmountInput(
                value = amountText,
                onValueChange = { amountText = it },
                currencyCode = currencyCode,
                symbolOverride = goalMoney.symbol,
                label = "¿Cuánto ahorraste?",
                accent = accent,
                errorText = amountError,
                supportingText = selectedGoal?.takeIf { !it.completed }?.let {
                    "Faltan ${formatMoney(it.remainingAmount, goalMoney)} para completar esta meta"
                },
                modifier = Modifier.testTag("deposit_amount_input")
            )
            val presets = listOf(50, 100, 250, 500)
            val options = presets.map { p ->
                "+${formatMoney(p.toDouble(), goalMoney)}" to {
                    val next = (amountText.toDoubleOrNull() ?: 0.0) + p
                    amountText = if (next % 1.0 == 0.0) next.toLong().toString() else "%.2f".format(next)
                }
            }.toMutableList()
            selectedGoal?.takeIf { !it.completed && it.remainingAmount > 0 }?.let { g ->
                options += "Completar meta" to {
                    val r = g.remainingAmount
                    amountText = if (r % 1.0 == 0.0) r.toLong().toString() else "%.2f".format(r)
                }
            }
            QuickPickRow(options = options)
        }

        // Live impact preview
        if (selectedGoal != null && parsedAmount > 0.0 && selectedGoal.targetAmount > 0.0) {
            val before = (selectedGoal.progressFraction * 100).toInt()
            val afterFraction = ((selectedGoal.savedAmount + parsedAmount) / selectedGoal.targetAmount).coerceIn(0.0, 1.0)
            val after = (afterFraction * 100).toInt()
            val completes = !selectedGoal.completed && afterFraction >= 1.0
            InfoHint(
                icon = if (completes) Icons.Rounded.Celebration else Icons.Rounded.Insights,
                title = if (completes) "¡Con esto completas la meta!" else "Impacto en tu meta",
                text = "${selectedGoal.title}: $before% → $after%",
                accent = if (completes) MaterialTheme.colorScheme.tertiary else accent
            )
        }

        FormSection(title = "Fecha") {
            DateField(
                isoValue = dateIso,
                onValueChange = { dateIso = it },
                label = "Fecha del aporte",
                allowClear = false
            )
            val todayIso = remember { utcMillisToIsoDate(todayUtcMillis()) }
            val yesterdayIso = remember { utcMillisToIsoDate(todayUtcMillis() - 86_400_000L) }
            QuickPickRow(
                options = listOf("Hoy" to { dateIso = todayIso }, "Ayer" to { dateIso = yesterdayIso }),
                selectedIndex = when (dateIso) {
                    todayIso -> 0
                    yesterdayIso -> 1
                    else -> null
                }
            )
        }

        FormSection(title = "Nota", hint = "Opcional") {
            MotoTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = "Origen del ahorro",
                placeholder = "Ej. Quincena",
                leadingIcon = Icons.Rounded.EditNote,
                maxLength = 180,
                imeAction = ImeAction.Done
            )
            val notes = listOf("Quincena", "Sueldo", "Extra", "Venta", "Regalo")
            QuickPickRow(
                options = notes.map { n -> n to { noteText = n } },
                selectedIndex = notes.indexOf(noteText).takeIf { it >= 0 }
            )
        }
    }
}

@Composable
private fun GoalSelectCard(
    goal: SavingsGoal,
    money: Money,
    selected: Boolean,
    userId: String,
    motorcycle: Motorcycle?,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val photo = rememberGoalPhoto(goal, motorcycle, userId)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("deposit_goal_${goal.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                val photoModifier = Modifier.fillMaxWidth().height(84.dp)
                if (photo != null) {
                    GoalPhotoImage(model = photo, contentDescription = "Foto de ${goal.title}", shape = RoundedCornerShape(12.dp), modifier = photoModifier)
                } else {
                    AddPhotoPlaceholder(onClick = null, shape = RoundedCornerShape(12.dp), label = "Sin foto", modifier = photoModifier)
                }
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Elegida",
                        tint = accent,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).background(Color.White, CircleShape)
                    )
                }
            }
            Text(
                goal.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                minLines = 2
            )
            LinearProgressIndicator(
                progress = { goal.progressFraction },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = HomeProgressOrange,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                if (goal.completed) "¡Meta cumplida!" else "Faltan ${formatMoney(goal.remainingAmount, money)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ===========================================================================
// Goal detail
// ===========================================================================

@Composable
fun GoalDetailSheet(
    goal: SavingsGoal,
    deposits: List<SavingsDeposit>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onAddDeposit: () -> Unit,
    onEditGoal: () -> Unit,
    onDeleteDeposit: (SavingsDeposit) -> Unit,
    userId: String = "",
    motorcycle: Motorcycle? = null
) {
    val goalPhoto = rememberGoalPhoto(goal, motorcycle, userId)
    val money = goal.money(currencyCode)
    val accent = if (goal.completed) MaterialTheme.colorScheme.tertiary else HomeProgressOrange
    var pendingDelete by remember { mutableStateOf<SavingsDeposit?>(null) }
    val daysLeft = goal.targetDate.takeIf { it.isNotBlank() }?.let { daysUntil(it) }
    val monthsLeft = goal.targetDate.takeIf { it.isNotBlank() }?.let { monthsUntil(it) }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        goal.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (goal.completed) {
                        Text("¡Meta cumplida!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
                IconButton(onClick = onEditGoal) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar meta", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            if (!goal.completed) {
                SheetPrimaryButton(
                    text = "Aportar a esta meta",
                    icon = Icons.Rounded.Add,
                    onClick = onAddDeposit
                )
            } else {
                OutlinedButton(
                    onClick = onAddDeposit,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Agregar otro aporte")
                }
            }
        }
    ) {
        // Same photo as in Home and Goals, shown whole (no crop)
        if (goalPhoto != null) {
            GoalPhotoImage(
                model = goalPhoto,
                contentDescription = "Foto de ${goal.title}",
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().height(180.dp)
            )
        } else {
            AddPhotoPlaceholder(
                onClick = onEditGoal,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().height(96.dp)
            )
        }

        // Progress hero
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = accent.copy(alpha = 0.07f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.18f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            if (goal.completed) "META COMPLETADA" else "AHORRADO",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            formatMoney(goal.savedAmount, money),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "de ${formatMoney(goal.targetAmount, money)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        formatPercentOneDecimal(if (goal.targetAmount > 0) goal.savedAmount / goal.targetAmount else 0.0),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = accent
                    )
                }
                LinearProgressIndicator(
                    progress = { goal.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailStat(
                label = "Faltan",
                value = if (goal.completed) "—" else formatMoney(goal.remainingAmount, money),
                modifier = Modifier.weight(1.2f)
            )
            DetailStat(
                label = "Aportes",
                value = deposits.size.toString(),
                modifier = Modifier.weight(0.8f)
            )
            DetailStat(
                label = if (goal.targetDate.isNotBlank()) humanDate(goal.targetDate) else "Fecha",
                value = when {
                    goal.targetDate.isBlank() -> "Sin fecha"
                    daysLeft == null -> "—"
                    daysLeft < 0 -> "Vencida"
                    daysLeft == 0L -> "Hoy"
                    else -> "$daysLeft días"
                },
                valueColor = if (daysLeft != null && daysLeft < 0 && !goal.completed) {
                    MaterialTheme.colorScheme.error
                } else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.2f)
            )
        }

        if (!goal.completed && monthsLeft != null && goal.remainingAmount > 0) {
            InfoHint(
                icon = Icons.Rounded.Insights,
                title = "Para llegar a tiempo",
                text = "Ahorra ~${formatMoney(ceil(goal.remainingAmount / monthsLeft), money)} al mes " +
                    "durante $monthsLeft ${if (monthsLeft == 1) "mes" else "meses"}.",
                accent = accent
            )
        }

        if (goal.notes.isNotBlank()) {
            FormSection(title = "Notas") {
                Text(
                    goal.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        FormSection(title = "Historial de aportes") {
            if (deposits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Aún no hay aportes. ¡Registra el primero!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        deposits.forEach { dep ->
                            DepositRow(
                                deposit = dep,
                                money = money,
                                goal = goal,
                                userId = userId,
                                motorcycle = motorcycle,
                                onDelete = { pendingDelete = dep }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { dep ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("¿Eliminar aporte?") },
            text = { Text("Se quitará el aporte de ${formatMoney(dep.amount, money)} de esta meta.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteDeposit(dep)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun DetailStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ===========================================================================
// Profile & preferences

