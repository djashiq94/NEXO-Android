
package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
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

// Friends & Follow RPC parameters

@Serializable
private data class SendFriendRequestParams(
    @SerialName("p_receiver_id")
    val receiverId: String
)

@Serializable
private data class RespondFriendRequestParams(
    @SerialName("p_request_id")
    val requestId: String,

    @SerialName("p_decision")
    val decision: String
)

@Serializable
private data class CancelFriendRequestParams(
    @SerialName("p_request_id")
    val requestId: String
)

@Serializable
private data class FollowUserParams(
    @SerialName("p_following_id")
    val followingId: String
)

@Serializable
private data class UnfollowUserParams(
    @SerialName("p_following_id")
    val followingId: String
)

@Serializable
private data class RelationshipStatusParams(
    @SerialName("p_other_user_id")
    val otherUserId: String
)

object ProfileRepository {

    private const val PHOTO_BUCKET = "nexo-profile-media"

    private fun requireUserId(): String {
        return NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "You must be logged in to access your profile."
            )
    }

    // --------------------------------------------------
    // PROFILE
    // --------------------------------------------------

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

    // --------------------------------------------------
    // SAVE PROFILE
    // --------------------------------------------------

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

    // --------------------------------------------------
    // PROFILE PHOTO
    // --------------------------------------------------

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
                data = jpegBytes
            ) {
                upsert = true
            }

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

    // --------------------------------------------------
    // COVER PHOTO
    // --------------------------------------------------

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
                data = jpegBytes
            ) {
                upsert = true
            }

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

    // --------------------------------------------------
    // SIGNED PHOTO URL
    // --------------------------------------------------

    suspend fun getPhotoSignedUrl(
        path: String
    ): String {
        val userId = requireUserId()

        require(path.startsWith("$userId/")) {
            "You cannot access another member's private photo."
        }

        return NexoSupabase.client.storage
            .from(PHOTO_BUCKET)
            .createSignedUrl(
                path = path,
                expiresIn = 60.minutes
            )
    }

    // --------------------------------------------------
    // FRIEND REQUESTS
    // --------------------------------------------------

    suspend fun sendFriendRequest(
        receiverId: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(receiverId.isNotBlank()) {
            "Invalid member ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_send_friend_request",
                parameters = SendFriendRequestParams(receiverId)
            )
            .decodeSingle<NexoRelationshipActionResult>()
    }

    suspend fun acceptFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "accept"
        )
    }

    suspend fun rejectFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "reject"
        )
    }

    suspend fun respondFriendRequest(
        requestId: String,
        decision: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(requestId.isNotBlank()) {
            "Invalid friend request ID."
        }

        require(
            decision == "accept" || decision == "reject"
        ) {
            "Invalid friend request decision."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_respond_friend_request",
                parameters = RespondFriendRequestParams(
                    requestId = requestId,
                    decision = decision
                )
            )
            .decodeSingle<NexoRelationshipActionResult>()
    }

    suspend fun cancelFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(requestId.isNotBlank()) {
            "Invalid friend request ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_cancel_friend_request",
                parameters = CancelFriendRequestParams(requestId)
            )
            .decodeSingle<NexoRelationshipActionResult>()
    }

    // --------------------------------------------------
    // FOLLOW / UNFOLLOW
    // --------------------------------------------------

    suspend fun followUser(
        followingId: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(followingId.isNotBlank()) {
            "Invalid member ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_follow_user",
                parameters = FollowUserParams(followingId)
            )
            .decodeSingle<NexoRelationshipActionResult>()
    }

    suspend fun unfollowUser(
        followingId: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(followingId.isNotBlank()) {
            "Invalid member ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_unfollow_user",
                parameters = UnfollowUserParams(followingId)
            )
            .decodeSingle<NexoRelationshipActionResult>()
    }

    // --------------------------------------------------
    // RELATIONSHIP STATUS
    // --------------------------------------------------

    suspend fun getRelationshipStatus(
        otherUserId: String
    ): NexoRelationshipStatus {
        requireUserId()

        require(otherUserId.isNotBlank()) {
            "Invalid member ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_get_relationship_status",
                parameters = RelationshipStatusParams(otherUserId)
            )
            .decodeSingle<NexoRelationshipStatus>()
    }
}
