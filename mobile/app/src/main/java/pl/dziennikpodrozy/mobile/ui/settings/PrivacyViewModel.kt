package pl.dziennikpodrozy.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository

internal enum class PrivacyField(val key: String, val label: String) {
    Name("name", "Nazwa użytkownika"),
    Email("email", "Adres e-mail"),
    FirstName("firstName", "Imię"),
    LastName("lastName", "Nazwisko"),
    City("city", "Miasto"),
    BirthDate("birthDate", "Data urodzenia"),
    Avatar("avatar", "Awatar")
}

internal data class PrivacyUiState(
    val settings: Map<String, Boolean>? = null,
    val changes: Map<String, Boolean> = emptyMap(),
    val isBusy: Boolean = false,
    val errorMessage: String? = null
) {
    val canEdit: Boolean get() = settings != null && !isBusy
    val canSave: Boolean get() = canEdit && changes.isNotEmpty()

    fun isVisible(field: PrivacyField): Boolean = changes[field.key] ?: (settings?.get(field.key) == true)
}

internal class PrivacyViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(PrivacyUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    fun loadSettings() {
        if (_uiState.value.isBusy || _uiState.value.settings != null) return
        _uiState.value = PrivacyUiState(isBusy = true)
        viewModelScope.launch {
            try {
                val user = authRepository.getCurrentUser()
                _uiState.value = PrivacyUiState(settings = user.privacy_settings)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _uiState.value = PrivacyUiState(errorMessage = "Nie udało się pobrać ustawień prywatności.")
            }
        }
    }

    fun setVisibility(field: PrivacyField, visible: Boolean) {
        val state = _uiState.value
        if (!state.canEdit) return
        val changes = if (visible == (state.settings?.get(field.key) == true)) {
            state.changes - field.key
        } else {
            state.changes + (field.key to visible)
        }
        _uiState.value = state.copy(changes = changes, errorMessage = null)
    }

    fun saveSettings() {
        val state = _uiState.value
        if (!state.canSave) return
        _uiState.value = state.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val user = authRepository.updateProfile(UpdateProfileRequestDto(privacy_settings = state.changes))
                _uiState.value = PrivacyUiState(settings = user.privacy_settings)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                _uiState.value = state.copy(errorMessage = "Nie udało się zapisać ustawień prywatności.")
            }
        }
    }

    companion object {
        fun provideFactory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PrivacyViewModel(authRepository) as T
            }
    }
}
