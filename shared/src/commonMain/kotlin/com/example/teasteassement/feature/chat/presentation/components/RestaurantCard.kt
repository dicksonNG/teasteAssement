package com.example.teasteassement.feature.chat.presentation.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AssistChipDefaults
import com.example.teasteassement.core.designsystem.IconText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.DistancePill
import com.example.teasteassement.core.designsystem.OpenStatusPill
import com.example.teasteassement.core.designsystem.ConstraintNotePill
import com.example.teasteassement.core.designsystem.RestaurantImage
import com.example.teasteassement.core.designsystem.StationPill
import com.example.teasteassement.core.designsystem.TransitPill
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.designsystem.WalkPill
import com.example.teasteassement.feature.chat.presentation.TransitPillMode
import com.example.teasteassement.feature.chat.presentation.TransitPillUi
import androidx.compose.ui.tooling.preview.Preview
import com.example.teasteassement.feature.chat.presentation.RestaurantCardUi

/**
 * Tapping the card (or a verified address) opens the detail screen; the chevron
 * expands inline details (why it suits you, what diners love, open-in-maps).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestaurantCard(
    card: RestaurantCardUi,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenMap: () -> Unit,
    onBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    ElevatedCard(onClick = onOpenDetail, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RestaurantImage(
                    url = card.thumbnailUrl,
                    cuisine = card.cuisine,
                    contentDescription = card.name,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        card.ratingLabel?.let { RatingBadge(it) }
                    }
                    Text(
                        text = listOf(card.cuisine, card.district).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    card.priceRange?.let {
                        IconText(
                            icon = AppIcons.Budget,
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconSize = 14.dp,
                        )
                    }
                }
            }

            if (card.openStatus != null || card.distanceText != null || card.transit != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    card.openStatus?.let { OpenStatusPill(it.isOpen, it.label) }
                    if (card.transit != null) {
                        when (card.transit.mode) {
                            TransitPillMode.RIDE -> {
                                TransitPill(card.transit.text)
                                card.transit.stationText?.let { StationPill(it) }
                            }
                            TransitPillMode.WALK -> {
                                WalkPill(card.transit.text)
                                card.transit.stationText?.let { StationPill(it) }
                            }
                            TransitPillMode.STATION_ONLY -> StationPill(card.transit.stationText ?: card.transit.text)
                        }
                        card.transitConstraintNote?.let { ConstraintNotePill(it) }
                    } else {
                        card.distanceText?.let { DistancePill(it) }
                    }
                }
            }

            card.transit?.originLabel?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            card.address?.let { AddressRow(it, card.isAddressVerified, onClick = onOpenDetail) }

            if (card.signatureDishes.isNotEmpty()) DishChips(card.signatureDishes.take(MAX_CHIPS))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "撳入去睇地圖同詳情",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                AssistChip(
                    onClick = onBook,
                    label = { Text("訂座") },
                    leadingIcon = {
                        Icon(AppIcons.Event, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                    },
                )
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = AppIcons.ExpandMore,
                        contentDescription = if (expanded) "收埋詳情" else "睇多啲",
                        modifier = Modifier.rotate(chevronRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    card.reason?.let { InfoBox(AppIcons.Tip, "點解啱你", it, highlight = true) }
                    card.reviewSummary?.let { InfoBox(AppIcons.Reviews, "食客點講", it, highlight = false) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenDetail, modifier = Modifier.weight(1f)) { Text("詳情") }
                        FilledTonalButton(onClick = onOpenMap, modifier = Modifier.weight(1f)) {
                            Icon(AppIcons.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("喺地圖打開")
                        }
                    }
                }
            }
        }
    }
}

/** Verified addresses are styled as links; unverified ones are muted with a hint. */
@Composable
internal fun AddressRow(address: String, isVerified: Boolean, onClick: () -> Unit) {
    val color = if (isVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (isVerified) {
            Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Icon(AppIcons.Place, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = address,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            textDecoration = if (isVerified) TextDecoration.Underline else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        if (isVerified) {
            IconText(AppIcons.Verified, "已核實", style = MaterialTheme.typography.labelSmall, color = color, iconSize = 14.dp)
        } else {
            Text("未核實", style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DishChips(dishes: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        dishes.forEach { dish ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(50),
            ) {
                IconText(
                    icon = AppIcons.Dish,
                    text = dish,
                    style = MaterialTheme.typography.labelMedium,
                    iconSize = 14.dp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
internal fun RatingBadge(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.padding(start = 6.dp),
    ) {
        IconText(
            icon = AppIcons.Star,
            text = label,
            style = MaterialTheme.typography.labelMedium,
            iconSize = 14.dp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun InfoBox(icon: ImageVector, title: String, body: String, highlight: Boolean) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp)) {
            IconText(icon, title, style = MaterialTheme.typography.labelLarge, iconSize = 16.dp)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val MAX_CHIPS = 3

private fun previewCard(
    transit: TransitPillUi? = null,
    distanceText: String? = null,
    note: String? = null,
) = RestaurantCardUi(
    key = "1-0", messageId = 1, index = 0, name = "Sample Ramen House", cuisine = "拉麵", district = "Burnaby (Metrotown)",
    address = "123 Sample St, Burnaby, BC", isAddressVerified = true, priceRange = "$18–$28 CAD", ratingLabel = "4.4",
    signatureDishes = listOf("豚骨拉麵", "炸雞"), reviewSummary = null, reason = null, thumbnailUrl = null,
    mapsLocation = "123 Sample St, Burnaby, BC", bookingUrl = "https://example.com",
    distanceText = distanceText, transit = transit, transitConstraintNote = note,
)

@Preview
@Composable
private fun RestaurantCardTransitPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(transit = TransitPillUi("SkyTrain 約 25 分鐘，唔使轉車", "近 Metrotown 站 · 行 6 分鐘")),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}

@Preview
@Composable
private fun RestaurantCardDistanceOnlyPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(distanceText = "2.4 km · 開車約 6 分鐘"),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}

@Preview
@Composable
private fun RestaurantCardConstraintNotMetPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(transit = TransitPillUi("SkyTrain 約 32 分鐘，轉 1 次車", null), note = "要轉車"),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}

@Preview
@Composable
private fun RestaurantCardWalkPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(transit = TransitPillUi("行路約 8 分鐘，唔使搭車", "近 Coquitlam Central 站 · 行 8 分鐘", TransitPillMode.WALK, "由屋企（Coquitlam Central）計")),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}

@Preview
@Composable
private fun RestaurantCardRideWithOriginPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(transit = TransitPillUi("SkyTrain 約 25 分鐘，唔使轉車", "近 Metrotown 站 · 行 6 分鐘", TransitPillMode.RIDE, "由目前位置計")),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}

@Preview
@Composable
private fun RestaurantCardStationOnlyPreview() {
    AppTheme {
        RestaurantCard(
            card = previewCard(transit = TransitPillUi("近 Metrotown 站 · 行 6 分鐘", null, TransitPillMode.STATION_ONLY, null)),
            expanded = false, onToggle = {}, onOpenDetail = {}, onOpenMap = {}, onBook = {},
        )
    }
}
