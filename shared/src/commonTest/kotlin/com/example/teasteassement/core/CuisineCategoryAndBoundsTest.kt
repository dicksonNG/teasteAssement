package com.example.teasteassement.core

import com.example.teasteassement.core.designsystem.CuisineCategory
import com.example.teasteassement.core.designsystem.cuisineCategory
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 📘 LESSON 1b — Table-driven tests & boundary values
 *
 * When one function has many input → output cases, list them in a table and loop.
 * Use a message in the assertion so a failure tells you WHICH row broke.
 *
 * For range checks (like a bounding box), test just inside, exactly on, and just
 * outside the boundary — that's where off-by-one bugs hide.
 */
class CuisineCategoryAndBoundsTest {

    @Test
    fun cuisineLabelsMapToExpectedCategory() {
        val cases = mapOf(
            "壽司" to CuisineCategory.SUSHI,
            "日式拉麵" to CuisineCategory.NOODLES,
            "雲南米線" to CuisineCategory.NOODLES, // regression: used to fall back to the generic icon
            "日式丼飯" to CuisineCategory.JAPANESE, // regression: used to fall back to the generic icon
            "港式茶餐廳" to CuisineCategory.HK_CAFE,
            "Korean BBQ" to CuisineCategory.HOT_POT,
            "Something unknown" to CuisineCategory.GENERAL,
        )
        cases.forEach { (cuisine, expected) ->
            assertEquals(expected, cuisineCategory(cuisine), "cuisine = $cuisine")
        }
    }

    @Test
    fun pointsInsideMetroVancouverAreAccepted() {
        assertTrue(MetroVancouverBounds.contains(GeoPoint(49.2795, -122.7988))) // Coquitlam Centre
        assertTrue(MetroVancouverBounds.contains(GeoPoint(49.1838, -123.1338))) // Richmond
    }

    @Test
    fun boundaryValuesAreInclusive() {
        assertTrue(MetroVancouverBounds.contains(GeoPoint(MetroVancouverBounds.SOUTH, MetroVancouverBounds.WEST)))
        assertTrue(MetroVancouverBounds.contains(GeoPoint(MetroVancouverBounds.NORTH, MetroVancouverBounds.EAST)))
    }

    @Test
    fun pointsOutsideAreRejected() {
        assertFalse(MetroVancouverBounds.contains(GeoPoint(22.3193, 114.1694)), "Hong Kong")
        assertFalse(MetroVancouverBounds.contains(GeoPoint(MetroVancouverBounds.NORTH + 0.01, -123.0)), "just north")
        assertFalse(MetroVancouverBounds.contains(GeoPoint(49.25, MetroVancouverBounds.EAST + 0.01)), "just east")
    }
}
