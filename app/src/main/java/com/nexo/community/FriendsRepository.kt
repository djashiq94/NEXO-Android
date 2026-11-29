package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoFriendListMember(
    @SerialName("user_id")
    val userId: String,

    @SerialName("member_id")
    val memberId: Long,

    val username: String? = null,

    @SerialName("first_name")
    val firstName: String? = null,

    @SerialName("last_name")
    val lastName: String? = null,

    @SerialName("profile_photo_url")
    val profilePhotoUrl: String? = null,

    val bio: String? = null,
    val city: String? = null,
    val hometown: String? = null,

    @SerialName("friend_since")
    val friendSince: String? = null,

    @SerialName("is_following")
    val isFollowing: Boolean = false,

    @SerialName("is_followed_by")
    val isFollowedBy: Boolean = false
)

data class NexoFriendsResult(
    val success: Boolean,
    val friends: List<NexoFriendListMember> = emptyList(),
    val error: String? = null
)

object FriendsRepository {

    suspend fun loadMyFriends(
        limit: Int = 50,
        offset: Int = 0
    ): NexoFriendsResult {
        return try {
            val friends = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_get_my_friends",
                    parameters = buildJsonObject {
                        put("p_limit", limit.coerceIn(1, 100))
                        put("p_offset", offset.coerceAtLeast(0))
                    }
                )
                .decodeList<NexoFriendListMember>()

            NexoFriendsResult(
                success = true,
                friends = friends
            )

        } catch (e: Exception) {
            NexoFriendsResult(
                success = false,
                error = e.message ?: "Unable to load friends."
            )
        }
    }
}
