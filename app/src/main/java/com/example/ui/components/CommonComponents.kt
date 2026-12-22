package com.example.ui.components

import com.example.ui.theme.TextSub
import com.example.ui.theme.TextMain
import com.example.data.relativeDepositDate
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavingsDeposit
import com.example.data.Money
import com.example.data.Motorcycle
import com.example.data.SavingsGoal
import com.example.data.formatMoney
import com.example.ui.theme.HomeActionBlue
import com.example.ui.theme.HomeDepositGreen
import com.example.ui.theme.HomePhotoPlaceholder

@Composable
fun CockpitCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = androidx.compose.runtime.remember {
        androidx.compose.foundation.interaction.MutableInteractionSource()
    }
    val cardModifier = if (onClick != null) {
        modifier
            .pressScale(interactionSource, 0.97f)
            .clip(MaterialTheme.shapes.large)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    } else {
        modifier
    }
    Surface(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        content()
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    badge: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = CircleShape,
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * One deposit in a list: the goal's photo (or a light-blue box with its initial), goal name,
 * date and note, and the amount in that goal's currency.
 */
@Composable
fun DepositRow(
    deposit: SavingsDeposit,
    money: Money,
    goal: SavingsGoal?,
    userId: String,
    motorcycle: Motorcycle?,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val amountText = "+${formatMoney(deposit.amount, money).replace(' ', '\u00A0')}"
    val dateText = relativeDepositDate(deposit)
    val name = goal?.title?.takeIf { it.isNotBlank() } ?: deposit.goalTitle.ifBlank { "Meta" }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val photo = goal?.let { rememberGoalPhoto(it, motorcycle, userId) }
        val thumbModifier = Modifier.size(width = 64.dp, height = 44.dp)
        if (photo != null) {
            GoalPhotoImage(model = photo, contentDescription = null, shape = RoundedCornerShape(12.dp), modifier = thumbModifier)
        } else {
            Box(
                modifier = thumbModifier.clip(RoundedCornerShape(12.dp)).background(HomePhotoPlaceholder),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = HomeActionBlue
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            // Long names wrap to a second line instead of being cut with "..."
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextMain,
                maxLines = 2
            )
            Text(
                text = if (deposit.note.isNotBlank()) "$dateText • ${deposit.note}" else dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSub,
                maxLines = 2,
                softWrap = deposit.note.isNotBlank()
            )
        }

        Text(
            text = amountText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = HomeDepositGreen,
            maxLines = 1,
            softWrap = false
        )

        if (onDelete != null) {
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp).testTag("delete_deposit_${deposit.id}")) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Borrar aporte de $amountText, $dateText",
                    tint = TextSub,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CockpitCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Official MotoMeta M isotipo rendered cleanly on light or dark backgrounds.
 */
@Composable
fun MotoMetaIsotipo(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.brand_isotipo_m),
        contentDescription = "Isotipo MotoMeta",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

/**
 * Official full M MOTOMETA lockup using white text on dark surfaces or ink black on light surfaces.
 */
@Composable
fun MotoMetaWordmarkLogo(
    onDarkBackground: Boolean,
    height: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(
            id = if (onDarkBackground) R.drawable.brand_logo_light else R.drawable.brand_logo_dark
        ),
        contentDescription = "MotoMeta",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height)
    )
}
