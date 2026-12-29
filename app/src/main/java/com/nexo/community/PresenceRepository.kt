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
import kotlinx.coroutines.CompletableDeferred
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
import java.util.concurrent.atomic.AtomicBoolean

@Serializable
data class NexoPresencePayload(
    val userId: String,
    val onlineAt: Long
)

object PresenceRepository {

    private const val TAG = "NEXO_PRESENCE"
    private const val HEARTBEAT_INTERVAL_MS = 60_000L
    private val INITIAL_CONNECT_RETRY_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)

    private val heartbeatScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeChannel: RealtimeChannel? = null
    @Volatile
    private var activeClient: io.github.jan.supabase.SupabaseClient? = null
    @Volatile
    private var activeUserId: String? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    private suspend fun removeChannelSafely(
        client: io.github.jan.supabase.SupabaseClient,
        channel: RealtimeChannel,
        message: String
    ) {
        withContext(NonCancellable) {
            try {
                client.realtime.removeChannel(channel)
            } catch (error: Exception) {
                Log.w(TAG, message, error)
            }
        }
    }

    private suspend fun createTrackedPresenceChannel(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String
    ): RealtimeChannel {
        val channel = client.channel("nexo:presence:$userId") {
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
            return channel
        } catch (cancelled: CancellationException) {
            removeChannelSafely(
                client,
                channel,
                "Could not clean up cancelled presence channel."
            )
            throw cancelled
        } catch (error: Exception) {
            removeChannelSafely(
                client,
                channel,
                "Could not clean up failed presence channel."
            )
            throw error
        }
    }

    private fun monitorPresenceConnection(
        userId: String,
        owningClient: io.github.jan.supabase.SupabaseClient,
        initialChannel: RealtimeChannel
    ) {
        reconnectJob?.cancel()
        reconnectJob = heartbeatScope.launch {
            val retryDelaysMs = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)
            var reconnectAttempt = 0
            var channel = initialChannel

            while (activeUserId == userId) {
                val disconnectedSignal = CompletableDeferred<Unit>()
                val statusCollector = launch {
                    channel.status.collect { channelStatus ->
                        if (
                            shouldRestartNexoRealtimeChannel(
                                hasEverSubscribed = true,
                                isCurrentlySubscribed =
                                    channelStatus == RealtimeChannel.Status.SUBSCRIBED
                            )
                        ) {
                            disconnectedSignal.complete(Unit)
                        }
                    }
                }

                try {
                    disconnectedSignal.await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } finally {
                    statusCollector.cancel()
                }

                if (activeUserId != userId) break
                if (activeChannel === channel) activeChannel = null
                removeChannelSafely(
                    owningClient,
                    channel,
                    "Could not remove disconnected presence publisher channel."
                )

                var replacement: RealtimeChannel? = null
                while (activeUserId == userId && replacement == null) {
                    val retryIndex =
                        reconnectAttempt.coerceIn(0, retryDelaysMs.lastIndex)
                    delay(retryDelaysMs[retryIndex])
                    if (activeUserId != userId) break

                    try {
                        replacement = createTrackedPresenceChannel(owningClient, userId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.w(
                            TAG,
                            "Presence publisher reconnect failed; retrying.",
                            error
                        )
                        reconnectAttempt += 1
                    }
                }

                if (activeUserId != userId) {
                    replacement?.let {
                        removeChannelSafely(
                            owningClient,
                            it,
                            "Could not remove presence channel after account change."
                        )
                    }
                    break
                }

                val reconnected = replacement ?: break
                activeChannel = reconnected
                channel = reconnected
                reconnectAttempt = 0
                updateLastActiveSafely(owningClient)
                Log.d(TAG, "Presence tracking reconnected.")
            }
        }
    }

    suspend fun startTracking(userId: String) {
        require(userId.isNotBlank()) {
            "User ID cannot be blank."
        }

        if (activeUserId == userId && activeChannel != null) return

        stopTracking()

        // Bind the long-lived publisher work to the client/account that started it.
        // This prevents an account switch during connection/retry from allowing
        // a heartbeat or reconnect to use the newly active account's client.
        val owningClient = NexoSupabase.client
        activeClient = owningClient
        activeUserId = userId

        // Record activity before connecting to Realtime. This keeps last-seen
        // useful even when a transient websocket/subscription error occurs.
        updateLastActiveSafely(owningClient)

        try {
            val channel = connectNexoPresenceWithRetry(
                retryDelaysMs = INITIAL_CONNECT_RETRY_DELAYS_MS,
                connect = { createTrackedPresenceChannel(owningClient, userId) },
                onRetry = { attempt, retryDelayMs, error ->
                    NexoDiagnostics.record(
                        "presence_publisher_initial_connect_retry",
                        "attempt=$attempt; retry_delay_ms=$retryDelayMs; exception_type=${error.javaClass.simpleName}"
                    )
                }
            )
            activeChannel = channel
            monitorPresenceConnection(userId, owningClient, channel)

            // Refresh last_active_at while the app remains in the foreground.
            // This also preserves a useful timestamp if Android kills the app
            // before its normal background lifecycle callback can run.
            heartbeatJob?.cancel()
            heartbeatJob = heartbeatScope.launch {
                while (activeUserId == userId) {
                    delay(HEARTBEAT_INTERVAL_MS)
                    if (activeUserId == userId) {
                        updateLastActiveSafely(owningClient)
                    }
                }
            }

            Log.d(TAG, "Presence tracking started.")

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (activeUserId == userId) activeUserId = null
            if (activeChannel == null || activeUserId == null) activeChannel = null
            if (activeClient === owningClient || activeUserId == null) activeClient = null
            reconnectJob?.cancel()
            reconnectJob = null
            Log.e(TAG, "Could not start online presence.", error)
            throw error
        }
    }

    suspend fun stopTracking() {
        activeUserId = null
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        val channel = activeChannel
        val client = activeClient

        if (channel == null) {
            updateLastActiveSafely()
            return
        }

        activeChannel = null
        activeClient = null

        try {
            updateLastActiveSafely(client ?: NexoSupabase.client)
        } finally {
            if (client != null) {
                removeChannelSafely(client, channel, "Could not remove presence channel.")
            }
            Log.d(TAG, "Presence tracking stopped.")
        }
    }

    fun observeOnlineStatus(userId: String): Flow<Boolean> =
        channelFlow {
            require(userId.isNotBlank()) {
                "User ID cannot be blank."
            }

            val topic = "nexo:presence:$userId"
            val retryDelaysMs = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)
            var reconnectAttempt = 0

            while (true) {
                val observerClient = NexoSupabase.client
                val channel = observerClient.channel(topic) {
                    isPrivate = true
                }
                val everSubscribed = AtomicBoolean(false)
                val disconnectedSignal = CompletableDeferred<Unit>()
                val presenceFlow =
                    channel.presenceDataFlow<NexoPresencePayload>()

                val presenceCollector = launch {
                    presenceFlow.collect { presences ->
                        send(
                            presences.any { presence ->
                                presence.userId == userId
                            }
                        )
                    }
                }
                val statusCollector = launch {
                    channel.status.collect { channelStatus ->
                        val channelReady =
                            channelStatus == RealtimeChannel.Status.SUBSCRIBED
                        if (channelReady) everSubscribed.set(true)

                        if (
                            shouldRestartNexoRealtimeChannel(
                                hasEverSubscribed = everSubscribed.get(),
                                isCurrentlySubscribed = channelReady
                            )
                        ) {
                            // A lost observer channel must not leave a stale
                            // online indicator visible while the socket recovers.
                            send(false)
                            disconnectedSignal.complete(Unit)
                        }
                    }
                }

                var shouldRetry = false
                try {
                    channel.subscribe(blockUntilSubscribed = true)
                    everSubscribed.set(true)
                    reconnectAttempt = 0
                    disconnectedSignal.await()
                    shouldRetry = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "Presence observer channel failed; retrying.", error)
                    send(false)
                    shouldRetry = true
                } finally {
                    statusCollector.cancel()
                    presenceCollector.cancel()
                    removeChannelSafely(
                        observerClient,
                        channel,
                        "Could not remove presence viewer channel."
                    )
                }

                if (!shouldRetry) return@channelFlow

                reconnectAttempt += 1
                val retryIndex =
                    (reconnectAttempt - 1).coerceIn(0, retryDelaysMs.lastIndex)
                delay(retryDelaysMs[retryIndex])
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

    private suspend fun updateLastActiveSafely(
        client: io.github.jan.supabase.SupabaseClient = NexoSupabase.client
    ) {
        try {
            val result = client.postgrest.rpc(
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
