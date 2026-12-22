package com.example.teasteassement.feature.chat.presentation

import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds
import com.example.teasteassement.fakes.FakeClock
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.fakes.FakeFriendProfileRepository
import com.example.teasteassement.fakes.FakeChatRepository
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.usecase.ClearChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 📘 LESSON 6 — Testing a ViewModel (state + effects)
 *
 * Three tricks you need:
 *
 * 1. `viewModelScope` runs on Dispatchers.Main, which doesn't exist in unit tests.
 *    → Replace it with a test dispatcher in @BeforeTest (`Dispatchers.setMain`) and
 *      restore it in @AfterTest (`Dispatchers.resetMain`).
 *
 * 2. Our uiState uses `stateIn(WhileSubscribed)`, so it only updates while someone is
 *    collecting it (like the real screen does).
 *    → Start a collector in `backgroundScope`; runTest cancels it automatically.
 *
 * 3. Coroutines launched by the ViewModel are queued, not run immediately.
 *    → Call `advanceUntilIdle()` to run everything that's pending before asserting.
 *
 * We drive the ViewModel exactly like the UI does: `onEvent(...)` in, `uiState`/`effects` out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val chatRepository = FakeChatRepository()
    private val profileRepository = FakeTasteProfileRepository()
    private val friendRepository = FakeFriendProfileRepository()
    private val clock = FakeClock()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = ChatViewModel(
        getChatHistory = GetChatHistoryUseCase(chatRepository),
        sendMessage = SendMessageUseCase(chatRepository, profileRepository),
        clearChatHistory = ClearChatHistoryUseCase(chatRepository),
        observeFriends = ObserveFriendProfilesUseCase(friendRepository),
        clock = clock,
        features = com.example.teasteassement.core.config.FeatureFlags(),
    )

    /** Creates the ViewModel and keeps its uiState "hot" like a visible screen would. */
    private fun TestScope.createObservedViewModel(): ChatViewModel {
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun beforeHistoryLoadsTheStateIsLoading() {
        // No collector yet → we only see stateIn's initialValue.
        assertTrue(createViewModel().uiState.value.isLoadingHistory)
    }

    @Test
    fun typingUpdatesInputAndEnablesSend() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("想食拉麵"))

        val state = viewModel.uiState.value
        assertEquals("想食拉麵", state.inputText)
        assertTrue(state.canSend)
        assertFalse(state.isLoadingHistory)
    }

    @Test
    fun sendShowsTypingIndicatorUntilTheReplyArrives() = runTest {
        val gate = CompletableDeferred<Unit>()
        chatRepository.sendGate = gate // the fake "AI" will wait until we release it
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("hi"))
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()

        // While waiting: typing indicator on, input cleared, can't send twice.
        assertEquals(SendStatus.Sending, viewModel.uiState.value.sendStatus)
        assertEquals("", viewModel.uiState.value.inputText)
        assertFalse(viewModel.uiState.value.canSend)

        gate.complete(Unit) // the "AI" replies
        advanceUntilIdle()

        assertEquals(SendStatus.Idle, viewModel.uiState.value.sendStatus)
        assertEquals(2, viewModel.uiState.value.messages.size) // user + assistant
        assertTrue(viewModel.uiState.value.messages.first().isFromUser)
    }

    @Test
    fun quickPromptChipSendsItsText() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("想食清淡少少、唔好太貴"))
        advanceUntilIdle()

        assertEquals("想食清淡少少、唔好太貴", chatRepository.sentRequests.single().first)
    }

    @Test
    fun busyServerShowsCantoneseErrorBanner() = runTest {
        chatRepository.nextFailure = ChatError.Network(Exception("503"), isServerBusy = true)
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("hi"))
        advanceUntilIdle()

        assertEquals("AI 伺服器暫時太繁忙，請過幾秒再試下！", viewModel.uiState.value.errorMessage)

        viewModel.onEvent(ChatUiEvent.ErrorDismissed)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    /** Regression-style: 「再試一次」 must re-ask the same text WITHOUT storing the user's bubble twice. */
    @Test
    fun retryReAsksTheFailedMessageWithoutDuplicatingIt() = runTest {
        chatRepository.nextFailure = ChatError.Network(Exception("503"), isServerBusy = true)
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("想食拉麵"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canRetry)

        viewModel.onEvent(ChatUiEvent.InputChanged("打緊下一句"))
        viewModel.onEvent(ChatUiEvent.RetryClicked)
        advanceUntilIdle()

        assertEquals(listOf("想食拉麵", "想食拉麵"), chatRepository.sentRequests.map { it.first })
        assertEquals(listOf(false, true), chatRepository.retryFlags)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("打緊下一句", viewModel.uiState.value.inputText, "retry must not wipe new typing")
    }

    /** 👥 飯局模式: picking a friend sends the merged group to the repository; clearing goes back to solo. */
    @Test
    fun groupModeSendsTheMergedTableAndCanBeCleared() = runTest {
        friendRepository.friends.value = listOf(
            FriendProfile(7, "Karen", ShareableTasteProfile("Karen", maxSpiceLevel = SpicyLevel.NONE), 0),
            FriendProfile(8, "阿明", ShareableTasteProfile("阿明"), 0),
        )
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.GroupFriendToggled(7))
        assertEquals("我 + 1位朋友", viewModel.uiState.value.groupLabel)
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("今晚食咩好？"))
        advanceUntilIdle()

        val group = chatRepository.groups.last()!!
        assertEquals(listOf("我", "Karen"), group.dinerNicknames)
        assertEquals(SpicyLevel.NONE, group.maxSpiceLevel)

        viewModel.onEvent(ChatUiEvent.GroupModeCleared)
        clock.advanceBy(3.seconds) // past the anti-spam cooldown
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("咁我自己食呢？"))
        advanceUntilIdle()

        assertNull(chatRepository.groups.last())
        assertFalse(viewModel.uiState.value.isGroupMode)
    }

    @Test
    fun aDeletedFriendDropsOutOfTheGroup() = runTest {
        friendRepository.friends.value = listOf(FriendProfile(7, "Karen", ShareableTasteProfile("Karen"), 0))
        val viewModel = createObservedViewModel()
        viewModel.onEvent(ChatUiEvent.GroupFriendToggled(7))

        friendRepository.deleteFriend(7)
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("hi"))
        advanceUntilIdle()

        assertNull(chatRepository.groups.last(), "a deleted friend must not be sent to the AI")
        assertTrue(viewModel.uiState.value.diningFriends.isEmpty())
    }

    @Test
    fun rapidRepeatSendsAreIgnoredUntilTheCooldownPasses() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("想食拉麵"))
        advanceUntilIdle()
        clock.advanceBy(1.seconds)
        viewModel.onEvent(ChatUiEvent.InputChanged("再問多次"))
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()

        assertEquals(1, chatRepository.sentRequests.size, "second tap within 3 s costs nothing")
        assertEquals("再問多次", viewModel.uiState.value.inputText, "the blocked text stays in the box")

        clock.advanceBy(2.seconds)
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()
        assertEquals(2, chatRepository.sentRequests.size)
    }

    @Test
    fun typingIsCappedAtTheLimit() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("a".repeat(250)))

        assertEquals(200, viewModel.uiState.value.inputText.length)
    }

    @Test
    fun offTopicShowsANoticeNotAnErrorAndSuggestionsSendADiningQuestion() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("幫我寫code"))
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()

        val notice = assertNotNull(viewModel.uiState.value.offTopicNotice)
        assertTrue(notice.isLocal)
        assertNull(viewModel.uiState.value.errorMessage, "no red error banner")
        assertTrue(chatRepository.sentRequests.isEmpty(), "blocked on device")
        assertEquals("幫我寫code", viewModel.uiState.value.inputText, "typed text comes back so it can be rephrased")

        // Regression: a local block used to start the 3 s cooldown, so tapping a suggestion
        // straight away only showed "慢慢嚟…". No clock advance here on purpose.
        viewModel.onEvent(ChatUiEvent.OffTopicSuggestionClicked(notice.suggestions.first()))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.offTopicNotice)
        assertEquals(listOf(notice.suggestions.first()), chatRepository.sentRequests.map { it.first })
    }

    @Test
    fun chipsAreNeverThrottledByTheCooldown() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("想食拉麵"))
        advanceUntilIdle()
        clock.advanceBy(1.seconds) // still inside the cooldown window
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("想食粥"))
        advanceUntilIdle()

        assertEquals(listOf("想食拉麵", "想食粥"), chatRepository.sentRequests.map { it.first })
    }

    @Test
    fun remoteOffTopicGivesTheTypedQuestionBack() = runTest {
        // Gemini decided the question was off-topic; the repository already removed it from the chat.
        chatRepository.nextFailure = ChatError.OffTopic("我淨係識搵餐廳，想食咩？", isLocal = false)
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("第二間有冇泊車位？"))
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()

        val notice = assertNotNull(viewModel.uiState.value.offTopicNotice)
        assertFalse(notice.isLocal)
        assertEquals("第二間有冇泊車位？", viewModel.uiState.value.inputText, "the user doesn't lose their question")
    }

    @Test
    fun missingApiKeyIsNotRetryable() = runTest {
        chatRepository.nextFailure = ChatError.MissingApiKey
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("hi"))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canRetry)
    }

    @Test
    fun missingApiKeyGivesTheTypedTextBack() = runTest {
        chatRepository.nextFailure = ChatError.MissingApiKey
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.InputChanged("我打咗好長一段字"))
        viewModel.onEvent(ChatUiEvent.SendClicked)
        advanceUntilIdle()

        assertEquals("我打咗好長一段字", viewModel.uiState.value.inputText, "user shouldn't lose what they typed")
    }

    @Test
    fun tappingARestaurantEmitsANavigationEffect() = runTest {
        chatRepository.replyRestaurants = listOf(RestaurantCardInfo(name = "Demo Sushi", cuisine = "日本菜", district = "Coquitlam"))
        val viewModel = createObservedViewModel()
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("壽司"))
        advanceUntilIdle()
        val card = viewModel.uiState.value.messages.last().restaurants.single()

        viewModel.onEvent(ChatUiEvent.RestaurantClicked(card))
        advanceUntilIdle()

        // 📘 One-off effects go through a Channel; `first()` receives the next one.
        val effect = assertIs<ChatUiEffect.NavigateToRestaurant>(viewModel.effects.first())
        assertEquals(card.messageId, effect.messageId)
        assertEquals(0, effect.index)
    }

    @Test
    fun bookChipOpensTheOpenTableSearchWhenThereIsNoWebsite() = runTest {
        chatRepository.replyRestaurants = listOf(RestaurantCardInfo(name = "Demo Sushi", cuisine = "日本菜", district = "Coquitlam"))
        val viewModel = createObservedViewModel()
        viewModel.onEvent(ChatUiEvent.QuickPromptClicked("壽司"))
        advanceUntilIdle()
        val card = viewModel.uiState.value.messages.last().restaurants.single()

        viewModel.onEvent(ChatUiEvent.BookTableClicked(card))
        advanceUntilIdle()

        val effect = assertIs<ChatUiEffect.OpenUrl>(viewModel.effects.first())
        assertEquals("https://www.opentable.ca/s?term=Demo%20Sushi%20Coquitlam", effect.url)
    }

    @Test
    fun clearChatAsksForConfirmationFirst() = runTest {
        val viewModel = createObservedViewModel()

        viewModel.onEvent(ChatUiEvent.ClearChatClicked)
        assertTrue(viewModel.uiState.value.showClearConfirmation)
        assertEquals(0, chatRepository.clearCalls, "nothing deleted until confirmed")

        viewModel.onEvent(ChatUiEvent.ClearChatConfirmed)
        advanceUntilIdle()

        assertEquals(1, chatRepository.clearCalls)
        assertFalse(viewModel.uiState.value.showClearConfirmation)
        assertIs<ChatUiEffect.ShowSnackbar>(viewModel.effects.first())
    }
}
