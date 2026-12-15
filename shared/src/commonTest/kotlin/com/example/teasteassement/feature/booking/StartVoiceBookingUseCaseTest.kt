package com.example.teasteassement.feature.booking

import com.example.teasteassement.fakes.FakeVoiceBookingRepository
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.model.VoiceBookingError
import com.example.teasteassement.feature.booking.domain.usecase.StartVoiceBookingUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 LESSON 8a — Guard rails before a real-world side effect
 *
 * A phone call can't be undone, so validation must stop bad input BEFORE the repository
 * is touched. Each test checks both the error and that `startedRequests` stayed empty.
 */
class StartVoiceBookingUseCaseTest {

    private val valid = BookingRequest(
        restaurantName = " Demo Sushi ",
        targetPhoneNumber = "(604) 555-0123",
        partySize = 2,
        dateTimeText = "今晚 7:00",
        customerName = " 陳生 ",
        customerCallbackPhone = "778.555.0199",
        specialNotes = "  ",
    )

    @Test
    fun validRequestIsNormalisedToE164AndTrimmed() = runTest {
        val repository = FakeVoiceBookingRepository(isLiveCallingConfigured = true)

        val result = StartVoiceBookingUseCase(repository)(valid)

        assertTrue(result.isSuccess)
        val sent = repository.startedRequests.single()
        assertEquals("+16045550123", sent.targetPhoneNumber)
        assertEquals("+17785550199", sent.customerCallbackPhone)
        assertEquals("Demo Sushi", sent.restaurantName)
        assertEquals("陳生", sent.customerName)
        assertNull(sent.specialNotes, "blank notes become null")
    }

    @Test
    fun invalidInputsNeverReachTheRepository() = runTest {
        val repository = FakeVoiceBookingRepository(isLiveCallingConfigured = true)
        val useCase = StartVoiceBookingUseCase(repository)
        val badRequests = mapOf(
            "party of 0" to valid.copy(partySize = 0),
            "party of 11" to valid.copy(partySize = 11),
            "no time" to valid.copy(dateTimeText = " "),
            "no name" to valid.copy(customerName = ""),
            "bad callback" to valid.copy(customerCallbackPhone = "12345"),
            "non-NA callback" to valid.copy(customerCallbackPhone = "+852 9123 4567"),
            "bad restaurant phone" to valid.copy(targetPhoneNumber = "555-0123"),
            "missing restaurant phone" to valid.copy(targetPhoneNumber = ""),
        )

        badRequests.forEach { (case, request) ->
            assertIs<VoiceBookingError.InvalidInput>(useCase(request).exceptionOrNull(), case)
        }
        assertTrue(repository.startedRequests.isEmpty())
    }

    @Test
    fun featureIsUnavailableWithoutVapiKeys() {
        assertEquals(false, StartVoiceBookingUseCase(FakeVoiceBookingRepository(isLiveCallingConfigured = false)).isAvailable)
        assertEquals(true, StartVoiceBookingUseCase(FakeVoiceBookingRepository(isLiveCallingConfigured = true)).isAvailable)
    }
}
