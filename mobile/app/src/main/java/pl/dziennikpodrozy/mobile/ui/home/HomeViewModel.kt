package pl.dziennikpodrozy.mobile.ui.home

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
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UserDto
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository

data class HomeUiState(
    val appName: String = "Dziennik Podróży",
    val apiBaseUrl: String = "",
    val user: UserDto? = null,
    val isLoadingUser: Boolean = false,
    val userError: String? = null,
    val isReady: Boolean = true,
    val isLoggingOut: Boolean = false,
    val isLoggedOut: Boolean = false,
    val logoutError: String? = null,
    val isSavingProfile: Boolean = false,
    val profileSaved: Boolean = false,
    val profileSaveError: String? = null,
    val profileFieldErrors: Map<String, List<String>> = emptyMap()
)

class HomeViewModel(
    private val apiConfig: ApiConfig = ApiConfig(),
    private val authRepository: AuthRepository? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        HomeUiState(apiBaseUrl = apiConfig.baseUrl)
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadUserProfile()
    }

    fun loadUserProfile(): Job? {
        if (authRepository == null) return null
        if (_uiState.value.isLoadingUser || _uiState.value.isSavingProfile) return null
        _uiState.update { it.copy(isLoadingUser = true, userError = null) }
        return viewModelScope.launch(dispatcher) {
            try {
                val userDto = authRepository.getCurrentUser()
                _uiState.update { it.copy(isLoadingUser = false, user = userDto) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingUser = false,
                        userError = exception.message ?: "Nie udało się pobrać danych profilu."
                    )
                }
            }
        }
    }

    fun updateAvatar(avatarPath: String): Job? {
        if (authRepository == null) return null
        if (_uiState.value.isLoadingUser || _uiState.value.isSavingProfile) return null
        _uiState.update { it.copy(isLoadingUser = true, userError = null) }
        return viewModelScope.launch(dispatcher) {
            try {
                val updatedUser = authRepository.updateProfile(
                    UpdateProfileRequestDto(avatar_path = avatarPath)
                )
                _uiState.update { it.copy(isLoadingUser = false, user = updatedUser) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (exception is ApiException && exception.statusCode in 400..499) {
                    _uiState.update { it.copy(isLoadingUser = false, userError = "Nie udało się zmienić awatara.") }
                    return@launch
                }
                val refreshedUser = try {
                    authRepository.getCurrentUser()
                } catch (refreshException: CancellationException) {
                    throw refreshException
                } catch (_: Exception) {
                    null
                }
                _uiState.update {
                    it.copy(
                        isLoadingUser = false,
                        user = refreshedUser ?: it.user,
                        userError = when {
                            refreshedUser == null -> "Nie udało się potwierdzić zmiany awatara."
                            refreshedUser.avatar_path != avatarPath -> "Nie udało się zmienić awatara."
                            else -> null
                        }
                    )
                }
            }
        }
    }

    fun updateProfile(request: UpdateProfileRequestDto): Job? {
        if (authRepository == null) return null
        if (_uiState.value.isLoadingUser || _uiState.value.isSavingProfile) return null
        _uiState.update {
            it.copy(isSavingProfile = true, profileSaved = false, profileSaveError = null, profileFieldErrors = emptyMap())
        }
        return viewModelScope.launch(dispatcher) {
            try {
                val updatedUser = authRepository.updateProfile(request)
                _uiState.update { it.copy(isSavingProfile = false, profileSaved = true, user = updatedUser) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ApiException.Validation) {
                _uiState.update {
                    it.copy(
                        isSavingProfile = false,
                        profileSaveError = exception.message,
                        profileFieldErrors = exception.fieldErrors
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSavingProfile = false, profileSaveError = "Nie udało się zapisać profilu.")
                }
            }
        }
    }

    fun resetProfileSaveResult() {
        _uiState.update { it.copy(profileSaved = false, profileSaveError = null, profileFieldErrors = emptyMap()) }
    }

    fun logout(): Job {
        _uiState.update { it.copy(isLoggingOut = true, logoutError = null) }
        return viewModelScope.launch(dispatcher) {
            try {
                authRepository?.logout()
                _uiState.update {
                    it.copy(
                        isLoggingOut = false,
                        isLoggedOut = true
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isLoggingOut = false,
                        logoutError = exception.message ?: "Błąd podczas wylogowywania."
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            apiConfig: ApiConfig = ApiConfig(),
            authRepository: AuthRepository? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(apiConfig, authRepository) as T
                }
            }
    }
}
