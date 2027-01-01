package pl.dziennikpodrozy.mobile.ui.navigation

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import pl.dziennikpodrozy.mobile.ui.map.UserMapScreen
import pl.dziennikpodrozy.mobile.ui.map.UserMapViewModel
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import pl.dziennikpodrozy.mobile.R
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository
import pl.dziennikpodrozy.mobile.ui.friends.FriendsScreen
import pl.dziennikpodrozy.mobile.ui.friends.FriendsViewModel
import pl.dziennikpodrozy.mobile.ui.friends.SearchFriendsScreen
import pl.dziennikpodrozy.mobile.ui.friends.SearchFriendsViewModel
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository
import pl.dziennikpodrozy.mobile.data.repository.StatsRepository
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import pl.dziennikpodrozy.mobile.ui.auth.ForgotPasswordScreen
import pl.dziennikpodrozy.mobile.ui.auth.LoginScreen
import pl.dziennikpodrozy.mobile.ui.auth.LoginViewModel
import pl.dziennikpodrozy.mobile.ui.auth.PasswordResetViewModel
import pl.dziennikpodrozy.mobile.ui.auth.RegisterScreen
import pl.dziennikpodrozy.mobile.ui.auth.RegisterViewModel
import pl.dziennikpodrozy.mobile.ui.auth.ResetPasswordScreen
import pl.dziennikpodrozy.mobile.ui.home.HomeScreen
import pl.dziennikpodrozy.mobile.ui.home.HomeViewModel
import pl.dziennikpodrozy.mobile.ui.settings.PrivacyScreen
import pl.dziennikpodrozy.mobile.ui.settings.SettingsScreen
import pl.dziennikpodrozy.mobile.ui.statistics.StatisticsScreen
import pl.dziennikpodrozy.mobile.ui.statistics.StatisticsViewModel
import pl.dziennikpodrozy.mobile.ui.trips.TripFormScreen
import pl.dziennikpodrozy.mobile.ui.trips.TripFormViewModel
import pl.dziennikpodrozy.mobile.ui.trips.TripPointsScreen
import pl.dziennikpodrozy.mobile.ui.trips.TripPointsViewModel
import pl.dziennikpodrozy.mobile.ui.calendar.CalendarScreen
import pl.dziennikpodrozy.mobile.ui.calendar.CalendarViewModel
import pl.dziennikpodrozy.mobile.ui.trips.TripsScreen
import pl.dziennikpodrozy.mobile.ui.trips.TripsViewModel
import pl.dziennikpodrozy.mobile.ui.theme.ThemeMode
import pl.dziennikpodrozy.mobile.data.repository.PublicProfileRepository
import pl.dziennikpodrozy.mobile.ui.profile.PublicProfileViewModel
import pl.dziennikpodrozy.mobile.ui.profile.PublicProfileScreen

sealed class Screen(val route: String) {
    data object Welcome : Screen("welcome")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object ForgotPassword : Screen("forgot-password")
    data object ResetPassword : Screen("reset-password?email={email}&token={token}") {
        fun createRoute(email: String = "", token: String = ""): String =
            "reset-password?email=${Uri.encode(email)}&token=${Uri.encode(token)}"
    }
    data object Home : Screen("home")
    data object Friends : Screen("friends")
    data object SearchFriends : Screen("friends/search")

    data object PublicProfile : Screen("public-profile/{userId}?isFriend={isFriend}") {
        fun createRoute(userId: Int, isFriend: Boolean = false): String =
            "public-profile/$userId?isFriend=$isFriend"
    }
    data object Trips : Screen("trips")
    data object UserMap : Screen("map")
    data object Statistics : Screen("statistics")
    data object TripDetails : Screen("trips/{tripId}") {
        fun createRoute(tripId: Int): String = "trips/$tripId"
    }
    data object PlaceForm : Screen("trips/{tripId}/place-form?placeId={placeId}") {
        fun createRoute(tripId: Int, placeId: Int? = null): String =
            "trips/$tripId/place-form" + (placeId?.let { "?placeId=$it" } ?: "")
    }
    data object LegForm : Screen("trips/{tripId}/leg-form?legId={legId}") {
        fun createRoute(tripId: Int, legId: Int? = null): String =
            "trips/$tripId/leg-form" + (legId?.let { "?legId=$it" } ?: "")
    }
    data object CreateTrip : Screen("trips/create")
    data object EditTrip : Screen("trips/{tripId}/edit") {
        fun createRoute(tripId: Int): String = "trips/$tripId/edit"
    }
    data object TripPoints : Screen("trips/{tripId}/points") {
        fun createRoute(tripId: Int): String = "trips/$tripId/points"
    }
    data object Calendar : Screen("calendar")
    data object Settings : Screen("settings")
    data object Privacy : Screen("settings/privacy")
    data object About : Screen("about")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawerScaffold(
    title: String,
    currentRoute: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.app_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))

                val itemColors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedContainerColor = Color.Transparent,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_profile)) },
                    selected = currentRoute == Screen.Home.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Home.route) {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_friends)) },
                    selected = currentRoute == Screen.Friends.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Friends.route) {
                            navController.navigate(Screen.Friends.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Group, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_search_friends)) },
                    selected = currentRoute == Screen.SearchFriends.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.SearchFriends.route) {
                            navController.navigate(Screen.SearchFriends.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_trips)) },
                    selected = currentRoute == Screen.Trips.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Trips.route) {
                            navController.navigate(Screen.Trips.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_statistics)) },
                    selected = currentRoute == Screen.Statistics.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Statistics.route) {
                            navController.navigate(Screen.Statistics.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text("Mapa podróży") },
                    selected = currentRoute == Screen.UserMap.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.UserMap.route) {
                            navController.navigate(Screen.UserMap.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Map, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_calendar)) },
                    selected = currentRoute == Screen.Calendar.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Calendar.route) {
                            navController.navigate(Screen.Calendar.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_settings)) },
                    selected = currentRoute == Screen.Settings.route,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (currentRoute != Screen.Settings.route) {
                            navController.navigate(Screen.Settings.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.menu_logout)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onLogout()
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                    colors = itemColors,
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                )
            }
        },
        modifier = modifier
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = {
                            scope.launch {
                                if (drawerState.isOpen) drawerState.close() else drawerState.open()
                            }
                        }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Home.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close to Profile")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            },
            floatingActionButton = floatingActionButton
        ) { innerPadding ->
            content(innerPadding)
        }
    }
}

private const val PLACE_SAVED = "placeSaved"
private const val LEG_SAVED = "legSaved"

@Composable
fun AppNavGraph(
    authRepository: AuthRepository,
    statsRepository: StatsRepository,
    tripRepository: TripRepository? = null,
    apiConfig: ApiConfig = ApiConfig(),
    navController: NavHostController = rememberNavController(),
    placeRepository: pl.dziennikpodrozy.mobile.data.repository.PlaceRepository? = null,
    legRepository: pl.dziennikpodrozy.mobile.data.repository.LegRepository? = null,
    friendRepository: FriendRepository? = null,
    publicProfileRepository: PublicProfileRepository? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    geocodingRepository: pl.dziennikpodrozy.mobile.data.repository.GeocodingRepository? = null,
    tripPhotoLinksStore: pl.dziennikpodrozy.mobile.data.local.TripPhotoLinksStore? = null
) {
    val startDestination = remember(authRepository) {
        if (authRepository.hasActiveSession()) Screen.Home.route else Screen.Welcome.route
    }
    val scope = rememberCoroutineScope()

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Welcome.route) {
            WelcomeScreen(
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.Login.route) {
            val viewModel: LoginViewModel = viewModel(
                factory = LoginViewModel.provideFactory(authRepository)
            )
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                },
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.ForgotPassword.route) {
            val viewModel: PasswordResetViewModel = viewModel(
                factory = PasswordResetViewModel.provideFactory(authRepository)
            )
            ForgotPasswordScreen(
                viewModel = viewModel,
                onNavigateToReset = { email ->
                    navController.navigate(Screen.ResetPassword.createRoute(email))
                },
                onNavigateToLogin = {
                    if (!navController.popBackStack(Screen.Login.route, inclusive = false)) {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.ForgotPassword.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(
            route = Screen.ResetPassword.route,
            arguments = listOf(
                navArgument("email") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("token") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val email = backStackEntry.arguments?.getString("email").orEmpty()
            val token = backStackEntry.arguments?.getString("token").orEmpty()
            val viewModel: PasswordResetViewModel = viewModel(
                factory = PasswordResetViewModel.provideFactory(
                    authRepository = authRepository,
                    initialEmail = email,
                    initialToken = token
                )
            )
            ResetPasswordScreen(
                viewModel = viewModel,
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Login.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.Register.route) {
            val viewModel: RegisterViewModel = viewModel(
                factory = RegisterViewModel.provideFactory(authRepository)
            )
            RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = {
                    if (!navController.popBackStack(Screen.Login.route, inclusive = false)) {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Register.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(Screen.Home.route) {
            val viewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.provideFactory(apiConfig, authRepository)
            )
            HomeScreen(
                viewModel = viewModel,
                navController = navController,
                onNavigateToTrips = { navController.navigate(Screen.Trips.route) },
                onNavigateToAbout = { navController.navigate(Screen.About.route) },
                onLoggedOut = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.Friends.route) {
            if (friendRepository != null) {
                val viewModel: FriendsViewModel = viewModel(
                    factory = FriendsViewModel.provideFactory(friendRepository)
                )
                FriendsScreen(
                    viewModel = viewModel,
                    currentRoute = Screen.Friends.route,
                    navController = navController,
                    onProfileClick = { userId ->
                        navController.navigate(
                            Screen.PublicProfile.createRoute(userId, isFriend = true)
                        )
                    },
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(Screen.SearchFriends.route) {
            if (friendRepository != null) {
                val viewModel: SearchFriendsViewModel = viewModel(
                    factory = SearchFriendsViewModel.provideFactory(friendRepository)
                )

                SearchFriendsScreen(
                    viewModel = viewModel,
                    currentRoute = Screen.SearchFriends.route,
                    navController = navController,
                    onProfileClick = { userId ->
                        navController.navigate(
                            Screen.PublicProfile.createRoute(userId)
                        )
                    },
                    onLogout = {
                        scope.launch {
                            authRepository.logout()

                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }

        composable(
            route = Screen.PublicProfile.route,
            arguments = listOf(
                navArgument("userId") {
                    type = NavType.IntType
                },
                navArgument("isFriend") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getInt("userId")
            val isFriend = backStackEntry.arguments?.getBoolean("isFriend") ?: false

            if (userId != null && publicProfileRepository != null) {
                val profileViewModel: PublicProfileViewModel = viewModel(
                    factory = PublicProfileViewModel.provideFactory(
                        userId = userId,
                        repository = publicProfileRepository,
                        friendRepository = friendRepository
                    )
                )

                PublicProfileScreen(
                    viewModel = profileViewModel,
                    isFriend = isFriend,
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        composable(Screen.Statistics.route) {
            val viewModel: StatisticsViewModel = viewModel(
                factory = StatisticsViewModel.provideFactory(statsRepository)
            )
            StatisticsScreen(
                viewModel = viewModel,
                navController = navController,
                onLogout = {
                    scope.launch {
                        authRepository.logout()
                        navController.navigate(Screen.Login.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(Screen.Calendar.route) {
            if (tripRepository != null) {
                val viewModel: CalendarViewModel = viewModel(
                    factory = CalendarViewModel.provideFactory(tripRepository)
                )
                CalendarScreen(
                    viewModel = viewModel,
                    navController = navController,
                    onCreateTripClick = { navController.navigate(Screen.CreateTrip.route) },
                    onTripClick = { tripId ->
                        val destination = if (placeRepository == null || legRepository == null) {
                            Screen.EditTrip.createRoute(tripId)
                        } else {
                            Screen.TripDetails.createRoute(tripId)
                        }
                        navController.navigate(destination)
                    },
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            } else {
                PlaceholderScreen(
                    title = stringResource(R.string.menu_calendar),
                    currentRoute = Screen.Calendar.route,
                    navController = navController,
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                navController = navController,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onPrivacyClick = { navController.navigate(Screen.Privacy.route) },
                onLogout = {
                    scope.launch {
                        authRepository.logout()
                        navController.navigate(Screen.Login.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(Screen.Privacy.route) {
            val viewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.provideFactory(apiConfig, authRepository)
            )
            PrivacyScreen(
                viewModel = viewModel,
                navController = navController,
                onLogout = {
                    scope.launch {
                        authRepository.logout()
                        navController.navigate(Screen.Login.route) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(Screen.UserMap.route) {
            if (tripRepository != null) {
                val viewModel: UserMapViewModel = viewModel(
                    factory = UserMapViewModel.provideFactory(tripRepository)
                )
                UserMapScreen(
                    viewModel = viewModel,
                    currentRoute = Screen.UserMap.route,
                    navController = navController,
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(Screen.Trips.route) {
            if (tripRepository != null) {
                val viewModel: TripsViewModel = viewModel(
                    factory = TripsViewModel.provideFactory(tripRepository)
                )
                TripsScreen(
                    viewModel = viewModel,
                    onCreateTripClick = { navController.navigate(Screen.CreateTrip.route) },
                    onEditTripClick = { tripId -> navController.navigate(Screen.EditTrip.createRoute(tripId)) },
                    onTripDetailsClick = { tripId ->
                        val destination = if (placeRepository == null || legRepository == null) {
                            Screen.EditTrip.createRoute(tripId)
                        } else {
                            Screen.TripDetails.createRoute(tripId)
                        }
                        navController.navigate(destination)
                    },
                    onPointsClick = { tripId ->
                        val destination = if (placeRepository == null || legRepository == null) {
                            Screen.TripPoints.createRoute(tripId)
                        } else {
                            Screen.TripDetails.createRoute(tripId)
                        }
                        navController.navigate(destination)
                    },
                    navController = navController,
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            navController.navigate(Screen.Login.route) {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
        composable(
            route = Screen.TripDetails.route,
            arguments = listOf(navArgument("tripId") { type = NavType.IntType })
        ) { backStackEntry ->
            if (tripRepository != null && placeRepository != null && legRepository != null && tripPhotoLinksStore != null) {
                val tripId = requireNotNull(backStackEntry.arguments).getInt("tripId")
                val viewModel: pl.dziennikpodrozy.mobile.ui.trips.TripDetailsViewModel = viewModel(
                    factory = pl.dziennikpodrozy.mobile.ui.trips.TripDetailsViewModel.provideFactory(
                        tripId,
                        tripRepository,
                        placeRepository,
                        legRepository,
                        tripPhotoLinksStore
                    )
                )
                val savedState = backStackEntry.savedStateHandle
                val placeSaved by savedState.getStateFlow(PLACE_SAVED, false).collectAsStateWithLifecycle()
                LaunchedEffect(placeSaved) {
                    if (placeSaved) {
                        viewModel.loadDetails()
                        savedState[PLACE_SAVED] = false
                    }
                }
                val legSaved by savedState.getStateFlow(LEG_SAVED, false).collectAsStateWithLifecycle()
                LaunchedEffect(legSaved) {
                    if (legSaved) {
                        viewModel.loadLegs()
                        savedState[LEG_SAVED] = false
                    }
                }
                pl.dziennikpodrozy.mobile.ui.trips.TripDetailsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onAddPlace = { navController.navigate(Screen.PlaceForm.createRoute(tripId)) },
                    onEditPlace = { placeId -> navController.navigate(Screen.PlaceForm.createRoute(tripId, placeId)) },
                    onAddLeg = { navController.navigate(Screen.LegForm.createRoute(tripId)) },
                    onEditLeg = { legId -> navController.navigate(Screen.LegForm.createRoute(tripId, legId)) }
                )
            }
        }
        composable(
            route = Screen.PlaceForm.route,
            arguments = listOf(
                navArgument("tripId") { type = NavType.IntType },
                navArgument("placeId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            if (placeRepository != null && legRepository != null && geocodingRepository != null) {
                val arguments = requireNotNull(backStackEntry.arguments)
                val tripId = arguments.getInt("tripId")
                val placeId = arguments.getInt("placeId").takeIf { it > 0 }
                val viewModel: pl.dziennikpodrozy.mobile.ui.trips.PlaceFormViewModel = viewModel(
                    factory = pl.dziennikpodrozy.mobile.ui.trips.PlaceFormViewModel.provideFactory(
                        tripId,
                        placeId,
                        placeRepository,
                        legRepository,
                        geocodingRepository
                    )
                )
                pl.dziennikpodrozy.mobile.ui.trips.PlaceFormScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onSaveSuccess = {
                        navController.previousBackStackEntry?.savedStateHandle?.set(PLACE_SAVED, true)
                        navController.popBackStack()
                    }
                )
            }
        }
        composable(
            route = Screen.LegForm.route,
            arguments = listOf(
                navArgument("tripId") { type = NavType.IntType },
                navArgument("legId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { backStackEntry ->
            if (placeRepository != null && legRepository != null) {
                val arguments = requireNotNull(backStackEntry.arguments)
                val tripId = arguments.getInt("tripId")
                val legId = arguments.getInt("legId").takeIf { it > 0 }
                val viewModel: pl.dziennikpodrozy.mobile.ui.trips.LegFormViewModel = viewModel(
                    factory = pl.dziennikpodrozy.mobile.ui.trips.LegFormViewModel.provideFactory(tripId, legId, placeRepository, legRepository)
                )
                pl.dziennikpodrozy.mobile.ui.trips.LegFormScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onSaveSuccess = {
                        navController.previousBackStackEntry?.savedStateHandle?.set(LEG_SAVED, true)
                        navController.popBackStack()
                    }
                )
            }
        }
        composable(Screen.CreateTrip.route) {
            if (tripRepository != null) {
                val viewModel: TripFormViewModel = viewModel(
                    factory = TripFormViewModel.provideFactory(tripRepository)
                )
                TripFormScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onSaveSuccess = { navController.popBackStack() }
                )
            }
        }
        composable(
            route = Screen.EditTrip.route,
            arguments = listOf(
                navArgument("tripId") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->
            val tripId = backStackEntry.arguments?.getInt("tripId") ?: 0
            if (tripRepository != null) {
                val viewModel: TripFormViewModel = viewModel(
                    factory = TripFormViewModel.provideFactory(tripRepository, tripId)
                )
                TripFormScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onSaveSuccess = { navController.popBackStack() }
                )
            }
        }
        composable(
            route = Screen.TripPoints.route,
            arguments = listOf(
                navArgument("tripId") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->
            val tripId = backStackEntry.arguments?.getInt("tripId") ?: 0
            if (tripRepository != null) {
                val viewModel: TripPointsViewModel = viewModel(
                    factory = TripPointsViewModel.provideFactory(tripRepository, tripId)
                )
                TripPointsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
        composable(Screen.About.route) {
            AboutScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(15000L)
        onNavigateToLogin()
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clickable { onNavigateToLogin() },
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🗺️",
                style = MaterialTheme.typography.displayLarge,
                fontSize = 96.sp
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.app_title),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.demo_version_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    currentRoute: String,
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppDrawerScaffold(
        title = title,
        currentRoute = currentRoute,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.placeholder_content),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("O aplikacji") },
                navigationIcon = {
                    TextButton(onClick = onNavigateBack) {
                        Text(
                            text = stringResource(R.string.back_button),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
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
            Text(
                text = "🗺️",
                style = MaterialTheme.typography.displayMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.app_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.demo_version_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            androidx.compose.material3.Card(
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Cel projektu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Aplikacja „Dziennik Podróży” to projekt akademicki realizowany w ramach studiów informatycznych w roku akademickim 2026. Jej głównym celem jest umożliwienie użytkownikom wygodnego dokumentowania wyjazdów, planowania tras, archiwizowania odwiedzonych miejsc oraz dzielenia się wspomnieniami.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            androidx.compose.material3.Card(
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Główne założenia i funkcjonalności",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• Zarządzanie podróżami: tworzenie, edycja oraz przeglądanie historii wyjazdów z datami i opisami.\n" +
                                "• Miejsca i odcinki: rejestrowanie punktów podróży wraz z wyznaczaniem odcinków i środków transportu (samochód, pociąg, samolot, pieszo).\n" +
                                "• Integracja z API REST: bezpieczna synchronizacja danych z backendem Laravel w architekturze kontenerowej Docker.\n" +
                                "• Konta i prywatność: personalizacja profilu, wybór awatara oraz precyzyjne ustawienia widoczności danych publicznych i prywatnych.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            androidx.compose.material3.Card(
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Technologie",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Natywna aplikacja Android napisana w języku Kotlin z wykorzystaniem deklaratywnego UI Jetpack Compose, Material Design 3, biblioteki sieciowej Ktor Client, architektury MVVM oraz biblioteki Coil do asynchronicznego ładowania grafik.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Wróć do ekranu głównego")
            }
        }
    }
}
