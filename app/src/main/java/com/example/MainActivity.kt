package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import com.example.data.OnboardingPreferences
import com.example.ui.MotoMetaApp
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.intro.OnboardingScreen
import com.example.ui.intro.SplashScreen
import com.example.ui.theme.MotoMetaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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
        setContent {
            MotoMetaTheme {
                MotoMetaRoot()
            }
        }
    }
}

@Composable
private fun MotoMetaRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val onboardingPrefs = remember(context) { OnboardingPreferences(context) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var stage by remember { mutableStateOf(AppLaunchStage.SPLASH) }
    var splashDone by remember { mutableStateOf(false) }
    var prefsChecked by remember { mutableStateOf(false) }
    var onboardingDone by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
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
                    currentUser = Firebase.auth.currentUser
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
