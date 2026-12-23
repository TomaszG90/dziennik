package pl.dziennikpodrozy.mobile.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto

@Composable
internal fun PublicProfileScreen(
    viewModel: PublicProfileViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Button(
            onClick = onBack,
            modifier = Modifier.padding(16.dp)
        ) {
            Text("Wróć")
        }

        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            state.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(state.errorMessage ?: "Wystąpił błąd")
                    Button(onClick = viewModel::retry) {
                        Text("Spróbuj ponownie")
                    }
                }
            }

            state.profile != null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = state.profile!!.name ?: "Użytkownik",
                            style = MaterialTheme.typography.headlineMedium
                        )

                        state.profile!!.city?.let {
                            Text("Miasto: $it")
                        }

                        state.profile!!.birthDate?.let {
                            Text("Data urodzenia: $it")
                        }
                    }

                    item {
                        Text(
                            text = "Statystyki",
                            style = MaterialTheme.typography.titleLarge
                        )

                        state.stats?.let { stats ->
                            Text("Liczba podróży: ${stats.tripsCount}")
                            Text("Liczba odwiedzonych miejsc: ${stats.placesCount}")
                            Text("Łączny dystans: ${stats.totalDistance}")
                            Text("Odwiedzone kraje: ${stats.countries.joinToString()}")
                        }
                    }

                    item {
                        Text(
                            text = "Publiczne podróże",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    if (state.trips.isEmpty()) {
                        item {
                            Text("Ten użytkownik nie ma jeszcze publicznych podróży.")
                        }
                    } else {
                        items(state.trips) { trip ->
                            PublicTripCard(trip)
                        }
                    }
                    if (state.hasMoreTrips) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                state.loadMoreErrorMessage?.let { message ->
                                    Text(
                                        text = message,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Button(
                                    onClick = viewModel::loadMoreTrips,
                                    enabled = !state.isLoadingMore
                                ) {
                                    Text(
                                        if (state.isLoadingMore) {
                                            "Ładowanie..."
                                        } else {
                                            "Załaduj więcej"
                                        }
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

@Composable
private fun PublicTripCard(trip: TripDto) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = trip.name,
                style = MaterialTheme.typography.titleMedium
            )
            Text("Od: ${trip.start_date}")
            trip.end_date?.let {
                Text("Do: $it")
            }
            trip.description?.let {
                Text(it)
            }
        }
    }
}