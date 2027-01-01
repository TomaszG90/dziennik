
package pl.dziennikpodrozy.mobile.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.PublicProfileDto
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository
import pl.dziennikpodrozy.mobile.data.repository.PublicProfileRepository
import java.io.IOException

internal data class PublicProfileUiState(
    val profile: PublicProfileDto? = null,
    val trips: List<TripDto> = emptyList(),
    val stats: StatsDto? = null,
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreErrorMessage: String? = null,
    val isSendingFriendRequest: Boolean = false,
    val friendRequestSent: Boolean = false,
    val friendRequestError: String? = null
) {
    val hasMoreTrips: Boolean
        get() = currentPage < lastPage
}

internal class PublicProfileViewModel(
    private val userId: Int,
    private val repository: PublicProfileRepository,
    private val friendRepository: FriendRepository? = null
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

    fun sendFriendRequest() {
        val currentState = _uiState.value
        if (currentState.friendRequestSent || currentState.isSendingFriendRequest) return

        val repository = friendRepository
        if (repository == null) {
            _uiState.update {
                it.copy(friendRequestError = "Wysyłanie zaproszeń jest niedostępne.")
            }
            return
        }

        _uiState.update {
            it.copy(isSendingFriendRequest = true, friendRequestError = null)
        }

        viewModelScope.launch {
            try {
                repository.sendFriendRequest(userId)
                _uiState.update {
                    it.copy(isSendingFriendRequest = false, friendRequestSent = true)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isSendingFriendRequest = false,
                        friendRequestError = exception.localizedMessage
                            ?: "Nie udało się wysłać zaproszenia."
                    )
                }
            }
        }
    }

    fun loadMoreTrips() {
        val currentState = _uiState.value

        if (
            currentState.isLoading ||
            currentState.isLoadingMore ||
            !currentState.hasMoreTrips
        ) {
            return
        }

        val nextPage = currentState.currentPage + 1

        _uiState.value = currentState.copy(
            isLoadingMore = true,
            loadMoreErrorMessage = null
        )

        viewModelScope.launch {
            try {
                val response = repository.getPublicTrips(
                    userId = userId,
                    page = nextPage
                )

                ensureActive()

                _uiState.value = _uiState.value.copy(
                    trips = _uiState.value.trips + response.data,
                    currentPage = response.meta.currentPage,
                    lastPage = response.meta.lastPage,
                    isLoadingMore = false
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()

                _uiState.value = _uiState.value.copy(
                    isLoadingMore = false,
                    loadMoreErrorMessage =
                        "Nie udało się pobrać kolejnych podróży."
                )
            }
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
                    currentPage = trips.meta.currentPage,
                    lastPage = trips.meta.lastPage,
                    isLoading = false
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()

                _uiState.value = PublicProfileUiState(
                    isLoading = false,
                    errorMessage = when (exception) {
                        is ApiException.Forbidden, is ApiException.NotFound ->
                            "Dane użytkownika są prywatne."
                        is IOException -> "Brak połączenia z internetem. Sprawdź połączenie i spróbuj ponownie."
                        else -> "Nie udało się pobrać profilu użytkownika."
                    }
                )
            }
        }
    }

    companion object {
        fun provideFactory(
            userId: Int,
            repository: PublicProfileRepository,
            friendRepository: FriendRepository? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {

                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PublicProfileViewModel(userId, repository, friendRepository) as T
                }
            }
    }
}
