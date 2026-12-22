package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GrowthPoint
import com.example.data.Money
import com.example.data.SavingsDeposit
import com.example.data.depositCurrencies
import com.example.data.formatMoney
import com.example.data.money
import com.example.data.monthFullName
import com.example.data.monthShortName
import com.example.data.yearProgress
import com.example.ui.components.DepositRow
import com.example.ui.components.GrowthLine
import com.example.ui.components.MonthlyBars
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import java.util.Locale

private val CardShape = RoundedCornerShape(22.dp)
private val SummaryShape = RoundedCornerShape(28.dp)
private val YearPillColor = Color(0xFF1F2A37)

/** Money with non-breaking spaces so "S/" never ends a line alone. */
private fun nb(amount: Double, m: Money) = formatMoney(amount, m).replace(' ', '\u00A0')

@Composable
fun ProgressScreen(
    snapshot: MotoMetaDashboardSnapshot,
    onSelectYear: (Int) -> Unit,
    onSelectMonth: (Int) -> Unit,
    onEditMonthlyTarget: () -> Unit,
    onAddDeposit: () -> Unit,
    onDeleteDeposit: (SavingsDeposit) -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultCode = snapshot.profile.currencyCode
    val primary = Money.of(defaultCode)
    val goalsById = remember(snapshot.goals) { snapshot.goals.associateBy { it.id } }
    val currencies = remember(snapshot.deposits, snapshot.goals, defaultCode) {
        depositCurrencies(snapshot.deposits, snapshot.goals, defaultCode)
    }
    var chosenKey by rememberSaveable { mutableStateKey(primary) }
    val chosen = currencies.firstOrNull { it.key() == chosenKey } ?: currencies.first()
    val isPrimary = chosen == primary
    // The monthly target is in the profile's currency, so it only applies to that currency
    val target = if (isPrimary) snapshot.profile.monthlyTarget else 0.0

    val currencyDeposits = remember(snapshot.deposits, chosen, goalsById) {
        snapshot.deposits.filter { it.money(goalsById, defaultCode) == chosen }
    }
    val yearDeposits = currencyDeposits.filter { it.year.toInt() == snapshot.selectedYear }
    val progress = remember(yearDeposits, target) { yearProgress(yearDeposits, target) }
    val selectedBar = progress.bars[snapshot.selectedMonth - 1]
    val monthDeposits = yearDeposits.filter { it.month.toInt() == snapshot.selectedMonth }
    val monthName = monthFullName(snapshot.selectedMonth)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (currencies.size > 1) {
            item {
                CurrencyChips(currencies, chosen) { chosenKey = it.key() }
            }
        }

        item {
            YearSummaryCard(
                year = snapshot.selectedYear,
                canGoBack = snapshot.selectedYear > 2020,
                canGoForward = snapshot.selectedYear < snapshot.currentYear,
                onSelectYear = onSelectYear,
                total = nb(progress.total, chosen),
                average = nb(progress.averagePerActiveMonth, chosen),
                monthsMet = if (target > 0.0) "${progress.monthsMeetingTarget} de 12" else null
            )
        }

        item {
            WhiteCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Ahorro por mes",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextMain,
                        modifier = Modifier.weight(1f)
                    )
                    if (isPrimary) {
                        Surface(
                            shape = CircleShape,
                            color = SecondaryButtonBg,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onEditMonthlyTarget)
                                .testTag("edit_monthly_target")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (target > 0.0) "Meta ${nb(target, chosen)}" else "Poner meta",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = SecondaryButtonText
                                )
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Cambiar meta mensual",
                                    tint = SecondaryButtonText,
                                    modifier = Modifier.padding(start = 6.dp).size(16.dp)
                                )
                            }
                        }
                    }
                }
                MonthlyBars(
                    bars = progress.bars,
                    monthlyTarget = target,
                    targetLabel = if (target > 0.0) nb(target, chosen) else null,
                    selectedMonth = snapshot.selectedMonth,
                    onSelectMonth = onSelectMonth,
                    describeMonth = { bar ->
                        val met = if (bar.meetsTarget(target)) ", meta cumplida" else ""
                        "${monthFullName(bar.month)}: ${nb(bar.amount, chosen)}, ${countLabel(bar.count)}$met"
                    }
                )
                MonthDetail(
                    title = "$monthName ${snapshot.selectedYear}",
                    count = countLabel(selectedBar.count),
                    amount = nb(selectedBar.amount, chosen),
                    status = when {
                        target <= 0.0 -> null
                        selectedBar.amount >= target -> {
                            val over = selectedBar.amount - target
                            if (over > 0.004) "✓ Meta cumplida, +${nb(over, chosen)}" else "✓ Meta cumplida"
                        }
                        else -> "Faltan ${nb(target - selectedBar.amount, chosen)}"
                    },
                    met = selectedBar.meetsTarget(target)
                )
            }
        }

        if (progress.growth.isNotEmpty()) {
            item {
                WhiteCard {
                    Column {
                        Text(
                            text = "Así crece tu ahorro",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextMain
                        )
                        Text(
                            text = if (progress.growthGroupedByMonth) "Total al final de cada mes" else "Total después de cada aporte",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSub
                        )
                    }
                    GrowthLine(
                        points = progress.growth,
                        amountLabel = { nb(it, chosen) },
                        dateLabel = ::growthDate
                    )
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    text = "Aportes de ${monthName.lowercase(Locale.forLanguageTag("es"))}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextMain,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onAddDeposit, modifier = Modifier.heightIn(min = 44.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = HomeActionBlue, modifier = Modifier.size(18.dp))
                    Text(
                        "Agregar",
                        color = HomeActionBlue,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        item {
            WhiteCard(contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                if (monthDeposits.isEmpty()) {
                    Text(
                        text = "No hay aportes en este mes.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSub,
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp)
                    )
                } else {
                    monthDeposits.forEachIndexed { index, dep ->
                        if (index > 0) HorizontalDivider(color = HomeBackground)
                        val goal = goalsById[dep.goalId]
                        DepositRow(
                            deposit = dep,
                            money = goal?.money(defaultCode) ?: primary,
                            goal = goal,
                            userId = snapshot.userId,
                            motorcycle = snapshot.motorcycle,
                            onDelete = { onDeleteDeposit(dep) }
                        )
                    }
                }
            }
        }
    }
}

private fun Money.key() = "$code|$symbol"
private fun mutableStateKey(m: Money) = androidx.compose.runtime.mutableStateOf(m.key())

private fun countLabel(n: Int) = if (n == 1) "1 aporte" else "$n aportes"

private fun growthDate(p: GrowthPoint): String {
    val month = monthShortName(p.month).lowercase(Locale.forLanguageTag("es"))
    return if (p.day != null) "${p.day} $month" else month
}

@Composable
private fun CurrencyChips(currencies: List<Money>, chosen: Money, onChoose: (Money) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        currencies.forEach { m ->
            val selected = m == chosen
            Surface(
                shape = CircleShape,
                color = if (selected) HomeActionBlue else Color.White,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Tab) { onChoose(m) }
                    .testTag("currency_${m.code}")
            ) {
                Box(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Aportes en ${m.symbol}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color.White else SecondaryButtonText
                    )
                }
            }
        }
    }
}

@Composable
private fun YearSummaryCard(
    year: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onSelectYear: (Int) -> Unit,
    total: String,
    average: String,
    monthsMet: String?
) {
    Surface(shape = SummaryShape, color = Color.Black, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ahorrado en el año",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = CircleShape, color = YearPillColor) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        YearArrow(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Año anterior", canGoBack) { onSelectYear(year - 1) }
                        Text(
                            text = year.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = Color.White,
                            modifier = Modifier.testTag("selected_year")
                        )
                        YearArrow(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Año siguiente", canGoForward) { onSelectYear(year + 1) }
                    }
                }
            }
            Text(
                text = total,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum", fontSize = 40.sp),
                color = Color.White,
                modifier = Modifier.testTag("year_total")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                SummaryStat("Promedio al mes", average)
                if (monthsMet != null) SummaryStat("Meses con meta cumplida", monthsMet, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun YearArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.3f)
        )
    ) { Icon(icon, contentDescription = label) }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        // Full text, wraps if needed: never cut
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.72f))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = Color.White
        )
    }
}

@Composable
private fun MonthDetail(title: String, count: String, amount: String, status: String?, met: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HomeBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("month_detail"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Text(count, style = MaterialTheme.typography.bodyMedium, color = TextSub)
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
            Text(
                amount,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = TextMain
            )
            if (status != null) {
                Text(
                    status,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (met) FontWeight.Bold else FontWeight.Normal),
                    color = if (met) HomeDepositGreen else TextSub
                )
            }
        }
    }
}

@Composable
private fun WhiteCard(
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Surface(shape = CardShape, color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            content()
        }
    }
}
