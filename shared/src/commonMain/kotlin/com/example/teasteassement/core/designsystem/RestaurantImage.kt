package com.example.teasteassement.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage

/**
 * Restaurant photo loaded with Coil 3. Falls back to a curated cuisine placeholder when
 * there's no [url] (no Places key) or the image fails to load.
 */
@Composable
fun RestaurantImage(
    url: String?,
    cuisine: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    emojiSize: TextUnit = 28.sp,
) {
    if (url == null) {
        CuisinePlaceholder(cuisine, modifier, emojiSize)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { CuisinePlaceholder(cuisine, Modifier.fillMaxSize(), emojiSize) },
        error = { CuisinePlaceholder(cuisine, Modifier.fillMaxSize(), emojiSize) },
    )
}

@Composable
fun CuisinePlaceholder(cuisine: String, modifier: Modifier = Modifier, emojiSize: TextUnit = 28.sp) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(colors.tertiaryContainer, colors.primaryContainer)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Text(cuisineEmoji(cuisine), fontSize = emojiSize)
    }
}

/** Maps a (Cantonese or English) cuisine label to a representative emoji. */
fun cuisineEmoji(cuisine: String): String {
    val c = cuisine.lowercase()
    return when {
        listOf("壽司", "刺身", "sushi").any(c::contains) -> "🍣"
        listOf("拉麵", "ramen", "麵", "米線", "粉", "noodle", "越南", "pho").any(c::contains) -> "🍜"
        listOf("日本", "丼", "japan", "izakaya", "donburi").any(c::contains) -> "🍱"
        listOf("點心", "粵", "dim sum", "cantonese").any(c::contains) -> "🥟"
        listOf("港式", "茶餐廳", "hong kong").any(c::contains) -> "🍳"
        listOf("火鍋", "hot pot", "hotpot", "韓", "korean").any(c::contains) -> "🍲"
        listOf("川", "湘", "sichuan", "spicy").any(c::contains) -> "🌶️"
        listOf("台", "taiwan", "bubble").any(c::contains) -> "🧋"
        listOf("泰", "thai", "印度", "india", "咖喱", "curry").any(c::contains) -> "🍛"
        listOf("意大利", "italian", "pizza", "pasta").any(c::contains) -> "🍝"
        listOf("海鮮", "seafood", "fish").any(c::contains) -> "🦞"
        listOf("甜品", "dessert", "cafe", "café", "咖啡").any(c::contains) -> "🍰"
        listOf("brunch", "西", "western", "burger", "steak").any(c::contains) -> "🥩"
        listOf("素", "vegan", "vegetarian").any(c::contains) -> "🥗"
        else -> "🍽️"
    }
}
