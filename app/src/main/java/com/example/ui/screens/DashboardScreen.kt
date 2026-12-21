package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.PhotoStorage
import com.example.data.SavingsGoal
import com.example.data.formatCurrency
import com.example.data.monthFullName
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.CockpitCard
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.ui.components.DepositRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LivePulseDot
import com.example.ui.components.StaggeredReveal
import com.example.ui.components.TachometerGauge
import com.example.ui.components.pressScale
import com.example.ui.viewmodel.MotoMetaDashboardSnapshot

@Composable
fun DashboardScreen(
    userId: String,
    snapshot: MotoMetaDashboardSnapshot,
    photoRevision: Int,
    onEditMotorcycle: () -> Unit,
    onQuickDeposit: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenProgress: () -> Unit,
    onCreateGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = snapshot.profile.currencyCode
    val moto = snapshot.motorcycle
    val localPhotoFile = remember(userId, photoRevision) {
        PhotoStorage.getLocalPhotoFile(context, userId)
    }
    val remoteThumbBitmap = remember(moto?.photoThumbnailBase64) {
        moto?.photoThumbnailBase64?.let { PhotoStorage.decodeBase64ToBitmap(it) }
    }
    val monthlyProgress = if (snapshot.profile.monthlyTarget > 0.0) {
        (snapshot.thisMonthSaved / snapshot.profile.monthlyTarget).toFloat().coerceIn(0f, 1f)
    } else 0f
    val monthlyMet = snapshot.profile.monthlyTarget > 0.0 &&
        snapshot.thisMonthSaved >= snapshot.profile.monthlyTarget

    val activeGoals = remember(snapshot.goals) {
        snapshot.goals.filter { !it.completed }.sortedByDescending { it.progressFraction }
    }

    val heroInteraction = remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Pro Centered Motorcycle Studio Showcase Card
        item {
            StaggeredReveal(delayMillis = 0L) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(heroInteraction, 0.975f)
                    .clip(MaterialTheme.shapes.large)
                    .clickable(
                        interactionSource = heroInteraction,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onEditMotorcycle
                    )
                    .testTag("hero_moto_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Clean, sharp, centered motorcycle photo window (no hazy white fog over the bike)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(212.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            localPhotoFile.exists() -> {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(localPhotoFile)
                                        .memoryCacheKey("${localPhotoFile.absolutePath}_$photoRevision")
                                        .diskCacheKey("${localPhotoFile.absolutePath}_$photoRevision")
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Foto de tu moto",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.Center
                                )
                            }
                            remoteThumbBitmap != null -> {
                                Image(
                                    bitmap = remoteThumbBitmap.asImageBitmap(),
                                    contentDescription = "Foto de tu moto",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.Center
                                )
                            }
                            else -> {
                                Image(
                                    painter = painterResource(id = R.drawable.img_moto_hero),
                                    contentDescription = "Moto de ejemplo en garaje",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.Center
                                )
                            }
                        }

                        // Subtle dark edge vignette ONLY along the top edge for floating pills
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f),
                                            1.0f to androidx.compose.ui.graphics.Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Floating top pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = if (moto != null) "${moto.year} • ${moto.engineCc} cc" else "GARAJE PRINCIPAL",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                IconButton(
                                    onClick = onEditMotorcycle,
                                    modifier = Modifier.testTag("edit_moto_icon_button")
                                ) {
                                    Icon(
                                        imageVector = if (moto == null) Icons.Rounded.PhotoCamera else Icons.Rounded.Edit,
                                        contentDescription = "Editar foto y detalles de tu moto",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Crisp Pro Centered Info Deck beneath the motorcycle
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = moto?.name ?: "Agrega tu moto soñada",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        if (moto != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${moto.brand} ${moto.model}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (moto.color.isNotBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = moto.color,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Valor objetivo: ${formatCurrency(moto.targetPrice, currency)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "Toca aquí para subir su foto y ficha técnica",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
            }
        }

        // 2. Tachometer Progress Gauge Card + Primary Action
        item {
            StaggeredReveal(delayMillis = 60L) {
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
                        Text(
                            text = "PROGRESO GLOBAL",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val etaText = when {
                            snapshot.primaryTargetPrice <= 0.0 -> "Fija tu meta"
                            snapshot.estimatedMonthsLeft == 0 -> "¡Completado!"
                            snapshot.estimatedMonthsLeft != null -> "Est. ~${snapshot.estimatedMonthsLeft} meses"
                            else -> "Sin ritmo aún"
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = etaText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    TachometerGauge(
                        savedAmount = snapshot.totalSaved,
                        targetAmount = snapshot.primaryTargetPrice,
                        currencyCode = currency
                    )

                    val needsFirstGoal = snapshot.goals.isEmpty() && (moto == null || moto.targetPrice <= 0.0)
                    Button(
                        onClick = if (needsFirstGoal) onCreateGoal else onQuickDeposit,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("dashboard_primary_cta")
                    ) {
                        Icon(
                            imageVector = if (needsFirstGoal) Icons.Rounded.Flag else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = if (needsFirstGoal) "Crear mi primera meta" else "Registrar ahorro",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            }
        }

        // 3. This Month card (single source for monthly pace)
        item {
            StaggeredReveal(delayMillis = 120L) {
                ThisMonthCard(
                    monthLabel = monthFullName(snapshot.currentMonth),
                    saved = snapshot.thisMonthSaved,
                    target = snapshot.profile.monthlyTarget,
                    averagePace = snapshot.averageMonthlyPace,
                    progress = monthlyProgress,
                    met = monthlyMet,
                    currency = currency,
                    onClick = onOpenProgress
                )
            }
        }

        // 4. Active goals carousel
        if (activeGoals.isNotEmpty()) {
            item {
                StaggeredReveal(delayMillis = 170L) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = "Tus metas activas",
                            actionLabel = "Ver todas",
                            onAction = onOpenGoals
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(activeGoals.take(6), key = { it.id }) { goal ->
                                GoalMiniCard(
                                    goal = goal,
                                    currency = currency,
                                    onClick = onOpenGoals
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Recent Deposits Preview
        item {
            StaggeredReveal(delayMillis = 220L) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(
                title = "Aportes recientes",
                actionLabel = if (snapshot.recentDeposits.isNotEmpty()) "Ver historial" else null,
                onAction = onOpenProgress
            )

            if (snapshot.recentDeposits.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.Savings,
                    title = "Sin aportes todavía",
                    subtitle = "Registra tu primer ahorro para activar tus gráficos mensuales y ver crecer tu fondo.",
                    actionLabel = if (snapshot.goals.isEmpty()) "Crear meta" else "Registrar aporte",
                    onAction = if (snapshot.goals.isEmpty()) onCreateGoal else onQuickDeposit
                )
            } else {
                CockpitCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        snapshot.recentDeposits.forEach { dep ->
                            DepositRow(deposit = dep, currencyCode = currency)
                        }
                    }
                }
            }
            }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ThisMonthCard(
    monthLabel: String,
    saved: Double,
    target: Double,
    averagePace: Double,
    progress: Float,
    met: Boolean,
    currency: String,
    onClick: () -> Unit
) {
    val accent = if (met) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    CockpitCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "ESTE MES · ${monthLabel.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Ver análisis",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                AnimatedCurrencyText(
                    amount = saved,
                    currencyCode = currency,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (target > 0.0) {
                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.12f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            if (met) LivePulseDot(color = accent)
                            Text(
                                text = if (met) "Meta cumplida" else "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = accent
                            )
                        }
                    }
                }
            }

            if (target > 0.0) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(CircleShape),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (met) {
                            "+${formatCurrency(saved - target, currency)} sobre ${formatCurrency(target, currency)}"
                        } else {
                            "Faltan ${formatCurrency(target - saved, currency)} de ${formatCurrency(target, currency)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Prom. ${formatCurrency(averagePace, currency)}/mes",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = "Define una meta mensual en tu perfil para medir tu ritmo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GoalMiniCard(
    goal: SavingsGoal,
    currency: String,
    onClick: () -> Unit
) {
    val category = goal.categoryEnum
    val accent = category.accentColor()
    CockpitCard(
        modifier = Modifier
            .width(176.dp)
            .testTag("dashboard_goal_${goal.id}"),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = category.icon(),
                        contentDescription = category.labelEs,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "${(goal.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = accent
                )
            }
            Text(
                text = goal.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { goal.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                text = "Faltan ${formatCurrency(goal.remainingAmount, currency)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
