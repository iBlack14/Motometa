package com.example.ui.intro

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val view = LocalView.current
    DisposableEffect(view) {
        val controller = runCatching {
            val window = (view.context as? Activity)?.window
            window?.let { WindowCompat.getInsetsController(it, view) }
        }.getOrNull()
        val prevStatus = controller?.isAppearanceLightStatusBars ?: true
        val prevNav = controller?.isAppearanceLightNavigationBars ?: true
        runCatching {
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
        onDispose {
            runCatching {
                controller?.isAppearanceLightStatusBars = prevStatus
                controller?.isAppearanceLightNavigationBars = prevNav
            }
        }
    }

    val isoScale = remember { Animatable(0.45f) }
    val isoAlpha = remember { Animatable(0f) }
    val barProgress = remember { Animatable(0f) }
    var showFullLogo by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "splash_rings")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_scale"
    )
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )

    LaunchedEffect(Unit) {
        isoAlpha.animateTo(1f, animationSpec = tween(260))
        isoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
        delay(220L)
        showFullLogo = true
        barProgress.animateTo(1f, animationSpec = tween(1050, easing = FastOutSlowInEasing))
        delay(240L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A2E7A),
                        Color(0xFF051332),
                        Color(0xFF040914)
                    ),
                    radius = 1200f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Subtle animated electric-cyan speed glow rings behind brand emblem
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.47f)
            drawCircle(
                color = Color(0xFF28B9FF).copy(alpha = ringAlpha),
                radius = 120.dp.toPx() * ringScale,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1E9BFF).copy(alpha = 0.24f), Color.Transparent),
                    center = center,
                    radius = 190.dp.toPx()
                ),
                radius = 190.dp.toPx(),
                center = center
            )
            // Subtle diagonal speed streaks
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = 0.14f), Color.Transparent)
                ),
                start = Offset(0f, size.height * 0.28f),
                end = Offset(size.width, size.height * 0.08f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0xFF00E5FF).copy(alpha = 0.10f), Color.Transparent)
                ),
                start = Offset(0f, size.height * 0.80f),
                end = Offset(size.width, size.height * 0.62f),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Stage 1: Official M isotipo swoops in, Stage 2: expands to full M MOTOMETA wordmark
            Box(
                modifier = Modifier.height(104.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !showFullLogo,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(220))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.brand_isotipo_m),
                        contentDescription = "Isotipo MotoMeta",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(92.dp)
                            .scale(isoScale.value)
                            .alpha(isoAlpha.value)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showFullLogo,
                    enter = fadeIn(tween(380)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it / 4 }
                    )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.brand_logo_light),
                        contentDescription = "MotoMeta",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .height(82.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = showFullLogo,
                enter = fadeIn(tween(420))
            ) {
                Text(
                    text = "Tu meta, sobre dos ruedas",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFFD0E7FF).copy(alpha = 0.85f)
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Sleek glowing cyan loading accent line
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barProgress.value.coerceIn(0f, 1f))
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0A6CFF), Color(0xFF28E0FF))
                            )
                        )
                )
            }
        }
    }
}
