package pl.dziennikpodrozy.mobile.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.ui.home.HomeViewModel
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold
import pl.dziennikpodrozy.mobile.ui.navigation.Screen

@Composable
fun PrivacyScreen(
    viewModel: HomeViewModel,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val privacyKeys = listOf(
        "name" to "Nazwa użytkownika",
        "email" to "Adres e-mail",
        "firstName" to "Imię",
        "lastName" to "Nazwisko",
        "city" to "Miasto",
        "birthDate" to "Data urodzenia",
        "avatar" to "Awatar"
    )
    val privacy = remember(uiState.user?.id) {
        mutableStateMapOf<String, Boolean>().apply {
            val settings = uiState.user?.privacy_settings.orEmpty()
            privacyKeys.forEach { (key, _) ->
                put(key, settings[key] ?: true)
            }
        }
    }

    AppDrawerScaffold(
        title = "Prywatność",
        currentRoute = Screen.Settings.route,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Widoczność pól profilu",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Włącz widoczność pola dla innych użytkowników.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.isLoadingUser) {
                CircularProgressIndicator()
            }

            uiState.userError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    privacyKeys.forEach { (key, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Switch(
                                checked = privacy[key] ?: true,
                                onCheckedChange = { privacy[key] = it }
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    viewModel.updateProfile(
                        UpdateProfileRequestDto(
                            privacy_settings = privacy.toMap()
                        )
                    )
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Zapisz ustawienia")
            }
        }
    }
}
