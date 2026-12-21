package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavingsGoal
import com.example.data.formatCurrency
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.CockpitCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LivePulseDot
import com.example.ui.components.StaggeredReveal
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot

private enum class GoalFilter(val label: String) {
    ALL("Todas"),
    ACTIVE("Activas"),
    DONE("Completadas")
}

@Composable
fun GoalsScreen(
    snapshot: MotoMetaDashboardSnapshot,
    onCreateGoal: () -> Unit,
    onOpenGoalDetail: (SavingsGoal) -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onDepositToGoal: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = snapshot.profile.currencyCode
    var filter by remember { mutableStateOf(GoalFilter.ALL) }

    // Active goals first (closest to completion on top), completed ones last
    val sortedGoals = remember(snapshot.goals) {
        snapshot.goals.sortedWith(
            compareBy<SavingsGoal> { it.completed }.thenByDescending { it.progressFraction }
        )
    }
    val activeCount = snapshot.goals.count { !it.completed }
    val doneCount = snapshot.goals.size - activeCount
    val totalRemaining = snapshot.goals.sumOf { it.remainingAmount }

    val filteredGoals = remember(sortedGoals, filter) {
        when (filter) {
            GoalFilter.ALL -> sortedGoals
            GoalFilter.ACTIVE -> sortedGoals.filter { !it.completed }
            GoalFilter.DONE -> sortedGoals.filter { it.completed }
        }
    }

    val combinedProgress = if (snapshot.totalGoalsTarget > 0.0) {
        (snapshot.totalSaved / snapshot.totalGoalsTarget).toFloat().coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Combined Goals Summary Card
        item {
            StaggeredReveal(delayMillis = 0L) {
            CockpitCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL EN METAS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(combinedProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = if (combinedProgress >= 1f && snapshot.totalGoalsTarget > 0.0) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    AnimatedCurrencyText(
                        amount = snapshot.totalSaved,
                        currencyCode = currency,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Objetivo acumulado: ${formatCurrency(snapshot.totalGoalsTarget, currency)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { combinedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = if (combinedProgress >= 1f && snapshot.totalGoalsTarget > 0.0) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )

                    if (snapshot.goals.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStat(
                                label = "Activas",
                                value = activeCount.toString(),
                                modifier = Modifier.weight(0.8f)
                            )
                            SummaryStat(
                                label = "Completadas",
                                value = doneCount.toString(),
                                valueColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryStat(
                                label = "Por ahorrar",
                                value = formatCurrency(totalRemaining, currency),
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
            }
        }

        // Section header with create action
        if (snapshot.goals.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tus metas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FilledTonalButton(
                        onClick = onCreateGoal,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("goals_new_goal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Nueva meta", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Filter Chips
        if (snapshot.goals.isNotEmpty()) item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalFilter.entries.forEach { option ->
                    val selected = filter == option
                    val count = when (option) {
                        GoalFilter.ALL -> snapshot.goals.size
                        GoalFilter.ACTIVE -> activeCount
                        GoalFilter.DONE -> doneCount
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { filter = option },
                        label = { Text("${option.label} · $count") },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            selectedBorderWidth = 1.dp
                        ),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        if (filteredGoals.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Flag,
                    title = if (snapshot.goals.isEmpty()) "Crea tu primera meta" else "Sin metas en esta vista",
                    subtitle = if (snapshot.goals.isEmpty()) {
                        "Organiza el ahorro de tu moto, casco, escape, seguro o mantenimiento por objetivos claros."
                    } else {
                        "Prueba otro filtro o crea una nueva meta de ahorro."
                    },
                    actionLabel = "Nueva meta",
                    onAction = onCreateGoal
                )
            }
        } else {
            items(filteredGoals, key = { it.id }) { goal ->
                GoalCard(
                    modifier = Modifier.animateItem(),
                    goal = goal,
                    currencyCode = currency,
                    onClick = { onOpenGoalDetail(goal) },
                    onEdit = { onEditGoal(goal) },
                    onDeposit = { onDepositToGoal(goal) }
                )
            }
        }
    }
}

@Composable
private fun GoalCard(
    modifier: Modifier = Modifier,
    goal: SavingsGoal,
    currencyCode: String,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDeposit: () -> Unit
) {
    val category = goal.categoryEnum
    val accent = if (goal.completed) MaterialTheme.colorScheme.tertiary else category.accentColor()

    CockpitCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring())
            .testTag("goal_card_${goal.id}"),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (goal.completed) Icons.Rounded.CheckCircle else category.icon(),
                        contentDescription = category.labelEs,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLabel = buildString {
                        append(category.labelEs)
                        if (goal.targetDate.isNotBlank()) {
                            append(" • ")
                            append(goal.targetDate)
                        }
                    }
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar meta",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = formatCurrency(goal.savedAmount, currencyCode),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "de ${formatCurrency(goal.targetAmount, currencyCode)} (${(goal.progressFraction * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = accent
                    )
                }
                LinearProgressIndicator(
                    progress = { goal.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (goal.completed) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (goal.completed) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        if (goal.completed) {
                            LivePulseDot(color = MaterialTheme.colorScheme.tertiary)
                        }
                        Text(
                            text = if (goal.completed) {
                                "Objetivo completado"
                            } else {
                                "Faltan ${formatCurrency(goal.remainingAmount, currencyCode)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (goal.completed) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Button(
                    onClick = onDeposit,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.copy(alpha = 0.12f),
                        contentColor = accent
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Aportar", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(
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
