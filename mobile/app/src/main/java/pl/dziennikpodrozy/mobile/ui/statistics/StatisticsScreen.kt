package pl.dziennikpodrozy.mobile.ui.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import java.text.NumberFormat
import java.util.Locale
import pl.dziennikpodrozy.mobile.R
import pl.dziennikpodrozy.mobile.data.remote.dto.StatsDto
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold
import pl.dziennikpodrozy.mobile.ui.navigation.Screen
import pl.dziennikpodrozy.mobile.ui.trips.transportLabel

@Composable
internal fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    navController: NavHostController,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showYearPicker by rememberSaveable { mutableStateOf(false) }

    AppDrawerScaffold(
        title = stringResource(R.string.menu_statistics),
        currentRoute = Screen.Statistics.route,
        navController = navController,
        onLogout = onLogout
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
                .verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedButton(
                onClick = { showYearPicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(state.selectedYear?.let { "Rok: $it" } ?: "Cały okres")
            }

            val stats = state.stats
            val error = state.errorMessage
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                error != null -> StatisticsCard {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::retry) { Text("Spróbuj ponownie") }
                }
                stats != null -> StatisticsSummary(stats)
            }
        }
    }

    if (showYearPicker) {
        val years = remember(viewModel) { viewModel.supportedYears.reversed().toList() }
        val selectYear: (Int?) -> Unit = {
            viewModel.selectYear(it)
            showYearPicker = false
        }
        AlertDialog(
            onDismissRequest = { showYearPicker = false },
            title = { Text("Wybierz rok") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    item { DropdownMenuItem(text = { Text("Cały okres") }, onClick = { selectYear(null) }) }
                    items(years, key = { it }) { year ->
                        DropdownMenuItem(text = { Text(year.toString()) }, onClick = { selectYear(year) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showYearPicker = false }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun StatisticsSummary(stats: StatsDto) {
    val format = remember {
        NumberFormat.getNumberInstance(Locale.forLanguageTag("pl-PL")).apply { maximumFractionDigits = 2 }
    }
    if (stats.tripsCount == 0) {
        StatisticsCard { Text("Brak podróży w wybranym okresie.") }
        return
    }
    StatisticsCard {
        StatisticsHeading("Podsumowanie")
        Text("Podróże: ${stats.tripsCount}")
        Text("Miejsca: ${stats.placesCount}")
        Text("Kraje: ${stats.countries.joinToString().ifEmpty { "—" }}")
        Text("Łączny dystans: ${format.format(stats.totalDistance)} km")
    }
    StatisticsCard {
        StatisticsHeading("Dystans według transportu")
        if (stats.distanceByTransport.isEmpty()) {
            Text("Brak danych o transporcie.")
        } else {
            stats.distanceByTransport.entries.sortedByDescending { it.value }.forEach { (transport, distance) ->
                Text("${transportLabel(transport)}: ${format.format(distance)} km")
            }
        }
    }
}

@Composable
private fun StatisticsHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun StatisticsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
