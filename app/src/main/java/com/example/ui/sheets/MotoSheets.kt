package com.example.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.GoalCategory
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.SavingsDeposit
import com.example.data.SavingsGoal
import com.example.data.UserProfile
import com.example.data.formatCurrency
import com.example.ui.components.DepositRow
import com.example.ui.components.accentColor
import com.example.ui.components.icon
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
    var brand by remember(existing) { mutableStateOf(existing?.brand ?: "") }
    var model by remember(existing) { mutableStateOf(existing?.model ?: "") }
    var yearText by remember(existing) {
        mutableStateOf((existing?.year ?: Calendar.getInstance().get(Calendar.YEAR).toLong()).toString())
    }
    var ccText by remember(existing) { mutableStateOf(existing?.engineCc?.takeIf { it > 0 }?.toString() ?: "") }
    var priceText by remember(existing) {
        mutableStateOf(existing?.targetPrice?.takeIf { it > 0 }?.toInt()?.toString() ?: "")
    }
    var selectedCurrency by remember(currencyCode) { mutableStateOf(CurrencyOption.fromCode(currencyCode).code) }
    var colorText by remember(existing) { mutableStateOf(existing?.color ?: "") }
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
    val parsedCc = ccText.toLongOrNull() ?: 0L
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val nameError = if (showErrors && name.isBlank()) "Ponle un nombre a tu moto" else null
    val brandError = if (showErrors && brand.isBlank()) "Requerido" else null
    val modelError = if (showErrors && model.isBlank()) "Requerido" else null
    val yearError = if (showErrors && (parsedYear == null || parsedYear !in 1950L..maxYear.toLong())) {
        "1950 – $maxYear"
    } else null
    val ccError = if (showErrors && parsedCc !in 0L..3500L) "0 – 3500 cc" else null
    val priceError = if (showErrors && parsedPrice <= 0.0) "Ingresa el precio de la moto" else null
    val hasErrors = listOf(nameError, brandError, modelError, yearError, ccError, priceError).any { it != null }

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
                    val valid = name.isNotBlank() && brand.isNotBlank() && model.isNotBlank() &&
                        parsedYear != null && parsedYear in 1950L..maxYear.toLong() &&
                        parsedCc in 0L..3500L && parsedPrice > 0.0
                    if (valid) {
                        onSave(
                            name.trim(), brand.trim(), model.trim(), parsedYear, parsedCc,
                            parsedPrice, colorText.trim(), notesText.trim(), pendingThumbBase64,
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MotoTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = "Marca",
                    placeholder = "Yamaha",
                    maxLength = 40,
                    errorText = brandError,
                    capitalization = KeyboardCapitalization.Words,
                    modifier = Modifier.weight(1f)
                )
                MotoTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = "Modelo",
                    placeholder = "MT-07",
                    maxLength = 50,
                    errorText = modelError,
                    capitalization = KeyboardCapitalization.Characters,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FormSection(title = "Ficha técnica") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MotoTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                    label = "Año",
                    leadingIcon = Icons.Rounded.CalendarMonth,
                    keyboardType = KeyboardType.Number,
                    errorText = yearError,
                    modifier = Modifier.weight(1f)
                )
                MotoTextField(
                    value = ccText,
                    onValueChange = { ccText = it.filter(Char::isDigit).take(4) },
                    label = "Cilindrada",
                    placeholder = "cc",
                    leadingIcon = Icons.Rounded.Speed,
                    keyboardType = KeyboardType.Number,
                    errorText = ccError,
                    modifier = Modifier.weight(1f)
                )
            }
            MotoTextField(
                value = colorText,
                onValueChange = { colorText = it },
                label = "Color",
                placeholder = "Ej. Azul ícono",
                leadingIcon = Icons.Rounded.Palette,
                maxLength = 40,
                capitalization = KeyboardCapitalization.Words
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
// Goal editor
// ===========================================================================

private fun titleSuggestions(category: GoalCategory): List<String> = when (category) {
    GoalCategory.MOTO -> listOf("Inicial de la moto", "Moto nueva", "Cambio de moto")
    GoalCategory.GEAR -> listOf("Casco integral", "Chaqueta", "Guantes", "Botas")
    GoalCategory.ACCESSORIES -> listOf("Maletero", "Soporte celular", "Intercomunicador")
    GoalCategory.EXHAUST -> listOf("Escape deportivo", "Filtro de aire", "Luces LED")
    GoalCategory.MAINTENANCE -> listOf("Llantas nuevas", "Kit de arrastre", "Servicio general")
    GoalCategory.INSURANCE -> listOf("SOAT", "Seguro anual", "Brevete")
    GoalCategory.OTHER -> listOf("Viaje en moto", "Fondo de emergencia")
}

@Composable
fun GoalEditorSheet(
    existing: SavingsGoal?,
    currencyCode: String = CurrencyOption.PEN.code,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: GoalCategory,
        target: Double,
        date: String,
        notes: String,
        currencyCode: String
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum ?: GoalCategory.MOTO) }
    var selectedCurrency by remember(currencyCode) { mutableStateOf(CurrencyOption.fromCode(currencyCode).code) }
    var targetText by remember(existing) {
        mutableStateOf(existing?.targetAmount?.takeIf { it > 0 }?.toInt()?.toString() ?: "")
    }
    var dateText by remember(existing) { mutableStateOf(existing?.targetDate ?: "") }
    var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var showErrors by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val accent = category.accentColor()
    val parsedTarget = targetText.toDoubleOrNull() ?: 0.0
    val titleError = if (showErrors && title.isBlank()) "Dale un nombre a tu meta" else null
    val targetError = if (showErrors && parsedTarget <= 0.0) "Ingresa un monto mayor a 0" else null

    // Live savings plan preview
    val alreadySaved = existing?.savedAmount ?: 0.0
    val remaining = (parsedTarget - alreadySaved).coerceAtLeast(0.0)
    val monthsLeft = monthsUntil(dateText)
    val planText: String? = when {
        parsedTarget <= 0.0 -> null
        remaining <= 0.0 -> "Ya tienes ahorrado el monto completo de esta meta."
        monthsLeft != null -> {
            val perMonth = ceil(remaining / monthsLeft)
            "Ahorra ~${formatCurrency(perMonth, selectedCurrency)} al mes durante " +
                "$monthsLeft ${if (monthsLeft == 1) "mes" else "meses"} para llegar a tiempo."
        }
        else -> "Agrega una fecha objetivo y te diremos cuánto ahorrar cada mes."
    }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                icon = category.icon(),
                title = if (existing == null) "Nueva meta" else "Editar meta",
                subtitle = if (existing == null) "Define qué quieres lograr y cuánto necesitas" else existing.title,
                accent = accent,
                onClose = onDismiss
            )
        },
        bottomBar = {
            FormError(if (showErrors && (titleError != null || targetError != null)) "Completa los campos marcados." else null)
            SheetPrimaryButton(
                text = if (existing == null) "Crear meta" else "Guardar cambios",
                icon = if (existing == null) Icons.Rounded.Flag else Icons.Rounded.CheckCircle,
                loading = isSaving,
                containerColor = MaterialTheme.colorScheme.primary,
                onClick = {
                    showErrors = true
                    if (title.isNotBlank() && parsedTarget > 0.0) {
                        onSave(title.trim(), category, parsedTarget, dateText.trim(), notesText.trim(), selectedCurrency)
                    }
                },
                modifier = Modifier.testTag("save_goal_button")
            )
            if (existing != null && onDelete != null) {
                TextButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Eliminar meta")
                }
            }
        }
    ) {
        FormSection(title = "Categoría") {
            CategoryGrid(selected = category, onSelect = { category = it })
        }

        FormSection(title = "¿Qué quieres lograr?") {
            MotoTextField(
                value = title,
                onValueChange = { title = it },
                label = "Nombre de la meta",
                placeholder = titleSuggestions(category).first(),
                leadingIcon = Icons.Rounded.Flag,
                maxLength = 60,
                errorText = titleError,
                modifier = Modifier.testTag("goal_title_input")
            )
            AnimatedVisibility(visible = existing == null && title.isBlank()) {
                QuickPickRow(options = titleSuggestions(category).map { s -> s to { title = s } })
            }
        }

        FormSection(title = "Monto objetivo") {
            CurrencySelector(selectedCode = selectedCurrency, onSelect = { selectedCurrency = it })
            AmountInput(
                value = targetText,
                onValueChange = { targetText = it },
                currencyCode = selectedCurrency,
                label = "¿Cuánto necesitas?",
                accent = accent,
                errorText = targetError,
                supportingText = if (existing != null && alreadySaved > 0) {
                    "Ya llevas ${formatCurrency(alreadySaved, selectedCurrency)} ahorrado"
                } else null,
                modifier = Modifier.testTag("goal_target_input")
            )
        }

        FormSection(title = "Fecha objetivo", hint = "Opcional · te ayuda a planificar") {
            DateField(
                isoValue = dateText,
                onValueChange = { dateText = it },
                label = "¿Para cuándo?",
                placeholder = "Sin fecha límite",
                futureOnly = true,
                leadingIcon = Icons.Rounded.EventAvailable
            )
            val presets = listOf(3 to "3 meses", 6 to "6 meses", 12 to "1 año", 24 to "2 años")
            val presetDates = remember { presets.map { isoDatePlusMonths(it.first) } }
            QuickPickRow(
                options = presets.mapIndexed { i, (_, label) -> label to { dateText = presetDates[i] } },
                selectedIndex = presetDates.indexOf(dateText).takeIf { it >= 0 }
            )
        }

        if (planText != null) {
            InfoHint(
                icon = Icons.Rounded.Insights,
                title = "Tu plan",
                text = planText,
                accent = accent,
                modifier = Modifier.animateContentSize()
            )
        }

        FormSection(title = "Notas", hint = "Opcional") {
            MotoTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = "Detalles",
                placeholder = "Modelo, tienda, link…",
                leadingIcon = Icons.Rounded.EditNote,
                singleLine = false,
                minLines = 2,
                maxLength = 240
            )
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("¿Eliminar esta meta?") },
            text = { Text("Se borrarán la meta \"${existing?.title}\" y todos sus aportes. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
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
    onDismiss: () -> Unit,
    onCreateGoalRequested: () -> Unit,
    onSave: (goalId: String, amount: Double, year: Int, month: Int, day: Int, note: String) -> Unit
) {
    var selectedGoalId by remember(preselectedGoalId, goals) {
        mutableStateOf(
            preselectedGoalId
                ?: goals.firstOrNull { !it.completed }?.id
                ?: goals.firstOrNull()?.id
                ?: ""
        )
    }
    var amountText by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(utcMillisToIsoDate(todayUtcMillis())) }
    var noteText by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }

    val selectedGoal = goals.firstOrNull { it.id == selectedGoalId }
    val accent = selectedGoal?.categoryEnum?.accentColor() ?: MaterialTheme.colorScheme.primary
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
                        showErrors && selectedGoal == null -> "Selecciona una meta."
                        amountError != null -> amountError
                        else -> null
                    }
                )
                SheetPrimaryButton(
                    text = if (parsedAmount > 0) {
                        "Guardar ${formatCurrency(parsedAmount, currencyCode, showDecimals = parsedAmount % 1.0 != 0.0)}"
                    } else "Confirmar ahorro",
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

        FormSection(title = "¿A qué meta?") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                goals.sortedBy { it.completed }.forEach { goal ->
                    GoalSelectCard(
                        goal = goal,
                        currencyCode = currencyCode,
                        selected = goal.id == selectedGoalId,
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
                label = "¿Cuánto ahorraste?",
                accent = accent,
                errorText = amountError,
                supportingText = selectedGoal?.takeIf { !it.completed }?.let {
                    "Faltan ${formatCurrency(it.remainingAmount, currencyCode)} para completar esta meta"
                },
                modifier = Modifier.testTag("deposit_amount_input")
            )
            val presets = listOf(50, 100, 250, 500)
            val options = presets.map { p ->
                "+${formatCurrency(p.toDouble(), currencyCode)}" to {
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
    currencyCode: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = if (goal.completed) MaterialTheme.colorScheme.tertiary else goal.categoryEnum.accentColor()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("deposit_goal_${goal.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(goal.categoryEnum.icon(), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Seleccionada", tint = accent, modifier = Modifier.size(20.dp))
                } else {
                    Text(
                        "${(goal.progressFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = accent
                    )
                }
            }
            Text(
                goal.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { goal.progressFraction },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                if (goal.completed) "Completada" else "Faltan ${formatCurrency(goal.remainingAmount, currencyCode)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    onDeleteDeposit: (SavingsDeposit) -> Unit
) {
    val category = goal.categoryEnum
    val accent = if (goal.completed) MaterialTheme.colorScheme.tertiary else category.accentColor()
    var pendingDelete by remember { mutableStateOf<SavingsDeposit?>(null) }
    val daysLeft = goal.targetDate.takeIf { it.isNotBlank() }?.let { daysUntil(it) }
    val monthsLeft = goal.targetDate.takeIf { it.isNotBlank() }?.let { monthsUntil(it) }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SheetHeader(
                        icon = if (goal.completed) Icons.Rounded.CheckCircle else category.icon(),
                        title = goal.title,
                        subtitle = category.labelEs,
                        accent = accent
                    )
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
                            formatCurrency(goal.savedAmount, currencyCode),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "de ${formatCurrency(goal.targetAmount, currencyCode)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${(goal.progressFraction * 100).toInt()}%",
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
                value = if (goal.completed) "—" else formatCurrency(goal.remainingAmount, currencyCode),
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
                text = "Ahorra ~${formatCurrency(ceil(goal.remainingAmount / monthsLeft), currencyCode)} al mes " +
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
                                currencyCode = currencyCode,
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
            text = { Text("Se quitará el aporte de ${formatCurrency(dep.amount, currencyCode)} de esta meta.") },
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
// ===========================================================================

@Composable
fun ProfileSettingsSheet(
    userEmail: String?,
    userName: String?,
    profile: UserProfile,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSavePreferences: (monthlyTarget: Double, currencyCode: String) -> Unit,
    onEditMotorcycle: () -> Unit,
    onSignOut: () -> Unit
) {
    var monthlyText by remember(profile) {
        mutableStateOf(profile.monthlyTarget.takeIf { it > 0 }?.toLong()?.toString() ?: "")
    }
    var currencyCode by remember(profile) { mutableStateOf(profile.currencyCode) }
    var showErrors by remember { mutableStateOf(false) }

    val parsed = monthlyText.toDoubleOrNull() ?: 0.0
    val monthlyError = if (showErrors && parsed <= 0.0) "Ingresa una meta mensual mayor a 0" else null
    val displayName = userName?.takeIf { it.isNotBlank() } ?: "Mi cuenta"
    val initial = (userName?.firstOrNull() ?: userEmail?.firstOrNull() ?: 'M').uppercaseChar()
    val hasChanges = parsed != profile.monthlyTarget || currencyCode != profile.currencyCode

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        initial.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        displayName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Sincronizado en la nube",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        bottomBar = {
            SheetPrimaryButton(
                text = "Guardar preferencias",
                icon = Icons.Rounded.CheckCircle,
                loading = isSaving,
                enabled = hasChanges,
                onClick = {
                    showErrors = true
                    if (parsed > 0.0) onSavePreferences(parsed, currencyCode)
                }
            )
        }
    ) {
        FormSection(title = "Moneda", hint = "Se usa en toda la app") {
            CurrencySelector(selectedCode = currencyCode, onSelect = { currencyCode = it })
        }

        FormSection(title = "Meta mensual", hint = "Cuánto quieres ahorrar cada mes") {
            AmountInput(
                value = monthlyText,
                onValueChange = { monthlyText = it },
                currencyCode = currencyCode,
                label = "Ahorro mensual",
                errorText = monthlyError,
                modifier = Modifier.testTag("monthly_target_input")
            )
            val presets = listOf(300, 500, 800, 1000, 1500)
            QuickPickRow(
                options = presets.map { p -> formatCurrency(p.toDouble(), currencyCode) to { monthlyText = p.toString() } },
                selectedIndex = presets.indexOfFirst { it.toDouble() == parsed }.takeIf { it >= 0 }
            )
        }

        FormSection(title = "Tu garaje") {
            SettingsRow(
                icon = Icons.Rounded.TwoWheeler,
                title = "Mi moto",
                subtitle = "Editar foto, ficha y precio",
                onClick = onEditMotorcycle
            )
        }

        FormSection(title = "Sesión") {
            SettingsRow(
                icon = Icons.AutoMirrored.Rounded.Logout,
                title = "Cerrar sesión",
                subtitle = null,
                tint = MaterialTheme.colorScheme.error,
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            )
        }
    }
}

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
