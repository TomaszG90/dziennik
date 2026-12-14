package pl.dziennikpodrozy.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.PublicProfileDto
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.data.repository.PublicProfileRepository
import androidx.navigation.navArgument
import androidx.navigation.NavType
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.dziennikpodrozy.mobile.ui.profile.PublicProfileScreen
import pl.dziennikpodrozy.mobile.ui.profile.PublicProfileViewModel

internal data class PublicProfileUiState(
    val profile: PublicProfileDto? = null,
    val trips: List<TripDto> = emptyList(),
    val stats: StatsDto? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

internal class PublicProfileViewModel(
    private val userId: Int,
    private val repository: PublicProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicProfileUiState())
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadProfile()
    }

    fun retry() {
        if (!_uiState.value.isLoading) {
            loadProfile()
        }
    }

    private fun loadProfile() {
        loadJob?.cancel()

        _uiState.value = PublicProfileUiState()

        loadJob = viewModelScope.launch {
            try {
                val profile = repository.getPublicProfile(userId)
                val trips = repository.getPublicTrips(userId)
                val stats = repository.getPublicStats(userId)

                ensureActive()

                _uiState.value = PublicProfileUiState(
                    profile = profile,
                    trips = trips.data,
                    stats = stats,
                    isLoading = false
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()

                _uiState.value = PublicProfileUiState(
                    isLoading = false,
                    errorMessage = "Nie udało się pobrać profilu użytkownika."
                )
            }
        }
    }

    companion object {
        fun provideFactory(
            userId: Int,
            repository: PublicProfileRepository
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {

                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PublicProfileViewModel(userId, repository) as T
                }
            }
    }
}