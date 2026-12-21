package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.R
import com.example.data.Motorcycle
import com.example.data.PhotoStorage
import com.example.data.UserProfile
import com.example.data.estimateMonthsRemaining
import com.example.data.formatCurrency
import com.example.data.formatEditableAmount

@Composable
fun ProfileSettingsSheet(
    userId: String,
    userEmail: String?,
    userName: String?,
    userPhotoUrl: String?,
    isGoogleAccount: Boolean,
    profile: UserProfile,
    motorcycle: Motorcycle?,
    totalSaved: Double,
    primaryTargetPrice: Double,
    goalsCount: Int,
    depositsCount: Int,
    paymentAccountsCount: Int,
    photoRevision: Int,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSavePreferences: (monthlyTarget: Double, currencyCode: String) -> Unit,
    onEditMotorcycle: () -> Unit,
    onOpenPaymentAccounts: () -> Unit,
    onSignOut: () -> Unit
) {
    var monthlyText by remember(profile) {
        mutableStateOf(formatEditableAmount(profile.monthlyTarget))
    }
    var currencyCode by remember(profile) { mutableStateOf(profile.currencyCode) }
    var showErrors by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val parsed = monthlyText.toDoubleOrNull() ?: 0.0
    val monthlyError = if (showErrors && parsed <= 0.0) "Ingresa una meta mensual mayor a 0" else null
    val displayName = userName?.takeIf { it.isNotBlank() } ?: "Mi cuenta"
    val initial = (userName?.firstOrNull() ?: userEmail?.firstOrNull() ?: 'M').uppercaseChar()
    val hasChanges = parsed != profile.monthlyTarget || currencyCode != profile.currencyCode
    val remaining = (primaryTargetPrice - totalSaved).coerceAtLeast(0.0)
    val estimatedMonths = remember(remaining, parsed) {
        if (primaryTargetPrice > 0.0 && parsed > 0.0) estimateMonthsRemaining(remaining, parsed) else null
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    "¿Cerrar sesión?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    "Tus metas, moto y aportes quedarán guardados de forma segura en la nube.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Cerrar sesión")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    MotoFormSheet(
        onDismiss = onDismiss,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Mi perfil",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Cuenta, garaje y preferencias",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar perfil",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        bottomBar = {
            SheetPrimaryButton(
                text = if (hasChanges) "Guardar preferencias" else "Todo guardado",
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
        // 1. Rider Identity Hero Card with live telemetry strip
        RiderHeroCard(
            displayName = displayName,
            userEmail = userEmail,
            userPhotoUrl = userPhotoUrl,
            initial = initial,
            isGoogleAccount = isGoogleAccount,
            totalSaved = totalSaved,
            currencyCode = currencyCode,
            goalsCount = goalsCount,
            depositsCount = depositsCount
        )

        // 2. Garage Preview Card
        FormSection(title = "Tu garaje") {
            GaragePreviewCard(
                userId = userId,
                motorcycle = motorcycle,
                currencyCode = currencyCode,
                photoRevision = photoRevision,
                onClick = onEditMotorcycle
            )
        }

        // 2.5 Payment Accounts & QR
        FormSection(title = "Cobros y transferencias") {
            ProfileActionRow(
                icon = Icons.Rounded.QrCode2,
                title = "Mis cuentas y QR",
                subtitle = when (paymentAccountsCount) {
                    0 -> "Agrega tu Yape, Plin o banco para compartir"
                    1 -> "Yape, Plin, bancos y QR • 1 guardada"
                    else -> "Yape, Plin, bancos y QR • $paymentAccountsCount guardadas"
                },
                onClick = onOpenPaymentAccounts,
                modifier = Modifier.testTag("open_payment_accounts_button")
            )
        }

        // 3. Currency Preferences
        FormSection(title = "Moneda principal", hint = "Soles por defecto • se aplica a toda la app") {
            CurrencySelector(
                selectedCode = currencyCode,
                onSelect = { currencyCode = it }
            )
        }

        // 4. Monthly Target + live ETA insight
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
                options = presets.map { p ->
                    formatCurrency(p.toDouble(), currencyCode) to { monthlyText = p.toString() }
                },
                selectedIndex = presets.indexOfFirst { it.toDouble() == parsed }.takeIf { it >= 0 }
            )
            AnimatedVisibility(
                visible = estimatedMonths != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                estimatedMonths?.let { months ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (months == 0) {
                                    "¡Ya alcanzaste el valor objetivo de tu moto!"
                                } else {
                                    "A ${formatCurrency(parsed, currencyCode)}/mes llegarás en ~$months ${if (months == 1) "mes" else "meses"}."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 5. Account & Session
        FormSection(title = "Cuenta y seguridad") {
            ProfileActionRow(
                icon = Icons.AutoMirrored.Rounded.Logout,
                title = "Cerrar sesión",
                subtitle = "Mantendrás tus datos en la nube",
                tint = MaterialTheme.colorScheme.error,
                onClick = { confirmSignOut = true },
                modifier = Modifier.testTag("sign_out_button")
            )
        }

        // Subtle version footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "MotoMeta v${BuildConfig.VERSION_NAME} • Datos protegidos en Firebase",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun RiderHeroCard(
    displayName: String,
    userEmail: String?,
    userPhotoUrl: String?,
    initial: Char,
    isGoogleAccount: Boolean,
    totalSaved: Double,
    currencyCode: String,
    goalsCount: Int,
    depositsCount: Int
) {
    val primary = MaterialTheme.colorScheme.primary
    val deepCobalt = Color(0xFF0A2E6E)
    val electricAccent = Color(0xFF2B8DFF)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, electricAccent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(deepCobalt, primary, electricAccent)
                    )
                )
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = size.maxDimension * 0.45f,
                        center = Offset(size.width * 0.92f, size.height * 0.1f)
                    )
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(userPhotoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Foto de perfil",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = initial.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            icon = Icons.Rounded.CloudDone,
                            label = "En la nube"
                        )
                        StatusPill(
                            icon = if (isGoogleAccount) Icons.Rounded.VerifiedUser else Icons.Outlined.Email,
                            label = if (isGoogleAccount) "Google" else "Correo"
                        )
                    }
                }
            }

            // Live Rider Telemetry Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroStatItem(
                    label = "Ahorrado",
                    value = formatCurrency(totalSaved, currencyCode),
                    modifier = Modifier.weight(1.3f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                )
                HeroStatItem(
                    label = "Metas",
                    value = goalsCount.toString(),
                    modifier = Modifier.weight(0.85f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                )
                HeroStatItem(
                    label = "Aportes",
                    value = depositsCount.toString(),
                    modifier = Modifier.weight(0.85f)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    icon: ImageVector,
    label: String
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun HeroStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 1
        )
    }
}

@Composable
private fun GaragePreviewCard(
    userId: String,
    motorcycle: Motorcycle?,
    currencyCode: String,
    photoRevision: Int,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val localPhotoFile = remember(userId, photoRevision) {
        PhotoStorage.getLocalPhotoFile(context, userId)
    }
    val remoteThumbBitmap = remember(motorcycle?.photoThumbnailBase64) {
        motorcycle?.photoThumbnailBase64?.let { PhotoStorage.decodeBase64ToBitmap(it) }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("profile_edit_moto_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                when {
                    localPhotoFile.exists() -> AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(localPhotoFile)
                            .memoryCacheKey("${localPhotoFile.absolutePath}_$photoRevision")
                            .diskCacheKey("${localPhotoFile.absolutePath}_$photoRevision")
                            .crossfade(true)
                            .build(),
                        contentDescription = "Foto de tu moto",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    remoteThumbBitmap != null -> Image(
                        bitmap = remoteThumbBitmap.asImageBitmap(),
                        contentDescription = "Foto de tu moto",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    motorcycle != null -> Image(
                        painter = painterResource(id = R.drawable.img_moto_hero),
                        contentDescription = "Foto de referencia",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.TwoWheeler,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = motorcycle?.name?.takeIf { it.isNotBlank() } ?: "Configura tu moto",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (motorcycle != null) {
                        val specs = buildList {
                            if (motorcycle.brand.isNotBlank()) add(motorcycle.brand)
                            if (motorcycle.year > 0) add(motorcycle.year.toString())
                            if (motorcycle.engineCc > 0) add("${motorcycle.engineCc} cc")
                        }.joinToString(" • ")
                        specs.ifBlank { "Toca para editar tu moto" }
                    } else {
                        "Sube foto, ficha y valor objetivo"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (motorcycle != null && motorcycle.targetPrice > 0.0) {
                    Text(
                        text = "Objetivo: ${formatCurrency(motorcycle.targetPrice, currencyCode)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Editar moto",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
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
            .heightIn(min = 56.dp)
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
