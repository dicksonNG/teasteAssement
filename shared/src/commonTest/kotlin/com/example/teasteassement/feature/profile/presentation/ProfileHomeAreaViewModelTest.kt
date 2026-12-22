package com.example.teasteassement.feature.profile.presentation

import com.example.teasteassement.core.deeplink.DeepLinkHandler
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.fakes.FakeFriendProfileRepository
import com.example.teasteassement.fakes.FakeLocationProvider
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.usecase.BuildMyTasteCardUseCase
import com.example.teasteassement.feature.profile.domain.usecase.DeleteFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ParseSharedTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.SaveFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
import com.example.teasteassement.feature.transit.data.StaticMetroAreaDirectory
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Teaching note: the home area is privacy-sensitive, so the profile only ever stores a coarse area ID.
 * These tests run the real ProfileViewModel against the real StaticMetroAreaDirectory and a fake location.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileHomeAreaViewModelTest {

    private val profiles = FakeTasteProfileRepository()
    private val areas = StaticMetroAreaDirectory()
    private val location = FakeLocationProvider()
    private val metrotownArea = "station_99941"

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.createViewModel(): ProfileViewModel {
        val friends = FakeFriendProfileRepository()
        val viewModel = ProfileViewModel(
            getTasteProfile = GetTasteProfileUseCase(profiles),
            updateTasteProfile = UpdateTasteProfileUseCase(profiles),
            observeFriends = ObserveFriendProfilesUseCase(friends),
            saveFriend = SaveFriendProfileUseCase(friends),
            deleteFriend = DeleteFriendProfileUseCase(friends),
            parseSharedProfile = ParseSharedTasteProfileUseCase(),
            buildMyTasteCard = BuildMyTasteCardUseCase(),
            deepLinkHandler = DeepLinkHandler(),
            areas = areas,
            locationProvider = location,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun selectingAnAreaSavesOnlyItsId() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(ProfileUiEvent.HomeAreaClicked)
        assertNotNull(viewModel.uiState.value.homeAreaPicker)

        viewModel.onEvent(ProfileUiEvent.HomeAreaSelected(metrotownArea))
        advanceUntilIdle()

        assertEquals(TasteProfile.Default.copy(homeAreaId = metrotownArea), profiles.profile.value)
        assertEquals("Metrotown 站", viewModel.uiState.value.homeAreaName)
        assertNull(viewModel.uiState.value.homeAreaPicker, "picker closes after choosing")
    }

    @Test
    fun anUnknownAreaIdIsIgnored() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.HomeAreaSelected("area_nowhere"))
        advanceUntilIdle()

        assertNull(profiles.profile.value.homeAreaId)
    }

    @Test
    fun useCurrentLocationSavesTheNearestAreaIdAndNoCoordinates() = runTest {
        location.location = GeoPoint(49.2260, -123.0040) // a few metres from Metrotown station
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.HomeAreaFromLocationClicked)
        advanceUntilIdle()

        assertEquals(TasteProfile.Default.copy(homeAreaId = metrotownArea), profiles.profile.value)
        val effect = assertIs<ProfileUiEffect.ShowSnackbar>(viewModel.effects.first())
        assertEquals("已經設定為「Metrotown 站」", effect.message)
    }

    @Test
    fun noLocationLeavesTheProfileAloneAndTellsTheUser() = runTest {
        location.location = null
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.HomeAreaFromLocationClicked)
        advanceUntilIdle()

        assertNull(profiles.profile.value.homeAreaId)
        assertIs<ProfileUiEffect.ShowSnackbar>(viewModel.effects.first())
    }

    @Test
    fun clearingRemovesTheHomeArea() = runTest {
        profiles.profile.value = TasteProfile(homeAreaId = metrotownArea)
        val viewModel = createViewModel()

        viewModel.onEvent(ProfileUiEvent.HomeAreaCleared)
        advanceUntilIdle()

        assertNull(profiles.profile.value.homeAreaId)
        assertNull(viewModel.uiState.value.homeAreaName)
    }

    private fun ProfileViewModel.search(text: String): List<HomeAreaUi> {
        onEvent(ProfileUiEvent.HomeAreaClicked)
        onEvent(ProfileUiEvent.HomeAreaQueryChanged(text))
        return assertNotNull(uiState.value.homeAreaPicker).areas
    }

    @Test
    fun searchingByCityReturnsThatCitysAreas() = runTest {
        val results = createViewModel().search("Burnaby")

        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.city == "Burnaby" || it.name.contains("Burnaby", ignoreCase = true) }, "$results")
        assertTrue(results.any { it.id == metrotownArea }, "Metrotown is in Burnaby")
        assertTrue(results.none { it.name.startsWith("Waterfront") }, "Waterfront is in Vancouver")
    }

    @Test
    fun searchIsCaseInsensitiveAndTrimsSpaces() = runTest {
        val viewModel = createViewModel()
        val expected = viewModel.search("Burnaby")

        assertEquals(expected, viewModel.search("burnaby"))
        assertEquals(expected, viewModel.search("BURNABY"))
        assertEquals(expected, viewModel.search("  Burnaby "))
    }

    @Test
    fun searchStillMatchesTheStationName() = runTest {
        val results = createViewModel().search("metrotown")

        assertTrue(results.any { it.id == metrotownArea })
    }

    @Test
    fun blankSearchListsEveryArea() = runTest {
        assertEquals(areas.all.size, createViewModel().search("").size)
    }
}
