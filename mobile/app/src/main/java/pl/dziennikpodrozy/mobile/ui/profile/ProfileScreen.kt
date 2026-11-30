package pl.dziennikpodrozy.mobile.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ProfileContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onNameChange = viewModel::onNameChange,
        onEmailChange = viewModel::onEmailChange,
        onFirstNameChange = viewModel::onFirstNameChange,
        onLastNameChange = viewModel::onLastNameChange,
        onCityChange = viewModel::onCityChange,
        onBirthDateChange = viewModel::onBirthDateChange,
        onAvatarChange = viewModel::onAvatarChange,
        onProfileVisibilityChange = viewModel::onProfileVisibilityChange,
        onPrivacySettingChange = viewModel::onPrivacySettingChange,
        onSave = { viewModel.saveProfile() },
        onRetry = { viewModel.loadProfile() },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileContent(
    uiState: ProfileUiState,
    onNavigateBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onCityChange: (String) -> Unit,
    onBirthDateChange: (String) -> Unit,
    onAvatarChange: (String) -> Unit,
    onProfileVisibilityChange: (String) -> Unit,
    onPrivacySettingChange: (String, Boolean) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mój profil") },
                navigationIcon = {
                    TextButton(onClick = onNavigateBack) {
                        Text(
                            text = "Wstecz",
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        when {
            uiState.isInitialLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Pobieranie profilu...")
                }
            }

            uiState.userId == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = uiState.errorMessage ?: "Nie udało się pobrać profilu.",
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRetry) {
                        Text("Spróbuj ponownie")
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (uiState.isSuccess) {
                        Text(
                            text = "Profil został zapisany.",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text("Dane użytkownika", style = MaterialTheme.typography.titleLarge)

                    ProfileTextField(
                        value = uiState.name,
                        label = "Nazwa użytkownika",
                        error = uiState.fieldErrors["name"],
                        onValueChange = onNameChange
                    )

                    ProfileTextField(
                        value = uiState.email,
                        label = "Adres e-mail",
                        error = uiState.fieldErrors["email"],
                        onValueChange = onEmailChange
                    )

                    ProfileTextField(
                        value = uiState.firstName,
                        label = "Imię",
                        error = uiState.fieldErrors["first_name"],
                        onValueChange = onFirstNameChange
                    )

                    ProfileTextField(
                        value = uiState.lastName,
                        label = "Nazwisko",
                        error = uiState.fieldErrors["last_name"],
                        onValueChange = onLastNameChange
                    )

                    ProfileTextField(
                        value = uiState.city,
                        label = "Miasto",
                        error = uiState.fieldErrors["city"],
                        onValueChange = onCityChange
                    )

                    ProfileTextField(
                        value = uiState.birthDate,
                        label = "Data urodzenia (RRRR-MM-DD)",
                        error = uiState.fieldErrors["birth_date"],
                        onValueChange = onBirthDateChange
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Awatar", style = MaterialTheme.typography.titleLarge)

                    Text("Wybrany awatar: ${uiState.avatarPath}")

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (1..5).forEach { number ->
                            OutlinedButton(
                                onClick = { onAvatarChange("$number.png") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(number.toString())
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (6..10).forEach { number ->
                            OutlinedButton(
                                onClick = { onAvatarChange("$number.png") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(number.toString())
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Widoczność profilu", style = MaterialTheme.typography.titleLarge)

                    listOf(
                        "public" to "Publiczny",
                        "private" to "Prywatny"
                    ).forEach { (value, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.profileVisibility == value,
                                onClick = { onProfileVisibilityChange(value) }
                            )
                            Text(label)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Prywatność pól", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Zaznacz, które informacje mogą być widoczne dla innych użytkowników."
                    )

                    val privacyLabels = listOf(
                        "name" to "Nazwa użytkownika",
                        "email" to "Adres e-mail",
                        "firstName" to "Imię",
                        "lastName" to "Nazwisko",
                        "city" to "Miasto",
                        "birthDate" to "Data urodzenia",
                        "avatar" to "Awatar"
                    )

                    privacyLabels.forEach { (key, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = uiState.privacySettings[key] ?: false,
                                onCheckedChange = { enabled ->
                                    onPrivacySettingChange(key, enabled)
                                }
                            )
                            Text(label)
                        }
                    }

                    uiState.fieldErrors.forEach { (field, messages) ->
                        messages.forEach { message ->
                            Text(
                                text = "$field: $message",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Button(
                        onClick = onSave,
                        enabled = !uiState.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator()
                        } else {
                            Text("Zapisz zmiany")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTextField(
    value: String,
    label: String,
    error: List<String>?,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = !error.isNullOrEmpty(),
        supportingText = {
            error?.firstOrNull()?.let { Text(it) }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
}