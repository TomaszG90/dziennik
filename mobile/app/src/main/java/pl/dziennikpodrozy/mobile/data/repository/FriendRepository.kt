package pl.dziennikpodrozy.mobile.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.dziennikpodrozy.mobile.data.config.ApiConfig
import pl.dziennikpodrozy.mobile.data.remote.ApiError
import pl.dziennikpodrozy.mobile.data.remote.ApiExceptionMapper
import pl.dziennikpodrozy.mobile.data.remote.dto.*
import pl.dziennikpodrozy.mobile.data.session.SessionStore

class FriendRepository(
    private val client: HttpClient,
    private val apiConfig: ApiConfig,
    private val sessionManager: SessionStore
) {
    private fun getAuthTokenHeader(): String {
        val token = sessionManager.getToken()
        return if (!token.isNullOrBlank()) "Bearer $token" else ""
    }

    suspend fun getFriends(): List<FriendDto> {
        val response = client.get("${apiConfig.baseUrl}/friends") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
        }
        if (response.status.isSuccess()) {
            return response.body<FriendsListResponseDto>().data
        }
        handleErrorResponse(response)
    }

    suspend fun removeFriend(userId: Int) {
        val response = client.delete("${apiConfig.baseUrl}/friends/$userId") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
        }
        if (response.status.isSuccess()) return
        handleErrorResponse(response)
    }

    suspend fun getFriendRequests(direction: String): List<FriendRequestDto> {
        val response = client.get("${apiConfig.baseUrl}/friend-requests") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
            parameter("direction", direction)
        }
        if (response.status.isSuccess()) {
            return response.body<FriendRequestsListResponseDto>().data
        }
        handleErrorResponse(response)
    }

    suspend fun sendFriendRequest(userId: Int): FriendRequestDto {
        val response = client.post("${apiConfig.baseUrl}/friend-requests") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
            contentType(ContentType.Application.Json)
            setBody(mapOf("user_id" to userId))
        }
        if (response.status.isSuccess()) {
            return response.body<FriendRequestResponseDto>().data
        }
        handleErrorResponse(response)
    }

    suspend fun updateFriendRequest(requestId: Int, action: String): FriendRequestDto {
        val response = client.patch("${apiConfig.baseUrl}/friend-requests/$requestId") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
            contentType(ContentType.Application.Json)
            setBody(mapOf("action" to action))
        }
        if (response.status.isSuccess()) {
            return response.body<FriendRequestResponseDto>().data
        }
        handleErrorResponse(response)
    }

    suspend fun cancelFriendRequest(requestId: Int) {
        val response = client.delete("${apiConfig.baseUrl}/friend-requests/$requestId") {
            header(HttpHeaders.Authorization, getAuthTokenHeader())
        }
        if (response.status.isSuccess()) return
        handleErrorResponse(response)
    }

    suspend fun searchPublicUsers(
        search: String,
        page: Int = 1
    ): PublicProfilesPageDto {
        val response = client.get("${apiConfig.baseUrl}/public/users") {
            parameter("search", search)
            parameter("page", page)
        }

        if (response.status.isSuccess()) {
            return response.body<PublicProfilesPageDto>()
        }

        handleErrorResponse(response)
    }

    private suspend fun handleErrorResponse(response: HttpResponse): Nothing {
        val error = try {
            Json.decodeFromString<ApiError>(response.bodyAsText())
        } catch (_: SerializationException) {
            null
        }

        throw ApiExceptionMapper.map(
            statusCode = response.status.value,
            error = error
        )
    }
}