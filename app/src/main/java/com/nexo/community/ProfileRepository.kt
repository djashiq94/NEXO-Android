
package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from

object ProfileRepository {

    private fun requireUserId(): String {
        return NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "You must be logged in to access your profile."
            )
    }

    // Load the authenticated member's profile
    suspend fun loadCurrentProfile(): NexoProfile {
        val userId = requireUserId()

        return NexoSupabase.client
            .from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle<NexoProfile>()
    }

    // Load the authenticated member's private information
    suspend fun loadPrivateInfo(): NexoPrivateInfo {
        val userId = requireUserId()

        return NexoSupabase.client
            .from("member_private")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeSingle<NexoPrivateInfo>()
    }

    // Load the authenticated member's privacy settings
    suspend fun loadPrivacySettings(): NexoProfilePrivacy {
        val userId = requireUserId()

        return NexoSupabase.client
            .from("profile_privacy")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeSingle<NexoProfilePrivacy>()
    }

    // Update editable profile information
    suspend fun saveProfile(
        update: NexoProfileUpdate
    ): NexoProfile {
        val userId = requireUserId()

        NexoSupabase.client
            .from("profiles")
            .update(update) {
                filter {
                    eq("id", userId)
                }
            }

        return loadCurrentProfile()
    }

    // Update private member information
    suspend fun savePrivateInfo(
        update: NexoPrivateInfoUpdate
    ): NexoPrivateInfo {
        val userId = requireUserId()

        NexoSupabase.client
            .from("member_private")
            .update(update) {
                filter {
                    eq("user_id", userId)
                }
            }

        return loadPrivateInfo()
    }

    // Update profile privacy settings
    suspend fun savePrivacySettings(
        update: NexoProfilePrivacyUpdate
    ): NexoProfilePrivacy {
        val userId = requireUserId()

        NexoSupabase.client
            .from("profile_privacy")
            .update(update) {
                filter {
                    eq("user_id", userId)
                }
            }

        return loadPrivacySettings()
    }
}
