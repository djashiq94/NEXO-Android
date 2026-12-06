package com.nexo.community

import android.util.Log
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.presenceDataFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

@Serializable
data class NexoPresencePayload(
    val userId: String,
    val onlineAt: Long
)

object PresenceRepository {

    private const val TAG = "NEXO_PRESENCE"
    private const val HEARTBEAT_INTERVAL_MS = 60_000L

    private val heartbeatScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeChannel: RealtimeChannel? = null
    private var activeUserId: String? = null
    private var heartbeatJob: Job? = null

    private suspend fun removeChannelSafely(channel: RealtimeChannel, message: String) {
        withContext(NonCancellable) {
            try {
                NexoSupabase.client.realtime.removeChannel(channel)
            } catch (error: Exception) {
                Log.w(TAG, message, error)
            }
        }
    }

    suspend fun startTracking(userId: String) {
        require(userId.isNotBlank()) {
            "User ID cannot be blank."
        }

        if (activeUserId == userId && activeChannel != null) return

        stopTracking()

        // Record activity before connecting to Realtime. This keeps last-seen
        // useful even when a transient websocket/subscription error occurs.
        updateLastActiveSafely()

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

            // Refresh last_active_at while the app remains in the foreground.
            // This also preserves a useful timestamp if Android kills the app
            // before its normal background lifecycle callback can run.
            heartbeatJob?.cancel()
            heartbeatJob = heartbeatScope.launch {
                while (activeUserId == userId) {
                    delay(HEARTBEAT_INTERVAL_MS)
                    if (activeUserId == userId) {
                        updateLastActiveSafely()
                    }
                }
            }

            Log.d(TAG, "Presence tracking started.")

        } catch (cancelled: CancellationException) {
            removeChannelSafely(channel, "Could not clean up cancelled presence channel.")
            throw cancelled
        } catch (e: Exception) {
            removeChannelSafely(channel, "Could not clean up failed presence channel.")
            Log.e(TAG, "Could not start presence tracking.", e)
            throw e
        }
    }

    suspend fun stopTracking() {
        heartbeatJob?.cancel()
        heartbeatJob = null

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
            removeChannelSafely(channel, "Could not remove presence channel.")
            Log.d(TAG, "Presence tracking stopped.")
        }
    }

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

                removeChannelSafely(channel, "Could not remove presence viewer channel.")
            }
        }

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

            // PostgREST scalar timestamps are normally JSON strings, but
            // tolerate a plain timestamp too so a formatting variation does
            // not silently turn a valid last-seen value into "unavailable".
            val raw = response.data.trim()
            if (raw.isBlank() || raw == "null") {
                null
            } else {
                val parsed = runCatching {
                    Json.parseToJsonElement(raw)
                }.getOrNull()

                when (parsed) {
                    JsonNull -> null
                    is JsonPrimitive -> parsed.contentOrNull
                    else -> raw.removeSurrounding("\"", "\"")
                }
            }

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Could not retrieve last-active timestamp.", e)
            null
        }
    }

    private suspend fun updateLastActiveSafely() {
        try {
            val result = NexoSupabase.client.postgrest.rpc(
                "nexo_presence_update_last_active"
            )
            Log.d(TAG, "Last-active timestamp refreshed.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "Could not update last-active timestamp.", e)
        }
    }
}
