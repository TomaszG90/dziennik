package pl.dziennikpodrozy.mobile.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.data.repository.TripRepository

data class TripsUiState(
    val isLoading: Boolean = false,
    val trips: List<TripDto> = emptyList(),
    val isEmpty: Boolean = false,
    val errorMessage: String? = null,
    val deletingTripId: Int? = null,
    val deleteError: String? = null,
    val currentPage: Int = 1,
    val lastPage: Int = 1
)

class TripsViewModel(
    private val tripRepository: TripRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {

    private val _uiState = MutableStateFlow(TripsUiState(isLoading = true))
    val uiState: StateFlow<TripsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var requestedPage = 1

    fun loadTrips(): Job {
        val page = requestedPage
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null
            )
        }

        val job = viewModelScope.launch(dispatcher) {
            try {
                var result = tripRepository.getTrips(page)
                if (page > result.meta.lastPage) {
                    result = tripRepository.getTrips(result.meta.lastPage)
                }
                requestedPage = result.meta.currentPage
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        trips = result.data,
                        isEmpty = result.data.isEmpty(),
                        errorMessage = null,
                        currentPage = result.meta.currentPage,
                        lastPage = result.meta.lastPage
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.message ?: "Nie udało się pobrać listy podróży."
                    )
                }
            }
        }
        loadJob = job
        return job
    }

    fun goToPage(page: Int) {
        val state = _uiState.value
        if (state.isLoading || state.deletingTripId != null || page == state.currentPage ||
            page !in 1..state.lastPage
        ) return
        requestedPage = page
        loadTrips()
    }

    fun deleteTrip(tripId: Int): Job? {
        val state = _uiState.value
        if (state.isLoading || state.deletingTripId != null ||
            state.trips.none { it.id == tripId && !it.isGuest }
        ) return null

        _uiState.update { it.copy(deletingTripId = tripId, deleteError = null) }

        return viewModelScope.launch(dispatcher) {
            try {
                tripRepository.deleteTrip(tripId)
                _uiState.update { it.copy(deletingTripId = null) }
                loadTrips().join()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        deletingTripId = null,
                        deleteError = exception.message ?: "Nie udało się usunąć podróży."
                    )
                }
            }
        }
    }

    fun clearDeleteError() {
        _uiState.update { it.copy(deleteError = null) }
    }

    companion object {
        fun provideFactory(tripRepository: TripRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TripsViewModel(tripRepository) as T
                }
            }
    }
}
