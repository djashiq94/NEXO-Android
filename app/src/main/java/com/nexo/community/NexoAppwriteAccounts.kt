package com.nexo.community

import io.appwrite.models.Device

/**
 * Safe account-switcher projection. Session secrets and provider tokens are deliberately
 * excluded; the Appwrite SDK owns its session/device cookies.
 */
internal data class NexoAppwriteAccountSlot(
    val sessionId: String,
    val userId: String,
    val userName: String,
    val expiresAt: String,
    val provider: String,
    val isActive: Boolean
)

internal data class NexoAppwriteAccountState(
    val activeSessionId: String,
    val accounts: List<NexoAppwriteAccountSlot>
) {
    val hasActiveAccount: Boolean
        get() = accounts.any { it.isActive }
}

internal data class NexoAppwriteSessionDescriptor(
    val sessionId: String,
    val userId: String,
    val userName: String,
    val expiresAt: String,
    val provider: String
)

/** Pure projection kept separate so account-slot behavior can be unit tested offline. */
internal fun mapNexoAppwriteAccountState(
    activeSessionId: String,
    sessions: List<NexoAppwriteSessionDescriptor>
): NexoAppwriteAccountState = NexoAppwriteAccountState(
    activeSessionId = activeSessionId,
    accounts = sessions.map { session ->
        NexoAppwriteAccountSlot(
            sessionId = session.sessionId,
            userId = session.userId,
            userName = session.userName,
            expiresAt = session.expiresAt,
            provider = session.provider,
            isActive = session.sessionId == activeSessionId
        )
    }
)

private fun Device.toNexoAccountState(): NexoAppwriteAccountState =
    mapNexoAppwriteAccountState(
        activeSessionId = activeSessionId,
        sessions = sessions.map { session ->
            NexoAppwriteSessionDescriptor(
                sessionId = session.id,
                userId = session.userId,
                userName = session.userName,
                expiresAt = session.expire,
                provider = session.provider
            )
        }
    )

/**
 * Isolated Appwrite multi-account operations.
 *
 * Keep one NexoAppwrite Client instance: the Android SDK uses a shared cookie
 * preference store, so per-account Client instances would compete for the active
 * session/device cookies. These operations are not wired into the live Supabase UI.
 */
internal object NexoAppwriteAccounts {
    private const val CURRENT_DEVICE_ID = "current"
    private const val CURRENT_SESSION_ID = "current"

    /** Create or reuse the account-switching device for this app installation. */
    suspend fun ensureDevice(): NexoAppwriteAccountState =
        NexoAppwrite.account.createDevice().toNexoAccountState()

    /**
     * Sign in to an isolated Appwrite project. Creating the device first allows
     * subsequent accounts to join the same device instead of replacing the session.
     */
    suspend fun signIn(email: String, password: String): NexoAppwriteAccountState {
        require(email.isNotBlank()) { "Email must not be blank." }
        require(password.isNotEmpty()) { "Password must not be empty." }

        NexoAppwrite.account.createDevice()
        NexoAppwrite.account.createEmailPasswordSession(
            email = email.trim(),
            password = password
        )
        return listAccounts()
    }

    /** Return the sessions held by this app installation without exposing secrets. */
    suspend fun listAccounts(): NexoAppwriteAccountState =
        NexoAppwrite.account.getDevice(deviceId = CURRENT_DEVICE_ID).toNexoAccountState()

    /**
     * Switch to one of this device's sessions and refresh the current account.
     * The caller must clear account-scoped caches and Realtime subscriptions.
     */
    suspend fun switchAccount(sessionId: String): NexoAppwriteAccountState {
        val requestedSessionId = sessionId.trim()
        require(requestedSessionId.isNotEmpty()) { "Session ID must not be blank." }

        val device = NexoAppwrite.account.getDevice(deviceId = CURRENT_DEVICE_ID)
        require(device.sessions.any { it.id == requestedSessionId }) {
            "This account is not saved on the current Appwrite device."
        }

        if (device.activeSessionId != requestedSessionId) {
            NexoAppwrite.account.updateDeviceSession(
                deviceId = CURRENT_DEVICE_ID,
                sessionId = requestedSessionId
            )
            NexoAppwrite.account.get()
        }

        return listAccounts()
    }

    /** Remove one account while restoring the previously active account when possible. */
    suspend fun removeAccount(sessionId: String): NexoAppwriteAccountState {
        val requestedSessionId = sessionId.trim()
        require(requestedSessionId.isNotEmpty()) { "Session ID must not be blank." }

        val device = NexoAppwrite.account.getDevice(deviceId = CURRENT_DEVICE_ID)
        require(device.sessions.any { it.id == requestedSessionId }) {
            "This account is not saved on the current Appwrite device."
        }

        val previousActiveSessionId = device.activeSessionId
        if (previousActiveSessionId != requestedSessionId) {
            NexoAppwrite.account.updateDeviceSession(
                deviceId = CURRENT_DEVICE_ID,
                sessionId = requestedSessionId
            )
            NexoAppwrite.account.get()
        }

        NexoAppwrite.account.deleteSession(sessionId = CURRENT_SESSION_ID)

        if (previousActiveSessionId.isNotBlank() &&
            previousActiveSessionId != requestedSessionId
        ) {
            NexoAppwrite.account.updateDeviceSession(
                deviceId = CURRENT_DEVICE_ID,
                sessionId = previousActiveSessionId
            )
            NexoAppwrite.account.get()
        }

        return listAccounts()
    }

    /** Sign out only the active account; other device sessions remain available. */
    suspend fun signOutActive(): NexoAppwriteAccountState {
        NexoAppwrite.account.deleteSession(sessionId = CURRENT_SESSION_ID)
        return listAccounts()
    }

    /** Sign out every account and delete the Appwrite account-switching device. */
    suspend fun signOutAll() {
        NexoAppwrite.account.deleteDevice(deviceId = CURRENT_DEVICE_ID)
    }
}
