package pl.dziennikpodrozy.mobile.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.time.Year
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.data.repository.StatsRepository

internal data class StatisticsUiState(
    val selectedYear: Int? = null,
    val isLoading: Boolean = true,
    val stats: StatsDto? = null,
    val errorMessage: String? = null
)

internal class StatisticsViewModel(
    private val statsRepository: StatsRepository
) : ViewModel() {
    val supportedYears = 1900..(Year.now().value + 1)

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        loadStats(year = null)
    }

    fun selectYear(year: Int?) {
        if (year != null && year !in supportedYears) return
        if (year == _uiState.value.selectedYear) return
        loadStats(year)
    }

    fun retry() {
        if (_uiState.value.isLoading) return
        loadStats(_uiState.value.selectedYear)
    }

    private fun loadStats(year: Int?) {
        loadJob?.cancel()
        val loadingState = StatisticsUiState(selectedYear = year)
        _uiState.value = loadingState

        loadJob = viewModelScope.launch {
            try {
                val stats = statsRepository.getStats(year)
                ensureActive()
                _uiState.value = loadingState.copy(isLoading = false, stats = stats)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()
                val message = when (exception) {
                    is ApiException.Unauthorized -> "Sesja wygasła. Zaloguj się ponownie."
                    else -> "Nie udało się pobrać statystyk."
                }
                _uiState.value = loadingState.copy(isLoading = false, errorMessage = message)
            }
        }
    }

    companion object {
        fun provideFactory(statsRepository: StatsRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    StatisticsViewModel(statsRepository) as T
            }
    }
}
