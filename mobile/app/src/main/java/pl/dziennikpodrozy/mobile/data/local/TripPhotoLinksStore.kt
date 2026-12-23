package pl.dziennikpodrozy.mobile.data.local

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

interface TripPhotoLinksStore {
    fun getPhotoLinks(tripId: Int): List<String>
    fun savePhotoLinks(tripId: Int, links: List<String>)
}

class SharedPreferencesTripPhotoLinksStore(
    private val preferences: SharedPreferences
) : TripPhotoLinksStore {
    override fun getPhotoLinks(tripId: Int): List<String> {
        val stored = preferences.getString(storageKey(tripId), null) ?: return emptyList()
        return Json.decodeFromString<PhotoLinksPayload>(stored).photoLinks
    }

    override fun savePhotoLinks(tripId: Int, links: List<String>) {
        val encoded = Json.encodeToString(PhotoLinksPayload(links))
        preferences.edit { putString(storageKey(tripId), encoded) }
    }

    private fun storageKey(tripId: Int) = "trip-details-$tripId-photos"
}

@Serializable
private data class PhotoLinksPayload(val photoLinks: List<String>)
