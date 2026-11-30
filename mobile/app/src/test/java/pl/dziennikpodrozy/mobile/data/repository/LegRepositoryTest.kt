package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.CreateLegRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateLegRequestDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class LegRepositoryTest {
    private val sessionStore = object : SessionStore {
        override val isAuthenticated = MutableStateFlow(true)
        override fun saveSession(token: String) = Unit
        override fun getToken() = "test-token"
        override fun hasActiveSession() = true
        override fun clearSession() = Unit
    }

    private val legsPath = "/api/v1/trips/10/legs"
    private val leg = """
        {
            "id": 3,
            "trip_id": 10,
            "from_place_id": 4,
            "to_place_id": 7,
            "transport": "train",
            "distance": "250.50",
            "geometry": {"type": "LineString", "coordinates": [[17.0, 51.1], [18.0, 52.0]]},
            "position": 1
        }
    """.trimIndent()
    private val legResponse = """{"data":$leg}"""

    @Test
    fun `list legs decodes distance and geometry from the API`() = runTest {
        client(HttpMethod.Get, legsPath, """{"data":[$leg]}""").use {
            val result = repository(it).getLegs(10).single()
            assertEquals(10, result.tripId)
            assertEquals(4, result.fromPlaceId)
            assertEquals(7, result.toPlaceId)
            assertEquals("250.50", result.distance)
            assertEquals(listOf(17.0, 51.1), result.geometry?.coordinates?.first())
        }
    }

    @Test
    fun `get leg accepts null distance and geometry`() = runTest {
        val body = legResponse
            .replace("\"250.50\"", "null")
            .replace("""{"type": "LineString", "coordinates": [[17.0, 51.1], [18.0, 52.0]]}""", "null")
        client(HttpMethod.Get, "$legsPath/3", body).use {
            val result = repository(it).getLeg(10, 3)
            assertEquals(3, result.id)
            assertEquals(null, result.distance)
            assertEquals(null, result.geometry)
        }
    }

    @Test
    fun `create leg sends place IDs and transport`() = runTest {
        client(HttpMethod.Post, legsPath, legResponse, HttpStatusCode.Created) {
            assertJsonBody(it, """{"from_place_id":4,"to_place_id":7,"transport":"train"}""")
        }.use {
            val result = repository(it).createLeg(10, CreateLegRequestDto(4, 7, LegTransport.Train))
            assertEquals(3, result.id)
        }
    }

    @Test
    fun `update leg sends only changed fields`() = runTest {
        client(HttpMethod.Patch, "$legsPath/3", legResponse.replace("train", "walking")) {
            assertJsonBody(it, """{"transport":"walking"}""")
        }.use {
            val result = repository(it).updateLeg(10, 3, UpdateLegRequestDto(transport = LegTransport.Walking))
            assertEquals("walking", result.transport)
        }
    }

    @Test
    fun `delete leg accepts an empty 204 response`() = runTest {
        client(HttpMethod.Delete, "$legsPath/3", "", HttpStatusCode.NoContent).use {
            repository(it).deleteLeg(10, 3)
        }
    }

    @Test
    fun `validation response preserves point errors`() = runTest {
        val body = """{"message":"Invalid data","errors":{"to_place_id":["Choose a different point"]}}"""
        client(HttpMethod.Post, legsPath, body, HttpStatusCode.UnprocessableEntity).use {
            try {
                repository(it).createLeg(10, CreateLegRequestDto(4, 4, LegTransport.Train))
                throw AssertionError("Expected validation exception")
            } catch (exception: ApiException.Validation) {
                assertEquals(422, exception.statusCode)
                assertEquals(listOf("Choose a different point"), exception.fieldErrors["to_place_id"])
            }
        }
    }

    private fun client(
        method: HttpMethod,
        path: String,
        responseBody: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        checkRequest: (HttpRequestData) -> Unit = {}
    ): HttpClient = HttpClient(MockEngine { request ->
        assertEquals(method, request.method)
        assertEquals(path, request.url.encodedPath)
        assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
        checkRequest(request)
        respond(responseBody, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
    }) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            })
        }
    }

    private fun assertJsonBody(request: HttpRequestData, expected: String) {
        val body = request.body as TextContent
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(body.text))
    }

    private fun repository(client: HttpClient) =
        LegRepository(client, ApiConfig("https://example.test/api/v1"), sessionStore)
}
