package pl.dziennikpodrozy.mobile.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.PublicProfileDto
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository

data class SearchFriendsUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val error: String? = null,
    val results: List<PublicProfileDto> = emptyList(),
    val successMessage: String? = null,
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null
) {
    val hasMoreResults: Boolean
        get() = currentPage < lastPage
}

class SearchFriendsViewModel(
    private val friendRepository: FriendRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchFriendsUiState())
    val uiState: StateFlow<SearchFriendsUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null

    fun onQueryChange(newQuery: String) {
        searchJob?.cancel()
        loadMoreJob?.cancel()

        _uiState.update {
            it.copy(
                query = newQuery,
                isLoading = false,
                hasSearched = false,
                error = null,
                results = emptyList(),
                currentPage = 1,
                lastPage = 1,
                isLoadingMore = false,
                loadMoreError = null,
                successMessage = null
            )
        }
    }

    fun search() {
        val query = _uiState.value.query.trim()

        if (query.isBlank()) return

        searchJob?.cancel()
        loadMoreJob?.cancel()

        _uiState.update {
            it.copy(
                isLoading = true,
                hasSearched = false,
                error = null,
                results = emptyList(),
                currentPage = 1,
                lastPage = 1,
                isLoadingMore = false,
                loadMoreError = null,
                successMessage = null
            )
        }

        searchJob = viewModelScope.launch {
            try {
                val response = friendRepository.searchPublicUsers(
                    search = query,
                    page = 1
                )

                ensureActive()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        results = response.data,
                        currentPage = response.meta?.currentPage ?: 1,
                        lastPage = response.meta?.lastPage ?: 1,
                        error = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = exception.localizedMessage
                            ?: "Nie udało się wyszukać użytkowników."
                    )
                }
            }
        }
    }

    fun loadMoreResults() {
        val currentState = _uiState.value

        if (
            currentState.isLoading ||
            currentState.isLoadingMore ||
            !currentState.hasMoreResults
        ) {
            return
        }

        val query = currentState.query.trim()
        if (query.isBlank()) return

        val nextPage = currentState.currentPage + 1

        _uiState.update {
            it.copy(
                isLoadingMore = true,
                loadMoreError = null
            )
        }

        loadMoreJob = viewModelScope.launch {
            try {
                val response = friendRepository.searchPublicUsers(
                    search = query,
                    page = nextPage
                )

                ensureActive()

                if (_uiState.value.query.trim() != query) {
                    return@launch
                }

                _uiState.update { state ->
                    state.copy(
                        results = (state.results + response.data)
                            .distinctBy { user -> user.id },
                        currentPage = response.meta?.currentPage ?: nextPage,
                        lastPage = response.meta?.lastPage ?: state.lastPage,
                        isLoadingMore = false,
                        loadMoreError = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                ensureActive()

                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        loadMoreError =
                            "Nie udało się pobrać kolejnych użytkowników."
                    )
                }
            }
        }
    }

    fun sendFriendRequest(userId: Int) {
        viewModelScope.launch {
            try {
                friendRepository.sendFriendRequest(userId)

                _uiState.update {
                    it.copy(
                        successMessage = "Wysłano zaproszenie do znajomych."
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        error = exception.localizedMessage
                            ?: "Nie udało się wysłać zaproszenia."
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update {
            it.copy(
                successMessage = null,
                error = null
            )
        }
    }

    companion object {
        fun provideFactory(
            friendRepository: FriendRepository
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {

                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>
                ): T {
                    return SearchFriendsViewModel(friendRepository) as T
                }
            }
    }
}