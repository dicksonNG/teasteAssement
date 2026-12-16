package com.example.teasteassement.core.designsystem

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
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
    iconSize: Dp = 32.dp,
) {
    if (url == null) {
        CuisinePlaceholder(cuisine, modifier, iconSize)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { CuisinePlaceholder(cuisine, Modifier.fillMaxSize(), iconSize) },
        error = { CuisinePlaceholder(cuisine, Modifier.fillMaxSize(), iconSize) },
    )
}

@Composable
fun CuisinePlaceholder(cuisine: String, modifier: Modifier = Modifier, iconSize: Dp = 32.dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(colors.tertiaryContainer, colors.primaryContainer)),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = cuisineCategory(cuisine).icon,
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Broad cuisine family, used to pick a placeholder icon when there's no photo. */
enum class CuisineCategory { SUSHI, NOODLES, JAPANESE, DIM_SUM, HK_CAFE, HOT_POT, SPICY, TEA_CAFE, CURRY, ITALIAN, SEAFOOD, DESSERT, WESTERN, VEGETARIAN, GENERAL }

/** Maps a (Cantonese or English) cuisine label to its [CuisineCategory]. */
fun cuisineCategory(cuisine: String): CuisineCategory {
    val c = cuisine.lowercase()
    return when {
        listOf("壽司", "刺身", "sushi").any(c::contains) -> CuisineCategory.SUSHI
        listOf("拉麵", "ramen", "麵", "米線", "粉", "noodle", "越南", "pho").any(c::contains) -> CuisineCategory.NOODLES
        listOf("日本", "丼", "japan", "izakaya", "donburi").any(c::contains) -> CuisineCategory.JAPANESE
        listOf("點心", "粵", "dim sum", "cantonese").any(c::contains) -> CuisineCategory.DIM_SUM
        listOf("港式", "茶餐廳", "hong kong").any(c::contains) -> CuisineCategory.HK_CAFE
        listOf("火鍋", "hot pot", "hotpot", "韓", "korean").any(c::contains) -> CuisineCategory.HOT_POT
        listOf("川", "湘", "sichuan", "spicy").any(c::contains) -> CuisineCategory.SPICY
        listOf("台", "taiwan", "bubble").any(c::contains) -> CuisineCategory.TEA_CAFE
        listOf("泰", "thai", "印度", "india", "咖喱", "curry").any(c::contains) -> CuisineCategory.CURRY
        listOf("意大利", "italian", "pizza", "pasta").any(c::contains) -> CuisineCategory.ITALIAN
        listOf("海鮮", "seafood", "fish").any(c::contains) -> CuisineCategory.SEAFOOD
        listOf("甜品", "dessert", "cafe", "café", "咖啡").any(c::contains) -> CuisineCategory.DESSERT
        listOf("brunch", "西", "western", "burger", "steak").any(c::contains) -> CuisineCategory.WESTERN
        listOf("素", "vegan", "vegetarian").any(c::contains) -> CuisineCategory.VEGETARIAN
        else -> CuisineCategory.GENERAL
    }
}

val CuisineCategory.icon: ImageVector
    get() = when (this) {
        CuisineCategory.SUSHI, CuisineCategory.SEAFOOD -> AppIcons.Sushi
        CuisineCategory.NOODLES -> AppIcons.Noodles
        CuisineCategory.JAPANESE, CuisineCategory.CURRY -> AppIcons.RiceBowl
        CuisineCategory.DIM_SUM -> AppIcons.DimSum
        CuisineCategory.HK_CAFE, CuisineCategory.TEA_CAFE -> AppIcons.Cafe
        CuisineCategory.HOT_POT, CuisineCategory.SPICY -> AppIcons.HotPot
        CuisineCategory.ITALIAN -> AppIcons.Pizza
        CuisineCategory.DESSERT -> AppIcons.Dessert
        CuisineCategory.WESTERN -> AppIcons.Burger
        CuisineCategory.VEGETARIAN -> AppIcons.Vegetarian
        CuisineCategory.GENERAL -> AppIcons.Restaurant
    }
