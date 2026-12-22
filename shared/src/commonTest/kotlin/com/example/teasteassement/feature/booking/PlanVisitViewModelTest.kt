package com.example.teasteassement.feature.booking

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeBookingCalendar
import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeMetroAreaDirectory
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.FakeTransitPlanner
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.fakes.TransitTestData
import com.example.teasteassement.feature.booking.domain.model.DepartureOrigin
import com.example.teasteassement.feature.booking.domain.usecase.AddVisitToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.PlanDepartureUseCase
import com.example.teasteassement.feature.booking.presentation.visit.DeparturePreview
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitUiEffect
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitUiEvent
import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitViewModel
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.transit.domain.model.MetroArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Teaching note: the sheet's live preview is debounced (300 ms), so these tests use VIRTUAL time: advanceTimeBy
 * moves the test clock instantly. The default visit is "now + 2 h rounded to the half hour" = Mon 14 Dec 12:00,
 * and the fake trip takes 30 min, so the expected departure is 12:00 - 30 - 10 = 11:20.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanVisitViewModelTest {

    private val home = MetroArea("area_home", "Metrotown 附近", GeoPoint(49.2258, -123.0039))
    private val restaurantCard = RestaurantCardInfo(
        name = "Demo Sushi", cuisine = "日本菜", district = "Vancouver",
        address = "1 Main St", latitude = 49.2857, longitude = -123.1118,
    )

    private val chat = FakeChatRepository()
    private val profiles = FakeTasteProfileRepository(TasteProfile())
    private val planner = FakeTransitPlanner(TransitTestData.estimate(total = 30))
    private val location = FakeLocationProvider(GeoPoint(49.1679, -123.1364))
    private val calendar = FakeBookingCalendar()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(): PlanVisitViewModel {
        chat.messages.value = listOf(ChatMessage(1, MessageAuthor.ASSISTANT, "試下", listOf(restaurantCard), 0))
        return PlanVisitViewModel(
            messageId = 1,
            index = 0,
            getRestaurantDetail = GetRestaurantDetailUseCase(chat),
            getTasteProfile = GetTasteProfileUseCase(profiles),
            planDeparture = PlanDepartureUseCase(
                planner, location, profiles, FakeMetroAreaDirectory(listOf(home)), TestTime.clock, TestTime.vancouver,
            ),
            addVisitToCalendar = AddVisitToCalendarUseCase(calendar, TestTime.vancouver),
            clock = TestTime.clock,
            timeZone = TestTime.vancouver,
        )
    }

    @Test
    fun openingTheSheetShowsLoadingThenTheDebouncedPreview() = runTest {
        val vm = createViewModel()

        vm.onEvent(PlanVisitUiEvent.Open)
        assertEquals(DeparturePreview.Loading, vm.uiState.value.preview)
        advanceTimeBy(299)
        assertEquals(0, planner.calls, "still inside the debounce window")

        advanceTimeBy(2)
        runCurrent()

        assertEquals(DeparturePreview.Ready("11:20 出門搭 Expo Line（約 30 分鐘）"), vm.uiState.value.preview)
        assertEquals(1, planner.calls)
    }

    @Test
    fun changingTheTimeRecomputesOnceAfterTheDebounce() = runTest {
        val vm = createViewModel()
        vm.onEvent(PlanVisitUiEvent.Open)
        advanceTimeBy(400)

        vm.onEvent(PlanVisitUiEvent.TimeSelected(19, 0))
        advanceTimeBy(100)
        vm.onEvent(PlanVisitUiEvent.TimeSelected(20, 0)) // quick second change: restarts the debounce
        advanceTimeBy(400)

        assertEquals(2, planner.calls, "one for opening, one for the final time only")
        assertEquals(DeparturePreview.Ready("19:20 出門搭 Expo Line（約 30 分鐘）"), vm.uiState.value.preview)
    }

    @Test
    fun noPlanPossibleShowsUnavailable() = runTest {
        planner.result = null
        val vm = createViewModel()

        vm.onEvent(PlanVisitUiEvent.Open)
        advanceTimeBy(400)

        assertEquals(DeparturePreview.Unavailable, vm.uiState.value.preview)
    }

    @Test
    fun homeChipIsDisabledWithoutAHomeAreaAndSelectingItDoesNothing() = runTest {
        val vm = createViewModel()
        vm.onEvent(PlanVisitUiEvent.Open)

        assertFalse(vm.uiState.value.hasHomeArea)
        vm.onEvent(PlanVisitUiEvent.OriginSelected(DepartureOrigin.HOME_AREA))

        assertEquals(DepartureOrigin.CURRENT_LOCATION, vm.uiState.value.origin)
    }

    @Test
    fun homeAreaBecomesTheDefaultOriginOnceItIsSet() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = home.id)
        val vm = createViewModel()
        vm.onEvent(PlanVisitUiEvent.Open)

        assertTrue(vm.uiState.value.hasHomeArea)
        assertEquals(DepartureOrigin.HOME_AREA, vm.uiState.value.origin)

        vm.onEvent(PlanVisitUiEvent.OriginSelected(DepartureOrigin.CURRENT_LOCATION))
        assertEquals(DepartureOrigin.CURRENT_LOCATION, vm.uiState.value.origin)
    }

    @Test
    fun confirmingAddsTheEventAndSnackbarsTheRealLeaveTime() = runTest {
        val vm = createViewModel()
        vm.onEvent(PlanVisitUiEvent.Open)
        advanceTimeBy(400)

        vm.onEvent(PlanVisitUiEvent.ConfirmClicked)
        advanceUntilIdle()

        val effect = assertIs<PlanVisitUiEffect.ShowSnackbar>(vm.effects.first())
        assertEquals("已加入日曆，建議 11:20 出門", effect.message)
        val event = calendar.added.single()
        assertEquals("11:20 出門搭 Expo Line（約 30 分鐘）", event.description.lines().first())
        assertFalse(vm.uiState.value.isOpen)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun calendarFailureShowsAnInlineErrorAndKeepsTheSheetOpen() = runTest {
        calendar.result = Result.failure(IllegalStateException("denied"))
        val vm = createViewModel()
        vm.onEvent(PlanVisitUiEvent.Open)
        advanceTimeBy(400)

        vm.onEvent(PlanVisitUiEvent.ConfirmClicked)
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.errorMessage)
        assertTrue(vm.uiState.value.isOpen, "user can retry")
        assertFalse(vm.uiState.value.isSaving)
    }
}
