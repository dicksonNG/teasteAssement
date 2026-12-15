package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.FakeBookingCalendar
import com.example.teasteassement.fakes.FakeVoiceBookingRepository
import com.example.teasteassement.feature.booking.domain.model.BookingCallState
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.usecase.AddBookingToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingCallUseCase
import com.example.teasteassement.feature.booking.domain.usecase.StartVoiceBookingUseCase
import com.example.teasteassement.feature.booking.presentation.VoiceBookingUiEvent
import com.example.teasteassement.feature.booking.presentation.VoiceBookingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 📘 LESSON 8d — A real call must never start without explicit confirmation. */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceBookingViewModelTest {

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val calendar = FakeBookingCalendar()

    private fun viewModel(repository: FakeVoiceBookingRepository) = VoiceBookingViewModel(
        StartVoiceBookingUseCase(repository),
        ObserveBookingCallUseCase(repository),
        AddBookingToCalendarUseCase(calendar),
    )

    private fun VoiceBookingViewModel.fillForm() {
        onEvent(VoiceBookingUiEvent.Open("Demo Sushi", "(604) 555-0123", "2929 Barnet Hwy"))
        onEvent(VoiceBookingUiEvent.CustomerNameChanged("陳生"))
        onEvent(VoiceBookingUiEvent.CallbackPhoneChanged("778-555-0199"))
    }

    @Test
    fun openingPrefillsTheRestaurantPhone() {
        val vm = viewModel(FakeVoiceBookingRepository())
        vm.onEvent(VoiceBookingUiEvent.Open("Demo Sushi", "(604) 555-0123", null))

        assertTrue(vm.uiState.value.isSheetOpen)
        assertEquals("(604) 555-0123", vm.uiState.value.targetPhone)
    }

    @Test
    fun featureIsHiddenWithoutVapiKeys() {
        assertEquals(false, viewModel(FakeVoiceBookingRepository(isLiveCallingConfigured = false)).uiState.value.isAvailable)
    }

    @Test
    fun confirmedCallRunsUntilTheResult() = runTest {
        val repository = FakeVoiceBookingRepository()
        val vm = viewModel(repository)
        vm.fillForm()

        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        vm.onEvent(VoiceBookingUiEvent.LiveCallConfirmed)
        advanceUntilIdle()

        assertEquals(1, repository.startedRequests.size)
        assertIs<BookingCallState.Completed>(vm.uiState.value.callState)
    }

    @Test
    fun liveModeAsksForConfirmationBeforeDialling() = runTest {
        val repository = FakeVoiceBookingRepository(isLiveCallingConfigured = true)
        val vm = viewModel(repository)
        vm.fillForm()

        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.showLiveCallConfirmation)
        assertTrue(repository.startedRequests.isEmpty(), "nothing dialled yet")

        vm.onEvent(VoiceBookingUiEvent.LiveCallCancelled)
        assertTrue(repository.startedRequests.isEmpty(), "cancel means no call")

        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        vm.onEvent(VoiceBookingUiEvent.LiveCallConfirmed)
        advanceUntilIdle()
        assertEquals(1, repository.startedRequests.size)
    }

    @Test
    fun invalidFormShowsAnInlineErrorInsteadOfTheConfirmDialog() = runTest {
        val repository = FakeVoiceBookingRepository()
        val vm = viewModel(repository)
        vm.fillForm()
        vm.onEvent(VoiceBookingUiEvent.CallbackPhoneChanged("123"))

        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        advanceUntilIdle()

        assertEquals(BookingCallState.Idle, vm.uiState.value.callState)
        assertEquals(false, vm.uiState.value.showLiveCallConfirmation)
        assertTrue(vm.uiState.value.formError!!.contains("聯絡電話"))
        assertTrue(repository.startedRequests.isEmpty())
    }

    @Test
    fun addToCalendarSendsTheBookingAndShowsCantoneseFeedback() = runTest {
        val vm = viewModel(FakeVoiceBookingRepository())
        vm.fillForm()
        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        vm.onEvent(VoiceBookingUiEvent.LiveCallConfirmed)
        advanceUntilIdle()

        vm.onEvent(VoiceBookingUiEvent.AddToCalendarClicked)
        advanceUntilIdle()

        val event = calendar.added.single()
        assertEquals("Demo Sushi", event.restaurantName)
        assertEquals("2929 Barnet Hwy", event.address)
        assertEquals("今晚 7:00", event.dateTimeText)
        assertEquals("📅 已經開咗日曆，記得確認儲存！", vm.uiState.value.calendarMessage)
    }

    @Test
    fun calendarFailureShowsItsMessage() = runTest {
        calendar.result = Result.failure(CalendarError("未有日曆權限"))
        val vm = viewModel(FakeVoiceBookingRepository())
        vm.fillForm()
        vm.onEvent(VoiceBookingUiEvent.StartClicked)
        vm.onEvent(VoiceBookingUiEvent.LiveCallConfirmed)
        advanceUntilIdle()

        vm.onEvent(VoiceBookingUiEvent.AddToCalendarClicked)
        advanceUntilIdle()

        assertEquals("未有日曆權限", vm.uiState.value.calendarMessage)
    }

    @Test
    fun partySizeIsClampedBetween1And10() {
        val vm = viewModel(FakeVoiceBookingRepository())
        vm.onEvent(VoiceBookingUiEvent.PartySizeChanged(99))
        assertEquals(10, vm.uiState.value.partySize)
        vm.onEvent(VoiceBookingUiEvent.PartySizeChanged(0))
        assertEquals(1, vm.uiState.value.partySize)
    }
}
