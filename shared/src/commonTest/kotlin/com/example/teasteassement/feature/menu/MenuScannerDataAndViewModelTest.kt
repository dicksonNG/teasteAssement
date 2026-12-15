package com.example.teasteassement.feature.menu

import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.fakes.FakeTasteProfileRepository
import com.example.teasteassement.fakes.testMockEngine
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiConfig
import com.example.teasteassement.feature.menu.data.repository.GeminiMenuAnalysisRepository
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError
import com.example.teasteassement.feature.menu.domain.usecase.AnalyzeMenuImageUseCase
import com.example.teasteassement.feature.menu.presentation.MenuScanStatus
import com.example.teasteassement.feature.menu.presentation.MenuScannerUiEffect
import com.example.teasteassement.feature.menu.presentation.MenuScannerUiEvent
import com.example.teasteassement.feature.menu.presentation.MenuScannerViewModel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 📘 LESSON 11b — Multimodal request shape, and the scanner flow end to end with fakes. */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalEncodingApi::class)
class MenuScannerDataAndViewModelTest {

    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3)
    private val sentBodies = mutableListOf<String>()

    private val geminiReply = """
        {"isMenu":true,"restaurantOrCuisineGuess":"日式拉麵店",
         "recommendedDishes":[
           {"originalName":"Tonkotsu Ramen","cantoneseName":"豚骨拉麵","estimatedPriceCad":18.0,"reason":"湯底濃","dietaryTags":["豬"]},
           {"originalName":"Veggie Gyoza","cantoneseName":"素餃子","estimatedPriceCad":8.5,"reason":"清淡","dietaryTags":["素食"]}],
         "dishesToAvoidOrWarnings":["擔擔麵可能有花生"],
         "orderingTipCantonese":"兩個人叫兩碗麵加一碟餃子啱啱好"}
    """.trimIndent()

    private fun TestScope.engine(status: HttpStatusCode = HttpStatusCode.OK): MockEngine = testMockEngine { request ->
        sentBodies += (request.body as TextContent).text
        val wrapped = """{"candidates":[{"content":{"parts":[{"text":${kotlinx.serialization.json.JsonPrimitive(geminiReply)}}]}}]}"""
        respond(wrapped, status, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    private fun TestScope.repository(engine: MockEngine) = GeminiMenuAnalysisRepository(
        geminiApi = GeminiApi(createHttpClient(engine), GeminiConfig(apiKey = "k", model = "m", retryDelaysMillis = emptyList())),
        json = AppJson,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun requestSendsTheImageAsBase64InlineDataWithASchema() = runTest {
        val profile = TasteProfile(dietaryRestrictions = setOf(DietaryRestriction.NUT_ALLERGY))

        val result = repository(engine()).analyzeMenu(jpeg, 2, "想清淡啲", profile, "Demo Ramen").getOrThrow()

        val body = sentBodies.single()
        assertTrue("\"mimeType\":\"image/jpeg\"" in body)
        assertTrue("\"data\":\"${Base64.encode(jpeg)}\"" in body, "image must be base64 inlineData")
        assertTrue("\"responseSchema\"" in body && "recommendedDishes" in body)
        assertTrue("果仁敏感" in body, "allergies from the TasteProfile go into the prompt")
        assertTrue("想清淡啲" in body && "Demo Ramen" in body && "2 個人" in body)

        assertEquals(listOf("豚骨拉麵", "素餃子"), result.recommendedDishes.map { it.cantoneseName })
        assertEquals(listOf("擔擔麵可能有花生"), result.dishesToAvoidOrWarnings)
    }

    @Test
    fun badRequestBecomesAFriendlyUnreadableError() = runTest {
        val error = repository(engine(HttpStatusCode.BadRequest)).analyzeMenu(jpeg, 2, null, TasteProfile(), null).exceptionOrNull()
        assertIs<MenuAnalysisError.Unreadable>(error)
    }

    private fun TestScope.viewModel() = MenuScannerViewModel(
        AnalyzeMenuImageUseCase(repository(engine())),
        GetTasteProfileUseCase(FakeTasteProfileRepository()),
    )

    @Test
    fun cancellingThePickerKeepsThePreviousPhoto() = runTest {
        val vm = viewModel()
        vm.onEvent(MenuScannerUiEvent.ImageSelected(jpeg))
        vm.onEvent(MenuScannerUiEvent.ImageSelected(null))
        assertTrue(vm.uiState.value.imageBytes === jpeg)
    }

    @Test
    fun analyzeShowsDishesBillAndCopiesTheOrderList() = runTest {
        val vm = viewModel()
        vm.onEvent(MenuScannerUiEvent.Open(restaurantName = "Demo Ramen"))
        vm.onEvent(MenuScannerUiEvent.ImageSelected(jpeg))

        vm.onEvent(MenuScannerUiEvent.AnalyzeClicked)
        advanceUntilIdle()

        val analysis = assertIs<MenuScanStatus.Success>(vm.uiState.value.status).analysis
        assertEquals(2, analysis.dishes.size)
        assertEquals("\$26.50", analysis.bill!!.subtotal)
        assertEquals("\$31.80 – \$32.60", analysis.bill.totalRange)

        vm.onEvent(MenuScannerUiEvent.CopyOrderClicked)
        advanceUntilIdle()
        val copy = assertIs<MenuScannerUiEffect.CopyToClipboard>(vm.effects.first())
        assertTrue(copy.text.contains("Tonkotsu Ramen（豚骨拉麵） – \$18.00"))
        assertFalse(vm.uiState.value.copiedMessage.isNullOrEmpty())
    }

    @Test
    fun retakeClearsThePhotoAndResult() = runTest {
        val vm = viewModel()
        vm.onEvent(MenuScannerUiEvent.ImageSelected(jpeg))
        vm.onEvent(MenuScannerUiEvent.RetakeClicked)
        assertNull(vm.uiState.value.imageBytes)
        assertEquals(MenuScanStatus.Idle, vm.uiState.value.status)
    }
}
