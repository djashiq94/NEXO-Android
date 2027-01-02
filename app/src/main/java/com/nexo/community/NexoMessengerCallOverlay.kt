package com.nexo.community

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cloudflare.realtimekit.RealtimeKitClient
import com.cloudflare.realtimekit.RealtimeKitMeetingBuilder
import com.cloudflare.realtimekit.RtkMeetingRoomEventListener
import com.cloudflare.realtimekit.errors.MeetingError
import com.cloudflare.realtimekit.media.AudioDeviceType
import com.cloudflare.realtimekit.media.VideoDevice
import com.cloudflare.realtimekit.media.VideoDeviceType
import com.cloudflare.realtimekit.models.RtkMeetingInfo
import com.cloudflare.realtimekit.participants.RtkParticipantsEventListener
import com.cloudflare.realtimekit.participants.RtkRemoteParticipant
import com.cloudflare.realtimekit.self.RtkSelfEventListener
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private fun Context.findCallHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

enum class NexoCallDirection {
    OUTGOING,
    INCOMING
}

data class NexoActiveCallSession(
    val launchId: Long = System.nanoTime(),
    val conversationId: String = "",
    val callId: String? = null,
    val authToken: String? = null,
    val callType: String,
    val peerUserId: String?,
    val peerName: String,
    val peerPhotoPath: String?,
    val isGroup: Boolean,
    val direction: NexoCallDirection = NexoCallDirection.OUTGOING,
    val initialPeerOnline: Boolean? = null
)

fun formatMessengerCallTimer(elapsedSeconds: Int): String {
    val safe = elapsedSeconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

/**
 * 100% Facebook Messenger-style Audio & Video Call Screen built directly over
 * Cloudflare RealtimeKit Core (`RealtimeKitClient`).
 *
 * Bypasses the Zoom/Teams pre-call lobby ("Join in as...") and meeting menus
 * (Polls/Plugins/Mute All), joining immediately with native Messenger controls:
 * full-bleed remote video, rounded PiP self preview, pulsing avatar audio screen,
 * camera toggle, mic mute, speaker/earpiece switch, camera flip, and red End Call.
 */
@Composable
fun NexoMessengerCallOverlay(
    session: NexoActiveCallSession,
    onCallEnded: () -> Unit,
    onCallError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findCallHostActivity() }
    val sessionJson = remember { Json { ignoreUnknownKeys = true } }

    var resolvedCallId by remember(session.launchId) { mutableStateOf(session.callId) }
    var resolvedAuthToken by remember(session.launchId) { mutableStateOf(session.authToken) }
    var sessionRow by remember(session.launchId) { mutableStateOf<NexoCallSessionRow?>(null) }
    var startupError by remember(session.launchId) { mutableStateOf<String?>(null) }
    var startupErrorCode by remember(session.launchId) { mutableStateOf<String?>(null) }
    var endedBeforeCallResolved by remember(session.launchId) { mutableStateOf(false) }

    var meetingClient by remember(session.launchId) { mutableStateOf<RealtimeKitClient?>(null) }
    var isLocalRoomJoined by remember(session.launchId) { mutableStateOf(false) }
    var hasLocalVideoReady by remember(session.launchId) { mutableStateOf(false) }
    var trackedFacing by remember(session.launchId) { mutableStateOf(NexoCameraFacing.FRONT) }
    var isSwitchingCamera by remember(session.launchId) { mutableStateOf(false) }
    var lastCameraSwitchMs by remember(session.launchId) { mutableLongStateOf(0L) }

    var elapsedSeconds by remember(session.launchId) { mutableIntStateOf(0) }
    var isMicEnabled by remember(session.launchId) { mutableStateOf(true) }
    var isVideoEnabled by remember(session.launchId) { mutableStateOf(session.callType == "video") }
    var isSpeakerOn by remember(session.launchId) { mutableStateOf(session.callType == "video") }
    var remoteParticipants by remember(session.launchId) { mutableStateOf<List<RtkRemoteParticipant>>(emptyList()) }
    var videoRefreshTick by remember(session.launchId) { mutableIntStateOf(0) }
    var isEnding by remember(session.launchId) { mutableStateOf(false) }

    val clientReleased = remember(session.launchId) { AtomicBoolean(false) }
    val callEndedSoundPlayed = remember(session.launchId) { AtomicBoolean(false) }

    fun releaseClientOnce(client: RealtimeKitClient?) {
        if (client != null && clientReleased.compareAndSet(false, true)) {
            runCatching { client.release({}, {}) }
        }
    }

    val finishGate = remember(session.launchId) {
        NexoCallFinishGate {
            CallDiagnostics.record("messenger_call_cleanup_completed", "call_id=${resolvedCallId.orEmpty()}")
            NexoCallRuntimeState.clearCall(callId = resolvedCallId, launchId = session.launchId)
            Handler(Looper.getMainLooper()).post {
                onCallEnded()
            }
        }
    }

    var peerOnlineState by remember(session.launchId) { mutableStateOf(session.initialPeerOnline) }

    LaunchedEffect(session.launchId, session.peerUserId, session.isGroup) {
        val peerId = session.peerUserId?.takeIf { it.isNotBlank() && !session.isGroup } ?: return@LaunchedEffect
        PresenceRepository.observeOnlineStatus(peerId).collect { online ->
            peerOnlineState = online
        }
    }

    val currentStage = NexoCallStageResolver.resolveCallStage(
        isLocalReady = isLocalRoomJoined,
        hasRemoteParticipant = remoteParticipants.isNotEmpty(),
        sessionStatus = sessionRow?.status,
        calleeRingingAt = sessionRow?.calleeRingingAt,
        endedReason = sessionRow?.endedReason,
        errorCode = startupErrorCode,
        errorText = startupError,
        peerOnline = peerOnlineState,
        directionIsOutgoing = session.direction == NexoCallDirection.OUTGOING
    )

    fun endAndDismiss(
        errorToReport: String? = null,
        playEndedChime: Boolean = true,
        notifyBackend: Boolean = true
    ) {
        if (isEnding) return
        isEnding = true
        NexoSoundEngine.stopCallLoops()
        if (playEndedChime && callEndedSoundPlayed.compareAndSet(false, true)) {
            NexoSoundEngine.playCallEndedChime(context)
        }
        val currentCallId = resolvedCallId
        if (notifyBackend) {
            if (currentCallId.isNullOrBlank()) {
                endedBeforeCallResolved = true
            } else if (
                sessionRow?.endedAt.isNullOrBlank() &&
                currentStage != NexoCallStage.IN_ANOTHER_CALL &&
                currentStage != NexoCallStage.ENDED
            ) {
                if (session.direction == NexoCallDirection.OUTGOING && remoteParticipants.isEmpty()) {
                    CallRepository.cancelCallInBackground(currentCallId)
                } else {
                    CallRepository.endCallInBackground(currentCallId)
                }
            }
        }
        NexoCallRuntimeState.clearCall(callId = currentCallId, launchId = session.launchId)
        val client = meetingClient
        if (client != null) {
            runCatching {
                client.leaveRoom(
                    onSuccess = {
                        releaseClientOnce(client)
                        finishGate.finish()
                    },
                    onFailure = {
                        releaseClientOnce(client)
                        finishGate.finish()
                    }
                )
            }.onFailure {
                releaseClientOnce(client)
                finishGate.finish()
            }
            Handler(Looper.getMainLooper()).postDelayed({
                releaseClientOnce(client)
                finishGate.finish()
            }, 1400L)
        } else {
            finishGate.finish()
        }
        if (!errorToReport.isNullOrBlank()) {
            Handler(Looper.getMainLooper()).post { onCallError(errorToReport) }
        }
    }

    fun toggleCameraSafely() {
        val client = meetingClient ?: return
        val nowMs = SystemClock.elapsedRealtime()
        if (!NexoCallCameraHelper.canToggleCamera(
                videoEnabled = isVideoEnabled,
                hasLocalVideoReady = hasLocalVideoReady,
                isSwitchingCamera = isSwitchingCamera,
                lastSwitchMs = lastCameraSwitchMs,
                nowMs = nowMs
            )
        ) {
            return
        }
        val local = client.localUser
        val devices = runCatching { local.getVideoDevices() }.getOrDefault(emptyList())
        val selected = runCatching { local.getSelectedVideoDevice() }.getOrNull()
        val chosen = NexoCallCameraHelper.selectSwitchableSdkVideoDevice(
            context = context,
            currentFacing = trackedFacing,
            sdkDevices = devices,
            selectedSdkDevice = selected
        ) ?: return

        val (targetDevice, nextFacing) = chosen
        isSwitchingCamera = true
        lastCameraSwitchMs = nowMs
        trackedFacing = nextFacing

        scope.launch {
            val switchedViaController = withContext(Dispatchers.IO) {
                runCatching {
                    val getter = local.javaClass.methods.firstOrNull {
                        it.name.startsWith("getSelfController") && it.parameterCount == 0
                    }
                    val controller = getter?.invoke(local)
                    val setDeviceMethod = controller?.javaClass?.methods?.firstOrNull { method ->
                        method.name == "setDevice" &&
                            method.parameterTypes.size == 1 &&
                            VideoDevice::class.java.isAssignableFrom(method.parameterTypes[0])
                    }
                    if (controller != null && setDeviceMethod != null) {
                        setDeviceMethod.invoke(controller, targetDevice)
                        true
                    } else {
                        false
                    }
                }.onFailure { err ->
                    CallDiagnostics.record("camera_switch_caught_error", "Camera HAL switch threw safely: ${err.message}")
                }.getOrDefault(false)
            }
            if (!switchedViaController) {
                runCatching { local.setVideoDevice(targetDevice) }
            }
            delay(850L)
            isSwitchingCamera = false
            videoRefreshTick += 1
        }
    }

    BackHandler(enabled = true) {
        // Keep active call safe from accidental back gesture; require End Call button.
    }

    // Track active call in global singleton so secondary calls auto-reply "in_another_call".
    DisposableEffect(session.launchId) {
        NexoCallRuntimeState.markCallSessionOpen(session.launchId, session.callId)
        onDispose {
            NexoSoundEngine.stopCallLoops()
            NexoCallRuntimeState.clearCall(callId = resolvedCallId, launchId = session.launchId)
        }
    }

    // Run backend call initiation / join asynchronously AFTER overlay is already on screen (0ms launch feel).
    LaunchedEffect(session.launchId) {
        if (!resolvedCallId.isNullOrBlank() && !resolvedAuthToken.isNullOrBlank()) {
            NexoCallRuntimeState.updateCallId(resolvedCallId!!)
            return@LaunchedEffect
        }
        val result = if (session.direction == NexoCallDirection.OUTGOING) {
            if (session.conversationId.isBlank()) {
                NexoCallResult(success = false, error = "Unable to identify this conversation for calling.")
            } else {
                CallRepository.startCall(session.conversationId, session.callType)
            }
        } else {
            val incomingId = resolvedCallId
            if (incomingId.isNullOrBlank()) {
                NexoCallResult(success = false, error = "Call invitation is no longer valid.")
            } else {
                CallRepository.joinCall(incomingId)
            }
        }

        if (endedBeforeCallResolved || isEnding) {
            if (!result.callId.isNullOrBlank()) {
                CallRepository.cancelCallInBackground(result.callId)
            }
            return@LaunchedEffect
        }

        if (result.success && !result.callId.isNullOrBlank() && !result.authToken.isNullOrBlank()) {
            resolvedCallId = result.callId
            resolvedAuthToken = result.authToken
            NexoCallRuntimeState.updateCallId(result.callId)
        } else if (result.errorCode == "in_another_call") {
            startupErrorCode = "in_another_call"
            startupError = result.error ?: "In another call"
        } else {
            startupErrorCode = result.errorCode
            startupError = result.error ?: "Could not connect the call."
        }
    }

    // Watch call_sessions for callee_ringing_at, in_another_call, declined, or ended status.
    LaunchedEffect(resolvedCallId) {
        val activeId = resolvedCallId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        sessionRow = CallRepository.loadCallSession(activeId) ?: sessionRow

        val channel = NexoSupabase.client.realtime.channel("nexo-call-session-$activeId-${session.launchId}")
        val updates = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "call_sessions"
            filter("id", FilterOperator.EQ, activeId)
        }
        val collector = updates
            .onEach { action ->
                val decoded = runCatching {
                    sessionJson.decodeFromJsonElement<NexoCallSessionRow>(action.record)
                }.getOrNull()
                if (decoded != null) {
                    sessionRow = decoded
                } else {
                    sessionRow = CallRepository.loadCallSession(activeId) ?: sessionRow
                }
            }
            .launchIn(this)

        runCatching { channel.subscribe() }
        try {
            while (!isEnding) {
                val latest = sessionRow
                val terminal = latest?.status in setOf("ended", "cancelled", "declined", "missed", "failed") ||
                    !latest?.endedReason.isNullOrBlank()
                if (terminal) break
                if (remoteParticipants.isNotEmpty() && !latest?.calleeRingingAt.isNullOrBlank()) {
                    delay(4000L)
                } else {
                    delay(2000L)
                    sessionRow = CallRepository.loadCallSession(activeId) ?: sessionRow
                }
            }
        } finally {
            collector.cancel()
            runCatching { NexoSupabase.client.realtime.removeChannel(channel) }
        }
    }

    // Call stage audio & auto-dismiss handler.
    LaunchedEffect(currentStage, startupError, isEnding) {
        if (isEnding) {
            NexoSoundEngine.stopCallLoops()
            return@LaunchedEffect
        }
        if (startupError != null && currentStage != NexoCallStage.IN_ANOTHER_CALL) {
            endAndDismiss(
                errorToReport = startupError,
                playEndedChime = true,
                notifyBackend = false
            )
            return@LaunchedEffect
        }
        when (currentStage) {
            NexoCallStage.CONNECTING,
            NexoCallStage.WAITING_OFFLINE -> {
                NexoSoundEngine.startOutgoingConnectingTone(context)
            }
            NexoCallStage.RINGING -> {
                NexoSoundEngine.startOutgoingRingbackTone(context)
            }
            NexoCallStage.IN_ANOTHER_CALL -> {
                NexoSoundEngine.playBusyTone(context)
                delay(3600L)
                endAndDismiss(playEndedChime = false, notifyBackend = false)
            }
            NexoCallStage.CONNECTED -> {
                NexoSoundEngine.playCallConnectedChime(context)
            }
            NexoCallStage.ENDED -> {
                NexoSoundEngine.playCallEndedChime(context)
                delay(900L)
                endAndDismiss(playEndedChime = false, notifyBackend = false)
            }
        }
    }

    LaunchedEffect(currentStage, remoteParticipants.size) {
        if (currentStage == NexoCallStage.CONNECTED && remoteParticipants.isNotEmpty()) {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1
            }
        }
    }

    LaunchedEffect(meetingClient, isVideoEnabled, isLocalRoomJoined) {
        if (meetingClient != null && isVideoEnabled && isLocalRoomJoined) {
            delay(500L)
            hasLocalVideoReady = true
        } else {
            hasLocalVideoReady = false
        }
    }

    DisposableEffect(resolvedAuthToken) {
        val token = resolvedAuthToken
        val hostActivity: Activity? = activity
        if (hostActivity == null || hostActivity.isFinishing || hostActivity.isDestroyed) {
            endAndDismiss("Unable to open the calling screen.")
            return@DisposableEffect onDispose {}
        }
        if (token.isNullOrBlank()) {
            return@DisposableEffect onDispose {}
        }

        val initDone = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        val timeoutRunnable = Runnable {
            if (!finishGate.isFinished && initDone.compareAndSet(false, true)) {
                CallDiagnostics.record("sdk_initialization_timeout", "Messenger call init exceeded 18s.")
                endAndDismiss("Call connection timed out. Check Wi-Fi or try mobile data.")
            }
        }

        val client = try {
            RealtimeKitMeetingBuilder.build(hostActivity)
        } catch (error: Exception) {
            CallDiagnostics.record("meeting_ui_build_failed", "Core RealtimeKit build failed.", error)
            endAndDismiss("Could not start the calling engine. Please try again.")
            return@DisposableEffect onDispose {}
        }
        meetingClient = client
        runCatching { client.enableLogging(true) }

        fun syncParticipants() {
            val active = runCatching { client.participants.joined.toList() }.getOrDefault(emptyList())
            mainHandler.post {
                remoteParticipants = active
                videoRefreshTick += 1
            }
        }

        fun applySpeakerRoute(useSpeaker: Boolean) {
            runCatching {
                val devices = client.localUser.getAudioDevices()
                val preferred = if (useSpeaker) {
                    devices.firstOrNull { it.type == AudioDeviceType.SPEAKER }
                } else {
                    devices.firstOrNull { it.type == AudioDeviceType.EAR_PIECE }
                        ?: devices.firstOrNull { it.type == AudioDeviceType.WIRED }
                        ?: devices.firstOrNull { it.type == AudioDeviceType.BLUETOOTH }
                }
                if (preferred != null) {
                    client.localUser.setAudioDevice(preferred)
                } else {
                    val am = context.applicationContext.getSystemService(AudioManager::class.java)
                    @Suppress("DEPRECATION")
                    if (am != null) am.isSpeakerphoneOn = useSpeaker
                }
            }
        }

        val selfListener = object : RtkSelfEventListener {
            override fun onAudioUpdate(isEnabled: Boolean) {
                mainHandler.post { isMicEnabled = isEnabled }
            }

            override fun onVideoUpdate(isEnabled: Boolean) {
                mainHandler.post {
                    isVideoEnabled = isEnabled
                    if (!isEnabled) {
                        hasLocalVideoReady = false
                    }
                    videoRefreshTick += 1
                }
            }

            override fun onVideoDeviceChanged(videoDevice: VideoDevice) {
                mainHandler.post {
                    isSwitchingCamera = false
                    when (videoDevice.type) {
                        VideoDeviceType.FRONT -> trackedFacing = NexoCameraFacing.FRONT
                        VideoDeviceType.REAR -> trackedFacing = NexoCameraFacing.BACK
                        else -> Unit
                    }
                    videoRefreshTick += 1
                }
            }
        }

        val participantsListener = object : RtkParticipantsEventListener {
            override fun onParticipantJoin(participant: RtkRemoteParticipant) {
                CallDiagnostics.record("remote_participant_joined", "messenger_call=true")
                syncParticipants()
            }

            override fun onParticipantLeave(participant: RtkRemoteParticipant) {
                CallDiagnostics.record("remote_participant_left", "messenger_call=true")
                syncParticipants()
            }

            override fun onVideoUpdate(participant: RtkRemoteParticipant, isEnabled: Boolean) {
                syncParticipants()
            }

            override fun onAudioUpdate(participant: RtkRemoteParticipant, isEnabled: Boolean) {
                syncParticipants()
            }
        }

        val roomListener = object : RtkMeetingRoomEventListener {
            override fun onMeetingInitStarted() {
                mainHandler.postDelayed(timeoutRunnable, 18_000L)
            }

            override fun onMeetingInitCompleted(meeting: RealtimeKitClient) {
                if (finishGate.isFinished) return
                initDone.set(true)
                mainHandler.removeCallbacks(timeoutRunnable)
                CallDiagnostics.record("sdk_initialization_completed", "messenger_call=true; call_type=${session.callType}")
                meeting.joinRoom(
                    onSuccess = {
                        mainHandler.post {
                            isLocalRoomJoined = true
                            isMicEnabled = runCatching { meeting.localUser.audioEnabled }.getOrDefault(true)
                            isVideoEnabled = runCatching { meeting.localUser.videoEnabled }.getOrDefault(session.callType == "video")
                            applySpeakerRoute(isSpeakerOn)
                            syncParticipants()
                        }
                    },
                    onFailure = { _: MeetingError ->
                        endAndDismiss("Could not join the call. Please try again.")
                    }
                )
            }

            override fun onMeetingInitFailed(error: MeetingError) {
                initDone.set(true)
                mainHandler.removeCallbacks(timeoutRunnable)
                endAndDismiss("Could not connect to the calling service. Check your connection.")
            }

            override fun onMeetingRoomJoinCompleted(meeting: RealtimeKitClient) {
                mainHandler.post {
                    isLocalRoomJoined = true
                    applySpeakerRoute(isSpeakerOn)
                    syncParticipants()
                }
            }

            override fun onMeetingRoomLeaveCompleted() {
                finishGate.finish()
            }

            override fun onMeetingEnded() {
                finishGate.finish()
            }
        }

        client.addSelfEventListener(selfListener)
        client.addParticipantsEventListener(participantsListener)
        client.addMeetingRoomEventListener(roomListener)

        val meetingInfo = RtkMeetingInfo(
            authToken = token,
            baseDomain = "realtime.cloudflare.com",
            enableAudio = true,
            enableVideo = session.callType == "video"
        )
        mainHandler.postDelayed(timeoutRunnable, 18_000L)
        client.init(
            meetingInfo = meetingInfo,
            onSuccess = {},
            onFailure = { _: MeetingError ->
                initDone.set(true)
                mainHandler.removeCallbacks(timeoutRunnable)
                endAndDismiss("Could not connect to the calling service. Please try again.")
            }
        )

        onDispose {
            mainHandler.removeCallbacks(timeoutRunnable)
            runCatching { client.removeSelfEventListener(selfListener) }
            runCatching { client.removeParticipantsEventListener(participantsListener) }
            runCatching { client.removeMeetingRoomEventListener(roomListener) }
            if (!finishGate.isFinished) {
                runCatching { client.leaveRoom({}, {}) }
                releaseClientOnce(client)
                finishGate.finish()
            }
        }
    }

    val primaryRemote = remoteParticipants.firstOrNull()
    val remoteVideoParticipant = primaryRemote?.takeIf {
        runCatching { it.videoEnabled }.getOrDefault(false)
    }
    val remoteHasVideo = remoteVideoParticipant != null
    val pulseTransition = rememberInfiniteTransition(label = "messenger_call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val liveSubtitle = when {
        isEnding -> "Ending call…"
        currentStage == NexoCallStage.IN_ANOTHER_CALL -> "In another call"
        currentStage == NexoCallStage.CONNECTED -> formatMessengerCallTimer(elapsedSeconds)
        currentStage == NexoCallStage.RINGING -> "Ringing…"
        currentStage == NexoCallStage.ENDED -> when (sessionRow?.endedReason ?: sessionRow?.status) {
            "declined" -> "Call declined"
            "no_answer", "missed" -> "No answer"
            else -> "Call ended"
        }
        else -> "Connecting…"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F1E), Color(0xFF1A1446), Color(0xFF0D111C))
                )
            )
    ) {
        // 1) Full-bleed remote video when remote camera is active
        if (remoteVideoParticipant != null) {
            val activeRemote = remoteVideoParticipant
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    val _tick = videoRefreshTick
                    val view = runCatching { activeRemote.getVideoView() }.getOrNull()
                    if (view != null) {
                        if (view.parent !== container) {
                            (view.parent as? ViewGroup)?.removeView(view)
                            container.removeAllViews()
                            container.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                        runCatching { view.renderVideo() }
                    }
                }
            )
        } else {
            // 2) Authentic Facebook Messenger Audio / Connecting / Ringing / Busy Centerpiece
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (currentStage != NexoCallStage.CONNECTED && currentStage != NexoCallStage.ENDED) {
                        val ringColor = if (currentStage == NexoCallStage.IN_ANOTHER_CALL) {
                            Color(0xFFF59E0B)
                        } else {
                            Color(0xFF0084FF)
                        }
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(ringColor.copy(alpha = 0.22f))
                        )
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF7C3AED).copy(alpha = 0.24f))
                        )
                    }
                    NexoMessengerMemberAvatar(
                        userId = session.peerUserId,
                        displayName = session.peerName,
                        rawPhotoPath = session.peerPhotoPath,
                        size = 118.dp,
                        isGroup = session.isGroup,
                        modifier = Modifier.border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    )
                }

                Text(
                    text = session.peerName,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = liveSubtitle,
                    color = if (currentStage == NexoCallStage.IN_ANOTHER_CALL) {
                        Color(0xFFFBBF24)
                    } else {
                        Color.White.copy(alpha = 0.86f)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (currentStage == NexoCallStage.IN_ANOTHER_CALL || currentStage == NexoCallStage.RINGING) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Medium
                    }
                )

                if (currentStage == NexoCallStage.IN_ANOTHER_CALL) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.18f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneInTalk,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${session.peerName} is on another call",
                                color = Color(0xFFFDE68A),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (currentStage == NexoCallStage.WAITING_OFFLINE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "${session.peerName} appears offline · Connecting…",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // 3) Top Messenger Call Header Bar (Encrypted badge + peer name/timer in video mode + Flip camera)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.38f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFF60A5FA),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (remoteHasVideo) "${session.peerName} · $liveSubtitle" else "NEXO Messenger Call",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (isVideoEnabled && meetingClient != null) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = if (isSwitchingCamera) 0.65f else 0.42f)
                ) {
                    IconButton(
                        enabled = !isSwitchingCamera && hasLocalVideoReady,
                        onClick = { toggleCameraSafely() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White.copy(alpha = if (hasLocalVideoReady) 1f else 0.55f)
                        )
                    }
                }
            }
        }

        // 4) Messenger Floating Self-View PiP Card (top-right when local camera is on)
        if (isVideoEnabled && meetingClient != null) {
            val client = meetingClient!!
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 68.dp, end = 16.dp)
                    .size(width = 104.dp, height = 152.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .background(Color(0xFF111827))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        val _tick = videoRefreshTick
                        val preview = runCatching { client.localUser.getSelfPreview() }.getOrNull()
                        if (preview != null) {
                            if (preview.parent !== container) {
                                (preview.parent as? ViewGroup)?.removeView(preview)
                                container.removeAllViews()
                                runCatching { preview.setZOrderMediaOverlay(true) }
                                container.addView(
                                    preview,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                            runCatching { preview.renderVideo() }
                        }
                    }
                )
            }
        }

        // 5) Iconic Facebook Messenger Floating Dark Control Pill at Bottom
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            shape = RoundedCornerShape(36.dp),
            color = Color(0xFF1C1E21).copy(alpha = 0.86f),
            tonalElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessengerCallControlButton(
                    icon = if (isVideoEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                    contentDescription = if (isVideoEnabled) "Turn camera off" else "Turn camera on",
                    active = isVideoEnabled,
                    onClick = {
                        val client = meetingClient ?: return@MessengerCallControlButton
                        if (isVideoEnabled) {
                            hasLocalVideoReady = false
                            runCatching { client.localUser.disableVideo {} }
                            isVideoEnabled = false
                        } else {
                            runCatching { client.localUser.enableVideo {} }
                            isVideoEnabled = true
                            videoRefreshTick += 1
                        }
                    }
                )

                MessengerCallControlButton(
                    icon = if (isMicEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = if (isMicEnabled) "Mute microphone" else "Unmute microphone",
                    active = !isMicEnabled,
                    onClick = {
                        val client = meetingClient ?: return@MessengerCallControlButton
                        if (isMicEnabled) {
                            runCatching { client.localUser.disableAudio {} }
                            isMicEnabled = false
                        } else {
                            runCatching { client.localUser.enableAudio {} }
                            isMicEnabled = true
                        }
                    }
                )

                MessengerCallControlButton(
                    icon = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.Hearing,
                    contentDescription = if (isSpeakerOn) "Switch to earpiece" else "Turn speaker on",
                    active = isSpeakerOn,
                    onClick = {
                        val next = !isSpeakerOn
                        isSpeakerOn = next
                        val client = meetingClient
                        runCatching {
                            val devices = client?.localUser?.getAudioDevices().orEmpty()
                            val preferred = if (next) {
                                devices.firstOrNull { it.type == AudioDeviceType.SPEAKER }
                            } else {
                                devices.firstOrNull { it.type == AudioDeviceType.EAR_PIECE }
                                    ?: devices.firstOrNull { it.type == AudioDeviceType.WIRED }
                                    ?: devices.firstOrNull { it.type == AudioDeviceType.BLUETOOTH }
                            }
                            if (preferred != null && client != null) {
                                client.localUser.setAudioDevice(preferred)
                            } else {
                                val am = context.applicationContext.getSystemService(AudioManager::class.java)
                                @Suppress("DEPRECATION")
                                if (am != null) am.isSpeakerphoneOn = next
                            }
                        }
                    }
                )

                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isEnding) { endAndDismiss() },
                    shape = CircleShape,
                    color = Color(0xFFEF4444)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessengerCallControlButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) Color.White else Color.White.copy(alpha = 0.18f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color(0xFF111827) else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun NexoMessengerIncomingCallOverlay(
    callerUserId: String?,
    callerName: String,
    callerPhotoPath: String?,
    callType: String,
    isGroup: Boolean,
    busy: Boolean = false,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "incoming_call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incoming_pulse"
    )

    BackHandler(enabled = !busy) {
        onDecline()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F1E), Color(0xFF1B1449), Color(0xFF0B1020))
                )
            )
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.12f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (callType == "video") "NEXO Video Call" else "NEXO Audio Call",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(164.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(Color(0xFF0084FF).copy(alpha = 0.24f))
                )
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E).copy(alpha = 0.20f))
                )
                NexoMessengerMemberAvatar(
                    userId = callerUserId,
                    displayName = callerName,
                    rawPhotoPath = callerPhotoPath,
                    size = 122.dp,
                    isGroup = isGroup,
                    modifier = Modifier.border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                )
            }

            Text(
                text = callerName,
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = if (callType == "video") "is video calling you…" else "is calling you…",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 44.dp, vertical = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !busy, onClick = onDecline),
                    shape = CircleShape,
                    color = Color(0xFFEF4444)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Decline call",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = "Decline",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !busy, onClick = onAccept),
                    shape = CircleShape,
                    color = Color(0xFF22C55E)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (callType == "video") Icons.Default.Videocam else Icons.Default.PhoneInTalk,
                            contentDescription = "Accept call",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    text = "Accept",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun NexoGlobalIncomingCallHost(
    signedIn: Boolean,
    appInForeground: Boolean
) {
    if (!signedIn) return
    val context = LocalContext.current
    var incomingInvite by remember { mutableStateOf<NexoIncomingCallInvite?>(null) }
    var activeCallSession by remember { mutableStateOf<NexoActiveCallSession?>(null) }
    var callErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingPermissionInvite by remember { mutableStateOf<NexoIncomingCallInvite?>(null) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val invite = pendingPermissionInvite
        pendingPermissionInvite = null
        if (invite == null) return@rememberLauncherForActivityResult

        val micGranted = context.checkSelfPermission(
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val camGranted = invite.call.callType != "video" ||
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

        if (!micGranted || !camGranted) {
            NexoSoundEngine.stopCallLoops()
            CallRepository.declineCallInBackground(invite.call.id)
            callErrorMessage = if (invite.call.callType == "video") {
                "Camera and microphone access are needed to answer this video call."
            } else {
                "Microphone access is needed to answer this audio call."
            }
            return@rememberLauncherForActivityResult
        }

        NexoSoundEngine.stopCallLoops()
        activeCallSession = NexoActiveCallSession(
            conversationId = invite.call.conversationId,
            callId = invite.call.id,
            authToken = null,
            callType = invite.call.callType,
            peerUserId = if (invite.isGroup) null else invite.call.initiatedBy,
            peerName = invite.callerName,
            peerPhotoPath = if (invite.isGroup) null else invite.callerPhotoPath,
            isGroup = invite.isGroup,
            direction = NexoCallDirection.INCOMING
        )
    }

    fun launchIncomingAccept(invite: NexoIncomingCallInvite) {
        val required = if (invite.call.callType == "video") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = required.filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            NexoSoundEngine.stopCallLoops()
            incomingInvite = null
            activeCallSession = NexoActiveCallSession(
                conversationId = invite.call.conversationId,
                callId = invite.call.id,
                authToken = null,
                callType = invite.call.callType,
                peerUserId = if (invite.isGroup) null else invite.call.initiatedBy,
                peerName = invite.callerName,
                peerPhotoPath = if (invite.isGroup) null else invite.callerPhotoPath,
                isGroup = invite.isGroup,
                direction = NexoCallDirection.INCOMING
            )
        } else {
            incomingInvite = null
            pendingPermissionInvite = invite
            callPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(signedIn, appInForeground, NexoSupabase.activeAccountSlotId()) {
        if (!signedIn || !appInForeground) return@LaunchedEffect
        val userId = MessagingRepository.currentUserId() ?: return@LaunchedEffect

        suspend fun checkForIncomingInvite() {
            if (activeCallSession != null) return
            val invite = CallRepository.loadAnyIncomingCallForUser() ?: run {
                if (incomingInvite != null) {
                    val refreshed = CallRepository.loadCallSession(incomingInvite!!.call.id)
                    if (refreshed == null || !refreshed.endedAt.isNullOrBlank() || refreshed.status !in listOf("ringing", "active")) {
                        incomingInvite = null
                    }
                }
                return
            }
            if (NexoCallRuntimeState.isBusyInCall() && NexoCallRuntimeState.activeCallId() != invite.call.id) {
                CallRepository.declineCallInBackground(invite.call.id, reason = "in_another_call")
                return
            }
            // When user is inside that exact conversation thread, ChatScreen renders & handles incomingCall.
            if (NexoCallRuntimeState.activeChatConversationId() == invite.call.conversationId) {
                if (incomingInvite?.call?.id == invite.call.id) {
                    incomingInvite = null
                }
                return
            }
            if (incomingInvite?.call?.id != invite.call.id) {
                CallRepository.acknowledgeRingingInBackground(invite.call.id)
                incomingInvite = invite
            }
        }

        val client = NexoSupabase.client
        val channel = client.realtime.channel("nexo-global-calls-$userId-${NexoSupabase.activeAccountSlotId()}")
        val callInvites = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "call_participants"
            filter("user_id", FilterOperator.EQ, userId)
        }
        val job = callInvites
            .onEach { checkForIncomingInvite() }
            .launchIn(this)
        runCatching { channel.subscribe(blockUntilSubscribed = true) }
        try {
            checkForIncomingInvite()
            while (true) {
                delay(if (incomingInvite != null) 2000L else 4000L)
                checkForIncomingInvite()
            }
        } finally {
            job.cancel()
            runCatching { client.realtime.removeChannel(channel) }
        }
    }

    LaunchedEffect(incomingInvite?.call?.id, activeCallSession != null) {
        val current = incomingInvite
        if (current != null && activeCallSession == null &&
            NexoCallRuntimeState.activeChatConversationId() != current.call.conversationId
        ) {
            NexoSoundEngine.startIncomingCallRingtone(context)
        } else if (activeCallSession == null && NexoCallRuntimeState.activeChatConversationId() == null) {
            NexoSoundEngine.stopCallLoops()
        }
    }

    val pendingInvite = incomingInvite
    if (pendingInvite != null &&
        activeCallSession == null &&
        NexoCallRuntimeState.activeChatConversationId() != pendingInvite.call.conversationId
    ) {
        NexoMessengerIncomingCallOverlay(
            callerUserId = if (pendingInvite.isGroup) null else pendingInvite.call.initiatedBy,
            callerName = pendingInvite.callerName,
            callerPhotoPath = if (pendingInvite.isGroup) null else pendingInvite.callerPhotoPath,
            callType = pendingInvite.call.callType,
            isGroup = pendingInvite.isGroup,
            onAccept = { launchIncomingAccept(pendingInvite) },
            onDecline = {
                NexoSoundEngine.stopCallLoops()
                incomingInvite = null
                CallRepository.declineCallInBackground(pendingInvite.call.id)
            }
        )
    }

    activeCallSession?.let { callSession ->
        NexoMessengerCallOverlay(
            session = callSession,
            onCallEnded = { activeCallSession = null },
            onCallError = { callErrorMessage = it }
        )
    }

    callErrorMessage?.let { msg ->
        NexoAlertDialog(
            onDismissRequest = { callErrorMessage = null },
            title = { Text("Call status") },
            text = { Text(msg) },
            confirmButton = {
                NexoTextButton(onClick = { callErrorMessage = null }) {
                    Text("OK")
                }
            }
        )
    }
}


