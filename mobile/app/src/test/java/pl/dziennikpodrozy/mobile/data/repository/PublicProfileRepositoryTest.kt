package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig

class PublicProfileRepositoryTest {

    @Test
    fun `public endpoints return profile trips and stats without bearer token`() =
        runTest {
            val requests = mutableListOf<String>()

            val client = HttpClient(MockEngine { request ->
                requests.add(request.url.encodedPath)

                assertNull(request.headers[HttpHeaders.Authorization])

                val response = when (request.url.encodedPath) {
                    "/api/v1/public/users/7" -> """
                        {
                            "data": {
                                "id": 7,
                                "name": "Jan Kowalski",
                                "first_name": "Jan",
                                "last_name": "Kowalski",
                                "city": "Wrocław",
                                "birth_date": "1995-05-10",
                                "created_at": "2026-01-01T10:00:00Z"
                            }
                        }
                    """

                    "/api/v1/public/users/7/trips" -> """
                        {
                            "data": [
                                {
                                    "id": 10,
                                    "name": "Podróż do Włoch",
                                    "start_date": "2026-06-01",
                                    "end_date": "2026-06-10",
                                    "description": "Rzym"
                                }
                            ],
                            "meta": {
                                "current_page": 1,
                                "last_page": 1,
                                "per_page": 5,
                                "total": 1
                            }
                        }
                    """

                    "/api/v1/public/users/7/stats" -> """
                        {
                            "data": {
                                "trips_count": 3,
                                "countries": ["Polska", "Włochy"],
                                "total_distance": 1250.5,
                                "distance_by_transport": {
                                    "car": 1000.0,
                                    "train": 250.5
                                },
                                "places_count": 12
                            }
                        }
                    """

                    else -> error("Unexpected endpoint: ${request.url.encodedPath}")
                }

                respond(
                    content = response,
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

            try {
                val repository = PublicProfileRepository(
                    client = client,
                    apiConfig = ApiConfig("https://example.test/api/v1")
                )

                val profile = repository.getPublicProfile(7)
                val trips = repository.getPublicTrips(7)
                val stats = repository.getPublicStats(7)

                assertEquals(7, profile.id)
                assertEquals("Jan Kowalski", profile.name)
                assertEquals("Wrocław", profile.city)

                assertEquals(1, trips.data.size)
                assertEquals("Podróż do Włoch", trips.data.first().name)

                assertEquals(3, stats.tripsCount)
                assertEquals(2, stats.countries.size)
                assertEquals(1250.5, stats.totalDistance, 0.01)
                assertEquals(12, stats.placesCount)

                assertEquals(
                    listOf(
                        "/api/v1/public/users/7",
                        "/api/v1/public/users/7/trips",
                        "/api/v1/public/users/7/stats"
                    ),
                    requests
                )
            } finally {
                client.close()
            }
        }
}