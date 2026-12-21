package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavingsDeposit
import com.example.data.formatCurrency
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import com.example.ui.components.CategoryBreakdownItem
import com.example.ui.components.CockpitCard
import com.example.ui.components.CumulativeGrowthChart
import com.example.ui.components.DepositRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonthlyBarChart
import com.example.ui.components.StaggeredReveal
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot

@Composable
fun ProgressScreen(
    snapshot: MotoMetaDashboardSnapshot,
    onSelectYear: (Int) -> Unit,
    onSelectMonth: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onAddDeposit: () -> Unit,
    onDeleteDeposit: (SavingsDeposit) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = snapshot.profile.currencyCode
    val selectedPoint = snapshot.monthlySeries.firstOrNull { it.month == snapshot.selectedMonth }
    val yearTotal = snapshot.monthlySeries.sumOf { it.amount }
    val monthsMeetingTarget = snapshot.monthlySeries.count {
        snapshot.profile.monthlyTarget > 0.0 && it.amount >= snapshot.profile.monthlyTarget
    }
    // Months that have already happened in the selected year (all 12 for past years)
    val elapsedMonths = when {
        snapshot.selectedYear < snapshot.currentYear -> 12
        snapshot.selectedYear == snapshot.currentYear -> snapshot.currentMonth
        else -> 0
    }
    val activeMonthsInYear = snapshot.monthlySeries.count { it.amount > 0.0 }
    val yearAverage = if (activeMonthsInYear > 0) yearTotal / activeMonthsInYear else 0.0
    val canGoForward = snapshot.selectedYear < snapshot.currentYear

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Year selector + yearly summary
        item {
            StaggeredReveal(delayMillis = 0L) {
                CockpitCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RESUMEN ANUAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSelectYear(snapshot.selectedYear - 1) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Año anterior",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = snapshot.selectedYear.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onSelectYear(snapshot.selectedYear + 1) },
                                        enabled = canGoForward,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Año siguiente",
                                            tint = if (canGoForward) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatCell(
                                label = "Total",
                                value = formatCurrency(yearTotal, currency),
                                modifier = Modifier.weight(1.2f)
                            )
                            StatCell(
                                label = "Meses cumplidos",
                                value = if (snapshot.profile.monthlyTarget > 0.0 && elapsedMonths > 0) {
                                    "$monthsMeetingTarget/$elapsedMonths"
                                } else {
                                    "—"
                                },
                                valueColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                            StatCell(
                                label = "Promedio",
                                value = formatCurrency(yearAverage, currency),
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }

        // Interactive Monthly Bar Chart Card
        item {
            StaggeredReveal(delayMillis = 40L) {
            CockpitCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring())) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "AHORRO MENSUAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Toca una barra para ver el detalle",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp)
                            ) {
                                Text(
                                    text = "Meta ${formatCurrency(snapshot.profile.monthlyTarget, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Ajustar meta mensual",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    MonthlyBarChart(
                        series = snapshot.monthlySeries,
                        monthlyTarget = snapshot.profile.monthlyTarget,
                        selectedMonth = snapshot.selectedMonth,
                        onSelectMonth = onSelectMonth
                    )

                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LegendDot(color = MaterialTheme.colorScheme.tertiary, label = "Meta cumplida")
                        LegendDot(color = MaterialTheme.colorScheme.primary, label = "En progreso")
                        LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Línea meta")
                    }

                    // Selected Month Readout Banner
                    if (selectedPoint != null) {
                        val delta = selectedPoint.amount - snapshot.profile.monthlyTarget
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${selectedPoint.fullLabel} ${snapshot.selectedYear}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${selectedPoint.depositCount} ${if (selectedPoint.depositCount == 1) "aporte" else "aportes"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(selectedPoint.amount, currency),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (delta >= 0) {
                                            "+${formatCurrency(delta, currency)} sobre la meta"
                                        } else {
                                            "Faltan ${formatCurrency(-delta, currency)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (delta >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }

        // Cumulative Growth Curve Card
        item {
            StaggeredReveal(delayMillis = 120L) {
            CockpitCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "CURVA ACUMULADA",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCurrency(selectedPoint?.cumulativeAmount ?: snapshot.totalSaved, currency),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    CumulativeGrowthChart(
                        series = snapshot.monthlySeries,
                        targetCap = snapshot.primaryTargetPrice,
                        selectedMonth = snapshot.selectedMonth,
                        currencyCode = currency
                    )
                }
            }
            }
        }

        // Category Breakdown
        if (snapshot.categoryBreakdowns.isNotEmpty()) {
            item {
                StaggeredReveal(delayMillis = 160L) {
                CockpitCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "DISTRIBUCIÓN POR CATEGORÍA",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        snapshot.categoryBreakdowns.forEach { breakdown ->
                            CategoryBreakdownItem(item = breakdown, currencyCode = currency)
                        }
                    }
                }
                }
            }
        }

        // Selected Month Deposit History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aportes de ${selectedPoint?.fullLabel ?: "este mes"}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                TextButton(onClick = onAddDeposit) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Agregar")
                }
            }
        }

        item {
            if (snapshot.selectedMonthDeposits.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    title = "Sin registros este mes",
                    subtitle = "Agrega un aporte en ${selectedPoint?.fullLabel ?: "este mes"} para actualizar tus gráficas.",
                    actionLabel = "Registrar aporte",
                    onAction = onAddDeposit
                )
            } else {
                CockpitCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        snapshot.selectedMonthDeposits.forEach { dep ->
                            DepositRow(
                                deposit = dep,
                                currencyCode = currency,
                                onDelete = { onDeleteDeposit(dep) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
