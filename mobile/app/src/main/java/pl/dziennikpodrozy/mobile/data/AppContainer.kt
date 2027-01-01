package pl.dziennikpodrozy.mobile.data

import android.content.Context
import io.ktor.client.HttpClient
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.local.SharedPreferencesTripPhotoLinksStore
import pl.dziennikpodrozy.mobile.data.local.TripPhotoLinksStore
import pl.dziennikpodrozy.mobile.data.remote.ApiClient
import pl.dziennikpodrozy.mobile.data.repository.AuthRepository
import pl.dziennikpodrozy.mobile.data.repository.FriendRepository
import pl.dziennikpodrozy.mobile.data.repository.GeocodingRepository
import pl.dziennikpodrozy.mobile.data.repository.StatsRepository
import pl.dziennikpodrozy.mobile.data.repository.TripRepository
import pl.dziennikpodrozy.mobile.data.session.SecureTokenStorage
import pl.dziennikpodrozy.mobile.data.session.SessionManager
import pl.dziennikpodrozy.mobile.data.session.SessionStore
import pl.dziennikpodrozy.mobile.data.repository.PublicProfileRepository

interface AppContainer {
    val apiConfig: ApiConfig
    val httpClient: HttpClient
    val sessionStore: SessionStore
    val authRepository: AuthRepository
    val statsRepository: StatsRepository
    val tripRepository: TripRepository
    val placeRepository: pl.dziennikpodrozy.mobile.data.repository.PlaceRepository
    val legRepository: pl.dziennikpodrozy.mobile.data.repository.LegRepository
    val friendRepository: FriendRepository
    val publicProfileRepository: PublicProfileRepository
    val geocodingRepository: GeocodingRepository
    val tripPhotoLinksStore: TripPhotoLinksStore
}

class DefaultAppContainer(context: Context) : AppContainer {
    override val apiConfig: ApiConfig by lazy { ApiConfig() }
    override val httpClient: HttpClient by lazy { ApiClient.create() }
    override val sessionStore: SessionStore by lazy {
        SessionManager(SecureTokenStorage(context.applicationContext))
    }
    override val authRepository: AuthRepository by lazy {
        AuthRepository(httpClient, apiConfig, sessionStore)
    }
    override val statsRepository: StatsRepository by lazy {
        StatsRepository(httpClient, apiConfig, sessionStore)
    }
    override val tripRepository: TripRepository by lazy {
        TripRepository(httpClient, apiConfig, sessionStore)
    }
    override val placeRepository: pl.dziennikpodrozy.mobile.data.repository.PlaceRepository by lazy {
        pl.dziennikpodrozy.mobile.data.repository.PlaceRepository(httpClient, apiConfig, sessionStore)
    }
    override val legRepository: pl.dziennikpodrozy.mobile.data.repository.LegRepository by lazy {
        pl.dziennikpodrozy.mobile.data.repository.LegRepository(httpClient, apiConfig, sessionStore)
    }
    override val friendRepository: FriendRepository by lazy {
        FriendRepository(httpClient, apiConfig, sessionStore)
    }
    override val publicProfileRepository: PublicProfileRepository by lazy {
        PublicProfileRepository(httpClient, apiConfig)
    }
    override val geocodingRepository: GeocodingRepository by lazy {
        GeocodingRepository(httpClient, apiConfig)
    }
    override val tripPhotoLinksStore: TripPhotoLinksStore by lazy {
        SharedPreferencesTripPhotoLinksStore(
            context.applicationContext.getSharedPreferences("trip_photo_links", Context.MODE_PRIVATE)
        )
    }
}
