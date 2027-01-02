package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoGroupFeedTab(val statusKey: String, val label: String) {
    DISCUSSION("approved", "Discussion"),
    PENDING("pending", "Pending")
}

enum class NexoGroupModerationAction(val rpcAction: String) {
    APPROVE("approve"),
    REJECT("reject"),
    PIN("pin"),
    UNPIN("unpin"),
    DELETE("delete")
}

data class NexoGroupPostModerationCapabilities(
    val canApprove: Boolean,
    val canReject: Boolean,
    val canPin: Boolean,
    val canUnpin: Boolean,
    val canDelete: Boolean
)

fun resolveNexoGroupPostModerationCapabilities(
    myRole: String,
    isOwnPost: Boolean,
    approvalStatus: String,
    isPinned: Boolean
): NexoGroupPostModerationCapabilities {
    val isAdmin = myRole.trim().equals("admin", ignoreCase = true)
    val normalizedStatus = approvalStatus.trim().lowercase()
    return NexoGroupPostModerationCapabilities(
        canApprove = isAdmin && normalizedStatus == "pending",
        canReject = isAdmin && normalizedStatus == "pending",
        canPin = isAdmin && normalizedStatus == "approved" && !isPinned,
        canUnpin = isAdmin && normalizedStatus == "approved" && isPinned,
        canDelete = isAdmin || isOwnPost
    )
}

fun shouldShowNexoGroupPendingTab(
    myRole: String,
    requirePostApproval: Boolean
): Boolean = myRole.trim().equals("admin", ignoreCase = true) || requirePostApproval

fun validateNexoGroupPostContent(raw: String): String? {
    val clean = raw.trim()
    return when {
        clean.isEmpty() -> "Write something to share with the group."
        clean.length > 5000 -> "Group posts must be 5,000 characters or fewer."
        else -> null
    }
}

fun validateNexoGroupCommentBody(raw: String): String? {
    val clean = raw.trim()
    return when {
        clean.isEmpty() -> "Write a comment before sending."
        clean.length > 2000 -> "Comments must be 2,000 characters or fewer."
        else -> null
    }
}

fun sanitizeNexoGroupRules(raw: String): String =
    raw.trim().take(2000)

fun applyNexoGroupPostReactionUpdate(
    posts: List<NexoCommunityGroupPost>,
    postId: String,
    result: NexoGroupPostReactionResult
): List<NexoCommunityGroupPost> = posts.map { post ->
    if (post.postId == postId) {
        post.copy(
            viewerReaction = result.viewerReaction,
            reactionCount = result.reactionCount
        )
    } else {
        post
    }
}

@Serializable
data class NexoCommunityGroupSettings(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("require_post_approval") val requirePostApproval: Boolean = false,
    @SerialName("group_rules") val groupRules: String = "",
    @SerialName("my_role") val myRole: String = "member"
)

@Serializable
data class NexoGroupPostCreateResult(
    @SerialName("post_id") val postId: String,
    @SerialName("approval_status") val approvalStatus: String = "approved"
)

@Serializable
data class NexoCommunityGroupPost(
    @SerialName("post_id") val postId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "NEXO member",
    val content: String = "",
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("is_announcement") val isAnnouncement: Boolean = false,
    @SerialName("approval_status") val approvalStatus: String = "approved",
    @SerialName("reaction_count") val reactionCount: Long = 0L,
    @SerialName("comment_count") val commentCount: Long = 0L,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoGroupPostReactionResult(
    val reacted: Boolean = false,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("reaction_count") val reactionCount: Long = 0L
)

@Serializable
data class NexoCommunityGroupComment(
    @SerialName("comment_id") val commentId: String,
    @SerialName("post_id") val postId: String,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "NEXO member",
    val body: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_own_comment") val isOwnComment: Boolean = false,
    @SerialName("reaction_count") val reactionCount: Long = 0L,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("viewer_downvoted") val viewerDownvoted: Boolean = false
)

object CommunityGroupFeedRepository {

    suspend fun loadSettings(conversationId: String): Result<NexoCommunityGroupSettings> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_get_settings",
            buildJsonObject { put("p_conversation_id", conversationId) }
        ).decodeList<NexoCommunityGroupSettings>()
        val settings = rows.firstOrNull()
            ?: throw IllegalStateException("Group settings could not be loaded.")
        Result.success(settings)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Group settings could not be loaded.")
            )
        )
    }

    suspend fun updateSettings(
        conversationId: String,
        requirePostApproval: Boolean,
        groupRules: String
    ): Result<Boolean> = try {
        val cleanRules = sanitizeNexoGroupRules(groupRules)
        val ok = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_update_settings",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_require_post_approval", requirePostApproval)
                put("p_group_rules", cleanRules)
            }
        ).decodeAs<Boolean>()
        Result.success(ok)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Group settings could not be saved.")
            )
        )
    }

    suspend fun createPost(
        conversationId: String,
        content: String,
        isAnnouncement: Boolean = false
    ): Result<NexoGroupPostCreateResult> = try {
        val validationError = validateNexoGroupPostContent(content)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_create_post",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_content", content.trim())
                put("p_is_announcement", isAnnouncement)
            }
        ).decodeList<NexoGroupPostCreateResult>()
        val created = rows.firstOrNull()
            ?: throw IllegalStateException("Group post could not be published.")
        Result.success(created)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Group post could not be published.")
            )
        )
    }

    suspend fun loadPosts(
        conversationId: String,
        tab: NexoGroupFeedTab = NexoGroupFeedTab.DISCUSSION,
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoCommunityGroupPost>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_list_posts",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_status", tab.statusKey)
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoCommunityGroupPost>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Group feed posts could not be loaded.")
            )
        )
    }

    suspend fun moderatePost(
        postId: String,
        action: NexoGroupModerationAction
    ): Result<Boolean> = try {
        val ok = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_moderate_post",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_action", action.rpcAction)
            }
        ).decodeAs<Boolean>()
        Result.success(ok)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Group moderation action failed.")
            )
        )
    }

    suspend fun toggleReaction(
        postId: String,
        reaction: String = "like"
    ): Result<NexoGroupPostReactionResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_toggle_reaction",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_reaction", reaction.trim().lowercase().ifEmpty { "like" })
            }
        ).decodeList<NexoGroupPostReactionResult>()
        val result = rows.firstOrNull()
            ?: throw IllegalStateException("Could not update reaction.")
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update reaction.")
            )
        )
    }

    suspend fun addComment(
        postId: String,
        body: String
    ): Result<String> = try {
        val validationError = validateNexoGroupCommentBody(body)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val id = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_add_comment",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_body", body.trim())
            }
        ).decodeAs<String>()
        Result.success(id)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Comment could not be posted.")
            )
        )
    }

    suspend fun loadComments(
        postId: String,
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<NexoCommunityGroupComment>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_list_comments",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoCommunityGroupComment>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Comments could not be loaded.")
            )
        )
    }

    suspend fun loadCommentsV2(
        postId: String,
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<NexoCommunityGroupComment>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_list_comments_v2",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoCommunityGroupComment>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Comments could not be loaded.")
            )
        )
    }

    suspend fun addCommentReply(
        postId: String,
        parentCommentId: String,
        body: String
    ): Result<String> = try {
        val validationError = validateNexoGroupCommentBody(body)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val id = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_add_comment_reply",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_parent_comment_id", parentCommentId)
                put("p_body", body.trim())
            }
        ).decodeAs<String>()
        Result.success(id)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Reply could not be posted.")
            )
        )
    }

    suspend fun toggleCommentReaction(
        commentId: String,
        reaction: String = "like"
    ): Result<NexoPostCommentReactionResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_toggle_comment_reaction",
            buildJsonObject {
                put("p_comment_id", commentId)
                put("p_reaction", reaction.trim().lowercase().ifEmpty { "like" })
            }
        ).decodeList<NexoPostCommentReactionResult>()
        val result = rows.firstOrNull()
            ?: throw IllegalStateException("Could not update comment reaction.")
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update comment reaction.")
            )
        )
    }

    suspend fun toggleCommentDownvote(
        commentId: String
    ): Result<NexoCommentDownvoteResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_group_feed_toggle_comment_downvote",
            buildJsonObject {
                put("p_comment_id", commentId)
            }
        ).decodeList<NexoCommentDownvoteResult>()
        val result = rows.firstOrNull()
            ?: NexoCommentDownvoteResult(commentId = commentId, viewerDownvoted = false)
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update comment feedback.")
            )
        )
    }
}
