package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoE2eeCryptoTest {

    @Test
    fun ecdhAesGcmRoundTripsUnicodePlaintextBetweenAliceAndBob() {
        val alice = NexoE2eeCrypto.generateIdentityKeyPair()
        val bob = NexoE2eeCrypto.generateIdentityKeyPair()
        val convId = "11111111-2222-3333-4444-555555555555"

        val aliceKey = NexoE2eeCrypto.deriveConversationKey(
            myPrivateKeyPkcs8B64 = alice.privateKeyPkcs8B64,
            peerPublicKeySpkiB64 = bob.publicKeySpkiB64,
            conversationId = convId
        )
        val bobKey = NexoE2eeCrypto.deriveConversationKey(
            myPrivateKeyPkcs8B64 = bob.privateKeyPkcs8B64,
            peerPublicKeySpkiB64 = alice.publicKeySpkiB64,
            conversationId = convId
        )

        val secretMessage = "Hello Bob! হ্যালো 🔐 Secret meetup at 8pm."
        val envelope = NexoE2eeCrypto.encrypt(secretMessage, aliceKey, convId)

        assertTrue(NexoE2eeCrypto.isEncryptedEnvelope(envelope))
        assertFalse(envelope.contains("Secret meetup"))
        assertEquals(secretMessage, NexoE2eeCrypto.decryptOrNull(envelope, bobKey, convId))
        assertEquals(secretMessage, NexoE2eeCrypto.decryptOrNull(envelope, aliceKey, convId))
    }

    @Test
    fun encryptionUsesFreshNonceAndRejectsTamperingOrWrongConversationAad() {
        val alice = NexoE2eeCrypto.generateIdentityKeyPair()
        val bob = NexoE2eeCrypto.generateIdentityKeyPair()
        val convA = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        val convB = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"

        val keyA = NexoE2eeCrypto.deriveConversationKey(alice.privateKeyPkcs8B64, bob.publicKeySpkiB64, convA)
        val keyB = NexoE2eeCrypto.deriveConversationKey(alice.privateKeyPkcs8B64, bob.publicKeySpkiB64, convB)

        val ct1 = NexoE2eeCrypto.encrypt("Same message", keyA, convA)
        val ct2 = NexoE2eeCrypto.encrypt("Same message", keyA, convA)
        assertNotEquals(ct1, ct2)

        // Wrong AAD / wrong conversation key fails authentication
        assertNull(NexoE2eeCrypto.decryptOrNull(ct1, keyA, convB))
        assertNull(NexoE2eeCrypto.decryptOrNull(ct1, keyB, convB))

        // Tampered ciphertext fails GCM tag verification
        val tampered = ct1.dropLast(2) + if (ct1.endsWith("AA")) "BB" else "AA"
        assertNull(NexoE2eeCrypto.decryptOrNull(tampered, keyA, convA))
    }

    @Test
    fun safetyNumberIsSymmetricAndDetectsKeyRotation() {
        val alice = NexoE2eeCrypto.generateIdentityKeyPair()
        val bob = NexoE2eeCrypto.generateIdentityKeyPair()
        val bobRotated = NexoE2eeCrypto.generateIdentityKeyPair()

        val aliceView = NexoE2eeCrypto.computeSafetyNumber(
            userIdA = "user-alice",
            publicKeyA = alice.publicKeySpkiB64,
            userIdB = "user-bob",
            publicKeyB = bob.publicKeySpkiB64
        )
        val bobView = NexoE2eeCrypto.computeSafetyNumber(
            userIdA = "user-bob",
            publicKeyA = bob.publicKeySpkiB64,
            userIdB = "user-alice",
            publicKeyB = alice.publicKeySpkiB64
        )
        val rotatedView = NexoE2eeCrypto.computeSafetyNumber(
            userIdA = "user-alice",
            publicKeyA = alice.publicKeySpkiB64,
            userIdB = "user-bob",
            publicKeyB = bobRotated.publicKeySpkiB64
        )

        assertNotNull(aliceView)
        assertEquals(aliceView, bobView)
        assertEquals(12, aliceView.split(" ").size)
        assertTrue(aliceView.split(" ").all { it.length == 5 && it.all(Char::isDigit) })
        assertNotEquals(aliceView, rotatedView)
    }

    @Test
    fun previewFormatterMasksEncryptedEnvelopesCleanly() {
        assertEquals("🔒 Encrypted message", NexoE2eeCrypto.formatInboxPreview("nexo:e2ee:v1:abc:def"))
        assertEquals("Regular chat message", NexoE2eeCrypto.formatInboxPreview("Regular chat message"))
    }

    @Test
    fun safetyNumberUsesAsciiDigitsUnderNonAsciiLocale() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("bn", "BD"))
            val alice = NexoE2eeCrypto.generateIdentityKeyPair()
            val bob = NexoE2eeCrypto.generateIdentityKeyPair()
            val safety = NexoE2eeCrypto.computeSafetyNumber("u1", alice.publicKeySpkiB64, "u2", bob.publicKeySpkiB64)
            assertTrue(safety.split(" ").all { group -> group.length == 5 && group.all { it in '0'..'9' } })
            assertTrue(alice.fingerprint.all { it in '0'..'9' || it in 'a'..'f' })
        } finally {
            java.util.Locale.setDefault(previous)
        }
    }
}
