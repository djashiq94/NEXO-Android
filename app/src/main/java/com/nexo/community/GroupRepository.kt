package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoGroupConversation(
    val id: String,
    @SerialName("conversation_type") val conversationType: String,
    val title: String? = null,
    val description: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("member_invite_policy") val memberInvitePolicy: String = "admins_only"
)

@Serializable
data class NexoGroupMemberRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("member_role") val memberRole: String,
    @SerialName("left_at") val leftAt: String? = null
)

@Serializable
data class NexoGroupInvitation(
    @SerialName("invitation_id") val invitationId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("group_title") val groupTitle: String,
    @SerialName("invited_by") val invitedBy: String,
    @SerialName("created_at") val createdAt: String
)

data class NexoGroupSummary(
    val conversation: NexoGroupConversation,
    val memberCount: Int,
    val myRole: String
)

object GroupRepository {
    private fun requireUserId() =
        NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to view your groups.")

    suspend fun loadMyGroups(): List<NexoGroupSummary> {
        val userId = requireUserId()
        val conversations = NexoSupabase.client.from("conversations")
            .select().decodeList<NexoGroupConversation>()
            .filter { it.conversationType == "group" }
        val members = NexoSupabase.client.from("conversation_members")
            .select().decodeList<NexoGroupMemberRow>()
        val myMemberships = members.filter { it.userId == userId && it.leftAt == null }
            .associateBy { it.conversationId }

        return conversations.mapNotNull { group ->
            val mine = myMemberships[group.id] ?: return@mapNotNull null
            NexoGroupSummary(
                group,
                members.count { it.conversationId == group.id && it.leftAt == null },
                mine.memberRole
            )
        }.sortedByDescending { it.conversation.updatedAt ?: it.conversation.createdAt }
    }

    suspend fun loadMyInvitations(): List<NexoGroupInvitation> {
        requireUserId()
        return NexoSupabase.client.postgrest.rpc("nexo_groups_get_my_invitations")
            .decodeList<NexoGroupInvitation>()
    }

    suspend fun createGroup(title: String, description: String?): String {
        requireUserId()
        require(title.isNotBlank() && title.trim().length <= 100) { "Enter a group name (up to 100 characters)." }
        require((description?.length ?: 0) <= 1000) { "Description is too long." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_groups_create",
            buildJsonObject {
                put("p_title", title.trim())
                put("p_description", description?.trim()?.takeIf { it.isNotEmpty() })
            }
        ).decodeAs<String>()
    }

    suspend fun acceptInvitation(id: String) {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_accept_invitation",
            buildJsonObject { put("p_invitation_id", id) }
        ).decodeAs<Boolean>()
    }

    suspend fun declineInvitation(id: String) {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_decline_invitation",
            buildJsonObject { put("p_invitation_id", id) }
        ).decodeAs<Boolean>()
    }

    suspend fun leaveGroup(id: String) {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_leave",
            buildJsonObject { put("p_conversation_id", id) }
        ).decodeAs<Boolean>()
    }
}
