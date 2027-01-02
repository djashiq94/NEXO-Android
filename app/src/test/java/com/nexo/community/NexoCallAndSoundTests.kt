package com.nexo.community

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCallAndSoundTests {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun cameraSwitchSelectsRearWhenStartedOnFrontWithMisalignedSelectedDevice() {
        val devices = listOf(
            NexoCameraDeviceCandidate("0", "Back NORMAL #0", NexoCameraFacing.BACK, isBackwardCompatible = true),
            NexoCameraDeviceCandidate("1", "Front NORMAL #1", NexoCameraFacing.FRONT, isBackwardCompatible = true),
            NexoCameraDeviceCandidate("2", "Back ULTRA_WIDE #2", NexoCameraFacing.BACK, isBackwardCompatible = false)
        )
        // Simulate RealtimeKit leaving selectedVideoDevice null or mismatched as "0" at call start while user is on FRONT
        val target = NexoCallCameraHelper.resolveNextCameraTarget(
            currentFacing = NexoCameraFacing.FRONT,
            reportedDeviceId = "0",
            candidates = devices
        )
        assertNotNull(target)
        assertEquals(NexoCameraFacing.BACK, target?.reportedFacing)
        assertEquals("0", target?.identifier)
        assertTrue(target?.isBackwardCompatible == true)
    }

    @Test
    fun cameraSwitchSkipsNonBackwardCompatibleAuxiliaryLenses() {
        val devices = listOf(
            NexoCameraDeviceCandidate("3", "Back Macro #0", NexoCameraFacing.BACK, isBackwardCompatible = false),
            NexoCameraDeviceCandidate("0", "Back Primary #1", NexoCameraFacing.BACK, isBackwardCompatible = true),
            NexoCameraDeviceCandidate("1", "Front Primary #2", NexoCameraFacing.FRONT, isBackwardCompatible = true)
        )
        val toRear = NexoCallCameraHelper.resolveNextCameraTarget(
            currentFacing = NexoCameraFacing.FRONT,
            reportedDeviceId = "1",
            candidates = devices
        )
        assertEquals("0", toRear?.identifier)

        val toFront = NexoCallCameraHelper.resolveNextCameraTarget(
            currentFacing = NexoCameraFacing.BACK,
            reportedDeviceId = "0",
            candidates = devices
        )
        assertEquals("1", toFront?.identifier)
    }

    @Test
    fun cameraSwitchGuardRejectsRapidTapsOrUnreadyCapture() {
        assertFalse(
            NexoCallCameraHelper.canToggleCamera(
                videoEnabled = false,
                hasLocalVideoReady = true,
                isSwitchingCamera = false,
                lastSwitchMs = 0L,
                nowMs = 5000L
            )
        )
        assertFalse(
            NexoCallCameraHelper.canToggleCamera(
                videoEnabled = true,
                hasLocalVideoReady = false,
                isSwitchingCamera = false,
                lastSwitchMs = 0L,
                nowMs = 5000L
            )
        )
        assertFalse(
            NexoCallCameraHelper.canToggleCamera(
                videoEnabled = true,
                hasLocalVideoReady = true,
                isSwitchingCamera = true,
                lastSwitchMs = 0L,
                nowMs = 5000L
            )
        )
        assertFalse(
            NexoCallCameraHelper.canToggleCamera(
                videoEnabled = true,
                hasLocalVideoReady = true,
                isSwitchingCamera = false,
                lastSwitchMs = 4200L,
                nowMs = 5000L
            )
        )
        assertTrue(
            NexoCallCameraHelper.canToggleCamera(
                videoEnabled = true,
                hasLocalVideoReady = true,
                isSwitchingCamera = false,
                lastSwitchMs = 1000L,
                nowMs = 3000L
            )
        )
    }

    @Test
    fun outgoingCallNeverShowsRingingBeforePeerDeviceConfirmsRinging() {
        assertEquals(
            NexoCallStage.CONNECTING,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = false,
                hasRemoteParticipant = false,
                sessionStatus = "ringing",
                calleeRingingAt = null,
                endedReason = null,
                errorCode = null,
                errorText = null,
                peerOnline = true,
                directionIsOutgoing = true
            )
        )

        // Even once local WebRTC joins, remain CONNECTING until callee phone acknowledges ringing
        assertEquals(
            NexoCallStage.CONNECTING,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = true,
                hasRemoteParticipant = false,
                sessionStatus = "ringing",
                calleeRingingAt = null,
                endedReason = null,
                errorCode = null,
                errorText = null,
                peerOnline = true,
                directionIsOutgoing = true
            )
        )

        // When callee is offline and no ring ACK yet -> WAITING_OFFLINE (Connecting tone, not Ringing!)
        assertEquals(
            NexoCallStage.WAITING_OFFLINE,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = true,
                hasRemoteParticipant = false,
                sessionStatus = "ringing",
                calleeRingingAt = null,
                endedReason = null,
                errorCode = null,
                errorText = null,
                peerOnline = false,
                directionIsOutgoing = true
            )
        )

        // Once both local room joined AND callee device confirmed ringing -> RINGING
        assertEquals(
            NexoCallStage.RINGING,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = true,
                hasRemoteParticipant = false,
                sessionStatus = "ringing",
                calleeRingingAt = "2027-01-02T12:00:05Z",
                endedReason = null,
                errorCode = null,
                errorText = null,
                peerOnline = false,
                directionIsOutgoing = true
            )
        )
    }

    @Test
    fun inAnotherCallOverridesOtherStatesAndDeserializesCleanly() {
        assertEquals(
            NexoCallStage.IN_ANOTHER_CALL,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = false,
                hasRemoteParticipant = false,
                sessionStatus = null,
                calleeRingingAt = null,
                endedReason = null,
                errorCode = "in_another_call",
                errorText = "In another call",
                peerOnline = true,
                directionIsOutgoing = true
            )
        )

        assertEquals(
            NexoCallStage.IN_ANOTHER_CALL,
            NexoCallStageResolver.resolveCallStage(
                isLocalReady = true,
                hasRemoteParticipant = false,
                sessionStatus = "declined",
                calleeRingingAt = null,
                endedReason = "in_another_call",
                errorCode = null,
                errorText = null,
                peerOnline = true,
                directionIsOutgoing = true
            )
        )

        val actionResponse = json.decodeFromString<NexoCallActionResponse>(
            """{"success":false,"error":"In another call","error_code":"in_another_call"}"""
        )
        assertEquals("in_another_call", actionResponse.errorCode)
        assertEquals("In another call", actionResponse.error)

        val sessionRow = json.decodeFromString<NexoCallSessionRow>(
            """{"id":"c1","conversation_id":"conv1","call_type":"video","status":"ringing","created_at":"2027-01-02T12:00:00Z","callee_ringing_at":"2027-01-02T12:00:03Z","ended_reason":null}"""
        )
        assertEquals("2027-01-02T12:00:03Z", sessionRow.calleeRingingAt)
        assertNull(sessionRow.endedReason)
    }

    @Test
    fun soundCatalogOptionsRawResourcesAndValidationAreComplete() {
        assertEquals(3, NexoSoundCategory.entries.size)
        for (category in NexoSoundCategory.entries) {
            val options = NexoSoundCatalog.optionsFor(category)
            assertEquals(7, options.size)
            assertEquals(7, options.map { it.id }.distinct().size)
            for (opt in options) {
                assertTrue(NexoSoundCatalog.isValidSoundForColumn(category.columnName, opt.id))
                if (!opt.isSystemDefault && !opt.isSilent) {
                    assertNotNull("Missing R.raw mapping for ${opt.id}", NexoSoundCatalog.rawResId(opt.id))
                }
            }
            assertEquals(category.defaultSoundId, NexoSoundCatalog.normalizeSoundId(category, "unknown_key"))
        }
        assertFalse(NexoSoundCatalog.isValidSoundForColumn("message_sound", "nexo_call_wave"))
        assertTrue(NexoSoundCatalog.isValidSoundForColumn("call_sound", "nexo_call_wave"))
        assertEquals(
            "nexo_msg_snd_nexo_msg_bubble",
            NexoSoundCatalog.channelIdFor(NexoSoundCategory.MESSAGE, "nexo_msg_bubble")
        )
    }

    @Test
    fun runtimeCallStateAndMutedChatSuppressionWorkTogether() {
        NexoCallRuntimeState.clearCall()
        NexoCallRuntimeState.setActiveChatConversation("conv-muted", muted = true)
        assertTrue(NexoCallRuntimeState.shouldSuppressMessageSound("conv-muted"))
        assertFalse(NexoCallRuntimeState.shouldSuppressMessageSound("conv-other"))

        NexoCallRuntimeState.markCallSessionOpen(101L, "call-1")
        assertTrue(NexoCallRuntimeState.isBusyInCall())
        assertTrue(NexoCallRuntimeState.shouldSuppressMessageSound("conv-other"))

        NexoCallRuntimeState.clearCall(launchId = 101L)
        NexoCallRuntimeState.clearActiveChatConversation("conv-muted")
        assertFalse(NexoCallRuntimeState.isBusyInCall())
        assertFalse(NexoCallRuntimeState.shouldSuppressMessageSound("conv-muted"))
    }
}
