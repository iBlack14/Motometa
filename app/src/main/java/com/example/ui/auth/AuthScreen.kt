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
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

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

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var attemptedAuto by remember { mutableStateOf(false) }

    LaunchedEffect(credentialManager) {
        if (!attemptedAuto) {
            attemptedAuto = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    fun launchGoogleSignIn() {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthObsidianBottom)
    ) {
        val heroHeight = (maxHeight * 0.46f).coerceIn(290.dp, 420.dp)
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
                    verticalArrangement = Arrangement.spacedBy(26.dp)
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
                        modifier = Modifier.padding(top = 8.dp)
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
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header Row: "Iniciar sesión" + glowing cloud badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                text = "Conecta tu cuenta de Google para respaldar tu progreso.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = AuthMutedText
                            )
                        }
                    }

                    // Cloud Sync Feature Highlights
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CloudBenefitRow(
                            icon = Icons.Outlined.CloudDone,
                            title = "Respaldo automático en la nube",
                            subtitle = "Tu moto, metas y aportes guardados en Firebase."
                        )
                        CloudBenefitRow(
                            icon = Icons.Outlined.Devices,
                            title = "Disponible en cualquier equipo",
                            subtitle = "Recupera todo al instante con tu cuenta de Google."
                        )
                        CloudBenefitRow(
                            icon = Icons.Outlined.VerifiedUser,
                            title = "Acceso privado y seguro",
                            subtitle = "Solo tú puedes ver y editar tus registros."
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

                    Spacer(modifier = Modifier.height(6.dp))

                    // Signature Brushed-Metallic Ignition Button + Glowing Power Sphere
                    MetallicIgnitionButton(
                        text = if (isLoading) "Conectando..." else "Continuar con Google",
                        isLoading = isLoading,
                        onClick = ::launchGoogleSignIn
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Bottom Cloud Security Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = AuthCyanRim.copy(alpha = 0.90f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Datos sincronizados en tu nube segura",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.80f)
                        )
                    }
                }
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AuthElectricBlue.copy(alpha = 0.16f))
                    .border(1.dp, AuthCyanRim.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AuthCyanRim,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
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
                enabled = !isLoading,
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
                fontSize = 17.5.sp,
                letterSpacing = (-0.2).sp
            ),
            color = Color(0xFF0A0F17),
            modifier = Modifier.padding(end = 42.dp)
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
                    contentDescription = "Continuar con Google",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}
