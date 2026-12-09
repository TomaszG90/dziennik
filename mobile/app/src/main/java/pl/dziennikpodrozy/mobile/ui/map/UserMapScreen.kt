package pl.dziennikpodrozy.mobile.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import pl.dziennikpodrozy.mobile.ui.components.MapLegItem
import pl.dziennikpodrozy.mobile.ui.components.MapPlaceItem
import pl.dziennikpodrozy.mobile.ui.components.TripMapView
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserMapScreen(
    viewModel: UserMapViewModel,
    currentRoute: String,
    navController: NavHostController,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AppDrawerScaffold(
        title = "Mapa podróży",
        currentRoute = currentRoute,
        navController = navController,
        onLogout = onLogout
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.error ?: "Wystąpił błąd",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = viewModel::loadMap) {
                            Text("Spróbuj ponownie")
                        }
                    }
                }
                state.data != null -> {
                    val allTrips = state.data!!.trips
                    val completedTrips = remember(allTrips) {
                        allTrips.filter { isTripCompleted(it.startDate, it.endDate) }
                    }
                    val availableYears = remember(completedTrips) {
                        completedTrips.mapNotNull { tripYear(it.startDate, it.endDate) }
                            .distinct()
                            .sortedDescending()
                    }
                    val visibleTrips = remember(completedTrips, state.selectedYear) {
                        if (state.selectedYear == "all") completedTrips
                        else completedTrips.filter { tripYear(it.startDate, it.endDate) == state.selectedYear }
                    }
                    val selectedTrips = remember(visibleTrips, state.selectedTripIds) {
                        visibleTrips.filter { state.selectedTripIds.contains(it.id) }
                    }
                    val selectedTripIdSet = remember(selectedTrips) {
                        selectedTrips.map { it.id }.toSet()
                    }

                    val visiblePlaces = remember(state.data, selectedTripIdSet) {
                        state.data!!.places
                            .filter { selectedTripIdSet.contains(it.tripId) }
                            .map { place ->
                                MapPlaceItem(
                                    id = place.id,
                                    name = place.name,
                                    latitude = place.latitude?.toDoubleOrNull(),
                                    longitude = place.longitude?.toDoubleOrNull(),
                                    subtitle = place.tripName
                                )
                            }
                    }

                    val visibleLegs = remember(state.data, selectedTripIdSet) {
                        state.data!!.legs
                            .filter { selectedTripIdSet.contains(it.tripId) }
                            .map { leg ->
                                MapLegItem(
                                    id = leg.id,
                                    transport = leg.transport,
                                    geometry = leg.geometry
                                )
                            }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Filters card
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Filtry mapy podróży",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    // Year selector
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Rok:", fontWeight = FontWeight.SemiBold)
                                        ScrollableTabRow(
                                            selectedTabIndex = if (state.selectedYear == "all") 0 else availableYears.indexOf(state.selectedYear) + 1,
                                            edgePadding = 0.dp,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Tab(
                                                selected = state.selectedYear == "all",
                                                onClick = { viewModel.selectYear("all") },
                                                text = { Text("Wszystkie") }
                                            )
                                            availableYears.forEach { year ->
                                                Tab(
                                                    selected = state.selectedYear == year,
                                                    onClick = { viewModel.selectYear(year) },
                                                    text = { Text(year) }
                                                )
                                            }
                                        }
                                    }

                                    if (visibleTrips.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Odbyte podróże (${visibleTrips.size}):", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TextButton(onClick = { viewModel.selectAllVisibleTrips(visibleTrips.map { it.id }) }) {
                                                    Text("Zaznacz wszystkie")
                                                }
                                                TextButton(onClick = viewModel::clearTripSelection) {
                                                    Text("Wyczyść")
                                                }
                                            }
                                        }

                                        // Trips checkboxes list
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 180.dp)
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                items(visibleTrips, key = { it.id }) { trip ->
                                                    val isSelected = state.selectedTripIds.contains(trip.id)
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .clickable { viewModel.toggleTripSelection(trip.id) }
                                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Checkbox(
                                                            checked = isSelected,
                                                            onCheckedChange = { viewModel.toggleTripSelection(trip.id) }
                                                        )
                                                        Text(
                                                            text = trip.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Text(
                                                            text = tripYear(trip.startDate, trip.endDate) ?: "",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Map / Summary content
                        item {
                            when {
                                completedTrips.isEmpty() -> {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("Nie ma jeszcze odbytych podróży", style = MaterialTheme.typography.titleMedium)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text("Ukończone podróże pojawią się tutaj.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                selectedTrips.isEmpty() -> {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("Nie wybrano podróży", style = MaterialTheme.typography.titleMedium)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text("Zaznacz co najmniej jedną podróż, aby wyświetlić ją na mapie.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                visiblePlaces.isEmpty() -> {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("Wybrane podróże nie mają jeszcze miejsc", style = MaterialTheme.typography.titleMedium)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text("Dodaj miejsca do wybranych podróży, aby zobaczyć je na mapie.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                else -> {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                horizontalArrangement = Arrangement.SpaceAround
                                            ) {
                                                Text("Podróże: ${selectedTrips.size}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                                Text("Miejsca: ${visiblePlaces.size}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                                Text("Odcinki: ${visibleLegs.size}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                            }

                                            TripMapView(
                                                places = visiblePlaces,
                                                legs = visibleLegs,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(450.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isTripCompleted(startDate: String?, endDate: String?): Boolean {
    val dateStr = endDate?.take(10) ?: startDate?.take(10) ?: return false
    return try {
        val date = java.time.LocalDate.parse(dateStr)
        date.isBefore(java.time.LocalDate.now()) || date.isEqual(java.time.LocalDate.now())
    } catch (_: Exception) {
        true
    }
}

private fun tripYear(startDate: String?, endDate: String?): String? {
    return (startDate ?: endDate)?.take(4)
}
