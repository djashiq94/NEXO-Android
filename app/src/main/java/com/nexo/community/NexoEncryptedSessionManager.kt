package com.nexo.community

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM encryption backed by a non-exportable Android Keystore key. */
internal object NexoKeystoreCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    private fun keyFor(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(alias: String, plainText: String, associatedData: String? = null): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyFor(alias))
        associatedData?.let { cipher.updateAAD(it.toByteArray(Charsets.UTF_8)) }
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val payload = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, payload, 0, iv.size)
        System.arraycopy(encrypted, 0, payload, iv.size, encrypted.size)
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(alias: String, encodedPayload: String, associatedData: String? = null): String {
        val payload = Base64.decode(encodedPayload, Base64.NO_WRAP)
        require(payload.size > 12) { "Encrypted session payload is invalid." }
        val iv = payload.copyOfRange(0, 12)
        val encrypted = payload.copyOfRange(12, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyFor(alias), GCMParameterSpec(TAG_BITS, iv))
        associatedData?.let { cipher.updateAAD(it.toByteArray(Charsets.UTF_8)) }
        return cipher.doFinal(encrypted).toString(Charsets.UTF_8)
    }

    fun deleteKey(alias: String) {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }
}

// All session-manager instances must serialize persistence operations. A manager
// is created per account slot and call site, so an instance-level Mutex is unsafe.
private val nexoSessionPersistenceMutex = Mutex()

/**
 * Stores each Supabase refresh/access-token session encrypted with a unique
 * Android Keystore key. The first primary session transparently migrates the
 * existing Supabase SettingsSessionManager session into encrypted storage.
 */
internal class NexoEncryptedSessionManager(
    context: Context,
    private val accountSlotId: String
) : SessionManager {
    private val preferences = context.applicationContext.getSharedPreferences(
        "nexo_encrypted_auth_sessions",
        Context.MODE_PRIVATE
    )
    private val storageKey = "session_$accountSlotId"
    private val revokedKey = "session_revoked_$accountSlotId"
    private val keyAlias = "com.nexo.community.auth.${accountSlotId.replace("-", "")}"
    private val legacySessionKey = "nexo-legacy-supabase-session"
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        nexoSessionPersistenceMutex.withLock {
            // A late refresh from a client belonging to a removed account must
            // never recreate its encrypted session after account removal.
            if (preferences.getBoolean(revokedKey, false)) return@withLock
            val serialized = json.encodeToString(session)
            val encrypted = NexoKeystoreCrypto.encrypt(keyAlias, serialized)
            preferences.edit().putString(storageKey, encrypted).apply()
        }
    }

    override suspend fun loadSession(): UserSession? = withContext(Dispatchers.IO) {
        nexoSessionPersistenceMutex.withLock {
            if (preferences.getBoolean(revokedKey, false)) return@withLock null

            val encrypted = preferences.getString(storageKey, null)
            if (encrypted != null) {
                runCatching {
                    json.decodeFromString<UserSession>(
                        NexoKeystoreCrypto.decrypt(keyAlias, encrypted)
                    )
                }.getOrElse {
                    preferences.edit().remove(storageKey).apply()
                    null
                }
            } else if (accountSlotId == NexoSupabase.DEFAULT_ACCOUNT_SLOT) {
                // Migrate the existing default SDK session exactly once; never copy it to another account slot.
                val legacyManager = SettingsSessionManager(key = legacySessionKey)
                val legacySession = try {
                    legacyManager.loadSession()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                if (legacySession != null) {
                    val serialized = json.encodeToString(legacySession)
                    preferences.edit().putString(
                        storageKey,
                        NexoKeystoreCrypto.encrypt(keyAlias, serialized)
                    ).apply()
                    // If cleanup fails, the encrypted copy is still usable and takes precedence next launch.
                    try {
                        legacyManager.deleteSession()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Retain the encrypted copy; retry cleanup on a later migration check.
                    }
                }
                legacySession
            } else {
                null
            }
        }
    }

    fun hasStoredSession(): Boolean =
        !preferences.getBoolean(revokedKey, false) && preferences.getString(storageKey, null) != null

    /** Permanently fences late saves for a slot that the user removed. */
    suspend fun revokeSession() = withContext(Dispatchers.IO) {
        nexoSessionPersistenceMutex.withLock {
            preferences.edit()
                .putBoolean(revokedKey, true)
                .remove(storageKey)
                .apply()
            NexoKeystoreCrypto.deleteKey(keyAlias)
        }
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) {
        nexoSessionPersistenceMutex.withLock {
            preferences.edit().remove(storageKey).apply()
            NexoKeystoreCrypto.deleteKey(keyAlias)
        }
    }
}
