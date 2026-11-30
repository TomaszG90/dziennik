package pl.dziennikpodrozy.mobile.ui.trips

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class TripsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val sessionStore = object : SessionStore {
        override val isAuthenticated: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
        override fun saveSession(token: String) = Unit
        override fun getToken(): String = "test-token"
        override fun hasActiveSession(): Boolean = true
        override fun clearSession() = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadTrips success updates uiState with trips list`() = runTest {
        val responseBody = """
            {
                "data": [
                    {
                        "id": 1,
                        "name": "Wakacje w Austrii",
                        "start_date": "2026-10-29",
                        "end_date": "2026-11-05",
                        "description": "Wiedeń"
                    }
                ],
                "meta": {"current_page": 1, "last_page": 1}
            }
        """.trimIndent()

        val client = HttpClient(MockEngine {
            respond(
                content = responseBody,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

        val repository = repository(client)
        val viewModel = TripsViewModel(
            tripRepository = repository,
            dispatcher = UnconfinedTestDispatcher(testScheduler)
        )
        viewModel.loadTrips().join()

        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isEmpty)
        assertEquals(1, viewModel.uiState.value.trips.size)
        assertEquals("Wakacje w Austrii", viewModel.uiState.value.trips.first().name)
        client.close()
    }

    @Test
    fun `loadTrips empty list sets isEmpty to true`() = runTest {
        val responseBody = """{"data":[],"meta":{"current_page":1,"last_page":1}}"""

        val client = HttpClient(MockEngine {
            respond(
                content = responseBody,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

        val repository = repository(client)
        val viewModel = TripsViewModel(
            tripRepository = repository,
            dispatcher = UnconfinedTestDispatcher(testScheduler)
        )
        viewModel.loadTrips().join()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isEmpty)
        assertEquals(0, viewModel.uiState.value.trips.size)
        client.close()
    }

    @Test
    fun `deleteTrip removes trip from state list`() = runTest {
        var isDeletedOnServer = false
        val responseListBody = """
            {
                "data": [
                    { "id": 1, "name": "A", "start_date": "2026-10-01" },
                    { "id": 2, "name": "B", "start_date": "2026-10-05" }
                ],
                "meta": {"current_page": 1, "last_page": 1}
            }
        """.trimIndent()

        val client = HttpClient(MockEngine { request ->
            if (request.method.value == "DELETE") {
                isDeletedOnServer = true
                respond("", status = HttpStatusCode.NoContent)
            } else {
                respond(
                    content = if (isDeletedOnServer) {
                        """{"data":[{"id":2,"name":"B","start_date":"2026-10-05"}],"meta":{"current_page":1,"last_page":1}}"""
                    } else responseListBody,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

        val repository = repository(client)
        val viewModel = TripsViewModel(
            tripRepository = repository,
            dispatcher = UnconfinedTestDispatcher(testScheduler)
        )
        viewModel.loadTrips().join()

        assertEquals(2, viewModel.uiState.value.trips.size)

        requireNotNull(viewModel.deleteTrip(1)).join()

        assertTrue(isDeletedOnServer)
        assertEquals(1, viewModel.uiState.value.trips.size)
        assertEquals(2, viewModel.uiState.value.trips.first().id)
        client.close()
    }

    @Test
    fun `deleting the last trip on the last page returns to the previous page`() = runTest {
        var deleted = false
        val client = HttpClient(MockEngine { request ->
            val headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            val page = request.url.parameters["page"]?.toInt()
            when {
                request.method.value == "DELETE" -> {
                    assertEquals("/api/v1/trips/2", request.url.encodedPath)
                    deleted = true
                    respond("", status = HttpStatusCode.NoContent)
                }
                page == 1 -> respond(
                    """{"data":[{"id":1,"name":"A","start_date":"2026-10-01"}],"meta":{"current_page":1,"last_page":${if (deleted) 1 else 2}}}""",
                    headers = headers
                )
                page == 2 && !deleted -> respond(
                    """{"data":[{"id":2,"name":"B","start_date":"2026-10-05"}],"meta":{"current_page":2,"last_page":2}}""",
                    headers = headers
                )
                page == 2 -> respond("""{"data":[],"meta":{"current_page":2,"last_page":1}}""", headers = headers)
                else -> error("Unexpected page: $page")
            }
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        client.use {
            val viewModel = TripsViewModel(repository(it), UnconfinedTestDispatcher(testScheduler))
            viewModel.loadTrips().join()

            viewModel.goToPage(2)
            val secondPage = viewModel.uiState.first { !it.isLoading }
            assertEquals(2, secondPage.currentPage)
            assertEquals(2, secondPage.trips.single().id)

            requireNotNull(viewModel.deleteTrip(2)).join()
            assertEquals(1, viewModel.uiState.value.currentPage)
            assertEquals(1, viewModel.uiState.value.lastPage)
            assertEquals(1, viewModel.uiState.value.trips.single().id)
        }
    }

    @Test
    fun `only one owned trip can be deleted at a time`() = runTest {
        val deletion = CompletableDeferred<Unit>()
        val guest = """{"id":3,"name":"Gość","start_date":"2026-10-05","is_guest":true}"""
        val second = """{"id":2,"name":"B","start_date":"2026-10-05"}"""
        val first = """{"id":1,"name":"A","start_date":"2026-10-01"}"""
        val client = HttpClient(MockEngine { request ->
            if (request.method.value == "DELETE") {
                assertEquals("/api/v1/trips/1", request.url.encodedPath)
                deletion.await()
                respond("", status = HttpStatusCode.NoContent)
            } else {
                val trips = if (deletion.isCompleted) "$second,$guest" else "$first,$second,$guest"
                respond(
                    """{"data":[$trips],"meta":{"current_page":1,"last_page":1}}""",
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
        }) {
            install(ContentNegotiation) { json() }
        }
        client.use {
            val viewModel = TripsViewModel(repository(it), UnconfinedTestDispatcher(testScheduler))
            viewModel.loadTrips().join()

            assertNull(viewModel.deleteTrip(3))
            val deleteJob = requireNotNull(viewModel.deleteTrip(1))
            assertNull(viewModel.deleteTrip(2))
            assertEquals(1, viewModel.uiState.value.deletingTripId)
            deletion.complete(Unit)
            deleteJob.join()
            assertEquals(listOf(2, 3), viewModel.uiState.value.trips.map { trip -> trip.id })
        }
    }

    private fun repository(client: HttpClient) = TripRepository(
        client = client,
        apiConfig = ApiConfig("https://example.test/api/v1"),
        sessionManager = sessionStore
    )
}
