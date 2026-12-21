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
import com.example.data.ActiveSessionUser
import com.example.data.LocalAuthRepository
import com.example.data.MotoMetaDatabase
import com.example.ui.MotoMetaApp
import com.example.ui.auth.AuthScreen
import com.example.ui.intro.OnboardingScreen
import com.example.ui.intro.SplashScreen
import com.example.ui.theme.MotoMetaTheme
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
    val database = remember(context) { MotoMetaDatabase.getInstance(context) }
    val authRepository = remember(context, database) { LocalAuthRepository(context, database) }

    var stage by remember { mutableStateOf(AppLaunchStage.SPLASH) }
    var splashDone by remember { mutableStateOf(false) }
    var sessionChecked by remember { mutableStateOf(false) }
    var onboardingDone by remember { mutableStateOf(false) }
    var activeUser by remember { mutableStateOf<ActiveSessionUser?>(null) }

    LaunchedEffect(authRepository) {
        activeUser = authRepository.getPersistedSessionUser()
        onboardingDone = authRepository.hasCompletedOnboarding()
        sessionChecked = true
    }

    LaunchedEffect(splashDone, sessionChecked) {
        if (splashDone && sessionChecked && stage == AppLaunchStage.SPLASH) {
            stage = when {
                activeUser != null -> AppLaunchStage.HOME
                !onboardingDone -> AppLaunchStage.ONBOARDING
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
                        authRepository.setOnboardingCompleted(true)
                        onboardingDone = true
                        stage = if (activeUser != null) AppLaunchStage.HOME else AppLaunchStage.AUTH
                    }
                }
            )
            AppLaunchStage.AUTH -> AuthScreen(
                authRepository = authRepository,
                onAuthSuccess = { signedInUser ->
                    activeUser = signedInUser
                    stage = AppLaunchStage.HOME
                }
            )
            AppLaunchStage.HOME -> {
                val user = activeUser
                if (user != null) {
                    key(user.id) {
                        MotoMetaApp(
                            currentUser = user,
                            database = database,
                            authRepository = authRepository,
                            onSignOut = {
                                scope.launch {
                                    authRepository.signOut()
                                    activeUser = null
                                    stage = AppLaunchStage.AUTH
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
