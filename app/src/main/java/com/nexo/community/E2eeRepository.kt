package com.nexo.community

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.postgrest
import javax.crypto.SecretKey
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoE2eeConversationState(
    @SerialName("conversation_id") val conversationId: String,
    val enabled: Boolean = false,
    @SerialName("peer_user_id") val peerUserId: String? = null,
    @SerialName("peer_public_key_spki_b64") val peerPublicKeySpkiB64: String? = null,
    @SerialName("peer_key_fingerprint") val peerKeyFingerprint: String? = null,
    @SerialName("my_public_key_spki_b64") val myPublicKeySpkiB64: String? = null,
    @SerialName("my_key_fingerprint") val myKeyFingerprint: String? = null
)

data class NexoE2eeSessionContext(
    val state: NexoE2eeConversationState,
    val localIdentity: NexoE2eeIdentityKeyPair,
    val conversationKey: SecretKey?,
    val safetyNumber: String?
) {
    val localKeyPublishedAndSynced: Boolean
        get() = state.myPublicKeySpkiB64 == localIdentity.publicKeySpkiB64

    val canEncryptOutgoing: Boolean
        get() = state.enabled && conversationKey != null && localKeyPublishedAndSynced

    fun encryptIfActive(plaintext: String): String {
        val key = conversationKey ?: return plaintext
        if (!state.enabled || !localKeyPublishedAndSynced) return plaintext
        return NexoE2eeCrypto.encrypt(plaintext, key, state.conversationId)
    }

    fun encryptRequired(plaintext: String): String? {
        val key = conversationKey ?: return null
        if (!localKeyPublishedAndSynced) return null
        return NexoE2eeCrypto.encrypt(plaintext, key, state.conversationId)
    }

    fun decryptForDisplay(rawBody: String?): String {
        val body = rawBody.orEmpty()
        if (!NexoE2eeCrypto.isEncryptedEnvelope(body)) return body
        val key = conversationKey ?: return NexoE2eeCrypto.UNDECRYPTABLE_PLACEHOLDER
        return NexoE2eeCrypto.decryptOrNull(body, key, state.conversationId)
            ?: NexoE2eeCrypto.UNDECRYPTABLE_PLACEHOLDER
    }

    fun canDecrypt(rawBody: String?): Boolean {
        val body = rawBody.orEmpty()
        if (!NexoE2eeCrypto.isEncryptedEnvelope(body)) return true
        val key = conversationKey ?: return false
        return NexoE2eeCrypto.decryptOrNull(body, key, state.conversationId) != null
    }
}

object E2eeRepository {

    suspend fun ensureLocalIdentityPublished(
        context: Context,
        userId: String
    ): Result<NexoE2eeIdentityKeyPair> = try {
        val identity = NexoE2eeCrypto.getOrCreateLocalIdentity(context, userId)
        NexoSupabase.client.postgrest.rpc(
            "nexo_e2ee_publish_identity_key",
            buildJsonObject {
                put("p_public_key_spki_b64", identity.publicKeySpkiB64)
                put("p_key_fingerprint", identity.fingerprint)
            }
        )
        Result.success(identity)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not publish your device encryption key.")
            )
        )
    }

    suspend fun loadConversationSession(
        context: Context,
        conversationId: String,
        currentUserId: String
    ): Result<NexoE2eeSessionContext> = try {
        val identity = ensureLocalIdentityPublished(context, currentUserId).getOrThrow()
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_e2ee_get_conversation_state",
            buildJsonObject { put("p_conversation_id", conversationId) }
        ).decodeList<NexoE2eeConversationState>()
        val state = rows.firstOrNull()
            ?: NexoE2eeConversationState(conversationId = conversationId)

        val peerPub = state.peerPublicKeySpkiB64?.takeIf { it.isNotBlank() }
        val peerId = state.peerUserId?.takeIf { it.isNotBlank() }
        val derivedKey = if (peerPub != null) {
            runCatching {
                NexoE2eeCrypto.deriveConversationKey(
                    myPrivateKeyPkcs8B64 = identity.privateKeyPkcs8B64,
                    peerPublicKeySpkiB64 = peerPub,
                    conversationId = conversationId
                )
            }.getOrNull()
        } else {
            null
        }
        val safetyNumber = if (peerPub != null && peerId != null && state.myPublicKeySpkiB64 == identity.publicKeySpkiB64) {
            NexoE2eeCrypto.computeSafetyNumber(
                userIdA = currentUserId,
                publicKeyA = identity.publicKeySpkiB64,
                userIdB = peerId,
                publicKeyB = peerPub
            )
        } else {
            null
        }

        Result.success(
            NexoE2eeSessionContext(
                state = state,
                localIdentity = identity,
                conversationKey = derivedKey,
                safetyNumber = safetyNumber
            )
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Secret chat status could not be loaded.")
            )
        )
    }

    suspend fun setConversationEnabled(
        conversationId: String,
        enabled: Boolean
    ): Result<Boolean> = try {
        val result = NexoSupabase.client.postgrest.rpc(
            "nexo_e2ee_set_conversation_enabled",
            buildJsonObject {
                put("p_conversation_id", conversationId)
                put("p_enabled", enabled)
            }
        ).decodeAs<Boolean>()
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update Secret Chat mode.")
            )
        )
    }
}

@Composable
fun NexoE2eeSecretChatDialog(
    peerName: String,
    session: NexoE2eeSessionContext?,
    working: Boolean,
    errorMessage: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val enabled = session?.state?.enabled == true
    val peerHasKey = !session?.state?.peerPublicKeySpkiB64.isNullOrBlank()
    val localSynced = session?.localKeyPublishedAndSynced == true
    val safetyNumber = session?.safetyNumber

    NexoAlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        icon = {
            Icon(
                Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("End-to-End Encryption") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                errorMessage?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }

                if (session != null && !localSynced) {
                    NexoInlineError(
                        message = "Your device encryption key is not synced with the server yet. Retry opening this chat before sending Secret Chat messages.",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Secret Chat mode encrypts new text messages on your device with P-256 ECDH + AES-256-GCM before they leave your phone. Neither NEXO servers nor anyone in between can read them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Secret Chat mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                enabled && peerHasKey && localSynced -> "Active · New messages are end-to-end encrypted"
                                enabled && !localSynced -> "Device key sync required before sending"
                                enabled && !peerHasKey -> "Waiting for $peerName to open chat and publish their device key"
                                else -> "Off · Standard encrypted-in-transit chat"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        enabled = !working && session != null,
                        onCheckedChange = onToggleEnabled
                    )
                }

                if (safetyNumber != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Safety number with $peerName",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val rows = safetyNumber.split(" ").chunked(4)
                            rows.forEach { group ->
                                Text(
                                    text = group.joinToString("  "),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                            Text(
                                text = "Compare these 60 digits with $peerName in person or on a call to verify end-to-end encryption.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Your safety number will appear once $peerName opens this conversation on an updated version of NEXO.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
