package com.example.ui.sheets

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.DrawableRes
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.EfectibankPaymentBus
import com.example.notifications.GmailEfectibankSync
import com.example.notifications.GmailSyncOutcome
import com.example.ui.auth.findActivity
import com.google.android.gms.auth.api.identity.Identity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.PaymentAccount
import com.example.data.PaymentAccountType
import com.example.data.PaymentQrHelper
import kotlinx.coroutines.launch

private data class AccountBrandStyle(
    val primary: Color,
    val secondary: Color,
    val icon: ImageVector,
    @param:DrawableRes val logoRes: Int? = null,
    val logoBackground: Color? = null
)

private fun PaymentAccountType.brandStyle(): AccountBrandStyle = when (this) {
    PaymentAccountType.YAPE -> AccountBrandStyle(
        primary = Color(0xFF742284),
        secondary = Color(0xFFA855F7),
        icon = Icons.Rounded.Smartphone,
        logoRes = R.drawable.ic_brand_yape
    )
    PaymentAccountType.PLIN -> AccountBrandStyle(
        primary = Color(0xFF0097A7),
        secondary = Color(0xFF22D3EE),
        icon = Icons.Rounded.QrCode2,
        logoRes = R.drawable.ic_brand_plin
    )
    PaymentAccountType.EFECTIBANK -> AccountBrandStyle(
        primary = Color(0xFF0047FF),
        secondary = Color(0xFF3B82F6),
        icon = Icons.Rounded.AccountBalance,
        logoRes = R.drawable.ic_brand_efectibank,
        logoBackground = Color.White
    )
    PaymentAccountType.BANK -> AccountBrandStyle(
        primary = Color(0xFF0D47A1),
        secondary = Color(0xFF2563EB),
        icon = Icons.Rounded.AccountBalance
    )
    PaymentAccountType.WALLET -> AccountBrandStyle(
        primary = Color(0xFF047857),
        secondary = Color(0xFF10B981),
        icon = Icons.Rounded.AccountBalanceWallet
    )
    PaymentAccountType.OTHER -> AccountBrandStyle(
        primary = Color(0xFF334155),
        secondary = Color(0xFF64748B),
        icon = Icons.Rounded.CreditCard
    )
}

@Composable
private fun AccountBrandMark(
    style: AccountBrandStyle,
    iconSize: Dp,
    logoSize: Dp,
    fallbackTint: Color,
    modifier: Modifier = Modifier
) {
    if (style.logoRes != null) {
        Image(
            painter = painterResource(id = style.logoRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(logoSize)
                .background(style.logoBackground ?: style.primary.copy(alpha = 0.9f))
        )
    } else {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = fallbackTint,
            modifier = modifier.size(iconSize)
        )
    }
}

@Composable
fun PaymentAccountsSheet(
    accounts: List<PaymentAccount>,
    userId: String = "",
    defaultCurrencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveAccount: (
        existingId: String?,
        type: PaymentAccountType,
        label: String,
        holderName: String,
        accountNumber: String,
        interbankCode: String,
        currencyCode: String,
        notes: String,
        qrBase64: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteAccount: (accountId: String, onSuccess: () -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<PaymentAccount?>(null) }
    var previewAccount by remember { mutableStateOf<PaymentAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<PaymentAccount?>(null) }
    var sharingId by remember { mutableStateOf<String?>(null) }

    val handleShare: (PaymentAccount) -> Unit = { account ->
        if (sharingId == null) {
            sharingId = account.id
            scope.launch {
                val res = PaymentQrHelper.sharePaymentAccount(context, account)
                sharingId = null
                res.onFailure {
                    onNotify("No se pudo abrir el menú para compartir.")
                }
            }
        }
    }

    val handleCopy: (String, String, String) -> Unit = { clipLabel, value, feedbackMsg ->
        if (PaymentQrHelper.copyToClipboard(context, clipLabel, value)) {
            onNotify(feedbackMsg)
        } else {
            onNotify("No se pudo copiar al portapapeles.")
        }
    }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                icon = Icons.Rounded.QrCode2,
                title = "Mis cuentas y QR",
                subtitle = "Guarda Yape, Plin, Efectibank o bancos",
                onClose = onDismiss
            )
        },
        bottomBar = {
            SheetPrimaryButton(
                text = "Agregar cuenta / QR",
                icon = Icons.Rounded.Add,
                onClick = {
                    editingAccount = null
                    showEditor = true
                },
                modifier = Modifier.testTag("add_payment_account_button")
            )
        }
    ) {
        EfectibankGmailDetectorCard(
            userId = userId,
            onNotify = onNotify
        )

        if (accounts.isEmpty()) {
            EmptyAccountsCard(
                onAddClick = {
                    editingAccount = null
                    showEditor = true
                }
            )
        } else {
            Text(
                text = "${accounts.size} ${if (accounts.size == 1) "cuenta guardada" else "cuentas guardadas"} • Toca el QR para ampliarlo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            accounts.forEach { account ->
                PaymentAccountCard(
                    account = account,
                    isSharing = sharingId == account.id,
                    onOpenQr = { previewAccount = account },
                    onCopyNumber = {
                        val isPhone = account.typeEnum == PaymentAccountType.YAPE ||
                            account.typeEnum == PaymentAccountType.PLIN
                        handleCopy(
                            account.label.ifBlank { account.typeEnum.defaultLabel },
                            account.accountNumber,
                            if (isPhone) "Número copiado" else "Cuenta copiada"
                        )
                    },
                    onCopyInterbank = {
                        handleCopy("CCI ${account.label}", account.interbankCode, "CCI copiado")
                    },
                    onShare = { handleShare(account) },
                    onEdit = {
                        editingAccount = account
                        showEditor = true
                    },
                    onDelete = { deletingAccount = account }
                )
            }
        }
    }

    if (showEditor) {
        PaymentAccountEditorSheet(
            existing = editingAccount,
            defaultCurrencyCode = defaultCurrencyCode,
            isSaving = isSaving,
            onDismiss = {
                showEditor = false
                editingAccount = null
            },
            onSave = { type, label, holder, number, interbank, currency, notes, qrBase64 ->
                onSaveAccount(
                    editingAccount?.id,
                    type,
                    label,
                    holder,
                    number,
                    interbank,
                    currency,
                    notes,
                    qrBase64
                ) {
                    showEditor = false
                    editingAccount = null
                }
            },
            onNotify = onNotify
        )
    }

    previewAccount?.let { account ->
        QrPreviewDialog(
            account = account,
            isSharing = sharingId == account.id,
            onDismiss = { previewAccount = null },
            onCopyNumber = {
                val isPhone = account.typeEnum == PaymentAccountType.YAPE ||
                    account.typeEnum == PaymentAccountType.PLIN
                handleCopy(
                    account.label.ifBlank { account.typeEnum.defaultLabel },
                    account.accountNumber,
                    if (isPhone) "Número copiado" else "Cuenta copiada"
                )
            },
            onCopyInterbank = {
                handleCopy("CCI ${account.label}", account.interbankCode, "CCI copiado")
            },
            onShare = { handleShare(account) }
        )
    }

    deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { deletingAccount = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    "¿Eliminar cuenta?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    "Se eliminará \"${account.label.ifBlank { account.typeEnum.defaultLabel }}\" y su código QR guardado en la nube.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = account.id
                        deletingAccount = null
                        onDeleteAccount(targetId) {}
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_payment_account_button")
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAccount = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EmptyAccountsCard(onAddClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onAddClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Aún no tienes cuentas guardadas",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Guarda tu Yape, Plin, billetera o cuenta bancaria junto con tu código QR para compartirlos en segundos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PaymentAccountCard(
    account: PaymentAccount,
    isSharing: Boolean,
    onOpenQr: () -> Unit,
    onCopyNumber: () -> Unit,
    onCopyInterbank: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val style = account.typeEnum.brandStyle()
    val currency = remember(account.currencyCode) { CurrencyOption.fromCode(account.currencyCode) }
    val qrBitmap = remember(account.qrBase64) {
        if (account.qrBase64.isNotBlank()) PaymentQrHelper.decodeQrBitmap(account.qrBase64) else null
    }
    val hasQr = qrBitmap != null
    val title = account.label.ifBlank { account.typeEnum.defaultLabel }
    val numberLabel = when (account.typeEnum) {
        PaymentAccountType.YAPE, PaymentAccountType.PLIN -> "Celular"
        else -> "N° de cuenta"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, style.primary.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_account_card_${account.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Color-coded brand header strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(style.primary, style.secondary)
                        )
                    )
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        AccountBrandMark(
                            style = style,
                            iconSize = 19.dp,
                            logoSize = 36.dp,
                            fallbackTint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = account.typeEnum.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.65f))
                            )
                            Text(
                                text = "${currency.symbol} ${currency.code}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_payment_account_${account.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar cuenta",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_payment_account_${account.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Eliminar cuenta",
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Account body: details + scannable QR thumbnail
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (account.holderName.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = account.holderName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (account.accountNumber.isNotBlank()) {
                            CopyableAccountField(
                                label = numberLabel,
                                value = account.accountNumber,
                                accent = style.primary,
                                onCopy = onCopyNumber
                            )
                        }

                        if (account.interbankCode.isNotBlank()) {
                            CopyableAccountField(
                                label = "CCI / Interbancario",
                                value = account.interbankCode,
                                accent = style.primary,
                                onCopy = onCopyInterbank
                            )
                        }

                        if (account.notes.isNotBlank()) {
                            Text(
                                text = account.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (qrBitmap != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .border(1.5.dp, style.primary.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenQr)
                                    .padding(6.dp)
                                    .testTag("qr_thumbnail_${account.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Ver código QR ampliado",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            Text(
                                text = "Ver QR",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = style.primary
                            )
                        }
                    }
                }

                // Bottom action strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasQr) {
                        OutlinedButton(
                            onClick = onOpenQr,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, style.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = style.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Ampliar QR",
                                color = style.primary,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }

                    Button(
                        onClick = onShare,
                        enabled = !isSharing,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = style.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_payment_account_${account.id}")
                    ) {
                        if (isSharing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Compartir",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableAccountField(
    label: String,
    value: String,
    accent: Color,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onCopy)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copiar $label",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QrPreviewDialog(
    account: PaymentAccount,
    isSharing: Boolean,
    onDismiss: () -> Unit,
    onCopyNumber: () -> Unit,
    onCopyInterbank: () -> Unit,
    onShare: () -> Unit
) {
    val style = account.typeEnum.brandStyle()
    val currency = remember(account.currencyCode) { CurrencyOption.fromCode(account.currencyCode) }
    val qrBitmap = remember(account.qrBase64) {
        if (account.qrBase64.isNotBlank()) PaymentQrHelper.decodeQrBitmap(account.qrBase64) else null
    }
    val title = account.label.ifBlank { account.typeEnum.defaultLabel }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(enabled = false, onClick = {})
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(style.primary, style.secondary)))
                            .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                AccountBrandMark(
                                    style = style,
                                    iconSize = 19.dp,
                                    logoSize = 30.dp,
                                    fallbackTint = Color.White
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${account.typeEnum.labelEs} • ${currency.shortLabelEs}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar QR",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(20.dp))
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Código QR listo para escanear",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }

                        if (account.holderName.isNotBlank()) {
                            Text(
                                text = account.holderName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (account.accountNumber.isNotBlank()) {
                            CopyableAccountField(
                                label = when (account.typeEnum) {
                                    PaymentAccountType.YAPE, PaymentAccountType.PLIN -> "Número"
                                    else -> "N° de cuenta"
                                },
                                value = account.accountNumber,
                                accent = style.primary,
                                onCopy = onCopyNumber
                            )
                        }

                        if (account.interbankCode.isNotBlank()) {
                            CopyableAccountField(
                                label = "CCI / Interbancario",
                                value = account.interbankCode,
                                accent = style.primary,
                                onCopy = onCopyInterbank
                            )
                        }

                        Button(
                            onClick = onShare,
                            enabled = !isSharing,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = style.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                        ) {
                            if (isSharing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Compartir cuenta y QR",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentAccountEditorSheet(
    existing: PaymentAccount?,
    defaultCurrencyCode: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        type: PaymentAccountType,
        label: String,
        holderName: String,
        accountNumber: String,
        interbankCode: String,
        currencyCode: String,
        notes: String,
        qrBase64: String
    ) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedType by remember(existing) { mutableStateOf(existing?.typeEnum ?: PaymentAccountType.YAPE) }
    var label by remember(existing) { mutableStateOf(existing?.label ?: PaymentAccountType.YAPE.defaultLabel) }
    var holderName by remember(existing) { mutableStateOf(existing?.holderName.orEmpty()) }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var interbankCode by remember(existing) { mutableStateOf(existing?.interbankCode.orEmpty()) }
    var currencyCode by remember(existing, defaultCurrencyCode) {
        mutableStateOf(existing?.currencyCode?.ifBlank { defaultCurrencyCode } ?: defaultCurrencyCode)
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var qrBase64 by remember(existing) { mutableStateOf(existing?.qrBase64.orEmpty()) }
    var isProcessingQr by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val qrBitmap = remember(qrBase64) {
        if (qrBase64.isNotBlank()) PaymentQrHelper.decodeQrBitmap(qrBase64) else null
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingQr = true
            formError = null
            scope.launch {
                val res = PaymentQrHelper.encodeQrFromUri(context, uri)
                isProcessingQr = false
                res.onSuccess { encoded ->
                    qrBase64 = encoded
                }.onFailure { err ->
                    onNotify(err.message ?: "No se pudo cargar la imagen del QR.")
                }
            }
        }
    }

    val brand = selectedType.brandStyle()
    val isPhoneWallet = selectedType == PaymentAccountType.YAPE || selectedType == PaymentAccountType.PLIN

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            SheetHeader(
                icon = brand.icon,
                title = if (existing == null) "Nueva cuenta / QR" else "Editar cuenta",
                subtitle = "Se guarda de forma segura en tu cuenta",
                accent = brand.primary,
                onClose = onDismiss
            )
        },
        bottomBar = {
            SheetPrimaryButton(
                text = if (existing == null) "Guardar cuenta" else "Guardar cambios",
                icon = Icons.Rounded.CheckCircle,
                loading = isSaving,
                enabled = !isProcessingQr,
                containerColor = brand.primary,
                onClick = {
                    val hasAnyData = accountNumber.isNotBlank() ||
                        interbankCode.isNotBlank() ||
                        qrBase64.isNotBlank()
                    if (!hasAnyData) {
                        formError = "Agrega al menos un número de cuenta o una imagen QR."
                    } else {
                        formError = null
                        onSave(
                            selectedType,
                            label.trim().ifBlank { selectedType.defaultLabel },
                            holderName.trim(),
                            accountNumber.trim(),
                            interbankCode.trim(),
                            currencyCode,
                            notes.trim(),
                            qrBase64
                        )
                    }
                },
                modifier = Modifier.testTag("save_payment_account_button")
            )
        }
    ) {
        FormError(message = formError)

        // 1. Account Type Chips
        FormSection(title = "Tipo de cuenta") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentAccountType.entries.forEach { type ->
                    val typeStyle = type.brandStyle()
                    val selected = selectedType == type
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val currentMatchesDefault = label.isBlank() ||
                                PaymentAccountType.entries.any { it.defaultLabel.equals(label.trim(), ignoreCase = true) }
                            selectedType = type
                            if (currentMatchesDefault) {
                                label = type.defaultLabel
                            }
                        },
                        leadingIcon = {
                            AccountBrandMark(
                                style = typeStyle,
                                iconSize = 18.dp,
                                logoSize = 20.dp,
                                fallbackTint = if (selected) Color.White else typeStyle.primary,
                                modifier = Modifier.clip(RoundedCornerShape(5.dp))
                            )
                        },
                        label = {
                            Text(
                                type.labelEs,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = typeStyle.primary,
                            selectedLabelColor = Color.White,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = typeStyle.primary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("payment_type_chip_${type.name}")
                    )
                }
            }
        }

        // 2. QR Upload Section
        FormSection(title = "Imagen QR", hint = "Opcional • ideal para compartir rápido") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (qrBitmap != null) brand.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isProcessingQr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = brand.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Optimizando QR…", style = MaterialTheme.typography.bodyMedium)
                    }
                } else if (qrBitmap != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                                .padding(6.dp)
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Vista previa del QR",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "QR listo para compartir",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Cambiar", maxLines = 1)
                                }
                                TextButton(
                                    onClick = { qrBase64 = "" },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Quitar", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 18.dp)
                            .testTag("pick_qr_image_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(brand.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = brand.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Subir captura de tu QR",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Elige una imagen de tu galería (PNG o JPG)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Currency
        FormSection(title = "Moneda de la cuenta") {
            CurrencySelector(
                selectedCode = currencyCode,
                onSelect = { currencyCode = it }
            )
        }

        // 4. Account details
        FormSection(title = "Datos para recibir pagos") {
            MotoTextField(
                value = label,
                onValueChange = { label = it },
                label = "Nombre o banco",
                placeholder = if (isPhoneWallet) selectedType.defaultLabel else "Ej. BCP Soles, Interbank",
                leadingIcon = brand.icon,
                maxLength = 50,
                modifier = Modifier.testTag("payment_label_input")
            )
            MotoTextField(
                value = holderName,
                onValueChange = { holderName = it },
                label = "Titular (opcional)",
                placeholder = "Nombre completo del titular",
                leadingIcon = Icons.Rounded.Person,
                capitalization = KeyboardCapitalization.Words,
                maxLength = 80,
                modifier = Modifier.testTag("payment_holder_input")
            )
            MotoTextField(
                value = accountNumber,
                onValueChange = {
                    accountNumber = it
                    if (formError != null) formError = null
                },
                label = if (isPhoneWallet) "Número de celular" else "Número de cuenta",
                placeholder = if (isPhoneWallet) "Ej. 999 888 777" else "Ej. 191-12345678-0-99",
                leadingIcon = if (isPhoneWallet) Icons.Rounded.Smartphone else Icons.Rounded.CreditCard,
                keyboardType = KeyboardType.Phone,
                capitalization = KeyboardCapitalization.None,
                maxLength = 60,
                modifier = Modifier.testTag("payment_number_input")
            )
            AnimatedVisibility(
                visible = !isPhoneWallet || interbankCode.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                MotoTextField(
                    value = interbankCode,
                    onValueChange = {
                        interbankCode = it
                        if (formError != null) formError = null
                    },
                    label = "CCI / Interbancario (opcional)",
                    placeholder = "Ej. 00219100123456789012",
                    leadingIcon = Icons.Rounded.AccountBalance,
                    keyboardType = KeyboardType.Number,
                    capitalization = KeyboardCapitalization.None,
                    maxLength = 60,
                    modifier = Modifier.testTag("payment_interbank_input")
                )
            }
            MotoTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Nota o referencia (opcional)",
                placeholder = "Ej. Cuenta de ahorros",
                singleLine = false,
                minLines = 2,
                maxLines = 3,
                maxLength = 180,
                modifier = Modifier.testTag("payment_notes_input")
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun EfectibankGmailDetectorCard(
    userId: String,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember {
        mutableStateOf(EfectibankPaymentBus.isListenerEnabled(context))
    }
    var gmailLinked by remember {
        mutableStateOf(GmailEfectibankSync.isLinked(context))
    }
    var syncingGmail by remember { mutableStateOf(false) }

    val gmailConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val activity = context.findActivity()
        if (result.resultCode == Activity.RESULT_OK && result.data != null && activity != null) {
            scope.launch {
                syncingGmail = true
                runCatching {
                    val authResult = Identity.getAuthorizationClient(activity)
                        .getAuthorizationResultFromIntent(result.data)
                    val token = authResult.accessToken
                    if (token.isNullOrBlank()) {
                        onNotify("No se recibió autorización de Gmail.")
                    } else {
                        GmailEfectibankSync.setLinked(context, true)
                        gmailLinked = true
                        val syncRes = GmailEfectibankSync.syncWithAccessToken(context, token)
                        syncRes.onSuccess { payments ->
                            val first = payments.firstOrNull()
                            if (first != null) {
                                EfectibankPaymentBus.emit(first)
                                onNotify("Gmail vinculado • Pago de S/ ${first.amountText} detectado")
                            } else {
                                onNotify("Gmail vinculado. No hay pagos nuevos de Efectibank.")
                            }
                        }.onFailure { err ->
                            onNotify(err.message ?: "Error al leer correos de Gmail.")
                        }
                    }
                }.onFailure { err ->
                    onNotify(err.localizedMessage ?: "No se pudo completar la vinculación de Gmail.")
                }
                syncingGmail = false
            }
        } else {
            syncingGmail = false
            onNotify("Vinculación de Gmail cancelada.")
        }
    }

    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            onNotify("Activa el permiso de notificaciones para recibir avisos de Efectibank.")
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = EfectibankPaymentBus.isListenerEnabled(context)
                gmailLinked = GmailEfectibankSync.isLinked(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val efectibankStyle = PaymentAccountType.EFECTIBANK.brandStyle()
    val isActive = gmailLinked || listenerEnabled
    val statusColor = if (isActive) Color(0xFF10B981) else efectibankStyle.primary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = statusColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    AccountBrandMark(
                        style = efectibankStyle,
                        iconSize = 18.dp,
                        logoSize = 34.dp,
                        fallbackTint = efectibankStyle.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Detector Gmail • Efectibank",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            gmailLinked -> "Gmail vinculado: lee constancias de notificaciones@efectiva.com.pe"
                            listenerEnabled -> "Notificaciones activas para Efectibank"
                            else -> "Vincula tu Gmail para detectar pagos de Efectibank sin depender de notificaciones"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (isActive) "Activo" else "Inactivo",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val activity = context.findActivity()
                    if (activity == null) {
                        onNotify("No se pudo abrir la autorización de Google.")
                        return@Button
                    }
                    scope.launch {
                        syncingGmail = true
                        when (val outcome = GmailEfectibankSync.authorizeAndSync(activity)) {
                            is GmailSyncOutcome.NeedsConsent -> {
                                gmailConsentLauncher.launch(
                                    IntentSenderRequest.Builder(outcome.intentSender).build()
                                )
                            }
                            is GmailSyncOutcome.Synced -> {
                                gmailLinked = true
                                syncingGmail = false
                                val first = outcome.payments.firstOrNull()
                                if (first != null) {
                                    EfectibankPaymentBus.emit(first)
                                    onNotify("Pago detectado: S/ ${first.amountText}")
                                } else {
                                    onNotify("Gmail sincronizado. Sin pagos nuevos de Efectibank.")
                                }
                            }
                            is GmailSyncOutcome.LaunchedBrowser -> {
                                syncingGmail = false
                                onNotify("Autoriza Gmail en el navegador para completar la vinculación.")
                            }
                            is GmailSyncOutcome.Failed -> {
                                syncingGmail = false
                                onNotify(outcome.message)
                            }
                        }
                    }
                },
                enabled = !syncingGmail,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = efectibankStyle.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (syncingGmail) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (gmailLinked) "Sincronizar Gmail ahora" else "Vincular mi Gmail",
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPerm) {
                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }.onFailure {
                        onNotify("Abre Ajustes > Acceso a notificaciones y activa MotoMeta.")
                    }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (listenerEnabled) "Notificaciones en tiempo real: Activas" else "Activar también por notificaciones",
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }

            if (userId.isNotBlank()) {
                TextButton(
                    onClick = {
                        if (PaymentQrHelper.copyToClipboard(context, "MotoMeta UID", userId)) {
                            onNotify("UID copiado para vincular Google Apps Script")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Copiar mi UID (sincronización en la nube)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
