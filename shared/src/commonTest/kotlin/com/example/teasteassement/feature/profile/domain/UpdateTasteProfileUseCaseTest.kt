package com.example.teasteassement.feature.profile.domain

import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 📘 LESSON 2 — Testing a use case with a fake + runTest
 *
 * `invoke` is a `suspend` function, so the test body must run in a coroutine.
 * `runTest { }` (kotlinx-coroutines-test) gives you one, and fast-forwards any
 * `delay()` using virtual time so tests stay instant.
 *
 * We test BEHAVIOUR the user cares about (tags get cleaned up), not internals.
 */
class UpdateTasteProfileUseCaseTest {

    private val repository = FakeTasteProfileRepository()
    private val updateTasteProfile = UpdateTasteProfileUseCase(repository)

    @Test
    fun savesTheTransformedProfile() = runTest {
        updateTasteProfile { it.copy(spicyLevel = SpicyLevel.HOT) }

        assertEquals(SpicyLevel.HOT, repository.profile.value.spicyLevel)
    }

    @Test
    fun trimsBlankAndDuplicateTags() = runTest {
        updateTasteProfile {
            it.copy(dynamicTags = listOf("  唔鍾意排隊 ", "", "唔鍾意排隊", "鍾意坐得舒服"))
        }

        assertEquals(listOf("唔鍾意排隊", "鍾意坐得舒服"), repository.profile.value.dynamicTags)
    }

    @Test
    fun keepsOnlyTheNewest50Tags() = runTest {
        val sixtyTags = (1..60).map { "tag$it" }

        updateTasteProfile { it.copy(dynamicTags = sixtyTags) }

        val saved = repository.profile.value.dynamicTags
        assertEquals(50, saved.size)
        assertEquals("tag11", saved.first()) // the 10 oldest were dropped
        assertEquals("tag60", saved.last())
    }

    @Test
    fun cleansCuisinesToo() = runTest {
        updateTasteProfile { it.copy(preferredCuisines = listOf("日本菜", " 日本菜", "  ")) }

        assertEquals(listOf("日本菜"), repository.profile.value.preferredCuisines)
    }
}
