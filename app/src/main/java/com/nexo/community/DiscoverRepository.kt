package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoDiscoverMember(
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

    @SerialName("is_friend")
    val isFriend: Boolean = false,

    @SerialName("is_following")
    val isFollowing: Boolean = false,

    @SerialName("is_followed_by")
    val isFollowedBy: Boolean = false,

    @SerialName("outgoing_request_pending")
    val outgoingRequestPending: Boolean = false,

    @SerialName("incoming_request_pending")
    val incomingRequestPending: Boolean = false
)

data class NexoDiscoverResult(
    val success: Boolean,
    val members: List<NexoDiscoverMember> = emptyList(),
    val error: String? = null
)

object DiscoverRepository {

    suspend fun searchMembers(
        search: String,
        limit: Int = 20,
        offset: Int = 0
    ): NexoDiscoverResult {

        return try {
            val safeLimit = limit.coerceIn(1, 50)
            val safeOffset = offset.coerceAtLeast(0)

            val members = NexoSupabase.client
                .postgrest
                .rpc(
                    function = "nexo_discover_members",
                    parameters = buildJsonObject {
                        put("p_search", search.trim())
                        put("p_limit", safeLimit)
                        put("p_offset", safeOffset)
                    }
                )
                .decodeList<NexoDiscoverMember>()

            NexoDiscoverResult(
                success = true,
                members = members
            )

        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoDiscoverResult(
                success = false,
                error = e.message ?: "Unable to search members."
            )
        }
    }
}
