package pl.dziennikpodrozy.mobile.ui.profile

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.PublicProfileRepository
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalCoroutinesApi::class)
class PublicProfileViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val jsonHeaders = headersOf(
        HttpHeaders.ContentType,
        "application/json"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `view model loads public profile trips and statistics`() =
        runTest {

            val requestedPaths = mutableListOf<String>()

            val client = client { request ->
                requestedPaths.add(request.url.encodedPath)
                when (request.url.encodedPath) {
                    "/api/v1/public/users/1" -> respond(
                        """{"data":{"id":1,"name":"Jan Kowalski","first_name":"Jan","last_name":"Kowalski","city":"Legnica"}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/trips" -> respond(
                        """{"data":[{"id":10,"name":"Podróż do Berlina","start_date":"2026-06-01","end_date":"2026-06-05","description":"Wyjazd"}],"meta":{"current_page":1,"last_page":1}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/stats" -> respond(
                        """{"data":{"trips_count":1,"countries":["DE"],"total_distance":500.0,"distance_by_transport":{"car":500.0},"places_count":3}}""",
                        headers = jsonHeaders
                    )

                    else -> error("Unexpected endpoint: ${request.url.encodedPath}")
                }
            }

            client.use {
                val repository = PublicProfileRepository(
                    it,
                    ApiConfig("https://example.test/api/v1")
                )

                val viewModel = PublicProfileViewModel(1, repository)

                val state = viewModel.uiState.first { !it.isLoading }

                println("REQUESTED PATHS: $requestedPaths")
                println("VIEW MODEL STATE: $state")

                assertEquals(false, state.isLoading)
                assertNull(state.errorMessage)

                assertNotNull(state.profile)
                assertEquals("Jan Kowalski", state.profile?.name)

                assertEquals(1, state.trips.size)
                assertEquals("Podróż do Berlina", state.trips.first().name)

                assertNotNull(state.stats)
                assertEquals(1, state.stats?.tripsCount)
                assertEquals(listOf("DE"), state.stats?.countries)
            }
        }

    @Test
    fun `view model accepts empty public trips`() =
        runTest(dispatcher.scheduler) {

            val client = client { request ->
                when (request.url.encodedPath) {
                    "/api/v1/public/users/1" -> respond(
                        """{"data":{"id":1,"name":"Jan Kowalski"}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/trips" -> respond(
                        """{"data":[],"meta":{"current_page":1,"last_page":1}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/stats" -> respond(
                        """{"data":{"trips_count":0,"countries":[],"total_distance":0,"distance_by_transport":{},"places_count":0}}""",
                        headers = jsonHeaders
                    )

                    else -> error("Unexpected endpoint: ${request.url.encodedPath}")
                }
            }

            client.use {
                val repository = PublicProfileRepository(
                    it,
                    ApiConfig("https://example.test/api/v1")
                )

                val viewModel = PublicProfileViewModel(1, repository)

                val state = viewModel.uiState.first { !it.isLoading }

                assertEquals(false, state.isLoading)
                assertNull(state.errorMessage)
                assertEquals(emptyList<Any>(), state.trips)
                assertEquals(0, state.stats?.tripsCount)
            }
        }

    private fun client(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = HttpClient(MockEngine(handler)) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            )
        }
    }
}