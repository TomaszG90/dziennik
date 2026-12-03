package pl.dziennikpodrozy.mobile.ui.settings

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacyViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val sessionStore = object : SessionStore {
        override val isAuthenticated = MutableStateFlow(true)
        override fun saveSession(token: String) = Unit
        override fun getToken() = "test-token"
        override fun hasActiveSession() = true
        override fun clearSession() = Unit
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `settings cannot be edited or saved before profile loads`() = runTest {
        val allowResponse = CompletableDeferred<Unit>()
        client { request ->
            assertEquals(HttpMethod.Get, request.method)
            allowResponse.await()
            respond(profile("""{"city":true}"""), headers = jsonHeaders)
        }.use { client ->
            val viewModel = viewModel(client)
            val loading = viewModel.uiState.value
            assertTrue(loading.isBusy)
            assertFalse(loading.canEdit)
            assertFalse(loading.canSave)
            assertFalse(loading.isVisible(PrivacyField.City))
            viewModel.setVisibility(PrivacyField.BirthDate, true)
            viewModel.saveSettings()

            allowResponse.complete(Unit)
            val loaded = viewModel.uiState.first { !it.isBusy }
            assertTrue(loaded.isVisible(PrivacyField.City))
            assertFalse(loaded.isVisible(PrivacyField.BirthDate))
            assertFalse(loaded.canSave)
        }
    }

    @Test
    fun `failed profile read keeps settings locked until retry succeeds`() = runTest {
        var reads = 0
        client { request ->
            assertEquals(HttpMethod.Get, request.method)
            if (++reads == 1) {
                respond("{}", HttpStatusCode.InternalServerError, jsonHeaders)
            } else {
                respond(profile("{}"), headers = jsonHeaders)
            }
        }.use { client ->
            val viewModel = viewModel(client)
            val failed = viewModel.uiState.first { !it.isBusy }
            assertNotNull(failed.errorMessage)
            assertFalse(failed.canEdit)
            assertFalse(failed.canSave)
            viewModel.setVisibility(PrivacyField.City, true)
            viewModel.saveSettings()
            viewModel.loadSettings()
            val loaded = viewModel.uiState.first { !it.isBusy }
            assertEquals(2, reads)
            assertTrue(loaded.canEdit)
            assertFalse(loaded.canSave)
        }
    }

    @Test
    fun `saving only city leaves birth date untouched and keeps a failed draft`() = runTest {
        val requests = mutableListOf<HttpRequestData>()
        client { request ->
            if (request.method == HttpMethod.Get) {
                respond(profile("""{"city":true,"birthDate":false}"""), headers = jsonHeaders)
            } else {
                requests.add(request)
                if (requests.size == 1) {
                    respond("{}", HttpStatusCode.InternalServerError, jsonHeaders)
                } else {
                    respond(profile("""{"city":false,"birthDate":false}"""), headers = jsonHeaders)
                }
            }
        }.use { client ->
            val viewModel = viewModel(client)
            viewModel.uiState.first { !it.isBusy }
            viewModel.setVisibility(PrivacyField.BirthDate, true)
            viewModel.setVisibility(PrivacyField.BirthDate, false)
            viewModel.setVisibility(PrivacyField.City, false)
            viewModel.saveSettings()
            viewModel.saveSettings()
            val failed = viewModel.uiState.first { !it.isBusy }
            assertNotNull(failed.errorMessage)
            assertTrue(failed.canSave)
            assertEquals(1, requests.size)
            viewModel.saveSettings()
            val saved = viewModel.uiState.first { !it.isBusy }
            assertEquals(2, requests.size)
            val expectedBody = Json.parseToJsonElement("""{"privacy_settings":{"city":false}}""")
            requests.forEach { request ->
                assertEquals(HttpMethod.Patch, request.method)
                assertEquals(expectedBody, Json.parseToJsonElement((request.body as TextContent).text))
            }
            assertFalse(saved.canSave)
            assertFalse(saved.isVisible(PrivacyField.City))
            assertFalse(saved.isVisible(PrivacyField.BirthDate))
        }
    }

    private fun viewModel(client: HttpClient) =
        PrivacyViewModel(AuthRepository(client, ApiConfig("https://example.test/api/v1"), sessionStore))

    private fun client(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        HttpClient(MockEngine(handler)) {
            install(ContentNegotiation) {
                json(Json { explicitNulls = false })
            }
        }

    private fun profile(settings: String) =
        """{"data":{"id":1,"name":"Test","email":"test@example.test","privacy_settings":$settings}}"""
}
