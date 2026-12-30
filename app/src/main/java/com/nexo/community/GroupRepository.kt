package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@Serializable
data class NexoGroupConversation(
    val id: String,
    @SerialName("conversation_type") val conversationType: String,
    val title: String? = null,
    val description: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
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

@Serializable
data class NexoPendingGroupInvitation(
    @SerialName("invitation_id") val invitationId: String,
    @SerialName("invited_user_id") val invitedUserId: String,
    @SerialName("invited_by") val invitedBy: String,
    @SerialName("created_at") val createdAt: String
)

data class NexoGroupMemberDetails(
    val membership: NexoGroupMemberRow,
    val profile: NexoOtherMemberProfile?
)

data class NexoGroupSummary(
    val conversation: NexoGroupConversation,
    val memberCount: Int,
    val myRole: String
)

object GroupRepository {
    private const val GROUP_MEDIA_BUCKET = "nexo-group-media"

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
        val activeMembers = members.filter { it.leftAt == null }
        val myMemberships = activeMembers.filter { it.userId == userId }
            .associateBy { it.conversationId }

        return conversations.mapNotNull { group ->
            val mine = myMemberships[group.id] ?: return@mapNotNull null
            NexoGroupSummary(
                group,
                activeMembers.count { it.conversationId == group.id },
                mine.memberRole
            )
        }.sortedByDescending { it.conversation.updatedAt ?: it.conversation.createdAt }
    }

    suspend fun loadMyInvitations(): List<NexoGroupInvitation> {
        requireUserId()
        return NexoSupabase.client.postgrest.rpc("nexo_groups_get_my_invitations")
            .decodeList<NexoGroupInvitation>()
    }

    suspend fun currentMemberRole(conversationId: String): String? {
        val userId = requireUserId()
        require(conversationId.isNotBlank()) { "Invalid group." }
        return NexoSupabase.client.from("conversation_members")
            .select {
                filter {
                    eq("conversation_id", conversationId)
                    eq("user_id", userId)
                }
            }
            .decodeList<NexoGroupMemberRow>()
            .firstOrNull { it.leftAt == null }
            ?.memberRole
    }

    suspend fun loadGroupMembers(conversationId: String): List<NexoGroupMemberDetails> {
        requireUserId()
        require(conversationId.isNotBlank()) { "Invalid group." }
        val rows = NexoSupabase.client.from("conversation_members")
            .select {
                filter { eq("conversation_id", conversationId) }
            }
            .decodeList<NexoGroupMemberRow>()
            .filter { it.leftAt == null }

        return rows.map { row ->
            val profile = try {
                if (row.userId == requireUserId()) null
                else ProfileRepository.loadOtherMemberProfile(row.userId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            NexoGroupMemberDetails(row, profile)
        }.sortedWith(
            compareBy<NexoGroupMemberDetails> { if (it.membership.memberRole == "admin") 0 else 1 }
                .thenBy { it.profile?.firstName.orEmpty() }
        )
    }

    suspend fun loadPendingInvitations(conversationId: String): List<NexoPendingGroupInvitation> {
        requireUserId()
        return NexoSupabase.client.postgrest.rpc(
            "nexo_groups_get_pending_invitations",
            buildJsonObject { put("p_conversation_id", conversationId) }
        ).decodeList<NexoPendingGroupInvitation>()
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

    suspend fun inviteMember(conversationId: String, userId: String): String {
        requireUserId()
        require(conversationId.isNotBlank() && userId.isNotBlank()) { "Select a member to invite." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_groups_invite",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_invited_user_id", userId)
            }
        ).decodeAs<String>()
    }

    suspend fun revokeInvitation(invitationId: String) {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_revoke_invitation",
            buildJsonObject { put("p_invitation_id", invitationId) }
        ).decodeAs<Boolean>()
    }

    suspend fun changeMemberRole(conversationId: String, userId: String, newRole: String) {
        requireUserId()
        require(newRole == "admin" || newRole == "member") { "Invalid group role." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_change_member_role",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_member_id", userId)
                put("p_new_role", newRole)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun removeMember(conversationId: String, userId: String) {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_remove_member",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_member_id", userId)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun setInvitePolicy(conversationId: String, policy: String) {
        requireUserId()
        require(policy == "admins_only" || policy == "all_members") { "Invalid invitation policy." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_set_invite_policy",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_policy", policy)
            }
        ).decodeAs<Boolean>()
    }

    /**
     * Creates a short-lived URL only for a group the current member still belongs to.
     * The private bucket remains private; callers must not cache this URL beyond its expiry.
     */
    suspend fun getMyGroupAvatarSignedUrl(conversationId: String, path: String): String? {
        require(conversationId.isNotBlank() && path.isNotBlank()) {
            "Group photo is unavailable."
        }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: return null
        val membership = client.from("conversation_members")
            .select {
                filter {
                    eq("conversation_id", conversationId)
                    eq("user_id", userId)
                }
            }
            .decodeList<NexoGroupMemberRow>()
            .any { it.leftAt == null }
        if (!membership || !NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) return null
        val signed = client.storage.from(GROUP_MEDIA_BUCKET)
            .createSignedUrl(path, expiresIn = 30.minutes)
        if (!NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) return null
        return signed
    }

    suspend fun uploadGroupAvatar(conversationId: String, jpegBytes: ByteArray): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        require(conversationId.isNotBlank() && jpegBytes.isNotEmpty()) { "Select a valid group photo." }
        require(jpegBytes.size <= 5 * 1024 * 1024) { "Group photo must be smaller than 5 MB." }
        val path = "$conversationId/$userId/${UUID.randomUUID()}.jpg"
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        client.storage.from(GROUP_MEDIA_BUCKET).upload(
            path = path,
            data = jpegBytes
        )
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return path
    }

    suspend fun updateGroupProfile(
        conversationId: String,
        title: String,
        description: String?,
        avatarPath: String?
    ) {
        requireUserId()
        require(title.isNotBlank() && title.trim().length <= 80) { "Group name must be 1-80 characters." }
        require((description?.length ?: 0) <= 500) { "Description is too long." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_groups_update_profile",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_title", title.trim())
                put("p_description", description?.trim()?.takeIf { it.isNotEmpty() })
                put("p_avatar_path", avatarPath)
            }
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
