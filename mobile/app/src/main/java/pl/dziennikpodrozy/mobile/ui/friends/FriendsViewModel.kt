package pl.dziennikpodrozy.mobile.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.FriendDto
import pl.dziennikpodrozy.mobile.data.remote.dto.FriendRequestDto
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository

data class FriendsUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val friends: List<FriendDto> = emptyList(),
    val incomingRequests: List<FriendRequestDto> = emptyList(),
    val outgoingRequests: List<FriendRequestDto> = emptyList()
)

class FriendsViewModel(
    private val friendRepository: FriendRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FriendsUiState(isLoading = true))
    val uiState: StateFlow<FriendsUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val friends = friendRepository.getFriends()
                val incoming = friendRepository.getFriendRequests("incoming")
                val outgoing = friendRepository.getFriendRequests("outgoing")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        friends = friends,
                        incomingRequests = incoming,
                        outgoingRequests = outgoing
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.localizedMessage ?: "Nie udało się załadować danych znajomych."
                    )
                }
            }
        }
    }

    fun removeFriend(userId: Int) {
        viewModelScope.launch {
            try {
                friendRepository.removeFriend(userId)
                loadData()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Nie udało się usunąć znajomego.") }
            }
        }
    }

    fun acceptRequest(requestId: Int) {
        viewModelScope.launch {
            try {
                friendRepository.updateFriendRequest(requestId, "accept")
                loadData()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Nie udało się zaakceptować zaproszenia.") }
            }
        }
    }

    fun declineRequest(requestId: Int) {
        viewModelScope.launch {
            try {
                friendRepository.updateFriendRequest(requestId, "decline")
                loadData()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Nie udało się odrzucić zaproszenia.") }
            }
        }
    }

    fun cancelRequest(requestId: Int) {
        viewModelScope.launch {
            try {
                friendRepository.cancelFriendRequest(requestId)
                loadData()
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Nie udało się wycofać zaproszenia.") }
            }
        }
    }

    companion object {
        fun provideFactory(friendRepository: FriendRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FriendsViewModel(friendRepository) as T
                }
            }
    }
}
