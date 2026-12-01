package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoNotificationPreferences(
    @SerialName("messages_enabled") val messagesEnabled: Boolean = true,
    @SerialName("group_notifications_enabled") val groupNotificationsEnabled: Boolean = true,
    @SerialName("friend_requests_enabled") val friendRequestsEnabled: Boolean = true,
    @SerialName("reactions_enabled") val reactionsEnabled: Boolean = true,
    @SerialName("comments_enabled") val commentsEnabled: Boolean = true,
    @SerialName("quiet_hours_enabled") val quietHoursEnabled: Boolean = false,
    @SerialName("quiet_hours_start") val quietHoursStart: String? = null,
    @SerialName("quiet_hours_end") val quietHoursEnd: String? = null,
    val timezone: String = "Asia/Dhaka"
)

data class NexoNotificationPreferencesResult(
    val success: Boolean,
    val data: NexoNotificationPreferences? = null,
    val error: String? = null
)

object NotificationPreferencesRepository {

    suspend fun load(): NexoNotificationPreferencesResult {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationPreferencesResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val preferences = NexoSupabase.client.postgrest
                .rpc("nexo_notifications_get_preferences")
                .decodeAs<NexoNotificationPreferences>()

            NexoNotificationPreferencesResult(
                success = true,
                data = preferences
            )
        } catch (e: Exception) {
            NexoNotificationPreferencesResult(
                success = false,
                error = e.message ?: "Notification preferences could not be loaded."
            )
        }
    }

    suspend fun updateBoolean(
        preference: String,
        enabled: Boolean
    ): NexoNotificationPreferencesResult {
        val allowed = setOf(
            "messages_enabled",
            "group_notifications_enabled",
            "friend_requests_enabled",
            "reactions_enabled",
            "comments_enabled",
            "quiet_hours_enabled"
        )

        if (preference !in allowed) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Unsupported notification preference."
            )
        }

        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) {
                return NexoNotificationPreferencesResult(
                    success = false,
                    error = "Please sign in again."
                )
            }

            val updated = NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_notifications_update_preferences",
                    parameters = buildJsonObject {
                        put("p_preferences", buildJsonObject {
                            put(preference, enabled)
                        })
                    }
                )
                .decodeAs<NexoNotificationPreferences>()

            NexoNotificationPreferencesResult(
                success = true,
                data = updated
            )
        } catch (e: Exception) {
            NexoNotificationPreferencesResult(
                success = false,
                error = e.message ?: "Your notification preference could not be saved."
            )
        }
    }
}
