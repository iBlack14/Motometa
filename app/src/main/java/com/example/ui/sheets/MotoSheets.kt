package com.example.ui.sheets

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import com.example.data.monthFullName
import com.example.ui.components.DepositRow
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotorcycleEditorSheet(
    userId: String,
    existing: Motorcycle?,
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
        photoThumbBase64: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var brand by remember(existing) { mutableStateOf(existing?.brand ?: "") }
    var model by remember(existing) { mutableStateOf(existing?.model ?: "") }
    var yearText by remember(existing) { mutableStateOf((existing?.year ?: 2026L).toString()) }
    var ccText by remember(existing) { mutableStateOf(existing?.engineCc?.takeIf { it > 0 }?.toString() ?: "") }
    var priceText by remember(existing) { mutableStateOf(existing?.targetPrice?.takeIf { it > 0 }?.toInt()?.toString() ?: "") }
    var colorText by remember(existing) { mutableStateOf(existing?.color ?: "") }
    var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingThumbBase64 by remember { mutableStateOf<String?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val localPhotoFile = remember(userId) { PhotoStorage.getLocalPhotoFile(context, userId) }
    val remoteThumbBitmap = remember(existing?.photoThumbnailBase64) {
        existing?.photoThumbnailBase64?.let { PhotoStorage.decodeBase64ToBitmap(it) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processingPhoto = true
            validationError = null
            scope.launch {
                val res = PhotoStorage.savePickedPhoto(context, userId, uri)
                processingPhoto = false
                res.onSuccess { processed ->
                    previewUri = Uri.fromFile(File(processed.localPath))
                    pendingThumbBase64 = processed.thumbnailBase64
                }.onFailure { err ->
                    validationError = err.message ?: "No se pudo procesar la foto."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Configura tu moto" else "Editar detalles de tu moto",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Photo picker banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = !processingPhoto) {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("pick_moto_photo_button"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    previewUri != null -> AsyncImage(
                        model = previewUri,
                        contentDescription = "Foto seleccionada de la moto",
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                        contentScale = ContentScale.Crop
                    )
                    localPhotoFile.exists() -> AsyncImage(
                        model = localPhotoFile,
                        contentDescription = "Foto guardada de la moto",
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                        contentScale = ContentScale.Crop
                    )
                    remoteThumbBitmap != null -> Image(
                        bitmap = remoteThumbBitmap.asImageBitmap(),
                        contentDescription = "Foto sincronizada de la moto",
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                        contentScale = ContentScale.Crop
                    )
                    else -> Image(
                        painter = painterResource(id = R.drawable.img_moto_hero),
                        contentDescription = "Foto de referencia",
                        modifier = Modifier.fillMaxWidth().height(176.dp),
                        contentScale = ContentScale.Crop
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (processingPhoto) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Elegir foto de la galería",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Nombre o apodo (ej. Mi MT-07)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("moto_name_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it.take(40) },
                    label = { Text("Marca") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it.take(50) },
                    label = { Text("Modelo") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Año") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = ccText,
                    onValueChange = { ccText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Cilindrada (cc)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(11) },
                    label = { Text("Precio meta") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1.2f).testTag("moto_price_input")
                )
                OutlinedTextField(
                    value = colorText,
                    onValueChange = { colorText = it.take(40) },
                    label = { Text("Color") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it.take(300) },
                label = { Text("Notas o extras deseados") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            validationError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val parsedYear = yearText.toLongOrNull() ?: 2026L
                    val parsedCc = ccText.toLongOrNull() ?: 0L
                    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
                    when {
                        name.isBlank() || brand.isBlank() || model.isBlank() ->
                            validationError = "Completa nombre, marca y modelo."
                        parsedYear !in 1950L..2035L ->
                            validationError = "Ingresa un año entre 1950 y 2035."
                        parsedCc !in 0L..3500L ->
                            validationError = "Cilindrada inválida (0 a 3500 cc)."
                        parsedPrice <= 0.0 ->
                            validationError = "Ingresa un precio meta mayor a 0."
                        else -> {
                            validationError = null
                            onSave(
                                name, brand, model, parsedYear, parsedCc,
                                parsedPrice, colorText, notesText, pendingThumbBase64
                            )
                        }
                    }
                },
                enabled = !isSaving && !processingPhoto,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_moto_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Guardar mi moto")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditorSheet(
    existing: SavingsGoal?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, category: GoalCategory, target: Double, date: String, notes: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum ?: GoalCategory.MOTO) }
    var targetText by remember(existing) {
        mutableStateOf(existing?.targetAmount?.takeIf { it > 0 }?.toInt()?.toString() ?: "")
    }
    var dateText by remember(existing) { mutableStateOf(existing?.targetDate ?: "") }
    var notesText by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Nueva meta de ahorro" else "Editar meta",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(60) },
                label = { Text("Título (ej. Enganche moto, Casco integral)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("goal_title_input")
            )

            Text(
                text = "Categoría",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalCategory.entries.forEach { cat ->
                    val selected = category == cat
                    FilterChip(
                        selected = selected,
                        onClick = { category = cat },
                        label = { Text(cat.labelEs) },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.accentColor().copy(alpha = 0.12f),
                            selectedLabelColor = cat.accentColor(),
                            selectedLeadingIconColor = cat.accentColor()
                        )
                    )
                }
            }

            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(11) },
                label = { Text("Monto objetivo") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("goal_target_input")
            )

            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it.take(10) },
                label = { Text("Fecha objetivo opcional (AAAA-MM-DD)") },
                placeholder = { Text("2027-06-30") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it.take(240) },
                label = { Text("Notas") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            errorMsg?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val parsed = targetText.toDoubleOrNull() ?: 0.0
                    val cleanDate = dateText.trim()
                    when {
                        title.isBlank() -> errorMsg = "Ingresa un título para tu meta."
                        parsed <= 0.0 -> errorMsg = "Ingresa un monto objetivo mayor a 0."
                        cleanDate.isNotEmpty() && !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) ->
                            errorMsg = "Usa el formato de fecha AAAA-MM-DD."
                        else -> {
                            errorMsg = null
                            onSave(title, category, parsed, cleanDate, notesText)
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_goal_button")
            ) {
                Text(if (existing == null) "Crear meta" else "Guardar cambios")
            }

            if (existing != null && onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Eliminar meta y sus aportes")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nowCal = remember { Calendar.getInstance() }

    var selectedGoalId by remember(preselectedGoalId, goals) {
        mutableStateOf(preselectedGoalId ?: goals.firstOrNull()?.id ?: "")
    }
    var amountText by remember { mutableStateOf("") }
    var selectedYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
    val selectedDay = remember { nowCal.get(Calendar.DAY_OF_MONTH) }
    var noteText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Registrar ahorro",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (goals.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.TwoWheeler,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            "Primero crea una meta de ahorro para registrar aportes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onCreateGoalRequested) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Crear primera meta")
                        }
                    }
                }
            } else {
                Text(
                    text = "Selecciona meta",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    goals.forEach { goal ->
                        FilterChip(
                            selected = selectedGoalId == goal.id,
                            onClick = { selectedGoalId = goal.id },
                            label = { Text(goal.title) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(11) },
                    label = { Text("Monto a ahorrar ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("deposit_amount_input")
                )

                // Quick amount chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(50, 100, 250, 500, 1000).forEach { preset ->
                        OutlinedButton(
                            onClick = { amountText = preset.toString() },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text("+${formatCurrency(preset.toDouble(), currencyCode)}")
                        }
                    }
                }

                // Month selector for backfilling or planning monthly progress
                Text(
                    text = "Mes del aporte",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..12).forEach { month ->
                        FilterChip(
                            selected = selectedMonth == month,
                            onClick = { selectedMonth = month },
                            label = { Text(monthFullName(month).take(3)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val curY = nowCal.get(Calendar.YEAR)
                    listOf(curY - 1, curY, curY + 1).forEach { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = { selectedYear = yr },
                            label = { Text(yr.toString()) }
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(180) },
                    label = { Text("Nota opcional (ej. Quincena, extra)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        val parsed = amountText.toDoubleOrNull() ?: 0.0
                        when {
                            selectedGoalId.isBlank() -> errorMsg = "Selecciona una meta."
                            parsed <= 0.0 -> errorMsg = "Ingresa un monto mayor a 0."
                            else -> {
                                errorMsg = null
                                onSave(selectedGoalId, parsed, selectedYear, selectedMonth, selectedDay, noteText)
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_deposit_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Confirmar ahorro")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = goal.categoryEnum.accentColor()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(goal.categoryEnum.icon(), contentDescription = null, tint = accent)
                    }
                    Column {
                        Text(goal.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            goal.categoryEnum.labelEs,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                }
                TextButton(onClick = onEditGoal) { Text("Editar") }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        formatCurrency(goal.savedAmount, currencyCode),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "de ${formatCurrency(goal.targetAmount, currencyCode)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Bottom)
                    )
                }
                LinearProgressIndicator(
                    progress = { goal.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
                    color = if (goal.completed) MaterialTheme.colorScheme.tertiary else accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            Button(
                onClick = onAddDeposit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Aportar a esta meta")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Historial de aportes (${deposits.size})",
                style = MaterialTheme.typography.titleMedium
            )
            if (deposits.isEmpty()) {
                Text(
                    text = "Aún no tienes aportes registrados en esta meta.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                deposits.forEach { dep ->
                    DepositRow(
                        deposit = dep,
                        currencyCode = currencyCode,
                        onDelete = { onDeleteDeposit(dep) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    userEmail: String?,
    userName: String?,
    profile: UserProfile,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSavePreferences: (monthlyTarget: Double, currencyCode: String) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onChangePassword: (
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onEditMotorcycle: () -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameText by remember(userName) { mutableStateOf(userName ?: "") }
    var monthlyText by remember(profile) { mutableStateOf(profile.monthlyTarget.toInt().toString()) }
    var currencyCode by remember(profile) { mutableStateOf(profile.currencyCode) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showPasswordSection by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Cuenta y preferencias", style = MaterialTheme.typography.headlineSmall)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it.take(60) },
                            label = { Text("Nombre de piloto") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (nameText.trim().length >= 2) {
                                    onUpdateDisplayName(nameText.trim())
                                }
                            },
                            enabled = !isSaving && nameText.trim().length >= 2 && nameText.trim() != (userName ?: "")
                        ) {
                            Text("OK")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = monthlyText,
                onValueChange = { monthlyText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(11) },
                label = { Text("Meta de ahorro mensual") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("monthly_target_input")
            )

            Text(
                text = "Moneda",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CurrencyOption.entries.forEach { opt ->
                    FilterChip(
                        selected = currencyCode == opt.code,
                        onClick = { currencyCode = opt.code },
                        label = { Text(opt.labelEs) }
                    )
                }
            }

            errorMsg?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val parsed = monthlyText.toDoubleOrNull() ?: 0.0
                    if (parsed <= 0.0) {
                        errorMsg = "Ingresa una meta mensual mayor a 0."
                    } else {
                        errorMsg = null
                        onSavePreferences(parsed, currencyCode)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) {
                Text("Guardar preferencias")
            }

            OutlinedButton(
                onClick = onEditMotorcycle,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.TwoWheeler, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Editar foto y datos de mi moto")
            }

            OutlinedButton(
                onClick = {
                    showPasswordSection = !showPasswordSection
                    passwordError = null
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("toggle_change_password")
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(if (showPasswordSection) "Ocultar cambio de contraseña" else "Cambiar contraseña")
            }

            if (showPasswordSection) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = currentPassword,
                            onValueChange = { currentPassword = it; passwordError = null },
                            label = { Text("Contraseña actual") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it; passwordError = null },
                            label = { Text("Nueva contraseña (mín. 8)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; passwordError = null },
                            label = { Text("Confirmar nueva contraseña") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        passwordError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = {
                                onChangePassword(currentPassword, newPassword, confirmPassword) { res ->
                                    res.onSuccess {
                                        currentPassword = ""
                                        newPassword = ""
                                        confirmPassword = ""
                                        passwordError = null
                                        showPasswordSection = false
                                    }.onFailure { err ->
                                        passwordError = err.message ?: "No se pudo cambiar la contraseña."
                                    }
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Actualizar contraseña")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            TextButton(
                onClick = onSignOut,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Cerrar sesión")
            }
        }
    }
}

