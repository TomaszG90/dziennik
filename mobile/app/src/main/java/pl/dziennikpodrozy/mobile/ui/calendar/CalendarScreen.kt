package pl.dziennikpodrozy.mobile.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import pl.dziennikpodrozy.mobile.R
import pl.dziennikpodrozy.mobile.data.remote.dto.TripDto
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold
import pl.dziennikpodrozy.mobile.ui.navigation.Screen

private val polishLocale = Locale.forLanguageTag("pl-PL")

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    navController: NavHostController,
    onCreateTripClick: () -> Unit,
    onTripClick: (Int) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadTrips()
    }

    AppDrawerScaffold(
        title = stringResource(R.string.menu_calendar),
        currentRoute = Screen.Calendar.route,
        navController = navController,
        onLogout = onLogout,
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(
                onClick = onCreateTripClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        },
        modifier = modifier
    ) { innerPadding ->
        when {
            uiState.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            uiState.errorMessage != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Button(onClick = { viewModel.loadTrips() }) {
                    Text(stringResource(R.string.calendar_retry))
                }
            }

            else -> CalendarContent(
                trips = uiState.trips,
                onTripClick = onTripClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@Composable
private fun CalendarContent(
    trips: List<TripDto>,
    onTripClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var visibleMonthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selectedDateKey by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var isMonthPickerOpen by rememberSaveable { mutableStateOf(false) }
    val visibleMonth = remember(visibleMonthKey) { YearMonth.parse(visibleMonthKey) }
    val selectedDate = remember(selectedDateKey) { LocalDate.parse(selectedDateKey) }
    val markedDates = remember(trips, visibleMonth) {
        trips.flatMapTo(mutableSetOf()) { it.datesIn(visibleMonth) }
    }
    val selectedDayTrips = remember(trips, selectedDate) {
        trips.filter { it.covers(selectedDate) }
    }
    val selectedDateLabel = selectedDate.format(DateTimeFormatter.ofPattern("d MMMM", polishLocale))

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CalendarMonthCard(
                month = visibleMonth,
                selectedDate = selectedDate,
                markedDates = markedDates,
                onMonthChange = { month ->
                    visibleMonthKey = month.toString()
                    selectedDateKey = month.atDay(1).toString()
                },
                onMonthTitleClick = { isMonthPickerOpen = true }
            ) { date -> selectedDateKey = date.toString() }
        }
        item {
            Text(
                text = stringResource(R.string.calendar_selected_date_trips, selectedDateLabel),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (selectedDayTrips.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.calendar_no_trips_on_date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(selectedDayTrips, key = { it.id }) { trip ->
                CalendarTripCard(trip = trip, onClick = { onTripClick(trip.id) })
            }
        }
    }

    if (isMonthPickerOpen) {
        MonthYearPickerDialog(
            selectedMonth = visibleMonth,
            onDismiss = { isMonthPickerOpen = false },
            onMonthSelected = { month ->
                visibleMonthKey = month.toString()
                selectedDateKey = month.atDay(1).toString()
                isMonthPickerOpen = false
            }
        )
    }
}

@Composable
private fun MonthYearPickerDialog(
    selectedMonth: YearMonth,
    onDismiss: () -> Unit,
    onMonthSelected: (YearMonth) -> Unit
) {
    var yearText by rememberSaveable(selectedMonth) { mutableStateOf(selectedMonth.year.toString()) }
    var selectedMonthValue by rememberSaveable(selectedMonth) {
        mutableIntStateOf(selectedMonth.monthValue)
    }
    val year = yearText.toIntOrNull()?.takeIf { it in 1..9999 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.calendar_picker_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { value -> yearText = value.filter { it in '0'..'9' }.take(4) },
                    label = { Text(stringResource(R.string.calendar_picker_year)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.calendar_picker_month),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                )
                Month.entries.chunked(2).forEach { months ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        months.forEach { month ->
                            FilterChip(
                                selected = selectedMonthValue == month.value,
                                onClick = { selectedMonthValue = month.value },
                                label = {
                                    Text(
                                        month.getDisplayName(TextStyle.FULL_STANDALONE, polishLocale)
                                            .replaceFirstChar {
                                                if (it.isLowerCase()) it.titlecase(polishLocale) else it.toString()
                                            }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = year != null,
                onClick = {
                    year?.let { onMonthSelected(YearMonth.of(it, selectedMonthValue)) }
                }
            ) {
                Text(stringResource(R.string.calendar_picker_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.calendar_picker_cancel))
            }
        }
    )
}

@Composable
private fun CalendarMonthCard(
    month: YearMonth,
    selectedDate: LocalDate,
    markedDates: Set<LocalDate>,
    onMonthChange: (YearMonth) -> Unit,
    onMonthTitleClick: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val monthLabel = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", polishLocale))
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(polishLocale) else it.toString() }
    val offset = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val numberOfCells = ((offset + month.lengthOfMonth() + 6) / 7) * 7
    val dates = (0 until numberOfCells).map { index ->
        val dayOfMonth = (index - offset) + 1
        if (dayOfMonth in (1..month.lengthOfMonth())) month.atDay(dayOfMonth) else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.calendar_previous_month)
                    )
                }
                TextButton(onClick = onMonthTitleClick) {
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(R.string.calendar_picker_title)
                    )
                }
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.calendar_next_month)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DayOfWeek.entries.forEach { dayOfWeek ->
                    Text(
                        text = dayOfWeek.getDisplayName(TextStyle.SHORT, polishLocale).replace(".", ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                dates.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        week.forEach { date ->
                            if (date == null) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                CalendarDayCell(
                                    date = date,
                                    isSelected = date == selectedDate,
                                    hasTrips = date in markedDates,
                                    onClick = { onDateSelected(date) },
                                    modifier = Modifier.weight(1f).aspectRatio(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    isSelected: Boolean,
    hasTrips: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        hasTrips -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasTrips -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val scheduledTripLabel = stringResource(R.string.calendar_trip_scheduled)
    val accessibilityDescription = buildString {
        append(date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", polishLocale)))
        if (hasTrips) append(", ").append(scheduledTripLabel)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = accessibilityDescription
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = textColor
        )
        if (hasTrips) {
            Spacer(modifier = Modifier.size(3.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun CalendarTripCard(trip: TripDto, onClick: () -> Unit) {
    val startDate = parseTripDate(trip.start_date)?.format(DateTimeFormatter.ofPattern("d MMM yyyy", polishLocale))
        ?: trip.start_date
    val endDate = parseTripDate(trip.end_date)?.format(DateTimeFormatter.ofPattern("d MMM yyyy", polishLocale))
    val dateRange = if (endDate == null || endDate == startDate) startDate else "$startDate — $endDate"

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = trip.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.calendar_trip_dates, dateRange),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (!trip.description.isNullOrBlank()) {
                Text(
                    text = trip.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
