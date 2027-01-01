package pl.dziennikpodrozy.mobile.ui.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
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
    val percentageFormat = remember {
        NumberFormat.getPercentInstance(Locale.forLanguageTag("pl-PL")).apply { maximumFractionDigits = 1 }
    }
    if (stats.tripsCount == 0) {
        StatisticsCard { Text("Brak podróży w wybranym okresie.") }
        return
    }
    StatisticsCard {
        StatisticsHeading("Podsumowanie")
        Text("Podróże: ${stats.tripsCount}")
        Text("Miejsca: ${stats.placesCount}")
        val countrySummary = stats.countries.joinToString { countryCode ->
            val normalizedCode = countryCode.trim().uppercase(Locale.ROOT)
            val flag = countryFlagEmoji(normalizedCode)
            if (flag == null) normalizedCode else "$flag $normalizedCode"
        }.ifEmpty { "—" }
        Text("Kraje: $countrySummary")
        Text("Łączny dystans: ${format.format(stats.totalDistance)} km")
    }
    val chartColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.inversePrimary,
        MaterialTheme.colorScheme.onSurfaceVariant
    )
    val totalDistance = stats.totalDistance.takeIf { it.isFinite() && it > 0.0 }
    StatisticsCard {
        StatisticsHeading("Dystans według transportu")
        val entries = stats.distanceByTransport.entries
            .filter { it.key.isNotBlank() && it.value.isFinite() && it.value >= 0.0 }
            .sortedByDescending { it.value }
        if (entries.isEmpty()) {
            Text("Brak danych o transporcie.")
        } else {
            val colorsByTransport = entries.mapIndexed { index, entry ->
                val color = if (entry.key.trim().equals("walking", ignoreCase = true)) {
                    Color(0xFFB9F6CA)
                } else {
                    chartColors[index % chartColors.size]
                }
                entry.key to color
            }.toMap()
            val slices = transportPieSlices(stats.distanceByTransport)
            if (slices.isEmpty()) {
                Text("Brak dodatniego dystansu do pokazania na wykresie.")
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(196.dp)) {
                        var startAngle = -90f
                        slices.forEach { slice ->
                            val separatorAngle = if (slices.size > 1) {
                                minOf(1f, slice.sweepAngle * 0.1f)
                            } else {
                                0f
                            }
                            drawArc(
                                color = colorsByTransport.getValue(slice.transport),
                                startAngle = startAngle + separatorAngle / 2f,
                                sweepAngle = slice.sweepAngle - separatorAngle,
                                useCenter = true
                            )
                            startAngle += slice.sweepAngle
                        }
                    }
                }
            }
            entries.forEach { entry ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(colorsByTransport.getValue(entry.key), CircleShape)
                    )
                    val share = totalDistance?.let { percentageFormat.format(entry.value / it) } ?: "—"
                    Text("${transportLabel(entry.key)}: ${format.format(entry.value)} km · $share")
                }
            }
        }
    }
}

internal data class TransportPieSlice(
    val transport: String,
    val distance: Double,
    val sweepAngle: Float
)

internal fun transportPieSlices(distanceByTransport: Map<String, Double>): List<TransportPieSlice> {
    val entries = distanceByTransport.entries
        .filter { it.key.isNotBlank() && it.value.isFinite() && it.value > 0.0 }
        .sortedByDescending { it.value }
    val totalDistance = entries.sumOf { it.value }
    if (!totalDistance.isFinite() || totalDistance <= 0.0) return emptyList()

    var usedAngle = 0f
    return entries.mapIndexed { index, entry ->
        val sweepAngle = if (index == entries.lastIndex) {
            360f - usedAngle
        } else {
            (entry.value / totalDistance * 360.0).toFloat()
        }
        usedAngle += sweepAngle
        TransportPieSlice(entry.key, entry.value, sweepAngle)
    }
}

internal fun countryFlagEmoji(countryCode: String): String? {
    val code = countryCode.trim().uppercase(Locale.ROOT)
    if (code.length != 2 || code.any { it !in 'A'..'Z' }) return null
    return code.map { character ->
        String(Character.toChars(0x1F1E6 + character.code - 'A'.code))
    }.joinToString("")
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
