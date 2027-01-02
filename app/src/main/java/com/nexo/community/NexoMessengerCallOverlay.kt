package com.nexo.community

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.cloudflare.realtimekit.models.RtkMeetingInfo
import com.cloudflare.realtimekit.participants.RtkParticipantsEventListener
import com.cloudflare.realtimekit.participants.RtkRemoteParticipant
import com.cloudflare.realtimekit.self.RtkSelfEventListener
import kotlinx.coroutines.delay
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

data class NexoActiveCallSession(
    val callId: String,
    val authToken: String,
    val callType: String,
    val peerUserId: String?,
    val peerName: String,
    val peerPhotoPath: String?,
    val isGroup: Boolean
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
    val activity = remember(context) { context.findCallHostActivity() }

    var meetingClient by remember(session.callId) { mutableStateOf<RealtimeKitClient?>(null) }
    var callStatusText by remember(session.callId) {
        mutableStateOf(if (session.callType == "video") "Starting video call…" else "Calling…")
    }
    var isConnected by remember(session.callId) { mutableStateOf(false) }
    var elapsedSeconds by remember(session.callId) { mutableIntStateOf(0) }
    var isMicEnabled by remember(session.callId) { mutableStateOf(true) }
    var isVideoEnabled by remember(session.callId) { mutableStateOf(session.callType == "video") }
    var isSpeakerOn by remember(session.callId) { mutableStateOf(session.callType == "video") }
    var remoteParticipants by remember(session.callId) { mutableStateOf<List<RtkRemoteParticipant>>(emptyList()) }
    var videoRefreshTick by remember(session.callId) { mutableIntStateOf(0) }
    var isEnding by remember(session.callId) { mutableStateOf(false) }

    val clientReleased = remember(session.callId) { AtomicBoolean(false) }

    fun releaseClientOnce(client: RealtimeKitClient?) {
        if (client != null && clientReleased.compareAndSet(false, true)) {
            runCatching { client.release({}, {}) }
        }
    }

    val finishGate = remember(session.callId) {
        NexoCallFinishGate {
            CallDiagnostics.record("messenger_call_cleanup_completed", "call_id=${session.callId}")
            Handler(Looper.getMainLooper()).post {
                onCallEnded()
            }
        }
    }

    fun endAndDismiss(errorToReport: String? = null) {
        if (isEnding) return
        isEnding = true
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
            // Safety fallback in case leaveRoom callback stalls
            Handler(Looper.getMainLooper()).postDelayed({
                releaseClientOnce(client)
                finishGate.finish()
            }, 1500L)
        } else {
            finishGate.finish()
        }
        if (!errorToReport.isNullOrBlank()) {
            Handler(Looper.getMainLooper()).post { onCallError(errorToReport) }
        }
    }

    BackHandler(enabled = true) {
        // Keep active call safe from accidental back gesture; require End Call button.
    }

    LaunchedEffect(isConnected, remoteParticipants.size) {
        if (isConnected && remoteParticipants.isNotEmpty()) {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1
            }
        }
    }

    DisposableEffect(session.callId, session.authToken) {
        val hostActivity: Activity? = activity
        if (hostActivity == null || hostActivity.isFinishing || hostActivity.isDestroyed) {
            endAndDismiss("Unable to open the calling screen.")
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
                if (active.isNotEmpty()) {
                    callStatusText = formatMessengerCallTimer(elapsedSeconds)
                } else if (isConnected) {
                    callStatusText = "Ringing…"
                }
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
                            isConnected = true
                            callStatusText = "Ringing…"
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
                    isConnected = true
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
            authToken = session.authToken,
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
    val remoteHasVideo = primaryRemote != null && runCatching { primaryRemote.videoEnabled }.getOrDefault(false)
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
        remoteParticipants.isNotEmpty() -> formatMessengerCallTimer(elapsedSeconds)
        isConnected -> "Ringing…"
        else -> callStatusText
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
        if (remoteHasVideo && primaryRemote != null) {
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
                    val view = runCatching { primaryRemote.getVideoView() }.getOrNull()
                    if (view != null) {
                        (view.parent as? ViewGroup)?.removeView(view)
                        container.removeAllViews()
                        container.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        runCatching { view.renderVideo() }
                    }
                }
            )
        } else {
            // 2) Authentic Facebook Messenger Audio / Ringing Call Centerpiece
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (remoteParticipants.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(152.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(Color(0xFF0084FF).copy(alpha = 0.22f))
                        )
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF7C3AED).copy(alpha = 0.26f))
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
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.titleMedium
                )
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
            if (isVideoEnabled) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.42f)
                ) {
                    IconButton(
                        onClick = { runCatching { meetingClient?.localUser?.switchCamera() } }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White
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
                            runCatching { preview.setZOrderMediaOverlay(true) }
                            (preview.parent as? ViewGroup)?.removeView(preview)
                            container.removeAllViews()
                            container.addView(
                                preview,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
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
