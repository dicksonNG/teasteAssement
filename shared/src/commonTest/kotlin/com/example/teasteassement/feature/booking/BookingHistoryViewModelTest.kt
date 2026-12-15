package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.FakeBookingCalendar
import com.example.teasteassement.fakes.FakeVoiceBookingRepository
import com.example.teasteassement.fakes.TestTime
import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.usecase.AddBookingToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.DeleteBookingRecordUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingHistoryUseCase
import com.example.teasteassement.feature.booking.presentation.history.BookingHistoryUiEffect
import com.example.teasteassement.feature.booking.presentation.history.BookingHistoryUiEvent
import com.example.teasteassement.feature.booking.presentation.history.BookingHistoryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BookingHistoryViewModelTest {

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val repository = FakeVoiceBookingRepository()
    private val calendar = FakeBookingCalendar()

    private fun record(name: String, scheduled: Long?) = BookingRecord(
        restaurantName = name, address = null, phoneNumber = "+16045550123", partySize = 2,
        dateTimeText = "聽晚 7:30", scheduledEpochMillis = scheduled, customerName = "陳生",
        specialNotes = null, callSummary = "OK", transcript = "AI: Hi\n店員: OK", createdAtMillis = 0,
    )

    private fun TestScope.observedViewModel(): BookingHistoryViewModel {
        val vm = BookingHistoryViewModel(
            ObserveBookingHistoryUseCase(repository),
            DeleteBookingRecordUseCase(repository),
            AddBookingToCalendarUseCase(calendar),
            clock = TestTime.clock,
            timeZone = TestTime.vancouver,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun itemsShowAFriendlyDateAndPastBookingsAreMarked() = runTest {
        repository.saveBookingRecord(record("Future Sushi", TestTime.millis(2026, 12, 15, 19, 30)))
        repository.saveBookingRecord(record("Old Noodles", TestTime.millis(2026, 12, 1, 19, 0)))
        val vm = observedViewModel()

        val items = vm.uiState.value.items
        assertEquals("12月15日（二）19:30", items[0].whenLabel)
        assertEquals(false, items[0].isPast)
        assertEquals(true, items[1].isPast)
        assertEquals(listOf("AI: Hi", "店員: OK"), items[0].transcriptLines)
    }

    @Test
    fun deleteNeedsConfirmation() = runTest {
        repository.saveBookingRecord(record("Demo Sushi", null))
        val vm = observedViewModel()

        vm.onEvent(BookingHistoryUiEvent.DeleteClicked(1))
        assertEquals("Demo Sushi", vm.uiState.value.pendingDeleteName)
        assertEquals(1, repository.history.value.size, "not deleted yet")

        vm.onEvent(BookingHistoryUiEvent.DeleteConfirmed)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.items.isEmpty())
        assertNull(vm.uiState.value.pendingDeleteName)
        assertIs<BookingHistoryUiEffect.ShowMessage>(vm.effects.first())
    }

    @Test
    fun addToCalendarUsesTheSavedRecord() = runTest {
        repository.saveBookingRecord(record("Demo Sushi", TestTime.millis(2026, 12, 15, 19, 30)))
        val vm = observedViewModel()

        vm.onEvent(BookingHistoryUiEvent.AddToCalendarClicked(1))
        advanceUntilIdle()

        assertEquals("Demo Sushi", calendar.added.single().restaurantName)
        val message = assertIs<BookingHistoryUiEffect.ShowMessage>(vm.effects.first())
        assertTrue("日曆" in message.message)
    }
}
