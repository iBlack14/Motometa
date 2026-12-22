package com.example.ui.sheets

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.composables.icons.lucide.CreditCard
import com.composables.icons.lucide.Landmark
import com.composables.icons.lucide.Lucide
import com.example.R
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.PaymentQrHelper
import com.example.data.displayAccountNumber
import com.example.data.displayName
import com.example.data.isLastEfectibank
import com.example.data.hasEfectibankAccount
import com.example.data.showEfectibankCard
import com.example.data.spokenName
import com.example.notifications.EfectibankPaymentBus
import com.example.notifications.GmailEfectibankSync
import com.example.notifications.GmailSyncOutcome
import com.google.android.gms.auth.api.identity.Identity
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomePhotoPlaceholder
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CardShape = RoundedCornerShape(22.dp)

/** Square brand logo (same files the app already ships, never redrawn) or a simple icon. */
@Composable
fun AccountLogo(type: PaymentAccountType, size: Dp, modifier: Modifier = Modifier) {
    val res = when (type) {
        PaymentAccountType.YAPE -> R.drawable.ic_brand_yape_square
        PaymentAccountType.PLIN -> R.drawable.ic_brand_plin
        PaymentAccountType.EFECTIBANK -> R.drawable.ic_brand_efectibank
        else -> null
    }
    if (res != null) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size).aspectRatio(1f).clip(RoundedCornerShape(size / 4))
        )
    } else {
        val icon: ImageVector = when (type) {
            PaymentAccountType.BANK -> Lucide.Landmark
            PaymentAccountType.OTHER -> Icons.Rounded.Add
            else -> Lucide.CreditCard
        }
        Icon(icon, contentDescription = null, tint = HomeActionBlue, modifier = modifier.size(size))
    }
}

@Composable
fun AccountsScreen(
    accounts: List<PaymentAccount>,
    isSaving: Boolean,
    defaultCurrencyCode: String,
    defaultCurrencySymbol: String,
    onDismiss: () -> Unit,
    onSaveAccount: (existing: PaymentAccount?, AccountFormResult, onSuccess: () -> Unit) -> Unit,
    onDeleteAccount: (accountId: String, onSuccess: () -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PaymentAccount?>(null) }
    var viewingQr by remember { mutableStateOf<PaymentAccount?>(null) }
    val detection = rememberDetectionState()

    FullScreenPage(
        title = "Mis cuentas y QR",
        onClose = onDismiss,
        closeTag = "close_accounts_button",
        bottomBar = {
            PageBottomButton(
                text = "Agregar cuenta",
                icon = Icons.Rounded.Add,
                enabled = true,
                onClick = { editing = null; editorOpen = true },
                modifier = Modifier.testTag("add_payment_account_button")
            )
        }
    ) {
        if (accounts.isEmpty()) {
            EmptyAccounts()
        } else {
            accounts.forEach { account ->
                AccountCard(
                    account = account,
                    onEdit = { editing = account; editorOpen = true },
                    onViewQr = { viewingQr = account },
                    onNotify = onNotify
                )
            }
        }
        if (showEfectibankCard(accounts, detection.anyOn)) {
            EfectibankDetectorCard(
                state = detection,
                hasAccount = hasEfectibankAccount(accounts),
                onAddAccount = { editing = null; editorOpen = true },
                onNotify = onNotify
            )
        }
    }

    if (editorOpen) {
        val current = editing
        AccountFormScreen(
            existing = current,
            defaultCurrencyCode = defaultCurrencyCode,
            defaultCurrencySymbol = defaultCurrencySymbol,
            isSaving = isSaving,
            isLastEfectibank = current != null && isLastEfectibank(current, accounts) && detection.anyOn,
            onDismiss = { editorOpen = false },
            onSave = { result -> onSaveAccount(current, result) { editorOpen = false } },
            onDelete = current?.let { acc ->
                {
                    val stopDetection = isLastEfectibank(acc, accounts)
                    onDeleteAccount(acc.id) {
                        editorOpen = false
                        // No Efectibank account left: stop reading and unlink Gmail and notifications
                        if (stopDetection) detection.turnEverythingOff()
                    }
                }
            }
        )
    }

    viewingQr?.let { QrViewer(account = it, onDismiss = { viewingQr = null }) }
}

@Composable
private fun EmptyAccounts() {
    Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth().testTag("accounts_empty")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(HomePhotoPlaceholder),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = HomeActionBlue, modifier = Modifier.size(36.dp)) }
            Text("Aún no tienes cuentas", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Text(
                "Guarda tu número y tu QR una vez y compártelos cuando quieras.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSub,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AccountCard(account: PaymentAccount, onEdit: () -> Unit, onViewQr: () -> Unit, onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val qr = remember(account.qrBase64) {
        account.qrBase64.takeIf { it.isNotBlank() }?.let { PaymentQrHelper.decodeQrBitmap(it)?.asImageBitmap() }
    }
    val number = displayAccountNumber(account).ifBlank { account.interbankCode.trim() }
    var copied by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(2_000); copied = false } }

    Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth().testTag("account_${account.id}")) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                val thumb = Modifier.size(96.dp).clip(RoundedCornerShape(18.dp))
                if (qr != null) {
                    // Whole QR on white, never cropped
                    Box(thumb.background(Color.White).clickable(role = Role.Button, onClick = onViewQr), contentAlignment = Alignment.Center) {
                        Image(qr, contentDescription = "QR de ${account.displayName()}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                } else {
                    Column(
                        modifier = thumb.background(HomePhotoPlaceholder).clickable(role = Role.Button, onClick = onEdit),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = HomeActionBlue, modifier = Modifier.size(34.dp))
                        Text("Agregar QR", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = SecondaryButtonText)
                    }
                }
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp, top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountLogo(account.typeEnum, 28.dp)
                        Text(
                            account.displayName(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextMain,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    if (number.isNotBlank()) {
                        Text(
                            number,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            color = TextMain,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    val who = account.holderName.trim()
                    val inCurrency = "en ${account.money.spokenName()}"
                    Text(
                        if (who.isNotBlank()) "$who, $inCurrency" else inCurrency.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSub
                    )
                }
                IconButton(
                    onClick = onEdit,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = SecondaryButtonBg, contentColor = TextMain),
                    modifier = Modifier.size(44.dp).testTag("edit_account_${account.id}")
                ) { Icon(Icons.Rounded.Edit, contentDescription = "Editar ${account.displayName()}", modifier = Modifier.size(20.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardButton(
                    text = if (copied) "Copiado" else "Copiar",
                    primary = false,
                    modifier = Modifier.weight(1f).testTag("copy_${account.id}")
                ) {
                    val value = number.ifBlank { PaymentQrHelper.buildShareText(account) }
                    if (PaymentQrHelper.copyToClipboard(context, account.displayName(), value)) copied = true
                    else onNotify("No se pudo copiar.")
                }
                if (qr != null) {
                    CardButton("Ver QR", primary = false, modifier = Modifier.weight(1f).testTag("view_qr_${account.id}"), onClick = onViewQr)
                }
                CardButton("Compartir", primary = true, enabled = !sharing, modifier = Modifier.weight(1f)) {
                    sharing = true
                    scope.launch {
                        PaymentQrHelper.sharePaymentAccount(context, account)
                            .onFailure { onNotify("No se pudo abrir el menú para compartir.") }
                        sharing = false
                    }
                }
            }
        }
    }
}

@Composable
private fun CardButton(text: String, primary: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) HomeActionBlue else SecondaryButtonBg,
            contentColor = if (primary) Color.White else SecondaryButtonText
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) { Text(text, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
}

/** Big QR on white with the screen at full brightness, so another phone can scan it. */
@Composable
private fun QrViewer(account: PaymentAccount, onDismiss: () -> Unit) {
    val qr = remember(account.qrBase64) { PaymentQrHelper.decodeQrBitmap(account.qrBase64)?.asImageBitmap() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val previous = window?.attributes?.screenBrightness
            window?.attributes = window?.attributes?.apply { screenBrightness = 1f }
            onDispose {
                window?.attributes = window?.attributes?.apply {
                    screenBrightness = previous ?: android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(20.dp).testTag("qr_viewer"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AccountLogo(account.typeEnum, 28.dp)
                Text(
                    account.displayName(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextMain,
                    modifier = Modifier.weight(1f).padding(start = 10.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = SecondaryButtonBg, contentColor = TextMain),
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Rounded.Close, contentDescription = "Cerrar QR") }
            }
            Spacer(Modifier.weight(1f))
            if (qr != null) {
                Image(qr, contentDescription = "Código QR para escanear", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            }
            val number = displayAccountNumber(account)
            if (number.isNotBlank()) {
                Text(
                    number,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = TextMain,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
            if (account.holderName.isNotBlank()) Text(account.holderName, color = TextSub, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Detectar pagos de Efectibank
// ---------------------------------------------------------------------------------------------

/** What the two switches show; refreshed whenever the user comes back from Ajustes or Google. */
class DetectionState(private val context: Context) {
    var gmailOn by mutableStateOf(GmailEfectibankSync.isLinked(context))
    var notificationsOn by mutableStateOf(EfectibankPaymentBus.isNotificationDetectionOn(context))
    /** Turned off in the app, but Android still grants the access: offer "Abrir Ajustes". */
    var notificationAccessLeft by mutableStateOf(false)
    var gmailJustUnlinked by mutableStateOf(false)
    var waitingForNotificationAccess = false

    val anyOn: Boolean get() = gmailOn || notificationsOn

    fun refresh() {
        gmailOn = GmailEfectibankSync.isLinked(context)
        if (waitingForNotificationAccess && EfectibankPaymentBus.isListenerEnabled(context)) {
            EfectibankPaymentBus.setReadingNotifications(context, true)
        }
        waitingForNotificationAccess = false
        notificationsOn = EfectibankPaymentBus.isNotificationDetectionOn(context)
        if (notificationsOn || !EfectibankPaymentBus.isListenerEnabled(context)) notificationAccessLeft = false
    }

    fun turnGmailOff() {
        GmailEfectibankSync.unlink(context)
        gmailOn = false
        gmailJustUnlinked = true
    }

    fun turnNotificationsOff() {
        EfectibankPaymentBus.setReadingNotifications(context, false)
        notificationsOn = false
        notificationAccessLeft = EfectibankPaymentBus.isListenerEnabled(context)
    }

    fun turnEverythingOff() {
        if (gmailOn) turnGmailOff()
        turnNotificationsOff()
    }
}

@Composable
fun rememberDetectionState(): DetectionState {
    val context = LocalContext.current
    val state = remember { DetectionState(context.applicationContext) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) state.refresh() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return state
}

private enum class DetectionSource { GMAIL, NOTIFICATIONS }

@Composable
private fun EfectibankDetectorCard(
    state: DetectionState,
    hasAccount: Boolean,
    onAddAccount: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var explaining by remember { mutableStateOf<DetectionSource?>(null) }
    var linkingGmail by remember { mutableStateOf(false) }

    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val activity = context.findActivity()
        if (result.resultCode == Activity.RESULT_OK && result.data != null && activity != null) {
            scope.launch {
                runCatching {
                    val token = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.data).accessToken
                    if (token.isNullOrBlank()) {
                        onNotify("Google no dio el permiso de Gmail.")
                    } else {
                        GmailEfectibankSync.setLinked(context, true)
                        GmailEfectibankSync.syncWithAccessToken(context, token)
                            .onSuccess { payments -> payments.firstOrNull()?.let { EfectibankPaymentBus.emit(it) } }
                    }
                }.onFailure { onNotify("No se pudo activar Gmail.") }
                linkingGmail = false
                state.refresh()
            }
        } else {
            linkingGmail = false
            state.refresh() // permission refused: the switch stays off
        }
    }
    val postNotificationsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun startGmail() {
        val activity = context.findActivity() ?: return
        linkingGmail = true
        scope.launch {
            when (val outcome = GmailEfectibankSync.authorizeAndSync(activity)) {
                is GmailSyncOutcome.NeedsConsent -> consentLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                is GmailSyncOutcome.Synced -> {
                    linkingGmail = false
                    outcome.payments.firstOrNull()?.let { EfectibankPaymentBus.emit(it) }
                    state.refresh()
                }
                is GmailSyncOutcome.LaunchedBrowser -> {
                    linkingGmail = false
                    onNotify("Termina de dar el permiso en el navegador.")
                }
                is GmailSyncOutcome.Failed -> {
                    linkingGmail = false
                    onNotify(outcome.message)
                    state.refresh()
                }
            }
        }
    }

    fun startNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (EfectibankPaymentBus.isListenerEnabled(context)) {
            EfectibankPaymentBus.setReadingNotifications(context, true)
            state.refresh()
        } else {
            // Android only lets the user grant this in Ajustes; the switch turns on when they come back with it granted
            state.waitingForNotificationAccess = true
            openNotificationAccessSettings(context, onNotify)
        }
    }

    Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth().testTag("efectibank_card")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountLogo(PaymentAccountType.EFECTIBANK, 28.dp)
                Text(
                    "Detectar pagos de Efectibank",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextMain,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
            if (!hasAccount) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFFFF4E5)).padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFA84A0C), modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(
                            "La detección está activa, pero no tienes una cuenta de Efectibank guardada.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMain
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            CardButton("Agregar cuenta", primary = true, modifier = Modifier.weight(1f), onClick = onAddAccount)
                            CardButton("Apagar", primary = false, modifier = Modifier.weight(1f).testTag("detection_turn_off")) {
                                state.turnEverythingOff()
                            }
                        }
                    }
                }
            } else {
                Text("Elige cómo quieres que la app reconozca tus pagos.", style = MaterialTheme.typography.bodyMedium, color = TextSub)
            }
            DetectorRow(
                icon = Icons.Rounded.MailOutline,
                title = "Por Gmail",
                subtitle = "Lee los correos de Efectibank",
                checked = state.gmailOn,
                busy = linkingGmail,
                tag = "switch_gmail",
                onCheckedChange = { on -> if (on) explaining = DetectionSource.GMAIL else state.turnGmailOff() }
            )
            if (state.gmailJustUnlinked && !state.gmailOn) {
                HintWithButton(
                    text = "Ya no leemos tu Gmail. Tu sesión no cambia. Si quieres quitar también el permiso en tu cuenta de Google, hazlo allí.",
                    button = "Abrir mi cuenta de Google"
                ) {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GmailEfectibankSync.GOOGLE_ACCOUNT_CONNECTIONS_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
            HorizontalDivider(color = HomePhotoPlaceholder)
            DetectorRow(
                icon = Icons.Rounded.NotificationsNone,
                title = "Por notificaciones",
                subtitle = "Lee los avisos del celular",
                checked = state.notificationsOn,
                busy = false,
                tag = "switch_notifications",
                onCheckedChange = { on -> if (on) explaining = DetectionSource.NOTIFICATIONS else state.turnNotificationsOff() }
            )
            if (state.notificationAccessLeft && !state.notificationsOn) {
                HintWithButton(
                    text = "La app ya no lee tus avisos. Android aún le da acceso: si quieres quitarlo también, hazlo en Ajustes.",
                    button = "Abrir Ajustes"
                ) { openNotificationAccessSettings(context, onNotify) }
            }
        }
    }

    explaining?.let { source ->
        AlertDialog(
            onDismissRequest = { explaining = null },
            containerColor = Color.White,
            title = { Text(if (source == DetectionSource.GMAIL) "Detectar por Gmail" else "Detectar por notificaciones", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (source == DetectionSource.GMAIL)
                        "MotoMeta leerá solo los correos de Efectibank en tu Gmail para anotar tus pagos. No lee otros correos ni envía nada. Google te pedirá permiso."
                    else
                        "MotoMeta leerá los avisos de Efectibank que lleguen a este celular para anotar tus pagos. Android te pedirá activar el acceso en Ajustes.",
                    color = TextSub
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        explaining = null
                        if (source == DetectionSource.GMAIL) startGmail() else startNotifications()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue),
                    modifier = Modifier.heightIn(min = 44.dp).testTag("detection_continue")
                ) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { explaining = null }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Ahora no", color = HomeActionBlue) }
            }
        )
    }
}

@Composable
private fun DetectorRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    busy: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Box(
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(HomePhotoPlaceholder),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = HomeActionBlue) }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSub)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = !busy,
            colors = SwitchDefaults.colors(checkedTrackColor = HomeActionBlue, uncheckedTrackColor = Color(0xFF6E8396), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color(0xFF6E8396)),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun HintWithButton(text: String, button: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HomePhotoPlaceholder.copy(alpha = 0.6f)).padding(12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextMain)
        TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(button, color = HomeActionBlue, fontWeight = FontWeight.Bold)
        }
    }
}

private fun openNotificationAccessSettings(context: Context, onNotify: (String) -> Unit) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { onNotify("Abre Ajustes > Acceso a notificaciones y busca MotoMeta.") }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
