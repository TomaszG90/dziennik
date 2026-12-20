package pl.dziennikpodrozy.mobile.ui.friends

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation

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
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = HttpClient(MockEngine(handler)) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    @Test
    fun `search loads public users`() = runTest(dispatcher.scheduler) {
        val client = client {
            respond(
                content = """
                    {
                        "data": [
                            {
                                "id": 15,
                                "name": "Jan Kowalski",
                                "city": "Legnica"
                            }
                        ],
                        "meta": {
                            "current_page": 1,
                            "last_page": 1,
                            "per_page": 20,
                            "total": 1
                        }
                    }
                """.trimIndent(),
                headers = headersOf(
                    HttpHeaders.ContentType,
                    "application/json"
                )
            )
        }
        @Test
        fun `new search cancels previous request and displays latest results`() =
            runTest(dispatcher.scheduler) {

                val firstRequestStarted = CompletableDeferred<Unit>()

                val client = client { request ->
                    when (request.url.parameters["search"]) {
                        "Jan" -> {
                            firstRequestStarted.complete(Unit)
                            awaitCancellation()
                        }

                        "Anna" -> respond(
                            content = """
                        {
                            "data": [
                                {
                                    "id": 20,
                                    "name": "Anna Nowak",
                                    "city": "Wrocław"
                                }
                            ],
                            "meta": {
                                "current_page": 1,
                                "last_page": 1,
                                "per_page": 20,
                                "total": 1
                            }
                        }
                    """.trimIndent(),
                            headers = headersOf(
                                HttpHeaders.ContentType,
                                "application/json"
                            )
                        )

                        else -> error("Unexpected search query")
                    }
                }

                try {
                    val viewModel = SearchFriendsViewModel(repository(client))

                    viewModel.onQueryChange("Jan")
                    viewModel.search()

                    firstRequestStarted.await()

                    viewModel.onQueryChange("Anna")
                    viewModel.search()

                    val state = viewModel.uiState.first {
                        it.hasSearched && !it.isLoading
                    }

                    assertEquals("Anna", state.query)
                    assertEquals(1, state.results.size)
                    assertEquals("Anna Nowak", state.results.first().name)
                    assertEquals(20, state.results.first().id)
                    assertEquals(null, state.error)
                } finally {
                    client.close()
                }
            }

        try {
            val viewModel = SearchFriendsViewModel(repository(client))

            viewModel.onQueryChange("Jan")
            viewModel.search()

            val state = viewModel.uiState.first {
                it.hasSearched && !it.isLoading
            }

            assertEquals(1, state.results.size)
            assertEquals("Jan Kowalski", state.results.first().name)
            assertEquals("Legnica", state.results.first().city)
            assertTrue(state.hasSearched)
            assertFalse(state.isLoading)
            assertEquals(1, state.currentPage)
            assertEquals(1, state.lastPage)
            assertFalse(state.hasMoreResults)
            assertEquals(null, state.error)
        } finally {
            client.close()
        }
    }

    @Test
    fun `search handles empty results`() = runTest(dispatcher.scheduler) {
        val client = client {
            respond(
                content = """
                    {
                        "data": [],
                        "meta": {
                            "current_page": 1,
                            "last_page": 1,
                            "per_page": 20,
                            "total": 0
                        }
                    }
                """.trimIndent(),
                headers = headersOf(
                    HttpHeaders.ContentType,
                    "application/json"
                )
            )
        }

        try {
            val viewModel = SearchFriendsViewModel(repository(client))

            viewModel.onQueryChange("Nieistniejący")
            viewModel.search()

            val state = viewModel.uiState.first {
                it.hasSearched && !it.isLoading
            }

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

    @Test
    fun `search loads next page and appends results`() =
        runTest(dispatcher.scheduler) {

            val requestedPages = mutableListOf<String?>()

            val client = client { request ->
                val page = request.url.parameters["page"]
                requestedPages.add(page)

                when (page) {
                    "1" -> respond(
                        content = """
                            {
                                "data": [
                                    {
                                        "id": 15,
                                        "name": "Jan Kowalski",
                                        "city": "Legnica"
                                    }
                                ],
                                "meta": {
                                    "current_page": 1,
                                    "last_page": 2,
                                    "per_page": 20,
                                    "total": 21
                                }
                            }
                        """.trimIndent(),
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            "application/json"
                        )
                    )

                    "2" -> respond(
                        content = """
                            {
                                "data": [
                                    {
                                        "id": 16,
                                        "name": "Anna Nowak",
                                        "city": "Wrocław"
                                    }
                                ],
                                "meta": {
                                    "current_page": 2,
                                    "last_page": 2,
                                    "per_page": 20,
                                    "total": 21
                                }
                            }
                        """.trimIndent(),
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            "application/json"
                        )
                    )

                    else -> error("Unexpected page: $page")
                }
            }

            try {
                val viewModel = SearchFriendsViewModel(repository(client))

                viewModel.onQueryChange("Jan")
                viewModel.search()

                val initialState = viewModel.uiState.first {
                    it.hasSearched && !it.isLoading
                }

                assertEquals(1, initialState.results.size)
                assertEquals(1, initialState.currentPage)
                assertEquals(2, initialState.lastPage)
                assertTrue(initialState.hasMoreResults)

                viewModel.loadMoreResults()

                val finalState = viewModel.uiState.first {
                    !it.isLoadingMore
                }

                assertEquals(listOf("1", "2"), requestedPages)
                assertEquals(2, finalState.results.size)
                assertEquals(15, finalState.results[0].id)
                assertEquals(16, finalState.results[1].id)
                assertEquals(2, finalState.currentPage)
                assertFalse(finalState.hasMoreResults)
                assertFalse(finalState.isLoadingMore)
                assertEquals(null, finalState.loadMoreError)
            } finally {
                client.close()
            }
        }

    @Test
    fun `search preserves existing results when loading next page fails`() =
        runTest(dispatcher.scheduler) {

            var requestCount = 0

            val client = client {
                requestCount++

                if (requestCount == 1) {
                    respond(
                        content = """
                            {
                                "data": [
                                    {
                                        "id": 15,
                                        "name": "Jan Kowalski",
                                        "city": "Legnica"
                                    }
                                ],
                                "meta": {
                                    "current_page": 1,
                                    "last_page": 2,
                                    "per_page": 20,
                                    "total": 21
                                }
                            }
                        """.trimIndent(),
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            "application/json"
                        )
                    )
                } else {
                    respond(
                        content = """{"message":"Server error"}""",
                        status = HttpStatusCode.InternalServerError,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            "application/json"
                        )
                    )
                }
            }

            try {
                val viewModel = SearchFriendsViewModel(repository(client))

                viewModel.onQueryChange("Jan")
                viewModel.search()

                val initialState = viewModel.uiState.first {
                    it.hasSearched && !it.isLoading
                }

                assertEquals(1, initialState.results.size)

                viewModel.loadMoreResults()

                val finalState = viewModel.uiState.first {
                    !it.isLoadingMore
                }

                assertEquals(1, finalState.results.size)
                assertEquals(15, finalState.results.first().id)
                assertEquals(1, finalState.currentPage)
                assertTrue(finalState.hasMoreResults)
                assertFalse(finalState.isLoadingMore)
                assertNotNull(finalState.loadMoreError)
            } finally {
                client.close()
            }
        }
}