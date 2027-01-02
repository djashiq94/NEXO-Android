
package com.nexo.community

import io.github.jan.supabase.SupabaseClient

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.createOrContinueUpload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import io.ktor.http.ContentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

// Convert backend/transport exceptions into safe, user-facing messaging errors.
// Raw PostgREST, Storage, JWT and policy details must never be shown in app UI.
internal fun nexoSafeMessagingError(rawMessage: String?, fallback: String): String {
    val value = rawMessage.orEmpty().lowercase()
    return when {
        value.contains("network") ||
            value.contains("timeout") ||
            value.contains("connection") ||
            value.contains("failed to fetch") ->
            "Please check your internet connection and try again."

        value.contains("jwt") ||
            value.contains("token expired") ||
            value.contains("invalid token") ||
            value.contains("authentication required") ||
            value.contains("session expired") ->
            "Your session may have expired. Please sign in again."

        value.contains("not accepting private messages") ||
            value.contains("not accepting messages") ||
            value.contains("friends only") ->
            "This member isn't accepting private messages from you. You can send a friend request or check back later."

        value.contains("blocked") ->
            "This conversation isn't available."

        else -> fallback
    }
}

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
    val updatedAt: String? = null,
    @SerialName("disappearing_timer_seconds")
    val disappearingTimerSeconds: Int = 0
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
    val deletedAt: String? = null,
    @SerialName("reply_to_message_id")
    val replyToMessageId: String? = null,
    @SerialName("shared_post_id")
    val sharedPostId: String? = null,
    @SerialName("client_message_id") val clientMessageId: String? = null
)

/**
 * Keep the PostgREST response limited to fields represented by NexoMessageRow.
 * The matching serialization-descriptor test makes model changes update this list.
 */
internal const val NEXO_MESSAGE_PAGE_COLUMNS =
    "id, conversation_id, sender_id, message_type, body, created_at, edited_at, deleted_at, reply_to_message_id, shared_post_id, client_message_id"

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

@Serializable
data class NexoMessageRequestRow(
    @SerialName("request_id") val requestId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("requester_id") val requesterId: String,
    @SerialName("recipient_id") val recipientId: String,
    val status: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("responded_at") val respondedAt: String? = null,
    val direction: String,
    @SerialName("requester_name") val requesterName: String? = null,
    @SerialName("requester_photo_url") val requesterPhotoUrl: String? = null
)

@Serializable
data class NexoMutedConversationRow(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("muted_until") val mutedUntil: String
)

data class NexoMessagingResult<T>(
    val success: Boolean,
    val data: T? = null,
    val error: String? = null
)


@Serializable
data class NexoUserNoteRow(
    @SerialName("user_id") val userId: String,
    @SerialName("note_text") val noteText: String,
    @SerialName("expires_at") val expiresAt: String
)

@Serializable
data class NexoMessageReactionRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("user_id") val userId: String,
    val reaction: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoMessageAttachmentRow(
    val id: String,
    @SerialName("message_id") val messageId: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("file_name") val fileName: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("file_size_bytes") val fileSizeBytes: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    @SerialName("duration_seconds") val durationSeconds: Double? = null
)

@Serializable
data class NexoMessageSearchResult(
    @SerialName("message_id") val messageId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String? = null,
    @SerialName("message_body") val messageBody: String,
    @SerialName("message_created_at") val messageCreatedAt: String,
    @SerialName("message_edited_at") val messageEditedAt: String? = null
)

@Serializable
data class NexoConversationMemberPreferencesRow(
    val nickname: String? = null,
    @SerialName("typing_indicator_enabled") val typingIndicatorEnabled: Boolean = true,
    @SerialName("auto_save_photos") val autoSavePhotos: Boolean = false
)

@Serializable
data class NexoInboxMessageSearchResult(
    @SerialName("message_id") val messageId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("conversation_title") val conversationTitle: String? = null,
    @SerialName("message_body") val messageBody: String,
    @SerialName("message_created_at") val messageCreatedAt: String
)

@Serializable
data class NexoPollOptionRow(
    @SerialName("option_id") val optionId: String,
    @SerialName("option_index") val optionIndex: Int,
    @SerialName("option_text") val optionText: String,
    @SerialName("vote_count") val voteCount: Long = 0,
    @SerialName("viewer_voted") val viewerVoted: Boolean = false
)

@Serializable
data class NexoPollRow(
    @SerialName("message_id") val messageId: String,
    val question: String,
    @SerialName("allows_multiple") val allowsMultiple: Boolean,
    @SerialName("closes_at") val closesAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("option_id") val optionId: String,
    @SerialName("option_index") val optionIndex: Int,
    @SerialName("option_text") val optionText: String,
    @SerialName("vote_count") val voteCount: Long = 0,
    @SerialName("viewer_voted") val viewerVoted: Boolean = false
)

@Serializable
data class NexoMessageLocationRow(
    @SerialName("message_id") val messageId: String,
    val latitude: Double,
    val longitude: Double,
    @SerialName("accuracy_meters") val accuracyMeters: Double? = null,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoPinnedMessageRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String? = null,
    @SerialName("message_body") val messageBody: String? = null,
    @SerialName("message_created_at") val messageCreatedAt: String,
    @SerialName("pinned_by") val pinnedBy: String,
    @SerialName("pinned_at") val pinnedAt: String
)

@Serializable
data class NexoStarredMessageRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String? = null,
    @SerialName("message_body") val messageBody: String? = null,
    @SerialName("message_created_at") val messageCreatedAt: String,
    @SerialName("starred_at") val starredAt: String
)

@Serializable
data class NexoInboxConversationRow(
    @SerialName("conversation_id")
    val conversationId: String,
    @SerialName("conversation_type")
    val conversationType: String,
    @SerialName("conversation_title")
    val conversationTitle: String? = null,
    @SerialName("other_user_id")
    val otherUserId: String? = null,
    @SerialName("last_message_body")
    val lastMessageBody: String? = null,
    @SerialName("last_message_created_at")
    val lastMessageCreatedAt: String? = null
)

@Serializable
data class NexoConversationAlbumRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    val title: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("item_count") val itemCount: Long = 0
)

@Serializable
data class NexoConversationAlbumItemRow(
    val id: String,
    @SerialName("album_id") val albumId: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("added_by") val addedBy: String,
    @SerialName("created_at") val createdAt: String
)

// -------------------- REPOSITORY --------------------

object MessagingRepository {

    fun currentUserId(): String? {
        return NexoSupabase.client.auth.currentUserOrNull()?.id
    }

    suspend fun loadActiveUserNotes(userIds: List<String>): NexoMessagingResult<List<NexoUserNoteRow>> {
        return try {
            val ids = userIds.filter { it.isNotBlank() }.distinct()
            if (ids.isEmpty()) return NexoMessagingResult(true, emptyList())
            val rows = NexoSupabase.client.postgrest
                .from("user_notes")
                .select {
                    filter {
                        isIn("user_id", ids)
                    }
                }
                .decodeList<NexoUserNoteRow>()
            NexoMessagingResult(true, rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Notes could not be loaded."))
        }
    }

    suspend fun saveMyUserNote(text: String): NexoMessagingResult<Boolean> {
        return try {
            val userId = currentUserId() ?: return NexoMessagingResult(false, error = "Please sign in again.")
            val value = text.trim()
            if (value.isEmpty() || value.length > 80) {
                return NexoMessagingResult(false, error = "Your note must be 1–80 characters.")
            }
            NexoSupabase.client.postgrest
                .from("user_notes")
                .upsert(buildJsonObject {
                    put("user_id", userId)
                    put("note_text", value)
                    put("expires_at", java.time.Instant.now().plusSeconds(24 * 60 * 60).toString())
                    put("updated_at", java.time.Instant.now().toString())
                }) {
                    onConflict = "user_id"
                }
            NexoMessagingResult(true, true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Your note could not be saved."))
        }
    }

    suspend fun clearMyUserNote(): NexoMessagingResult<Boolean> {
        return try {
            val userId = currentUserId() ?: return NexoMessagingResult(false, error = "Please sign in again.")
            NexoSupabase.client.postgrest
                .from("user_notes")
                .delete { filter { eq("user_id", userId) } }
            NexoMessagingResult(true, true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Your note could not be cleared."))
        }
    }

    suspend fun loadPriorityConversationIds(): NexoMessagingResult<Set<String>> {
        return try {
            val rows = NexoSupabase.client.postgrest
                .from("conversations")
                .select {
                    filter { eq("is_priority", true) }
                }
                .decodeList<NexoPriorityConversationRow>()
            NexoMessagingResult(true, rows.map { it.id }.toSet())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Priority conversations could not be loaded."))
        }
    }

    @Serializable
    private data class NexoPriorityConversationRow(val id: String)


    suspend fun loadMyMessageRequests(): NexoMessagingResult<List<NexoMessageRequestRow>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(success = false, error = "Please sign in again.")
            }
            val requests = NexoSupabase.client.postgrest
                .rpc("nexo_messaging_get_my_message_requests")
                .decodeList<NexoMessageRequestRow>()
            NexoMessagingResult(success = true, data = requests)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(success = false, error = nexoSafeMessagingError(e.message, "Unable to load message requests."))
        }
    }

    suspend fun respondToMessageRequest(
        requestId: String,
        accept: Boolean
    ): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(success = false, error = "Please sign in again.")
            }
            val updated = NexoSupabase.client.postgrest
                .rpc(
                    "nexo_messaging_respond_to_message_request",
                    parameters = buildJsonObject {
                        put("p_request_id", requestId)
                        put("p_accept", accept)
                    }
                )
                .decodeAs<Boolean>()
            NexoMessagingResult(success = true, data = updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(success = false, error = nexoSafeMessagingError(e.message, "Unable to update message request."))
        }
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to start conversation.")
            )
        }
    }

    // Send a text message.
    suspend fun sendPostShare(
        conversationId: String,
        postId: String
    ): NexoMessagingResult<String> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(success = false, error = "Please sign in again.")
            }
            require(conversationId.isNotBlank() && postId.isNotBlank()) {
                "Choose a conversation and a valid post."
            }
            val messageId = callRpc<String>(
                "nexo_messaging_send_post_share",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_post_id", postId)
                }
            )
            NexoMessagingResult(success = true, data = messageId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Post could not be shared.")
            )
        }
    }

    suspend fun sendTextMessage(
        conversationId: String,
        message: String,
        clientMessageId: String = UUID.randomUUID().toString()
): NexoMessagingResult<String>  {
        val diagnosticActionId = NexoDiagnostics.beginAction("Chat", "Send message")
        val operationStartedAt = android.os.SystemClock.elapsedRealtime()
        NexoDiagnostics.operationStarted(diagnosticActionId, "rpc", "nexo_messaging_send_text")
        NexoDiagnostics.expect(diagnosticActionId, "message_send_result", 20000L)
        return try {
            if (currentUserId() == null) {
                NexoDiagnostics.actionResult(diagnosticActionId, "blocked", "reason=not_authenticated")
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val cleanMessage = message.trim()

            if (conversationId.isBlank() || cleanMessage.isBlank()) {
                NexoDiagnostics.received(diagnosticActionId, "message_send_result", "success=false; reason=empty_input")
                NexoDiagnostics.actionResult(diagnosticActionId, "blocked", "reason=empty_input")
                return NexoMessagingResult(
                    success = false,
                    error = "Message cannot be empty."
                )
            }

            if (cleanMessage.length > 10000) {
                NexoDiagnostics.received(diagnosticActionId, "message_send_result", "success=false; reason=message_too_long")
                NexoDiagnostics.actionResult(diagnosticActionId, "blocked", "reason=message_too_long")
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
                    put("p_client_message_id", clientMessageId)
                    }
                )
                .decodeAs<String>()

            NexoDiagnostics.received(diagnosticActionId, "message_send_result", "success=true; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            NexoDiagnostics.databaseResult(diagnosticActionId, "messages", "RPC_INSERT", true, 1, android.os.SystemClock.elapsedRealtime() - operationStartedAt)
            NexoDiagnostics.actionResult(diagnosticActionId, "succeeded", "duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            NexoMessagingResult(
                success = true,
                data = messageId
            )
        } catch (cancelled: CancellationException) {
            NexoDiagnostics.received(diagnosticActionId, "message_send_result", "success=false; reason=cancelled")
            NexoDiagnostics.actionResult(diagnosticActionId, "cancelled")
            throw cancelled
        } catch (e: Exception) {
            NexoDiagnostics.received(diagnosticActionId, "message_send_result", "success=false; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            NexoDiagnostics.databaseResult(diagnosticActionId, "messages", "RPC_INSERT", false, null, android.os.SystemClock.elapsedRealtime() - operationStartedAt, error = e)
            NexoDiagnostics.actionResult(diagnosticActionId, "failed", "duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to send message.")
            )
        }
    }

    // Load message history, newest first from database,
    // then reverse for chronological chat display.
    suspend fun loadMessages(
        conversationId: String,
        limit: Int = 50,
        offset: Int = 0,
        beforeCreatedAt: String? = null,
        beforeId: String? = null
    ): NexoMessagingResult<List<NexoMessageRow>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val pageLimit = limit.coerceIn(1, 100)
            val useCursor = !beforeCreatedAt.isNullOrBlank() && !beforeId.isNullOrBlank()
            val messages = NexoSupabase.client.postgrest
                .from("messages")
                .select(columns = Columns.list(NEXO_MESSAGE_PAGE_COLUMNS)) {
                    filter {
                        eq("conversation_id", conversationId)
                        if (useCursor) {
                            // Composite cursor prevents new incoming messages from shifting
                            // the next page and handles messages sharing the same timestamp.
                            or {
                                lt("created_at", beforeCreatedAt!!)
                                and {
                                    eq("created_at", beforeCreatedAt)
                                    lt("id", beforeId!!)
                                }
                            }
                        }
                    }
                    order("created_at", Order.DESCENDING)
                    order("id", Order.DESCENDING)
                    if (useCursor) {
                        limit(pageLimit.toLong())
                    } else {
                        val safeOffset = offset.coerceAtLeast(0)
                        range(
                            safeOffset.toLong(),
                            (safeOffset + pageLimit - 1).toLong()
                        )
                    }
                }
                .decodeList<NexoMessageRow>()
                .reversed()

            NexoMessagingResult(
                success = true,
                data = messages
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to load messages.")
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to load message receipts.")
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to load unread counts.")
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to mark conversation as read.")
            )
        }
    }

    suspend fun deleteConversationForMe(conversationId: String): NexoMessagingResult<Boolean> {
        if (conversationId.isBlank()) return NexoMessagingResult(false, error = "Invalid conversation.")
        return runMessageAction(
            "nexo_messaging_delete_conversation_for_me",
            buildJsonObject { put("p_conversation_id", conversationId) }
        )
    }

    suspend fun setConversationArchived(
        conversationId: String,
        archived: Boolean
    ): NexoMessagingResult<Boolean> = runMessageAction(
        "nexo_messaging_set_conversation_archived",
        buildJsonObject {
            put("p_conversation_id", conversationId)
            put("p_archived", archived)
        }
    )

    suspend fun markConversationUnread(
        conversationId: String
    ): NexoMessagingResult<Boolean> = runMessageAction(
        "nexo_messaging_mark_conversation_unread",
        buildJsonObject {
            put("p_conversation_id", conversationId)
        }
    )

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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to update delivery status.")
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to update read status.")
            )
        }
    }

    // Load a paginated inbox page using one summary RPC instead of N+1
    // conversation/member/latest-message requests for every inbox row.
    suspend fun loadMyConversations(
        friends: List<NexoFriendListMember>,

        unreadCounts: List<NexoUnreadCountRow> = emptyList(),
        limit: Int = 30,
        offset: Int = 0,
        includeArchived: Boolean = false
    ): NexoMessagingResult<List<NexoConversationSummary>> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val pageLimit = limit.coerceIn(1, 100)
            val pageOffset = offset.coerceIn(0, 100000)
            val inboxRows = callRpc<List<NexoInboxConversationRow>>(
                "nexo_messaging_get_my_inbox_summaries",
                buildJsonObject {
                    put("p_archived", includeArchived)
                    put("p_limit", pageLimit)
                    put("p_offset", pageOffset)
                }
            )

            // Keep peer display data sourced from the existing privacy-filtered
            // friends result; the inbox RPC returns only the peer's user id.
            val friendsByUserId = friends.associateBy { it.userId }
            val unreadByConversation = unreadCounts.associate {
                it.conversationId to it.unreadCount
            }

            val summaries = inboxRows.map { row ->
                val isDirect = row.conversationType == "direct"
                val friend = if (isDirect) friendsByUserId[row.otherUserId] else null
                val displayName = if (!isDirect) {
                    row.conversationTitle?.takeIf { it.isNotBlank() }
                        ?: "Group conversation"
                } else {
                    friend?.let {
                        listOfNotNull(it.firstName, it.lastName)
                            .joinToString(" ")
                            .ifBlank { it.username ?: "NEXO Member" }
                    } ?: "NEXO Member"
                }

                NexoConversationSummary(
                    conversationId = row.conversationId,
                    conversationType = row.conversationType,
                    otherUserId = if (isDirect) row.otherUserId else null,
                    otherUserName = displayName,
                    otherUserPhoto = if (isDirect) friend?.profilePhotoUrl else null,
                    lastMessage = row.lastMessageBody,
                    lastMessageTime = row.lastMessageCreatedAt,
                    unreadCount = unreadByConversation[row.conversationId] ?: 0L
                )
            }

            NexoMessagingResult(
                success = true,
                data = summaries
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Unable to load conversations.")
            )
        }
    }

    private suspend inline fun <reified T : Any> callRpc(
        function: String,
        parameters: JsonObject? = null,
        client: SupabaseClient = NexoSupabase.client
    ): T {
        return if (parameters == null) {
            client.postgrest.rpc(function).decodeAs<T>()
        } else {
            client.postgrest.rpc(function, parameters).decodeAs<T>()
        }
    }

    suspend fun addReaction(messageId: String, reaction: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_add_reaction", buildJsonObject {
            put("p_message_id", messageId)
            put("p_reaction", reaction)
        })

    suspend fun removeReaction(messageId: String, reaction: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_remove_reaction", buildJsonObject {
            put("p_message_id", messageId)
            put("p_reaction", reaction)
        })

    suspend fun editTextMessage(messageId: String, newBody: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_edit_text", buildJsonObject {
            put("p_message_id", messageId)
            put("p_new_body", newBody.trim())
        })

    suspend fun deleteMessage(messageId: String, deleteFor: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_delete_message", buildJsonObject {
            put("p_message_id", messageId)
            put("p_delete_for", deleteFor)
        })

    suspend fun replyTextMessage(
        conversationId: String,
        replyToMessageId: String,
        body: String
    ): NexoMessagingResult<String> {
        return try {
            val result = callRpc<String>("nexo_messaging_reply_text", buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_reply_to_message_id", replyToMessageId)
                put("p_body", body.trim())
            })
            NexoMessagingResult(true, data = result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Reply could not be sent."))
        }
    }

    suspend fun forwardMessageAttachments(
        sourceMessageId: String,
        sourceConversationId: String,
        destinationConversationId: String
    ): NexoMessagingResult<Int> {
        if (sourceMessageId.isBlank() || sourceConversationId.isBlank() || destinationConversationId.isBlank()) {
            return NexoMessagingResult(false, error = "Invalid message or destination.")
        }
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            val attachments = loadMessageAttachments(listOf(sourceMessageId)).data.orEmpty()
                .filter { it.messageId == sourceMessageId }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            if (attachments.isEmpty()) return NexoMessagingResult(true, data = 0)

            var forwarded = 0
            attachments.forEach { attachment ->
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                val fileName = attachment.fileName?.trim().orEmpty().ifBlank { "attachment" }
                val mimeType = attachment.mimeType?.trim().orEmpty()
                require(
                    mimeType in setOf(
                        "image/jpeg", "image/png", "image/webp", "image/gif",
                        "video/mp4", "audio/mp4", "audio/aac", "audio/mpeg",
                        "audio/ogg", "audio/webm", "application/pdf"
                    )
                ) { "This attachment type cannot be forwarded." }

                val tempFile = downloadAttachmentWithRefresh(attachment)
                try {
                    val result = uploadAndSendAttachment(
                        conversationId = destinationConversationId,
                        originalFileName = fileName,
                        mimeType = mimeType,
                        file = tempFile,
                        expectedClient = client,
                        expectedAccountSlotId = accountSlotId,
                        expectedUserId = userId
                    )
                    if (!result.success) {
                        throw IllegalStateException(result.error ?: "Attachment could not be forwarded.")
                    }
                    forwarded++
                } finally {
                    runCatching { tempFile.delete() }
                }
            }

            NexoMessagingResult(true, data = forwarded)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                false,
                data = null,
                error = nexoSafeMessagingError(e.message, "Attachment could not be forwarded.")
            )
        }
    }

    suspend fun forwardTextMessage(
        sourceMessageId: String,
        destinationConversationId: String
    ): NexoMessagingResult<String> {
        return try {
            val result = callRpc<String>("nexo_messaging_forward_text", buildJsonObject {
                put("p_source_message_id", sourceMessageId)
                put("p_destination_conversation_id", destinationConversationId)
            })
            NexoMessagingResult(true, data = result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Message could not be forwarded."))
        }
    }

    suspend fun pinMessage(messageId: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_pin_message", buildJsonObject {
            put("p_message_id", messageId)
        })

    suspend fun unpinMessage(messageId: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_unpin_message", buildJsonObject {
            put("p_message_id", messageId)
        })

    suspend fun starMessage(messageId: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_star_message", buildJsonObject {
            put("p_message_id", messageId)
        })

    suspend fun unstarMessage(messageId: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_unstar_message", buildJsonObject {
            put("p_message_id", messageId)
        })

    private suspend fun runMessageAction(
        function: String,
        parameters: JsonObject
    ): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(false, error = "Please sign in again.")
            }
            NexoMessagingResult(true, data = callRpc<Boolean>(function, parameters))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Message action failed."))
        }
    }


    suspend fun loadConversationMemberPreferences(
        conversationId: String
    ): NexoMessagingResult<NexoConversationMemberPreferencesRow> {
        if (conversationId.isBlank()) return NexoMessagingResult(false, error = "Invalid conversation.")
        return try {
            val rows = callRpc<List<NexoConversationMemberPreferencesRow>>(
                "nexo_messaging_get_my_member_preferences",
                buildJsonObject { put("p_conversation_id", conversationId) }
            )
            val row = rows.firstOrNull()
                ?: return NexoMessagingResult(false, error = "Conversation preferences are unavailable.")
            NexoMessagingResult(true, data = row)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Conversation preferences could not be loaded."))
        }
    }

    suspend fun updateConversationMemberPreferences(
        conversationId: String,
        nickname: String,
        typingIndicatorEnabled: Boolean,
        autoSavePhotos: Boolean
    ): NexoMessagingResult<Boolean> {
        if (conversationId.isBlank() || nickname.trim().length > 40) {
            return NexoMessagingResult(false, error = "Nickname must be 40 characters or fewer.")
        }
        return try {
            val updated = callRpc<Boolean>(
                "nexo_messaging_update_member_preferences",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_nickname", nickname.trim())
                    put("p_typing_indicator_enabled", typingIndicatorEnabled)
                    put("p_auto_save_photos", autoSavePhotos)
                }
            )
            NexoMessagingResult(true, data = updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Conversation preferences could not be saved."))
        }
    }

    suspend fun searchMyMessages(
        query: String,
        limit: Int = 30,
        offset: Int = 0
    ): NexoMessagingResult<List<NexoInboxMessageSearchResult>> {
        val normalized = query.trim()
        if (normalized.length < 2 || normalized.length > 200) {
            return NexoMessagingResult(false, error = "Enter at least 2 characters to search messages.")
        }
        return try {
            val rows = callRpc<List<NexoInboxMessageSearchResult>>(
                "nexo_messaging_search_my_messages",
                buildJsonObject {
                    put("p_search_query", normalized)
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            )
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Message search could not be completed."))
        }
    }

    suspend fun searchMessages(
        conversationId: String,
        query: String,
        limit: Int = 30,
        offset: Int = 0
    ): NexoMessagingResult<List<NexoMessageSearchResult>> {
        return try {
            val rows = callRpc<List<NexoMessageSearchResult>>(
                "nexo_messaging_search_messages",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_search_query", query.trim())
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            )
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Message search failed."))
        }
    }

    suspend fun loadPinnedMessages(
        conversationId: String,
        limit: Int = 50,
        offset: Int = 0
    ): NexoMessagingResult<List<NexoPinnedMessageRow>> {
        return try {
            val rows = callRpc<List<NexoPinnedMessageRow>>(
                "nexo_messaging_get_pinned_messages",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            )
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Pinned messages could not be loaded."))
        }
    }

    suspend fun loadStarredMessages(
        limit: Int = 50,
        offset: Int = 0
    ): NexoMessagingResult<List<NexoStarredMessageRow>> {
        return try {
            val rows = callRpc<List<NexoStarredMessageRow>>(
                "nexo_messaging_get_my_starred_messages",
                buildJsonObject {
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            )
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Starred messages could not be loaded."))
        }
    }

    suspend fun loadMessageReactions(
        messageIds: List<String>
    ): NexoMessagingResult<List<NexoMessageReactionRow>> {
        return try {
            if (messageIds.isEmpty()) return NexoMessagingResult(true, data = emptyList())
            val rows = NexoSupabase.client.from("message_reactions")
                .select {
                    filter { isIn("message_id", messageIds) }
                }
                .decodeList<NexoMessageReactionRow>()
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Reactions could not be loaded."))
        }
    }

    suspend fun loadMessageAttachments(
        messageIds: List<String>
    ): NexoMessagingResult<List<NexoMessageAttachmentRow>> {
        return try {
            if (messageIds.isEmpty()) return NexoMessagingResult(true, data = emptyList())
            val rows = NexoSupabase.client.from("message_attachments")
                .select {
                    filter { isIn("message_id", messageIds) }
                }
                .decodeList<NexoMessageAttachmentRow>()
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Attachments could not be loaded."))
        }
    }

    suspend fun uploadAndSendAttachment(
        conversationId: String,
        originalFileName: String,
        mimeType: String,
        file: File,
        expectedClient: SupabaseClient? = null,
        expectedAccountSlotId: String? = null,
        expectedUserId: String? = null
    ): NexoMessagingResult<String> {
        return try {
            val client = expectedClient ?: NexoSupabase.client
            val accountSlotId = expectedAccountSlotId ?: NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            check(expectedUserId == null || expectedUserId == userId) {
                "The active account changed. Please retry."
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            val allowedTypes = setOf(
                "image/jpeg", "image/png", "image/webp", "image/gif", "video/mp4",
                "audio/mp4", "audio/aac", "audio/mpeg", "audio/ogg",
                "audio/webm", "application/pdf"
            )
            require(mimeType in allowedTypes) { "This file type is not supported." }
            require(file.isFile && file.length() in 1L..(50L * 1024L * 1024L)) {
                "Attachments must be between 1 byte and 50 MB."
            }
            require(conversationId.isNotBlank()) { "Invalid conversation." }

            val safeName = originalFileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(100)
                .ifBlank { "attachment" }

            if (NexoCloudflareMediaClient.isConfigured()) {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry the upload."
                }
                val uploaded = NexoCloudflareMediaClient.upload(conversationId, safeName, mimeType, file, client)
                try {
                    check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                        "The active account changed. Please retry the upload."
                    }
                    val messageId = callRpc<String>(
                        "nexo_messaging_send_r2_attachment",
                        buildJsonObject {
                            put("p_conversation_id", conversationId)
                            put("p_storage_path", uploaded.storagePath)
                            put("p_file_name", safeName)
                            put("p_mime_type", mimeType)
                            put("p_file_size_bytes", uploaded.fileSizeBytes)
                        },
                        client = client
                    )
                    return NexoMessagingResult(true, data = messageId)
                } catch (sendError: Exception) {
                    try { NexoCloudflareMediaClient.delete(conversationId, uploaded.storagePath, client) } catch (_: Exception) {}
                    throw sendError
                }
            }

            val storagePath = "$userId/$conversationId/${UUID.randomUUID()}_$safeName"
            val messageBucket = client.storage.from("nexo-message-media")
            try {
                retryNexoResumableUpload {
                    val upload = messageBucket.resumable.createOrContinueUpload(storagePath, file) {
                        contentType = ContentType.parse(mimeType)
                    }
                    upload.startOrResumeUploading()
                    upload.stateFlow.first { it.isDone }
                }
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry the upload."
                }
            } catch (cancelled: CancellationException) {
                // A cancelled resumable upload may already have created an object.
                // Best-effort cleanup must outlive the cancelled caller coroutine.
                withContext(NonCancellable) {
                    runCatching { messageBucket.delete(storagePath) }
                }
                throw cancelled
            } catch (uploadError: Exception) {
                // Retry exhaustion and permanent upload failures must not leave
                // an unregistered private object behind.
                runCatching { messageBucket.delete(storagePath) }
                throw uploadError
            }

            try {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry the upload."
                }
                val messageId = callRpc<String>(
                    "nexo_messaging_send_attachment",
                    buildJsonObject {
                        put("p_conversation_id", conversationId)
                        put("p_storage_path", storagePath)
                    },
                    client = client
                )
                NexoMessagingResult(true, data = messageId)
            } catch (sendError: Exception) {
                try {
                    messageBucket.delete(storagePath)
                } catch (_: Exception) {
                    // Preserve the original registration error; cleanup is best effort.
                }
                throw sendError
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Attachment could not be sent."))
        }
    }

    private class AttachmentDownloadHttpException(val statusCode: Int) :
        IllegalStateException("Attachment download failed (HTTP $statusCode).")

    /** Fetch a fresh short-lived URL for every retry; partial files are deleted by the downloader. */
    private suspend fun downloadAttachmentWithRefresh(
        attachment: NexoMessageAttachmentRow
    ): File {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in again.")
        var lastError: Exception? = null
        repeat(3) { attempt ->
            currentCoroutineContext().ensureActive()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            val signed = getAttachmentSignedUrl(attachment)
            val url = signed.data?.takeIf { signed.success && it.isNotBlank() }
                ?: throw IllegalStateException(signed.error ?: "Attachment could not be opened.")
            try {
                val downloaded = downloadAttachmentToTempFile(
                    signedUrl = url,
                    fileName = attachment.fileName ?: "attachment",
                    expectedSize = attachment.fileSizeBytes ?: 0L
                )
                if (!NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    downloaded.delete()
                    throw IllegalStateException("The active account changed. Please retry.")
                }
                return downloaded
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
                val retryable = when (error) {
                    is AttachmentDownloadHttpException ->
                        error.statusCode in setOf(401, 403, 408, 429) || error.statusCode in 500..599
                    is java.io.IOException -> true
                    else -> false
                }
                if (!retryable || attempt == 2) throw error
                kotlinx.coroutines.delay(350L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Attachment download failed.")
    }
    private suspend fun downloadAttachmentToTempFile(
        signedUrl: String,
        fileName: String,
        expectedSize: Long
    ): File = withContext(Dispatchers.IO) {
        val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
            .ifBlank { "attachment" }
        val temp = File.createTempFile("nexo_forward_", "_$safeName")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(signedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw AttachmentDownloadHttpException(responseCode)
            }
            val contentLength = connection.contentLengthLong
            if (contentLength > 50L * 1024L * 1024L || (expectedSize > 0 && contentLength > 0 && contentLength != expectedSize)) {
                throw IllegalStateException("Attachment size could not be validated.")
            }
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > 50L * 1024L * 1024L) {
                            throw IllegalStateException("Attachment exceeds the 50 MB limit.")
                        }
                        output.write(buffer, 0, read)
                    }
                    if (total <= 0L) throw IllegalStateException("Attachment is empty.")
                    if (expectedSize > 0 && total != expectedSize) {
                        throw IllegalStateException("Attachment size could not be validated.")
                    }
                }
            }
            temp
        } catch (cancelled: CancellationException) {
            temp.delete()
            throw cancelled
        } catch (error: Exception) {
            temp.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun forwardMessageContent(
        sourceMessage: NexoMessageRow,
        destinationConversationId: String
    ): NexoMessagingResult<Int> {
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            if (sourceMessage.id.isBlank() || destinationConversationId.isBlank() ||
                sourceMessage.conversationId == destinationConversationId || sourceMessage.deletedAt != null
            ) {
                return NexoMessagingResult(false, error = "This message cannot be forwarded.")
            }
            val attachmentResult = loadMessageAttachments(listOf(sourceMessage.id))
            if (!attachmentResult.success) {
                return NexoMessagingResult(false, error = attachmentResult.error ?: "Attachments could not be loaded for forwarding.")
            }
            val attachments = attachmentResult.data.orEmpty()
            var forwardedCount = 0
            if (!sourceMessage.body.isNullOrBlank() && sourceMessage.messageType == "text") {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                val textResult = forwardTextMessage(sourceMessage.id, destinationConversationId)
                if (!textResult.success) return NexoMessagingResult(false, error = textResult.error)
                forwardedCount++
            }
            for (attachment in attachments) {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                val temp = downloadAttachmentWithRefresh(attachment)
                try {
                    check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                        "The active account changed. Please retry."
                    }
                    val sent = uploadAndSendAttachment(
                        conversationId = destinationConversationId,
                        originalFileName = attachment.fileName ?: "attachment",
                        mimeType = attachment.mimeType ?: return NexoMessagingResult(false, error = "Attachment type is unavailable."),
                        file = temp,
                        expectedClient = client,
                        expectedAccountSlotId = accountSlotId,
                        expectedUserId = userId
                    )
                    if (!sent.success) {
                        return NexoMessagingResult(false, error = sent.error ?: "Attachment could not be forwarded.")
                    }
                    forwardedCount++
                } finally {
                    temp.delete()
                }
            }
            if (forwardedCount == 0) {
                NexoMessagingResult(false, error = "This message has no forwardable content.")
            } else {
                NexoMessagingResult(true, data = forwardedCount)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(error.message, "Message could not be forwarded."))
        }
    }

    suspend fun getAttachmentSignedUrl(
        attachment: NexoMessageAttachmentRow
    ): NexoMessagingResult<String> {
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            val url = when (attachment.storageBucket) {
                "nexo-message-media" -> client.storage
                    .from(attachment.storageBucket)
                    .createSignedUrl(attachment.storagePath, expiresIn = 60.minutes)
                "nexo-r2" -> NexoCloudflareMediaClient.signedUrl(
                    attachment.storagePath.split("/").getOrNull(1).orEmpty(),
                    attachment.storagePath,
                    client
                )
                else -> throw IllegalStateException("Invalid attachment storage location.")
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            NexoMessagingResult(true, data = url)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Attachment could not be opened."))
        }
    }

    @Serializable
    private data class NexoMessageTranslationResponse(
        val translation: String,
        @SerialName("source_language") val sourceLanguage: String? = null,
        @SerialName("target_language") val targetLanguage: String? = null
    )

    suspend fun translateMessage(messageId: String, targetLanguage: String = "bn"): NexoMessagingResult<String> {
        if (messageId.isBlank() || targetLanguage !in setOf("en", "bn", "hi", "es", "fr")) {
            return NexoMessagingResult(false, error = "Choose a valid message and translation language.")
        }
        return try {
            val response = NexoSupabase.client.functions.invoke(
                function = "nexo-message-translate",
                body = buildJsonObject {
                    put("message_id", messageId)
                    put("target_language", targetLanguage)
                }
            )
            val payload = Json { ignoreUnknownKeys = true }
                .decodeFromString<NexoMessageTranslationResponse>(response.bodyAsText())
            if (payload.translation.isBlank()) NexoMessagingResult(false, error = "The translation service returned an empty result.")
            else NexoMessagingResult(true, data = payload.translation)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(
                error.message,
                "Translation could not be completed. Check the Cloudflare AI configuration and try again."
            ))
        }
    }

    suspend fun createPoll(
        conversationId: String,
        question: String,
        options: List<String>,
        allowsMultiple: Boolean,
        closesAt: String? = null
    ): NexoMessagingResult<String> {
        return try {
            val normalizedOptions = options.map { it.trim() }.filter { it.isNotBlank() }
            if (conversationId.isBlank() || question.trim().isBlank() || normalizedOptions.size !in 2..10) {
                return NexoMessagingResult(false, error = "A poll needs a question and 2–10 options.")
            }
            val messageId = callRpc<String>(
                "nexo_messaging_create_poll",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_question", question.trim())
                    put("p_options", buildJsonArray {
                        normalizedOptions.forEach { add(JsonPrimitive(it)) }
                    })
                    put("p_allows_multiple", allowsMultiple)
                    if (closesAt != null) put("p_closes_at", JsonPrimitive(closesAt)) else put("p_closes_at", JsonNull)
                }
            )
            NexoMessagingResult(true, data = messageId)
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Poll could not be created."))
        }
    }

    suspend fun loadPoll(messageId: String): NexoMessagingResult<List<NexoPollRow>> {
        return try {
            val rows = callRpc<List<NexoPollRow>>(
                "nexo_messaging_get_poll",
                buildJsonObject { put("p_message_id", messageId) }
            )
            NexoMessagingResult(true, data = rows)
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Poll could not be loaded."))
        }
    }

    suspend fun votePoll(messageId: String, optionId: String): NexoMessagingResult<Boolean> {
        return try {
            val result = callRpc<Boolean>(
                "nexo_messaging_vote_poll",
                buildJsonObject {
                    put("p_message_id", messageId)
                    put("p_option_id", optionId)
                }
            )
            NexoMessagingResult(true, data = result)
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Poll vote could not be saved."))
        }
    }

    suspend fun closePoll(messageId: String): NexoMessagingResult<Boolean> {
        return try {
            val result = callRpc<Boolean>(
                "nexo_messaging_close_poll",
                buildJsonObject { put("p_message_id", messageId) }
            )
            NexoMessagingResult(true, data = result)
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Poll could not be closed."))
        }
    }

    suspend fun loadMessageLocation(messageId: String): NexoMessagingResult<NexoMessageLocationRow?> {
        return try {
            val rows = NexoSupabase.client.postgrest.rpc(
                "nexo_messaging_get_location",
                buildJsonObject { put("p_message_id", messageId) }
            ).decodeList<NexoMessageLocationRow>()
            NexoMessagingResult(true, data = rows.firstOrNull())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Location could not be loaded."))
        }
    }

    suspend fun sendLocation(
        conversationId: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double?,
        ttlSeconds: Int = 3600
    ): NexoMessagingResult<String> {
        return try {
            val messageId = callRpc<String>(
                "nexo_messaging_send_location",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_latitude", latitude)
                    put("p_longitude", longitude)
                    accuracyMeters?.let { put("p_accuracy_meters", it) } ?: put("p_accuracy_meters", JsonNull)
                    put("p_ttl_seconds", ttlSeconds)
                }
            )
            NexoMessagingResult(true, data = messageId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Location could not be shared."))
        }
    }

    suspend fun submitMessageReport(
        reason: String,
        details: String?,
        messageId: String?,
        reportedUserId: String?
    ): NexoMessagingResult<String> {
        return try {
            val reportId = callRpc<String>(
                "nexo_messaging_submit_report",
                buildJsonObject {
                    put("p_reason", reason)
                    put("p_details", details)
                    put("p_message_id", messageId)
                    put("p_reported_user_id", reportedUserId)
                }
            )
            NexoMessagingResult(true, data = reportId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Report could not be submitted."))
        }
    }

    @Serializable
    private data class NexoReadReceiptPreferenceRow(
        @SerialName("show_read_receipts") val showReadReceipts: Boolean = true
    )

    @Serializable
    private data class NexoMessagingPrivacyPreferenceRow(
        @SerialName("allow_messages_from") val allowMessagesFrom: String = "friends_only"
    )

    suspend fun loadReadReceiptPreference(): NexoMessagingResult<Boolean> {
        return try {
            if (currentUserId() == null) {
                return NexoMessagingResult(false, error = "Please sign in again.")
            }
            val rows = NexoSupabase.client.postgrest
                .from("message_privacy_settings")
                .select { filter { eq("user_id", currentUserId()!!) } }
                .decodeList<NexoReadReceiptPreferenceRow>()
            NexoMessagingResult(true, data = rows.firstOrNull()?.showReadReceipts ?: true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Read receipt preference could not be loaded."))
        }
    }

    suspend fun updateReadReceiptPreference(enabled: Boolean): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_update_read_receipts", buildJsonObject {
            put("p_show_read_receipts", enabled)
        })

    suspend fun loadMessagingPrivacy(): NexoMessagingResult<String> {
        return try {
            val userId = currentUserId()
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            val rows = NexoSupabase.client.postgrest
                .from("message_privacy_settings")
                .select { filter { eq("user_id", userId) } }
                .decodeList<NexoMessagingPrivacyPreferenceRow>()
            val setting = rows.firstOrNull()?.allowMessagesFrom ?: "friends_only"
            if (setting !in setOf("everyone", "friends_only", "nobody")) {
                NexoMessagingResult(false, error = "Messaging privacy preference is invalid.")
            } else {
                NexoMessagingResult(true, data = setting)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                false,
                error = nexoSafeMessagingError(
                    e.message,
                    "Messaging privacy preference could not be loaded."
                )
            )
        }
    }

    suspend fun updateMessagingPrivacy(setting: String): NexoMessagingResult<Boolean> =
        runMessageAction("nexo_messaging_update_privacy", buildJsonObject {
            put("p_allow_messages_from", setting)
        })

    suspend fun loadMutedConversations(): NexoMessagingResult<List<NexoMutedConversationRow>> {
        return try {
            val rows = callRpc<List<NexoMutedConversationRow>>(
                "nexo_notifications_get_my_muted_conversations"
            )
            NexoMessagingResult(success = true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Muted conversations could not be loaded.")
            )
        }
    }

    suspend fun setConversationMuted(
        conversationId: String,
        mutedUntil: String?
    ): NexoMessagingResult<Boolean> {
        if (conversationId.isBlank()) {
            return NexoMessagingResult(success = false, error = "Invalid conversation.")
        }
        return try {
            val result = callRpc<Boolean>(
                "nexo_notifications_set_conversation_mute",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    if (mutedUntil == null) {
                        put("p_muted_until", JsonNull)
                    } else {
                        put("p_muted_until", mutedUntil)
                    }
                }
            )
            NexoMessagingResult(success = true, data = result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(
                success = false,
                error = nexoSafeMessagingError(e.message, "Conversation notification settings could not be updated.")
            )
        }
    }


    suspend fun loadConversationChatTheme(
        conversationId: String
    ): NexoMessagingResult<String> {
        if (conversationId.isBlank()) return NexoMessagingResult(false, error = "Invalid conversation.")
        return try {
            val theme = callRpc<String>(
                "nexo_messaging_get_chat_theme",
                buildJsonObject { put("p_conversation_id", conversationId) }
            )
            NexoMessagingResult(true, data = theme)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Chat theme could not be loaded."))
        }
    }

    suspend fun setConversationChatTheme(
        conversationId: String,
        theme: String
    ): NexoMessagingResult<Boolean> {
        val allowedThemes = setOf("default", "ocean", "forest", "sunset", "lavender", "midnight")
        if (conversationId.isBlank() || theme !in allowedThemes) {
            return NexoMessagingResult(false, error = "Invalid chat theme.")
        }
        return try {
            val updated = callRpc<Boolean>(
                "nexo_messaging_set_chat_theme",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_theme", theme)
                }
            )
            NexoMessagingResult(true, data = updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Chat theme could not be updated."))
        }
    }

    suspend fun loadConversationDisappearingTimer(
        conversationId: String
    ): NexoMessagingResult<Int> {
        return try {
            if (currentUserId() == null || conversationId.isBlank()) {
                return NexoMessagingResult(false, error = "Please sign in again.")
            }
            val rows = NexoSupabase.client.postgrest
                .from("conversations")
                .select {
                    filter { eq("id", conversationId) }
                }
                .decodeList<NexoConversationRow>()
            val row = rows.firstOrNull()
                ?: return NexoMessagingResult(false, error = "Conversation unavailable.")
            NexoMessagingResult(true, data = row.disappearingTimerSeconds)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Timer setting could not be loaded."))
        }
    }

    suspend fun setConversationDisappearingTimer(
        conversationId: String,
        timerSeconds: Int
    ): NexoMessagingResult<Boolean> {
        if (conversationId.isBlank() || timerSeconds !in setOf(0, 86400, 604800, 7776000)) {
            return NexoMessagingResult(false, error = "Invalid disappearing-message timer.")
        }
        return try {
            val result = callRpc<Boolean>(
                "nexo_messaging_set_disappearing_timer",
                buildJsonObject {
                    put("p_conversation_id", conversationId)
                    put("p_timer_seconds", timerSeconds)
                }
            )
            NexoMessagingResult(true, data = result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Timer setting could not be updated."))
        }
    }


    suspend fun createConversationAlbum(conversationId: String, title: String): NexoMessagingResult<String> {
        return try {
            require(conversationId.isNotBlank() && title.trim().length in 1..80) { "Enter an album name (1–80 characters)." }
            val id = callRpc<String>("nexo_albums_create", buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_title", title.trim())
            })
            NexoMessagingResult(true, data = id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Album could not be created."))
        }
    }

    suspend fun loadConversationAlbums(conversationId: String): NexoMessagingResult<List<NexoConversationAlbumRow>> {
        return try {
            val rows = NexoSupabase.client.postgrest.rpc(
                "nexo_albums_list", buildJsonObject { put("p_conversation_id", conversationId) }
            ).decodeList<NexoConversationAlbumRow>()
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Albums could not be loaded."))
        }
    }

    suspend fun loadConversationAlbumItems(albumId: String): NexoMessagingResult<List<NexoConversationAlbumItemRow>> {
        return try {
            val rows = NexoSupabase.client.postgrest.rpc(
                "nexo_albums_items", buildJsonObject { put("p_album_id", albumId) }
            ).decodeList<NexoConversationAlbumItemRow>()
            NexoMessagingResult(true, data = rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Album items could not be loaded."))
        }
    }

    suspend fun uploadConversationAlbumItem(
        conversationId: String,
        albumId: String,
        fileName: String,
        mimeType: String,
        file: File
    ): NexoMessagingResult<String> {
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            require(mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "video/mp4")) {
                "Albums support JPEG, PNG, WebP, GIF and MP4 files."
            }
            require(file.isFile && file.length() in 1L..(50L * 1024L * 1024L)) {
                "Album media must be between 1 byte and 50 MB."
            }
            require(conversationId.isNotBlank() && albumId.isNotBlank()) { "Invalid album." }
            val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "album_media" }
            val path = "$userId/$conversationId/albums/$albumId/${UUID.randomUUID()}_$safeName"
            val bucket = client.storage.from("nexo-message-media")
            retryNexoResumableUpload {
                val upload = bucket.resumable.createOrContinueUpload(path, file) {
                    contentType = ContentType.parse(mimeType)
                }
                upload.startOrResumeUploading()
                upload.stateFlow.first { it.isDone }
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry the upload."
            }
            try {
                val itemId = callRpc<String>("nexo_albums_add_item", buildJsonObject {
                    put("p_album_id", albumId)
                    put("p_storage_path", path)
                    put("p_file_name", safeName)
                    put("p_mime_type", mimeType)
                    put("p_file_size_bytes", file.length())
                }, client = client)
                NexoMessagingResult(true, data = itemId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                try { bucket.delete(path) } catch (_: Exception) { }
                throw e
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Media could not be added to the album."))
        }
    }

    suspend fun getConversationAlbumItemSignedUrl(item: NexoConversationAlbumItemRow): NexoMessagingResult<String> {
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            require(item.storageBucket == "nexo-message-media")
            val url = client.storage.from(item.storageBucket)
                .createSignedUrl(item.storagePath, expiresIn = 60.minutes)
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            NexoMessagingResult(true, data = url)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Album media could not be opened."))
        }
    }

    suspend fun removeConversationAlbumItem(itemId: String): NexoMessagingResult<Boolean> {
        return try {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id
                ?: return NexoMessagingResult(false, error = "Please sign in again.")
            val path = callRpc<String>(
                "nexo_albums_remove_item",
                buildJsonObject { put("p_item_id", itemId) },
                client = client
            )
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            if (path.isBlank()) return NexoMessagingResult(false, error = "You can remove only media you added.")
            client.storage.from("nexo-message-media").delete(path)
            NexoMessagingResult(true, data = true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoMessagingResult(false, error = nexoSafeMessagingError(e.message, "Album media could not be removed."))
        }
    }
}
