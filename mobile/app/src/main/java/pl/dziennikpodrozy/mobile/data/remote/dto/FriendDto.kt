package pl.dziennikpodrozy.mobile.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FriendDto(
    val id: Int,
    val name: String,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
internal data class FriendsListResponseDto(
    val data: List<FriendDto>
)

@Serializable
data class FriendRequestDto(
    val id: Int,
    val status: String,
    @SerialName("sender_id") val senderId: Int,
    @SerialName("recipient_id") val recipientId: Int,
    val user: PublicProfileDto? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
internal data class FriendRequestsListResponseDto(
    val data: List<FriendRequestDto>
)

@Serializable
internal data class FriendRequestResponseDto(
    val data: FriendRequestDto
)

@Serializable
data class PublicProfileDto(
    val id: Int,
    val name: String? = null,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    val city: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("profile_visibility") val profileVisibility: String? = null
)

@Serializable
data class PublicProfilesPageDto(
    val data: List<PublicProfileDto>,
    val meta: TripsPageMeta? = null
)
