package pl.dziennikpodrozy.mobile.ui.trips

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport

internal const val LEG_POINTS_REQUIRED = "Dodaj co najmniej dwa miejsca, aby utworzyć odcinek."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LegFormScreen(
    viewModel: LegFormViewModel,
    onNavigateBack: () -> Unit,
    onSaveSuccess: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val loadError = state.loadError
    val isEditing = viewModel.legId != null

    BackHandler(enabled = state.isSaving) {}
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaveSuccess()
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (isEditing) "Edycja odcinka" else "Nowy odcinek") },
            navigationIcon = {
                TextButton(onClick = onNavigateBack, enabled = !state.isSaving) {
                    Text("← Wstecz", color = MaterialTheme.colorScheme.onPrimary)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.primary,
                titleContentColor = MaterialTheme.colorScheme.onPrimary
            )
        )
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                loadError != null -> TripDetailsError(loadError, viewModel::loadForm)
                else -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.places.size < 2) {
                        Text(LEG_POINTS_REQUIRED, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        val enabled = !state.isSaving && !state.isSaved
                        state.saveError?.let { message ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Text(message, modifier = Modifier.padding(16.dp))
                            }
                        }
                        LegFormDropdown(
                            "Miejsce początkowe", state.places, { it.name },
                            state.places.find { it.id == state.fromPlaceId },
                            { viewModel.selectFrom(it.id) }, state.fieldErrors["from_place_id"], enabled
                        )
                        LegFormDropdown(
                            "Miejsce końcowe", state.places, { it.name },
                            state.places.find { it.id == state.toPlaceId },
                            { viewModel.selectTo(it.id) }, state.fieldErrors["to_place_id"], enabled
                        )
                        LegFormDropdown(
                            "Środek transportu", LegTransport.entries, { transportLabel(it.name.lowercase()) },
                            state.transport, viewModel::selectTransport, state.fieldErrors["transport"], enabled
                        )
                        Button(
                            onClick = viewModel::save,
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(
                                    Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(if (isEditing) "Zapisz zmiany" else "Dodaj odcinek")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> LegFormDropdown(
    label: String,
    options: List<T>,
    optionLabel: (T) -> String,
    selected: T?,
    onSelect: (T) -> Unit,
    error: String?,
    enabled: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
        OutlinedTextField(
            value = selected?.let(optionLabel).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}
