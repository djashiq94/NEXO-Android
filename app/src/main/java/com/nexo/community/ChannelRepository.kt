package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoBroadcastChannel(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("channel_title") val title: String,
    @SerialName("channel_description") val description: String? = null,
    @SerialName("subscriber_count") val subscriberCount: Long = 0,
    @SerialName("is_subscribed") val isSubscribed: Boolean = false,
    @SerialName("is_publisher") val isPublisher: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoChannelMember(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("member_role") val memberRole: String,
    @SerialName("joined_at") val joinedAt: String? = null
)

object ChannelRepository {
    private fun requireUser() {
        check(!MessagingRepository.currentUserId().isNullOrBlank()) {
            "Please sign in to use broadcast channels."
        }
    }

    suspend fun discover(
        search: String = "",
        limit: Int = 50,
        offset: Int = 0
    ): List<NexoBroadcastChannel> {
        requireUser()
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_discover",
            buildJsonObject {
                put("p_search", search.trim())
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceIn(0, 5000))
            }
        ).decodeList<NexoBroadcastChannel>()
    }

    suspend fun create(title: String, description: String?): String {
        requireUser()
        require(title.isNotBlank() && title.trim().length <= 80) {
            "Enter a channel name up to 80 characters."
        }
        require((description?.length ?: 0) <= 500) {
            "The channel description must be 500 characters or fewer."
        }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_create",
            buildJsonObject {
                put("p_title", title.trim())
                put("p_description", description?.trim().orEmpty())
            }
        ).decodeAs<String>()
    }

    suspend fun join(conversationId: String): Boolean {
        requireUser()
        require(conversationId.isNotBlank()) { "Invalid channel." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_join",
            buildJsonObject { put("p_conversation_id", conversationId) }
        ).decodeAs<Boolean>()
    }

    suspend fun leave(conversationId: String): Boolean {
        requireUser()
        require(conversationId.isNotBlank()) { "Invalid channel." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_leave",
            buildJsonObject { put("p_conversation_id", conversationId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadMembers(conversationId: String): List<NexoChannelMember> {
        requireUser()
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_get_members",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_limit", 100)
                put("p_offset", 0)
            }
        ).decodeList<NexoChannelMember>()
    }

    suspend fun setPublisher(
        conversationId: String,
        userId: String,
        isPublisher: Boolean
    ): Boolean {
        requireUser()
        return NexoSupabase.client.postgrest.rpc(
            "nexo_channels_set_publisher",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_target_user_id", userId)
                put("p_is_publisher", isPublisher)
            }
        ).decodeAs<Boolean>()
    }
}
