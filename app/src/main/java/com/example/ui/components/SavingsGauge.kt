package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private const val START_ANGLE = 160f   // lower-left (0 %)
private const val SWEEP_ANGLE = 220f   // through the top to lower-right (100 %)

/**
 * Speedometer for the Home card. Ticks only at 0/25/50/75/100 %, labels outside the arc,
 * the total in the middle, and a short marker that lives in the ring between the arc
 * and the centre text, so it never covers a number.
 */
@Composable
fun SavingsGauge(
    fraction: Float,
    amountText: String,
    subtitleText: String,
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF26313D),
    progressColor: Color = Color(0xFFFF8A3D),
    labelColor: Color = Color(0xFFCBD5E1),
    amountColor: Color = Color.White,
    subtitleColor: Color = Color(0xFF7CC4F0)
) {
    val target = fraction.coerceIn(0f, 1f)
    val animated = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animated.animateTo(target, tween(900, easing = FastOutSlowInEasing))
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = labelColor, fontWeight = FontWeight.SemiBold)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Llevas ahorrado $amountText, $subtitleText" }
    ) {
        val radius = min(maxWidth * 0.40f, 132.dp)
        val stroke = 12.dp
        val topPad = 24.dp            // room for the "50" label above the arc
        val bottomPad = 26.dp         // room for "0" / "100%" below the arc ends
        val lowDrop = radius * kotlin.math.abs(sin(Math.toRadians((START_ANGLE - 180f).toDouble())).toFloat())
        val totalHeight = topPad + radius + lowDrop + bottomPad
        val centerY = topPad + radius

        Box(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(totalHeight)) {
                val c = Offset(size.width / 2f, centerY.toPx())
                val r = radius.toPx()
                val sw = stroke.toPx()
                val arcTopLeft = Offset(c.x - r, c.y - r)
                val arcSize = Size(r * 2, r * 2)

                drawArc(trackColor, START_ANGLE, SWEEP_ANGLE, false, arcTopLeft, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                if (animated.value > 0f) {
                    drawArc(
                        progressColor, START_ANGLE, SWEEP_ANGLE * animated.value, false, arcTopLeft, arcSize,
                        style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }

                fun point(angleDeg: Float, dist: Float): Offset {
                    val a = Math.toRadians(angleDeg.toDouble())
                    return Offset(c.x + dist * cos(a).toFloat(), c.y + dist * sin(a).toFloat())
                }

                // Ticks + labels only at 0, 25, 50, 75 and 100 %
                listOf(0, 25, 50, 75, 100).forEach { pct ->
                    val angle = START_ANGLE + SWEEP_ANGLE * pct / 100f
                    drawLine(
                        color = labelColor.copy(alpha = 0.75f),
                        start = point(angle, r - sw / 2f - 2.dp.toPx()),
                        end = point(angle, r + sw / 2f + 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    val text = if (pct == 100) "100%" else pct.toString()
                    val layout = measurer.measure(text, labelStyle)
                    val anchor = when (pct) {
                        0, 100 -> point(angle, r).let { Offset(it.x, it.y + sw / 2f + 4.dp.toPx() + layout.size.height / 2f) }
                        else -> point(angle, r + sw / 2f + 6.dp.toPx() + layout.size.height / 2f)
                    }
                    drawText(
                        layout,
                        topLeft = Offset(anchor.x - layout.size.width / 2f, anchor.y - layout.size.height / 2f)
                    )
                }

                // Marker: dot on the arc + short pointer inside the ring (never over text)
                val angle = START_ANGLE + SWEEP_ANGLE * animated.value
                drawCircle(progressColor, radius = sw / 2f + 3.dp.toPx(), center = point(angle, r))
                drawCircle(Color.Black, radius = 3.dp.toPx(), center = point(angle, r))
                val tip = point(angle, r - sw / 2f - 5.dp.toPx())
                val baseCenter = point(angle, r - sw / 2f - 19.dp.toPx())
                val perp = Math.toRadians((angle + 90f).toDouble())
                val half = 6.dp.toPx()
                val dx = (cos(perp) * half).toFloat()
                val dy = (sin(perp) * half).toFloat()
                val path = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(baseCenter.x + dx, baseCenter.y + dy)
                    lineTo(baseCenter.x - dx, baseCenter.y - dy)
                    close()
                }
                drawPath(path, progressColor)
            }

            // Centre text, kept inside the free area of the dial
            val textWidth = radius * 1.30f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = centerY - radius * 0.50f)
                    .width(textWidth)
            ) {
                Text(
                    text = "Llevas ahorrado",
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor,
                    textAlign = TextAlign.Center
                )
                BasicText(
                    text = amountText,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = amountColor,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 36.sp, stepSize = 1.sp)
                )
                BasicText(
                    text = subtitleText,
                    style = TextStyle(
                        color = subtitleColor,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum",
                        fontFamily = MaterialTheme.typography.bodyMedium.fontFamily
                    ),
                    maxLines = 2,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.sp, stepSize = 0.5.sp)
                )
            }
        }
    }
}
