package com.nexo.community

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.cloudflare.realtimekit.RealtimeKitClient
import com.cloudflare.realtimekit.RtkMeetingRoomEventListener
import com.cloudflare.realtimekit.errors.MeetingError
import com.cloudflare.realtimekit.meta.SocketConnectionState
import com.cloudflare.realtimekit.meta.SocketState
import com.cloudflare.realtimekit.models.RtkMeetingInfo
import com.cloudflare.realtimekit.ui.RealtimeKitUIBuilder
import com.cloudflare.realtimekit.ui.RealtimeKitUIInfo
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.atomic.AtomicBoolean

@Serializable
data class NexoCallActionResponse(
    @SerialName("call_id") val callId: String? = null,
    @SerialName("call_type") val callType: String? = null,
    @SerialName("auth_token") val authToken: String? = null,
    val success: Boolean? = null,
    val error: String? = null
)

@Serializable
data class NexoCallParticipantRow(
    val id: String,
    @SerialName("call_id") val callId: String,
    @SerialName("user_id") val userId: String,
    val status: String,
    @SerialName("invited_at") val invitedAt: String? = null
)

@Serializable
data class NexoCallSessionRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("call_type") val callType: String,
    val status: String,
    @SerialName("created_at") val createdAt: String
)

data class NexoCallResult(
    val success: Boolean,
    val callId: String? = null,
    val callType: String? = null,
    val authToken: String? = null,
    val error: String? = null
)

object CallRepository {
    private val responseJson = Json { ignoreUnknownKeys = true }

    private suspend fun invoke(
        action: String,
        callId: String? = null,
        conversationId: String? = null,
        callType: String? = null
    ): NexoCallResult {
        return try {
            val response = NexoSupabase.client.functions.invoke(
                function = "nexo-call-session",
                body = buildJsonObject {
                    put("action", action)
                    callId?.let { put("call_id", it) }
                    conversationId?.let { put("conversation_id", it) }
                    callType?.let { put("call_type", it) }
                }
            )
            val payload = responseJson.decodeFromString<NexoCallActionResponse>(
                response.bodyAsText()
            )
            if (!payload.error.isNullOrBlank()) {
                NexoCallResult(success = false, error = payload.error)
            } else {
                NexoCallResult(
                    success = payload.success == true || !payload.authToken.isNullOrBlank(),
                    callId = payload.callId,
                    callType = payload.callType,
                    authToken = payload.authToken
                )
            }
        } catch (error: Exception) {
            Log.e("NEXO_CALL", "Call API action failed: $action", error)
            runCatching {
                com.google.firebase.crashlytics.FirebaseCrashlytics
                    .getInstance()
                    .recordException(IllegalStateException("RealtimeKit meeting join failed: ${error.message}"))
            }
            NexoCallResult(
                success = false,
                error = "Calling is temporarily unavailable. Please try again."
            )
        }
    }

    suspend fun startCall(conversationId: String, callType: String): NexoCallResult =
        invoke(
            action = "start",
            conversationId = conversationId,
            callType = callType
        )

    suspend fun joinCall(callId: String): NexoCallResult =
        invoke(action = "join", callId = callId)

    suspend fun declineCall(callId: String): NexoCallResult =
        invoke(action = "decline", callId = callId)

    suspend fun cancelCall(callId: String): NexoCallResult =
        invoke(action = "cancel", callId = callId)

    suspend fun endCall(callId: String): NexoCallResult =
        invoke(action = "end", callId = callId)

    suspend fun loadIncomingCall(conversationId: String): NexoCallSessionRow? {
        val userId = MessagingRepository.currentUserId() ?: return null
        return try {
            val invitations = NexoSupabase.client.postgrest
                .from("call_participants")
                .select {
                    filter {
                        eq("user_id", userId)
                        eq("status", "invited")
                    }
                    order("invited_at", Order.DESCENDING)
                    limit(10L)
                }
                .decodeList<NexoCallParticipantRow>()

            val callIds = invitations.map { it.callId }.distinct()
            if (callIds.isEmpty()) return null

            NexoSupabase.client.postgrest
                .from("call_sessions")
                .select {
                    filter {
                        isIn("id", callIds)
                        eq("conversation_id", conversationId)
                        isIn("status", listOf("ringing", "active"))
                    }
                    order("created_at", Order.DESCENDING)
                    limit(1L)
                }
                .decodeList<NexoCallSessionRow>()
                .firstOrNull()
                ?.takeIf {
                    runCatching {
                        java.time.Instant.parse(it.createdAt)
                            .isAfter(java.time.Instant.now().minusSeconds(90))
                    }.getOrDefault(false)
                }
        } catch (_: Exception) {
            null
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun launchNexoRealtimeKitMeeting(
    context: Context,
    authToken: String,
    callType: String,
    onCallEnded: () -> Unit
) {
    require(authToken.isNotBlank()) {
        "The calling service returned an empty participant token."
    }
    require(callType == "audio" || callType == "video") {
        "Unsupported call type."
    }

    val activity = context.findActivity()
        ?: throw IllegalStateException("Unable to open the calling screen.")
    check(!activity.isFinishing && !activity.isDestroyed) {
        "The app screen is no longer available. Reopen the conversation and try again."
    }

    Log.i("NEXO_CALL", "Preparing RealtimeKit meeting UI for $callType call.")
    val meetingInfo = RtkMeetingInfo(
        authToken = authToken,
        // Pin the Cloudflare RealtimeKit endpoint explicitly. Core 2.x uses
        // realtime.cloudflare.com; the legacy dyte.io domain is no longer valid.
        baseDomain = "realtime.cloudflare.com",
        enableAudio = true,
        enableVideo = callType == "video"
    )
    val uiKitInfo = RealtimeKitUIInfo(
        activity = activity,
        rtkMeetingInfo = meetingInfo
    )
    val uiKit = try {
        RealtimeKitUIBuilder.build(uiKitInfo)
    } catch (error: Exception) {
        Log.e("NEXO_CALL", "RealtimeKit UI construction failed.", error)
        runCatching {
            com.google.firebase.crashlytics.FirebaseCrashlytics
                .getInstance()
                .recordException(IllegalStateException("RealtimeKit meeting join failed: ${error.message}"))
        }
        throw error
    }
    val endReported = AtomicBoolean(false)
    val finishCall = {
        if (endReported.compareAndSet(false, true)) onCallEnded()
    }

    uiKit.meeting.addMeetingRoomEventListener(
        object : RtkMeetingRoomEventListener {
            override fun onMeetingInitStarted() {
                Log.i("NEXO_CALL", "RealtimeKit SDK initialization started for $callType call.")
            }

            override fun onMeetingInitCompleted(meeting: RealtimeKitClient) {
                Log.i("NEXO_CALL", "RealtimeKit SDK initialization completed for $callType call.")
            }

            override fun onMeetingInitFailed(error: MeetingError) {
                Log.e("NEXO_CALL", "RealtimeKit SDK initialization failed: message=${error.message}; error=${error}")
                runCatching {
                    com.google.firebase.crashlytics.FirebaseCrashlytics
                        .getInstance()
                        .recordException(IllegalStateException("RealtimeKit initialization failed: message=${error.message}; error=${error}"))
                }
            }

            override fun onMeetingRoomJoinStarted() {
                Log.i("NEXO_CALL", "RealtimeKit meeting join started for $callType call.")
            }

            override fun onMeetingRoomJoinCompleted(meeting: RealtimeKitClient) {
                Log.i("NEXO_CALL", "RealtimeKit meeting join completed for $callType call.")
            }

            override fun onMeetingRoomJoinFailed(error: MeetingError) {
                Log.e(
                    "NEXO_CALL",
                    "RealtimeKit meeting join failed: ${error.message}; error=${error}"
                )
                runCatching {
                    com.google.firebase.crashlytics.FirebaseCrashlytics
                        .getInstance()
                        .recordException(IllegalStateException("RealtimeKit room join failed: message=${error.message}; error=${error}"))
                }
            }

            override fun onSocketConnectionUpdate(newState: SocketConnectionState) {
                Log.i(
                    "NEXO_CALL",
                    "RealtimeKit socket state=${newState.socketState}; " +
                        "reconnected=${newState.reconnected}; " +
                        "attempt=${newState.reconnectionAttempt}; " +
                        "failed=${newState.isReconnectionFailure}"
                )
                if (newState.socketState == SocketState.RECONNECTING &&
                    newState.reconnectionAttempt == 0
                ) {
                    Log.w("NEXO_CALL", "RealtimeKit socket is attempting to reconnect.")
                }
                if (newState.isReconnectionFailure) {
                    Log.e("NEXO_CALL", "RealtimeKit socket reconnection failed.")
                }
            }

            override fun onMeetingRoomLeaveCompleted() {
                Log.i("NEXO_CALL", "RealtimeKit meeting leave completed.")
                finishCall()
            }

            override fun onMeetingEnded() {
                Log.i("NEXO_CALL", "RealtimeKit meeting ended.")
                finishCall()
            }
        }
    )
    try {
        Log.i("NEXO_CALL", "Launching RealtimeKit meeting activity.")
        uiKit.startMeeting()
    } catch (error: Exception) {
        Log.e("NEXO_CALL", "RealtimeKit failed to launch its meeting activity.", error)
        runCatching {
            com.google.firebase.crashlytics.FirebaseCrashlytics
                .getInstance()
                .recordException(IllegalStateException("RealtimeKit failure: ${error.message}"))
        }
        throw error
    }
}
