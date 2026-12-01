
package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// -------------------- DATA MODELS --------------------

@Serializable
data class NexoConversationMemberRow(
    val id: String,
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("member_role")
    val memberRole: String? = null,
    @SerialName("joined_at")
    val joinedAt: String? = null,
    @SerialName("last_read_at")
    val lastReadAt: String? = null,
    @SerialName("left_at")
    val leftAt: String? = null,
    @SerialName("archived_at")
    val archivedAt: String? = null
)

@Serializable
data class NexoConversationRow(
    val id: String,
    @SerialName("conversation_type")
    val conversationType: String,
    val title: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class NexoMessageRow(
    val id: String,
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("sender_id")
    val senderId: String? = null,
    @SerialName("message_type")
    val messageType: String,
    val body: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("edited_at")
    val editedAt: String? = null,
    @SerialName("deleted_at")
    val deletedAt: String? = null
)

@Serializable
data class NexoMessageReceiptRow(
    @SerialName("message_id")
    val messageId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("delivered_at")
    val deliveredAt: String? = null,
    @SerialName("read_at")
    val readAt: String? = null
)

@Serializable
data class NexoUnreadCountRow(
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("unread_count")
    val unreadCount: Long
)

data class NexoConversationSummary(
    val conversationId: String,
    val conversationType: String,
    val otherUserId: String? = null,
    val otherUserName: String = "Conversation",
    val otherUserPhoto: String? = null,
    val lastMessage: String? = null,
    val lastMessageTime: String? = null,
    val unreadCount: Long = 0
)

data class NexoMessagingResult<T>(
    val success: Boolean,
    val data: T? = null,
    val error: String? = null
)

// -------------------- REPOSITORY --------------------

object MessagingRepository {

    fun currentUserId(): String? {
        return NexoSupabase.client.auth.currentUserOrNull()?.id
    }

    // Start a direct conversation or reopen an existing one.
    suspend fun startDirectConversation(
        recipientId: String
    ): NexoMessagingResult<String> {
        return try {
            val userId = currentUserId()

            if (userId == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            if (recipientId.isBlank() || recipientId == userId) {
                return NexoMessagingResult(
                    success = false,
                    error = "Invalid recipient."
                )
            }

            val conversationId = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_messaging_start_direct_conversation",
                    parameters = buildJsonObject {
                        put("p_recipient_id", recipientId)
                    }
                )
                .decodeAs<String>()

            NexoMessagingResult(
                success = true,
                data = conversationId
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to start conversation."
            )
        }
    }

    // Send a text message.
    suspend fun sendTextMessage(
        conversationId: String,
        message: String
    ): NexoMessagingResult<String> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val cleanMessage = message.trim()

            if (conversationId.isBlank() || cleanMessage.isBlank()) {
                return NexoMessagingResult(
                    success = false,
                    error = "Message cannot be empty."
                )
            }

            if (cleanMessage.length > 10000) {
                return NexoMessagingResult(
                    success = false,
                    error = "Message is too long."
                )
            }

            val messageId = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_messaging_send_text",
                    parameters = buildJsonObject {
                        put("p_conversation_id", conversationId)
                        put("p_body", cleanMessage)
                    }
                )
                .decodeAs<String>()

            NexoMessagingResult(
                success = true,
                data = messageId
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to send message."
            )
        }
    }

    // Load message history, newest first from database,
    // then reverse for chronological chat display.
    suspend fun loadMessages(
        conversationId: String,
        limit: Int = 50
    ): NexoMessagingResult<List<NexoMessageRow>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val messages = NexoSupabase.client.postgrest
                .from("messages")
                .select {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                    order("created_at", Order.DESCENDING)
                    limit(limit.coerceIn(1, 100).toLong())
                }
                .decodeList<NexoMessageRow>()
                .reversed()

            NexoMessagingResult(
                success = true,
                data = messages
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to load messages."
            )
        }
    }

    // Load receipts for individual messages.
    suspend fun loadMessageReceipts(
        messageIds: List<String>
    ): NexoMessagingResult<List<NexoMessageReceiptRow>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            if (messageIds.isEmpty()) {
                return NexoMessagingResult(
                    success = true,
                    data = emptyList()
                )
            }

            val receipts = NexoSupabase.client.postgrest
                .from("message_receipts")
                .select {
                    filter {
                        isIn("message_id", messageIds)
                    }
                }
                .decodeList<NexoMessageReceiptRow>()

            NexoMessagingResult(
                success = true,
                data = receipts
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to load message receipts."
            )
        }
    }

    // Load unread counts.
    suspend fun loadUnreadCounts():
        NexoMessagingResult<List<NexoUnreadCountRow>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val counts = NexoSupabase.client.postgrest
                .rpc("nexo_messaging_get_unread_counts")
                .decodeList<NexoUnreadCountRow>()

            NexoMessagingResult(
                success = true,
                data = counts
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to load unread counts."
            )
        }
    }

    // Mark an entire conversation as read.
    suspend fun markConversationRead(
        conversationId: String
    ): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val result = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_messaging_mark_conversation_read",
                    parameters = buildJsonObject {
                        put("p_conversation_id", conversationId)
                    }
                )
                .decodeAs<Boolean>()

            NexoMessagingResult(
                success = true,
                data = result
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to mark conversation as read."
            )
        }
    }

    // Mark an individual message as delivered.
    suspend fun markMessageDelivered(
        messageId: String
    ): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val result = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_messaging_mark_delivered",
                    parameters = buildJsonObject {
                        put("p_message_id", messageId)
                    }
                )
                .decodeAs<Boolean>()

            NexoMessagingResult(
                success = true,
                data = result
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to update delivery status."
            )
        }
    }

    // Mark an individual message as read.
    suspend fun markMessageRead(
        messageId: String
    ): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val result = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_messaging_mark_read",
                    parameters = buildJsonObject {
                        put("p_message_id", messageId)
                    }
                )
                .decodeAs<Boolean>()

            NexoMessagingResult(
                success = true,
                data = result
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to update read status."
            )
        }
    }

    // Load direct conversations.
    // Friend details are obtained from FriendsRepository data,
    // not by reading other members' profiles directly.
    suspend fun loadMyConversations(
        friends: List<NexoFriendListMember>,
        unreadCounts: List<NexoUnreadCountRow> = emptyList(),
        limit: Int = 50
    ): NexoMessagingResult<List<NexoConversationSummary>> {
        return try {
            val userId = currentUserId()
                ?: return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )

            // Load the signed-in user's memberships.
            val memberships = NexoSupabase.client.postgrest
                .from("conversation_members")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<NexoConversationMemberRow>()
                .filter {
                    it.leftAt == null && it.archivedAt == null
                }

            val summaries = mutableListOf<NexoConversationSummary>()

            for (membership in memberships.take(limit.coerceIn(1, 100))) {

                val conversationRows = NexoSupabase.client.postgrest
                    .from("conversations")
                    .select {
                        filter {
                            eq("id", membership.conversationId)
                        }
                    }
                    .decodeList<NexoConversationRow>()

                val conversation = conversationRows.firstOrNull()
                    ?: continue

                if (conversation.conversationType != "direct") {
                    continue
                }

                // Load active members of this conversation.
                val memberRows = NexoSupabase.client.postgrest
                    .from("conversation_members")
                    .select {
                        filter {
                            eq("conversation_id", conversation.id)
                        }
                    }
                    .decodeList<NexoConversationMemberRow>()
                    .filter {
                        it.leftAt == null
                    }

                val otherMember = memberRows.firstOrNull {
                    it.userId != userId
                }

                val friend = friends.firstOrNull {
                    it.userId == otherMember?.userId
                }

                // Load latest message.
                val latestMessages = NexoSupabase.client.postgrest
                    .from("messages")
                    .select {
                        filter {
                            eq("conversation_id", conversation.id)
                        }
                        order("created_at", Order.DESCENDING)
                        limit(1L)
                    }
                    .decodeList<NexoMessageRow>()

                val latestMessage = latestMessages.firstOrNull()

                val unread = unreadCounts.firstOrNull {
                    it.conversationId == conversation.id
                }?.unreadCount ?: 0L

                val displayName = friend?.let {
                    listOfNotNull(it.firstName, it.lastName)
                        .joinToString(" ")
                        .ifBlank {
                            it.username ?: "NEXO Member"
                        }
                } ?: "NEXO Member"

                summaries.add(
                    NexoConversationSummary(
                        conversationId = conversation.id,
                        conversationType = conversation.conversationType,
                        otherUserId = otherMember?.userId,
                        otherUserName = displayName,
                        otherUserPhoto = friend?.profilePhotoUrl,
                        lastMessage = latestMessage?.body,
                        lastMessageTime = latestMessage?.createdAt,
                        unreadCount = unread
                    )
                )
            }

            NexoMessagingResult(
                success = true,
                data = summaries.sortedByDescending {
                    it.lastMessageTime ?: ""
                }
            )
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = e.message ?: "Unable to load conversations."
            )
        }
    }
}
