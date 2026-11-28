
package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.minutes

@Serializable
private data class ProfilePhotoPathUpdate(
    @SerialName("profile_photo_url")
    val profilePhotoUrl: String
)

@Serializable
private data class CoverPhotoPathUpdate(
    @SerialName("cover_photo_url")
    val coverPhotoUrl: String
)

object ProfileRepository {

    private const val PHOTO_BUCKET = "nexo-profile-media"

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

    // Upload a profile photo.
    // The supplied image must already be converted to JPEG.
    suspend fun uploadProfilePhoto(
        jpegBytes: ByteArray
    ): String {
        val userId = requireUserId()

        require(jpegBytes.isNotEmpty()) {
            "The selected profile photo is empty."
        }

        val path = "$userId/profile/profile.jpg"

        NexoSupabase.client.storage
            .from(PHOTO_BUCKET)
            .upload(
                path = path,
                data = jpegBytes,
                upsert = true
            )

        NexoSupabase.client
            .from("profiles")
            .update(
                ProfilePhotoPathUpdate(
                    profilePhotoUrl = path
                )
            ) {
                filter {
                    eq("id", userId)
                }
            }

        return path
    }

    // Upload a cover photo.
    // The supplied image must already be converted to JPEG.
    suspend fun uploadCoverPhoto(
        jpegBytes: ByteArray
    ): String {
        val userId = requireUserId()

        require(jpegBytes.isNotEmpty()) {
            "The selected cover photo is empty."
        }

        val path = "$userId/cover/cover.jpg"

        NexoSupabase.client.storage
            .from(PHOTO_BUCKET)
            .upload(
                path = path,
                data = jpegBytes,
                upsert = true
            )

        NexoSupabase.client
            .from("profiles")
            .update(
                CoverPhotoPathUpdate(
                    coverPhotoUrl = path
                )
            ) {
                filter {
                    eq("id", userId)
                }
            }

        return path
    }

    // Generate a temporary viewing URL for a private photo.
    suspend fun getPhotoSignedUrl(
        path: String
    ): String {
        requireUserId()

        require(path.startsWith("${requireUserId()}/")) {
            "You cannot access another member's private photo."
        }

        return NexoSupabase.client.storage
            .from(PHOTO_BUCKET)
            .createSignedUrl(
                path = path,
                expiresIn = 60.minutes
            )
    }
}
