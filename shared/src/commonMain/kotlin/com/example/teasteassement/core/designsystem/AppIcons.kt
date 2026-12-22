package com.example.teasteassement.core.designsystem

import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Icecream
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalDining
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TakeoutDining
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The app's single icon vocabulary (Material Icons, Rounded style; Outlined where noted).
 * UI never uses emojis as icons — pick from here so meaning and style stay consistent.
 */
object AppIcons {
    // Navigation & actions
    val ArrowBack: ImageVector get() = Icons.AutoMirrored.Rounded.ArrowBack
    val Send: ImageVector get() = Icons.AutoMirrored.Rounded.Send
    val Close: ImageVector get() = Icons.Rounded.Close
    val Delete: ImageVector get() = Icons.Rounded.Delete
    val ExpandMore: ImageVector get() = Icons.Rounded.ExpandMore
    val Check: ImageVector get() = Icons.Rounded.Check
    val Share: ImageVector get() = Icons.Rounded.Share
    val Import: ImageVector get() = Icons.Rounded.Download
    val Copy: ImageVector get() = Icons.Rounded.ContentCopy
    val Paste: ImageVector get() = Icons.Rounded.ContentPaste

    // People
    val Person: ImageVector get() = Icons.Rounded.Person
    val Group: ImageVector get() = Icons.Rounded.Group

    // Places, maps & travel
    val Place: ImageVector get() = Icons.Rounded.Place
    val Map: ImageVector get() = Icons.Rounded.Map
    val Directions: ImageVector get() = Icons.Rounded.Directions
    val Walk: ImageVector get() = Icons.AutoMirrored.Rounded.DirectionsWalk
    /** Alias of [Walk] used by transit walk pills. */
    val DirectionsWalk: ImageVector get() = Walk
    val Car: ImageVector get() = Icons.Rounded.DirectionsCar
    val Train: ImageVector get() = Icons.Rounded.Train
    val DirectionsTransit: ImageVector get() = Icons.Rounded.DirectionsTransit

    // Booking & contact
    val Event: ImageVector get() = Icons.Rounded.Event
    val CalendarAddOn: ImageVector get() = Icons.Rounded.CalendarMonth
    val Phone: ImageVector get() = Icons.Rounded.Phone
    val PhoneInTalk: ImageVector get() = Icons.Rounded.PhoneInTalk
    val AiAgent: ImageVector get() = Icons.Rounded.SmartToy
    val Note: ImageVector get() = Icons.Outlined.StickyNote2

    // Camera & media
    val Camera: ImageVector get() = Icons.Rounded.CameraAlt
    val PhotoLibrary: ImageVector get() = Icons.Rounded.PhotoLibrary
    val Menu: ImageVector get() = Icons.Rounded.RestaurantMenu

    // Status & feedback
    val Verified: ImageVector get() = Icons.Rounded.CheckCircle
    val Warning: ImageVector get() = Icons.Rounded.Warning
    val Error: ImageVector get() = Icons.Rounded.ErrorOutline
    val Info: ImageVector get() = Icons.Rounded.Info
    val Sparkle: ImageVector get() = Icons.Rounded.AutoAwesome
    val Tip: ImageVector get() = Icons.Outlined.Lightbulb
    val Reviews: ImageVector get() = Icons.Rounded.Forum
    val Demo: ImageVector get() = Icons.Rounded.Science
    val Star: ImageVector get() = Icons.Rounded.Star
    val StarOutline: ImageVector get() = Icons.Rounded.StarOutline

    // Taste attributes
    val Spice: ImageVector get() = Icons.Rounded.LocalFireDepartment
    val Budget: ImageVector get() = Icons.Rounded.AttachMoney
    val Favorite: ImageVector get() = Icons.Rounded.Favorite
    val Avoid: ImageVector get() = Icons.Rounded.Block
    val Bill: ImageVector get() = Icons.Rounded.Receipt
    val Dish: ImageVector get() = Icons.Rounded.LocalDining
    val Restaurant: ImageVector get() = Icons.Rounded.Restaurant

    // Cuisine placeholders (see cuisineIcon)
    internal val Sushi: ImageVector get() = Icons.Rounded.SetMeal
    internal val Noodles: ImageVector get() = Icons.Rounded.RamenDining
    internal val RiceBowl: ImageVector get() = Icons.Rounded.RiceBowl
    internal val DimSum: ImageVector get() = Icons.Rounded.TakeoutDining
    internal val Cafe: ImageVector get() = Icons.Rounded.LocalCafe
    internal val HotPot: ImageVector get() = Icons.Rounded.SoupKitchen
    internal val Pizza: ImageVector get() = Icons.Rounded.LocalPizza
    internal val Dessert: ImageVector get() = Icons.Rounded.Icecream
    internal val Bakery: ImageVector get() = Icons.Rounded.BakeryDining
    internal val Burger: ImageVector get() = Icons.Rounded.LunchDining
    internal val Vegetarian: ImageVector get() = Icons.Rounded.Spa
}
