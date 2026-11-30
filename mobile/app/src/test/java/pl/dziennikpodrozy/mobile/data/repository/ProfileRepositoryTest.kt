package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class ProfileRepositoryTest {

    private class FakeSessionStore : SessionStore {
        override val isAuthenticated: StateFlow<Boolean> =
            MutableStateFlow(true).asStateFlow()

        override fun saveSession(token: String) = Unit
        override fun getToken(): String = "test-token"
        override fun hasActiveSession(): Boolean = true
        override fun clearSession() = Unit
    }

    @Test
    fun `getProfile sends bearer token and returns user`() = runTest {
        var capturedPath = ""
        var capturedAuthHeader: String? = null

        val client = HttpClient(MockEngine { request ->
            capturedPath = request.url.encodedPath
            capturedAuthHeader = request.headers[HttpHeaders.Authorization]

            respond(
                content = """
                    {
                        "data": {
                            "id": 1,
                            "name": "Jan",
                            "email": "jan@example.com",
                            "first_name": "Jan",
                            "last_name": "Kowalski",
                            "city": "Legnica",
                            "birth_date": "1994-05-10",
                            "avatar_path": "1.png",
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
                """.trimIndent(),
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
            val repository = repository(client)
            val profile = repository.getProfile()

            assertEquals("/api/v1/me", capturedPath)
            assertEquals("Bearer test-token", capturedAuthHeader)
            assertEquals(1, profile.id)
            assertEquals("jan@example.com", profile.email)
            assertEquals("Legnica", profile.city)
            assertEquals(false, profile.privacy_settings["email"])
        } finally {
            client.close()
        }
    }

    @Test
    fun `updateProfile sends patch and allows clearing nullable field`() = runTest {
        var capturedPath = ""
        var capturedMethod = ""
        var capturedAuthHeader: String? = null
        var capturedBody = ""

        val client = HttpClient(MockEngine { request ->
            capturedPath = request.url.encodedPath
            capturedMethod = request.method.value
            capturedAuthHeader = request.headers[HttpHeaders.Authorization]
            capturedBody = (request.body as? TextContent)?.text.orEmpty()

            respond(
                content = """
                    {
                        "data": {
                            "id": 1,
                            "name": "Jan",
                            "email": "jan@example.com",
                            "first_name": "Jan",
                            "last_name": "Kowalski",
                            "city": null,
                            "birth_date": null,
                            "avatar_path": "2.png",
                            "profile_visibility": "private",
                            "privacy_settings": {}
                        }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString()
                )
            )
        }) {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                })
            }
        }

        try {
            val repository = repository(client)
            val profile = repository.updateProfile(
                UpdateProfileRequestDto(
                    city = JsonNull,
                    avatar_path = "2.png",
                    profile_visibility = "private"
                )
            )

            assertEquals("/api/v1/me", capturedPath)
            assertEquals("PATCH", capturedMethod)
            assertEquals("Bearer test-token", capturedAuthHeader)
            assertTrue(capturedBody.contains(""""city":null"""))
            assertTrue(capturedBody.contains(""""avatar_path":"2.png""""))
            assertEquals(null, profile.city)
            assertEquals("2.png", profile.avatar_path)
            assertEquals("private", profile.profile_visibility)
        } finally {
            client.close()
        }
    }

    @Test
    fun `getProfile with unauthorized response throws ApiException`() = runTest {
        val client = HttpClient(MockEngine {
            respond(
                content = """{"message":"Unauthenticated."}""",
                status = HttpStatusCode.Unauthorized,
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
            val repository = repository(client)

            try {
                repository.getProfile()
                throw AssertionError("Expected API exception")
            } catch (exception: ApiException) {
                assertEquals(401, exception.statusCode)
            }
        } finally {
            client.close()
        }
    }

    private fun repository(client: HttpClient) = ProfileRepository(
        client = client,
        apiConfig = ApiConfig("https://example.test/api/v1"),
        sessionStore = FakeSessionStore()
    )
}
