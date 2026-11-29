package pl.dziennikpodrozy.mobile.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.TripPointDto
import pl.dziennikpodrozy.mobile.data.repository.TripRepository

data class TripPointsUiState(
    val isLoading: Boolean = false,
    val points: List<TripPointDto> = emptyList(),
    val errorMessage: String? = null
)

class TripPointsViewModel(
    private val tripRepository: TripRepository,
    private val tripId: Int,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {

    private val _uiState = MutableStateFlow(TripPointsUiState(isLoading = true))
    val uiState: StateFlow<TripPointsUiState> = _uiState.asStateFlow()

    init {
        loadPoints()
    }

    fun loadPoints(): Job {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        return viewModelScope.launch(dispatcher) {
            try {
                val pointsList = tripRepository.getTripPoints(tripId)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        points = pointsList,
                        errorMessage = null
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.message ?: "Nie udało się pobrać punktów podróży."
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            tripRepository: TripRepository,
            tripId: Int
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TripPointsViewModel(tripRepository, tripId) as T
                }
            }
    }
}
