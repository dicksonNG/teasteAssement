package com.example.teasteassement

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.feature.chat.presentation.ChatRoute
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailRoute
import com.example.teasteassement.feature.profile.presentation.ProfileRoute

private sealed interface AppDestination {
    data object Chat : AppDestination
    data object Profile : AppDestination
    data class RestaurantDetail(val messageId: Long, val index: Int) : AppDestination
}

/** Survives configuration changes / process death as a compact string. */
private val DestinationSaver = Saver<AppDestination, String>(
    save = {
        when (it) {
            AppDestination.Chat -> "chat"
            AppDestination.Profile -> "profile"
            is AppDestination.RestaurantDetail -> "detail:${it.messageId}:${it.index}"
        }
    },
    restore = { saved ->
        when {
            saved == "profile" -> AppDestination.Profile
            saved.startsWith("detail:") -> saved.split(":").let { parts ->
                AppDestination.RestaurantDetail(parts[1].toLong(), parts[2].toInt())
            }
            else -> AppDestination.Chat
        }
    },
)

/** Root composable shared by Android (`MainActivity`) and iOS (`MainViewController`). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun App() {
    AppTheme {
        var destination by rememberSaveable(stateSaver = DestinationSaver) {
            mutableStateOf<AppDestination>(AppDestination.Chat)
        }

        // System back (Android / iOS swipe) returns to Chat from any other screen.
        BackHandler(enabled = destination != AppDestination.Chat) {
            destination = AppDestination.Chat
        }

        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                val forward = targetState != AppDestination.Chat
                (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            label = "navigation",
        ) { current ->
            when (current) {
                AppDestination.Chat -> ChatRoute(
                    onOpenProfile = { destination = AppDestination.Profile },
                    onOpenRestaurant = { messageId, index ->
                        destination = AppDestination.RestaurantDetail(messageId, index)
                    },
                )
                AppDestination.Profile -> ProfileRoute(onBack = { destination = AppDestination.Chat })
                is AppDestination.RestaurantDetail -> RestaurantDetailRoute(
                    messageId = current.messageId,
                    index = current.index,
                    onBack = { destination = AppDestination.Chat },
                )
            }
        }
    }
}
