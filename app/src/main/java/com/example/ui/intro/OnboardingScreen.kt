package com.example.ui.intro

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsMotorsports
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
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
import com.example.R
import com.example.ui.components.pressScale
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val badge: String,
    val title: String,
    val description: String
)

private val onboardingSlides = listOf(
    OnboardingSlide(
        badge = "GARAJE DIGITAL",
        title = "Tu moto soñada,\nsiempre a la vista",
        description = "Sube la foto de tu moto, guarda su ficha técnica y mantén tu objetivo claro todos los días."
    ),
    OnboardingSlide(
        badge = "METAS POR CATEGORÍA",
        title = "Organiza cada\npeso de tu ahorro",
        description = "Separa objetivos para la moto, casco, escape, mantenimiento o seguro con progreso en tiempo real."
    ),
    OnboardingSlide(
        badge = "PROGRESO MENSUAL",
        title = "Domina tu ritmo\ncon gráficos vivos",
        description = "Analiza tus aportes mes a mes, mide tu avance acumulado y proyecta cuándo la tendrás en tus manos."
    )
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit
) {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { onboardingSlides.size })
    val isLastPage = pagerState.currentPage == onboardingSlides.lastIndex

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF041645),
                        Color(0xFF071123),
                        Color(0xFF050810)
                    )
                )
            )
    ) {
        // Subtle ambient celeste top glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A84FF).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.22f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.5f, size.height * 0.22f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Official M Isotipo on left + "Omitir" pill on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.brand_isotipo_m),
                        contentDescription = "Isotipo MotoMeta",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "${pagerState.currentPage + 1}/${onboardingSlides.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFFA8C7E8)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onComplete()
                        }
                        .testTag("onboarding_skip_button")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLastPage) "Cerrar" else "Omitir",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // Dynamic Swipable Slides
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) { page ->
                val slide = onboardingSlides[page]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 18.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Illustrated / Animated Visual Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        when (page) {
                            0 -> GarageVisualCard()
                            1 -> GoalsVisualCard()
                            else -> ChartsVisualCard()
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Slide Copy
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0E74FF).copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color(0xFF42C8FF).copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = slide.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = Color(0xFF7CD9FF),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 31.sp,
                                lineHeight = 35.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = slide.description,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 22.sp
                            ),
                            color = Color(0xFFB3C5DC),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Bottom Navigation Row: Expanding Pill Dots + "Siguiente" / "Empezar"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Animated expanding celeste pill indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(onboardingSlides.size) { index ->
                        val active = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 28.dp else 8.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "pager_dot_w"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF1D8CFF), Color(0xFF39EAFF))
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.28f))
                                        )
                                    }
                                )
                        )
                    }
                }

                // Dynamic "Siguiente" -> "Empezar" Pill Button
                val nextInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .height(54.dp)
                        .pressScale(nextInteraction, 0.94f)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF1A8BFF).copy(alpha = 0.55f),
                            spotColor = Color(0xFF28D8FF).copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0E74FF), Color(0xFF25C2FF))
                            )
                        )
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (isLastPage) {
                                onComplete()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        }
                        .testTag("onboarding_next_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedContent(
                            targetState = isLastPage,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                            label = "next_label"
                        ) { last ->
                            Text(
                                text = if (last) "Empezar" else "Siguiente",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                ),
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = if (isLastPage) Icons.Rounded.PowerSettingsNew else Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GarageVisualCard() {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF0C172B),
        border = BorderStroke(1.2.dp, Color(0xFF39C6FF).copy(alpha = 0.42f)),
        shadowElevation = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_moto_hero),
                contentDescription = "Vista previa de moto en garaje",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF050D1E).copy(alpha = 0.90f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                SlidePillChip("Foto HD")
                SlidePillChip("2025 • 600 cc")
                SlidePillChip("Valor Meta")
            }
        }
    }
}

@Composable
private fun SlidePillChip(text: String) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF0B1C38).copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color(0xFF42C8FF).copy(alpha = 0.50f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun GoalsVisualCard() {
    val rows: List<Triple<ImageVector, String, Float>> = listOf(
        Triple(Icons.Rounded.TwoWheeler, "Mi Moto Principal", 0.72f),
        Triple(Icons.Rounded.SportsMotorsports, "Casco y Chaqueta", 0.88f),
        Triple(Icons.Rounded.LocalFireDepartment, "Escape Deportivo", 0.45f),
        Triple(Icons.Rounded.Build, "Mantenimiento", 0.60f),
        Triple(Icons.Rounded.Shield, "Seguro Anual", 0.94f)
    )
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF0C172B).copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, Color(0xFF39C6FF).copy(alpha = 0.36f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            rows.forEach { (icon, title, pct) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color(0xFF147BFF).copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color(0xFF5CE1FF),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = "${(pct * anim.value * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF6ADFFF)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((pct * anim.value).coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF0E74FF), Color(0xFF39EAFF))
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartsVisualCard() {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, animationSpec = tween(950, easing = FastOutSlowInEasing))
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF0C172B).copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, Color(0xFF39C6FF).copy(alpha = 0.36f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CRECIMIENTO MENSUAL",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = Color(0xFF8FB3D9)
                    )
                    Text(
                        text = "+24% vs. mes anterior",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF4BE7FF)
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.brand_logo_light),
                    contentDescription = "MotoMeta",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(24.dp)
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(165.dp)
            ) {
                val values = listOf(0.32f, 0.48f, 0.42f, 0.65f, 0.58f, 0.80f, 0.72f, 0.92f)
                val barSlot = size.width / values.size
                val barW = barSlot * 0.54f
                val maxH = size.height - 20.dp.toPx()
                val pts = mutableListOf<Offset>()

                for (i in 0..2) {
                    val y = size.height - 10.dp.toPx() - maxH * (i / 2f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.09f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                values.forEachIndexed { idx, v ->
                    val h = maxH * v * anim.value
                    val x = barSlot * idx + (barSlot - barW) / 2f
                    val y = size.height - 10.dp.toPx() - h
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF39EAFF).copy(alpha = 0.85f), Color(0xFF0E6FFF).copy(alpha = 0.28f))
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    pts.add(Offset(x + barW / 2f, y))
                }

                if (pts.size > 1) {
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val cx = (pts[i - 1].x + pts[i].x) / 2f
                            cubicTo(cx, pts[i - 1].y, cx, pts[i].y, pts[i].x, pts[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.88f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
