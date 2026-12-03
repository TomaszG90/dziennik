package pl.dziennikpodrozy.mobile.ui.home

import android.content.res.Configuration
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import pl.dziennikpodrozy.mobile.R
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateProfileRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.nullableTextPatch
import pl.dziennikpodrozy.mobile.ui.navigation.AppDrawerScaffold
import pl.dziennikpodrozy.mobile.ui.navigation.Screen
import pl.dziennikpodrozy.mobile.ui.theme.DziennikPodrozyTheme

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    navController: NavHostController,
    onNavigateToTrips: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onLoggedOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAvatarDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyInfoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.profileSaved) {
        if (uiState.profileSaved) {
            showEditProfileDialog = false
            viewModel.resetProfileSaveResult()
        }
    }

    LaunchedEffect(uiState.isLoggedOut) {
        if (uiState.isLoggedOut) {
            onLoggedOut()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadUserProfile()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showAvatarDialog) {
        AlertDialog(
            onDismissRequest = {
                viewModel.loadUserProfile()
                showAvatarDialog = false
            },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Wybierz awatar")
                    IconButton(onClick = {
                        viewModel.loadUserProfile()
                        showAvatarDialog = false
                    }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Zamknij wybór awatara"
                        )
                    }
                }
            },
            text = {
                val baseUrl = uiState.apiBaseUrl.substringBefore("/api")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Wybierz nowy awatar z dostępnych opcji:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    val avatars = (1..10).map { "$it.png" }
                    val chunks = avatars.chunked(3)
                    for (chunk in chunks) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (avatarFile in chunk) {
                                val optionUrl = "$baseUrl/avatars/$avatarFile"
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(enabled = !uiState.isLoadingUser) {
                                            viewModel.updateAvatar(avatarFile)
                                            showAvatarDialog = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = optionUrl,
                                        contentDescription = avatarFile,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        placeholder = painterResource(id = android.R.drawable.ic_menu_gallery),
                                        error = painterResource(id = android.R.drawable.ic_menu_report_image)
                                    )
                                }

                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarDialog = false }) {
                    Text("Anuluj")
                }
            }
        )
    }

    if (showPrivacyInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyInfoDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Ustawienia prywatności") },
            text = {
                Text(
                    text = "Ustawienia prywatności możesz zmienić w menu → Ustawienia → Prywatność.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyInfoDialog = false }) {
                    Text("Rozumiem")
                }
            }
        )
    }

    uiState.user?.let { user ->
        if (showEditProfileDialog) {
            val original = remember(user.id) { user }
            val isSaving = uiState.isSavingProfile
            val fieldErrors = uiState.profileFieldErrors
            var name by rememberSaveable(user.id) { mutableStateOf(user.name) }
            var firstName by rememberSaveable(user.id) { mutableStateOf(user.first_name.orEmpty()) }
            var lastName by rememberSaveable(user.id) { mutableStateOf(user.last_name.orEmpty()) }
            var city by rememberSaveable(user.id) { mutableStateOf(user.city.orEmpty()) }
            var birthDate by rememberSaveable(user.id) { mutableStateOf(user.birth_date.orEmpty()) }
            var isPublic by rememberSaveable(user.id) {
                mutableStateOf(user.profile_visibility != "private")
            }

            AlertDialog(
                onDismissRequest = {
                    if (!isSaving) showEditProfileDialog = false
                },
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Edytuj profil")
                        IconButton(enabled = !isSaving, onClick = { showEditProfileDialog = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Zamknij edycję profilu"
                            )
                        }
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.profileSaveError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nazwa użytkownika") },
                            enabled = !isSaving,
                            isError = "name" in fieldErrors,
                            supportingText = fieldErrors["name"]?.firstOrNull()?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("Imię") },
                            enabled = !isSaving,
                            isError = "first_name" in fieldErrors,
                            supportingText = fieldErrors["first_name"]?.firstOrNull()?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("Nazwisko") },
                            enabled = !isSaving,
                            isError = "last_name" in fieldErrors,
                            supportingText = fieldErrors["last_name"]?.firstOrNull()?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("Miasto") },
                            enabled = !isSaving,
                            isError = "city" in fieldErrors,
                            supportingText = fieldErrors["city"]?.firstOrNull()?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = birthDate,
                            onValueChange = { birthDate = it },
                            label = { Text("Data urodzenia (RRRR-MM-DD)") },
                            enabled = !isSaving,
                            isError = "birth_date" in fieldErrors,
                            supportingText = fieldErrors["birth_date"]?.firstOrNull()?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isPublic) "Profil publiczny" else "Profil prywatny",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Switch(
                                checked = isPublic,
                                enabled = !isSaving,
                                onCheckedChange = { isPublic = it }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !isSaving && !uiState.isLoadingUser, onClick = {
                        viewModel.updateProfile(
                            UpdateProfileRequestDto(
                                name = name.trim(),
                                first_name = nullableTextPatch(firstName, original.first_name),
                                last_name = nullableTextPatch(lastName, original.last_name),
                                city = nullableTextPatch(city, original.city),
                                birth_date = nullableTextPatch(birthDate, original.birth_date),
                                profile_visibility = if (isPublic) "public" else "private"
                            )
                        )
                    }) {
                        Text(if (isSaving) "Zapisywanie…" else "Zapisz")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !isSaving, onClick = { showEditProfileDialog = false }) {
                        Text("Anuluj")
                    }
                }
            )
        }
    }

    HomeContent(
        uiState = uiState,
        navController = navController,
        onLogout = { viewModel.logout() },
        onOpenAvatarDialog = { showAvatarDialog = true },
        onEditProfile = {
            viewModel.resetProfileSaveResult()
            showEditProfileDialog = true
        },
        onPrivacyInfoClick = { showPrivacyInfoDialog = true },
        onNavigateToTrips = onNavigateToTrips,
        onNavigateToAbout = onNavigateToAbout,
        modifier = modifier
    )
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    navController: NavHostController,
    onLogout: () -> Unit,
    onOpenAvatarDialog: () -> Unit,
    onEditProfile: () -> Unit,
    onPrivacyInfoClick: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDrawerScaffold(
        title = stringResource(R.string.menu_profile),
        currentRoute = Screen.Home.route,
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
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            uiState.logoutError?.let { logoutError ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = logoutError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (uiState.isLoadingUser) {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp))
            } else {
                uiState.userError?.let { userError ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        Text(
                            text = userError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            uiState.user?.let { user ->
                val avatarUrl = remember(user.avatar_path, user.updated_at, uiState.apiBaseUrl) {
                    val path = user.avatar_path.orEmpty()
                    val baseUrl = uiState.apiBaseUrl.substringBefore("/api")
                    val url = when {
                        path.isBlank() -> null
                        path.startsWith("http://") || path.startsWith("https://") -> path
                        path.startsWith("/") -> "$baseUrl$path"
                        path.startsWith("avatars/") -> "$baseUrl/$path"
                        path.startsWith("storage/") -> "$baseUrl/$path"
                        else -> "$baseUrl/avatars/$path"
                    }
                    Log.d("AvatarDebug", "avatar_path: $path, baseUrl: $baseUrl, resolvedUrl: $url")
                    url?.let { resolved ->
                        "$resolved?v=${user.updated_at.orEmpty()}"
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { onOpenAvatarDialog() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (!avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = "Avatar",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(id = android.R.drawable.ic_menu_gallery),
                                    error = painterResource(id = android.R.drawable.ic_menu_report_image)
                                )
                            } else {
                                Text(
                                    text = user.name.take(2).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onOpenAvatarDialog) {
                            Text("Zmień awatar")
                        }
                        OutlinedButton(onClick = onEditProfile) {
                            Text("Edytuj profil")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Informacje publiczne profilu",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = onPrivacyInfoClick,
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Informacja o ustawieniach prywatności",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))

                        if (!user.first_name.isNullOrBlank() || !user.last_name.isNullOrBlank()) {
                            ProfileInfoRow(
                                label = "Imię i nazwisko",
                                value = "${user.first_name.orEmpty()} ${user.last_name.orEmpty()}".trim()
                            )
                        }
                        if (!user.city.isNullOrBlank()) {
                            ProfileInfoRow(label = "Miasto", value = user.city)
                        }
                        if (!user.birth_date.isNullOrBlank()) {
                            ProfileInfoRow(label = "Data urodzenia", value = user.birth_date)
                        }
                        if (!user.profile_visibility.isNullOrBlank()) {
                            ProfileInfoRow(label = "Widoczność profilu", value = user.profile_visibility)
                        }
                        if (!user.created_at.isNullOrBlank()) {
                            ProfileInfoRow(
                                label = "Data rejestracji",
                                value = user.created_at.substringBefore("T")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onNavigateToTrips,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(text = stringResource(R.string.menu_trips))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onNavigateToAbout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "O aplikacji")
            }
        }
    }
}

@Composable
fun ProfileInfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun HomeScreenPreview() {
    DziennikPodrozyTheme {
        HomeContent(
            uiState = HomeUiState(appName = "Dziennik Podróży"),
            navController = rememberNavController(),
            onLogout = {},
            onOpenAvatarDialog = {},
            onEditProfile = {},
            onPrivacyInfoClick = {},
            onNavigateToTrips = {},
            onNavigateToAbout = {}
        )
    }
}
