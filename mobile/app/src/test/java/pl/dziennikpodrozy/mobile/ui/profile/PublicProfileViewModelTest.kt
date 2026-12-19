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
import java.io.IOException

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
    @Test
    fun `view model loads next page of public trips`() =
        runTest(dispatcher.scheduler) {

            val requestedPages = mutableListOf<String?>()

            val client = client { request ->
                when (request.url.encodedPath) {
                    "/api/v1/public/users/1" -> respond(
                        """{"data":{"id":1,"name":"Jan Kowalski"}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/trips" -> {
                        val page = request.url.parameters["page"]
                        requestedPages.add(page)

                        when (page) {
                            "1" -> respond(
                                """
                            {
                                "data":[
                                    {"id":10,"name":"Berlin","start_date":"2026-06-01"}
                                ],
                                "meta":{"current_page":1,"last_page":2}
                            }
                            """.trimIndent(),
                                headers = jsonHeaders
                            )

                            "2" -> respond(
                                """
                            {
                                "data":[
                                    {"id":11,"name":"Praga","start_date":"2026-07-01"}
                                ],
                                "meta":{"current_page":2,"last_page":2}
                            }
                            """.trimIndent(),
                                headers = jsonHeaders
                            )

                            else -> error("Unexpected page: $page")
                        }
                    }

                    "/api/v1/public/users/1/stats" -> respond(
                        """{"data":{"trips_count":2,"countries":["DE","CZ"],"total_distance":800.0,"distance_by_transport":{"car":800.0},"places_count":5}}""",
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

                val initialState = viewModel.uiState.first { !it.isLoading }

                assertEquals(1, initialState.trips.size)
                assertEquals(1, initialState.currentPage)
                assertEquals(2, initialState.lastPage)
                assertEquals(true, initialState.hasMoreTrips)

                viewModel.loadMoreTrips()

                val finalState = viewModel.uiState.first {
                    !it.isLoadingMore
                }

                assertEquals(listOf("1", "2"), requestedPages)
                assertEquals(2, finalState.trips.size)
                assertEquals("Berlin", finalState.trips[0].name)
                assertEquals("Praga", finalState.trips[1].name)
                assertEquals(2, finalState.currentPage)
                assertEquals(false, finalState.hasMoreTrips)
                assertEquals(false, finalState.isLoadingMore)
                assertNull(finalState.loadMoreErrorMessage)
            }
        }
    @Test
    fun `view model preserves trips when loading next page fails`() =
        runTest(dispatcher.scheduler) {

            var tripsRequestCount = 0

            val client = client { request ->
                when (request.url.encodedPath) {
                    "/api/v1/public/users/1" -> respond(
                        """{"data":{"id":1,"name":"Jan Kowalski"}}""",
                        headers = jsonHeaders
                    )

                    "/api/v1/public/users/1/trips" -> {
                        tripsRequestCount++

                        if (tripsRequestCount == 1) {
                            respond(
                                """
                            {
                                "data":[
                                    {"id":10,"name":"Berlin","start_date":"2026-06-01"}
                                ],
                                "meta":{"current_page":1,"last_page":2}
                            }
                            """.trimIndent(),
                                headers = jsonHeaders
                            )
                        } else {
                            respond(
                                """{"message":"Server error"}""",
                                status = HttpStatusCode.InternalServerError,
                                headers = jsonHeaders
                            )
                        }
                    }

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

                val initialState = viewModel.uiState.first { !it.isLoading }

                assertEquals(1, initialState.trips.size)

                viewModel.loadMoreTrips()

                val finalState = viewModel.uiState.first {
                    !it.isLoadingMore
                }

                assertEquals(1, finalState.trips.size)
                assertEquals("Berlin", finalState.trips.first().name)
                assertEquals(false, finalState.isLoadingMore)
                assertNotNull(finalState.loadMoreErrorMessage)
                assertEquals(1, finalState.currentPage)
                assertEquals(true, finalState.hasMoreTrips)
            }
        }
    @Test
    fun `view model retries loading profile after network error`() =
        runTest(dispatcher.scheduler) {

            var profileRequestCount = 0

            val client = client { request ->
                when (request.url.encodedPath) {
                    "/api/v1/public/users/1" -> {
                        profileRequestCount++

                        if (profileRequestCount == 1) {
                            throw IOException("Brak połączenia z internetem")
                        }

                        respond(
                            """{"data":{"id":1,"name":"Jan Kowalski"}}""",
                            headers = jsonHeaders
                        )
                    }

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

                val errorState = viewModel.uiState.first {
                    !it.isLoading
                }

                assertNotNull(errorState.errorMessage)
                assertNull(errorState.profile)

                viewModel.retry()

                val successState = viewModel.uiState.first {
                    !it.isLoading && it.profile != null
                }

                assertNull(successState.errorMessage)
                assertEquals("Jan Kowalski", successState.profile?.name)
                assertEquals(2, profileRequestCount)
                assertEquals(false, successState.isLoading)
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