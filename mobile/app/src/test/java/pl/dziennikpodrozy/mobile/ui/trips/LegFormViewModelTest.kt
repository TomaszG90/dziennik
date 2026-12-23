package pl.dziennikpodrozy.mobile.ui.trips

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.LegRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class LegFormViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val config = ApiConfig("https://example.test/api/v1")
    private val sessionStore = object : SessionStore {
        override val isAuthenticated = MutableStateFlow(true)
        override fun getToken() = "test-token"
        override fun hasActiveSession() = true
        override fun saveSession(token: String) = Unit
        override fun clearSession() = Unit
    }
    private val placesResponse = """
        {"data":[
            {"id":4,"trip_id":10,"name":"Kraków","latitude":"50","longitude":"20","position":1},
            {"id":7,"trip_id":10,"name":"Warszawa","latitude":"52","longitude":"21","position":2}
        ]}
    """.trimIndent()
    private val legResponse = """
        {"data":{"id":3,"trip_id":10,"from_place_id":4,"to_place_id":7,"transport":"train","position":1}}
    """.trimIndent()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `rejects foreign or equal points while defaulting transport`() = runTest {
        client { error("Invalid values must not be sent") }.use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }

            viewModel.selectFrom(999)
            viewModel.selectTo(4)
            viewModel.save()
            assertEquals(setOf("from_place_id"), viewModel.uiState.value.fieldErrors.keys)

            viewModel.selectFrom(4)
            viewModel.save()
            assertFalse(viewModel.uiState.value.isSaving)
            assertEquals(setOf("to_place_id"), viewModel.uiState.value.fieldErrors.keys)
        }
    }

    @Test
    fun `new leg defaults to other transport`() = runTest {
        client { request ->
            val expected = """{"from_place_id":4,"to_place_id":7,"transport":"other"}"""
            assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement((request.body as TextContent).text))
            legResponse to HttpStatusCode.Created
        }.use {
            val viewModel = viewModel(it)
            assertEquals(LegTransport.Other, viewModel.uiState.first { !it.isLoading }.transport)
            viewModel.selectFrom(4)
            viewModel.selectTo(7)
            viewModel.save()
            assertTrue(viewModel.uiState.first { !it.isSaving }.isSaved)
        }
    }

    @Test
    fun `creates a leg with the chosen points and transport`() = runTest {
        client { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v1/trips/10/legs", request.url.encodedPath)
            val expected = """{"from_place_id":4,"to_place_id":7,"transport":"train"}"""
            assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement((request.body as TextContent).text))
            legResponse to HttpStatusCode.Created
        }.use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }
            viewModel.selectFrom(4)
            viewModel.selectTo(7)
            viewModel.selectTransport(LegTransport.Train)
            viewModel.save()
            assertTrue(viewModel.uiState.first { !it.isSaving }.isSaved)
        }
    }

    @Test
    fun `edit preloads selections and preserves them after server validation fails`() = runTest {
        client { request ->
            assertEquals("/api/v1/trips/10/legs/3", request.url.encodedPath)
            when (request.method) {
                HttpMethod.Get -> legResponse to HttpStatusCode.OK
                HttpMethod.Patch -> {
                    val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    assertEquals("\"car\"", body["transport"].toString())
                    """{"message":"Invalid data","errors":{"to_place_id":["Wybierz inny punkt."]}}""" to
                        HttpStatusCode.UnprocessableEntity
                }
                else -> error("Unexpected method: ${request.method}")
            }
        }.use {
            val viewModel = viewModel(it, legId = 3)
            val loaded = viewModel.uiState.first { !it.isLoading }
            assertEquals(4, loaded.fromPlaceId)
            assertEquals(7, loaded.toPlaceId)
            assertEquals(LegTransport.Train, loaded.transport)

            viewModel.selectTransport(LegTransport.Car)
            viewModel.save()
            val failed = viewModel.uiState.first { !it.isSaving }
            assertFalse(failed.isSaved)
            assertEquals(7, failed.toPlaceId)
            assertEquals(LegTransport.Car, failed.transport)
            assertEquals("Wybierz inny punkt.", failed.fieldErrors["to_place_id"])
        }
    }

    private fun client(response: (HttpRequestData) -> Pair<String, HttpStatusCode>): HttpClient =
        HttpClient(MockEngine { request ->
            val (body, status) = if (request.url.encodedPath == "/api/v1/trips/10/places") {
                placesResponse to HttpStatusCode.OK
            } else {
                response(request)
            }
            respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }) {
            install(ContentNegotiation) { json(Json { explicitNulls = false }) }
        }

    private fun viewModel(client: HttpClient, legId: Int? = null) = LegFormViewModel(
        10,
        legId,
        PlaceRepository(client, config, sessionStore),
        LegRepository(client, config, sessionStore)
    )
}
