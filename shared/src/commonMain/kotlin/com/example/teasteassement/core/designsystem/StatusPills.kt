package com.example.teasteassement.core.designsystem

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Green 「營業中」 / red 「休息中」 pill. */
@Composable
fun OpenStatusPill(isOpen: Boolean, text: String, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val (container, content) = if (isOpen) {
        if (dark) Color(0xFF1E4D2B) to Color(0xFFB8F0C4) else Color(0xFFD7F5DE) to Color(0xFF0D5C26)
    } else {
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Pill(
        icon = if (isOpen) AppIcons.Verified else AppIcons.Error,
        text = text,
        container = container,
        content = content,
        modifier = modifier,
    )
}

/** 「2.4 km · 開車約 6 分鐘」 pill with a walking / driving icon. */
@Composable
fun DistancePill(text: String, modifier: Modifier = Modifier) {
    Pill(
        icon = if ("行路" in text) AppIcons.Walk else AppIcons.Car,
        text = text,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** 「SkyTrain 約 25 分鐘，唔使轉車」 pill. */
@Composable
fun TransitPill(text: String, modifier: Modifier = Modifier) {
    Pill(
        icon = AppIcons.Train,
        text = text,
        container = MaterialTheme.colorScheme.secondaryContainer,
        content = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    )
}

/** 「行路約 8 分鐘，唔使搭車」 pill (walking beats the train). */
@Composable
fun WalkPill(text: String, modifier: Modifier = Modifier) {
    Pill(
        icon = AppIcons.DirectionsWalk,
        text = text,
        container = MaterialTheme.colorScheme.secondaryContainer,
        content = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    )
}

/** 「近 Metrotown 站 · 行 6 分鐘」 pill. */
@Composable
fun StationPill(text: String, modifier: Modifier = Modifier) {
    Pill(
        icon = AppIcons.DirectionsTransit,
        text = text,
        container = MaterialTheme.colorScheme.surfaceVariant,
        content = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Subtle 「要轉車」 / 「離站較遠」 badge for a transit constraint the place doesn't meet. */
@Composable
fun ConstraintNotePill(text: String, modifier: Modifier = Modifier) {
    Pill(
        icon = AppIcons.Info,
        text = text,
        container = MaterialTheme.colorScheme.tertiaryContainer,
        content = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier,
    )
}

@Composable
private fun Pill(icon: ImageVector, text: String, container: Color, content: Color, modifier: Modifier) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(50), modifier = modifier) {
        IconText(
            icon = icon,
            text = text,
            style = MaterialTheme.typography.labelMedium,
            iconSize = 14.dp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
