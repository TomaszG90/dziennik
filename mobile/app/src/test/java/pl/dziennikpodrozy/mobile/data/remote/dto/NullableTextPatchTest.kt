package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class NullableTextPatchTest {
    private val json = Json { explicitNulls = false }

    @Test
    fun `profile patch clears erased values and omits unchanged fields`() {
        val patch = UpdateProfileRequestDto(
            first_name = nullableTextPatch(" ", "Anna"),
            last_name = nullableTextPatch(" Kowalska ", "Kowalska"),
            city = nullableTextPatch("", "Legnica"),
            birth_date = nullableTextPatch("", "1995-02-01")
        )

        assertEquals(
            json.parseToJsonElement("""{"first_name":null,"city":null,"birth_date":null}"""),
            json.parseToJsonElement(json.encodeToString(patch))
        )
    }

    @Test
    fun `trip patch clears optional values while create preserves omitted defaults`() {
        val patch = UpdateTripRequestDto(
            end_date = nullableTextPatch("", "2025-12-11"),
            description = nullableTextPatch("  ", "Opis")
        )
        val create = CreateTripRequestDto(name = "Wyjazd", start_date = "2025-12-10")

        assertEquals(
            json.parseToJsonElement("""{"end_date":null,"description":null}"""),
            json.parseToJsonElement(json.encodeToString(patch))
        )
        assertEquals(
            json.parseToJsonElement("""{"name":"Wyjazd","start_date":"2025-12-10"}"""),
            json.parseToJsonElement(json.encodeToString(create))
        )
    }
}
