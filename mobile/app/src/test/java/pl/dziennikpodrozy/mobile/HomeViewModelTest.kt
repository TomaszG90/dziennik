package pl.dziennikpodrozy.mobile

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore
import pl.dziennikpodrozy.mobile.ui.home.HomeViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private class FakeSessionStore : SessionStore {
        private val _isAuthenticated = MutableStateFlow(true)
        override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()
        var savedToken: String? = "mock-token"

        override fun saveSession(token: String) {
            this.savedToken = token
            _isAuthenticated.value = true
        }

        override fun getToken(): String? = savedToken
        override fun hasActiveSession(): Boolean = !savedToken.isNullOrBlank()
        override fun clearSession() {
            savedToken = null
            _isAuthenticated.value = false
        }
    }

    @Test
    fun `initial state exposes correct apiBaseUrl from config`() {
        val customConfig = ApiConfig(baseUrl = "https://custom.api.pl/api/v1")
        val viewModel = HomeViewModel(apiConfig = customConfig)

        assertEquals("https://custom.api.pl/api/v1", viewModel.uiState.value.apiBaseUrl)
        assertTrue(viewModel.uiState.value.isReady)
    }

    @Test
    fun `logout clears session and updates state`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val sessionStore = FakeSessionStore()
            val client = HttpClient(
                MockEngine {
                    respond(
                        content = """{"message":"Successfully logged out"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                }
            )
            val repository = AuthRepository(
                client = client,
                apiConfig = ApiConfig("https://example.test/api/v1"),
                sessionManager = sessionStore
            )

            val testDispatcher = UnconfinedTestDispatcher(testScheduler)
            val viewModel = HomeViewModel(
                authRepository = repository,
                dispatcher = testDispatcher
            )
            viewModel.logout().join()

            assertTrue(viewModel.uiState.value.isLoggedOut)
            assertFalse(viewModel.uiState.value.isLoggingOut)
            assertEquals(null, viewModel.uiState.value.logoutError)
            assertEquals(null, sessionStore.savedToken)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `profile save exposes validation errors and succeeds after retry`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        var updates = 0
        val headers = headersOf(HttpHeaders.ContentType, "application/json")
        val client = HttpClient(MockEngine { request ->
            when {
                request.method == HttpMethod.Get -> respond(profile("Anna"), headers = headers)
                ++updates == 1 -> respond(
                    """{"message":"Niepoprawne dane.","errors":{"birth_date":["Niepoprawna data."]}}""",
                    HttpStatusCode.UnprocessableEntity,
                    headers
                )
                else -> respond(profile("Anna Nowak"), headers = headers)
            }
        }) { install(ContentNegotiation) { json() } }
        try {
            val viewModel = HomeViewModel(
                authRepository = AuthRepository(client, ApiConfig("https://example.test/api/v1"), FakeSessionStore()),
                dispatcher = dispatcher
            )
            viewModel.uiState.first { it.user != null }
            val request = UpdateProfileRequestDto(name = "Anna Nowak")
            viewModel.updateProfile(request)!!.join()
            val failed = viewModel.uiState.value
            assertFalse(failed.profileSaved)
            assertEquals(listOf("Niepoprawna data."), failed.profileFieldErrors["birth_date"])
            assertEquals("Anna", failed.user?.name)

            viewModel.updateProfile(request)!!.join()
            val saved = viewModel.uiState.value
            assertTrue(saved.profileSaved)
            assertEquals("Anna Nowak", saved.user?.name)
            assertTrue(saved.profileFieldErrors.isEmpty())
        } finally {
            client.close()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `avatar update with lost response uses refreshed server state`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        var avatar = "1.png"
        val headers = headersOf(HttpHeaders.ContentType, "application/json")
        val client = HttpClient(MockEngine { request ->
            if (request.method == HttpMethod.Patch) {
                avatar = "3.png"
                throw IOException("Response lost")
            }
            respond(profile("Anna", avatar), headers = headers)
        }) { install(ContentNegotiation) { json() } }
        try {
            val viewModel = HomeViewModel(
                authRepository = AuthRepository(client, ApiConfig("https://example.test/api/v1"), FakeSessionStore()),
                dispatcher = dispatcher
            )
            viewModel.uiState.first { it.user != null }
            viewModel.updateAvatar("3.png")!!.join()
            assertEquals("3.png", viewModel.uiState.value.user?.avatar_path)
            assertNull(viewModel.uiState.value.userError)
        } finally {
            client.close()
            Dispatchers.resetMain()
        }
    }

    private fun profile(name: String, avatar: String = "1.png") =
        """{"data":{"id":1,"name":"$name","email":"test@example.test","avatar_path":"$avatar"}}"""
}
