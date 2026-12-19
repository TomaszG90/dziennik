package pl.dziennikpodrozy.mobile.ui.friends

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import io.ktor.client.request.HttpResponseData
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalCoroutinesApi::class)
class SearchFriendsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeSessionStore : SessionStore {
        override val isAuthenticated = MutableStateFlow(false)
        override fun saveSession(token: String) {}
        override fun getToken(): String? = null
        override fun hasActiveSession(): Boolean = false
        override fun clearSession() {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun repository(client: HttpClient) = FriendRepository(
        client,
        ApiConfig("https://example.test/api/v1"),
        FakeSessionStore()
    )

    private fun client(
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> HttpResponseData
    ) =
        HttpClient(MockEngine(handler)) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

    @Test
    fun `search loads public users`() = runTest(dispatcher.scheduler) {
        val client = client {
            respond(
                """{"data":[{"id":15,"name":"Jan Kowalski","city":"Legnica"}],"meta":{"current_page":1,"last_page":1}}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        try {
            val viewModel = SearchFriendsViewModel(repository(client))
            viewModel.onQueryChange("Jan")
            viewModel.search()

            val state = viewModel.uiState.first { it.hasSearched }

            assertEquals(1, state.results.size)
            assertEquals("Jan Kowalski", state.results.first().name)
            assertTrue(state.hasSearched)
            assertFalse(state.isLoading)
            assertEquals(null, state.error)
        } finally {
            client.close()
        }
    }

    @Test
    fun `search handles empty results`() = runTest(dispatcher.scheduler) {
        val client = client {
            respond(
                """{"data":[],"meta":{"current_page":1,"last_page":1}}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        try {
            val viewModel = SearchFriendsViewModel(repository(client))
            viewModel.onQueryChange("Nieistniejący")
            viewModel.search()

            val state = viewModel.uiState.first { it.hasSearched }

            assertTrue(state.hasSearched)
            assertTrue(state.results.isEmpty())
            assertFalse(state.isLoading)
            assertEquals(null, state.error)
        } finally {
            client.close()
        }
    }

    @Test
    fun `search handles network error`() = runTest(dispatcher.scheduler) {
        val client = client {
            throw IOException("Brak połączenia z internetem")
        }

        try {
            val viewModel = SearchFriendsViewModel(repository(client))
            viewModel.onQueryChange("Jan")
            viewModel.search()

            val state = viewModel.uiState.first {
                !it.isLoading && it.error != null
            }

            assertFalse(state.isLoading)
            assertNotNull(state.error)
            assertFalse(state.hasSearched)
        } finally {
            client.close()
        }
    }
}