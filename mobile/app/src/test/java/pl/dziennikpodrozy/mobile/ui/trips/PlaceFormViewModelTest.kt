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
import pl.dziennikpodrozy.mobile.data.repository.GeocodingRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceFormViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val config = ApiConfig("https://example.test/api/v1")
    private val sessionStore = object : SessionStore {
        override val isAuthenticated = MutableStateFlow(true)
        override fun getToken() = "test-token"
        override fun hasActiveSession() = true
        override fun saveSession(token: String) = Unit
        override fun clearSession() = Unit
    }
    private val placeResponse = """
        {"data":{"id":3,"trip_id":10,"name":"Wiedeń","latitude":"48.21",
        "longitude":"16.37","position":1,"country_code":"AT"}}
    """.trimIndent()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `invalid values keep the form open and show field errors`() = runTest {
        client { error("Invalid values must not be sent") }.use {
            val viewModel = viewModel(it)
            viewModel.changeField(PlaceField.Latitude, "91")
            viewModel.changeField(PlaceField.Longitude, "NaN")
            viewModel.changeField(PlaceField.CountryCode, "POL")
            viewModel.savePlace()

            val state = viewModel.uiState.value
            assertFalse(state.isSaving)
            assertEquals(setOf("name", "latitude", "longitude", "country_code"), state.fieldErrors.keys)
        }
    }

    @Test
    fun `create supports signed coordinates with a comma separator`() = runTest {
        client { request ->
            assertEquals("/api/v1/trips/10/places", request.url.encodedPath)
            when (request.method) {
                HttpMethod.Get -> """{"data":[]}""" to HttpStatusCode.OK
                HttpMethod.Post -> {
                    val expected = """{"name":"Lima","latitude":-12.05,"longitude":-77.04,"country_code":"PE"}"""
                    assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement((request.body as TextContent).text))
                    placeResponse to HttpStatusCode.Created
                }
                else -> error("Unexpected method: ${request.method}")
            }
        }.use {
            val viewModel = viewModel(it)
            viewModel.changeField(PlaceField.Name, " Lima ")
            viewModel.changeField(PlaceField.Latitude, "-12,05")
            viewModel.changeField(PlaceField.Longitude, "-77,04")
            viewModel.changeField(PlaceField.CountryCode, "pe")
            viewModel.savePlace()

            assertTrue(viewModel.uiState.first { !it.isSaving }.isSaved)
        }
    }

    @Test
    fun `geocoding results fill the manual place fields`() = runTest {
        val response = """
            {"data":[{"name":"Wiedeń","latitude":48.2082,"longitude":16.3738,"country":"Austria","country_code":"at"}]}
        """.trimIndent()
        client { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/api/v1/geocode", request.url.encodedPath)
            assertEquals("Wien", request.url.parameters["q"])
            response to HttpStatusCode.OK
        }.use {
            val results = GeocodingRepository(it, config).searchPlaces("Wien")
            assertEquals("Wiedeń", results.single().name)

            val viewModel = viewModel(it)
            viewModel.selectSearchResult(results.single())
            val selected = viewModel.uiState.value
            assertEquals("Wiedeń", selected.values[PlaceField.Name])
            assertEquals("48.2082", selected.values[PlaceField.Latitude])
            assertEquals("16.3738", selected.values[PlaceField.Longitude])
            assertEquals("AT", selected.values[PlaceField.CountryCode])
        }
    }

    @Test
    fun `new place creates a default leg and retries it without duplicating the place`() = runTest {
        var placeCreates = 0
        var legCreates = 0
        val existingPlaces = """
            {"data":[{"id":2,"trip_id":10,"name":"Praga","latitude":"50.08","longitude":"14.42","position":1}]}
        """.trimIndent()
        val expectedLeg = """{"from_place_id":2,"to_place_id":3,"transport":"other"}"""
        val createdLeg = """
            {"data":{"id":7,"trip_id":10,"from_place_id":2,"to_place_id":3,"transport":"other","position":1}}
        """.trimIndent()

        client { request ->
            when (request.url.encodedPath) {
                "/api/v1/trips/10/places" -> when (request.method) {
                    HttpMethod.Get -> existingPlaces to HttpStatusCode.OK
                    HttpMethod.Post -> {
                        placeCreates++
                        placeResponse to HttpStatusCode.Created
                    }
                    else -> error("Unexpected method: ${request.method}")
                }
                "/api/v1/trips/10/legs" -> when (request.method) {
                    HttpMethod.Get -> """{"data":[]}""" to HttpStatusCode.OK
                    HttpMethod.Post -> {
                        legCreates++
                        assertEquals(
                            Json.parseToJsonElement(expectedLeg),
                            Json.parseToJsonElement((request.body as TextContent).text)
                        )
                        if (legCreates == 1) {
                            """{"message":"Błąd serwera"}""" to HttpStatusCode.ServiceUnavailable
                        } else {
                            createdLeg to HttpStatusCode.Created
                        }
                    }
                    else -> error("Unexpected method: ${request.method}")
                }
                else -> error("Unexpected request: ${request.url}")
            }
        }.use {
            val viewModel = viewModel(it)
            viewModel.changeField(PlaceField.Name, "Lima")
            viewModel.changeField(PlaceField.Latitude, "-12.05")
            viewModel.changeField(PlaceField.Longitude, "-77.04")
            viewModel.savePlace()

            val partialFailure = viewModel.uiState.first { !it.isSaving }
            assertFalse(partialFailure.isSaved)
            assertTrue(partialFailure.isPlaceCreated)
            assertTrue(partialFailure.saveError.orEmpty().contains("Miejsce zostało dodane"))

            viewModel.savePlace()
            val saved = viewModel.uiState.first { !it.isSaving }
            assertTrue(saved.isSaved)
            assertEquals(1, placeCreates)
            assertEquals(2, legCreates)
        }
    }

    @Test
    fun `edit preloads values and preserves input on validation error`() = runTest {
        client { request ->
            assertEquals("/api/v1/trips/10/places/3", request.url.encodedPath)
            when (request.method) {
                HttpMethod.Get -> placeResponse to HttpStatusCode.OK
                HttpMethod.Patch -> {
                    val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    assertEquals("null", body["country_code"].toString())
                    """{"message":"Invalid data","errors":{"name":["Błąd nazwy"]}}""" to
                        HttpStatusCode.UnprocessableEntity
                }
                else -> error("Unexpected method: ${request.method}")
            }
        }.use {
            val viewModel = viewModel(it, placeId = 3)
            val loaded = viewModel.uiState.first { !it.isLoading }
            assertEquals("Wiedeń", loaded.values[PlaceField.Name])
            assertEquals("AT", loaded.values[PlaceField.CountryCode])

            viewModel.changeField(PlaceField.Name, "Nowa nazwa")
            viewModel.changeField(PlaceField.CountryCode, "")
            viewModel.savePlace()

            val failed = viewModel.uiState.first { !it.isSaving }
            assertFalse(failed.isSaved)
            assertEquals("Nowa nazwa", failed.values[PlaceField.Name])
            assertEquals("Błąd nazwy", failed.fieldErrors["name"])
        }
    }

    private fun client(response: (HttpRequestData) -> Pair<String, HttpStatusCode>): HttpClient =
        HttpClient(MockEngine { request ->
            val (body, status) = response(request)
            respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }) {
            install(ContentNegotiation) { json(Json { explicitNulls = false }) }
        }

    private fun viewModel(client: HttpClient, placeId: Int? = null) = PlaceFormViewModel(
        10,
        placeId,
        PlaceRepository(client, config, sessionStore),
        pl.dziennikpodrozy.mobile.data.repository.LegRepository(client, config, sessionStore),
        GeocodingRepository(client, config)
    )
}
