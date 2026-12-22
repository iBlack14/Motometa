package com.example.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MonthlyPoint
import com.example.data.formatCompactCurrency
import kotlin.math.max


@Composable
fun MonthlyBarChart(
    series: List<MonthlyPoint>,
    monthlyTarget: Double,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val maxVal = max(
        max(series.maxOfOrNull { it.amount } ?: 0.0, monthlyTarget),
        100.0
    ) * 1.15

    val revealAnim = remember(series) { Animatable(0f) }
    LaunchedEffect(series) {
        revealAnim.snapTo(0f)
        revealAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    val barIdle = MaterialTheme.colorScheme.surfaceContainerHigh
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryGlow = MaterialTheme.colorScheme.onPrimaryContainer
    val greenColor = MaterialTheme.colorScheme.tertiary
    val cyanColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(194.dp)
                .pointerInput(series) {
                    detectTapGestures { offset ->
                        val colWidth = size.width / 12f
                        val idx = (offset.x / colWidth).toInt().coerceIn(0, 11)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMonth(idx + 1)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val topPad = 14.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartHeight = size.height - topPad - bottomPad
                val colWidth = size.width / 12f
                val barWidth = (colWidth * 0.56f).coerceAtLeast(8.dp.toPx())
                val factor = revealAnim.value.coerceIn(0f, 1.05f)

                for (i in 0..3) {
                    val y = topPad + chartHeight * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                series.forEachIndexed { index, point ->
                    val isSelected = point.month == selectedMonth
                    val centerX = colWidth * index + colWidth / 2f

                    if (isSelected) {
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.14f),
                            topLeft = Offset(colWidth * index + 1.dp.toPx(), topPad - 6.dp.toPx()),
                            size = Size(colWidth - 2.dp.toPx(), chartHeight + 12.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val fraction = ((point.amount / maxVal).toFloat() * factor).coerceIn(0f, 1f)
                    val barHeight = if (point.amount > 0.0) {
                        (chartHeight * fraction).coerceAtLeast(6.dp.toPx())
                    } else {
                        4.dp.toPx()
                    }
                    val left = centerX - barWidth / 2f
                    val top = topPad + chartHeight - barHeight

                    val barBrush = when {
                        point.amount <= 0.0 -> Brush.verticalGradient(listOf(barIdle, barIdle))
                        point.amount >= monthlyTarget && monthlyTarget > 0.0 -> Brush.verticalGradient(
                            listOf(greenColor, greenColor.copy(alpha = 0.55f))
                        )
                        isSelected -> Brush.verticalGradient(listOf(primaryGlow, primaryColor))
                        else -> Brush.verticalGradient(
                            listOf(primaryColor, primaryColor.copy(alpha = 0.45f))
                        )
                    }

                    // Soft glow cap on selected active bar
                    if (isSelected && point.amount > 0.0) {
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.35f),
                            topLeft = Offset(left - 2.dp.toPx(), top - 2.dp.toPx()),
                            size = Size(barWidth + 4.dp.toPx(), barHeight + 4.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                if (monthlyTarget > 0.0) {
                    val targetY = topPad + chartHeight * (1f - (monthlyTarget / maxVal).toFloat().coerceIn(0f, 1f))
                    drawLine(
                        color = cyanColor,
                        start = Offset(0f, targetY),
                        end = Offset(size.width, targetY),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            series.forEach { point ->
                val isSelected = point.month == selectedMonth
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = point.shortLabel.take(1),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = when {
                            isSelected -> primaryColor
                            point.amount >= monthlyTarget && monthlyTarget > 0.0 -> greenColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun CumulativeGrowthChart(
    series: List<MonthlyPoint>,
    targetCap: Double,
    selectedMonth: Int,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val maxData = series.maxOfOrNull { it.cumulativeAmount } ?: 0.0
    val maxVal = max(max(maxData, targetCap), 100.0) * 1.12

    val drawProgress = remember(series) { Animatable(0f) }
    LaunchedEffect(series) {
        drawProgress.snapTo(0f)
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
        )
    }

    val lineColor = MaterialTheme.colorScheme.primary
    val targetColor = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Máx. ${formatCompactCurrency(maxVal, currencyCode)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (targetCap > 0.0) {
                Text(
                    text = "Meta: ${formatCompactCurrency(targetCap, currencyCode)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = targetColor
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            val topPad = 10.dp.toPx()
            val bottomPad = 10.dp.toPx()
            val chartH = size.height - topPad - bottomPad
            val stepX = if (series.size > 1) size.width / (series.size - 1) else size.width

            for (i in 0..3) {
                val y = topPad + chartH * (i / 3f)
                drawLine(
                    color = grid,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (targetCap > 0.0) {
                val capY = topPad + chartH * (1f - (targetCap / maxVal).toFloat().coerceIn(0f, 1f))
                drawLine(
                    color = targetColor.copy(alpha = 0.72f),
                    start = Offset(0f, capY),
                    end = Offset(size.width, capY),
                    strokeWidth = 1.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            if (series.isEmpty()) return@Canvas

            val points = series.mapIndexed { idx, p ->
                val x = idx * stepX
                val y = topPad + chartH * (1f - (p.cumulativeAmount / maxVal).toFloat().coerceIn(0f, 1f))
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val controlX = (prev.x + curr.x) / 2f
                    cubicTo(controlX, prev.y, controlX, curr.y, curr.x, curr.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, topPad + chartH)
                lineTo(points.first().x, topPad + chartH)
                close()
            }

            // Smooth left-to-right animated clip reveal
            clipRect(right = size.width * drawProgress.value) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor.copy(alpha = 0.18f),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            val selIdx = (selectedMonth - 1).coerceIn(0, points.lastIndex)
            val selPt = points[selIdx]
            drawCircle(
                color = lineColor.copy(alpha = 0.24f),
                radius = 11.dp.toPx(),
                center = selPt
            )
            drawCircle(
                color = lineColor,
                radius = 5.5.dp.toPx(),
                center = selPt
            )
            drawCircle(
                color = Color.White,
                radius = 2.6.dp.toPx(),
                center = selPt
            )
        }
    }
}

