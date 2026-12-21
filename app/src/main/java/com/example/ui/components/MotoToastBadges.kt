package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class ToastBadgeKind {
    CHECK_SUCCESS,
    SAVINGS_COIN,
    MOTO_SPEED,
    GOAL_FLAG,
    TUNE_PREFS,
    DELETE_TRASH,
    ERROR_ALERT
}

/**
 * Custom animated vector badges drawn with hardware-accelerated Compose Canvas paths
 * (self-drawing strokes, particle bursts, speed lines, and neon halo pulses).
 */
@Composable
internal fun MotoToastAnimatedBadge(
    kind: ToastBadgeKind,
    accent: Color,
    secondaryAccent: Color,
    triggerKey: Any,
    modifier: Modifier = Modifier.size(46.dp)
) {
    val drawProgress = remember(triggerKey) { Animatable(0f) }
    val burstProgress = remember(triggerKey) { Animatable(0f) }
    val popScale = remember(triggerKey) { Animatable(0.65f) }

    LaunchedEffect(triggerKey) {
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }
    LaunchedEffect(triggerKey) {
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(triggerKey) {
        burstProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing)
        )
    }

    val infinite = rememberInfiniteTransition(label = "badge_ambient")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_pulse"
    )

    val p = drawProgress.value
    val burst = burstProgress.value
    val sc = popScale.value

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f

        // 1. Expanding ambient glow halo
        val haloRadius = r * (1.05f + pulse * 0.32f)
        drawCircle(
            color = accent.copy(alpha = (1f - pulse) * 0.28f),
            radius = haloRadius,
            center = Offset(cx, cy)
        )

        // 2. Soft radial core glow + dark glass disc
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.18f
            ),
            radius = r * 1.18f,
            center = Offset(cx, cy)
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1A2942), Color(0xFF0C1526))
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // 3. Animated sweep ring around disc
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(accent, secondaryAccent, accent),
                center = Offset(cx, cy)
            ),
            startAngle = -90f,
            sweepAngle = 360f * p,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = size.minDimension * 0.055f, cap = StrokeCap.Round)
        )

        // 4. Radial celebration sparks for positive actions
        if (kind == ToastBadgeKind.CHECK_SUCCESS ||
            kind == ToastBadgeKind.SAVINGS_COIN ||
            kind == ToastBadgeKind.GOAL_FLAG ||
            kind == ToastBadgeKind.TUNE_PREFS
        ) {
            drawSparkBurst(
                cx = cx,
                cy = cy,
                baseRadius = r * 0.96f,
                spread = r * 0.44f * burst,
                alpha = (1f - burst).coerceIn(0f, 1f),
                primary = accent,
                secondary = secondaryAccent,
                count = if (kind == ToastBadgeKind.SAVINGS_COIN) 8 else 6
            )
        }

        // 5. Custom animated vector symbol inside
        scale(scale = sc, pivot = Offset(cx, cy)) {
            when (kind) {
                ToastBadgeKind.CHECK_SUCCESS -> drawSelfDrawingCheck(cx, cy, r, p, accent, secondaryAccent)
                ToastBadgeKind.SAVINGS_COIN -> drawSavingsCoin(cx, cy, r, p, burst, accent, secondaryAccent)
                ToastBadgeKind.MOTO_SPEED -> drawSpeedMotoEmblem(cx, cy, r, p, pulse, accent, secondaryAccent)
                ToastBadgeKind.GOAL_FLAG -> drawRacingFlag(cx, cy, r, p, pulse, accent, secondaryAccent)
                ToastBadgeKind.TUNE_PREFS -> drawSliderTuneEmblem(cx, cy, r, p, accent, secondaryAccent)
                ToastBadgeKind.DELETE_TRASH -> drawTrashEmblem(cx, cy, r, p, accent)
                ToastBadgeKind.ERROR_ALERT -> drawAlertTriangle(cx, cy, r, p, accent, secondaryAccent)
            }
        }
    }
}

private fun DrawScope.drawSparkBurst(
    cx: Float,
    cy: Float,
    baseRadius: Float,
    spread: Float,
    alpha: Float,
    primary: Color,
    secondary: Color,
    count: Int
) {
    if (alpha <= 0.01f) return
    for (i in 0 until count) {
        val angle = (i * (360f / count) - 35f) * (PI / 180.0)
        val dist = baseRadius + spread
        val px = cx + (cos(angle) * dist).toFloat()
        val py = cy + (sin(angle) * dist).toFloat()
        val color = if (i % 2 == 0) primary else secondary
        drawCircle(
            color = color.copy(alpha = alpha * 0.9f),
            radius = size.minDimension * if (i % 2 == 0) 0.042f else 0.028f,
            center = Offset(px, py)
        )
    }
}

private fun DrawScope.drawSelfDrawingCheck(
    cx: Float,
    cy: Float,
    r: Float,
    progress: Float,
    accent: Color,
    secondary: Color
) {
    val fullPath = Path().apply {
        moveTo(cx - r * 0.42f, cy + r * 0.02f)
        lineTo(cx - r * 0.12f, cy + r * 0.34f)
        lineTo(cx + r * 0.46f, cy - r * 0.30f)
    }
    val dest = Path()
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val segmentProgress = ((progress - 0.18f) / 0.82f).coerceIn(0f, 1f)
    measure.getSegment(0f, measure.length * segmentProgress, dest, true)

    drawPath(
        path = dest,
        brush = Brush.linearGradient(listOf(accent, secondary)),
        style = Stroke(width = r * 0.21f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSavingsCoin(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    burst: Float,
    accent: Color,
    secondary: Color
) {
    val dropOffset = (1f - drawProgress) * -r * 0.45f
    translate(top = dropOffset) {
        // Stylized inner coin ring
        drawCircle(
            brush = Brush.linearGradient(listOf(secondary, accent)),
            radius = r * 0.56f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color(0xFF0C1526).copy(alpha = 0.25f),
            radius = r * 0.42f,
            center = Offset(cx, cy),
            style = Stroke(width = r * 0.07f)
        )
        // Minimal crisp "S/" style upward arrow-spark inside coin
        val arrow = Path().apply {
            moveTo(cx, cy + r * 0.24f)
            lineTo(cx, cy - r * 0.24f)
            moveTo(cx - r * 0.20f, cy - r * 0.04f)
            lineTo(cx, cy - r * 0.24f)
            lineTo(cx + r * 0.20f, cy - r * 0.04f)
        }
        drawPath(
            path = arrow,
            color = Color.White,
            style = Stroke(width = r * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
    // Small glint across coin
    if (burst > 0.3f) {
        val glintAlpha = ((1f - burst) / 0.7f).coerceIn(0f, 1f)
        drawCircle(
            color = Color.White.copy(alpha = glintAlpha * 0.75f),
            radius = r * 0.10f,
            center = Offset(cx - r * 0.22f, cy - r * 0.22f)
        )
    }
}

private fun DrawScope.drawSpeedMotoEmblem(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    pulse: Float,
    accent: Color,
    secondary: Color
) {
    // Dynamic speed streaks behind wheel
    val shift = (pulse - 0.5f) * r * 0.14f
    val streakColor = secondary.copy(alpha = 0.72f)
    drawLine(
        color = streakColor,
        start = Offset(cx - r * 0.68f + shift, cy - r * 0.20f),
        end = Offset(cx - r * 0.36f + shift, cy - r * 0.20f),
        strokeWidth = r * 0.08f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = accent.copy(alpha = 0.65f),
        start = Offset(cx - r * 0.62f + shift, cy + r * 0.04f),
        end = Offset(cx - r * 0.28f + shift, cy + r * 0.04f),
        strokeWidth = r * 0.08f,
        cap = StrokeCap.Round
    )

    // Minimalist sportbike geometric vector silhouette
    val wheelR = r * 0.21f
    val backWheel = Offset(cx - r * 0.24f, cy + r * 0.24f)
    val frontWheel = Offset(cx + r * 0.38f, cy + r * 0.24f)
    drawCircle(
        color = Color.White,
        radius = wheelR,
        center = backWheel,
        style = Stroke(width = r * 0.09f)
    )
    drawCircle(
        color = Color.White,
        radius = wheelR,
        center = frontWheel,
        style = Stroke(width = r * 0.09f)
    )
    val frame = Path().apply {
        moveTo(backWheel.x, backWheel.y)
        lineTo(cx - r * 0.02f, cy - r * 0.12f)
        lineTo(cx + r * 0.28f, cy - r * 0.08f)
        lineTo(frontWheel.x, frontWheel.y)
        moveTo(cx + r * 0.18f, cy - r * 0.26f)
        lineTo(cx + r * 0.34f, cy - r * 0.26f)
        lineTo(cx + r * 0.28f, cy - r * 0.08f)
    }
    val dest = Path()
    val measure = PathMeasure().apply { setPath(frame, false) }
    measure.getSegment(0f, measure.length * drawProgress.coerceIn(0f, 1f), dest, true)
    drawPath(
        path = dest,
        brush = Brush.linearGradient(listOf(secondary, Color.White)),
        style = Stroke(width = r * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawRacingFlag(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    pulse: Float,
    accent: Color,
    secondary: Color
) {
    val wave = sin(pulse * 2f * PI).toFloat() * r * 0.06f
    rotate(degrees = -8f, pivot = Offset(cx, cy)) {
        // Pole
        drawLine(
            color = Color.White,
            start = Offset(cx - r * 0.28f, cy + r * 0.44f),
            end = Offset(cx - r * 0.28f, cy - r * 0.42f),
            strokeWidth = r * 0.10f,
            cap = StrokeCap.Round
        )
        // Waving banner
        val flag = Path().apply {
            moveTo(cx - r * 0.26f, cy - r * 0.38f)
            quadraticTo(cx + r * 0.06f, cy - r * 0.50f + wave, cx + r * 0.42f, cy - r * 0.32f - wave)
            lineTo(cx + r * 0.38f, cy + r * 0.08f - wave)
            quadraticTo(cx + r * 0.04f, cy - r * 0.08f + wave, cx - r * 0.26f, cy + r * 0.06f)
            close()
        }
        drawPath(
            path = flag,
            brush = Brush.linearGradient(listOf(secondary, accent)),
            alpha = drawProgress.coerceIn(0f, 1f)
        )
        // Checkered accent squares inside flag
        drawRoundRect(
            color = Color.White.copy(alpha = 0.9f * drawProgress),
            topLeft = Offset(cx - r * 0.14f, cy - r * 0.28f),
            size = Size(r * 0.18f, r * 0.15f),
            cornerRadius = CornerRadius(r * 0.03f, r * 0.03f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.9f * drawProgress),
            topLeft = Offset(cx + r * 0.08f, cy - r * 0.14f - wave * 0.4f),
            size = Size(r * 0.18f, r * 0.15f),
            cornerRadius = CornerRadius(r * 0.03f, r * 0.03f)
        )
    }
}

private fun DrawScope.drawSliderTuneEmblem(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    accent: Color,
    secondary: Color
) {
    val lineColor = Color.White.copy(alpha = 0.35f)
    val left = cx - r * 0.44f
    val right = cx + r * 0.44f
    val y1 = cy - r * 0.26f
    val y2 = cy
    val y3 = cy + r * 0.26f
    val strokeW = r * 0.10f

    listOf(y1, y2, y3).forEach { y ->
        drawLine(lineColor, Offset(left, y), Offset(right, y), strokeW, StrokeCap.Round)
    }
    val x1 = left + (right - left) * (0.28f + 0.44f * drawProgress)
    val x2 = right - (right - left) * (0.22f + 0.46f * drawProgress)
    val x3 = left + (right - left) * (0.18f + 0.36f * drawProgress)

    drawLine(accent, Offset(left, y1), Offset(x1, y1), strokeW, StrokeCap.Round)
    drawLine(secondary, Offset(left, y2), Offset(x2, y2), strokeW, StrokeCap.Round)
    drawLine(accent, Offset(left, y3), Offset(x3, y3), strokeW, StrokeCap.Round)

    listOf(x1 to y1, x2 to y2, x3 to y3).forEach { (x, y) ->
        drawCircle(Color.White, radius = r * 0.12f, center = Offset(x, y))
    }
}

private fun DrawScope.drawTrashEmblem(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    accent: Color
) {
    val tilt = (1f - drawProgress) * -22f
    rotate(degrees = tilt, pivot = Offset(cx - r * 0.28f, cy - r * 0.18f)) {
        drawLine(
            color = accent,
            start = Offset(cx - r * 0.36f, cy - r * 0.22f),
            end = Offset(cx + r * 0.36f, cy - r * 0.22f),
            strokeWidth = r * 0.11f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = accent,
            start = Offset(cx - r * 0.14f, cy - r * 0.36f),
            end = Offset(cx + r * 0.14f, cy - r * 0.36f),
            strokeWidth = r * 0.10f,
            cap = StrokeCap.Round
        )
    }
    val bin = Path().apply {
        moveTo(cx - r * 0.28f, cy - r * 0.08f)
        lineTo(cx - r * 0.22f, cy + r * 0.38f)
        lineTo(cx + r * 0.22f, cy + r * 0.38f)
        lineTo(cx + r * 0.28f, cy - r * 0.08f)
    }
    drawPath(
        path = bin,
        color = Color.White,
        style = Stroke(width = r * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawLine(accent, Offset(cx, cy + r * 0.04f), Offset(cx, cy + r * 0.26f), r * 0.08f, StrokeCap.Round)
}

private fun DrawScope.drawAlertTriangle(
    cx: Float,
    cy: Float,
    r: Float,
    drawProgress: Float,
    accent: Color,
    secondary: Color
) {
    val tri = Path().apply {
        moveTo(cx, cy - r * 0.44f)
        lineTo(cx + r * 0.44f, cy + r * 0.34f)
        lineTo(cx - r * 0.44f, cy + r * 0.34f)
        close()
    }
    val dest = Path()
    val measure = PathMeasure().apply { setPath(tri, false) }
    measure.getSegment(0f, measure.length * drawProgress.coerceIn(0f, 1f), dest, true)
    drawPath(
        path = dest,
        brush = Brush.linearGradient(listOf(accent, secondary)),
        style = Stroke(width = r * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    if (drawProgress > 0.35f) {
        val alpha = ((drawProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(cx, cy - r * 0.14f),
            end = Offset(cx, cy + r * 0.08f),
            strokeWidth = r * 0.12f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r * 0.065f,
            center = Offset(cx, cy + r * 0.21f)
        )
    }
}
