package com.nexo.community

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.cloudflare.realtimekit.media.VideoDevice
import com.cloudflare.realtimekit.media.VideoDeviceType

enum class NexoCameraFacing {
    FRONT,
    BACK
}

data class NexoCameraDeviceCandidate(
    val identifier: String,
    val label: String,
    val reportedFacing: NexoCameraFacing?,
    val isBackwardCompatible: Boolean = true
)

object NexoCallCameraHelper {

    fun inferFacingFromLabel(identifier: String, label: String): NexoCameraFacing? {
        val text = "$label $identifier".lowercase()
        return when {
            "front" in text || "selfie" in text || "facing_front" in text || "user" in text ->
                NexoCameraFacing.FRONT
            "back" in text || "rear" in text || "world" in text || "facing_back" in text || "environment" in text ->
                NexoCameraFacing.BACK
            else -> null
        }
    }

    fun oppositeFacing(current: NexoCameraFacing): NexoCameraFacing =
        if (current == NexoCameraFacing.FRONT) NexoCameraFacing.BACK else NexoCameraFacing.FRONT

    fun resolveNextCameraTarget(
        currentFacing: NexoCameraFacing,
        reportedDeviceId: String?,
        candidates: List<NexoCameraDeviceCandidate>
    ): NexoCameraDeviceCandidate? {
        val compatible = candidates.filter { it.isBackwardCompatible }
        val pool = if (compatible.isNotEmpty()) compatible else candidates
        if (pool.isEmpty()) return null

        val desiredFacing = oppositeFacing(currentFacing)

        // 1. Exact opposite-facing match that isn't the currently reported ID
        val exactMatch = pool.firstOrNull { candidate ->
            val facing = candidate.reportedFacing ?: inferFacingFromLabel(candidate.identifier, candidate.label)
            facing == desiredFacing && candidate.identifier != reportedDeviceId
        }
        if (exactMatch != null) return exactMatch

        // 2. Any opposite-facing match even if reportedDeviceId was null/misaligned
        val facingMatch = pool.firstOrNull { candidate ->
            val facing = candidate.reportedFacing ?: inferFacingFromLabel(candidate.identifier, candidate.label)
            facing == desiredFacing
        }
        if (facingMatch != null) return facingMatch

        // 3. Fallback: first distinct backward-compatible device
        return pool.firstOrNull { it.identifier != reportedDeviceId }
    }

    fun canToggleCamera(
        videoEnabled: Boolean,
        hasLocalVideoReady: Boolean,
        isSwitchingCamera: Boolean,
        lastSwitchMs: Long,
        nowMs: Long,
        minIntervalMs: Long = 1350L
    ): Boolean {
        if (!videoEnabled || !hasLocalVideoReady || isSwitchingCamera) return false
        return (nowMs - lastSwitchMs) >= minIntervalMs
    }

    fun selectSwitchableSdkVideoDevice(
        context: Context,
        currentFacing: NexoCameraFacing,
        sdkDevices: List<VideoDevice>,
        selectedSdkDevice: VideoDevice?
    ): Pair<VideoDevice, NexoCameraFacing>? {
        if (sdkDevices.isEmpty()) return null

        val camera2Meta = readCamera2FacingMap(context)
        val candidates = sdkDevices.mapIndexed { index, device ->
            val facingFromSdk = when (device.type) {
                VideoDeviceType.FRONT -> NexoCameraFacing.FRONT
                VideoDeviceType.REAR -> NexoCameraFacing.BACK
                else -> null
            }
            val meta = camera2Meta[device.id]
            val syntheticLabel = "${device.type.displayName} ${device.cameraType.name} #$index"
            val candidateFacing = meta?.first ?: facingFromSdk ?: inferFacingFromLabel(device.id, syntheticLabel)
            NexoCameraDeviceCandidate(
                identifier = device.id,
                label = syntheticLabel,
                reportedFacing = candidateFacing,
                isBackwardCompatible = meta?.second ?: true
            )
        }

        val chosenCandidate = resolveNextCameraTarget(
            currentFacing = currentFacing,
            reportedDeviceId = selectedSdkDevice?.id,
            candidates = candidates
        ) ?: return null

        val chosenSdkDevice = sdkDevices.firstOrNull { it.id == chosenCandidate.identifier }
            ?: return null
        val newFacing = chosenCandidate.reportedFacing ?: oppositeFacing(currentFacing)
        return chosenSdkDevice to newFacing
    }

    private fun readCamera2FacingMap(context: Context): Map<String, Pair<NexoCameraFacing?, Boolean>> {
        return runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return emptyMap()
            buildMap {
                manager.cameraIdList.forEach { camId ->
                    val chars = manager.getCameraCharacteristics(camId)
                    val lensFacing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                        CameraCharacteristics.LENS_FACING_FRONT -> NexoCameraFacing.FRONT
                        CameraCharacteristics.LENS_FACING_BACK -> NexoCameraFacing.BACK
                        else -> null
                    }
                    val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                    val backwardCompatible = caps?.contains(
                        CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE
                    ) != false
                    put(camId, lensFacing to backwardCompatible)
                }
            }
        }.getOrDefault(emptyMap())
    }
}

enum class NexoCallStage {
    CONNECTING,
    WAITING_OFFLINE,
    RINGING,
    CONNECTED,
    IN_ANOTHER_CALL,
    ENDED
}

object NexoCallStageResolver {

    fun resolveCallStage(
        isLocalReady: Boolean,
        hasRemoteParticipant: Boolean,
        sessionStatus: String?,
        calleeRingingAt: String?,
        endedReason: String?,
        errorCode: String?,
        errorText: String?,
        peerOnline: Boolean?,
        directionIsOutgoing: Boolean
    ): NexoCallStage {
        val cleanStatus = sessionStatus?.trim()?.lowercase()
        val cleanReason = endedReason?.trim()?.lowercase()
        val cleanErrCode = errorCode?.trim()?.lowercase()
        val cleanErrText = errorText?.trim()?.lowercase().orEmpty()

        if (cleanErrCode == "in_another_call" ||
            cleanReason == "in_another_call" ||
            "in another call" in cleanErrText
        ) {
            return NexoCallStage.IN_ANOTHER_CALL
        }

        if (cleanStatus in setOf("ended", "cancelled", "declined", "missed", "failed") ||
            !cleanReason.isNullOrBlank()
        ) {
            return NexoCallStage.ENDED
        }

        if (hasRemoteParticipant) {
            return NexoCallStage.CONNECTED
        }

        if (!directionIsOutgoing) {
            return NexoCallStage.CONNECTING
        }

        if (!isLocalReady || calleeRingingAt.isNullOrBlank()) {
            return if (isLocalReady && peerOnline == false) {
                NexoCallStage.WAITING_OFFLINE
            } else {
                NexoCallStage.CONNECTING
            }
        }

        return NexoCallStage.RINGING
    }
}

object NexoCallRuntimeState {
    private val lock = Any()
    private var _activeCallId: String? = null
    private var _activeOverlayLaunchId: Long? = null
    private var _isBusy: Boolean = false
    private var _activeChatConversationId: String? = null
    private var _activeChatMuted: Boolean = false

    fun markCallSessionOpen(launchId: Long, callId: String? = null) {
        synchronized(lock) {
            _isBusy = true
            _activeOverlayLaunchId = launchId
            if (!callId.isNullOrBlank()) {
                _activeCallId = callId
            }
        }
    }

    fun updateCallId(callId: String) {
        synchronized(lock) {
            if (_isBusy && callId.isNotBlank()) {
                _activeCallId = callId
            }
        }
    }

    fun clearCall(callId: String? = null, launchId: Long? = null) {
        synchronized(lock) {
            val matchesCall = callId == null || _activeCallId == null || _activeCallId == callId
            val matchesLaunch = launchId == null || _activeOverlayLaunchId == null || _activeOverlayLaunchId == launchId
            if (matchesCall && matchesLaunch) {
                _activeCallId = null
                _activeOverlayLaunchId = null
                _isBusy = false
            }
        }
    }

    fun setActiveChatConversation(conversationId: String, muted: Boolean) {
        synchronized(lock) {
            _activeChatConversationId = conversationId
            _activeChatMuted = muted
        }
    }

    fun clearActiveChatConversation(conversationId: String) {
        synchronized(lock) {
            if (_activeChatConversationId == conversationId) {
                _activeChatConversationId = null
                _activeChatMuted = false
            }
        }
    }

    fun activeChatConversationId(): String? = synchronized(lock) { _activeChatConversationId }

    fun shouldSuppressMessageSound(conversationId: String?): Boolean = synchronized(lock) {
        if (_isBusy) return true
        !conversationId.isNullOrBlank() && conversationId == _activeChatConversationId && _activeChatMuted
    }

    fun isBusyInCall(): Boolean = synchronized(lock) { _isBusy }
    fun activeCallId(): String? = synchronized(lock) { _activeCallId }
}
