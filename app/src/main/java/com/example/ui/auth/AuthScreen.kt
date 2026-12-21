package com.example.ui.auth

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.components.MotoMetaWordmarkLogo
import com.example.ui.components.pressScale

// Auth-exclusive dark electric-blue & obsidian carbon motorsport palette
private val AuthDeepNavy = Color(0xFF031547)
private val AuthObsidian = Color(0xFF0A0F17)
private val AuthObsidianBottom = Color(0xFF070B11)
private val AuthCardBg = Color(0xFF0E1726)
private val AuthCardBorder = Color(0xFF23324A)
private val AuthElectricBlue = Color(0xFF2693FF)
private val AuthCyanRim = Color(0xFF56C3FF)
private val AuthMutedText = Color(0xFF9FB0C7)
private val AuthErrorRose = Color(0xFFFF6B81)
private val AuthAmberNotice = Color(0xFFF6C453)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val hasGms = remember(context) { isGooglePlayServicesInstalled(context) }
    val onHuawei = remember { isHuaweiDevice() }

    // Keep system status/nav bar icons bright white while this dark hero login screen is displayed
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars ?: true
        val prevLightNav = controller?.isAppearanceLightNavigationBars ?: true
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = prevLightStatus
            controller?.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isBrowserLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showNoGoogleDialog by remember { mutableStateOf(false) }
    var attemptedAuto by remember { mutableStateOf(false) }

    val isBusy = isGoogleLoading || isBrowserLoading

    LaunchedEffect(credentialManager) {
        if (!attemptedAuto) {
            attemptedAuto = true
            resumePendingBrowserSignIn(
                scope = scope,
                onAuthSuccess = onAuthSuccess,
                onAuthError = { msg -> errorMessage = msg }
            )
            if (hasGms) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = onAuthSuccess,
                    onUnauthenticated = {},
                    scope = scope
                )
            }
        }
    }

    fun launchGoogleSignIn() {
        if (isBusy) return
        if (!hasGms) {
            // On HMS-only Huawei devices without Google Play Services, route straight to browser OAuth
            isBrowserLoading = true
            errorMessage = null
            onBrowserGoogleSignInClicked(
                context = context,
                onAuthSuccess = {
                    isBrowserLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isBrowserLoading = false
                    errorMessage = msg
                },
                scope = scope,
                onAuthCancelled = { isBrowserLoading = false }
            )
            return
        }
        isGoogleLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isGoogleLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isGoogleLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = { isGoogleLoading = false }
        )
    }

    fun launchBrowserSignIn() {
        if (isBusy) return
        isBrowserLoading = true
        errorMessage = null
        onBrowserGoogleSignInClicked(
            context = context,
            onAuthSuccess = {
                isBrowserLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isBrowserLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = { isBrowserLoading = false }
        )
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthObsidianBottom)
    ) {
        val heroHeight = (maxHeight * 0.42f).coerceIn(260.dp, 390.dp)
        val waveOverlap = 44.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // --- 1. Dramatic Electric-Blue Superbike Hero Banner ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight + waveOverlap)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_login_sportbike),
                    contentDescription = "Superbike deportiva en estudio azul",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter
                )

                // Soft directional blue vignette on left side for crisp white display typography
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to AuthDeepNavy.copy(alpha = 0.72f),
                                    0.46f to AuthDeepNavy.copy(alpha = 0.30f),
                                    0.78f to Color.Transparent
                                )
                            )
                        )
                )

                // Top brand lockup + stacked hero headline
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    MotoMetaWordmarkLogo(
                        onDarkBackground = true,
                        height = 38.dp
                    )

                    Text(
                        text = "Vuelve\na tu\ngaraje",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.8).sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                // Sculpted S-curve Wave Top Rim connecting Hero into Carbon Sheet
                WaveTransitionCap(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(waveOverlap + 16.dp)
                        .align(Alignment.BottomCenter)
                )
            }

            // --- 2. Dark Obsidian Carbon Access Sheet ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(AuthObsidian, AuthObsidianBottom)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 22.dp)
                    .padding(top = 2.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header Row: "Iniciar sesión"
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Iniciar sesión",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 27.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = if (!hasGms) {
                                "Equipo sin Google Play detectado: usa el acceso por navegador."
                            } else {
                                "Elige cómo entrar para respaldar tu garaje en la nube."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                            color = if (!hasGms) AuthAmberNotice else AuthMutedText
                        )
                    }

                    // Compact Cloud Sync Feature Highlights
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CloudBenefitRow(
                            icon = Icons.Outlined.CloudDone,
                            title = "Respaldo automático en la nube",
                            subtitle = "Tu moto, metas y aportes guardados en Firebase."
                        )
                        CloudBenefitRow(
                            icon = Icons.Outlined.Devices,
                            title = "Compatible con Android y Huawei",
                            subtitle = "Accede directo con Google o por tu navegador."
                        )
                    }

                    // Error Message Banner
                    errorMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AuthErrorRose.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AuthErrorRose.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFB4BE),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Signature Brushed-Metallic Primary Button
                    MetallicIgnitionButton(
                        text = when {
                            isGoogleLoading -> "Conectando..."
                            isBrowserLoading && !hasGms -> "Abriendo navegador..."
                            !hasGms -> "Entrar por navegador (Huawei)"
                            else -> "Continuar con Google"
                        },
                        isLoading = isGoogleLoading || (isBrowserLoading && !hasGms),
                        enabled = !isBusy,
                        onClick = ::launchGoogleSignIn
                    )

                    // Secondary Real Browser OAuth Option for Huawei / Non-GMS devices
                    if (hasGms) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = AuthCardBorder
                            )
                            Text(
                                text = if (onHuawei) "O EN HUAWEI" else "O BIEN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = AuthMutedText
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = AuthCardBorder
                            )
                        }

                        BrowserSignInButton(
                            text = if (isBrowserLoading) "Abriendo navegador..." else "Entrar por navegador (Huawei)",
                            subtitle = "Sin Google Play Services",
                            isLoading = isBrowserLoading,
                            enabled = !isBusy,
                            onClick = ::launchBrowserSignIn
                        )
                    }

                    // Honest help link for users who don't have a Google account at all (Huawei ID / email)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { showNoGoogleDialog = true }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp)
                            .testTag("no_google_account_help_button"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = AuthCyanRim,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "¿Solo usas Huawei ID o no tienes Google?",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = AuthCyanRim
                        )
                    }

                    // Bottom Cloud Security Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = AuthCyanRim.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Datos sincronizados en tu nube segura",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }

    if (showNoGoogleDialog) {
        AlertDialog(
            onDismissRequest = { showNoGoogleDialog = false },
            containerColor = AuthCardBg,
            titleContentColor = Color.White,
            textContentColor = AuthMutedText,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = AuthCyanRim
                )
            },
            title = {
                Text(
                    text = "Acceso en equipos Huawei",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• Si tienes cuenta de Google en un Huawei sin Google Play, usa «Entrar por navegador (Huawei)» para iniciar sesión desde el navegador del teléfono.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Text(
                        text = "• El acceso nativo con Huawei ID y con correo/contraseña aún no está habilitado en el servidor de la nube. Para activarlo, el administrador debe habilitar Correo/Contraseña en Firebase Console o vincular Huawei AppGallery Connect.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                        color = AuthMutedText
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showNoGoogleDialog = false },
                    modifier = Modifier.testTag("close_huawei_help_dialog")
                ) {
                    Text(
                        text = "Entendido",
                        color = AuthCyanRim,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

@Composable
private fun BrowserSignInButton(
    text: String,
    subtitle: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressScale(interaction, 0.975f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag("huawei_browser_sign_in_button"),
        shape = CircleShape,
        color = AuthCardBg,
        border = BorderStroke(1.2.dp, AuthCyanRim.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AuthCyanRim,
                    strokeWidth = 2.2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = AuthCyanRim,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    ),
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = AuthMutedText
                )
            }
        }
    }
}

@Composable
private fun CloudBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AuthCardBg,
        border = BorderStroke(1.dp, AuthCardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(AuthElectricBlue.copy(alpha = 0.16f))
                    .border(1.dp, AuthCyanRim.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AuthCyanRim,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = AuthMutedText
                )
            }
        }
    }
}

/**
 * Smooth S-curve transition cap rising from the carbon form sheet into the blue sportbike hero,
 * finished with a glowing electric-celeste rim along its crest.
 */
@Composable
private fun WaveTransitionCap(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val fillPath = Path().apply {
            moveTo(0f, h * 0.42f)
            cubicTo(
                w * 0.06f, h * 0.02f,
                w * 0.34f, h * 0.06f,
                w * 0.54f, h * 0.36f
            )
            cubicTo(
                w * 0.74f, h * 0.64f,
                w * 0.88f, h * 0.56f,
                w, h * 0.50f
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }

        val strokePath = Path().apply {
            moveTo(0f, h * 0.42f)
            cubicTo(
                w * 0.06f, h * 0.02f,
                w * 0.34f, h * 0.06f,
                w * 0.54f, h * 0.36f
            )
            cubicTo(
                w * 0.74f, h * 0.64f,
                w * 0.88f, h * 0.56f,
                w, h * 0.50f
            )
        }

        drawPath(path = fillPath, color = AuthObsidian)

        // Outer soft electric-blue crest glow
        drawPath(
            path = strokePath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to AuthCyanRim.copy(alpha = 0.55f),
                    0.35f to AuthElectricBlue.copy(alpha = 0.25f),
                    0.8f to Color.White.copy(alpha = 0.08f),
                    1.0f to Color.Transparent
                )
            ),
            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
        )

        // Crisp bright razor rim highlight
        drawPath(
            path = strokePath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFB8ECFF),
                    0.32f to AuthCyanRim.copy(alpha = 0.65f),
                    0.75f to Color.White.copy(alpha = 0.16f),
                    1.0f to Color.Transparent
                )
            ),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun MetallicIgnitionButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .pressScale(interaction, 0.965f)
            .shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = Color.Black,
                spotColor = AuthElectricBlue.copy(alpha = 0.35f)
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFE7EEF6),
                        0.18f to Color(0xFFBAC6D4),
                        0.48f to Color(0xFFDDE5EE),
                        0.82f to Color(0xFF8D9CB0),
                        1.0f to Color(0xFFBCC7D4)
                    )
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.90f), Color(0xFF475569))
                ),
                shape = CircleShape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .testTag("google_sign_in_button"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle horizontal brushed-steel micro-lines sheen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineCount = 14
            for (i in 1..lineCount) {
                val y = size.height * (i.toFloat() / (lineCount + 1))
                drawLine(
                    color = if (i % 2 == 0) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.04f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        // Centered bold dark metallic label (offset left to balance power sphere)
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.5.sp,
                letterSpacing = (-0.2).sp
            ),
            color = Color(0xFF0A0F17),
            modifier = Modifier.padding(start = 14.dp, end = 52.dp)
        )

        // Glowing Electric-Blue Power Sphere Medallion anchored on right
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .size(48.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = AuthElectricBlue,
                    spotColor = AuthCyanRim
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF45C1FF),
                            Color(0xFF0D6BFF),
                            Color(0xFF062C80)
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    color = Color(0xFFC2EDFF).copy(alpha = 0.85f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = "Iniciar sesión",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}
