package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OnboardingPreferences
import com.example.notifications.EfectibankPaymentBus
import com.example.notifications.GmailEfectibankSync
import androidx.lifecycle.lifecycleScope
import com.example.ui.MotoMetaApp
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.safeCreateCredentialManager
import com.example.ui.auth.safeFirebaseAuth
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.intro.OnboardingScreen
import com.example.ui.intro.SplashScreen
import com.example.ui.theme.MotoMetaTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class AppLaunchStage {
    SPLASH,
    ONBOARDING,
    AUTH,
    HOME
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    Color.Transparent.toArgb(),
                    Color.Transparent.toArgb()
                ),
                navigationBarStyle = SystemBarStyle.light(
                    Color.Transparent.toArgb(),
                    Color.Transparent.toArgb()
                )
            )
        }.onFailure { err ->
            Log.w("MainActivity", "enableEdgeToEdge skipped: ${err.message}")
        }
        EfectibankPaymentBus.emitFromIntent(intent)
        handleGmailOAuthIntent(intent)
        setContent {
            MotoMetaTheme {
                MotoMetaRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        EfectibankPaymentBus.emitFromIntent(intent)
        handleGmailOAuthIntent(intent)
    }

    private fun handleGmailOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != GmailEfectibankSync.REDIRECT_SCHEME) return
        lifecycleScope.launch {
            val result = GmailEfectibankSync.handleOAuthRedirect(applicationContext, uri)
            result?.onSuccess { payments ->
                payments.firstOrNull()?.let { EfectibankPaymentBus.emit(it) }
            }
            intent.data = null
        }
    }
}

@Composable
private fun MotoMetaRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var startupError by remember {
        mutableStateOf(
            MotoMetaApplication.firebaseStartupError
                ?: MotoMetaApplication.consumeLastCrash(context)
        )
    }

    val onboardingPrefs = remember(context) { OnboardingPreferences(context) }
    val credentialManager = remember(context) { safeCreateCredentialManager(context) }
    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }

    if (startupError != null) {
        StartupRecoveryScreen(
            detail = startupError.orEmpty(),
            onRetry = {
                MotoMetaApplication.clearLastCrash(context)
                MotoMetaApplication.firebaseStartupError = null
                startupError = null
            }
        )
        return
    }

    var stage by remember { mutableStateOf(AppLaunchStage.SPLASH) }
    var splashDone by remember { mutableStateOf(false) }
    var prefsChecked by remember { mutableStateOf(false) }
    var onboardingDone by remember { mutableStateOf(false) }
    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(runCatching { firebaseAuth?.currentUser }.getOrNull())
    }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = runCatching { auth.currentUser }.getOrNull()
            }
            runCatching { firebaseAuth.addAuthStateListener(listener) }
            onDispose {
                runCatching { firebaseAuth.removeAuthStateListener(listener) }
            }
        }
    }

    LaunchedEffect(onboardingPrefs) {
        onboardingDone = onboardingPrefs.hasCompletedOnboarding()
        prefsChecked = true
    }

    LaunchedEffect(splashDone, prefsChecked, currentUser) {
        if (splashDone && prefsChecked) {
            stage = when {
                currentUser != null -> AppLaunchStage.HOME
                stage == AppLaunchStage.SPLASH && !onboardingDone -> AppLaunchStage.ONBOARDING
                stage == AppLaunchStage.ONBOARDING -> AppLaunchStage.ONBOARDING
                else -> AppLaunchStage.AUTH
            }
        }
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            fadeIn(tween(340)) togetherWith fadeOut(tween(240))
        },
        label = "app_launch_stage"
    ) { currentStage ->
        when (currentStage) {
            AppLaunchStage.SPLASH -> SplashScreen(
                onFinished = { splashDone = true }
            )
            AppLaunchStage.ONBOARDING -> OnboardingScreen(
                onComplete = {
                    scope.launch {
                        onboardingPrefs.setOnboardingCompleted(true)
                        onboardingDone = true
                        stage = if (currentUser != null) AppLaunchStage.HOME else AppLaunchStage.AUTH
                    }
                }
            )
            AppLaunchStage.AUTH -> AuthScreen(
                onAuthSuccess = {
                    currentUser = runCatching { safeFirebaseAuth(context)?.currentUser }.getOrNull()
                    if (currentUser != null) {
                        stage = AppLaunchStage.HOME
                    }
                }
            )
            AppLaunchStage.HOME -> {
                val user = currentUser
                if (user != null) {
                    key(user.uid) {
                        MotoMetaApp(
                            currentUser = user,
                            onSignOut = {
                                signOutFromFirebase(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = {
                                        currentUser = null
                                        stage = AppLaunchStage.AUTH
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupRecoveryScreen(
    detail: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF041645), Color(0xFF07101F))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0E1726),
            border = BorderStroke(1.dp, Color(0xFF284166)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Aviso",
                    tint = Color(0xFFF6C453),
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Hubo un problema al abrir MotoMeta",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Detectamos un fallo en el inicio anterior. Toca continuar o envíanos captura de este detalle:",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9FB0C7),
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF070B12),
                    border = BorderStroke(1.dp, Color(0xFF23324A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = detail.ifBlank { "Error de inicio desconocido" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = Color(0xFF7CD9FF),
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2693FF),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_retry_button")
                ) {
                    Text("Continuar e intentar de nuevo", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onRetry) {
                    Text("Ocultar aviso", color = Color(0xFF9FB0C7))
                }
            }
        }
    }
}
