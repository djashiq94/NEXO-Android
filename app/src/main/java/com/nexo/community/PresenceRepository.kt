package com.nexo.community

import android.util.Log
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.serialization.Serializable

@Serializable
private data class NexoPresencePayload(
    val userId: String,
    val onlineAt: Long
)

object PresenceRepository {

    private const val TAG = "NEXO_PRESENCE"

    private var activeChannel: RealtimeChannel? = null
    private var activeUserId: String? = null

    /**
     * Starts live presence for the signed-in user.
     */
    suspend fun startTracking(userId: String) {

        require(userId.isNotBlank()) {
            "User ID cannot be blank."
        }

        // Avoid creating duplicate subscriptions.
        if (
            activeUserId == userId &&
            activeChannel != null
        ) {
            return
        }

        // Remove any previous user's presence channel.
        stopTracking()

        val topic = "nexo:presence:$userId"

        val channel = NexoSupabase.client.channel(topic) {
            // Required for the existing Realtime authorization policies.
            isPrivate = true
        }

        try {

            // Wait until Supabase confirms subscription.
            channel.subscribe(
                blockUntilSubscribed = true
            )

            // Publish this user's online state.
            channel.track(
                NexoPresencePayload(
                    userId = userId,
                    onlineAt = System.currentTimeMillis()
                )
            )

            activeChannel = channel
            activeUserId = userId

            // Record the latest activity timestamp.
            updateLastActiveSafely()

            Log.d(
                TAG,
                "Presence tracking started."
            )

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

            Log.e(
                TAG,
                "Could not start presence tracking.",
                e
            )

            throw e
        }
    }

    /**
     * Stops live presence and records the last-active timestamp.
     */
    suspend fun stopTracking() {

        val channel = activeChannel

        if (channel == null) {
            activeUserId = null
            return
        }

        activeChannel = null
        activeUserId = null

        try {

            // Update last seen before leaving the channel.
            updateLastActiveSafely()

        } finally {

            try {

                NexoSupabase.client.realtime.removeChannel(
                    channel
                )

                Log.d(
                    TAG,
                    "Presence tracking stopped."
                )

            } catch (e: Exception) {

                Log.w(
                    TAG,
                    "Could not remove presence channel.",
                    e
                )
            }
        }
    }

    /**
     * Calls the existing secure Supabase RPC.
     */
    private suspend fun updateLastActiveSafely() {

        try {

            NexoSupabase.client.postgrest.rpc(
                "nexo_presence_update_last_active"
            )

        } catch (e: Exception) {

            // Presence should still work if the timestamp
            // update temporarily fails due to connectivity.
            Log.w(
                TAG,
                "Could not update last-active timestamp.",
                e
            )
        }
    }
}
