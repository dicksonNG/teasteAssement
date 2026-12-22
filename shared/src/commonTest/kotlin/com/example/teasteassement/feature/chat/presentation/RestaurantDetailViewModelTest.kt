package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.usecase.EnrichRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailUiState
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/**
 * Teaching note: the detail ViewModel asks for the Places lookup exactly once when it is created
 * (it survives rotation, so no repeat), and a failed lookup is silent: the card stays usable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RestaurantDetailViewModelTest {

    private val repository = FakeChatRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun seedCard() {
        repository.messages.value = listOf(
            ChatMessage(1, MessageAuthor.ASSISTANT, "hi", listOf(RestaurantCardInfo(name = "Ramen", cuisine = "拉麵", district = "Burnaby")), 0L),
        )
    }

    private fun viewModel() = RestaurantDetailViewModel(
        messageId = 1,
        index = 0,
        getRestaurantDetail = GetRestaurantDetailUseCase(repository),
        enrichRestaurantDetail = EnrichRestaurantDetailUseCase(repository),
    )

    @Test
    fun placesLookupRunsOnceEvenWhenTheCardUpdates() = runTest {
        seedCard()
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        // The enriched card flowing back in must not trigger another lookup.
        repository.messages.value = repository.messages.value.map { m ->
            m.copy(restaurants = m.restaurants.map { it.copy(isPlaceDetailLoaded = true) })
        }

        assertEquals(listOf(1L to 0), repository.enrichDetailCalls)
    }

    @Test
    fun failedLookupStopsLoadingWithoutAnError() = runTest {
        seedCard()
        repository.enrichDetailResult = Result.failure(ChatError.Network(RuntimeException("offline")))
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val content = assertIs<RestaurantDetailUiState.Content>(vm.uiState.value)
        assertFalse(content.isPlaceLoading)
    }
}
