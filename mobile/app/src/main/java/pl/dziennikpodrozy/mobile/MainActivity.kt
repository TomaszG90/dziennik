package pl.dziennikpodrozy.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil.Coil
import coil.ImageLoader
import okhttp3.OkHttpClient
import pl.dziennikpodrozy.mobile.data.DefaultAppContainer
import pl.dziennikpodrozy.mobile.ui.navigation.AppNavGraph
import pl.dziennikpodrozy.mobile.ui.theme.DziennikPodrozyTheme

class MainActivity : ComponentActivity() {
    private val appContainer by lazy { DefaultAppContainer(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            DziennikPodrozyTheme {
                AppNavGraph(
                    authRepository = appContainer.authRepository,
                    tripRepository = appContainer.tripRepository,
                    placeRepository = appContainer.placeRepository,
                    legRepository = appContainer.legRepository,
                    apiConfig = appContainer.apiConfig
                )
            }
        }
    }
}
