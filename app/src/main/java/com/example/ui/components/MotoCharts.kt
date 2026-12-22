package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GrowthPoint
import com.example.data.MonthBar
import com.example.data.growthLabelsAlwaysShown
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.HomeProgressOrange
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub

private val MonthInitials = listOf("E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
private val ChartLine = Color(0xFFB7C7D4)
private val TargetLine = Color(0xFF4A5E6E)

/** Smallest visible bar, so even a tiny deposit can be seen. */
val MinBarHeight = 5.dp

/**
 * 12 tappable month columns. Every column (not only its bar) selects the month.
 * Orange = in progress, green = target met (the detail below says "Meta cumplida").
 * Months without deposits have no bar. The dotted target line is drawn over everything.
 */
@Composable
fun MonthlyBars(
    bars: List<MonthBar>,
    monthlyTarget: Double,
    targetLabel: String?,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    describeMonth: (MonthBar) -> String,
    modifier: Modifier = Modifier
) {
    val labelRow = 34.dp
    val plotTop = 30.dp
    val plotHeight = 180.dp
    val barArea = plotTop + plotHeight
    val maxBar = bars.maxOfOrNull { it.amount } ?: 0.0
    val scaleMax = maxOf(if (monthlyTarget > 0.0) monthlyTarget else 0.0, maxBar).takeIf { it > 0.0 } ?: 1.0

    Box(modifier = modifier.fillMaxWidth().height(barArea + labelRow)) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            bars.forEach { bar ->
                val selected = bar.month == selectedMonth
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) HomeBackground else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelectMonth(bar.month) }
                        .semantics {
                            contentDescription = describeMonth(bar)
                            this.selected = selected
                        }
                        .testTag("month_${bar.month}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(barArea),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (bar.amount > 0.0) {
                            val h = (plotHeight * (bar.amount / scaleMax).toFloat()).coerceAtLeast(MinBarHeight)
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(h)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (bar.meetsTarget(monthlyTarget)) HomeDepositGreen else HomeProgressOrange)
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(labelRow), contentAlignment = Alignment.Center) {
                        Text(
                            text = MonthInitials[bar.month - 1],
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (selected) HomeActionBlue else TextSub
                        )
                    }
                }
            }
        }

        // Baseline + dotted target line, on top of the columns so it is always complete
        Canvas(modifier = Modifier.fillMaxWidth().height(barArea)) {
            val base = size.height - 0.5.dp.toPx()
            drawLine(ChartLine, Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
            if (monthlyTarget > 0.0) {
                val y = (plotTop + plotHeight * (1f - (monthlyTarget / scaleMax).toFloat())).toPx()
                drawLine(
                    color = TargetLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                )
            }
        }
        if (monthlyTarget > 0.0 && targetLabel != null) {
            val y = plotTop + plotHeight * (1f - (monthlyTarget / scaleMax).toFloat())
            Text(
                text = targetLabel,
                style = MaterialTheme.typography.bodySmall,
                color = TextSub,
                modifier = Modifier
                    .offset(y = y - 22.dp)
                    .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 2.dp)
            )
        }
    }
}

/**
 * Running total after each deposit. The scale goes from 0 to the highest total (never to the
 * goal's price). With 4 points or fewer all labels are shown; otherwise the first, the last
 * and the one the user taps.
 */
@Composable
fun GrowthLine(
    points: List<GrowthPoint>,
    amountLabel: (Double) -> String,
    dateLabel: (GrowthPoint) -> String,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val measurer = rememberTextMeasurer()
    var tapped by remember(points) { mutableStateOf<Int?>(null) }
    val shown = growthLabelsAlwaysShown(points.size) + listOfNotNull(tapped)
    val amountStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextMain)
    val dateStyle = TextStyle(fontSize = 12.sp, color = TextSub)
    val fill = HomeProgressOrange.copy(alpha = 0.14f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .testTag("growth_chart")
            .semantics {
                contentDescription = "Así crece tu ahorro: de ${amountLabel(points.first().total)} a ${amountLabel(points.last().total)}"
            }
            .pointerInput(points) {
                detectTapGestures { pos ->
                    val padX = 16.dp.toPx()
                    val step = if (points.size > 1) (size.width - padX * 2) / (points.size - 1) else 0f
                    tapped = if (points.size == 1) 0 else ((pos.x - padX) / step).let { Math.round(it) }
                        .coerceIn(0, points.size - 1)
                }
            }
    ) {
        val padX = 16.dp.toPx()
        val top = 40.dp.toPx()
        val bottom = size.height - 30.dp.toPx()
        val maxTotal = points.maxOf { it.total }.takeIf { it > 0.0 } ?: 1.0
        val xs = if (points.size == 1) listOf(size.width / 2f) else points.indices.map {
            padX + (size.width - padX * 2) * it / (points.size - 1)
        }
        val ys = points.map { (bottom - (bottom - top) * (it.total / maxTotal)).toFloat() }

        drawLine(ChartLine, Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1.dp.toPx())
        if (points.size > 1) {
            val line = Path().apply {
                moveTo(xs[0], ys[0])
                for (i in 1 until xs.size) lineTo(xs[i], ys[i])
            }
            val area = Path().apply {
                addPath(line)
                lineTo(xs.last(), bottom)
                lineTo(xs.first(), bottom)
                close()
            }
            drawPath(area, fill)
            drawPath(line, HomeProgressOrange, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
        points.indices.forEach { i ->
            val c = Offset(xs[i], ys[i])
            val emphasised = i in shown
            drawCircle(HomeProgressOrange, radius = (if (emphasised) 6 else 4).dp.toPx(), center = c)
            if (emphasised && i != 0 && i != points.lastIndex) {
                drawCircle(Color.White, radius = 2.5.dp.toPx(), center = c)
            }
        }
        shown.sorted().forEach { i ->
            val amount = measurer.measure(amountLabel(points[i].total), amountStyle)
            val ax = (xs[i] - amount.size.width / 2f).coerceIn(0f, size.width - amount.size.width)
            val ay = (ys[i] - amount.size.height - 8.dp.toPx()).coerceAtLeast(0f)
            drawText(amount, topLeft = Offset(ax, ay))
            val date = measurer.measure(dateLabel(points[i]), dateStyle)
            val dx = (xs[i] - date.size.width / 2f).coerceIn(0f, size.width - date.size.width)
            drawText(date, topLeft = Offset(dx, bottom + 8.dp.toPx()))
        }
    }
}
