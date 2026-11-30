package pl.dziennikpodrozy.mobile.ui.profile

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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import pl.dziennikpodrozy.mobile.data.remote.ApiException
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UserDto
import pl.dziennikpodrozy.mobile.data.repository.ProfileRepository

private val defaultPrivacySettings = mapOf(
    "name" to true,
    "email" to false,
    "firstName" to true,
    "lastName" to true,
    "city" to true,
    "birthDate" to false,
    "avatar" to true
)

data class ProfileUiState(
    val userId: Int? = null,
    val name: String = "",
    val email: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val city: String = "",
    val birthDate: String = "",
    val avatarPath: String = "1.png",
    val profileVisibility: String = "private",
    val privacySettings: Map<String, Boolean> = defaultPrivacySettings,
    val isInitialLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
    val isSuccess: Boolean = false
)

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile(): Job {
        _uiState.update {
            it.copy(isInitialLoading = true, errorMessage = null)
        }

        return viewModelScope.launch(dispatcher) {
            try {
                val user = profileRepository.getProfile()
                _uiState.update {
                    it.toProfileState(user).copy(isInitialLoading = false)
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        errorMessage = exception.message
                            ?: "Nie udało się pobrać profilu. Sprawdź połączenie z internetem."
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = updateField("name") {
        copy(name = value)
    }

    fun onEmailChange(value: String) = updateField("email") {
        copy(email = value)
    }

    fun onFirstNameChange(value: String) = updateField("first_name") {
        copy(firstName = value)
    }

    fun onLastNameChange(value: String) = updateField("last_name") {
        copy(lastName = value)
    }

    fun onCityChange(value: String) = updateField("city") {
        copy(city = value)
    }

    fun onBirthDateChange(value: String) = updateField("birth_date") {
        copy(birthDate = value)
    }

    fun onAvatarChange(value: String) {
        if (value !in (1..10).map { "$it.png" }) return
        _uiState.update { it.copy(avatarPath = value, errorMessage = null) }
    }

    fun onProfileVisibilityChange(value: String) {
        if (value !in listOf("public", "private")) return
        _uiState.update { it.copy(profileVisibility = value, errorMessage = null) }
    }

    fun onPrivacySettingChange(key: String, enabled: Boolean) {
        if (key !in defaultPrivacySettings.keys) return
        _uiState.update {
            it.copy(
                privacySettings = it.privacySettings + (key to enabled),
                errorMessage = null
            )
        }
    }

    private fun updateField(
        field: String,
        transform: ProfileUiState.() -> ProfileUiState
    ) {
        _uiState.update {
            transform(it).copy(
                fieldErrors = it.fieldErrors - field,
                errorMessage = null
            )
        }
    }

    fun saveProfile(): Job {
        val current = _uiState.value
        val errors = mutableMapOf<String, List<String>>()

        if (current.name.isBlank()) {
            errors["name"] = listOf("Nazwa użytkownika jest wymagana.")
        } else if (current.name.length > 255) {
            errors["name"] = listOf("Nazwa użytkownika może mieć maksymalnie 255 znaków.")
        }

        if (current.email.isBlank()) {
            errors["email"] = listOf("Adres e-mail jest wymagany.")
        } else if (!current.email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))) {
            errors["email"] = listOf("Podaj prawidłowy adres e-mail.")
        }

        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors, isSuccess = false) }
            return Job().apply { complete() }
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                isSuccess = false,
                errorMessage = null,
                fieldErrors = emptyMap()
            )
        }

        return viewModelScope.launch(dispatcher) {
            try {
                val updatedUser = profileRepository.updateProfile(
                    UpdateProfileRequestDto(
                        name = current.name.trim(),
                        email = current.email.trim(),
                        first_name = current.firstName.toJsonElement(),
                        last_name = current.lastName.toJsonElement(),
                        city = current.city.toJsonElement(),
                        birth_date = current.birthDate.toJsonElement(),
                        avatar_path = current.avatarPath,
                        profile_visibility = current.profileVisibility,
                        privacy_settings = current.privacySettings
                    )
                )

                _uiState.update {
                    it.toProfileState(updatedUser).copy(
                        isSaving = false,
                        isSuccess = true
                    )
                }
            } catch (exception: ApiException.Validation) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        fieldErrors = exception.fieldErrors,
                        errorMessage = exception.message
                    )
                }
            } catch (exception: ApiException.Unauthorized) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Sesja wygasła. Zaloguj się ponownie."
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = exception.message
                            ?: "Nie udało się zapisać profilu. Sprawdź połączenie z internetem."
                    )
                }
            }
        }
    }

    fun resetSuccessState() {
        _uiState.update { it.copy(isSuccess = false) }
    }

    private fun String.toJsonElement() =
        if (isBlank()) JsonNull else JsonPrimitive(trim())

    private fun ProfileUiState.toProfileState(user: UserDto) = copy(
        userId = user.id,
        name = user.name,
        email = user.email,
        firstName = user.first_name.orEmpty(),
        lastName = user.last_name.orEmpty(),
        city = user.city.orEmpty(),
        birthDate = user.birth_date.orEmpty(),
        avatarPath = user.avatar_path ?: "1.png",
        profileVisibility = user.profile_visibility,
        privacySettings = defaultPrivacySettings + user.privacy_settings
    )

    companion object {
        fun provideFactory(
            profileRepository: ProfileRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProfileViewModel(profileRepository) as T
            }
        }
    }
}