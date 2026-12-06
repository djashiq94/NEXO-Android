package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.coroutines.CancellationException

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

@Serializable
data class NexoCustomFriendAudienceMember(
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
    @SerialName("is_selected")
    val isSelected: Boolean = false
)

data class NexoFriendsResult(
    val success: Boolean,
    val friends: List<NexoFriendListMember> = emptyList(),
    val error: String? = null
)

object FriendsRepository {

    suspend fun loadAllCustomFriendAudienceMembers(): List<NexoCustomFriendAudienceMember> {
        val allMembers = mutableListOf<NexoCustomFriendAudienceMember>()
        var offset = 0
        val pageSize = 100

        while (true) {
            val page = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_friend_list_custom_audience_list",
                    parameters = buildJsonObject {
                        put("p_limit", pageSize)
                        put("p_offset", offset)
                    }
                )
                .decodeList<NexoCustomFriendAudienceMember>()

            allMembers.addAll(page)
            if (page.size < pageSize) break
            offset += page.size
        }

        return allMembers
    }

    suspend fun saveCustomFriendListAudience(selectedUserIds: Set<String>) {
        require(selectedUserIds.size <= 500) {
            "You can select up to 500 friends."
        }

        NexoSupabase.client.postgrest.rpc(
            function = "nexo_friend_list_custom_audience_save",
            parameters = buildJsonObject {
                put(
                    "p_viewer_user_ids",
                    buildJsonArray {
                        selectedUserIds.sorted().forEach { add(JsonPrimitive(it)) }
                    }
                )
            }
        )
    }


    suspend fun loadMemberFriends(
        targetUserId: String,
        limit: Int = 50,
        offset: Int = 0
    ): NexoFriendsResult {
        if (targetUserId.isBlank()) {
            return NexoFriendsResult(
                success = false,
                error = "Member friend list is unavailable."
            )
        }

        return try {
            val friends = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_get_member_friends",
                    parameters = buildJsonObject {
                        put("p_target_user_id", targetUserId)
                        put("p_limit", limit.coerceIn(1, 100))
                        put("p_offset", offset.coerceAtLeast(0))
                    }
                )
                .decodeList<NexoFriendListMember>()

            NexoFriendsResult(
                success = true,
                friends = friends
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoFriendsResult(
                success = false,
                error = e.message ?: "Unable to load this member's friends."
            )
        }
    }


    suspend fun loadMemberFollowList(
        targetUserId: String,
        listType: String,
        limit: Int = 50,
        offset: Int = 0
    ): NexoFriendsResult {
        if (targetUserId.isBlank() || listType !in setOf("followers", "following")) {
            return NexoFriendsResult(
                success = false,
                error = "This member's list is unavailable."
            )
        }

        return try {
            val members = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_get_member_follow_list",
                    parameters = buildJsonObject {
                        put("p_target_user_id", targetUserId)
                        put("p_list_type", listType)
                        put("p_limit", limit.coerceIn(1, 100))
                        put("p_offset", offset.coerceAtLeast(0))
                    }
                )
                .decodeList<NexoFriendListMember>()

            NexoFriendsResult(
                success = true,
                friends = members
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoFriendsResult(
                success = false,
                error = e.message ?: "Unable to load this member's list."
            )
        }
    }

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

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoFriendsResult(
                success = false,
                error = e.message ?: "Unable to load friends."
            )
        }
    }
}
