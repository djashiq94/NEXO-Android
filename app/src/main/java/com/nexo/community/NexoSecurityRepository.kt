package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoRegisteredDevice(
    @SerialName("device_id") val deviceId: String,
    val platform: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("last_seen_at") val lastSeenAt: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class NexoAuthSession(
    @SerialName("session_id") val sessionId: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("refreshed_at") val refreshedAt: String? = null,
    @SerialName("not_after") val notAfter: String? = null,
    val aal: String? = null,
    @SerialName("user_agent") val userAgent: String? = null,
    @SerialName("is_current") val isCurrent: Boolean = false
)

@Serializable
data class NexoSecurityEvent(
    @SerialName("event_id") val eventId: String,
    @SerialName("event_type") val eventType: String,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("device_name") val deviceName: String? = null,
    val platform: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null
)

object NexoSecurityRepository {
    suspend fun loadDevices(): List<NexoRegisteredDevice> {
        check(!MessagingRepository.currentUserId().isNullOrBlank()) {
            "Sign in to manage your devices."
        }
        return NexoSupabase.client.postgrest.rpc("nexo_push_get_my_devices")
            .decodeList<NexoRegisteredDevice>()
    }

    suspend fun removeDevice(deviceId: String): Boolean {
        require(deviceId.isNotBlank()) { "Choose a valid device." }
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_push_remove_device",
            parameters = buildJsonObject { put("p_device_id", deviceId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadSessions(limit: Int = 30): List<NexoAuthSession> {
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_auth_sessions_get_my",
            parameters = buildJsonObject {
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", 0)
            }
        ).decodeList<NexoAuthSession>()
    }

    suspend fun revokeSession(sessionId: String): Boolean {
        require(sessionId.isNotBlank()) { "Choose a valid session." }
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_auth_sessions_revoke",
            parameters = buildJsonObject { put("p_session_id", sessionId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadSecurityEvents(limit: Int = 30): List<NexoSecurityEvent> {
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_security_events_get_my",
            parameters = buildJsonObject {
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", 0)
            }
        ).decodeList<NexoSecurityEvent>()
    }

    suspend fun markSecurityEventRead(eventId: String): Boolean {
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_security_events_mark_read",
            parameters = buildJsonObject { put("p_event_id", eventId) }
        ).decodeAs<Boolean>()
    }
}
