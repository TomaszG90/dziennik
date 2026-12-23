package pl.dziennikpodrozy.mobile.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.CreateLegRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.CreatePlaceRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.GeocodeResultDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdatePlaceRequestDto
import pl.dziennikpodrozy.mobile.data.repository.GeocodingRepository
import pl.dziennikpodrozy.mobile.data.repository.LegRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository

internal enum class PlaceField(val apiKey: String, val label: String) {
    Name("name", "Nazwa miejsca"),
    Latitude("latitude", "Szerokość geograficzna"),
    Longitude("longitude", "Długość geograficzna"),
    CountryCode("country_code", "Kod kraju (opcjonalnie)")
}

internal data class PlaceFormUiState(
    val isEditing: Boolean,
    val values: Map<PlaceField, String> = emptyMap(),
    val isLoading: Boolean = isEditing,
    val loadError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isPlaceCreated: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val saveError: String? = null,
    val placeSearchQuery: String = "",
    val placeSearchResults: List<GeocodeResultDto> = emptyList(),
    val selectedPlace: GeocodeResultDto? = null,
    val isSearchingPlaces: Boolean = false,
    val hasSearchedPlaces: Boolean = false,
    val placeSearchError: String? = null
)

internal class PlaceFormViewModel(
    private val tripId: Int,
    private val placeId: Int?,
    private val repository: PlaceRepository,
    private val legRepository: LegRepository,
    private val geocodingRepository: GeocodingRepository
) : ViewModel() {
    private var placeSearchJob: Job? = null
    private var placeSearchGeneration = 0
    private var createdPlaceIdForPendingLeg: Int? = null
    private var previousPlaceIdForPendingLeg: Int? = null
    private val _uiState = MutableStateFlow(PlaceFormUiState(isEditing = placeId != null))
    val uiState = _uiState.asStateFlow()

    init {
        loadPlace()
    }

    fun loadPlace() {
        val id = placeId ?: return
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            try {
                val place = repository.getPlace(tripId, id)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        values = mapOf(
                            PlaceField.Name to place.name,
                            PlaceField.Latitude to place.latitude,
                            PlaceField.Longitude to place.longitude,
                            PlaceField.CountryCode to place.countryCode.orEmpty()
                        )
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, loadError = placeError(exception, "Nie udało się pobrać miejsca."))
                }
            }
        }
    }

    fun changeField(field: PlaceField, value: String) {
        if (_uiState.value.isPlaceCreated) return
        _uiState.update {
            it.copy(
                values = it.values + (field to value),
                fieldErrors = it.fieldErrors - field.apiKey,
                selectedPlace = if (field == PlaceField.Name) null else it.selectedPlace
            )
        }
    }

    fun changePlaceSearchQuery(query: String) {
        val state = _uiState.value
        if (state.isEditing || state.isSaving || state.isPlaceCreated) return

        placeSearchJob?.cancel()
        val generation = ++placeSearchGeneration
        _uiState.update {
            it.copy(
                placeSearchQuery = query,
                placeSearchResults = emptyList(),
                selectedPlace = null,
                isSearchingPlaces = false,
                hasSearchedPlaces = false,
                placeSearchError = null
            )
        }

        val normalizedQuery = query.trim()
        if (normalizedQuery.length < 2) return

        _uiState.update { it.copy(isSearchingPlaces = true) }
        placeSearchJob = viewModelScope.launch {
            delay(300)
            try {
                val results = geocodingRepository.searchPlaces(normalizedQuery).filter {
                    !it.name.isNullOrBlank() && it.latitude != null && it.longitude != null
                }
                if (generation == placeSearchGeneration) {
                    _uiState.update {
                        it.copy(
                            isSearchingPlaces = false,
                            hasSearchedPlaces = true,
                            placeSearchResults = results
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (generation == placeSearchGeneration) {
                    _uiState.update {
                        it.copy(
                            isSearchingPlaces = false,
                            placeSearchError = placeError(exception, "Nie udało się wyszukać miejsca.")
                        )
                    }
                }
            }
        }
    }

    fun selectSearchResult(result: GeocodeResultDto) {
        val state = _uiState.value
        if (state.isEditing || state.isSaving || state.isPlaceCreated) return
        val name = result.name?.takeIf { it.isNotBlank() } ?: return
        val latitude = result.latitude ?: return
        val longitude = result.longitude ?: return

        placeSearchJob?.cancel()
        placeSearchGeneration++
        _uiState.update {
            it.copy(
                placeSearchQuery = name,
                placeSearchResults = emptyList(),
                selectedPlace = result,
                isSearchingPlaces = false,
                hasSearchedPlaces = false,
                placeSearchError = null,
                values = it.values + mapOf(
                    PlaceField.Name to name,
                    PlaceField.Latitude to latitude.toString(),
                    PlaceField.Longitude to longitude.toString(),
                    PlaceField.CountryCode to result.countryCode.orEmpty().uppercase(Locale.ROOT)
                )
            )
        }
    }

    fun savePlace() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving || state.isSaved || state.loadError != null) return

        val name = state.values[PlaceField.Name].orEmpty().trim()
        val latitude = state.values[PlaceField.Latitude]?.trim()?.replace(',', '.')?.toDoubleOrNull()
        val longitude = state.values[PlaceField.Longitude]?.trim()?.replace(',', '.')?.toDoubleOrNull()
        val countryCode = state.values[PlaceField.CountryCode].orEmpty().trim().uppercase(Locale.ROOT)
        val errors = buildMap {
            if (name.isEmpty() || name.length > 255) {
                put(PlaceField.Name.apiKey, "Podaj nazwę od 1 do 255 znaków.")
            }
            if (latitude == null || latitude !in -90.0..90.0) {
                put(PlaceField.Latitude.apiKey, "Podaj szerokość od −90 do 90.")
            }
            if (longitude == null || longitude !in -180.0..180.0) {
                put(PlaceField.Longitude.apiKey, "Podaj długość od −180 do 180.")
            }
            if (countryCode.isNotEmpty() && !countryCode.matches(Regex("[A-Z]{2}"))) {
                put(PlaceField.CountryCode.apiKey, "Podaj dwuliterowy kod kraju, np. PL.")
            }
        }
        if (!state.isPlaceCreated && (errors.isNotEmpty() || latitude == null || longitude == null)) {
            _uiState.update { it.copy(fieldErrors = errors, saveError = null) }
            return
        }

        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap(), saveError = null) }
        val country = countryCode.ifEmpty { null }
        viewModelScope.launch {
            try {
                if (placeId == null) {
                    val createdPlaceId = createdPlaceIdForPendingLeg ?: run {
                        previousPlaceIdForPendingLeg = repository.getPlaces(tripId)
                            .maxByOrNull { it.position }
                            ?.id
                        val createdPlace = repository.createPlace(
                            tripId,
                            CreatePlaceRequestDto(name, requireNotNull(latitude), requireNotNull(longitude), country)
                        )
                        createdPlaceIdForPendingLeg = createdPlace.id
                        _uiState.update { it.copy(isPlaceCreated = true) }
                        createdPlace.id
                    }

                    previousPlaceIdForPendingLeg?.let { fromPlaceId ->
                        val alreadyConnected = legRepository.getLegs(tripId).any {
                            it.fromPlaceId == fromPlaceId && it.toPlaceId == createdPlaceId
                        }
                        if (!alreadyConnected) {
                            legRepository.createLeg(
                                tripId,
                                CreateLegRequestDto(fromPlaceId, createdPlaceId, LegTransport.Other)
                            )
                        }
                    }
                    createdPlaceIdForPendingLeg = null
                    previousPlaceIdForPendingLeg = null
                } else {
                    repository.updatePlace(
                        tripId,
                        placeId,
                        UpdatePlaceRequestDto(name, requireNotNull(latitude), requireNotNull(longitude), country?.let(::JsonPrimitive) ?: JsonNull)
                    )
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ApiException.Validation) {
                if (createdPlaceIdForPendingLeg != null) {
                    _uiState.update {
                        it.copy(isSaving = false, saveError = pendingLegError(exception))
                    }
                } else {
                    val fieldErrors = PlaceField.entries.mapNotNull { field ->
                        exception.fieldErrors[field.apiKey]?.firstOrNull()?.let { field.apiKey to it }
                    }.toMap()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            fieldErrors = fieldErrors,
                            saveError = exception.message.takeIf { fieldErrors.isEmpty() }
                        )
                    }
                }
            } catch (exception: Exception) {
                val error = if (createdPlaceIdForPendingLeg != null) {
                    pendingLegError(exception)
                } else {
                    placeError(exception, "Nie udało się zapisać miejsca.")
                }
                _uiState.update { it.copy(isSaving = false, saveError = error) }
            }
        }
    }

    private fun pendingLegError(exception: Exception): String =
        "Miejsce zostało dodane, ale nie udało się utworzyć odcinka. ${placeError(exception, "Spróbuj ponownie.")} Możesz ponowić próbę."

    companion object {
        fun provideFactory(
            tripId: Int,
            placeId: Int?,
            repository: PlaceRepository,
            legRepository: LegRepository,
            geocodingRepository: GeocodingRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PlaceFormViewModel(tripId, placeId, repository, legRepository, geocodingRepository) as T
            }
        }
    }
}

internal fun placeError(exception: Exception, fallback: String): String = when (exception) {
    is IOException -> "Nie udało się połączyć z serwerem. Sprawdź połączenie z internetem."
    is ApiException -> exception.message ?: fallback
    else -> fallback
}
