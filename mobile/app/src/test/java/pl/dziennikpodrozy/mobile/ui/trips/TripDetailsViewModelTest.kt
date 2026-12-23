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
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.local.TripPhotoLinksStore
import pl.dziennikpodrozy.mobile.data.repository.LegRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import pl.dziennikpodrozy.mobile.data.session.SessionStore

@OptIn(ExperimentalCoroutinesApi::class)
class TripDetailsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val config = ApiConfig("https://example.test/api/v1")
    private val sessionStore = object : SessionStore {
        override val isAuthenticated = MutableStateFlow(true)
        override fun saveSession(token: String) = Unit
        override fun getToken() = "test-token"
        override fun hasActiveSession() = true
        override fun clearSession() = Unit
    }
    private val tripResponse = """{"data":{"id":10,"name":"Austria","start_date":"2026-10-29"}}"""
    private val initialOrder = placesResponse(3, 8, 12)
    private val legs = """
        {"data":[
            {"id":22,"trip_id":10,"from_place_id":8,"to_place_id":12,"transport":"car","position":2},
            {"id":21,"trip_id":10,"from_place_id":3,"to_place_id":8,"transport":"train","distance":"250.5","position":1}
        ]}
    """.trimIndent()
    private val photoLinksByTrip = mutableMapOf<Int, List<String>>()
    private val photoLinksStore = object : TripPhotoLinksStore {
        override fun getPhotoLinks(tripId: Int) = photoLinksByTrip[tripId].orEmpty()
        override fun savePhotoLinks(tripId: Int, links: List<String>) {
            photoLinksByTrip[tripId] = links
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `coordinate formatting uses two decimals and hemisphere markers`() {
        assertEquals("12,35°S", formatCoordinateWithDirection("-12.347", "N", "S"))
        assertEquals("77,05°W", formatCoordinateWithDirection("-77.046", "E", "W"))
        assertEquals("12,35°N", formatCoordinateWithDirection("12.347", "N", "S"))
        assertEquals("77,05°E", formatCoordinateWithDirection("77.046", "E", "W"))
        assertEquals("12,35°S", formatCoordinateWithDirection(-12.347, "N", "S"))
        assertEquals("77,05°W", formatCoordinateWithDirection(-77.046, "E", "W"))
    }

    @Test
    fun `photo links normalize host, scheme and root path`() {
        assertEquals("https://photos.example/", normalizePhotoLink("HTTPS://PHOTOS.EXAMPLE"))
        assertEquals("https://www.photos.example/", normalizePhotoLink("www.photos.example"))
    }

    @Test
    fun `photo links load from local storage and add remove with URL validation`() = runTest {
        photoLinksByTrip[10] = listOf("https://photos.example/old-album")
        client(placesResponse = { """{"data":[]}""" to HttpStatusCode.OK }).use {
            val viewModel = viewModel(it)
            val loaded = viewModel.uiState.first { !it.isLoading }
            assertEquals(listOf("https://photos.example/old-album"), loaded.photoLinks)

            assertTrue(viewModel.addPhotoLink("www.flickr.com/album"))
            assertEquals(
                listOf("https://photos.example/old-album", "https://www.flickr.com/album"),
                photoLinksByTrip[10]
            )
            assertFalse(viewModel.addPhotoLink("https://www.flickr.com/album"))
            assertEquals("Ten link jest już dodany.", viewModel.uiState.value.photoLinkError)
            assertFalse(viewModel.addPhotoLink("javascript:alert(1)"))
            assertTrue(viewModel.uiState.value.photoLinkError.orEmpty().contains("poprawny link"))

            viewModel.removePhotoLink("https://www.flickr.com/album")
            assertEquals(listOf("https://photos.example/old-album"), viewModel.uiState.value.photoLinks)
            assertEquals(listOf("https://photos.example/old-album"), photoLinksByTrip[10])
        }
    }

    @Test
    fun `loads trip and sorts places by position`() = runTest {
        val places = """
            {"data":[
                {"id":8,"trip_id":10,"name":"Graz","latitude":"47.07","longitude":"15.44","position":2},
                {"id":3,"trip_id":10,"name":"Wiedeń","latitude":"48.21","longitude":"16.37","position":1}
            ]}
        """.trimIndent()
        client { places to HttpStatusCode.OK }.use {
            val viewModel = viewModel(it)
            assertTrue(viewModel.uiState.value.isLoading)
            val state = viewModel.uiState.first { !it.isLoading }
            assertFalse(state.isLoading)
            assertEquals("Austria", state.trip?.name)
            assertEquals(listOf(3, 8), state.places.map { place -> place.id })
        }
    }

    @Test
    fun `empty places keeps the trip visible`() = runTest {
        client { """{"data":[]}""" to HttpStatusCode.OK }.use {
            val viewModel = viewModel(it)
            val state = viewModel.uiState.first { !it.isLoading }
            assertFalse(state.isLoading)
            assertEquals(10, state.trip?.id)
            assertTrue(state.places.isEmpty())
            assertNull(state.errorMessage)
        }
    }

    @Test
    fun `failed places request can be retried`() = runTest {
        var requestCount = 0
        client {
            requestCount++
            if (requestCount == 1) {
                """{"message":"Brak dostępu."}""" to HttpStatusCode.Forbidden
            } else {
                """{"data":[]}""" to HttpStatusCode.OK
            }
        }.use {
            val viewModel = viewModel(it)
            val failedState = viewModel.uiState.first { !it.isLoading }
            assertEquals("Brak dostępu.", failedState.errorMessage)

            viewModel.loadDetails()
            assertTrue(viewModel.uiState.value.isLoading)
            assertNull(viewModel.uiState.value.errorMessage)
            val loadedState = viewModel.uiState.first { !it.isLoading }
            assertEquals(10, loadedState.trip?.id)
        }
    }

    @Test
    fun `connection failure shows a message about network access`() = runTest {
        client { throw IOException("Network unavailable") }.use {
            val viewModel = viewModel(it)
            val state = viewModel.uiState.first { !it.isLoading }
            assertFalse(state.isLoading)
            assertTrue(state.errorMessage.orEmpty().contains("Sprawdź połączenie z internetem"))
        }
    }

    @Test
    fun `delete removes place only after a successful response`() = runTest {
        var attempt = 0
        val places = """
            {"data":[{"id":3,"trip_id":10,"name":"Wiedeń","latitude":"48.21","longitude":"16.37","position":1}]}
        """.trimIndent()
        client(
            deleteResponse = {
                attempt++
                if (attempt == 1) {
                    """{"message":"Brak dostępu."}""" to HttpStatusCode.Forbidden
                } else {
                    "" to HttpStatusCode.NoContent
                }
            },
            placesResponse = { places to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }
            viewModel.deletePlace(3)
            val failed = viewModel.uiState.first { it.deletingPlaceId == null }
            assertEquals("Brak dostępu.", failed.deleteError)
            assertEquals(3, failed.places.single().id)

            viewModel.clearDeleteError()
            viewModel.deletePlace(3)
            val deleted = viewModel.uiState.first { it.deletingPlaceId == null }
            assertTrue(deleted.places.isEmpty())
            assertNull(deleted.deleteError)
        }
    }

    @Test
    fun `moving either direction sends all place IDs and applies the saved order`() = runTest {
        val requestedOrders = mutableListOf<String>()
        client(
            reorderResponse = { request ->
                requestedOrders += (request.body as TextContent).text
                val body = if (requestedOrders.size == 1) placesResponse(8, 3, 12) else initialOrder
                body to HttpStatusCode.OK
            },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }

            viewModel.movePlaceDown(3)
            val pending = viewModel.uiState.value
            assertTrue(pending.isReordering)
            assertEquals(listOf(3, 8, 12), pending.places.map { place -> place.id })
            viewModel.movePlaceDown(3)
            val movedDown = viewModel.uiState.first { !it.isReordering }
            assertEquals(listOf(8, 3, 12), movedDown.places.map { place -> place.id })

            viewModel.movePlaceUp(3)
            val movedUp = viewModel.uiState.first { !it.isReordering }
            assertEquals(listOf(3, 8, 12), movedUp.places.map { place -> place.id })

            assertEquals(
                listOf("""{"place_ids":[8,3,12]}""", """{"place_ids":[3,8,12]}""")
                    .map(Json::parseToJsonElement),
                requestedOrders.map(Json::parseToJsonElement)
            )
        }
    }

    @Test
    fun `first and last place stay within the list boundaries`() = runTest {
        client { initialOrder to HttpStatusCode.OK }.use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }

            viewModel.movePlaceUp(3)
            viewModel.movePlaceDown(12)

            assertFalse(viewModel.uiState.value.isReordering)
            assertEquals(listOf(3, 8, 12), viewModel.uiState.value.places.map { place -> place.id })
        }
    }

    @Test
    fun `failed reorder keeps the saved order and exposes the error`() = runTest {
        client(
            reorderResponse = { """{"message":"Nie można zmienić kolejności."}""" to HttpStatusCode.UnprocessableEntity },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading }
            viewModel.movePlaceUp(8)

            val failed = viewModel.uiState.first { !it.isReordering }
            assertEquals(listOf(3, 8, 12), failed.places.map { place -> place.id })
            assertEquals("Nie można zmienić kolejności.", failed.reorderError)
            viewModel.clearReorderError()
            assertNull(viewModel.uiState.value.reorderError)
        }
    }

    @Test
    fun `loads ordered legs and reads guest access from trip details`() = runTest {
        client(
            tripBody = tripResponse.replace("\"id\":10", "\"id\":10,\"is_guest\":true"),
            legsResponse = { legs to HttpStatusCode.OK },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val state = viewModel(it).uiState.first { !it.isLoading && !it.isLoadingLegs }
            assertEquals(true, state.trip?.isGuest)
            assertEquals(listOf(21, 22), state.legs.map { leg -> leg.id })
            assertEquals("250.5", state.legs.first().distance)
        }
    }

    @Test
    fun `legs error preserves details and can be retried independently`() = runTest {
        var legsRequests = 0
        var placesRequests = 0
        client(
            legsResponse = {
                legsRequests++
                if (legsRequests == 1) throw IOException("Network unavailable")
                legs to HttpStatusCode.OK
            },
            placesResponse = {
                placesRequests++
                initialOrder to HttpStatusCode.OK
            }
        ).use {
            val viewModel = viewModel(it)
            val failed = viewModel.uiState.first { !it.isLoading && !it.isLoadingLegs }
            assertEquals("Austria", failed.trip?.name)
            assertEquals(listOf(3, 8, 12), failed.places.map { place -> place.id })
            assertTrue(failed.legsError.orEmpty().contains("Sprawdź połączenie"))
            assertNull(failed.errorMessage)

            viewModel.loadLegs()
            val retried = viewModel.uiState.first { !it.isLoadingLegs }
            assertEquals(listOf(21, 22), retried.legs.map { leg -> leg.id })
            assertNull(retried.legsError)
            assertEquals(1, placesRequests)
        }
    }

    @Test
    fun `failed leg deletion preserves the list and a successful retry removes the leg`() = runTest {
        var attempt = 0
        client(
            legsResponse = { legs to HttpStatusCode.OK },
            deleteLegResponse = {
                attempt++
                if (attempt == 1) {
                    """{"message":"Brak dostępu."}""" to HttpStatusCode.Forbidden
                } else {
                    "" to HttpStatusCode.NoContent
                }
            },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading && !it.isLoadingLegs }

            viewModel.deleteLeg(21)
            assertEquals(21, viewModel.uiState.value.deletingLegId)
            val failed = viewModel.uiState.first { it.deletingLegId == null }
            assertEquals(listOf(21, 22), failed.legs.map { leg -> leg.id })
            assertEquals("Brak dostępu.", failed.deleteLegError)

            viewModel.clearDeleteLegError()
            viewModel.deleteLeg(21)
            val deleted = viewModel.uiState.first { it.deletingLegId == null }
            assertEquals(listOf(22), deleted.legs.map { leg -> leg.id })
            assertNull(deleted.deleteLegError)
        }
    }

    @Test
    fun `guest cannot start a leg deletion`() = runTest {
        client(
            tripBody = tripResponse.replace("\"id\":10", "\"id\":10,\"is_guest\":true"),
            legsResponse = { legs to HttpStatusCode.OK },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading && !it.isLoadingLegs }
            viewModel.deleteLeg(21)
            assertNull(viewModel.uiState.value.deletingLegId)
            assertEquals(listOf(21, 22), viewModel.uiState.value.legs.map { leg -> leg.id })
        }
    }

    @Test
    fun `guest cannot delete or reorder places`() = runTest {
        client(
            tripBody = tripResponse.replace("\"id\":10", "\"id\":10,\"is_guest\":true"),
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            viewModel.uiState.first { !it.isLoading && !it.isLoadingLegs }

            viewModel.deletePlace(3)
            viewModel.movePlaceDown(3)

            val state = viewModel.uiState.value
            assertFalse(state.isChangingPlaces)
            assertEquals(listOf(3, 8, 12), state.places.map { place -> place.id })
        }
    }

    @Test
    fun `deleting a place refreshes legs removed by the server`() = runTest {
        var placeDeleted = false
        client(
            deleteResponse = {
                placeDeleted = true
                "" to HttpStatusCode.NoContent
            },
            legsResponse = {
                val body = if (placeDeleted) {
                    """{"data":[{"id":22,"trip_id":10,"from_place_id":8,"to_place_id":12,"transport":"car","position":2}]}"""
                } else legs
                body to HttpStatusCode.OK
            },
            placesResponse = { initialOrder to HttpStatusCode.OK }
        ).use {
            val viewModel = viewModel(it)
            val loaded = viewModel.uiState.first { !it.isLoading && !it.isLoadingLegs }
            assertEquals(listOf(21, 22), loaded.legs.map { leg -> leg.id })

            viewModel.deletePlace(3)
            val refreshed = viewModel.uiState.first { state ->
                !state.isLoadingLegs && state.places.none { it.id == 3 } && state.legs.none { it.id == 21 }
            }
            assertEquals(listOf(22), refreshed.legs.map { leg -> leg.id })
        }
    }

    private fun placesResponse(vararg ids: Int): String {
        val places = ids.mapIndexed { index, id ->
            """{"id":$id,"trip_id":10,"name":"Miejsce $id","latitude":"48","longitude":"16","position":${index + 1}}"""
        }
        return """{"data":[${places.joinToString(",")}]}"""
    }

    private fun client(
        deleteResponse: () -> Pair<String, HttpStatusCode> = { error("Unexpected delete") },
        reorderResponse: (HttpRequestData) -> Pair<String, HttpStatusCode> = { error("Unexpected reorder") },
        tripBody: String = tripResponse,
        legsResponse: () -> Pair<String, HttpStatusCode> = { """{"data":[]}""" to HttpStatusCode.OK },
        deleteLegResponse: () -> Pair<String, HttpStatusCode> = { error("Unexpected leg delete") },
        placesResponse: () -> Pair<String, HttpStatusCode>
    ): HttpClient =
        HttpClient(MockEngine { request ->
            val (body, status) = when (request.url.encodedPath) {
                "/api/v1/trips/10" -> tripBody to HttpStatusCode.OK
                "/api/v1/trips/10/legs" -> legsResponse()
                "/api/v1/trips/10/legs/21" -> {
                    assertEquals(HttpMethod.Delete, request.method)
                    deleteLegResponse()
                }
                "/api/v1/trips/10/places" -> placesResponse()
                "/api/v1/trips/10/places/reorder" -> {
                    assertEquals(HttpMethod.Patch, request.method)
                    reorderResponse(request)
                }
                "/api/v1/trips/10/places/3" -> {
                    assertEquals(HttpMethod.Delete, request.method)
                    deleteResponse()
                }
                else -> error("Unexpected request: ${request.url}")
            }
            respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }) {
            install(ContentNegotiation) { json() }
        }

    private fun viewModel(client: HttpClient) = TripDetailsViewModel(
        tripId = 10,
        tripRepository = TripRepository(client, config, sessionStore),
        placeRepository = PlaceRepository(client, config, sessionStore),
        legRepository = LegRepository(client, config, sessionStore),
        photoLinksStore = photoLinksStore
    )
}
