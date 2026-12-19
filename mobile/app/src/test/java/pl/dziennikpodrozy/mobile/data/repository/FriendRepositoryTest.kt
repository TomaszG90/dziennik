package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class FriendRepositoryTest {

    private class FakeSessionStore : SessionStore {
        override val isAuthenticated = MutableStateFlow(false)

        override fun saveSession(token: String) {}
        override fun getToken(): String? = null
        override fun hasActiveSession(): Boolean = false
        override fun clearSession() {}
    }

    @Test
    fun `search public users sends query and returns results`() = runTest {
        var receivedSearch: String? = null

        val client = HttpClient(MockEngine { request ->
            receivedSearch = request.url.parameters["search"]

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
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        try {
            val repository = FriendRepository(
                client,
                ApiConfig("https://example.test/api/v1"),
                FakeSessionStore()
            )

            val users = repository.searchPublicUsers("Jan Kowalski")

            assertEquals("Jan Kowalski", receivedSearch)
            assertEquals(1, users.size)
            assertEquals(15, users.first().id)
            assertEquals("Legnica", users.first().city)
        } finally {
            client.close()
        }
    }

    @Test
    fun `search public users accepts empty results`() = runTest {
        val client = HttpClient(MockEngine {
            respond(
                content = """{"data":[],"meta":{"current_page":1,"last_page":1,"per_page":20,"total":0}}""",
                headers = headersOf(
                    HttpHeaders.ContentType,
                    "application/json"
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        try {
            val repository = FriendRepository(
                client,
                ApiConfig("https://example.test/api/v1"),
                FakeSessionStore()
            )

            val users = repository.searchPublicUsers("Nieistniejący")

            assertEquals(0, users.size)
        } finally {
            client.close()
        }
    }
}