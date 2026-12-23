package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.data.CUSTOM_CURRENCY_CODE
import com.example.data.MAX_CUSTOM_SYMBOL_LENGTH
import com.example.data.Money
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.UserProfile
import com.example.data.amountTextOf
import com.example.data.formatMoney
import com.example.ui.components.AddPhotoPlaceholder
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.GoalPhotoRevision
import com.example.ui.components.rememberMotoPhoto
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.HomePhotoPlaceholder
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.ceil

private val CardShape = RoundedCornerShape(22.dp)
private val UserCardShape = RoundedCornerShape(28.dp)
val DangerRed = Color(0xFFA61B34)
private val DangerBg = Color(0xFFFBE7EB)
private val DarkButton = Color(0xFF1F2A37)

/** Wait this long after the last keystroke before saving the monthly target. */
const val MONTHLY_SAVE_DELAY_MS = 800L

/** "Si cumples este monto, llegas en ~14 meses." or what to do instead. */
fun monthlyEstimateText(monthly: Double, remaining: Double, hasGoals: Boolean): String = when {
    monthly <= 0.0 -> "Escribe tu meta mensual"
    !hasGoals -> "Crea una meta para saber cuándo llegas."
    remaining <= 0.0 -> "Ya juntaste lo de tus metas."
    else -> {
        val months = ceil(remaining / monthly).toInt().coerceAtLeast(1)
        "Si cumples este monto, llegas en ~$months ${if (months == 1) "mes" else "meses"}."
    }
}

private enum class SaveStatus { IDLE, SAVING, SAVED, FAILED }

@Composable
fun ProfileScreen(
    userId: String,
    userEmail: String?,
    userName: String?,
    userPhotoUrl: String?,
    profile: UserProfile,
    motorcycle: Motorcycle?,
    remainingToGoals: Double,
    hasGoals: Boolean,
    onDismiss: () -> Unit,
    onSaveMonthlyTarget: (Double, (Boolean) -> Unit) -> Unit,
    onChangeCurrency: (code: String, symbol: String, (Boolean) -> Unit) -> Unit,
    onSaveName: (String, (Boolean) -> Unit) -> Unit,
    onEditMotorcycle: () -> Unit,
    onOpenAccounts: () -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember(userName) { mutableStateOf(userName.orEmpty()) }
    var editingIdentity by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var pendingCurrency by remember { mutableStateOf<String?>(null) }

    // --- Monthly target: auto-saved after typing stops ---
    var amount by remember(profile.userId) { mutableStateOf(amountTextOf(profile.monthlyTarget)) }
    var status by remember { mutableStateOf(SaveStatus.IDLE) }
    var retryTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(amount.value, retryTick) {
        val value = amount.value
        if (value <= 0.0 || value == profile.monthlyTarget) return@LaunchedEffect
        delay(MONTHLY_SAVE_DELAY_MS)
        status = SaveStatus.SAVING
        onSaveMonthlyTarget(value) { ok -> status = if (ok) SaveStatus.SAVED else SaveStatus.FAILED }
    }
    LaunchedEffect(status) {
        if (status == SaveStatus.SAVED) {
            delay(1_800)
            status = SaveStatus.IDLE
        }
    }

    FullScreenPage(title = "Mi perfil", onClose = onDismiss, closeTag = "close_profile_button") {
        UserCard(
            userId = userId,
            name = displayName,
            email = userEmail,
            photoUrl = userPhotoUrl,
            onEdit = { editingIdentity = true }
        )
        MotoCard(userId = userId, moto = motorcycle, onClick = onEditMotorcycle)
        NavCard(
            icon = { Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = HomeActionBlue, modifier = Modifier.size(28.dp)) },
            title = "Mis cuentas y QR",
            subtitle = "Para recibir y compartir pagos",
            onClick = onOpenAccounts,
            tag = "open_payment_accounts_button"
        )

        // Currency + monthly target, in one card
        val amountInteraction = remember { MutableInteractionSource() }
        Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Moneda principal",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextMain,
                        modifier = Modifier.weight(1f)
                    )
                    CurrencyPills(
                        currencyCode = profile.currencyCode,
                        tagPrefix = "main_currency_",
                        onCurrencyChange = { code ->
                            // "Otra" again lets the user change their own symbol
                            if (code != profile.currencyCode || code == CUSTOM_CURRENCY_CODE) pendingCurrency = code
                        }
                    )
                }
                HorizontalDivider(color = HomeBackground)
                Text(
                    "¿Cuánto quieres ahorrar al mes?",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextMain
                )
                BigAmountRow(
                    amount = amount,
                    onAmountChange = { amount = it; if (status == SaveStatus.FAILED) status = SaveStatus.IDLE },
                    currencyCode = profile.currencyCode,
                    customSymbol = profile.currencySymbol,
                    onCustomSymbolChange = {},
                    amountInteraction = amountInteraction,
                    symbolInteraction = remember { MutableInteractionSource() },
                    amountDescription = "Cuánto quieres ahorrar al mes",
                    amountTag = "monthly_target_input",
                    maxFontSize = 40f,
                    imeAction = ImeAction.Done,
                    symbolEditable = false
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(HomeBackground)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        monthlyEstimateText(amount.value, remainingToGoals, hasGoals),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSub,
                        modifier = Modifier.testTag("monthly_estimate")
                    )
                }
                SaveStatusRow(status = status, onRetry = { status = SaveStatus.IDLE; retryTick++ })
            }
        }

        // Sign out
        Surface(
            shape = CardShape,
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .clickable(role = Role.Button) { confirmSignOut = true }
                .testTag("sign_out_button")
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(DangerBg),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = DangerRed) }
                Text(
                    "Cerrar sesión",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DangerRed,
                    modifier = Modifier.padding(start = 14.dp)
                )
            }
        }

        Text(
            "MotoMeta v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSub,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = Color.White,
            title = { Text("¿Cerrar sesión?", fontWeight = FontWeight.Bold) },
            text = { Text("Tus metas, aportes y cuentas siguen guardados. Para verlos, vuelve a entrar con la misma cuenta.") },
            confirmButton = {
                Button(
                    onClick = { confirmSignOut = false; onSignOut() },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 44.dp).testTag("confirm_sign_out_button")
                ) { Text("Cerrar sesión") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("Cancelar", color = HomeActionBlue)
                }
            }
        )
    }

    pendingCurrency?.let { code ->
        CurrencyChangeDialog(
            fromProfile = profile,
            toCode = code,
            onDismiss = { pendingCurrency = null },
            onConfirm = { symbol ->
                onChangeCurrency(code, symbol) { ok -> if (ok) pendingCurrency = null }
            }
        )
    }

    if (editingIdentity) {
        EditIdentityDialog(
            userId = userId,
            name = displayName,
            onDismiss = { editingIdentity = false },
            onSaveName = { newName ->
                onSaveName(newName) { ok -> if (ok) displayName = newName }
            }
        )
    }
}

@Composable
private fun SaveStatusRow(status: SaveStatus, onRetry: () -> Unit) {
    when (status) {
        SaveStatus.IDLE -> Unit
        SaveStatus.SAVING -> Text("Guardando…", style = MaterialTheme.typography.bodySmall, color = TextSub)
        SaveStatus.SAVED -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = HomeDepositGreen, modifier = Modifier.size(16.dp))
            Text(
                "Guardado",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = HomeDepositGreen,
                modifier = Modifier.padding(start = 4.dp).testTag("saved_label")
            )
        }
        SaveStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "No se guardó. Revisa tu conexión.",
                style = MaterialTheme.typography.bodySmall,
                color = DangerRed,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Reintentar", color = HomeActionBlue, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UserCard(userId: String, name: String, email: String?, photoUrl: String?, onEdit: () -> Unit) {
    Surface(shape = UserCardShape, color = Color.Black, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(userId = userId, name = name, email = email, photoUrl = photoUrl, size = 64)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    name.ifBlank { "Tu nombre" },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2
                )
                if (!email.isNullOrBlank()) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                colors = IconButtonDefaults.iconButtonColors(containerColor = DarkButton, contentColor = Color.White),
                modifier = Modifier.size(48.dp).testTag("edit_identity_button")
            ) { Icon(Icons.Rounded.Edit, contentDescription = "Editar nombre y foto", modifier = Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun Avatar(userId: String, name: String, email: String?, photoUrl: String?, size: Int) {
    val context = LocalContext.current
    val revision = GoalPhotoRevision.value
    val local = remember(userId, revision) { PhotoStorage.getProfilePhotoFile(context, userId).takeIf { it.exists() && it.length() > 0 } }
    val initial = (name.firstOrNull() ?: email?.firstOrNull() ?: 'M').uppercaseChar().toString()
    val shape = CircleShape
    when {
        local != null -> AsyncImage(
            model = ImageRequest.Builder(context).data(local).memoryCacheKey("profile_${local.lastModified()}").build(),
            contentDescription = "Tu foto",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(shape)
        )
        !photoUrl.isNullOrBlank() -> AsyncImage(
            model = photoUrl,
            contentDescription = "Tu foto",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(shape).background(HomeActionBlue)
        )
        else -> Box(
            modifier = Modifier.size(size.dp).clip(shape).background(HomeActionBlue),
            contentAlignment = Alignment.Center
        ) {
            Text(initial, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
    }
}

@Composable
private fun MotoCard(userId: String, moto: Motorcycle?, onClick: () -> Unit) {
    Surface(
        shape = CardShape,
        color = Color.White,
        modifier = Modifier.fillMaxWidth().clip(CardShape).clickable(role = Role.Button, onClick = onClick).testTag("profile_moto_card")
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val photo = rememberMotoPhoto(userId, moto)
            val thumb = Modifier.size(width = 104.dp, height = 68.dp)
            // Whole photo, never cropped
            if (photo != null) GoalPhotoImage(model = photo, contentDescription = "Foto de tu moto", modifier = thumb, shape = RoundedCornerShape(14.dp))
            else AddPhotoPlaceholder(onClick = null, modifier = thumb, shape = RoundedCornerShape(14.dp))
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Tu moto", style = MaterialTheme.typography.bodyMedium, color = TextSub)
                Text(
                    moto?.name?.ifBlank { null } ?: "Agrega tu moto",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextMain,
                    maxLines = 2
                )
                if (moto != null) {
                    val cc = if (moto.engineCc > 0) ", ${moto.engineCc} cc" else ""
                    Text("${moto.year}$cc", style = MaterialTheme.typography.bodyMedium, color = TextSub)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSub)
        }
    }
}

@Composable
fun NavCard(icon: @Composable () -> Unit, title: String, subtitle: String, onClick: () -> Unit, tag: String) {
    Surface(
        shape = CardShape,
        color = Color.White,
        modifier = Modifier.fillMaxWidth().clip(CardShape).clickable(role = Role.Button, onClick = onClick).testTag(tag)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(HomePhotoPlaceholder),
                contentAlignment = Alignment.Center
            ) { icon() }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextMain)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSub)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSub)
        }
    }
}

/** Confirms a main-currency change; for "Otra" it also asks for the symbol. */
@Composable
private fun CurrencyChangeDialog(fromProfile: UserProfile, toCode: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var symbol by remember { mutableStateOf(if (fromProfile.currencyCode == CUSTOM_CURRENCY_CODE) fromProfile.currencySymbol else "") }
    var busy by remember { mutableStateOf(false) }
    val isCustom = toCode == CUSTOM_CURRENCY_CODE
    val newMoney = Money.of(toCode, symbol.ifBlank { "¤" })
    val oldMoney = fromProfile.money
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = Color.White,
        title = { Text(if (isCustom) "Tu propia moneda" else "¿Cambiar a ${newMoney.symbol}?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isCustom) {
                    FormLabel("Símbolo (máximo $MAX_CUSTOM_SYMBOL_LENGTH)")
                    GoalTextField(
                        value = symbol,
                        onValueChange = { symbol = it.take(MAX_CUSTOM_SYMBOL_LENGTH) },
                        placeholder = "Bs",
                        maxLength = MAX_CUSTOM_SYMBOL_LENGTH,
                        imeAction = ImeAction.Done,
                        fieldTag = "main_symbol_input"
                    )
                }
                Text(
                    "Los montos no se convierten: tu meta mensual de ${formatMoney(fromProfile.monthlyTarget, oldMoney)} " +
                        "pasará a verse como ${formatMoney(fromProfile.monthlyTarget, newMoney)}. " +
                        "Tus metas ya creadas mantienen su moneda.",
                    color = TextSub
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { busy = true; onConfirm(symbol.trim()) },
                enabled = !busy && (!isCustom || symbol.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue),
                modifier = Modifier.heightIn(min = 44.dp).testTag("confirm_currency_change")
            ) { Text("Cambiar moneda") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Cancelar", color = HomeActionBlue)
            }
        }
    )
}

/** Edit name and photo (photo kept on this phone, like goal photos). */
@Composable
private fun EditIdentityDialog(userId: String, name: String, onDismiss: () -> Unit, onSaveName: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var newName by remember { mutableStateOf(name) }
    var draft by remember { mutableStateOf<File?>(null) }
    var removePhoto by remember { mutableStateOf(false) }
    val launcher = rememberGoalPhotoLauncher { draft = it; removePhoto = false }
    val hasLocal = remember { PhotoStorage.getProfilePhotoFile(context, userId).exists() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Tu nombre y foto", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormLabel("Nombre")
                GoalTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "Tu nombre",
                    maxLength = 40,
                    imeAction = ImeAction.Done,
                    fieldTag = "profile_name_input"
                )
                FormLabel("Foto")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryPhotoButton("Galería", Icons.Rounded.PhotoLibrary, launcher::openGallery, Modifier.weight(1f), enabled = !launcher.processing)
                    SecondaryPhotoButton("Cámara", Icons.Rounded.CameraAlt, launcher::openCamera, Modifier.weight(1f), enabled = !launcher.processing)
                }
                if (hasLocal || draft != null) {
                    SecondaryPhotoButton(
                        "Quitar foto", Icons.Rounded.DeleteOutline,
                        { draft = null; removePhoto = true },
                        Modifier.fillMaxWidth(),
                        contentColor = DangerRed
                    )
                }
                when {
                    launcher.processing -> Text("Preparando la foto…", color = TextSub)
                    launcher.error != null -> Text(launcher.error.orEmpty(), color = DangerRed)
                    draft != null -> Text("Foto lista. Toca Guardar.", color = HomeDepositGreen)
                    removePhoto -> Text("La foto se quitará al guardar.", color = TextSub)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    scope.launch {
                        draft?.let { PhotoStorage.commitProfilePhoto(context, userId, it) }
                        if (removePhoto) PhotoStorage.deleteProfilePhoto(context, userId)
                        if (draft != null || removePhoto) GoalPhotoRevision.bump()
                        if (newName.trim() != name && newName.isNotBlank()) onSaveName(newName.trim())
                        onDismiss()
                    }
                },
                enabled = newName.isNotBlank() && !launcher.processing,
                colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue),
                modifier = Modifier.heightIn(min = 44.dp)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) { Text("Cancelar", color = HomeActionBlue) }
        }
    )
}
