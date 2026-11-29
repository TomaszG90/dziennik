package pl.dziennikpodrozy.mobile.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.LegDto
import pl.dziennikpodrozy.mobile.data.remote.dto.PlaceDto
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.data.repository.LegRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository
import pl.dziennikpodrozy.mobile.data.repository.TripRepository

data class TripDetailsUiState(
    val isLoading: Boolean = true,
    val trip: TripDto? = null,
    val places: List<PlaceDto> = emptyList(),
    val errorMessage: String? = null,
    val deletingPlaceId: Int? = null,
    val deleteError: String? = null,
    val isReordering: Boolean = false,
    val reorderError: String? = null,
    val legs: List<LegDto> = emptyList(),
    val isLoadingLegs: Boolean = false,
    val legsError: String? = null
) {
    val isChangingPlaces: Boolean get() = deletingPlaceId != null || isReordering
}

class TripDetailsViewModel(
    private val tripId: Int,
    private val tripRepository: TripRepository,
    private val placeRepository: PlaceRepository,
    private val legRepository: LegRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(TripDetailsUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var loadLegsJob: Job? = null

    init {
        loadDetails()
    }

    fun loadDetails() {
        if (_uiState.value.isChangingPlaces) return
        loadJob?.cancel()
        loadLegsJob?.cancel()
        _uiState.value = TripDetailsUiState()
        loadJob = viewModelScope.launch {
            try {
                val trip = tripRepository.getTrip(tripId)
                val places = placeRepository.getPlaces(tripId)
                _uiState.value = TripDetailsUiState(
                    isLoading = false,
                    trip = trip,
                    places = places.sortedBy { it.position },
                    isLoadingLegs = true
                )
                loadLegs()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = TripDetailsUiState(
                    isLoading = false,
                    errorMessage = placeError(exception, "Nie udało się pobrać szczegółów podróży.")
                )
            }
        }
    }

    fun loadLegs() {
        if (_uiState.value.trip == null) return
        loadLegsJob?.cancel()
        _uiState.update { it.copy(isLoadingLegs = true, legsError = null) }
        loadLegsJob = viewModelScope.launch {
            try {
                val legs = legRepository.getLegs(tripId).sortedBy { it.position }
                _uiState.update { it.copy(isLoadingLegs = false, legs = legs) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingLegs = false,
                        legsError = placeError(exception, "Nie udało się pobrać odcinków podróży.")
                    )
                }
            }
        }
    }

    fun deletePlace(placeId: Int) {
        val state = _uiState.value
        if (state.isLoading || state.isChangingPlaces || state.places.none { it.id == placeId }) return

        _uiState.update { it.copy(deletingPlaceId = placeId, deleteError = null) }
        viewModelScope.launch {
            try {
                placeRepository.deletePlace(tripId, placeId)
                _uiState.update {
                    it.copy(deletingPlaceId = null, places = it.places.filterNot { place -> place.id == placeId })
                }
                loadLegs()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(deletingPlaceId = null, deleteError = placeError(exception, "Nie udało się usunąć miejsca."))
                }
            }
        }
    }

    fun clearDeleteError() {
        _uiState.update { it.copy(deleteError = null) }
    }

    fun movePlaceUp(placeId: Int) = movePlace(placeId, offset = -1)

    fun movePlaceDown(placeId: Int) = movePlace(placeId, offset = 1)

    private fun movePlace(placeId: Int, offset: Int) {
        val state = _uiState.value
        if (state.isLoading || state.isChangingPlaces) return

        val index = state.places.indexOfFirst { it.id == placeId }
        val targetIndex = index + offset
        if (index < 0 || targetIndex !in state.places.indices) return

        val orderedIds = state.places.map { it.id }.toMutableList().apply {
            add(targetIndex, removeAt(index))
        }
        _uiState.update { it.copy(isReordering = true, reorderError = null) }
        viewModelScope.launch {
            try {
                val places = placeRepository.reorderPlaces(tripId, orderedIds)
                _uiState.update { it.copy(isReordering = false, places = places.sortedBy { place -> place.position }) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isReordering = false,
                        reorderError = placeError(exception, "Nie udało się zapisać kolejności miejsc.")
                    )
                }
            }
        }
    }

    fun clearReorderError() {
        _uiState.update { it.copy(reorderError = null) }
    }

    companion object {
        fun provideFactory(
            tripId: Int,
            tripRepository: TripRepository,
            placeRepository: PlaceRepository,
            legRepository: LegRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TripDetailsViewModel(tripId, tripRepository, placeRepository, legRepository) as T
            }
        }
    }
}
