package pl.dziennikpodrozy.mobile.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.CreateLegRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport
import pl.dziennikpodrozy.mobile.data.remote.dto.PlaceDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateLegRequestDto
import pl.dziennikpodrozy.mobile.data.repository.LegRepository
import pl.dziennikpodrozy.mobile.data.repository.PlaceRepository

internal data class LegFormUiState(
    val isLoading: Boolean = true,
    val places: List<PlaceDto> = emptyList(),
    val fromPlaceId: Int? = null,
    val toPlaceId: Int? = null,
    val transport: LegTransport? = null,
    val loadError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val saveError: String? = null
)

internal class LegFormViewModel(
    private val tripId: Int,
    val legId: Int?,
    private val placeRepository: PlaceRepository,
    private val legRepository: LegRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(LegFormUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: kotlinx.coroutines.Job? = null

    init {
        loadForm()
    }

    fun loadForm() {
        if (loadJob?.isActive == true) return
        _uiState.value = LegFormUiState()
        loadJob = viewModelScope.launch {
            try {
                val places = placeRepository.getPlaces(tripId).sortedBy { it.position }
                val leg = legId?.let { legRepository.getLeg(tripId, it) }
                _uiState.value = LegFormUiState(
                    isLoading = false,
                    places = places,
                    fromPlaceId = leg?.fromPlaceId,
                    toPlaceId = leg?.toPlaceId,
                    transport = LegTransport.entries.firstOrNull { it.name.equals(leg?.transport, ignoreCase = true) }
                        ?: LegTransport.Other
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = LegFormUiState(
                    isLoading = false,
                    loadError = placeError(exception, "Nie udało się pobrać danych odcinka.")
                )
            }
        }
    }

    fun selectFrom(id: Int) = _uiState.update {
        it.copy(fromPlaceId = id, fieldErrors = it.fieldErrors - "from_place_id" - "to_place_id")
    }

    fun selectTo(id: Int) = _uiState.update {
        it.copy(toPlaceId = id, fieldErrors = it.fieldErrors - "to_place_id")
    }

    fun selectTransport(transport: LegTransport) = _uiState.update {
        it.copy(transport = transport, fieldErrors = it.fieldErrors - "transport")
    }

    fun save() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving || state.isSaved || state.loadError != null || state.places.size < 2) return
        val from = state.fromPlaceId
        val to = state.toPlaceId
        val transport = state.transport
        val errors = buildMap {
            if (state.places.none { it.id == from }) put("from_place_id", "Wybierz miejsce początkowe z tej podróży.")
            if (state.places.none { it.id == to }) {
                put("to_place_id", "Wybierz miejsce końcowe z tej podróży.")
            } else if (to == from) {
                put("to_place_id", "Wybierz inne miejsce niż początkowe.")
            }
            if (transport == null) put("transport", "Wybierz środek transportu.")
        }
        if (errors.isNotEmpty() || from == null || to == null || transport == null) {
            _uiState.update { it.copy(fieldErrors = errors, saveError = null) }
            return
        }

        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap(), saveError = null) }
        viewModelScope.launch {
            try {
                if (legId == null) {
                    legRepository.createLeg(tripId, CreateLegRequestDto(from, to, transport))
                } else {
                    legRepository.updateLeg(tripId, legId, UpdateLegRequestDto(from, to, transport))
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ApiException.Validation) {
                val errorsByField = exception.fieldErrors
                    .filterKeys { it in setOf("from_place_id", "to_place_id", "transport") }
                    .mapNotNull { (field, messages) -> messages.firstOrNull()?.let { field to it } }
                    .toMap()
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        fieldErrors = errorsByField,
                        saveError = exception.message.takeIf { errorsByField.isEmpty() }
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, saveError = placeError(exception, "Nie udało się zapisać odcinka."))
                }
            }
        }
    }

    companion object {
        fun provideFactory(tripId: Int, legId: Int?, places: PlaceRepository, legs: LegRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    LegFormViewModel(tripId, legId, places, legs) as T
            }
    }
}
