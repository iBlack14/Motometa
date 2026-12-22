package com.example.ui.sheets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LocalDay
import com.example.data.daysInMonth
import com.example.data.longLabelEs
import com.example.data.monthFullName
import com.example.data.monthShortName
import com.example.data.shortLabelEs
import com.example.ui.theme.DisabledButtonBg
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeChipTint
import com.example.ui.theme.HomeProgressOrange
import com.example.ui.theme.SecondaryButtonBg
import com.example.ui.theme.SecondaryButtonText
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextSub

private val WEEK_HEADERS = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
private val CELL_HEIGHT = 46.dp
private const val GRID_ROWS = 6
private val GRID_HEIGHT = CELL_HEIGHT * GRID_ROWS + 28.dp   // 6 weeks + weekday header: same in every month
private val PastGrey = Color(0xFFA3B1BD)

/**
 * Bottom panel with the app's own calendar (Monday first, Spanish). Only future days can be chosen.
 * Tapping outside or Android's back closes only this panel.
 */
@Composable
fun MonthCalendarPanel(
    visible: Boolean,
    initial: LocalDay?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDay?) -> Unit,
    today: LocalDay = LocalDay.today()
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Cerrar calendario",
                        onClick = onDismiss
                    )
                    .testTag("calendar_scrim")
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CalendarContent(initial = initial, today = today, onConfirm = onConfirm)
        }
    }
}

@Composable
private fun CalendarContent(initial: LocalDay?, today: LocalDay, onConfirm: (LocalDay?) -> Unit) {
    val start = initial ?: today
    var year by remember(initial) { mutableIntStateOf(start.year) }
    var month by remember(initial) { mutableIntStateOf(start.month) }
    var selected by remember(initial) { mutableStateOf(initial?.takeIf { it > today }) }
    var showMonths by remember { mutableStateOf(false) }

    val canGoBack = if (showMonths) year > today.year else (year * 12 + month) > (today.year * 12 + today.month)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Color.White)
            // swallow taps so they don't reach the scrim
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .testTag("calendar_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            NavArrow(
                left = true, enabled = canGoBack,
                label = if (showMonths) "Año anterior" else "Mes anterior"
            ) {
                if (showMonths) year-- else if (month == 1) { month = 12; year-- } else month--
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClickLabel = if (showMonths) "Ver días" else "Elegir mes") {
                        showMonths = !showMonths
                    }
                    .testTag("calendar_title"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (showMonths) "$year" else "${monthFullName(month)} $year",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextMain
                )
                Icon(
                    if (showMonths) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null, tint = TextMain
                )
            }
            NavArrow(left = false, enabled = true, label = if (showMonths) "Año siguiente" else "Mes siguiente") {
                if (showMonths) year++ else if (month == 12) { month = 1; year++ } else month++
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(GRID_HEIGHT)) {
            if (showMonths) {
                MonthGrid(year = year, today = today, currentMonth = month) { m ->
                    month = m
                    showMonths = false
                }
            } else {
                DayGrid(year = year, month = month, today = today, selected = selected) { selected = it }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onConfirm(null) },
                colors = ButtonDefaults.buttonColors(containerColor = SecondaryButtonBg, contentColor = SecondaryButtonText),
                elevation = null,
                modifier = Modifier.weight(0.8f).heightIn(min = 52.dp).testTag("calendar_clear")
            ) { Text("Sin fecha", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)) }
            Button(
                onClick = { selected?.let { onConfirm(it) } },
                enabled = selected != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HomeActionBlue, contentColor = Color.White,
                    disabledContainerColor = DisabledButtonBg, disabledContentColor = TextSub
                ),
                modifier = Modifier.weight(1.2f).heightIn(min = 52.dp).testTag("calendar_confirm")
            ) {
                Text(
                    selected?.let { "Usar ${it.shortLabelEs()}" } ?: "Elige un día",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NavArrow(left: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = HomeChipTint, contentColor = TextMain,
            disabledContainerColor = HomeChipTint.copy(alpha = 0.5f), disabledContentColor = PastGrey
        ),
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            if (left) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = label
        )
    }
}

@Composable
private fun DayGrid(year: Int, month: Int, today: LocalDay, selected: LocalDay?, onSelect: (LocalDay) -> Unit) {
    val first = LocalDay(year, month, 1)
    val offset = first.dayOfWeekMondayFirst
    val days = daysInMonth(year, month)
    Column {
        Row(modifier = Modifier.fillMaxWidth().height(28.dp)) {
            WEEK_HEADERS.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = TextSub)
                }
            }
        }
        for (week in 0 until GRID_ROWS) {
            Row(modifier = Modifier.fillMaxWidth().height(CELL_HEIGHT)) {
                for (col in 0 until 7) {
                    val dayNumber = week * 7 + col - offset + 1
                    Box(Modifier.weight(1f).height(CELL_HEIGHT), contentAlignment = Alignment.Center) {
                        if (dayNumber in 1..days) {
                            val day = LocalDay(year, month, dayNumber)
                            DayCell(
                                day = day,
                                isToday = day == today,
                                selectable = day > today,
                                isSelected = day == selected,
                                onClick = { onSelect(day) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(day: LocalDay, isToday: Boolean, selectable: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    val description = day.longLabelEs() + when {
        isToday -> ", hoy, no disponible"
        !selectable -> ", no disponible"
        isSelected -> ", elegido"
        else -> ""
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .then(if (isSelected) Modifier.background(HomeActionBlue) else Modifier)
            .then(if (isToday) Modifier.border(2.dp, HomeProgressOrange, CircleShape) else Modifier)
            .then(if (selectable) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = description }
            .testTag("day_${day.toIso()}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "${day.day}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
            color = when {
                isSelected -> Color.White
                !selectable -> PastGrey
                else -> TextMain
            }
        )
    }
}

@Composable
private fun MonthGrid(year: Int, today: LocalDay, currentMonth: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        (1..12).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { m ->
                    // A month is usable if it still has a day after today.
                    val enabled = LocalDay(year, m, daysInMonth(year, m)) > today
                    val isCurrent = m == currentMonth
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isCurrent) HomeActionBlue else HomeChipTint.copy(alpha = if (enabled) 1f else 0.5f))
                            .then(if (enabled) Modifier.clickable(role = Role.Button) { onSelect(m) } else Modifier)
                            .testTag("month_$m"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            monthShortName(m).lowercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isCurrent -> Color.White
                                enabled -> TextMain
                                else -> PastGrey
                            }
                        )
                    }
                }
            }
        }
    }
}
