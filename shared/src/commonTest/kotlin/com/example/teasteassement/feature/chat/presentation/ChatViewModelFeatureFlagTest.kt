package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.core.config.FeatureFlags
import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeClock
import com.example.teasteassement.fakes.FakeFriendProfileRepository
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.chat.domain.usecase.ClearChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Teaching note: the chat top-bar 「我嘅訂位」 icon is driven by `showBookingHistory`, which comes straight
 * from the feature flag. Same ViewModel setup as ChatViewModelTest, only the flag differs.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelFeatureFlagTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.observedViewModel(flags: FeatureFlags): ChatViewModel {
        val chat = FakeChatRepository()
        val viewModel = ChatViewModel(
            getChatHistory = GetChatHistoryUseCase(chat),
            sendMessage = SendMessageUseCase(chat, FakeTasteProfileRepository()),
            clearChatHistory = ClearChatHistoryUseCase(chat),
            observeFriends = ObserveFriendProfilesUseCase(FakeFriendProfileRepository()),
            clock = FakeClock(),
            features = flags,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun voiceBookingOffHidesBookingHistory() = runTest {
        val viewModel = observedViewModel(FeatureFlags(voiceBooking = false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showBookingHistory)
    }

    @Test
    fun defaultFlagsHideBookingHistory() = runTest {
        val viewModel = observedViewModel(FeatureFlags())
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showBookingHistory)
    }

    @Test
    fun voiceBookingOnShowsBookingHistory() = runTest {
        val viewModel = observedViewModel(FeatureFlags(voiceBooking = true))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showBookingHistory)
    }
}
