package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.sin

data class MotoToastData(
    val id: Long,
    val message: String
)

private enum class ToastKind {
    SUCCESS,
    INFO,
    DELETE,
    ERROR
}

private data class ToastSpec(
    val tag: String,
    val title: String,
    val subtitle: String,
    val badge: ToastBadgeKind,
    val accent: Color,
    val secondaryAccent: Color,
    val kind: ToastKind,
    val durationMillis: Long
)

private fun resolveToastSpec(raw: String): ToastSpec {
    val lower = raw.lowercase()
    return when {
        "aporte registrado" in lower -> ToastSpec(
            tag = "AHORRO",
            title = "¡Aporte registrado!",
            subtitle = "Tu meta ya subió en tiempo real",
            badge = ToastBadgeKind.SAVINGS_COIN,
            accent = Color(0xFF10B981),
            secondaryAccent = Color(0xFF3CE0D5),
            kind = ToastKind.SUCCESS,
            durationMillis = 3200L
        )
        "moto se guard" in lower -> ToastSpec(
            tag = "GARAJE",
            title = "Moto guardada",
            subtitle = "Ficha y objetivo sincronizados",
            badge = ToastBadgeKind.MOTO_SPEED,
            accent = Color(0xFF2693FF),
            secondaryAccent = Color(0xFF56D6FF),
            kind = ToastKind.INFO,
            durationMillis = 3200L
        )
        "preferencias actualizadas" in lower -> ToastSpec(
            tag = "PERFIL",
            title = "Preferencias actualizadas",
            subtitle = "Moneda y meta listas en la nube",
            badge = ToastBadgeKind.TUNE_PREFS,
            accent = Color(0xFF2DD4BF),
            secondaryAccent = Color(0xFF38BDF8),
            kind = ToastKind.SUCCESS,
            durationMillis = 3000L
        )
        "meta creada" in lower -> ToastSpec(
            tag = "NUEVA META",
            title = "Meta creada",
            subtitle = "Lista para recibir tus aportes",
            badge = ToastBadgeKind.GOAL_FLAG,
            accent = Color(0xFF3B82F6),
            secondaryAccent = Color(0xFF38BDF8),
            kind = ToastKind.INFO,
            durationMillis = 3200L
        )
        "meta actualizada" in lower -> ToastSpec(
            tag = "META",
            title = "Meta actualizada",
            subtitle = "Cambios guardados en la nube",
            badge = ToastBadgeKind.CHECK_SUCCESS,
            accent = Color(0xFF14B8A6),
            secondaryAccent = Color(0xFF5EEAD4),
            kind = ToastKind.SUCCESS,
            durationMillis = 3000L
        )
        "cuenta guardada" in lower -> ToastSpec(
            tag = "CUENTA Y QR",
            title = "Cuenta guardada",
            subtitle = "Lista para copiar y compartir",
            badge = ToastBadgeKind.CHECK_SUCCESS,
            accent = Color(0xFF10B981),
            secondaryAccent = Color(0xFF38BDF8),
            kind = ToastKind.SUCCESS,
            durationMillis = 3000L
        )
        "cuenta actualizada" in lower -> ToastSpec(
            tag = "CUENTA Y QR",
            title = "Cuenta actualizada",
            subtitle = "Cambios guardados en la nube",
            badge = ToastBadgeKind.CHECK_SUCCESS,
            accent = Color(0xFF14B8A6),
            secondaryAccent = Color(0xFF5EEAD4),
            kind = ToastKind.SUCCESS,
            durationMillis = 3000L
        )
        "copiad" in lower -> ToastSpec(
            tag = "COPIADO",
            title = raw,
            subtitle = "Listo para pegar y compartir",
            badge = ToastBadgeKind.CHECK_SUCCESS,
            accent = Color(0xFF2693FF),
            secondaryAccent = Color(0xFF56D6FF),
            kind = ToastKind.INFO,
            durationMillis = 2200L
        )
        "eliminad" in lower -> ToastSpec(
            tag = "ACTUALIZADO",
            title = raw,
            subtitle = "Tu historial se sincronizó",
            badge = ToastBadgeKind.DELETE_TRASH,
            accent = Color(0xFFF59E0B),
            secondaryAccent = Color(0xFFFCD34D),
            kind = ToastKind.DELETE,
            durationMillis = 3000L
        )
        "error" in lower || "no se pudo" in lower || "ocurri" in lower ||
            "debes" in lower || "inválid" in lower || "falta" in lower ||
            "permiso" in lower || "ingresa" in lower -> ToastSpec(
            tag = "ATENCIÓN",
            title = "No se pudo completar",
            subtitle = raw,
            badge = ToastBadgeKind.ERROR_ALERT,
            accent = Color(0xFFFF5C77),
            secondaryAccent = Color(0xFFFF9A8B),
            kind = ToastKind.ERROR,
            durationMillis = 4400L
        )
        else -> ToastSpec(
            tag = "LISTO",
            title = raw,
            subtitle = "Sincronizado en la nube",
            badge = ToastBadgeKind.CHECK_SUCCESS,
            accent = Color(0xFF2693FF),
            secondaryAccent = Color(0xFF3CE0D5),
            kind = ToastKind.INFO,
            durationMillis = 3000L
        )
    }
}

/**
 * Dynamic-Island-inspired dark obsidian glass status pill with bespoke animated vector
 * badges, subtle specular light sheen, neon countdown runner, micro-shake on errors,
 * and tap/swipe-up dismissal. Never obscures bottom CTAs or the floating navigation dock.
 */
@Composable
fun MotoToastHost(
    toast: MotoToastData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = toast,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { -it - 48 }
            ) + fadeIn(tween(220)) + scaleIn(initialScale = 0.90f, animationSpec = tween(240))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(190),
                    targetOffsetY = { -it - 32 }
                ) + fadeOut(tween(150)) + scaleOut(targetScale = 0.92f, animationSpec = tween(170)))
        },
        modifier = modifier,
        label = "moto_status_toast"
    ) { current ->
        if (current != null) {
            MotoStatusToastCard(
                data = current,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun MotoStatusToastCard(
    data: MotoToastData,
    onDismiss: () -> Unit
) {
    val spec = remember(data.message) { resolveToastSpec(data.message) }
    val haptic = LocalHapticFeedback.current
    val progress = remember(data.id) { Animatable(1f) }
    val sheenProgress = remember(data.id) { Animatable(-0.3f) }
    val shake = remember(data.id) { Animatable(0f) }

    LaunchedEffect(data.id) {
        haptic.performHapticFeedback(
            if (spec.kind == ToastKind.ERROR) {
                HapticFeedbackType.LongPress
            } else {
                HapticFeedbackType.TextHandleMove
            }
        )
        sheenProgress.animateTo(
            targetValue = 1.35f,
            animationSpec = tween(durationMillis = 820, easing = LinearEasing)
        )
    }
    LaunchedEffect(data.id) {
        if (spec.kind == ToastKind.ERROR) {
            shake.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = LinearEasing)
            )
        }
    }
    LaunchedEffect(data.id) {
        progress.snapTo(1f)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = spec.durationMillis.toInt(),
                easing = LinearEasing
            )
        )
        onDismiss()
    }

    val shakeOffsetX = if (spec.kind == ToastKind.ERROR) {
        (sin(shake.value * Math.PI * 6) * (1f - shake.value) * 14.0).roundToInt()
    } else 0

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0B1424),
        shadowElevation = 16.dp,
        border = BorderStroke(
            width = 1.3.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    spec.accent.copy(alpha = 0.78f),
                    spec.secondaryAccent.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.16f)
                )
            )
        ),
        modifier = Modifier
            .offset { IntOffset(shakeOffsetX, 0) }
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .clip(RoundedCornerShape(24.dp))
            .pointerInput(data.id) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -18f) onDismiss()
                }
            }
            .clickable(onClick = onDismiss)
            .testTag("moto_status_toast")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF13223B),
                            Color(0xFF0A1220),
                            Color(0xFF0E1A2E)
                        )
                    )
                )
                .drawWithContent {
                    drawContent()
                    // Subtle glossy light sweep across arrival
                    val x = sheenProgress.value * size.width
                    val sweepWidth = size.width * 0.28f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            start = Offset(x - sweepWidth, 0f),
                            end = Offset(x + sweepWidth, size.height)
                        )
                    )
                    // Crisp top specular rim line
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(size.width * 0.1f, 1.5f),
                        end = Offset(size.width * 0.9f, 1.5f),
                        strokeWidth = 1.5f
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Custom animated SVG-style vector badge
                MotoToastAnimatedBadge(
                    kind = spec.badge,
                    accent = spec.accent,
                    secondaryAccent = spec.secondaryAccent,
                    triggerKey = data.id,
                    modifier = Modifier.size(48.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(spec.accent.copy(alpha = 0.18f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = spec.tag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = spec.secondaryAccent,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.1).sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB5C5DC),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_toast_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar aviso",
                            tint = Color(0xFFD5E1F2),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Neon countdown runner bar with glowing head
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.07f))
            ) {
                val frac = progress.value.coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(spec.accent, spec.secondaryAccent)
                            )
                        )
                ) {
                    if (frac > 0.04f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(10.dp)
                                .height(3.dp)
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }
    }
}
