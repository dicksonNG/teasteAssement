package com.example.teasteassement.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * An icon followed by text, the app's standard way to label something (instead of an emoji
 * prefix). The icon is sized to the text and tinted with [iconTint] (defaults to the text colour).
 */
@Composable
fun IconText(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyleOrBody(),
    color: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
    iconSize: Dp = 18.dp,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val textColor = if (color != Color.Unspecified) color else LocalContentColor.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // decorative: the text says what it is
            tint = if (iconTint != Color.Unspecified) iconTint else textColor,
            modifier = Modifier.size(iconSize),
        )
        Text(
            text = text,
            style = style,
            color = textColor,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Leading icon for a Button / chip label, sized and spaced per Material guidance. */
@Composable
fun ButtonIconLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        androidx.compose.foundation.layout.Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(text)
    }
}

@Composable
private fun LocalTextStyleOrBody(): TextStyle = MaterialTheme.typography.bodyMedium
