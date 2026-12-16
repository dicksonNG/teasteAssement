package com.example.teasteassement.feature.chat.presentation.components

import androidx.compose.material3.Icon
import com.example.teasteassement.core.designsystem.AppIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.teasteassement.feature.chat.presentation.ChatMessageUi
import com.example.teasteassement.feature.chat.presentation.RestaurantCardUi

private val BubbleMaxWidth = 320.dp

@Composable
fun UserBubble(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/** Assistant reply with optional restaurant cards. */
@Composable
fun AiBubble(
    message: ChatMessageUi,
    expandedCardKeys: Set<String>,
    onToggleCard: (String) -> Unit,
    onOpenMap: (RestaurantCardUi) -> Unit,
    onOpenDetail: (RestaurantCardUi) -> Unit,
    onBook: (RestaurantCardUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    AiBubbleShell(modifier) {
        if (message.text.isNotBlank()) {
            AiTextSurface { Text(message.text, style = MaterialTheme.typography.bodyLarge) }
        }
        message.restaurants.forEach { card ->
            RestaurantCard(
                card = card,
                expanded = card.key in expandedCardKeys,
                onToggle = { onToggleCard(card.key) },
                onOpenDetail = { onOpenDetail(card) },
                onOpenMap = { onOpenMap(card) },
                onBook = { onBook(card) },
            )
        }
    }
}

/** Inline loading state shown while waiting for the AI reply. */
@Composable
fun AiTypingBubble(modifier: Modifier = Modifier) {
    AiBubbleShell(modifier) {
        AiTextSurface { TypingIndicator(Modifier.padding(vertical = 6.dp)) }
    }
}

@Composable
private fun AiBubbleShell(modifier: Modifier, content: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    AppIcons.Restaurant,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun AiTextSurface(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) { content() }
    }
}
