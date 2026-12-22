package com.example.teasteassement.navigation

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject
import com.example.teasteassement.core.deeplink.DeepLinkHandler
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.teasteassement.feature.booking.presentation.history.BookingHistoryRoute
import com.example.teasteassement.feature.chat.presentation.ChatRoute
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailRoute
import com.example.teasteassement.feature.profile.presentation.ProfileRoute

/**
 * The app's navigation graph (shared by Android and iOS).
 *
 * - Each `composable<T>` entry gets its own ViewModelStore, so `koinViewModel()` inside
 *   a screen is scoped to that back-stack entry and cleared when it is popped.
 * - System back (Android button / predictive back, iOS edge swipe) pops the back stack.
 * - The back stack survives rotation and process death automatically.
 * - Screens only receive lambdas (state hoisting), so they stay unaware of navigation.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    deepLinkHandler: DeepLinkHandler = koinInject(),
) {
    // A tapped vancitydine://profile link → open the profile screen; its ViewModel then
    // consumes the link and shows the import confirmation dialog.
    val pendingProfileLink by deepLinkHandler.pendingProfileLink.collectAsState()
    LaunchedEffect(pendingProfileLink) {
        if (pendingProfileLink != null && navController.currentDestination?.hasRoute<ProfileDestination>() != true) {
            navController.navigate(ProfileDestination) { launchSingleTop = true }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ChatDestination,
        modifier = modifier,
        enterTransition = { slideIntoContainer(SlideDirection.Start) + fadeIn() },
        exitTransition = { slideOutOfContainer(SlideDirection.Start, targetOffset = { it / 3 }) + fadeOut() },
        popEnterTransition = { slideIntoContainer(SlideDirection.End, initialOffset = { it / 3 }) + fadeIn() },
        popExitTransition = { slideOutOfContainer(SlideDirection.End) + fadeOut() },
    ) {
        composable<ChatDestination> {
            ChatRoute(
                // dropUnlessResumed ignores taps while a transition is running,
                // so a double tap can't push the same screen twice.
                onOpenProfile = dropUnlessResumed { navController.navigate(ProfileDestination) },
                onOpenBookingHistory = dropUnlessResumed { navController.navigate(BookingHistoryDestination) },
                onOpenRestaurant = { messageId, index ->
                    navController.navigate(RestaurantDetailDestination(messageId, index)) {
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<BookingHistoryDestination> {
            BookingHistoryRoute(onBack = dropUnlessResumed { navController.popBackStack() })
        }

        composable<ProfileDestination> {
            ProfileRoute(onBack = dropUnlessResumed { navController.popBackStack() })
        }

        composable<RestaurantDetailDestination> { backStackEntry ->
            val destination = backStackEntry.toRoute<RestaurantDetailDestination>()
            RestaurantDetailRoute(
                messageId = destination.messageId,
                index = destination.index,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onOpenProfile = dropUnlessResumed { navController.navigate(ProfileDestination) },
            )
        }
    }
}
