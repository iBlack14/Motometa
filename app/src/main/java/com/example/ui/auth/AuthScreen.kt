package com.example.ui.auth

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.ui.components.MotoMetaWordmarkLogo
import com.example.ui.components.pressScale

private enum class AuthMode {
    LOGIN,
    REGISTER
}

// Auth-exclusive dark electric-blue & obsidian carbon motorsport palette
private val AuthDeepNavy = Color(0xFF031547)
private val AuthObsidian = Color(0xFF0A0F17)
private val AuthObsidianBottom = Color(0xFF070B11)
private val AuthFieldBg = Color(0xFF0C1422)
private val AuthFieldBorderIdle = Color(0xFF2B394F)
private val AuthCardBg = Color(0xFF0E1726)
private val AuthCardBorder = Color(0xFF23324A)
private val AuthElectricBlue = Color(0xFF2693FF)
private val AuthCyanRim = Color(0xFF56C3FF)
private val AuthDivider = Color(0xFF33435B)
private val AuthMutedText = Color(0xFF8FA1B8)
private val AuthErrorRose = Color(0xFFFF6B81)
private val AuthSuccessAqua = Color(0xFF3CE0D5)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val credentialManager = remember(context) { safeCreateCredentialManager(context) }
    val hasGms = remember(context) { isGooglePlayServicesInstalled(context) }
    val onHuawei = remember { isHuaweiDevice() }

    // Keep system status/nav bar icons bright white while this dark hero login screen is displayed
    DisposableEffect(view) {
        val controller = runCatching {
            val window = (view.context as? Activity)?.window
            window?.let { WindowCompat.getInsetsController(it, view) }
        }.getOrNull()
        val prevLightStatus = controller?.isAppearanceLightStatusBars ?: true
        val prevLightNav = controller?.isAppearanceLightNavigationBars ?: true
        runCatching {
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
        onDispose {
            runCatching {
                controller?.isAppearanceLightStatusBars = prevLightStatus
                controller?.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }
    var isResetLoading by remember { mutableStateOf(false) }
    var resetDialogError by remember { mutableStateOf<String?>(null) }

    var attemptedAuto by remember { mutableStateOf(false) }
    val isBusy = isEmailLoading || isGoogleLoading

    LaunchedEffect(credentialManager) {
        if (!attemptedAuto) {
            attemptedAuto = true
            resumePendingBrowserSignIn(
                context = context,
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

    fun submitEmailForm() {
        if (isBusy) return
        errorMessage = null
        infoMessage = null
        isEmailLoading = true
        when (mode) {
            AuthMode.LOGIN -> signInWithEmail(
                email = email,
                password = password,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
                scope = scope,
                context = context
            )
            AuthMode.REGISTER -> registerWithEmail(
                displayName = displayName,
                email = email,
                password = password,
                confirmPassword = confirmPassword,
                onAuthSuccess = {
                    isEmailLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
                scope = scope,
                context = context
            )
        }
    }

    fun launchGoogleAuth() {
        if (isBusy) return
        errorMessage = null
        infoMessage = null
        isGoogleLoading = true
        if (hasGms) {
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
        } else {
            onBrowserGoogleSignInClicked(
                context = context,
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
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthObsidianBottom)
    ) {
        val heroHeight = (maxHeight * 0.36f).coerceIn(220.dp, 330.dp)
        val waveOverlap = 42.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .imePadding()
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    MotoMetaWordmarkLogo(
                        onDarkBackground = true,
                        height = 34.dp
                    )

                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                        label = "hero_headline"
                    ) { activeMode ->
                        Text(
                            text = if (activeMode == AuthMode.LOGIN) {
                                "Vuelve\na tu\ngaraje"
                            } else {
                                "Crea\ntu\ngaraje"
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 40.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                WaveTransitionCap(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(waveOverlap + 14.dp)
                        .align(Alignment.BottomCenter)
                )
            }

            // --- 2. Dark Obsidian Carbon Form Sheet ---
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
                    .padding(top = 2.dp, bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    // Header Row: "Iniciar sesión" + "Crear cuenta ↗"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedContent(
                            targetState = mode,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                            label = "auth_title"
                        ) { activeMode ->
                            Text(
                                text = if (activeMode == AuthMode.LOGIN) "Iniciar sesión" else "Crear cuenta",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp
                                ),
                                color = Color.White
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button, enabled = !isBusy) {
                                    mode = if (mode == AuthMode.LOGIN) AuthMode.REGISTER else AuthMode.LOGIN
                                    errorMessage = null
                                    infoMessage = null
                                }
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 8.dp)
                                .testTag(if (mode == AuthMode.LOGIN) "tab_register" else "tab_login"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (mode == AuthMode.LOGIN) "Crear cuenta" else "Iniciar sesión",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp
                                ),
                                color = AuthCyanRim
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowOutward,
                                contentDescription = null,
                                tint = AuthCyanRim,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Email & Password Fields (Works on Huawei, Honor, Samsung, Xiaomi, etc.)
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                        label = "auth_fields"
                    ) { activeMode ->
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (activeMode == AuthMode.REGISTER) {
                                NeonDarkField(
                                    label = "Nombre o apodo",
                                    value = displayName,
                                    onValueChange = {
                                        displayName = it.take(60)
                                        errorMessage = null
                                    },
                                    placeholder = "Tu nombre de piloto",
                                    leadingIcon = Icons.Outlined.Person,
                                    imeAction = ImeAction.Next,
                                    testTag = "auth_name_input"
                                )
                            }

                            NeonDarkField(
                                label = "Correo electrónico",
                                value = email,
                                onValueChange = {
                                    email = it.take(100)
                                    errorMessage = null
                                    infoMessage = null
                                },
                                placeholder = "nombre@correo.com",
                                leadingIcon = Icons.Outlined.Email,
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                testTag = "auth_email_input"
                            )

                            NeonDarkField(
                                label = "Contraseña",
                                value = password,
                                onValueChange = {
                                    password = it.take(128)
                                    errorMessage = null
                                },
                                placeholder = "••••••••••",
                                leadingIcon = Icons.Outlined.Lock,
                                isPassword = true,
                                passwordVisible = showPassword,
                                onTogglePassword = { showPassword = !showPassword },
                                imeAction = if (activeMode == AuthMode.LOGIN) ImeAction.Done else ImeAction.Next,
                                onDone = { if (activeMode == AuthMode.LOGIN) submitEmailForm() },
                                testTag = "auth_password_input"
                            )

                            if (activeMode == AuthMode.REGISTER) {
                                PasswordStrengthBar(password = password)

                                NeonDarkField(
                                    label = "Confirmar contraseña",
                                    value = confirmPassword,
                                    onValueChange = {
                                        confirmPassword = it.take(128)
                                        errorMessage = null
                                    },
                                    placeholder = "Repite tu contraseña",
                                    leadingIcon = Icons.Outlined.Lock,
                                    isPassword = true,
                                    passwordVisible = showPassword,
                                    isError = confirmPassword.isNotEmpty() && confirmPassword != password,
                                    imeAction = ImeAction.Done,
                                    onDone = { submitEmailForm() },
                                    testTag = "auth_confirm_password_input"
                                )
                                if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                    Text(
                                        text = "Las contraseñas no coinciden",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AuthErrorRose
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = "¿Olvidaste tu contraseña?",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        ),
                                        color = AuthCyanRim,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(role = Role.Button, enabled = !isBusy) {
                                                resetEmail = email
                                                resetDialogError = null
                                                showResetDialog = true
                                            }
                                            .padding(horizontal = 6.dp, vertical = 10.dp)
                                            .testTag("forgot_password_button")
                                    )
                                }
                            }
                        }
                    }

                    // Success Info Banner (e.g. password reset email sent)
                    infoMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AuthSuccessAqua.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AuthSuccessAqua.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFB5F7F1),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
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

                    // Signature Brushed-Metallic Ignition Button
                    MetallicIgnitionButton(
                        text = when {
                            isEmailLoading -> "Conectando..."
                            mode == AuthMode.LOGIN -> "Entrar a mi garaje"
                            else -> "Crear mi cuenta"
                        },
                        isLoading = isEmailLoading,
                        enabled = !isBusy,
                        onClick = ::submitEmailForm
                    )

                    // Divider: alternative Google sign-in
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthCardBorder)
                        Text(
                            text = if (onHuawei && !hasGms) "O ACCESO RÁPIDO" else "O CONTINÚA CON",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = AuthMutedText
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthCardBorder)
                    }

                    // Secondary Google Sign-In Button (uses Credential Manager with GMS, browser OAuth on Huawei without GMS)
                    GoogleSecondaryButton(
                        text = when {
                            isGoogleLoading -> "Conectando con Google..."
                            !hasGms -> "Google por navegador"
                            else -> "Continuar con Google"
                        },
                        subtitle = if (!hasGms) "Para equipos sin Google Play" else null,
                        isLoading = isGoogleLoading,
                        enabled = !isBusy,
                        onClick = ::launchGoogleAuth
                    )

                    // Bottom Cloud Security Badge
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = AuthCyanRim.copy(alpha = 0.88f),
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

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { if (!isResetLoading) showResetDialog = false },
            containerColor = AuthCardBg,
            titleContentColor = Color.White,
            textContentColor = AuthMutedText,
            title = {
                Text(
                    text = "Recuperar contraseña",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Te enviaremos un enlace seguro a tu correo para crear una nueva contraseña.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                        color = AuthMutedText
                    )
                    NeonDarkField(
                        label = "Correo electrónico",
                        value = resetEmail,
                        onValueChange = {
                            resetEmail = it.take(100)
                            resetDialogError = null
                        },
                        placeholder = "nombre@correo.com",
                        leadingIcon = Icons.Outlined.Email,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                        testTag = "reset_email_input"
                    )
                    resetDialogError?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = AuthErrorRose
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isResetLoading,
                    onClick = { showResetDialog = false }
                ) {
                    Text("Cancelar", color = AuthMutedText)
                }
            },
            confirmButton = {
                Button(
                    enabled = !isResetLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuthElectricBlue,
                        contentColor = Color.White
                    ),
                    onClick = {
                        isResetLoading = true
                        resetDialogError = null
                        sendPasswordReset(
                            email = resetEmail,
                            onSuccess = {
                                isResetLoading = false
                                showResetDialog = false
                                infoMessage = "Revisamos tu solicitud: si el correo está registrado, recibirás un enlace para restablecer tu contraseña."
                            },
                            onError = { msg ->
                                isResetLoading = false
                                resetDialogError = msg
                            },
                            scope = scope,
                            context = context
                        )
                    },
                    modifier = Modifier.testTag("send_reset_email_button")
                ) {
                    if (isResetLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Enviar enlace")
                    }
                }
            }
        )
    }
}

@Composable
private fun GoogleSecondaryButton(
    text: String,
    subtitle: String?,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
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
            .testTag("google_sign_in_button"),
        shape = CircleShape,
        color = AuthCardBg,
        border = BorderStroke(1.2.dp, AuthCyanRim.copy(alpha = 0.50f))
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
            } else if (subtitle != null) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = AuthCyanRim,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "G",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        ),
                        color = Color(0xFF0A4DA2)
                    )
                }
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
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = AuthMutedText
                    )
                }
            }
        }
    }
}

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
private fun NeonDarkField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    testTag: String,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> AuthErrorRose
            focused -> AuthElectricBlue
            else -> AuthFieldBorderIdle
        },
        animationSpec = tween(200),
        label = "field_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) Color.White else Color.White.copy(alpha = 0.80f),
        animationSpec = tween(200),
        label = "field_icon"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            ),
            color = Color.White.copy(alpha = 0.94f)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .then(
                    if (focused && !isError) {
                        Modifier.shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = AuthElectricBlue.copy(alpha = 0.65f),
                            spotColor = AuthCyanRim.copy(alpha = 0.55f)
                        )
                    } else Modifier
                )
                .clip(RoundedCornerShape(14.dp))
                .background(AuthFieldBg)
                .border(
                    width = if (focused || isError) 1.8.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(start = 14.dp, end = if (onTogglePassword != null) 4.dp else 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(AuthDivider)
                )
                Spacer(modifier = Modifier.width(12.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = AuthMutedText
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(AuthCyanRim),
                        visualTransformation = if (isPassword && !passwordVisible) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                            imeAction = imeAction
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onDone?.invoke() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .testTag(testTag)
                    )
                }

                if (onTogglePassword != null) {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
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
            .height(62.dp)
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
            .testTag("auth_submit_button"),
        contentAlignment = Alignment.Center
    ) {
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

        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.5.sp,
                letterSpacing = (-0.2).sp
            ),
            color = Color(0xFF0A0F17),
            modifier = Modifier.padding(start = 12.dp, end = 48.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 7.dp)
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
                    contentDescription = "Entrar",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

@Composable
private fun PasswordStrengthBar(password: String) {
    if (password.isEmpty()) return
    var score = 0
    if (password.length >= 8) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++

    val (label, color, progress) = when (score) {
        0, 1 -> Triple("Seguridad débil (mín. 8 caracteres)", AuthErrorRose, 0.28f)
        2 -> Triple("Seguridad media", AuthCyanRim, 0.6f)
        else -> Triple("Seguridad fuerte", AuthSuccessAqua, 1f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape),
            color = color,
            trackColor = AuthFieldBorderIdle,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}
