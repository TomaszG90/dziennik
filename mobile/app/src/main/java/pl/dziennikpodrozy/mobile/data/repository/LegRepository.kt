package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.CreateLegRequestDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.LegsListResponseDto
import pl.dziennikpodrozy.mobile.data.remote.dto.UpdateLegRequestDto
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class LegRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig,
    private val sessionStore: SessionStore
) {
    suspend fun getLegs(tripId: Int): List<LegDto> {
        val response = client.get(legsUrl(tripId)) { authorize() }
        return response.requireSuccess().body<LegsListResponseDto>().data
    }

    suspend fun getLeg(tripId: Int, legId: Int): LegDto {
        val response = client.get("${legsUrl(tripId)}/$legId") { authorize() }
        return response.requireSuccess().body<LegResponseDto>().data
    }

    suspend fun createLeg(tripId: Int, request: CreateLegRequestDto): LegDto {
        val response = client.post(legsUrl(tripId)) {
            authorize()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return response.requireSuccess().body<LegResponseDto>().data
    }

    suspend fun updateLeg(tripId: Int, legId: Int, request: UpdateLegRequestDto): LegDto {
        val response = client.patch("${legsUrl(tripId)}/$legId") {
            authorize()
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return response.requireSuccess().body<LegResponseDto>().data
    }

    suspend fun deleteLeg(tripId: Int, legId: Int) {
        client.delete("${legsUrl(tripId)}/$legId") { authorize() }.requireSuccess()
    }

    private fun legsUrl(tripId: Int): String = "${apiConfig.baseUrl}/trips/$tripId/legs"

    private fun HttpRequestBuilder.authorize() {
        val token = sessionStore.getToken()
        if (!token.isNullOrBlank()) bearerAuth(token)
    }

    private suspend fun HttpResponse.requireSuccess(): HttpResponse {
        if (status.isSuccess()) return this

        val error = try {
            Json.decodeFromString<ApiError>(bodyAsText())
        } catch (_: SerializationException) {
            null
        }
        throw ApiExceptionMapper.map(status.value, error)
    }
}
