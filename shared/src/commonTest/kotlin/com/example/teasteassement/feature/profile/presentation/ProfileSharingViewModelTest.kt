package com.example.teasteassement.feature.profile.presentation

import com.example.teasteassement.core.deeplink.DeepLinkHandler
import com.example.teasteassement.fakes.FakeFriendProfileRepository
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec
import com.example.teasteassement.feature.profile.domain.usecase.BuildMyTasteCardUseCase
import com.example.teasteassement.feature.profile.domain.usecase.DeleteFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ParseSharedTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.SaveFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSharingViewModelTest {

    private val profileRepository = FakeTasteProfileRepository()
    private val friendRepository = FakeFriendProfileRepository()
    private val deepLinks = DeepLinkHandler()

    private val karenLink = TasteProfileShareCodec.toLink(
        ShareableTasteProfile(nickname = "Karen", favoriteCuisines = listOf("粵菜"), maxSpiceLevel = SpicyLevel.NONE),
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.createViewModel(): ProfileViewModel {
        val viewModel = ProfileViewModel(
            getTasteProfile = GetTasteProfileUseCase(profileRepository),
            updateTasteProfile = UpdateTasteProfileUseCase(profileRepository),
            observeFriends = ObserveFriendProfilesUseCase(friendRepository),
            saveFriend = SaveFriendProfileUseCase(friendRepository),
            deleteFriend = DeleteFriendProfileUseCase(friendRepository),
            parseSharedProfile = ParseSharedTasteProfileUseCase(),
            buildMyTasteCard = BuildMyTasteCardUseCase(),
            deepLinkHandler = deepLinks,
            areas = NoAreas,
            locationProvider = NoLocation,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun pastingAShareMessagePreviewsThenSavesTheFriend() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.ImportClicked)
        viewModel.onEvent(ProfileUiEvent.ImportPasted("睇下我口味 👉 $karenLink"))
        val dialog = assertNotNull(viewModel.uiState.value.importDialog)
        assertEquals("Karen", dialog.preview?.nickname)
        assertTrue(dialog.canSave)

        viewModel.onEvent(ProfileUiEvent.ImportConfirmed)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.importDialog)
        assertEquals(listOf("Karen"), viewModel.uiState.value.friends.map { it.nickname })
    }

    @Test
    fun invalidTextShowsAnErrorAndCannotBeSaved() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.ImportInputChanged("hello"))

        val dialog = assertNotNull(viewModel.uiState.value.importDialog)
        assertTrue(dialog.isInvalid)
        assertFalse(dialog.canSave)
    }

    @Test
    fun aTappedLinkOpensTheImportDialogAndIsConsumed() = runTest {
        deepLinks.handle(karenLink)
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals("Karen", viewModel.uiState.value.importDialog?.preview?.nickname)
        assertNull(deepLinks.pendingProfileLink.value, "handled once, not again on the next screen visit")
    }

    @Test
    fun sharingNeedsANicknameThenSendsTheLink() = runTest {
        val viewModel = createViewModel()
        val effects = mutableListOf<ProfileUiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

        viewModel.onEvent(ProfileUiEvent.ShareCardClicked)
        advanceUntilIdle()
        assertIs<ProfileUiEffect.ShowSnackbar>(effects.last())

        viewModel.onEvent(ProfileUiEvent.NicknameChanged("阿明"))
        viewModel.onEvent(ProfileUiEvent.ShareCardClicked)
        advanceUntilIdle()

        val share = assertIs<ProfileUiEffect.ShareText>(effects.last())
        assertEquals("阿明", TasteProfileShareCodec.extract(share.text)?.nickname)
        assertEquals("阿明", profileRepository.observeTasteProfile().first().nickname, "nickname is saved")
    }

    @Test
    fun deletingAFriendAsksFirst() = runTest {
        friendRepository.saveFriend(ShareableTasteProfile("Karen"))
        val viewModel = createViewModel()
        val karen = viewModel.uiState.value.friends.single()

        viewModel.onEvent(ProfileUiEvent.DeleteFriendClicked(karen))
        assertEquals(1, friendRepository.friends.value.size, "nothing deleted before confirming")

        viewModel.onEvent(ProfileUiEvent.DeleteFriendConfirmed)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.friends.isEmpty())
    }
}

/** Sharing tests don't touch the home area: these stand-ins just satisfy the constructor. */
private object NoAreas : com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory {
    private val area = com.example.teasteassement.feature.transit.domain.model.MetroArea(
        "test", "Test", "Test City", com.example.teasteassement.core.location.GeoPoint(49.0, -123.0),
    )
    override val all = listOf(area)
    override fun byId(id: String) = all.firstOrNull { it.id == id }
    override fun nearest(point: com.example.teasteassement.core.location.GeoPoint) = area
}

private object NoLocation : com.example.teasteassement.feature.chat.domain.repository.LocationProvider {
    override suspend fun getCurrentLocation(): com.example.teasteassement.core.location.GeoPoint? = null
}
