package pl.dziennikpodrozy.mobile.ui.trips

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.dziennikpodrozy.mobile.data.remote.dto.LegDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegTransport
import pl.dziennikpodrozy.mobile.ui.components.MapLegItem
import pl.dziennikpodrozy.mobile.ui.components.MapPlaceItem
import pl.dziennikpodrozy.mobile.ui.components.TripMapView
import java.net.URI
import java.net.URISyntaxException
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailsScreen(
    viewModel: TripDetailsViewModel,
    onNavigateBack: () -> Unit,
    onAddPlace: () -> Unit,
    onEditPlace: (Int) -> Unit,
    onAddLeg: () -> Unit,
    onEditLeg: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trip = state.trip
    val errorMessage = state.errorMessage
    var pendingDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingDelete = state.places.firstOrNull { it.id == pendingDeleteId }
    var pendingLegDeleteId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingLegDelete = state.legs.firstOrNull { it.id == pendingLegDeleteId }
    var pendingPhotoLink by rememberSaveable { mutableStateOf<String?>(null) }
    val uriHandler = LocalUriHandler.current
    val placesById = state.places.associateBy { it.id }
    val placePositions = state.places.withIndex().associate { it.value.id to it.index }
    val legsByToPlaceId = state.legs.groupBy { it.toPlaceId }
    val legsWithoutDestination = state.legs.filter { it.toPlaceId !in placesById }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Szczegóły podróży") },
                navigationIcon = {
                    TextButton(onClick = onNavigateBack) {
                        Text("← Wstecz", color = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            if (trip?.isGuest == false && !state.isChangingTripDetails) {
                ExtendedFloatingActionButton(
                    onClick = onAddPlace,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text("Dodaj miejsce")
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                errorMessage != null -> TripDetailsError(errorMessage, viewModel::loadDetails)
                trip != null -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DetailsCard {
                            Text(trip.name, style = MaterialTheme.typography.titleLarge)
                            TripDateAndDescription(trip)
                        }
                    }
                    item {
                        Text("Mapa trasy", style = MaterialTheme.typography.titleLarge)
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            TripMapView(
                                places = state.places.map { p ->
                                    MapPlaceItem(
                                        id = p.id,
                                        name = p.name,
                                        latitude = p.latitude.toDoubleOrNull(),
                                        longitude = p.longitude.toDoubleOrNull()
                                    )
                                },
                                legs = state.legs.map { l ->
                                    MapLegItem(
                                        id = l.id,
                                        transport = l.transport,
                                        geometry = l.geometry
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                            )
                        }
                    }
                    item {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Trasa podróży", style = MaterialTheme.typography.titleLarge)
                                if (state.isReordering) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                }
                            }
                            if (!trip.isGuest) {
                                TextButton(
                                    onClick = onAddLeg,
                                    enabled = state.places.size >= 2 && !state.isChangingTripDetails
                                ) {
                                    Text("Dodaj odcinek")
                                }
                            }
                        }
                    }
                    if (state.places.isEmpty()) {
                        item {
                            DetailsCard {
                                Text(
                                    "Ta podróż nie ma jeszcze zapisanych miejsc.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    itemsIndexed(state.places, key = { _, place -> "place-${place.id}" }) { index, place ->
                        val incomingLegs = legsByToPlaceId[place.id].orEmpty()
                            .sortedBy { placePositions[it.fromPlaceId] ?: -1 }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            incomingLegs.forEach { leg ->
                                val from = placesById[leg.fromPlaceId]?.name ?: "Miejsce ${leg.fromPlaceId}"
                                Box(modifier = Modifier.padding(start = 28.dp)) {
                                    TripLegDetailsCard(
                                        leg = leg,
                                        from = from,
                                        to = place.name,
                                        canManage = !trip.isGuest,
                                        actionsEnabled = !state.isChangingTripDetails,
                                        isDeleting = state.deletingLegId == leg.id,
                                        onTransportSelected = { viewModel.updateLegTransport(leg.id, it) },
                                        onEdit = { onEditLeg(leg.id) },
                                        onDelete = { pendingLegDeleteId = leg.id }
                                    )
                                }
                            }
                            DetailsCard {
                                Text(place.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    listOfNotNull(
                                        formatCoordinateWithDirection(place.latitude, "N", "S"),
                                        formatCoordinateWithDirection(place.longitude, "E", "W"),
                                        place.countryCode
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!trip.isGuest) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        if (state.places.size > 1) {
                                            TextButton(
                                                onClick = { viewModel.movePlaceUp(place.id) },
                                                enabled = !state.isChangingTripDetails && index > 0
                                            ) {
                                                Text("W górę")
                                            }
                                            TextButton(
                                                onClick = { viewModel.movePlaceDown(place.id) },
                                                enabled = !state.isChangingTripDetails && index < state.places.lastIndex
                                            ) {
                                                Text("W dół")
                                            }
                                        }
                                        TextButton(
                                            onClick = { onEditPlace(place.id) },
                                            enabled = !state.isChangingTripDetails
                                        ) {
                                            Text("Edytuj")
                                        }
                                        TextButton(
                                            onClick = { pendingDeleteId = place.id },
                                            enabled = !state.isChangingTripDetails
                                        ) {
                                            if (state.deletingPlaceId == place.id) {
                                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Text("Usuń", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (legsWithoutDestination.isNotEmpty()) {
                        items(legsWithoutDestination, key = { "leg-${it.id}" }) { leg ->
                            val from = placesById[leg.fromPlaceId]?.name ?: "Miejsce ${leg.fromPlaceId}"
                            Box(modifier = Modifier.padding(start = 28.dp)) {
                                TripLegDetailsCard(
                                    leg = leg,
                                    from = from,
                                    to = "Miejsce ${leg.toPlaceId}",
                                    canManage = !trip.isGuest,
                                    actionsEnabled = !state.isChangingTripDetails,
                                    isDeleting = state.deletingLegId == leg.id,
                                    onTransportSelected = { transport ->
                                        viewModel.updateLegTransport(leg.id, transport)
                                    },
                                    onEdit = { onEditLeg(leg.id) },
                                    onDelete = { pendingLegDeleteId = leg.id }
                                )
                            }
                        }
                    }
                    if (!trip.isGuest && state.places.size < 2) {
                        item {
                            Text(LEG_POINTS_REQUIRED, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    val legsError = state.legsError
                    when {
                        state.isLoadingLegs -> item {
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        }
                        legsError != null -> item {
                            DetailsCard {
                                Text(legsError, color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = viewModel::loadLegs) {
                                    Text("Spróbuj ponownie")
                                }
                            }
                        }
                        state.legs.isEmpty() -> item {
                            DetailsCard {
                                Text(
                                    "Ta podróż nie ma jeszcze zapisanych odcinków.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    item {
                        TripPhotoLinksCard(
                            links = state.photoLinks,
                            error = state.photoLinkError,
                            onAddLink = viewModel::addPhotoLink,
                            onRemoveLink = viewModel::removePhotoLink,
                            onClearError = viewModel::clearPhotoLinkError,
                            onOpenLink = { pendingPhotoLink = it }
                        )
                    }
                }
            }
        }
    }

    if (pendingDelete != null && trip?.isGuest == false) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Usuwanie miejsca") },
            text = { Text("Czy na pewno chcesz usunąć miejsce „${pendingDelete.name}”?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteId = null
                    viewModel.deletePlace(pendingDelete.id)
                }) {
                    Text("Usuń", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Anuluj") }
            }
        )
    }

    if (pendingLegDelete != null && trip?.isGuest == false) {
        val from = placesById[pendingLegDelete.fromPlaceId]?.name ?: "Miejsce ${pendingLegDelete.fromPlaceId}"
        val to = placesById[pendingLegDelete.toPlaceId]?.name ?: "Miejsce ${pendingLegDelete.toPlaceId}"
        AlertDialog(
            onDismissRequest = { pendingLegDeleteId = null },
            title = { Text("Usuwanie odcinka") },
            text = { Text("Czy na pewno chcesz usunąć odcinek „$from → $to”?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingLegDeleteId = null
                    viewModel.deleteLeg(pendingLegDelete.id)
                }) {
                    Text("Usuń", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLegDeleteId = null }) { Text("Anuluj") }
            }
        )
    }

    state.deleteLegError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearDeleteLegError,
            title = { Text("Błąd usuwania odcinka") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearDeleteLegError) { Text("OK") }
            }
        )
    }

    state.deleteError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearDeleteError,
            title = { Text("Błąd usuwania") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearDeleteError) { Text("OK") }
            }
        )
    }

    state.reorderError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearReorderError,
            title = { Text("Błąd zmiany kolejności") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = viewModel::clearReorderError) { Text("OK") }
            }
        )
    }

    pendingPhotoLink?.let { link ->
        AlertDialog(
            onDismissRequest = { pendingPhotoLink = null },
            title = { Text("Otworzyć zewnętrzny portal?") },
            text = { Text("Link prowadzi do ${photoPortalLabel(link)}. Otworzyć go w przeglądarce?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingPhotoLink = null
                    try {
                        uriHandler.openUri(link)
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showPhotoLinkError("Nie znaleziono aplikacji do otwarcia tego linku.")
                    } catch (_: IllegalArgumentException) {
                        viewModel.showPhotoLinkError("Nie udało się otworzyć tego linku.")
                    }
                }) {
                    Text("Otwórz link")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoLink = null }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun TripPhotoLinksCard(
    links: List<String>,
    error: String?,
    onAddLink: (String) -> Boolean,
    onRemoveLink: (String) -> Unit,
    onClearError: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }

    DetailsCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zdjęcia z podróży", style = MaterialTheme.typography.titleMedium)
            Text(
                "Dodaj linki do albumów ze zdjęciami, np. Google Photos lub Flickr.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    onClearError()
                },
                label = { Text("Link do albumu ze zdjęciami") },
                placeholder = { Text("https://… lub www…") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { if (onAddLink(input)) input = "" },
                enabled = input.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Dodaj link")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (links.isEmpty()) {
                Text("Linki do albumów pojawią się tutaj.", style = MaterialTheme.typography.bodySmall)
            } else {
                links.forEach { link ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onOpenLink(link) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                photoPortalLabel(link),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { onRemoveLink(link) }) {
                            Text("Usuń", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private fun photoPortalLabel(link: String): String = try {
    URI(link).host?.removePrefix("www.") ?: link
} catch (_: URISyntaxException) {
    link
}

@Composable
private fun TripLegDetailsCard(
    leg: LegDto,
    from: String,
    to: String,
    canManage: Boolean,
    actionsEnabled: Boolean,
    isDeleting: Boolean,
    onTransportSelected: (LegTransport) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val distance = leg.distance?.toDoubleOrNull()?.let {
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("pl-PL"))
        "${formatter.format(it)} km"
    }

    DetailsCard {
        Text("$from → $to", style = MaterialTheme.typography.titleMedium)
        Text(
            listOfNotNull(transportLabel(leg.transport), distance).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (canManage) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var transportMenuExpanded by rememberSaveable(leg.id) { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { transportMenuExpanded = true },
                        enabled = actionsEnabled
                    ) {
                        Text("Transport: ${transportLabel(leg.transport)}")
                    }
                    DropdownMenu(
                        expanded = transportMenuExpanded,
                        onDismissRequest = { transportMenuExpanded = false }
                    ) {
                        val transports = listOf(
                            LegTransport.Car to "Samochód",
                            LegTransport.Walking to "Pieszo",
                            LegTransport.Plane to "Samolot",
                            LegTransport.Train to "Pociąg",
                            LegTransport.Other to "Inny"
                        )
                        transports.forEach { (transport, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    transportMenuExpanded = false
                                    onTransportSelected(transport)
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit, enabled = actionsEnabled) {
                        Text("Edytuj")
                    }
                    TextButton(onClick = onDelete, enabled = actionsEnabled) {
                        if (isDeleting) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Usuń", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

internal fun formatCoordinateWithDirection(
    value: String?,
    positiveDirection: String,
    negativeDirection: String
): String? = value?.toDoubleOrNull()?.let {
    formatCoordinateWithDirection(it, positiveDirection, negativeDirection)
} ?: value

internal fun formatCoordinateWithDirection(
    value: Double,
    positiveDirection: String,
    negativeDirection: String
): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("pl-PL")).apply {
        isGroupingUsed = false
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val direction = if (value < 0) negativeDirection else positiveDirection
    return "${formatter.format(abs(value))}°$direction"
}

internal fun transportLabel(transport: String): String = when (transport.trim().lowercase()) {
    "walking" -> "Pieszo"
    "car" -> "Samochód"
    "plane" -> "Samolot"
    "train" -> "Pociąg"
    "other", "" -> "Inny"
    else -> transport
}

@Composable
internal fun TripDetailsError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
        }
        Button(onClick = onRetry) {
            Text("Spróbuj ponownie")
        }
    }
}
