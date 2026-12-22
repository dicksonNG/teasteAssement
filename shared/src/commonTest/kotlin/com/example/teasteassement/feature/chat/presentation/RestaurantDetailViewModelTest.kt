package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.usecase.GetTransitToRestaurantUseCase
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
import kotlinx.coroutines.test.TestScope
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
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailUiEvent
import com.example.teasteassement.feature.chat.presentation.detail.TransitDetailUi
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Teaching note: the detail ViewModel asks for the Places lookup exactly once when it is created
 * (it survives rotation, so no repeat), and a failed lookup is silent: the card stays usable.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RestaurantDetailViewModelTest {

    private val repository = FakeChatRepository()
    private val profiles = FakeTasteProfileRepository()
    private val home = MetroArea("area_home", "Metrotown 附近", "Burnaby", GeoPoint(49.2258, -123.0039))
    private val gps = GeoPoint(49.2827, -123.1207)
    private val location = FakeLocationProvider(gps)
    private val planner = FakeTransitPlanner()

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
        getTransitToRestaurant = GetTransitToRestaurantUseCase(
            TransitOriginResolver(location, profiles, FakeMetroAreaDirectory(listOf(home))),
            planner,
        ),
        getTasteProfile = GetTasteProfileUseCase(profiles),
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

    // ---------- M1.1: origin chips ----------

    private fun seedLocatedCard(originLabel: String?) {
        val hint = originLabel?.let {
            TransitHint("SkyTrain 約 30 分鐘", null, 30, 0, emptyList(), EstimateSource.OFFLINE_SKYTRAIN, HintMode.RIDE, it)
        }
        repository.messages.value = listOf(
            ChatMessage(
                1, MessageAuthor.ASSISTANT, "hi",
                listOf(RestaurantCardInfo(name = "Ramen", cuisine = "拉麵", district = "Burnaby", latitude = 49.2262, longitude = -123.0036, transit = hint)),
                0L,
            ),
        )
    }

    private fun TestScope.openDetail(): RestaurantDetailViewModel {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun RestaurantDetailViewModel.content() = assertIs<RestaurantDetailUiState.Content>(uiState.value)

    @Test
    fun initialChipFollowsTheCardsOrigin() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = home.id)

        seedLocatedCard("目前位置")
        var vm = openDetail()
        assertEquals(OriginChoice.CURRENT_LOCATION, vm.content().originChoice, "GPS label")
        assertEquals(gps, planner.origins.last())

        seedLocatedCard("Metrotown 附近")
        vm = openDetail()
        assertEquals(OriginChoice.HOME_AREA, vm.content().originChoice, "area-name label")
        assertEquals(home.centroid, planner.origins.last(), "even though GPS is available")

        seedLocatedCard(null)
        vm = openDetail()
        assertEquals(OriginChoice.CURRENT_LOCATION, vm.content().originChoice, "old card = AUTO = GPS first")
        assertEquals(gps, planner.origins.last())
    }

    @Test
    fun oldCardWithoutGpsFallsBackToTheHomeArea() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = home.id)
        location.location = null
        seedLocatedCard(null)

        val vm = openDetail()

        assertEquals(OriginChoice.HOME_AREA, vm.content().originChoice)
        assertEquals("由屋企（Metrotown 附近）計", assertIs<TransitDetailUi.Ride>(vm.content().transit).originText)
    }

    @Test
    fun changingTheChipRecomputesFromTheNewOrigin() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = home.id)
        seedLocatedCard("目前位置")
        val vm = openDetail()
        val callsBefore = planner.calls

        vm.onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.HOME_AREA))

        assertEquals(callsBefore + 1, planner.calls)
        assertEquals(home.centroid, planner.origins.last())
        assertEquals(OriginChoice.HOME_AREA, vm.content().originChoice)
        assertEquals("由屋企（Metrotown 附近）計", vm.content().transit?.originText)
    }

    @Test
    fun homeChipIsDisabledWhenNoAreaIsSetAndTappingItDoesNothing() = runTest {
        seedLocatedCard("目前位置")
        val vm = openDetail()
        val callsBefore = planner.calls

        assertFalse(vm.content().isHomeAreaSet)
        vm.onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.HOME_AREA))

        assertEquals(callsBefore, planner.calls)
        assertEquals(OriginChoice.CURRENT_LOCATION, vm.content().originChoice)
    }

    @Test
    fun settingTheHomeAreaLaterEnablesTheChipAndRecomputes() = runTest {
        seedLocatedCard("Metrotown 附近") // card was made from the home area, but it is not set (any more)
        val vm = openDetail()
        assertFalse(vm.content().isHomeAreaSet)
        assertEquals(gps, planner.origins.last(), "no home area yet: falls back to GPS")

        profiles.profile.value = TasteProfile(homeAreaId = home.id)

        assertTrue(vm.content().isHomeAreaSet)
        assertEquals(home.centroid, planner.origins.last())
        assertEquals(OriginChoice.HOME_AREA, vm.content().originChoice)
    }

    @Test
    fun noOriginAtAllShowsUnavailableWithoutOriginText() = runTest {
        location.location = null
        seedLocatedCard(null)

        val vm = openDetail()

        val transit = assertIs<TransitDetailUi.Unavailable>(vm.content().transit)
        assertNull(transit.originText)
        assertEquals(0, planner.calls)
    }

    @Test
    fun chipChangesNeverRewriteTheSavedCard() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = home.id)
        seedLocatedCard("目前位置")
        val saved = repository.messages.value
        val vm = openDetail()

        vm.onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.HOME_AREA))
        vm.onEvent(RestaurantDetailUiEvent.TransitOriginSelected(OriginChoice.CURRENT_LOCATION))

        assertEquals(saved, repository.messages.value, "saved cards are snapshots")
    }
}
