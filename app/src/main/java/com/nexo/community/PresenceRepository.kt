
package com.nexo.community

import android.util.Log
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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

        if (
            activeUserId == userId &&
            activeChannel != null
        ) {
            return
        }

        stopTracking()

        val topic = "nexo:presence:$userId"

        val channel = NexoSupabase.client.channel(topic) {
            isPrivate = true
        }

        try {

            channel.subscribe(
                blockUntilSubscribed = true
            )

            // SDK 3.0.1 expects a JsonObject here.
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
     * Calls the existing secure Supabase RPC.
     */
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
