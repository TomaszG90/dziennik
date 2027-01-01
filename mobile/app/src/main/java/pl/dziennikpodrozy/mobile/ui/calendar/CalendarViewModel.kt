package pl.dziennikpodrozy.mobile.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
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

data class CalendarUiState(
    val isLoading: Boolean = false,
    val trips: List<TripDto> = emptyList(),
    val errorMessage: String? = null,
)

class CalendarViewModel(
    private val tripRepository: TripRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarUiState(isLoading = true))
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun loadTrips(): Job {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        val job = viewModelScope.launch(dispatcher) {
            try {
                val firstPage = tripRepository.getTrips(page = 1)
                val trips = firstPage.data.toMutableList()
                for (page in 2..firstPage.meta.lastPage) {
                    trips += tripRepository.getTrips(page).data
                }
                _uiState.update {
                    it.copy(isLoading = false, trips = trips, errorMessage = null)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exception.message ?: "Nie udało się pobrać podróży."
                    )
                }
            }
        }
        loadJob = job
        return job
    }

    companion object {
        fun provideFactory(tripRepository: TripRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CalendarViewModel(tripRepository) as T
                }
            }
    }
}

internal fun TripDto.datesIn(month: YearMonth): Set<LocalDate> {
    val start = parseTripDate(start_date) ?: return emptySet()
    val end = parseTripDate(end_date) ?: start
    if (end.isBefore(start)) return emptySet()

    var date = maxOf(start, month.atDay(1))
    val lastDate = minOf(end, month.atEndOfMonth())
    if (date.isAfter(lastDate)) return emptySet()

    return buildSet {
        while (!date.isAfter(lastDate)) {
            add(date)
            date = date.plusDays(1)
        }
    }
}

internal fun TripDto.covers(date: LocalDate): Boolean = date in datesIn(YearMonth.from(date))

internal fun parseTripDate(value: String?): LocalDate? {
    val date = value
        ?.trim()
        ?.substringBefore('T')
        ?.substringBefore(' ')
        ?.takeIf { it.isNotBlank() }
        ?: return null

    return try {
        LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (_: DateTimeParseException) {
        null
    }
}
