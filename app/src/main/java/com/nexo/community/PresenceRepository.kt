
package com.nexo.community

import android.util.Log
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.presenceDataFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.parseToJsonElement

@Serializable
data class NexoPresencePayload(
    val userId: String,
    val onlineAt: Long
)

object PresenceRepository {

    private const val TAG = "NEXO_PRESENCE"

    private var activeChannel: RealtimeChannel? = null
    private var activeUserId: String? = null

    suspend fun startTracking(userId: String) {
        require(userId.isNotBlank()) {
            "User ID cannot be blank."
        }

        if (activeUserId == userId && activeChannel != null) return

        stopTracking()

        val topic = "nexo:presence:$userId"

        val channel = NexoSupabase.client.channel(topic) {
            isPrivate = true
        }

        try {
            channel.subscribe(blockUntilSubscribed = true)

            channel.track(
                buildJsonObject {
                    put("userId", userId)
                    put("onlineAt", System.currentTimeMillis())
                }
            )

            activeChannel = channel
            activeUserId = userId

            updateLastActiveSafely()

            Log.d(TAG, "Presence tracking started.")

        } catch (e: Exception) {
            try {
                NexoSupabase.client.realtime.removeChannel(channel)
            } catch (cleanupError: Exception) {
                Log.w(
                    TAG,
                    "Could not clean up failed presence channel.",
                    cleanupError
                )
            }

            Log.e(TAG, "Could not start presence tracking.", e)
            throw e
        }
    }

    suspend fun stopTracking() {
        val channel = activeChannel

        if (channel == null) {
            activeUserId = null
            return
        }

        activeChannel = null
        activeUserId = null

        try {
            updateLastActiveSafely()
        } finally {
            try {
                NexoSupabase.client.realtime.removeChannel(channel)
                Log.d(TAG, "Presence tracking stopped.")
            } catch (e: Exception) {
                Log.w(TAG, "Could not remove presence channel.", e)
            }
        }
    }

    /**
     * Observes another user's online status in real time.
     */
    fun observeOnlineStatus(userId: String): Flow<Boolean> =
        channelFlow {
            require(userId.isNotBlank()) {
                "User ID cannot be blank."
            }

            val topic = "nexo:presence:$userId"

            val channel = NexoSupabase.client.channel(topic) {
                isPrivate = true
            }

            val presenceFlow =
                channel.presenceDataFlow<NexoPresencePayload>()

            val collector = launch {
                presenceFlow.collect { presences ->
                    send(
                        presences.any { presence ->
                            presence.userId == userId
                        }
                    )
                }
            }

            try {
                channel.subscribe(blockUntilSubscribed = true)
                awaitCancellation()

            } finally {
                collector.cancel()

                try {
                    NexoSupabase.client.realtime.removeChannel(channel)
                } catch (e: Exception) {
                    Log.w(
                        TAG,
                        "Could not remove presence viewer channel.",
                        e
                    )
                }
            }
        }

    /**
     * Retrieves the last-active timestamp through the secure RPC.
     * Returns null when unavailable or hidden by privacy settings.
     */
    suspend fun getLastActive(userId: String): String? {
        require(userId.isNotBlank()) {
            "User ID cannot be blank."
        }

        return try {
            val response = NexoSupabase.client.postgrest.rpc(
                "nexo_presence_get_last_active",
                buildJsonObject {
                    put("p_target_user_id", userId)
                }
            )

            val json = Json.parseToJsonElement(response.data)

            when (json) {
                JsonNull -> null
                is JsonPrimitive -> json.contentOrNull
                else -> null
            }

        } catch (e: Exception) {
            Log.w(
                TAG,
                "Could not retrieve last-active timestamp.",
                e
            )
            null
        }
    }

    private suspend fun updateLastActiveSafely() {
        try {
            NexoSupabase.client.postgrest.rpc(
                "nexo_presence_update_last_active"
            )
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Could not update last-active timestamp.",
                e
            )
        }
    }
}
