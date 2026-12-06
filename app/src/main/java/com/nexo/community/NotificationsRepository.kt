package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.CancellationException

@Serializable
data class NexoNotificationItem(
    @SerialName("notification_id") val id: String,
    @SerialName("notification_type") val notificationType: String,
    val category: String,
    val priority: Int = 0,
    val title: String,
    val body: String = "",
    @SerialName("actor_id") val actorId: String? = null,
    @SerialName("actor_name") val actorName: String? = null,
    @SerialName("actor_photo_path") val actorPhotoPath: String? = null,
    @SerialName("target_type") val targetType: String? = null,
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("event_count") val eventCount: Int = 1,
    @SerialName("created_at") val createdAt: String,
    @SerialName("last_event_at") val lastEventAt: String,
    @SerialName("read_at") val readAt: String? = null
)

data class NexoNotificationResult<T>(
    val success: Boolean,
    val data: T? = null,
    val error: String? = null
)

object NotificationsRepository {

    suspend fun load(
        category: String? = null,
        limit: Int = 30,
        offset: Int = 0,
        unreadOnly: Boolean = false
    ): NexoNotificationResult<List<NexoNotificationItem>> {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationResult(false, error = "Please sign in again.")
            }
            val rows = NexoSupabase.client.postgrest.rpc(
                function = "nexo_notifications_get_feed",
                parameters = buildJsonObject {
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceIn(0, 10000))
                    put("p_unread_only", unreadOnly)
                    if (category.isNullOrBlank()) put("p_category", JsonNull)
                    else put("p_category", category)
                }
            ).decodeList<NexoNotificationItem>()
            NexoNotificationResult(true, rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoNotificationResult(
                false,
                error = nexoSafeMessagingError(e.message, "Notifications could not be loaded.")
            )
        }
    }

    suspend fun unreadCount(): NexoNotificationResult<Long> {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationResult(false, error = "Please sign in again.")
            }
            val count = NexoSupabase.client.postgrest
                .rpc("nexo_notifications_get_unread_count")
                .decodeAs<Long>()
            NexoNotificationResult(true, count)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoNotificationResult(
                false,
                error = nexoSafeMessagingError(e.message, "Unread count is unavailable.")
            )
        }
    }

    suspend fun markRead(notificationId: String): NexoNotificationResult<Boolean> =
        runBooleanRpc("nexo_notifications_mark_read", buildJsonObject {
            put("p_notification_id", notificationId)
        }, "This notification could not be marked as read.")

    suspend fun markUnread(notificationId: String): NexoNotificationResult<Boolean> =
        runBooleanRpc("nexo_notifications_mark_unread", buildJsonObject {
            put("p_notification_id", notificationId)
        }, "This notification could not be marked as unread.")

    suspend fun markAllRead(): NexoNotificationResult<Int> {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationResult(false, error = "Please sign in again.")
            }
            val count = NexoSupabase.client.postgrest
                .rpc("nexo_notifications_mark_all_read")
                .decodeAs<Int>()
            NexoNotificationResult(true, count)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoNotificationResult(
                false,
                error = nexoSafeMessagingError(e.message, "Notifications could not be marked as read.")
            )
        }
    }

    suspend fun delete(notificationId: String): NexoNotificationResult<Boolean> =
        runBooleanRpc("nexo_notifications_delete", buildJsonObject {
            put("p_notification_id", notificationId)
        }, "This notification could not be deleted.")

    private suspend fun runBooleanRpc(
        function: String,
        parameters: kotlinx.serialization.json.JsonObject,
        fallback: String
    ): NexoNotificationResult<Boolean> {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationResult(false, error = "Please sign in again.")
            }
            val value = NexoSupabase.client.postgrest
                .rpc(function = function, parameters = parameters)
                .decodeAs<Boolean>()
            NexoNotificationResult(true, value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            NexoNotificationResult(
                false,
                error = nexoSafeMessagingError(e.message, fallback)
            )
        }
    }
}
