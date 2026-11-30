package pl.dziennikpodrozy.mobile.ui.profile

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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.ProfileRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val sessionStore = object : SessionStore {
        override val isAuthenticated: StateFlow<Boolean> =
            MutableStateFlow(true).asStateFlow()

        override fun saveSession(token: String) = Unit
        override fun getToken(): String = "test-token"
        override fun hasActiveSession(): Boolean = true
        override fun clearSession() = Unit
    }

    private val profileResponse = """
        {
            "data": {
                "id": 1,
                "name": "Jan",
                "email": "jan@example.com",
                "first_name": "Jan",
                "last_name": "Kowalski",
                "city": "Legnica",
                "birth_date": "1994-05-10",
                "avatar_path": "2.png",
                "profile_visibility": "public",
                "privacy_settings": {
                    "name": true,
                    "email": false,
                    "firstName": true,
                    "lastName": true,
                    "city": true,
                    "birthDate": false,
                    "avatar": true
                }
            }
        }
    """.trimIndent()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadProfile fills state with user data`() = runTest {
        val client = HttpClient(MockEngine {
            respond(
                content = profileResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val viewModel = createViewModel(client, UnconfinedTestDispatcher(testScheduler))
        viewModel.loadProfile().join()

        assertEquals("Jan", viewModel.uiState.value.name)
        assertEquals("jan@example.com", viewModel.uiState.value.email)
        assertEquals("Kowalski", viewModel.uiState.value.lastName)
        assertEquals("Legnica", viewModel.uiState.value.city)
        assertEquals("2.png", viewModel.uiState.value.avatarPath)
        assertEquals("public", viewModel.uiState.value.profileVisibility)
        assertFalse(viewModel.uiState.value.isInitialLoading)

        client.close()
    }

    @Test
    fun `saveProfile with empty required fields validates locally`() = runTest {
        var patchCalled = false

        val client = HttpClient(MockEngine { request ->
            if (request.method == HttpMethod.Patch) {
                patchCalled = true
            }

            respond(
                content = profileResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val viewModel = createViewModel(client, UnconfinedTestDispatcher(testScheduler))
        viewModel.loadProfile().join()

        viewModel.onNameChange("")
        viewModel.onEmailChange("")
        viewModel.saveProfile().join()

        assertFalse(patchCalled)
        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("name"))
        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("email"))
        assertFalse(viewModel.uiState.value.isSuccess)

        client.close()
    }

    @Test
    fun `saveProfile success updates state`() = runTest {
        val methods = mutableListOf<HttpMethod>()

        val client = HttpClient(MockEngine { request ->
            methods.add(request.method)

            respond(
                content = profileResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val viewModel = createViewModel(client, UnconfinedTestDispatcher(testScheduler))
        viewModel.loadProfile().join()
        viewModel.loadProfile().join()

        viewModel.onNameChange("Jan Nowak")
        viewModel.onEmailChange("jan.nowak@example.com")
        viewModel.onCityChange("Wrocław")
        viewModel.onProfileVisibilityChange("private")
        viewModel.onPrivacySettingChange("city", false)

        viewModel.saveProfile().join()

        assertTrue(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals("Jan", viewModel.uiState.value.name)
        assertTrue(methods.contains(HttpMethod.Patch))

        client.close()
    }

    @Test
    fun `saveProfile allows clearing optional fields`() = runTest {
        val client = HttpClient(MockEngine {
            respond(
                content = profileResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val viewModel = createViewModel(client, UnconfinedTestDispatcher(testScheduler))
        viewModel.loadProfile().join()
        viewModel.loadProfile().join()

        viewModel.onNameChange("Jan")
        viewModel.onEmailChange("jan@example.com")
        viewModel.onCityChange("")
        viewModel.onBirthDateChange("")

        viewModel.saveProfile().join()

        assertTrue(viewModel.uiState.value.isSuccess)
        client.close()
    }

    @Test
    fun `saveProfile handles backend validation error`() = runTest {
        val validationResponse = """
            {
                "message": "The given data was invalid.",
                "errors": {
                    "email": ["The email has already been taken."]
                }
            }
        """.trimIndent()

        val client = HttpClient(MockEngine { request ->
            val response = if (request.method == HttpMethod.Patch) {
                validationResponse
            } else {
                profileResponse
            }

            val status = if (request.method == HttpMethod.Patch) {
                HttpStatusCode.UnprocessableEntity
            } else {
                HttpStatusCode.OK
            }

            respond(
                content = response,
                status = status,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val viewModel = createViewModel(client, UnconfinedTestDispatcher(testScheduler))
        viewModel.loadProfile().join()
        viewModel.loadProfile().join()

        viewModel.onNameChange("Jan")
        viewModel.onEmailChange("jan@example.com")
        viewModel.saveProfile().join()

        assertFalse(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isSaving)
        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("email"))

        client.close()
    }

    private fun createViewModel(client: HttpClient, testDispatcher: CoroutineDispatcher) = ProfileViewModel(
        profileRepository = ProfileRepository(
            client = client,
            apiConfig = ApiConfig("https://example.test/api/v1"),
            sessionStore = sessionStore
        ),
        dispatcher = testDispatcher
    )
}