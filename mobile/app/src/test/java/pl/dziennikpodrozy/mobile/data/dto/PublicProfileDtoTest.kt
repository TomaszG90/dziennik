package pl.dziennikpodrozy.mobile.data.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.dziennikpodrozy.mobile.data.remote.dto.PublicProfileDto

class PublicProfileDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    @Test
    fun `should deserialize public profile when name is hidden`() {
        val response = """
            {
                "id": 15,
                "city": "Legnica",
                "first_name": null,
                "last_name": null
            }
        """.trimIndent()

        val profile = json.decodeFromString<PublicProfileDto>(response)

        assertEquals(15, profile.id)
        assertEquals(null, profile.name)
        assertEquals("Legnica", profile.city)
    }
}