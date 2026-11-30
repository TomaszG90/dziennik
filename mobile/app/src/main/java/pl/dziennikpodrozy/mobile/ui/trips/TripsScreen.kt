package pl.dziennikpodrozy.mobile.ui.trips

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import pl.dziennikpodrozy.mobile.R
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold
import pl.dziennikpodrozy.mobile.ui.navigation.Screen
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TripsScreen(
    viewModel: TripsViewModel,
    onCreateTripClick: () -> Unit,
    onEditTripClick: (Int) -> Unit,
    onTripDetailsClick: (Int) -> Unit,
    onPointsClick: (Int) -> Unit,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadTrips()
    }

    AppDrawerScaffold(
        title = stringResource(R.string.menu_trips),
        currentRoute = Screen.Trips.route,
        navController = navController,
        onLogout = onLogout,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateTripClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = "+",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        modifier = modifier
    ) { innerPadding ->
        TripsContentBody(
            uiState = uiState,
            onEditTripClick = onEditTripClick,
            onTripDetailsClick = onTripDetailsClick,
            onPointsClick = onPointsClick,
            onDeleteTripConfirm = viewModel::deleteTrip,
            onRetryClick = viewModel::loadTrips,
            onClearDeleteError = viewModel::clearDeleteError,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsContentBody(
    uiState: TripsUiState,
    onEditTripClick: (Int) -> Unit,
    onTripDetailsClick: (Int) -> Unit,
    onPointsClick: (Int) -> Unit,
    onDeleteTripConfirm: (Int) -> Unit,
    onRetryClick: () -> Unit,
    onClearDeleteError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tripToDelete by remember { mutableStateOf<TripDto?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Zaplanowane, 1: Odbyte
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            uiState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onRetryClick) {
                        Text("Spróbuj ponownie")
                    }
                }
            }

            else -> {
                val now = LocalDate.now()
                val (completedTrips, plannedTrips) = uiState.trips.partition { trip ->
                    val dateStr = trip.end_date?.takeIf { it.isNotBlank() } ?: trip.start_date
                    try {
                        val cleanDate = dateStr.substringBefore("T").substringBefore(" ")
                        val localDate = LocalDate.parse(cleanDate, DateTimeFormatter.ISO_LOCAL_DATE)
                        localDate.isBefore(now)
                    } catch (_: Exception) {
                        false
                    }
                }

                val currentList = if (selectedTab == 0) plannedTrips else completedTrips

                Column(modifier = Modifier.fillMaxSize()) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Zaplanowane (${plannedTrips.size})") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Odbyte (${completedTrips.size})") }
                        )
                    }

                    if (currentList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (selectedTab == 0) "Brak zaplanowanych podróży" else "Brak odbytych podróży",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(currentList) { trip ->
                                TripItemCard(
                                    trip = trip,
                                    onClick = { onTripDetailsClick(trip.id) },
                                    onEditClick = { onEditTripClick(trip.id) },
                                    onDeleteClick = { tripToDelete = trip },
                                    onPointsClick = { onPointsClick(trip.id) },
                                    onMapClick = {
                                        Toast.makeText(context, "Mapa trasy: ${trip.name} (w przyszłości)", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.deleteError != null) {
            AlertDialog(
                onDismissRequest = onClearDeleteError,
                title = { Text("Błąd usuwania") },
                text = { Text(uiState.deleteError) },
                confirmButton = {
                    TextButton(onClick = onClearDeleteError) {
                        Text("OK")
                    }
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }

        tripToDelete?.let { trip ->
            AlertDialog(
                onDismissRequest = { tripToDelete = null },
                title = { Text("Usuń podróż") },
                text = { Text("Czy na pewno chcesz usunąć podróż \"${trip.name}\"?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteTripConfirm(trip.id)
                            tripToDelete = null
                        }
                    ) {
                        Text("Usuń", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { tripToDelete = null }) {
                        Text("Anuluj")
                    }
                },
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
fun TripItemCard(
    trip: TripDto,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPointsClick: () -> Unit,
    onMapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = trip.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (!trip.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = trip.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trip.start_date.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Data: ${trip.start_date}${if (!trip.end_date.isNullOrBlank()) " - ${trip.end_date}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
            ) {
                TextButton(onClick = onPointsClick) {
                    Text("Punkty")
                }
                TextButton(onClick = onMapClick) {
                    Text("Mapa")
                }
                TextButton(onClick = onEditClick) {
                    Text("Edytuj")
                }
                TextButton(onClick = onDeleteClick) {
                    Text("Usuń", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
internal fun TripDateAndDescription(trip: TripDto) {
    val dateText = if (trip.end_date.isNullOrBlank()) {
        "Od: ${trip.start_date}"
    } else {
        "${trip.start_date} — ${trip.end_date}"
    }

    Text(
        text = dateText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary
    )

    if (!trip.description.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = trip.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
