package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Motorcycle
import com.example.data.SavingsDeposit
import com.example.data.SavingsEstimate
import com.example.data.SavingsGoal
import com.example.data.formatCurrency
import com.example.data.CurrencyTotal
import com.example.data.Money
import com.example.data.formatMoney
import com.example.data.money
import com.example.data.formatPercentOneDecimal
import com.example.data.monthFullName
import com.example.data.monthShortName
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.GoalPhotoThumb
import com.example.ui.components.SavingsGauge
import com.example.ui.components.isMotoGoal
import com.example.ui.components.rememberMotoPhoto
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.HomeCardBlack
import com.example.ui.theme.HomeChipTint
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.HomeProgressOrange
import com.example.ui.theme.HomeProgressOrangeText
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

private val CardShape = RoundedCornerShape(22.dp)
private val TextStrong = Color(0xFF0F1B2A)
private val TextMuted = Color(0xFF4A5B6D)
private val BarTrack = Color(0xFFDCE6EE)

/** Currency text that never breaks between "S/" and the number. */
private fun money(amount: Double, currency: String) = formatCurrency(amount, currency).replace(' ', '\u00A0')

private fun moneyNb(amount: Double, m: Money) = formatMoney(amount, m).replace(' ', '\u00A0')

/** Quick deposit amounts shown on Home. */
val QuickDepositAmounts = listOf(20.0, 50.0, 100.0, 500.0)

/** The goal that quick deposits go to: the moto goal (active one first). */
fun findMotoGoal(goals: List<SavingsGoal>, moto: Motorcycle?): SavingsGoal? {
    val motoGoals = goals.filter { isMotoGoal(it, moto) }
    return motoGoals.firstOrNull { !it.completed } ?: motoGoals.firstOrNull()
}

@Composable
fun DashboardScreen(
    userId: String,
    snapshot: MotoMetaDashboardSnapshot,
    photoRevision: Int,
    isSaving: Boolean,
    onEditMotorcycle: () -> Unit,
    onQuickDeposit: (goal: SavingsGoal, amount: Double) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenProgress: () -> Unit,
    onCreateGoal: () -> Unit,
    onOpenGoal: (SavingsGoal) -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = snapshot.profile.currencyCode
    val moto = snapshot.motorcycle
    val motoGoal = remember(snapshot.goals, moto) { findMotoGoal(snapshot.goals, moto) }
    val activeGoals = remember(snapshot.goals, moto) {
        snapshot.goals
            .filter { !it.completed }
            .sortedWith(compareByDescending<SavingsGoal> { isMotoGoal(it, moto) }.thenBy { it.createdAtMillis })
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(HomeBackground)
            .testTag("home_list"),
        // Bottom padding leaves room for the fixed menu so it never hides the last card.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp + navBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "hero") {
            MotoHeroCard(
                userId = userId,
                moto = moto,
                photoRevision = photoRevision,
                saved = snapshot.homeSaved,
                target = snapshot.homeTarget,
                goalsCount = snapshot.goals.size - snapshot.otherCurrencyTotals.sumOf { it.goalsCount },
                otherTotals = snapshot.otherCurrencyTotals,
                currency = currency,
                onEditMotorcycle = onEditMotorcycle
            )
        }
        item(key = "month") {
            ThisMonthCard(
                monthLabel = monthFullName(snapshot.currentMonth).lowercase(Locale("es")),
                saved = snapshot.thisMonthSaved,
                target = snapshot.profile.monthlyTarget,
                estimate = snapshot.homeEstimate,
                currency = currency
            )
        }
        item(key = "quick") {
            QuickDepositCard(
                motoGoal = motoGoal,
                currencyCode = currency,
                enabled = !isSaving,
                onQuickDeposit = onQuickDeposit,
                onEditMotorcycle = onEditMotorcycle
            )
        }
        item(key = "goals_header") {
            SectionHeader("Tus metas activas", "Ver todas", onOpenGoals)
        }
        item(key = "goals") {
            ActiveGoalsCard(
                goals = activeGoals,
                moto = moto,
                userId = userId,
                currency = currency,
                onOpenGoal = onOpenGoal,
                onEditGoal = { goal -> if (isMotoGoal(goal, moto)) onEditMotorcycle() else onEditGoal(goal) },
                onCreateGoal = onCreateGoal
            )
        }
        item(key = "recent_header") {
            SectionHeader("Aportes recientes", "Ver historial", onOpenProgress)
        }
        item(key = "recent") {
            RecentDepositsCard(deposits = snapshot.recentDeposits.take(3), goals = snapshot.goals, currency = currency)
        }
    }
}

// ---------------------------------------------------------------------------
// 1. Black hero card: photo, name, year, colour and speedometer
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotoHeroCard(
    userId: String,
    moto: Motorcycle?,
    @Suppress("UNUSED_PARAMETER") photoRevision: Int,
    saved: Double,
    target: Double,
    goalsCount: Int,
    otherTotals: List<CurrencyTotal>,
    currency: String,
    onEditMotorcycle: () -> Unit
) {
    val photo = rememberMotoPhoto(userId, moto)
    Surface(
        shape = CardShape,
        color = HomeCardBlack,
        modifier = Modifier.fillMaxWidth().testTag("hero_moto_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            // Corner row: "Tu meta" on the left, edit on the right — above the photo, never over the bike
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(shape = CircleShape, color = Color.White) {
                    Text(
                        text = "Tu meta",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = HomeActionBlue,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = onEditMotorcycle,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White, contentColor = TextStrong),
                    modifier = Modifier.size(48.dp).testTag("edit_moto_icon_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar tu moto", modifier = Modifier.size(20.dp))
                }
            }

            // Full-width photo, shown whole (Fit) on black
            val photoModifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(200.dp)
            if (photo != null) {
                GoalPhotoImage(
                    model = photo,
                    contentDescription = "Foto de ${moto?.name ?: "tu moto"}",
                    shape = RoundedCornerShape(0.dp),
                    fill = HomeCardBlack,
                    modifier = photoModifier
                )
            } else {
                Box(
                    modifier = photoModifier
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF111A24))
                        .clickable(role = Role.Button, onClick = onEditMotorcycle),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = Color(0xFF7CC4F0))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (moto == null) "Agrega tu moto soñada" else "Agregar foto de tu moto",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }

            // Name + year + colour (wraps instead of cutting)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = moto?.name?.takeIf { it.isNotBlank() } ?: "Tu moto",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(end = 4.dp)
                )
                if (moto != null) {
                    HeroChip(moto.year.toString())
                    if (moto.color.isNotBlank()) HeroChip(moto.color)
                }
            }

            // Speedometer
            val fraction = if (target > 0.0) (saved / target).toFloat() else 0f
            SavingsGauge(
                fraction = fraction,
                amountText = formatCurrency(saved, currency),
                subtitleText = if (target > 0.0) {
                    "${formatPercentOneDecimal(saved / target)} de ${formatCurrency(target, currency)}"
                } else "Crea una meta para empezar",
                progressColor = HomeProgressOrange,
                modifier = Modifier.padding(horizontal = 12.dp).padding(top = 8.dp)
            )
            if (goalsCount > 0) {
                Text(
                    text = if (goalsCount == 1) "Total de tu meta" else "Suma de tus $goalsCount metas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
            // Goals in other currencies are listed apart: amounts are never converted or added.
            otherTotals.forEach { t ->
                Text(
                    text = "Además: ${moneyNb(t.saved, t.money)} de ${moneyNb(t.target, t.money)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 16.dp, end = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(shape = CircleShape, color = Color(0xFF1E2A36)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// 2. This month + estimate from real deposits
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThisMonthCard(
    monthLabel: String,
    saved: Double,
    target: Double,
    estimate: SavingsEstimate,
    currency: String
) {
    val progress = if (target > 0.0) (saved / target).toFloat().coerceIn(0f, 1f) else 0f
    WhiteCard(modifier = Modifier.testTag("home_month_card")) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Este mes, $monthLabel",
                style = MaterialTheme.typography.titleSmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
            if (target > 0.0) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = HomeProgressOrangeText
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = formatCurrency(saved, currency),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = TextStrong
            )
            if (target > 0.0) {
                Text(
                    text = "de ${formatCurrency(target, currency)}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        if (target > 0.0) {
            ProgressBar(progress = progress, height = 10.dp)
            Text(
                text = if (saved >= target) {
                    "¡Cumpliste tu meta del mes!"
                } else {
                    "Te faltan ${money(target - saved, currency)} para tu meta del mes"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        } else {
            Text(
                text = "Define una meta mensual en tu perfil para medir tu mes.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        // "Según tus aportes"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(HomeChipTint)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("home_estimate"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Según tus aportes",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextStrong
                )
                Text(
                    text = when (estimate) {
                        SavingsEstimate.NoDeposits -> "Haz tu primer aporte para ver tu estimado"
                        is SavingsEstimate.Completed -> "Promedio: ${money(estimate.monthlyAverage, currency)} al mes"
                        is SavingsEstimate.OnTrack -> "Promedio: ${money(estimate.monthlyAverage, currency)} al mes"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
            val right = when (estimate) {
                SavingsEstimate.NoDeposits -> null
                is SavingsEstimate.Completed -> "¡Meta cumplida!"
                is SavingsEstimate.OnTrack -> "~${NumberFormat.getIntegerInstance(Locale.US).format(estimate.monthsLeft)} " +
                    if (estimate.monthsLeft == 1) "mes" else "meses"
            }
            if (right != null) {
                Text(
                    text = right,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = if (estimate is SavingsEstimate.Completed) HomeDepositGreen else HomeActionBlue,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Quick deposit to the moto goal
// ---------------------------------------------------------------------------

@Composable
private fun QuickDepositCard(
    motoGoal: SavingsGoal?,
    currencyCode: String,
    enabled: Boolean,
    onQuickDeposit: (SavingsGoal, Double) -> Unit,
    onEditMotorcycle: () -> Unit
) {
    WhiteCard(modifier = Modifier.testTag("home_quick_card")) {
        Text(
            text = "Aporte rápido a tu moto",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextStrong
        )
        if (motoGoal == null) {
            Text(
                text = "Agrega tu moto y su precio para aportar con un toque.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            Button(
                onClick = onEditMotorcycle,
                colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Agregar mi moto") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickDepositAmounts.forEach { amount ->
                    Button(
                        onClick = { onQuickDeposit(motoGoal, amount) },
                        enabled = enabled,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HomeChipTint,
                            contentColor = HomeActionBlue,
                            disabledContainerColor = HomeChipTint.copy(alpha = 0.6f),
                            disabledContentColor = HomeActionBlue.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("quick_deposit_${amount.toInt()}")
                    ) {
                        Text(
                            text = "+${motoGoal.money(currencyCode).symbol.ifBlank { "S/" }} ${amount.toInt()}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Active goals (vertical list with photos)
// ---------------------------------------------------------------------------

@Composable
private fun ActiveGoalsCard(
    goals: List<SavingsGoal>,
    moto: Motorcycle?,
    userId: String,
    currency: String,
    onOpenGoal: (SavingsGoal) -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onCreateGoal: () -> Unit
) {
    WhiteCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        if (goals.isEmpty()) {
            Text(
                text = "No tienes metas activas.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = onCreateGoal,
                colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 8.dp)
            ) { Text("Crear una meta") }
        }
        goals.forEachIndexed { index, goal ->
            if (index > 0) HorizontalDivider(color = BarTrack)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClickLabel = "Ver meta") { onOpenGoal(goal) }
                    .padding(vertical = 10.dp)
                    .testTag("home_goal_${goal.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GoalPhotoThumb(goal = goal, moto = moto, userId = userId, onAddPhoto = { onEditGoal(goal) })
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextStrong,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatPercentOneDecimal(
                                if (goal.targetAmount > 0) goal.savedAmount / goal.targetAmount else 0.0
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                            color = HomeActionBlue
                        )
                    }
                    ProgressBar(progress = goal.progressFraction, height = 6.dp)
                    Text(
                        text = "${moneyNb(goal.savedAmount, goal.money(currency))} de ${moneyNb(goal.targetAmount, goal.money(currency))}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = TextMuted
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Last 3 deposits
// ---------------------------------------------------------------------------

/** "Hoy, 22 dic", "Ayer, 21 dic", "18 dic" or "18 dic 2025". */
fun relativeDepositDate(deposit: SavingsDeposit, today: Calendar = Calendar.getInstance()): String {
    val y = deposit.year.toInt()
    val m = deposit.month.toInt()
    val d = deposit.day.toInt()
    val base = "$d ${monthShortName(m).lowercase(Locale("es"))}"
    val depositDay = Calendar.getInstance().apply {
        clear()
        set(y, m - 1, d)
    }
    val todayStart = (today.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    val diffDays = Math.round((todayStart.timeInMillis - depositDay.timeInMillis) / 86_400_000.0)
    return when {
        diffDays == 0L -> "Hoy, $base"
        diffDays == 1L -> "Ayer, $base"
        y != today.get(Calendar.YEAR) -> "$base $y"
        else -> base
    }
}

@Composable
private fun RecentDepositsCard(deposits: List<SavingsDeposit>, goals: List<SavingsGoal>, currency: String) {
    WhiteCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        if (deposits.isEmpty()) {
            Text(
                text = "Aún no tienes aportes. Usa \"+ Ahorrar\" o un aporte rápido para empezar.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        }
        deposits.forEach { dep ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dep.goalTitle.ifBlank { "Meta" },
                        style = MaterialTheme.typography.titleSmall,
                        color = TextStrong
                    )
                    Text(
                        text = relativeDepositDate(dep),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Text(
                    text = "+${formatMoney(dep.amount, goals.firstOrNull { it.id == dep.goalId }?.money(currency) ?: Money.of(currency))}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = HomeDepositGreen
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun WhiteCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Surface(shape = CardShape, color = Color.White, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) { content() }
    }
}

@Composable
private fun ProgressBar(progress: Float, height: androidx.compose.ui.unit.Dp) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape),
        color = HomeProgressOrange,
        trackColor = BarTrack,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@Composable
private fun SectionHeader(title: String, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = TextStrong,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onAction,
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Text(actionLabel, color = HomeActionBlue, style = MaterialTheme.typography.titleSmall)
        }
    }
}
