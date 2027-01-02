package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.ZoneId

@Serializable
data class NexoNotificationPreferences(
    @SerialName("messages_enabled") val messagesEnabled: Boolean = true,
    @SerialName("group_notifications_enabled") val groupNotificationsEnabled: Boolean = true,
    @SerialName("calls_enabled") val callsEnabled: Boolean = true,
    @SerialName("friend_requests_enabled") val friendRequestsEnabled: Boolean = true,
    @SerialName("reactions_enabled") val reactionsEnabled: Boolean = true,
    @SerialName("comments_enabled") val commentsEnabled: Boolean = true,
    @SerialName("follows_enabled") val followsEnabled: Boolean = true,
    @SerialName("mentions_enabled") val mentionsEnabled: Boolean = true,
    @SerialName("birthdays_enabled") val birthdaysEnabled: Boolean = true,
    @SerialName("story_views_enabled") val storyViewsEnabled: Boolean = true,
    @SerialName("system_notifications_enabled") val systemNotificationsEnabled: Boolean = true,
    @SerialName("quiet_hours_enabled") val quietHoursEnabled: Boolean = false,
    @SerialName("quiet_hours_start") val quietHoursStart: String? = null,
    @SerialName("quiet_hours_end") val quietHoursEnd: String? = null,
    val timezone: String = "Asia/Dhaka",
    @SerialName("notification_sound") val notificationSound: String = "nexo_notif_sparkle",
    @SerialName("message_sound") val messageSound: String = "nexo_msg_messenger",
    @SerialName("call_sound") val callSound: String = "nexo_call_wave"
)

data class NexoNotificationPreferencesResult(
    val success: Boolean,
    val data: NexoNotificationPreferences? = null,
    val error: String? = null
)

internal suspend fun executeNotificationPreferencesRequest(
    fallbackMessage: String,
    request: suspend () -> NexoNotificationPreferences
): NexoNotificationPreferencesResult {
    return try {
        NexoNotificationPreferencesResult(
            success = true,
            data = request()
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        NexoNotificationPreferencesResult(
            success = false,
            error = nexoSafeMessagingError(error.message, fallbackMessage)
        )
    }
}

object NotificationPreferencesRepository {

    suspend fun load(): NexoNotificationPreferencesResult {
        if (MessagingRepository.currentUserId().isNullOrBlank()) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Please sign in again."
            )
        }

        return executeNotificationPreferencesRequest(
            "Notification preferences could not be loaded."
        ) {
            NexoSupabase.client.postgrest
                .rpc("nexo_notifications_get_preferences")
                .decodeAs<NexoNotificationPreferences>()
        }
    }

    suspend fun updateQuietHours(
        enabled: Boolean, start: String, end: String, timezone: String
    ): NexoNotificationPreferencesResult {
        val timePattern = Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")
        if (!timePattern.matches(start) || !timePattern.matches(end) || runCatching { ZoneId.of(timezone) }.isFailure) {
            return NexoNotificationPreferencesResult(success = false, error = "Enter valid 24-hour times and an IANA time zone such as Asia/Kolkata.")
        }
        if (MessagingRepository.currentUserId().isNullOrBlank()) {
            return NexoNotificationPreferencesResult(success = false, error = "Please sign in again.")
        }

        return executeNotificationPreferencesRequest("Quiet hours could not be saved.") {
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_notifications_update_preferences",
                parameters = buildJsonObject {
                    put("p_preferences", buildJsonObject {
                        put("quiet_hours_enabled", enabled)
                        put("quiet_hours_start", start)
                        put("quiet_hours_end", end)
                        put("timezone", timezone)
                    })
                }
            ).decodeAs<NexoNotificationPreferences>()
        }
    }

    suspend fun updateBoolean(
        preference: String,
        enabled: Boolean
    ): NexoNotificationPreferencesResult {
        val allowed = setOf(
            "messages_enabled",
            "group_notifications_enabled",
            "calls_enabled",
            "friend_requests_enabled",
            "reactions_enabled",
            "comments_enabled",
            "follows_enabled",
            "mentions_enabled",
            "birthdays_enabled",
            "story_views_enabled",
            "system_notifications_enabled",
            "quiet_hours_enabled"
        )

        if (preference !in allowed) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Unsupported notification preference."
            )
        }
        if (MessagingRepository.currentUserId().isNullOrBlank()) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Please sign in again."
            )
        }

        return executeNotificationPreferencesRequest(
            "Your notification preference could not be saved."
        ) {
            NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_notifications_update_preferences",
                    parameters = buildJsonObject {
                        put("p_preferences", buildJsonObject {
                            put(preference, enabled)
                        })
                    }
                )
                .decodeAs<NexoNotificationPreferences>()
        }
    }

    suspend fun updateSound(
        preference: String,
        soundId: String
    ): NexoNotificationPreferencesResult {
        val cleanSound = soundId.trim()
        if (!NexoSoundCatalog.isValidSoundForColumn(preference, cleanSound)) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Unsupported sound selection."
            )
        }
        if (MessagingRepository.currentUserId().isNullOrBlank()) {
            return NexoNotificationPreferencesResult(
                success = false,
                error = "Please sign in again."
            )
        }

        return executeNotificationPreferencesRequest(
            "Your sound preference could not be saved."
        ) {
            NexoSupabase.client.postgrest
                .rpc(
                    function = "nexo_notifications_update_preferences",
                    parameters = buildJsonObject {
                        put("p_preferences", buildJsonObject {
                            put(preference, cleanSound)
                        })
                    }
                )
                .decodeAs<NexoNotificationPreferences>()
        }
    }
}

