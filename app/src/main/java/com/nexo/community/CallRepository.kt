package com.nexo.community

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.cloudflare.realtimekit.RealtimeKitClient
import com.cloudflare.realtimekit.RtkMeetingRoomEventListener
import com.cloudflare.realtimekit.self.RtkSelfEventListener
import com.cloudflare.realtimekit.participants.RtkParticipantsEventListener
import com.cloudflare.realtimekit.participants.RtkRemoteParticipant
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Serializable
data class NexoCallActionResponse(
    @SerialName("call_id") val callId: String? = null,
    @SerialName("call_type") val callType: String? = null,
    @SerialName("auth_token") val authToken: String? = null,
    val success: Boolean? = null,
    val error: String? = null,
    @SerialName("error_code") val errorCode: String? = null
)

@Serializable
data class NexoCallParticipantRow(
    val id: String,
    @SerialName("call_id") val callId: String,
    @SerialName("user_id") val userId: String,
    val status: String,
    @SerialName("invited_at") val invitedAt: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null,
    @SerialName("left_at") val leftAt: String? = null
)

@Serializable
data class NexoCallSessionRow(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("call_type") val callType: String,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("initiated_by") val initiatedBy: String = "",
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("ended_by") val endedBy: String? = null,
    @SerialName("callee_ringing_at") val calleeRingingAt: String? = null,
    @SerialName("ended_reason") val endedReason: String? = null
)

data class NexoCallHistoryItem(
    val call: NexoCallSessionRow,
    val participant: NexoCallParticipantRow
)

data class NexoCallHistoryPage(
    val success: Boolean,
    val items: List<NexoCallHistoryItem> = emptyList(),
    val hasMore: Boolean = false,
    val error: String? = null
)

data class NexoCallResult(
    val success: Boolean,
    val callId: String? = null,
    val callType: String? = null,
    val authToken: String? = null,
    val error: String? = null,
    val errorCode: String? = null
)

object CallRepository {
    private val responseJson = Json { ignoreUnknownKeys = true }
    // Call teardown can arrive after ChatScreen leaves composition, so it must not
    // depend on a rememberCoroutineScope owned by that screen.
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun endCallInBackground(callId: String, reason: String? = null) {
        // Capture the owning client/slot before leaving the UI scope. If the user
        // switches accounts while teardown is running, the cleanup must still
        // mutate the call belonging to the original account rather than the new
        // account's active client.
        val owningClient = NexoSupabase.client
        val owningSlotId = NexoSupabase.activeAccountSlotId()
        cleanupScope.launch {
            if (NexoSupabase.activeAccountSlotId() != owningSlotId) {
                CallDiagnostics.record(
                    "background_call_cleanup_skipped",
                    "reason=account_changed_before_cleanup; call_id=$callId"
                )
                return@launch
            }
            endCall(callId, reason = reason, clientOverride = owningClient)
        }
    }

    fun declineCallInBackground(callId: String, reason: String? = null) {
        val owningClient = NexoSupabase.client
        val owningSlotId = NexoSupabase.activeAccountSlotId()
        cleanupScope.launch {
            if (NexoSupabase.activeAccountSlotId() != owningSlotId) return@launch
            declineCall(callId, reason = reason, clientOverride = owningClient)
        }
    }

    fun cancelCallInBackground(callId: String, reason: String? = null) {
        val owningClient = NexoSupabase.client
        val owningSlotId = NexoSupabase.activeAccountSlotId()
        cleanupScope.launch {
            if (NexoSupabase.activeAccountSlotId() != owningSlotId) return@launch
            cancelCall(callId, reason = reason, clientOverride = owningClient)
        }
    }

    fun acknowledgeRingingInBackground(callId: String) {
        val owningClient = NexoSupabase.client
        val owningSlotId = NexoSupabase.activeAccountSlotId()
        cleanupScope.launch {
            if (NexoSupabase.activeAccountSlotId() != owningSlotId) return@launch
            acknowledgeRinging(callId, clientOverride = owningClient)
        }
    }

    private suspend fun invoke(
        action: String,
        callId: String? = null,
        conversationId: String? = null,
        callType: String? = null,
        reason: String? = null,
        clientOverride: io.github.jan.supabase.SupabaseClient? = null
    ): NexoCallResult {
        val diagnosticActionId = NexoDiagnostics.beginAction("CallRepository", "Supabase call-session $action")
        val operationStartedAt = android.os.SystemClock.elapsedRealtime()
        NexoDiagnostics.operationStarted(diagnosticActionId, "edge_function", "nexo-call-session/$action")
        NexoDiagnostics.expect(diagnosticActionId, "backend_response", 30000L)
        CallDiagnostics.record("backend_${action}_started", "Calling Supabase call-session function.")
        return try {
            val client = clientOverride ?: NexoSupabase.client
            val response = client.functions.invoke(
                function = "nexo-call-session",
                body = buildJsonObject {
                    put("action", action)
                    callId?.let { put("call_id", it) }
                    conversationId?.let { put("conversation_id", it) }
                    callType?.let { put("call_type", it) }
                    reason?.let { put("reason", it) }
                }
            )
            val payload = responseJson.decodeFromString<NexoCallActionResponse>(
                response.bodyAsText()
            )
            if (!payload.error.isNullOrBlank()) {
                NexoDiagnostics.received(diagnosticActionId, "backend_response", "success=false; error_code=${payload.errorCode.orEmpty()}; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
                NexoDiagnostics.actionResult(diagnosticActionId, "rejected", "error_code=${payload.errorCode.orEmpty()}; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
                CallDiagnostics.record("backend_${action}_rejected", "Server returned a call error: ${payload.error}")
                NexoCallResult(success = false, error = payload.error, errorCode = payload.errorCode)
            } else {
                val tokenPresent = !payload.authToken.isNullOrBlank()
                val accepted = isNexoCallActionAccepted(
                    action = action,
                    serverSuccess = payload.success,
                    tokenPresent = tokenPresent
                )
                val serverSuccessFlag = payload.success?.toString() ?: "omitted"
                val rejectionReason = when {
                    payload.success == false ->
                        "The calling service rejected this action."
                    action == "start" || action == "join" ->
                        "The calling service did not return a participant token."
                    else ->
                        "The calling service did not confirm this action."
                }
                NexoDiagnostics.received(
                    diagnosticActionId,
                    "backend_response",
                    "accepted=$accepted; server_success_flag=$serverSuccessFlag; token_present=$tokenPresent; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}"
                )
                NexoDiagnostics.actionResult(
                    diagnosticActionId,
                    if (accepted) "succeeded" else "rejected",
                    "duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}"
                )
                CallDiagnostics.record(
                    if (accepted) "backend_${action}_response" else "backend_${action}_rejected",
                    "accepted=$accepted; server_success_flag=$serverSuccessFlag; token_present=$tokenPresent; call_type=${payload.callType.orEmpty()}"
                )
                NexoCallResult(
                    success = accepted,
                    callId = payload.callId,
                    callType = payload.callType,
                    authToken = payload.authToken?.takeIf { accepted },
                    error = rejectionReason.takeUnless { accepted },
                    errorCode = payload.errorCode
                )
            }
        } catch (error: CancellationException) {
            NexoDiagnostics.received(diagnosticActionId, "backend_response", "cancelled=true")
            NexoDiagnostics.actionResult(diagnosticActionId, "cancelled", "reason=coroutine_cancelled")
            throw error
        } catch (error: Exception) {
            Log.e("NEXO_CALL", "Call API action failed: $action")
            NexoDiagnostics.received(diagnosticActionId, "backend_response", "exception=true; duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            NexoDiagnostics.actionResult(diagnosticActionId, "failed", "duration_ms=${android.os.SystemClock.elapsedRealtime() - operationStartedAt}")
            CallDiagnostics.record("backend_${action}_exception", "Supabase call-session request threw an exception.", error)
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

    suspend fun declineCall(
        callId: String,
        reason: String? = null,
        clientOverride: io.github.jan.supabase.SupabaseClient? = null
    ): NexoCallResult =
        invoke(action = "decline", callId = callId, reason = reason, clientOverride = clientOverride)

    suspend fun cancelCall(
        callId: String,
        reason: String? = null,
        clientOverride: io.github.jan.supabase.SupabaseClient? = null
    ): NexoCallResult =
        invoke(action = "cancel", callId = callId, reason = reason, clientOverride = clientOverride)

    suspend fun endCall(
        callId: String,
        reason: String? = null,
        clientOverride: io.github.jan.supabase.SupabaseClient? = null
    ): NexoCallResult =
        invoke(action = "end", callId = callId, reason = reason, clientOverride = clientOverride)

    suspend fun acknowledgeRinging(
        callId: String,
        clientOverride: io.github.jan.supabase.SupabaseClient? = null
    ): Boolean {
        val cleanId = callId.trim()
        if (cleanId.isBlank()) return false
        val client = clientOverride ?: NexoSupabase.client
        val rpcSucceeded = runCatching {
            client.postgrest.rpc(
                function = "nexo_call_ack_ringing",
                parameters = buildJsonObject {
                    put("p_call_id", cleanId)
                }
            )
            true
        }.getOrDefault(false)
        if (rpcSucceeded) return true
        return invoke(action = "ack_ringing", callId = cleanId, clientOverride = clientOverride).success
    }

    suspend fun loadCallSession(callId: String): NexoCallSessionRow? {
        val cleanId = callId.trim()
        if (cleanId.isBlank()) return null
        return runCatching {
            NexoSupabase.client.postgrest
                .from("call_sessions")
                .select {
                    filter {
                        eq("id", cleanId)
                    }
                    limit(1L)
                }
                .decodeList<NexoCallSessionRow>()
                .firstOrNull()
        }.getOrNull()
    }

    suspend fun loadCallHistory(
        limit: Int = 30,
        offset: Int = 0
    ): NexoCallHistoryPage {
        val userId = MessagingRepository.currentUserId()
            ?: return NexoCallHistoryPage(
                success = false,
                error = "Please sign in again."
            )
        return try {
            val pageLimit = limit.coerceIn(1, 100)
            val pageOffset = offset.coerceAtLeast(0)
            // RLS limits this first query to the current user's own participant rows.
            // The second query is also covered by call_sessions' participant-only policy.
            val participantRows = NexoSupabase.client.postgrest
                .from("call_participants")
                .select {
                    filter { eq("user_id", userId) }
                    order("invited_at", Order.DESCENDING)
                    range(
                        pageOffset.toLong(),
                        (pageOffset + pageLimit).toLong()
                    )
                }
                .decodeList<NexoCallParticipantRow>()

            val hasMore = participantRows.size > pageLimit
            val pageParticipants = participantRows.take(pageLimit)
            val callIds = pageParticipants.map { it.callId }.distinct()
            if (callIds.isEmpty()) {
                return NexoCallHistoryPage(
                    success = true,
                    items = emptyList(),
                    hasMore = false
                )
            }

            val sessionsById = NexoSupabase.client.postgrest
                .from("call_sessions")
                .select {
                    filter { isIn("id", callIds) }
                }
                .decodeList<NexoCallSessionRow>()
                .associateBy { it.id }
            if (sessionsById.size != callIds.size) {
                throw IllegalStateException("Some call history entries are unavailable.")
            }

            val items = pageParticipants.mapNotNull { participant ->
                sessionsById[participant.callId]?.let { call ->
                    NexoCallHistoryItem(call = call, participant = participant)
                }
            }
            NexoCallHistoryPage(
                success = true,
                items = items,
                hasMore = hasMore
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            NexoDiagnostics.record(
                "call_history_load_failed",
                "Unable to load participant-scoped call history.",
                exception
            )
            NexoCallHistoryPage(
                success = false,
                error = "Call history could not be loaded. Please try again."
            )
        }
    }

    suspend fun loadIncomingCall(conversationId: String): NexoCallSessionRow? {
        val diagnosticActionId = NexoDiagnostics.beginAction("CallRepository", "Load incoming call")
        val userId = MessagingRepository.currentUserId() ?: run {
            NexoDiagnostics.actionResult(diagnosticActionId, "skipped", "reason=not_authenticated")
            return null
        }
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
            if (callIds.isEmpty()) {
                NexoDiagnostics.actionResult(diagnosticActionId, "completed_no_invitation")
                return null
            }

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
                }.also { NexoDiagnostics.actionResult(diagnosticActionId, if (it == null) "completed_no_recent_call" else "completed_call_found") }
        } catch (error: CancellationException) {
            NexoDiagnostics.actionResult(diagnosticActionId, "cancelled", "reason=coroutine_cancelled")
            throw error
        } catch (error: Exception) {
            NexoDiagnostics.actionResult(diagnosticActionId, "failed", "query=call_invitations_or_sessions")
            NexoDiagnostics.record("incoming_call_query_failed", "Unable to load incoming call metadata.", error)
            null
        }
    }

    suspend fun loadIncomingCallInviteById(callId: String): NexoIncomingCallInvite? {
        val cleanCallId = callId.trim()
        val userId = MessagingRepository.currentUserId() ?: return null
        if (cleanCallId.isBlank()) return null
        return runCatching {
            val call = loadCallSession(cleanCallId) ?: return null
            if (call.endedAt != null || call.status !in listOf("ringing", "active")) return null
            if (call.initiatedBy.equals(userId, ignoreCase = true)) return null
            val recent = runCatching {
                java.time.Instant.parse(call.createdAt)
                    .isAfter(java.time.Instant.now().minusSeconds(90))
            }.getOrDefault(false)
            if (!recent) return null
            hydrateIncomingCallInvite(call)
        }.getOrNull()
    }

    suspend fun loadAnyIncomingCallForUser(): NexoIncomingCallInvite? {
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
                    limit(6L)
                }
                .decodeList<NexoCallParticipantRow>()

            val callIds = invitations.map { it.callId }.distinct()
            if (callIds.isEmpty()) return null

            val candidate = NexoSupabase.client.postgrest
                .from("call_sessions")
                .select {
                    filter {
                        isIn("id", callIds)
                        isIn("status", listOf("ringing", "active"))
                    }
                    order("created_at", Order.DESCENDING)
                    limit(3L)
                }
                .decodeList<NexoCallSessionRow>()
                .firstOrNull { call ->
                    !call.initiatedBy.equals(userId, ignoreCase = true) &&
                        call.endedAt.isNullOrBlank() &&
                        runCatching {
                            java.time.Instant.parse(call.createdAt)
                                .isAfter(java.time.Instant.now().minusSeconds(90))
                        }.getOrDefault(false)
                } ?: return null

            hydrateIncomingCallInvite(candidate)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun hydrateIncomingCallInvite(call: NexoCallSessionRow): NexoIncomingCallInvite {
        val convRow = runCatching {
            NexoSupabase.client.postgrest
                .from("conversations")
                .select {
                    filter { eq("id", call.conversationId) }
                    limit(1L)
                }
                .decodeList<NexoConversationRow>()
                .firstOrNull()
        }.getOrNull()
        val isGroup = convRow?.conversationType == "group"
        val profile = runCatching {
            if (call.initiatedBy.isNotBlank()) {
                ProfileRepository.loadOtherMemberProfile(call.initiatedBy)
            } else {
                null
            }
        }.getOrNull()
        val personName = listOfNotNull(profile?.firstName, profile?.lastName)
            .joinToString(" ")
            .trim()
            .ifBlank { profile?.username?.takeIf { it.isNotBlank() } ?: "NEXO User" }
        val displayTitle = if (isGroup && !convRow?.title.isNullOrBlank()) {
            "$personName · ${convRow?.title}"
        } else {
            personName
        }
        return NexoIncomingCallInvite(
            call = call,
            callerName = displayTitle,
            callerPhotoPath = profile?.profilePhotoUrl,
            isGroup = isGroup
        )
    }
}

data class NexoIncomingCallInvite(
    val call: NexoCallSessionRow,
    val callerName: String,
    val callerPhotoPath: String?,
    val isGroup: Boolean
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun launchNexoRealtimeKitMeeting(
    context: Context,
    authToken: String,
    callType: String,
    onCallEnded: () -> Unit,
    onCallError: (String) -> Unit = {}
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

    val connectivityManager = context.applicationContext
        .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val network = connectivityManager?.activeNetwork
    val capabilities = network?.let { connectivityManager.getNetworkCapabilities(it) }
    val transports = buildList {
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) add("wifi")
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) add("cellular")
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) add("ethernet")
        if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) add("vpn")
    }
    fun describeNetworkCapabilities(value: NetworkCapabilities?): String {
        if (value == null) return "transports=unknown; internet=false; validated=false"
        val activeTransports = buildList {
            if (value.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("wifi")
            if (value.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("cellular")
            if (value.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("ethernet")
            if (value.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("vpn")
            if (value.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("bluetooth")
        }
        return "transports=${activeTransports.joinToString().ifBlank { "unknown" }}; " +
            "internet=${value.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)}; " +
            "validated=${value.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)}; " +
            "not_metered=${value.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)}"
    }

    CallDiagnostics.record(
        "android_environment",
        "sdk=${Build.VERSION.SDK_INT}; model=${Build.MODEL.take(60)}; " +
            describeNetworkCapabilities(capabilities) +
            "; active_network_metered=${connectivityManager?.isActiveNetworkMetered}"
    )
    CallDiagnostics.record("meeting_ui_preparing", "Preparing RealtimeKit meeting UI; call_type=$callType.")

    val audioManager = context.applicationContext
        .getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    fun recordAndroidAudioRouteSnapshot(phase: String) {
        runCatching {
            if (audioManager == null) {
                CallDiagnostics.record(
                    "android_audio_route_unavailable",
                    "AudioManager unavailable at phase=$phase."
                )
                return@runCatching
            }
            val communicationDeviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.communicationDevice?.type ?: -1
            } else {
                -1
            }
            @Suppress("DEPRECATION")
            val speakerphoneOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                communicationDeviceType == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            } else {
                audioManager.isSpeakerphoneOn
            }
            CallDiagnostics.record(
                "android_audio_route",
                "phase=$phase; audio_mode=${audioManager.mode}; " +
                    "system_microphone_muted=${audioManager.isMicrophoneMute}; " +
                    "speakerphone_on=$speakerphoneOn; " +
                    "communication_device_type=$communicationDeviceType; " +
                    "voice_call_volume=${audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)}; " +
                    "music_volume=${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}/${audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}"
            )
        }.onFailure { error ->
            CallDiagnostics.record(
                "android_audio_route_unavailable",
                "Could not read Android audio route state at phase=$phase.",
                error
            )
        }
    }
    recordAndroidAudioRouteSnapshot("meeting_ui_preparing")

    // Observe transport changes for the duration of this call. Network names,
    // SSIDs, IP addresses and cellular identifiers are intentionally not read.
    val lastNetworkSignature = AtomicReference<String?>(null)
    fun recordNetworkSnapshot(event: String, value: NetworkCapabilities?) {
        val detail = describeNetworkCapabilities(value)
        val signature = "$event|$detail"
        val previous = lastNetworkSignature.getAndSet(signature)
        if (previous != signature) {
            CallDiagnostics.record("android_network_$event", detail)
        }
    }
    val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            recordNetworkSnapshot("available", connectivityManager?.getNetworkCapabilities(network))
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            recordNetworkSnapshot("capabilities_changed", networkCapabilities)
        }

        override fun onLost(network: Network) {
            CallDiagnostics.record("android_network_lost", "The active network was lost; the new default network will be observed separately.")
        }

        override fun onUnavailable() {
            CallDiagnostics.record("android_network_unavailable", "Android reported that no default network is available.")
        }
    }
    val networkCallbackRegistered = runCatching {
        connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            ?: throw IllegalStateException("ConnectivityManager is unavailable")
        CallDiagnostics.record("android_network_observer_registered")
    }.onFailure { error ->
        CallDiagnostics.record("android_network_observer_registration_failed", "Network changes will not be observed during this call.", error)
    }.isSuccess
    val networkCallbackActive = AtomicBoolean(networkCallbackRegistered)
    fun unregisterNetworkCallbackSafely() {
        if (!networkCallbackActive.compareAndSet(true, false)) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }.onFailure { error ->
            CallDiagnostics.record(
                "android_network_observer_unregister_failed",
                "Network callback cleanup failed.",
                error
            )
        }
    }

    val uiKit = try {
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
        RealtimeKitUIBuilder.build(uiKitInfo)
    } catch (error: Exception) {
        unregisterNetworkCallbackSafely()
        Log.e("NEXO_CALL", "RealtimeKit UI construction failed.")
        CallDiagnostics.record(
            "meeting_ui_build_failed",
            "RealtimeKit UI builder threw an exception.",
            error
        )
        throw error
    }
    // Enable the SDK's documented diagnostic output before initialization.
    // The diagnostics export collects only filtered, redacted app log lines.
    runCatching { uiKit.meeting.enableLogging(true) }
        .onSuccess {
            CallDiagnostics.record("sdk_logging_enabled", "RealtimeKit SDK diagnostic logging enabled.")
        }
        .onFailure { error ->
            CallDiagnostics.record("sdk_logging_enable_failed", "RealtimeKit SDK logging could not be enabled.", error)
        }

    fun recordLocalMediaSnapshot(meeting: RealtimeKitClient, phase: String) {
        runCatching {
            val localUser = meeting.localUser
            CallDiagnostics.record(
                "local_media_state",
                "phase=$phase; room_joined=${localUser.roomJoined}; " +
                    "audio_enabled=${localUser.audioEnabled}; " +
                    "video_enabled=${localUser.videoEnabled}; " +
                    "screen_share_enabled=${localUser.screenShareEnabled}; " +
                    "microphone_permission=${localUser.isMicrophonePermissionGranted}; " +
                    "camera_permission=${localUser.isCameraPermissionGranted}"
            )
        }.onFailure { error ->
            CallDiagnostics.record(
                "local_media_state_unavailable",
                "Could not read local RealtimeKit media state at phase=$phase.",
                error
            )
        }
    }

    // Socket signaling and WebRTC media use separate connection paths. Record
    // both states so diagnostics can distinguish a signaling outage from a
    // media-producing/consuming transport outage.
    fun recordConnectionSnapshot(meeting: RealtimeKitClient, phase: String) {
        runCatching {
            CallDiagnostics.record(
                "realtime_connection_snapshot",
                "phase=$phase; socket_state=${meeting.meta.socketConnectionState}; " +
                    "media_connection_state=${meeting.meta.mediaConnectionState}"
            )
        }.onFailure { error ->
            CallDiagnostics.record(
                "realtime_connection_snapshot_unavailable",
                "Could not read RealtimeKit connection metadata at phase=$phase.",
                error
            )
        }
    }

    // Observe local media state changes independently of the vendor UI controls.
    // This records whether a control tap actually changes the SDK's media state.
    uiKit.meeting.addSelfEventListener(
        object : RtkSelfEventListener {
            override fun onAudioUpdate(isEnabled: Boolean) {
                CallDiagnostics.record("local_audio_update", "enabled=$isEnabled")
                recordLocalMediaSnapshot(uiKit.meeting, "audio_update")
                recordAndroidAudioRouteSnapshot("local_audio_update")
            }

            override fun onVideoUpdate(isEnabled: Boolean) {
                CallDiagnostics.record("local_video_update", "enabled=$isEnabled")
                recordLocalMediaSnapshot(uiKit.meeting, "video_update")
            }

            override fun onScreenShareUpdate(isEnabled: Boolean) {
                CallDiagnostics.record("local_screen_share_update", "enabled=$isEnabled")
                recordLocalMediaSnapshot(uiKit.meeting, "screen_share_update")
            }

            override fun onScreenShareStartFailed(reason: String) {
                CallDiagnostics.record(
                    "local_screen_share_start_failed",
                    "reason_present=${reason.isNotBlank()}"
                )
                recordLocalMediaSnapshot(uiKit.meeting, "screen_share_start_failed")
            }
        }
    )
    // Observe the other endpoint separately from local media. This distinguishes
    // a local mute/control failure from a remote participant publishing no track.
    // Keep an opaque in-memory set to count remote participants without
    // exporting participant IDs or other identifying values into diagnostics.
    val joinedRemoteParticipantIds = ConcurrentHashMap.newKeySet<String>()
    fun recordRemoteParticipantMediaSnapshot(participant: RtkRemoteParticipant, phase: String) {
        runCatching {
            CallDiagnostics.record(
                "remote_media_state",
                "phase=$phase; remote_participant_count=${joinedRemoteParticipantIds.size}; " +
                    "preset_name=${participant.presetName}; " +
                    "audio_enabled=${participant.audioEnabled}; " +
                    "video_enabled=${participant.videoEnabled}"
            )
        }.onFailure { error ->
            CallDiagnostics.record(
                "remote_media_state_unavailable",
                "Could not read a remote participant media snapshot at phase=$phase.",
                error
            )
        }
    }
    uiKit.meeting.addParticipantsEventListener(
        object : RtkParticipantsEventListener {
            override fun onParticipantJoin(participant: RtkRemoteParticipant) {
                joinedRemoteParticipantIds.add(participant.id)
                CallDiagnostics.record(
                    "remote_participant_joined",
                    "remote_participant_count=${joinedRemoteParticipantIds.size}"
                )
                recordRemoteParticipantMediaSnapshot(participant, "participant_joined")
            }

            override fun onParticipantLeave(participant: RtkRemoteParticipant) {
                joinedRemoteParticipantIds.remove(participant.id)
                CallDiagnostics.record(
                    "remote_participant_left",
                    "remote_participant_count=${joinedRemoteParticipantIds.size}"
                )
            }

            override fun onAudioUpdate(participant: RtkRemoteParticipant, isEnabled: Boolean) {
                CallDiagnostics.record("remote_audio_update", "enabled=$isEnabled")
                recordRemoteParticipantMediaSnapshot(participant, "audio_update")
                recordAndroidAudioRouteSnapshot("remote_audio_update")
            }

            override fun onVideoUpdate(participant: RtkRemoteParticipant, isEnabled: Boolean) {
                CallDiagnostics.record("remote_video_update", "enabled=$isEnabled")
                recordRemoteParticipantMediaSnapshot(participant, "video_update")
            }

            override fun onScreenShareUpdate(participant: RtkRemoteParticipant, isEnabled: Boolean) {
                CallDiagnostics.record("remote_screen_share_update", "enabled=$isEnabled")
            }
        }
    )
    CallDiagnostics.record("remote_media_listener_registered")
    CallDiagnostics.record(
        "local_media_listener_registered",
        "Local media snapshots will be read after RealtimeKit initialization."
    )

    val initializationFinished = AtomicBoolean(false)
    val initializationHandler = Handler(Looper.getMainLooper())
    val initializationTimeoutRef = java.util.concurrent.atomic.AtomicReference<Runnable?>(null)
    val finishGate = NexoCallFinishGate {
        initializationFinished.set(true)
        initializationTimeoutRef.get()?.let(initializationHandler::removeCallbacks)
        unregisterNetworkCallbackSafely()
        CallDiagnostics.record("call_local_cleanup_completed")
        runCatching { onCallEnded() }.onFailure { error ->
            CallDiagnostics.record("call_end_callback_failed", "Call end callback failed.", error)
        }
    }
    val finishCall = { finishGate.finish() }
    val initializationTimeout = Runnable {
        if (!finishGate.isFinished && initializationFinished.compareAndSet(false, true)) {
            CallDiagnostics.record(
                "sdk_initialization_timeout",
                "RealtimeKit initialization exceeded 15 seconds; requesting server cleanup."
            )
            finishCall()
            activity.runOnUiThread {
onCallError("Call connection timed out. Check Wi-Fi restrictions or try mobile data.")
            }
        }
    }
    initializationTimeoutRef.set(initializationTimeout)

    uiKit.meeting.addMeetingRoomEventListener(
        object : RtkMeetingRoomEventListener {
            override fun onMeetingInitStarted() {
                if (finishGate.isFinished) {
                    CallDiagnostics.record("late_sdk_initialization_started_after_cleanup")
                    return
                }
                initializationFinished.set(false)
                initializationHandler.postDelayed(initializationTimeout, 15_000L)
                CallDiagnostics.record("sdk_initialization_started", "call_type=$callType; timeout_ms=15000")
            }

            override fun onMeetingInitCompleted(meeting: RealtimeKitClient) {
                if (finishGate.isFinished) {
                    CallDiagnostics.record("late_sdk_initialization_completed_after_cleanup")
                    return
                }
                initializationFinished.set(true)
                initializationHandler.removeCallbacks(initializationTimeout)
                CallDiagnostics.record("sdk_initialization_completed", "call_type=$callType")
                recordLocalMediaSnapshot(meeting, "initialization_completed")
                recordAndroidAudioRouteSnapshot("initialization_completed")
                recordConnectionSnapshot(meeting, "initialization_completed")
            }

            override fun onMeetingInitFailed(error: MeetingError) {
                Log.e("NEXO_CALL", "RealtimeKit SDK initialization failed.")
                initializationFinished.set(true)
                initializationHandler.removeCallbacks(initializationTimeout)
                CallDiagnostics.record(
                    "sdk_initialization_failed",
                    buildNexoCallSdkFailureDetail("initialization"),
                    IllegalStateException("RealtimeKit initialization failed.")
                )
                // A failed SDK handshake must release the already-created backend call.
                finishCall()
                activity.runOnUiThread {
onCallError("Could not connect to the calling service. Check your Wi-Fi or try mobile data.")
                }
            }

            override fun onMeetingRoomJoinStarted() {
                if (finishGate.isFinished) {
                    CallDiagnostics.record("late_meeting_join_started_after_cleanup")
                    return
                }
                CallDiagnostics.record("meeting_join_started", "call_type=$callType")
            }

            override fun onMeetingRoomJoinCompleted(meeting: RealtimeKitClient) {
                if (finishGate.isFinished) {
                    CallDiagnostics.record("late_meeting_join_completed_after_cleanup")
                    return
                }
                initializationFinished.set(true)
                initializationHandler.removeCallbacks(initializationTimeout)
                CallDiagnostics.record("meeting_join_completed", "call_type=$callType")
                recordLocalMediaSnapshot(meeting, "room_join_completed")
                recordAndroidAudioRouteSnapshot("room_join_completed")
                recordConnectionSnapshot(meeting, "room_join_completed")
            }

            override fun onMeetingRoomJoinFailed(error: MeetingError) {
                Log.e("NEXO_CALL", "RealtimeKit meeting join failed.")
                initializationFinished.set(true)
                initializationHandler.removeCallbacks(initializationTimeout)
                CallDiagnostics.record(
                    "meeting_join_failed",
                    buildNexoCallSdkFailureDetail("room_join"),
                    IllegalStateException("RealtimeKit room join failed.")
                )
                // The backend session already exists; a failed room join must
                // release it so the other participant is not left ringing.
                finishCall()
                activity.runOnUiThread {
onCallError("Could not join the call. Check your connection and try again.")
                }
            }

            override fun onSocketConnectionUpdate(newState: SocketConnectionState) {
                CallDiagnostics.record("socket_state", "state=${newState.socketState}; reconnected=${newState.reconnected}; reconnection_attempt=${newState.reconnectionAttempt}; reconnection_failed=${newState.isReconnectionFailure}")
                recordConnectionSnapshot(uiKit.meeting, "socket_update")
                if (newState.socketState == SocketState.CONNECTED) {
                    recordAndroidAudioRouteSnapshot("socket_connected")
                }
                if (newState.socketState == SocketState.RECONNECTING &&
                    newState.reconnectionAttempt == 0
                ) {
                    CallDiagnostics.record("socket_reconnecting", "RealtimeKit is attempting to reconnect.")
                }
                if (newState.isReconnectionFailure) {
                    CallDiagnostics.record("socket_reconnection_failed", "RealtimeKit reported a reconnection failure.")
                }
            }

            override fun onMeetingRoomLeaveCompleted() {
                CallDiagnostics.record("meeting_leave_completed")
                finishCall()
            }

            override fun onMeetingEnded() {
                CallDiagnostics.record("meeting_ended")
                finishCall()
            }
        }
    )
    try {
        CallDiagnostics.record("meeting_activity_launch_requested", "Calling RealtimeKit UI startMeeting().")
        uiKit.startMeeting()
    } catch (error: Exception) {
        Log.e("NEXO_CALL", "RealtimeKit failed to launch its meeting activity.")
        CallDiagnostics.record("meeting_activity_launch_failed", "RealtimeKit startMeeting() threw an exception.", error)
        finishCall()
        throw error
    }
}
