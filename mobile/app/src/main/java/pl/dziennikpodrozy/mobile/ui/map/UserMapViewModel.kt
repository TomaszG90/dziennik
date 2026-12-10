package pl.dziennikpodrozy.mobile.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.UserMapDataDto
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import java.time.LocalDate

data class UserMapUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val data: UserMapDataDto? = null,
    val selectedYear: String = "all",
    val selectedTripIds: Set<Int> = emptySet()
)

class UserMapViewModel(
    private val tripRepository: TripRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserMapUiState(isLoading = true))
    val uiState: StateFlow<UserMapUiState> = _uiState.asStateFlow()

    init {
        loadMap()
    }

    fun loadMap() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val mapData = tripRepository.getUserMap()
                val completedTripIds = mapData.trips
                    .filter { isCompleted(it.startDate, it.endDate) }
                    .map { it.id }
                    .toSet()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        data = mapData,
                        selectedTripIds = completedTripIds
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Nie udało się załadować mapy podróży."
                    )
                }
            }
        }
    }

    fun selectYear(year: String) {
        val currentData = _uiState.value.data ?: return
        val visibleTrips = if (year == "all") {
            currentData.trips.filter { isCompleted(it.startDate, it.endDate) }
        } else {
            currentData.trips.filter { isCompleted(it.startDate, it.endDate) && getTripYear(it.startDate, it.endDate) == year }
        }
        _uiState.update {
            it.copy(
                selectedYear = year,
                selectedTripIds = visibleTrips.map { t -> t.id }.toSet()
            )
        }
    }

    fun toggleTripSelection(tripId: Int) {
        _uiState.update { state ->
            val newSelection = if (state.selectedTripIds.contains(tripId)) {
                state.selectedTripIds - tripId
            } else {
                state.selectedTripIds + tripId
            }
            state.copy(selectedTripIds = newSelection)
        }
    }

    fun selectAllVisibleTrips(visibleTripIds: List<Int>) {
        _uiState.update { state ->
            state.copy(selectedTripIds = state.selectedTripIds + visibleTripIds)
        }
    }

    fun clearTripSelection() {
        _uiState.update { it.copy(selectedTripIds = emptySet()) }
    }

    private fun isCompleted(startDate: String?, endDate: String?): Boolean {
        val dateStr = endDate?.take(10) ?: startDate?.take(10) ?: return false
        return try {
            val date = LocalDate.parse(dateStr)
            date.isBefore(LocalDate.now()) || date.isEqual(LocalDate.now())
        } catch (_: Exception) {
            true
        }
    }

    private fun getTripYear(startDate: String?, endDate: String?): String {
        return (startDate ?: endDate)?.take(4) ?: ""
    }

    companion object {
        fun provideFactory(tripRepository: TripRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return UserMapViewModel(tripRepository) as T
                }
            }
    }
}
