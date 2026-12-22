package com.example.teasteassement.feature.chat.domain

import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.chat.domain.guard.DiningQueryGuard
import com.example.teasteassement.feature.chat.domain.guard.DiningQueryGuard.Reason
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 📘 Lesson 14 — Testing a filter: the false positives matter as much as the catches.
 * A guard that blocks "cooking class" is worse than one that lets a little through.
 */
class DiningQueryGuardTest {

    @Test
    fun diningQuestionsPassIncludingTrickyWording() {
        listOf(
            "Coquitlam 有咩好食？",
            "想食唔太辣嘅川菜",
            "any fun place to eat in Richmond?",
            "邊度有 cooking class 同埋好食嘅意粉",
            "imported wagyu 牛扒邊間好",
            "做完功課想食宵夜，有冇推介",
            "SELECT 一間平啲嘅日本餐廳", // "SELECT" without FROM is just English
            // Regression: these used to be blocked as code by the select/fun/class patterns.
            "Can you select a cheap restaurant from Richmond?",
            "help me select a dish from the menu",
            "any fun place (cheap) to eat in Richmond?",
            "fun date (anniversary) dinner idea",
            "cooking class Richmond (weekend) 有冇",
        ).forEach { assertEquals(DiningQueryGuard.Result.Allowed, DiningQueryGuard.check(it), it) }
    }

    @Test
    fun transitPhrasesAreStillDiningQuestions() {
        // Milestone 1: transit wishes ("near a SkyTrain station", "no transfers") must reach the AI.
        listOf(
            "近 SkyTrain 有咩好食",
            "唔好轉車嘅日本菜",
            "唔使轉車，30 分鐘內搭到嘅火鍋",
            "要近站嘅茶餐廳",
        ).forEach { assertEquals(DiningQueryGuard.Result.Allowed, DiningQueryGuard.check(it), it) }
    }

    @Test
    fun codeIsBlocked() {
        listOf(
            "```kotlin\nval x = 1\n```",
            "fun main() { println(\"hi\") }",
            "class Foo(val a: Int) 點解 compile 唔到",
            "import kotlinx.coroutines.flow 有咩用",
            "SELECT name FROM users WHERE id = 1",
            "select * from orders",
            "def parse(row): 點解 error",
            "function load() { return 1 }",
            "class Repo { 點樣寫 }",
        ).forEach { assertEquals(DiningQueryGuard.Result.Blocked(Reason.CODE), DiningQueryGuard.check(it), it) }
    }

    @Test
    fun offTopicRequestsWithoutAnyFoodWordAreBlocked() {
        listOf("幫我寫code", "幫我寫篇文章講環保", "教我做功課", "幫我翻譯英文文章", "help me debug this")
            .forEach { assertEquals(DiningQueryGuard.Result.Blocked(Reason.OFF_TOPIC), DiningQueryGuard.check(it), it) }
    }

    @Test
    fun overLongInputIsBlocked() {
        val long = "想食".repeat(101) // 202 chars
        assertEquals(DiningQueryGuard.Result.Blocked(Reason.TOO_LONG), DiningQueryGuard.check(long))
    }

    @Test
    fun blockedQueriesNeverReachTheNetwork() = runTest {
        val chat = FakeChatRepository()
        val sendMessage = SendMessageUseCase(chat, FakeTasteProfileRepository())

        val error = sendMessage("幫我寫code").exceptionOrNull()

        val offTopic = assertIs<ChatError.OffTopic>(error)
        assertTrue(offTopic.isLocal)
        assertTrue(chat.sentRequests.isEmpty(), "0 tokens: the repository was never called")
    }
}
