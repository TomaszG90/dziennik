package pl.dziennikpodrozy.mobile.ui.statistics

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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.repository.StatsRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {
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
    fun `repository sends bearer token and optional year and decodes totals`() = runTest {
        val years = mutableListOf<String?>()
        client { request ->
            assertEquals("/api/v1/stats", request.url.encodedPath)
            assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
            years.add(request.url.parameters["year"])
            respond(
                """{"data":{"trips_count":2,"countries":["PL","DE"],"total_distance":125.5,
                    "distance_by_transport":{"train":100,"walking":25.5},"places_count":3}}""",
                headers = jsonHeaders
            )
        }.use { client ->
            val repository = repository(client)
            repository.getStats()
            val stats = repository.getStats(2025)
            assertEquals(listOf(null, "2025"), years)
            assertEquals(2, stats.tripsCount)
            assertEquals(listOf("PL", "DE"), stats.countries)
            assertEquals(125.5, stats.totalDistance, 0.0)
            assertEquals(mapOf("train" to 100.0, "walking" to 25.5), stats.distanceByTransport)
            assertEquals(3, stats.placesCount)
        }
    }

    @Test
    fun `pie chart slices ignore invalid distances and sum to a full circle`() {
        val slices = transportPieSlices(
            mapOf(
                "train" to 100.0,
                "walking" to 50.0,
                "zero" to 0.0,
                "negative" to -2.0,
                "invalid" to Double.NaN
            )
        )

        assertEquals(listOf("train", "walking"), slices.map { it.transport })
        assertEquals(240f, slices[0].sweepAngle, 0.001f)
        assertEquals(120f, slices[1].sweepAngle, 0.001f)
        assertEquals(360f, slices.sumOf { it.sweepAngle.toDouble() }.toFloat(), 0.001f)
        assertEquals("🇵🇱", countryFlagEmoji("pl"))
        assertNull(countryFlagEmoji("P1"))
    }

    @Test
    fun `repository maps unauthorized response`() = runTest {
        client {
            respond("""{"message":"Unauthenticated."}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }.use { client ->
            val failure = runCatching { repository(client).getStats() }.exceptionOrNull()
            assertTrue(failure is ApiException.Unauthorized)
        }
    }

    @Test
    fun `view model loads all years and accepts an empty response for a selected year`() = runTest {
        client { request ->
            val count = if (request.url.parameters["year"] == null) 2 else 0
            respond(statsJson(count), headers = jsonHeaders)
        }.use { client ->
            val viewModel = StatisticsViewModel(repository(client))
            assertTrue(viewModel.uiState.value.isLoading)
            assertEquals(2, viewModel.uiState.first { !it.isLoading }.stats?.tripsCount)
            viewModel.selectYear(2025)
            val filtered = viewModel.uiState.first { !it.isLoading }
            assertEquals(2025, filtered.selectedYear)
            assertEquals(0, filtered.stats?.tripsCount)
            assertEquals(emptyMap<String, Double>(), filtered.stats?.distanceByTransport)
        }
    }

    @Test
    fun `retry keeps the selected year after a server error`() = runTest {
        var selectedYearAttempts = 0
        client { request ->
            if (request.url.parameters["year"] == "2025" && selectedYearAttempts++ == 0) {
                respond("{}", HttpStatusCode.InternalServerError, jsonHeaders)
            } else {
                respond(statsJson(1), headers = jsonHeaders)
            }
        }.use { client ->
            val viewModel = StatisticsViewModel(repository(client))
            viewModel.uiState.first { !it.isLoading }
            viewModel.selectYear(2025)
            val failed = viewModel.uiState.first { !it.isLoading }
            assertNotNull(failed.errorMessage)
            assertNull(failed.stats)
            viewModel.retry()
            val retried = viewModel.uiState.first { !it.isLoading }
            assertEquals(2, selectedYearAttempts)
            assertEquals(2025, retried.selectedYear)
            assertEquals(1, retried.stats?.tripsCount)
            assertNull(retried.errorMessage)
        }
    }

    @Test
    fun `changing year while loading keeps the latest result`() = runTest {
        val firstRequestStarted = CompletableDeferred<Unit>()
        val firstResponse = CompletableDeferred<Unit>()
        client { request ->
            if (request.url.parameters["year"] == null) {
                firstRequestStarted.complete(Unit)
                firstResponse.await()
                respond(statsJson(9), headers = jsonHeaders)
            } else {
                respond(statsJson(1), headers = jsonHeaders)
            }
        }.use { client ->
            val viewModel = StatisticsViewModel(repository(client))
            firstRequestStarted.await()
            viewModel.selectYear(2025)
            firstResponse.complete(Unit)
            val latest = viewModel.uiState.first { !it.isLoading }
            assertEquals(2025, latest.selectedYear)
            assertEquals(1, latest.stats?.tripsCount)
        }
    }

    private fun repository(client: HttpClient) =
        StatsRepository(client, ApiConfig("https://example.test/api/v1"), sessionStore)

    private fun client(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        HttpClient(MockEngine(handler)) { install(ContentNegotiation) { json() } }

    private fun statsJson(tripCount: Int) =
        """{"data":{"trips_count":$tripCount,"countries":[],"total_distance":0,
            "distance_by_transport":{},"places_count":0}}"""
}
