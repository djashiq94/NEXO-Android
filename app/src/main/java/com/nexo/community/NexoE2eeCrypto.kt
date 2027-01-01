package com.nexo.community

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class NexoE2eeIdentityKeyPair(
    val publicKeySpkiB64: String,
    val privateKeyPkcs8B64: String,
    val fingerprint: String
)

/**
 * Pure JCA end-to-end encryption engine for NEXO Messenger Secret Chats:
 * - Identity / key agreement: ECDH over NIST P-256 (secp256r1)
 * - Key derivation: RFC 5869 HKDF-SHA256 bound to conversationId
 * - Authenticated encryption: AES-256-GCM (96-bit SecureRandom IV, 128-bit tag, AAD = conversationId)
 * - Safety numbers: 60-digit symmetric ASCII SHA-256 verification code (12 groups of 5 digits)
 */
object NexoE2eeCrypto {
    const val ENVELOPE_PREFIX = "nexo:e2ee:v1:"
    const val ENCRYPTED_PREVIEW_PLACEHOLDER = "🔒 Encrypted message"
    const val UNDECRYPTABLE_PLACEHOLDER = "🔒 Encrypted message (unavailable on this device)"

    private const val CURVE_NAME = "secp256r1"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEYSTORE_ALIAS_PREFIX = "nexo_e2ee_wrap_"
    private const val PREFS_NAME = "nexo_e2ee_identities"
    private val secureRandom = SecureRandom()
    private val identityLock = Any()

    fun isEncryptedEnvelope(text: String?): Boolean =
        text != null && text.startsWith(ENVELOPE_PREFIX)

    fun formatInboxPreview(rawPreview: String?): String {
        val text = rawPreview.orEmpty()
        return if (isEncryptedEnvelope(text.trim())) ENCRYPTED_PREVIEW_PLACEHOLDER else text
    }

    fun generateIdentityKeyPair(): NexoE2eeIdentityKeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(CURVE_NAME), secureRandom)
        val pair = generator.generateKeyPair()
        val pubB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.public.encoded)
        val privB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.private.encoded)
        val fp = computeKeyFingerprint(pair.public.encoded)
        return NexoE2eeIdentityKeyPair(
            publicKeySpkiB64 = pubB64,
            privateKeyPkcs8B64 = privB64,
            fingerprint = fp
        )
    }

    fun computeKeyFingerprint(publicKeySpkiBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeySpkiBytes)
        return digest.take(16).joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun deriveConversationKey(
        myPrivateKeyPkcs8B64: String,
        peerPublicKeySpkiB64: String,
        conversationId: String
    ): SecretKey {
        val keyFactory = KeyFactory.getInstance("EC")
        val myPrivate = keyFactory.generatePrivate(
            PKCS8EncodedKeySpec(decodeFlexibleBase64(myPrivateKeyPkcs8B64))
        )
        val peerPublic = keyFactory.generatePublic(
            X509EncodedKeySpec(decodeFlexibleBase64(peerPublicKeySpkiB64))
        )

        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivate)
        agreement.doPhase(peerPublic, true)
        val sharedSecret = agreement.generateSecret()

        val salt = "NEXO-E2EE-SALT-v1".toByteArray(StandardCharsets.UTF_8)
        val info = "NEXO-E2EE-CONV-v1:$conversationId".toByteArray(StandardCharsets.UTF_8)
        val aesBytes = hkdfSha256(ikm = sharedSecret, salt = salt, info = info, length = 32)
        sharedSecret.fill(0)
        return try {
            SecretKeySpec(aesBytes, "AES")
        } finally {
            aesBytes.fill(0)
        }
    }

    fun encrypt(
        plaintext: String,
        conversationKey: SecretKey,
        conversationId: String
    ): String {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, conversationKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(conversationId.toByteArray(StandardCharsets.UTF_8))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return "$ENVELOPE_PREFIX${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }

    fun decryptOrNull(
        envelope: String,
        conversationKey: SecretKey,
        conversationId: String
    ): String? {
        if (!isEncryptedEnvelope(envelope)) return null
        val payload = envelope.removePrefix(ENVELOPE_PREFIX)
        val parts = payload.split(':')
        if (parts.size != 2) return null
        return try {
            val iv = decodeFlexibleBase64(parts[0])
            val ciphertext = decodeFlexibleBase64(parts[1])
            if (iv.size != GCM_IV_BYTES || ciphertext.size < 16) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, conversationKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(conversationId.toByteArray(StandardCharsets.UTF_8))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Deterministic, symmetric 60-digit ASCII Safety Number (12 groups of 5 digits).
     * Sorting the (userId, publicKey) pairs ensures both participants derive identical digits.
     */
    fun computeSafetyNumber(
        userIdA: String,
        publicKeyA: String,
        userIdB: String,
        publicKeyB: String
    ): String {
        val ordered = listOf(userIdA to publicKeyA, userIdB to publicKeyB)
            .sortedWith(compareBy({ it.first }, { it.second }))
        val material = buildString {
            append("NEXO-SAFETY-v1|")
            append(ordered[0].first).append('|').append(ordered[0].second).append('|')
            append(ordered[1].first).append('|').append(ordered[1].second)
        }.toByteArray(StandardCharsets.UTF_8)

        val sha = MessageDigest.getInstance("SHA-256")
        var state = sha.digest(material)
        repeat(8) {
            sha.reset()
            sha.update(state)
            sha.update(material)
            state = sha.digest()
        }
        val state2 = sha.digest(state + "part2".toByteArray(StandardCharsets.UTF_8))
        val combined = state + state2 // 64 bytes -> 12 groups * 5 bytes = 60 bytes used

        val groups = (0 until 12).map { index ->
            val offset = index * 5
            var value = 0L
            for (b in 0 until 5) {
                value = (value shl 8) or (combined[offset + b].toLong() and 0xFFL)
            }
            val fiveDigits = ((value and 0x7FFFFFFFFFFFFFFFL) % 100_000L).toInt()
            "%05d".format(Locale.US, fiveDigits)
        }
        return groups.joinToString(" ")
    }

    fun getOrCreateLocalIdentity(context: Context, userId: String): NexoE2eeIdentityKeyPair =
        synchronized(identityLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val pubPrefKey = "pub_$userId"
            val privPrefKey = "priv_$userId"
            val fpPrefKey = "fp_$userId"
            val wrappedFlagKey = "wrapped_$userId"

            val storedPub = prefs.getString(pubPrefKey, null)
            val storedPriv = prefs.getString(privPrefKey, null)
            val storedFp = prefs.getString(fpPrefKey, null)
            val isWrapped = prefs.getBoolean(wrappedFlagKey, false)

            if (!storedPub.isNullOrBlank() && !storedPriv.isNullOrBlank() && !storedFp.isNullOrBlank()) {
                if (isWrapped) {
                    val unwrappedPriv = unwrapWithAndroidKeystore(userId, storedPriv)
                        ?: throw IllegalStateException(
                            "Could not unlock your Secret Chat key from Android Keystore. Please try again."
                        )
                    return@synchronized NexoE2eeIdentityKeyPair(
                        publicKeySpkiB64 = storedPub,
                        privateKeyPkcs8B64 = unwrappedPriv,
                        fingerprint = storedFp
                    )
                } else {
                    // Upgrade any legacy unwrapped entry to Keystore-wrapped storage; never keep plaintext.
                    val rewrapped = wrapWithAndroidKeystore(userId, storedPriv)
                        ?: throw IllegalStateException(
                            "Secure device key storage is unavailable for Secret Chats."
                        )
                    prefs.edit()
                        .putString(privPrefKey, rewrapped)
                        .putBoolean(wrappedFlagKey, true)
                        .commit()
                    return@synchronized NexoE2eeIdentityKeyPair(
                        publicKeySpkiB64 = storedPub,
                        privateKeyPkcs8B64 = storedPriv,
                        fingerprint = storedFp
                    )
                }
            }

            val fresh = generateIdentityKeyPair()
            val wrapped = wrapWithAndroidKeystore(userId, fresh.privateKeyPkcs8B64)
                ?: throw IllegalStateException(
                    "Secure device key storage (Android Keystore) is unavailable for Secret Chats."
                )
            prefs.edit()
                .putString(pubPrefKey, fresh.publicKeySpkiB64)
                .putString(privPrefKey, wrapped)
                .putString(fpPrefKey, fresh.fingerprint)
                .putBoolean(wrappedFlagKey, true)
                .commit()
            fresh
        }

    private fun wrapWithAndroidKeystore(userId: String, plaintext: String): String? = try {
        val key = getOrCreateKeystoreAesKey(userId)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val enc = Base64.getUrlEncoder().withoutPadding()
        "${enc.encodeToString(iv)}:${enc.encodeToString(ct)}"
    } catch (_: Exception) {
        null
    }

    private fun unwrapWithAndroidKeystore(userId: String, wrapped: String): String? = try {
        val parts = wrapped.split(':')
        if (parts.size != 2) return null
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val key = keyStore.getKey(KEYSTORE_ALIAS_PREFIX + userId, null) as? SecretKey ?: return null
        val iv = decodeFlexibleBase64(parts[0])
        val ct = decodeFlexibleBase64(parts[1])
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    private fun getOrCreateKeystoreAesKey(userId: String): SecretKey {
        val alias = KEYSTORE_ALIAS_PREFIX + userId
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val okm = ByteArray(length)
        var t = ByteArray(0)
        var copied = 0
        var counter = 1
        try {
            while (copied < length) {
                mac.reset()
                mac.update(t)
                mac.update(info)
                mac.update(counter.toByte())
                val nextT = mac.doFinal()
                t.fill(0)
                t = nextT
                val toCopy = minOf(t.size, length - copied)
                System.arraycopy(t, 0, okm, copied, toCopy)
                copied += toCopy
                counter++
            }
            return okm
        } finally {
            t.fill(0)
            prk.fill(0)
        }
    }

    private fun decodeFlexibleBase64(b64: String): ByteArray = try {
        Base64.getUrlDecoder().decode(b64)
    } catch (_: IllegalArgumentException) {
        Base64.getDecoder().decode(b64)
    }
}
