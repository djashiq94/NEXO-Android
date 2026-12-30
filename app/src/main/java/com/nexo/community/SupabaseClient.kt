package com.nexo.community

import android.content.Context
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.functions.Functions
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class NexoSavedAccount(
    val slotId: String,
    val userId: String,
    val email: String,
    val displayName: String
)

object NexoSupabase {
    const val DEFAULT_ACCOUNT_SLOT = "primary"
    private const val SUPABASE_URL = "https://jkulhszqwgfuyqnqhnes.supabase.co"
    private const val SUPABASE_KEY = "sb_publishable_D2pFSPSp10Q8SkmVKifHpw_joZ0ffV0"
    private const val ACCOUNT_PREFS = "nexo_account_registry"
    private const val ACTIVE_SLOT_KEY = "active_account_slot"
    private const val ACCOUNTS_KEY = "encrypted_accounts_v1"
    private const val REGISTRY_ALIAS = "com.nexo.community.account.registry"

    private val accountSwitchMutex = Mutex()

    private val registryJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Volatile
    private var applicationContext: Context? = null

    @Volatile
    private var activeClient: SupabaseClient? = null

    @Volatile
    private var activeSlotId: String = DEFAULT_ACCOUNT_SLOT

    val client: SupabaseClient
        get() = checkNotNull(activeClient) {
            "NEXO Supabase client has not been initialized by NexoApplication."
        }

    /** Initialize once from Application so foreground and background services share the active account. */
    @Synchronized
    fun initialize(context: Context) {
        if (activeClient != null) return
        applicationContext = context.applicationContext
        val preferences = accountPreferences()
        activeSlotId = preferences.getString(ACTIVE_SLOT_KEY, DEFAULT_ACCOUNT_SLOT)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_ACCOUNT_SLOT
        activeClient = createClient(activeSlotId)
    }

    fun activeAccountSlotId(): String = activeSlotId

    /** True only while this exact client, slot and authenticated identity still own the process. */
    fun isCurrentAccount(client: SupabaseClient, slotId: String, userId: String): Boolean =
        activeClient === client &&
            activeSlotId == slotId &&
            client.auth.currentUserOrNull()?.id == userId

    @Synchronized
    fun savedAccounts(): List<NexoSavedAccount> {
        val context = requireApplicationContext()
        val activeUserPresent = activeClient?.auth?.currentUserOrNull() != null
        return readAccountRegistry().filter { account ->
            (account.slotId == activeSlotId && activeUserPresent) ||
                NexoEncryptedSessionManager(context, account.slotId).hasStoredSession()
        }
    }

    @Synchronized
    fun rememberCurrentAccount(userId: String?, email: String?, accountSlotId: String = activeSlotId) {
        val validUserId = userId?.takeIf { it.isNotBlank() } ?: return
        val validEmail = email?.trim()?.takeIf { it.isNotBlank() } ?: return

        // Auth callbacks can arrive late from a client that has already been
        // replaced. Only the currently active slot/client may repopulate the
        // saved-account registry after sign-in or session restoration.
        if (accountSlotId != activeSlotId) return
        if (activeClient?.auth?.currentUserOrNull()?.id != validUserId) return

        val current = readAccountRegistry().filterNot { it.slotId == accountSlotId }
        val account = NexoSavedAccount(
            slotId = accountSlotId,
            userId = validUserId,
            email = validEmail,
            displayName = validEmail.substringBefore("@").ifBlank { "NEXO member" }
        )
        writeAccountRegistry(current + account)
    }

    /** Create a fresh, isolated login slot while keeping all previously saved sessions. */
    suspend fun addAccountSlot(): String = accountSwitchMutex.withLock {
        val newSlot = UUID.randomUUID().toString()
        activateSlotLocked(newSlot)
        newSlot
    }

    /** Switch to an already saved account without signing out or deleting its session. */
    suspend fun switchAccount(slotId: String) = accountSwitchMutex.withLock {
        require(synchronized(this) {
            readAccountRegistry().any { it.slotId == slotId }
        }) {
            "This saved account is no longer available on this device."
        }
        activateSlotLocked(slotId)
    }

    /** Remove one saved session and its encrypted account metadata. */
    suspend fun removeAccount(slotId: String) = accountSwitchMutex.withLock {
        val context = requireApplicationContext()

        // Determine the fallback while holding the same switch lock used by
        // add/switch operations, so a concurrent account operation cannot
        // invalidate this decision between validation and activation.
        val nextSlot = synchronized(this) {
            readAccountRegistry()
                .filterNot { it.slotId == slotId }
                .firstOrNull()
                ?.slotId
        }

        // If this is the active account, first detach its push token and activate
        // another slot. Do not delete its encrypted session if safe switching fails.
        if (activeSlotId == slotId) {
            activateSlotLocked(nextSlot ?: UUID.randomUUID().toString())
        }

        // Registry updates must be based on the latest registry contents. Otherwise
        // a concurrent auth callback can save another account while activation is
        // suspended, and the old snapshot would overwrite that entry.
        NexoEncryptedSessionManager(context, slotId).revokeSession()
        synchronized(this) {
            val remaining = readAccountRegistry().filterNot { it.slotId == slotId }
            writeAccountRegistry(remaining)
        }
    }

    private suspend fun activateSlotLocked(slotId: String) {
        val preferences = accountPreferences()
        val oldClient = activeClient
        if (oldClient != null) {
            check(NexoPushManager.unregisterCurrentDevice(requireApplicationContext())) {
                "Could not detach this device from the current account's notifications."
            }
        }
        val newClient = createClient(slotId)
        synchronized(this) {
            activeSlotId = slotId
            preferences.edit().putString(ACTIVE_SLOT_KEY, slotId).apply()
            activeClient = newClient
        }
        // Private media decoded under the previous account must not remain in a
        // process-wide bitmap cache after the new account becomes authoritative.
        clearNexoVideoThumbnailCache()
        if (oldClient != null) {
            withContext(NonCancellable) {
                try {
                    oldClient.close()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The newly activated client remains authoritative if old-client cleanup fails.
                }
            }
        }
    }

    private fun createClient(slotId: String): SupabaseClient {
        val context = requireApplicationContext()
        return createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_KEY
        ) {
            httpEngine = CIO.create()
            install(Auth) {
                host = "login-callback"
                scheme = "com.nexo.community"
                sessionManager = NexoEncryptedSessionManager(context, slotId)
                autoSaveToStorage = true
                autoLoadFromStorage = true
                alwaysAutoRefresh = true
                enableLifecycleCallbacks = true
            }
            install(Postgrest)
            install(Storage)
            install(Realtime)
            install(Functions)
        }
    }

    private fun requireApplicationContext(): Context =
        checkNotNull(applicationContext) { "NEXO Supabase context is not initialized." }

    private fun accountPreferences() = requireApplicationContext().getSharedPreferences(
        ACCOUNT_PREFS,
        Context.MODE_PRIVATE
    )

    private fun readAccountRegistry(): List<NexoSavedAccount> {
        val encrypted = accountPreferences().getString(ACCOUNTS_KEY, null) ?: return emptyList()
        return runCatching {
            registryJson.decodeFromString<List<NexoSavedAccount>>(
                NexoKeystoreCrypto.decrypt(REGISTRY_ALIAS, encrypted)
            )
        }.getOrElse {
            accountPreferences().edit().remove(ACCOUNTS_KEY).apply()
            emptyList()
        }
    }

    private fun writeAccountRegistry(accounts: List<NexoSavedAccount>) {
        val encrypted = NexoKeystoreCrypto.encrypt(REGISTRY_ALIAS, registryJson.encodeToString(accounts))
        accountPreferences().edit().putString(ACCOUNTS_KEY, encrypted).apply()
    }
}
