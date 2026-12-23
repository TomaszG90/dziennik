package pl.dziennikpodrozy.mobile.ui.calendar

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.time.LocalDate
import java.time.YearMonth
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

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
    fun `loadTrips loads every paginated result`() = runTest {
        val requestedPages = mutableListOf<Int>()
        val client = HttpClient(MockEngine { request ->
            val page = request.url.parameters["page"]!!.toInt()
            requestedPages += page
            val tripId = page
            val responseBody = """
                {
                    "data": [{
                        "id": $tripId,
                        "name": "Podróż $tripId",
                        "start_date": "2026-04-0$tripId"
                    }],
                    "meta": {"current_page": $page, "last_page": 2}
                }
            """.trimIndent()
            respond(
                content = responseBody,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
        val repository = TripRepository(client, ApiConfig(), sessionStore)
        val viewModel = CalendarViewModel(
            tripRepository = repository,
            dispatcher = UnconfinedTestDispatcher(testScheduler)
        )

        viewModel.loadTrips().join()

        assertEquals(listOf(1, 2), requestedPages)
        assertEquals(listOf(1, 2), viewModel.uiState.value.trips.map { it.id })
        assertNull(viewModel.uiState.value.errorMessage)
        client.close()
    }

    @Test
    fun `datesIn highlights each day of a trip across month boundaries`() {
        val trip = TripDto(
            id = 1,
            name = "Wyjazd",
            start_date = "2026-03-30T12:00:00Z",
            end_date = "2026-04-02"
        )

        assertEquals(
            setOf(LocalDate.parse("2026-04-01"), LocalDate.parse("2026-04-02")),
            trip.datesIn(YearMonth.of(2026, 4))
        )
        assertTrue(trip.covers(LocalDate.parse("2026-03-31")))
    }

    @Test
    fun `datesIn ignores invalid trip start dates`() {
        val trip = TripDto(id = 1, name = "Niepoprawna", start_date = "not-a-date")

        assertTrue(trip.datesIn(YearMonth.of(2026, 4)).isEmpty())
    }
}
