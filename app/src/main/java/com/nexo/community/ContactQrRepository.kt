package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * QR contact codes are revocable public lookup handles. They are not login tokens,
 * and resolving them never returns profile data directly.
 */
object ContactQrRepository {

    private val codePattern =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    private fun requireSignedIn() {
        check(!MessagingRepository.currentUserId().isNullOrBlank()) {
            "Please sign in to use NEXO contact codes."
        }
    }

    suspend fun getOrCreateCode(): String {
        requireSignedIn()
        return NexoSupabase.client.postgrest
            .rpc(function = "nexo_contact_qr_get_or_create")
            .decodeAs<String>()
    }

    suspend fun rotateCode(): String {
        requireSignedIn()
        return NexoSupabase.client.postgrest
            .rpc(function = "nexo_contact_qr_rotate")
            .decodeAs<String>()
    }

    suspend fun revokeCode(): Boolean {
        requireSignedIn()
        return NexoSupabase.client.postgrest
            .rpc(function = "nexo_contact_qr_revoke")
            .decodeAs<Boolean>()
    }

    suspend fun resolveCode(contactCode: String): String {
        requireSignedIn()
        val normalized = contactCode.trim()
        require(codePattern.matches(normalized)) {
            "Enter a valid NEXO contact code."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_contact_qr_resolve",
                parameters = buildJsonObject {
                    put("p_contact_code", normalized)
                }
            )
            .decodeAs<String>()
    }
}
