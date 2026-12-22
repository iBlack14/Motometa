package com.example.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyTotal
import com.example.data.Money
import com.example.data.Motorcycle
import com.example.data.SavingsGoal
import com.example.data.formatMoney
import com.example.data.formatPercentOneDecimal
import com.example.data.money
import com.example.ui.components.AddPhotoPlaceholder
import com.example.ui.components.GoalPhotoImage
import com.example.ui.components.isMotoGoal
import com.example.ui.components.rememberGoalPhoto
import com.example.ui.sheets.SecondaryPhotoButton
import com.example.ui.sheets.rememberGoalPhotoLauncher
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeBackground
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.HomeProgressOrange
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot
import java.io.File

private enum class GoalFilter(val label: String) { ALL("Todas"), ACTIVE("Activas"), DONE("Completadas") }

private val GoalCardShape = RoundedCornerShape(22.dp)
private val PhotoShape = RoundedCornerShape(16.dp)
private val BarTrackLight = Color(0xFFDCE6EE)
private val BarTrackDark = Color(0xFF26313D)
private val SkyText = Color(0xFF7CC4F0)

/** Money text that never breaks between the symbol and the number. */
private fun nb(text: String) = text.replace(' ', '\u00A0')

@Composable
fun GoalsScreen(
    snapshot: MotoMetaDashboardSnapshot,
    onCreateGoal: () -> Unit,
    onOpenGoalDetail: (SavingsGoal) -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onDepositToGoal: (SavingsGoal) -> Unit,
    onSetGoalPhoto: (SavingsGoal, File) -> Unit,
    onEditMotorcycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val defaultCode = snapshot.profile.currencyCode
    val moto = snapshot.motorcycle
    var filter by rememberSaveable { mutableStateOf(GoalFilter.ALL) }
    var photoFor by remember { mutableStateOf<SavingsGoal?>(null) }

    val sorted = remember(snapshot.goals, moto) {
        snapshot.goals.sortedWith(
            compareBy<SavingsGoal> { it.completed }
                .thenByDescending { isMotoGoal(it, moto) }
                .thenBy { it.createdAtMillis }
        )
    }
    val active = sorted.filter { !it.completed }
    val done = sorted.filter { it.completed }
    val shown = when (filter) {
        GoalFilter.ALL -> sorted
        GoalFilter.ACTIVE -> active
        GoalFilter.DONE -> done
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize().background(HomeBackground).testTag("goals_list"),
        // Room at the end so the fixed menu never hides the last card.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp + navBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (snapshot.goals.isEmpty()) {
            item(key = "empty") { NoGoalsCard(onCreateGoal) }
            return@LazyColumn
        }

        item(key = "summary") { SummaryCard(snapshot.goalTotals) }

        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(
                    "Tus metas",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextMain,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onCreateGoal,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = HomeActionBlue),
                    elevation = null,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("new_goal_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nueva meta", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        item(key = "filters") {
            FilterBar(
                selected = filter,
                counts = mapOf(GoalFilter.ALL to sorted.size, GoalFilter.ACTIVE to active.size, GoalFilter.DONE to done.size),
                onSelect = { filter = it }
            )
        }

        if (shown.isEmpty()) {
            item(key = "filter_empty") {
                val closest = active.maxByOrNull { it.progressFraction }
                InfoCard(
                    title = if (filter == GoalFilter.DONE) "Aún no completas una meta" else "No tienes metas activas",
                    body = if (filter == GoalFilter.DONE && closest != null) {
                        "La más cercana es ${closest.title}: ${formatPercentOneDecimal(closest.savedAmount / closest.targetAmount.coerceAtLeast(0.01))}."
                    } else if (filter == GoalFilter.DONE) "Cuando completes una, aparecerá aquí." else "¡Todas tus metas están cumplidas!"
                )
            }
        }

        items(shown, key = { it.id }) { goal ->
            GoalCard(
                goal = goal,
                money = goal.money(defaultCode),
                moto = moto,
                userId = snapshot.userId,
                onOpen = { onOpenGoalDetail(goal) },
                onEdit = { onEditGoal(goal) },
                onAddPhoto = { if (isMotoGoal(goal, moto)) onEditMotorcycle() else photoFor = goal },
                onDeposit = { onDepositToGoal(goal) }
            )
        }
    }

    photoFor?.let { goal ->
        PhotoSourceSheet(
            goalTitle = goal.title,
            onDismiss = { photoFor = null },
            onDraft = { draft ->
                onSetGoalPhoto(goal, draft)
                photoFor = null
            }
        )
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun SummaryCard(totals: List<CurrencyTotal>) {
    Surface(shape = RoundedCornerShape(28.dp), color = Color.Black, modifier = Modifier.fillMaxWidth().testTag("goals_summary")) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Total ahorrado en tus metas", style = MaterialTheme.typography.bodyLarge, color = Color(0xFFCBD5E1))
            totals.forEachIndexed { index, total ->
                if (index > 0) Spacer(Modifier.height(4.dp))
                SummaryCurrencyBlock(total = total, big = index == 0)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryCurrencyBlock(total: CurrencyTotal, big: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            nb(formatMoney(total.saved, total.money)),
            style = (if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall)
                .copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = Color.White,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            nb("${formatPercentOneDecimal(total.fraction)} de ${formatMoney(total.target, total.money)}"),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = SkyText,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }
    ProgressBar(total.fraction.toFloat(), BarTrackDark, 10.dp)
    Text(
        if (total.remaining <= 0.0) "¡Metas cumplidas!" else "Te faltan ${nb(formatMoney(total.remaining, total.money))}",
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White
    )
}

@Composable
private fun FilterBar(selected: GoalFilter, counts: Map<GoalFilter, Int>, onSelect: (GoalFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFFD5E3EC))
            .padding(4.dp)
            .testTag("goal_filters"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        GoalFilter.entries.forEach { f ->
            val isSel = f == selected
            Box(
                modifier = Modifier
                    // "Completadas" gets more room so no label ever needs to shrink much
                    .weight(if (f == GoalFilter.DONE) 1.35f else 1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSel) Color.White else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(f) }
                    .semantics { this.selected = isSel }
                    .padding(horizontal = 6.dp)
                    .testTag("filter_${f.name}"),
                contentAlignment = Alignment.Center
            ) {
                // One line always: the text shrinks instead of being cut or wrapped.
                BasicText(
                    text = "${f.label} ${counts[f] ?: 0}",
                    style = TextStyle(
                        fontWeight = FontWeight.Bold,
                        color = if (isSel) SecondaryButtonText else TextSub,
                        textAlign = TextAlign.Center,
                        fontFamily = MaterialTheme.typography.titleSmall.fontFamily
                    ),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp, stepSize = 0.5.sp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCard(
    goal: SavingsGoal,
    money: Money,
    moto: Motorcycle?,
    userId: String,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onAddPhoto: () -> Unit,
    onDeposit: () -> Unit
) {
    val photo = rememberGoalPhoto(goal, moto, userId)
    val fraction = if (goal.targetAmount > 0) goal.savedAmount / goal.targetAmount else 0.0
    Surface(
        shape = GoalCardShape,
        color = Color.White,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                val photoModifier = Modifier.fillMaxWidth().height(150.dp)
                if (photo != null) {
                    GoalPhotoImage(model = photo, contentDescription = "Foto de ${goal.title}", shape = PhotoShape, modifier = photoModifier)
                } else {
                    AddPhotoPlaceholder(onClick = onAddPhoto, shape = PhotoShape, modifier = photoModifier.testTag("add_photo_${goal.id}"))
                }
                IconButton(
                    onClick = onEdit,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White, contentColor = TextMain),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(48.dp)
                        .testTag("edit_goal_${goal.id}")
                ) { Icon(Icons.Outlined.Edit, contentDescription = "Editar ${goal.title}") }
            }
            Column(
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(goal.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextMain)
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        nb(formatMoney(goal.savedAmount, money)),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = TextMain,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(
                        nb("${formatPercentOneDecimal(fraction)} de ${formatMoney(goal.targetAmount, money)}"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = HomeActionBlue,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                ProgressBar(goal.progressFraction, BarTrackLight, 8.dp)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    if (goal.completed) {
                        Text(
                            "¡Meta cumplida!",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = HomeDepositGreen,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).padding(top = 12.dp)
                        )
                    } else {
                        Text(
                            "Faltan ${nb(formatMoney(goal.remainingAmount, money))}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSub,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Button(
                            onClick = onDeposit,
                            colors = ButtonDefaults.buttonColors(containerColor = SecondaryButtonBg, contentColor = SecondaryButtonText),
                            elevation = null,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("deposit_goal_${goal.id}")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Aportar", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, track: Color, height: Dp) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(height).clip(CircleShape),
        color = HomeProgressOrange,
        trackColor = track,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@Composable
private fun NoGoalsCard(onCreateGoal: () -> Unit) {
    Surface(shape = GoalCardShape, color = Color.White, modifier = Modifier.fillMaxWidth().testTag("no_goals")) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Crea tu primera meta", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Text(
                "Ponle nombre y foto a lo que quieres comprar y empieza a ahorrar para lograrlo.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSub,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onCreateGoal,
                colors = ButtonDefaults.buttonColors(containerColor = HomeActionBlue, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Nueva meta", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(shape = GoalCardShape, color = Color.White, modifier = Modifier.fillMaxWidth().testTag("filter_empty")) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = TextSub)
        }
    }
}

/** "Agregar foto" from a card: choose gallery or camera; the photo is saved straight to the goal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceSheet(goalTitle: String, onDismiss: () -> Unit, onDraft: (File) -> Unit) {
    val launcher = rememberGoalPhotoLauncher(onDraft)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Foto de $goalTitle", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = TextMain)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryPhotoButton("Galería", Icons.Outlined.Image, launcher::openGallery, Modifier.weight(1f), enabled = !launcher.processing)
                SecondaryPhotoButton("Cámara", Icons.Outlined.CameraAlt, launcher::openCamera, Modifier.weight(1f), enabled = !launcher.processing)
            }
            launcher.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
