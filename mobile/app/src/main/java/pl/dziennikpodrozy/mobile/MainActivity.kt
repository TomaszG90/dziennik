package pl.dziennikpodrozy.mobile

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil.Coil
import coil.ImageLoader
import okhttp3.OkHttpClient
import pl.dziennikpodrozy.mobile.data.DefaultAppContainer
import pl.dziennikpodrozy.mobile.ui.navigation.AppNavGraph
import pl.dziennikpodrozy.mobile.ui.theme.DziennikPodrozyTheme
import pl.dziennikpodrozy.mobile.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    private val appContainer by lazy { DefaultAppContainer(applicationContext) }
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences("dziennik_settings", MODE_PRIVATE)
        themeMode = ThemeMode.entries.firstOrNull {
            it.key == preferences.getString("theme_mode", ThemeMode.SYSTEM.key)
        } ?: ThemeMode.SYSTEM

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val token = appContainer.sessionStore.getToken()
                val request = if (!token.isNullOrBlank()) {
                    original.newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                } else {
                    original
                }
                chain.proceed(request)
            }
            .build()

        val imageLoader = ImageLoader.Builder(applicationContext)
            .okHttpClient(okHttpClient)
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            DziennikPodrozyTheme(
                darkTheme = when (themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                }
            ) {
                AppNavGraph(
                    authRepository = appContainer.authRepository,
                    statsRepository = appContainer.statsRepository,
                    tripRepository = appContainer.tripRepository,
                    placeRepository = appContainer.placeRepository,
                    legRepository = appContainer.legRepository,
                    geocodingRepository = appContainer.geocodingRepository,
                    tripPhotoLinksStore = appContainer.tripPhotoLinksStore,
                    friendRepository = appContainer.friendRepository,
                    publicProfileRepository = appContainer.publicProfileRepository,
                    apiConfig = appContainer.apiConfig,
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        preferences.edit().putString("theme_mode", mode.key).apply()
                    }
                )
            }
        }
    }
}
