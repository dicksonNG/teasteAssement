package com.example.teasteassement.feature.chat.domain

import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 📘 LESSON 2b — Verifying interactions with a "spy"
 *
 * Sometimes the important behaviour is "did we call the dependency correctly?".
 * Our fake records every call in `sentRequests`, so the test can assert on it.
 * Also check the NEGATIVE path: invalid input must NOT reach the repository.
 */
class SendMessageUseCaseTest {

    private val chatRepository = FakeChatRepository()
    private val profileRepository = FakeTasteProfileRepository(
        TasteProfile(budgetLevel = BudgetLevel.BUDGET, preferredCuisines = listOf("港式")),
    )
    private val sendMessage = SendMessageUseCase(chatRepository, profileRepository)

    @Test
    fun blankMessageFailsWithoutCallingRepository() = runTest {
        val result = sendMessage("   ")

        assertEquals(ChatError.EmptyMessage, result.exceptionOrNull())
        assertTrue(chatRepository.sentRequests.isEmpty(), "repository must not be called")
    }

    @Test
    fun messageIsTrimmedAndSentWithCurrentProfile() = runTest {
        val result = sendMessage("  想食粥  ")

        assertTrue(result.isSuccess)
        val (text, profile) = chatRepository.sentRequests.single()
        assertEquals("想食粥", text)
        assertEquals(BudgetLevel.BUDGET, profile.budgetLevel)
        assertEquals(listOf("港式"), profile.preferredCuisines)
    }

    @Test
    fun repositoryFailureIsPassedThrough() = runTest {
        val busy = ChatError.Network(Exception("503"), isServerBusy = true)
        chatRepository.nextFailure = busy

        val result = sendMessage("hello")

        assertEquals(busy, result.exceptionOrNull())
    }
}
