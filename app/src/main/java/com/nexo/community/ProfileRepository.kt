
package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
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

@Serializable
private data class OutgoingFriendRequestIdResponse(
    @SerialName("request_id")
    val requestId: String
)

/**
 * Privacy-filtered profile information returned by:
 * public.nexo_get_member_profile(p_member_user_id)
 */
@Serializable
data class NexoOtherMemberProfile(
    @SerialName("user_id")
    val userId: String,

    @SerialName("member_id")
    val memberId: Long,

    val username: String? = null,

    @SerialName("first_name")
    val firstName: String? = null,

    @SerialName("last_name")
    val lastName: String? = null,

    @SerialName("profile_photo_url")
    val profilePhotoUrl: String? = null,

    @SerialName("cover_photo_url")
    val coverPhotoUrl: String? = null,

    val bio: String? = null,
    val city: String? = null,
    val hometown: String? = null,
    val workplace: String? = null,
    val education: String? = null,

    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,

    @SerialName("is_friend")
    val isFriend: Boolean = false,

    @SerialName("is_following")
    val isFollowing: Boolean = false,

    @SerialName("is_followed_by")
    val isFollowedBy: Boolean = false,

    @SerialName("outgoing_request_pending")
    val outgoingRequestPending: Boolean = false,

    @SerialName("incoming_request_pending")
    val incomingRequestPending: Boolean = false,

    @SerialName("friends_count")
    val friendsCount: Long? = null,

    @SerialName("followers_count")
    val followersCount: Long? = null,

    @SerialName("following_count")
    val followingCount: Long? = null,

    @SerialName("can_view_profile_details")
    val canViewProfileDetails: Boolean = false,

    @SerialName("can_view_friend_list")
    val canViewFriendList: Boolean = false
)


@Serializable
data class NexoBlockedMember(
    @SerialName("blocked_user_id") val blockedUserId: String,
    val username: String? = null,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    @SerialName("blocked_at") val blockedAt: String? = null
)

@Serializable
data class NexoRestrictedMember(
    @SerialName("restricted_user_id") val restrictedUserId: String,
    val username: String? = null,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    @SerialName("restricted_at") val restrictedAt: String? = null
)

object ProfileRepository {

    private const val PHOTO_BUCKET = "nexo-profile-media"

    private fun requireUserId(): String {
        return NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "You must be logged in to access your profile."
            )
    }

    // =====================================================
    // CURRENT MEMBER PROFILE
    // =====================================================

    suspend fun loadMyProfileCounts(): NexoProfileCounts {
        requireUserId()
        return NexoSupabase.client.postgrest
            .rpc(function = "nexo_get_my_profile_counts")
            .decodeList<NexoProfileCounts>()
            .singleOrNull()
            ?: throw IllegalStateException("Profile totals are unavailable.")
    }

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

    // =====================================================
    // OTHER MEMBER PROFILE
    // =====================================================

    suspend fun loadOtherMemberProfile(
        memberUserId: String
    ): NexoOtherMemberProfile {
        val currentUserId = requireUserId()

        require(memberUserId.isNotBlank()) {
            "Invalid member ID."
        }

        require(memberUserId != currentUserId) {
            "Use loadCurrentProfile() to load your own profile."
        }

        val profiles = NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_get_member_profile_v2",
                parameters = buildJsonObject {
                    put("p_member_user_id", memberUserId)
                }
            )
            .decodeList<NexoOtherMemberProfile>()

        return profiles.singleOrNull()
            ?: throw IllegalStateException(
                "This member's profile is unavailable."
            )
    }

    suspend fun loadMyProfilePreview(
        viewerUserId: String? = null
    ): NexoOtherMemberProfile {
        val ownerUserId = requireUserId()

        require(viewerUserId != ownerUserId) {
            "Choose another member or the public audience for preview."
        }

        val profiles = NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_get_my_profile_preview_v2",
                parameters = buildJsonObject {
                    put(
                        "p_viewer_user_id",
                        viewerUserId?.let { JsonPrimitive(it) } ?: JsonNull
                    )
                }
            )
            .decodeList<NexoOtherMemberProfile>()

        return profiles.singleOrNull()
            ?: throw IllegalStateException("Your profile preview is unavailable.")
    }

    // =====================================================
    // PRIVATE INFORMATION
    // =====================================================

    suspend fun loadPrivateInfo(): NexoPrivateInfo {
        val userId = requireUserId()

        return loadPrivateInfoOrNull(userId)
            ?: emptyNexoPrivateInfo(userId)
    }

    private suspend fun loadPrivateInfoOrNull(
        userId: String
    ): NexoPrivateInfo? {
        return NexoSupabase.client
            .from("member_private")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<NexoPrivateInfo>()
            .singleOrNull()
    }

    // =====================================================
    // PRIVACY SETTINGS
    // =====================================================

    suspend fun loadPrivacySettings(): NexoProfilePrivacy {
        val userId = requireUserId()

        return loadPrivacySettingsOrNull(userId)
            ?: defaultNexoProfilePrivacy(userId)
    }

    private suspend fun loadPrivacySettingsOrNull(
        userId: String
    ): NexoProfilePrivacy? {
        return NexoSupabase.client
            .from("profile_privacy")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<NexoProfilePrivacy>()
            .singleOrNull()
    }

    // =====================================================
    // SAVE PROFILE
    // =====================================================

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

    suspend fun savePrivateProfileDetails(
        education: String?,
        workplace: String?
    ): NexoPrivateInfo {
        val userId = requireUserId()

        NexoSupabase.client
            .from("member_private")
            .update(
                NexoPrivateProfileDetailsUpdate(
                    education = education,
                    workplace = workplace
                )
            ) {
                filter {
                    eq("user_id", userId)
                }
            }

        return loadPrivateInfoOrNull(userId)
            ?: throw IllegalStateException(
                "Your private profile details are not initialized yet. Please refresh your profile and try again."
            )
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

        return loadPrivateInfoOrNull(userId)
            ?: throw IllegalStateException(
                "Your private profile details are not initialized yet. Please retry after your account profile is refreshed."
            )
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

        return loadPrivacySettingsOrNull(userId)
            ?: throw IllegalStateException(
                "Your profile privacy settings are not initialized yet. Please refresh your profile and try again."
            )
    }

    // =====================================================
    // PROFILE PHOTO UPLOAD
    // =====================================================

    suspend fun uploadProfilePhoto(
        jpegBytes: ByteArray
    ): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")

        require(jpegBytes.isNotEmpty()) {
            "The selected profile photo is empty."
        }

        val path = "$userId/profile/profile.jpg"

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }

        client.storage
            .from(PHOTO_BUCKET)
            .upload(
                path = path,
                data = jpegBytes
            ) {
                upsert = true
            }

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }

        client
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

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        val savedProfile = loadCurrentProfile()
        check(savedProfile.profilePhotoUrl == path) {
            "The profile photo uploaded, but its profile link was not saved. Please retry."
        }

        return path
    }

    // =====================================================
    // COVER PHOTO UPLOAD
    // =====================================================

    suspend fun uploadCoverPhoto(
        jpegBytes: ByteArray
    ): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")

        require(jpegBytes.isNotEmpty()) {
            "The selected cover photo is empty."
        }

        val path = "$userId/cover/cover.jpg"

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }

        client.storage
            .from(PHOTO_BUCKET)
            .upload(
                path = path,
                data = jpegBytes
            ) {
                upsert = true
            }

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }

        client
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

        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        val savedProfile = loadCurrentProfile()
        check(savedProfile.coverPhotoUrl == path) {
            "The cover photo uploaded, but its profile link was not saved. Please retry."
        }

        return path
    }

    // =====================================================
    // OWN PHOTO SIGNED URL
    // =====================================================

    suspend fun getPhotoSignedUrl(
        path: String
    ): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")

        require(path.startsWith("$userId/")) {
            "You cannot access another member's private photo."
        }

        val signed = client.storage
            .from(PHOTO_BUCKET)
            .createSignedUrl(path = path, expiresIn = 60.minutes)
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return signed
    }

    // =====================================================
    // OTHER MEMBER PHOTO SIGNED URL
    // =====================================================

    suspend fun getOtherMemberPhotoSignedUrl(
        memberUserId: String,
        path: String
    ): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val currentUserId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")

        require(memberUserId.isNotBlank()) {
            "Invalid member ID."
        }

        require(memberUserId != currentUserId) {
            "Use getPhotoSignedUrl() for your own photos."
        }

        val allowedProfilePath =
            "$memberUserId/profile/profile.jpg"

        val allowedCoverPath =
            "$memberUserId/cover/cover.jpg"

        require(
            path == allowedProfilePath ||
                path == allowedCoverPath
        ) {
            "Invalid member photo path."
        }

        val signed = client.storage
            .from(PHOTO_BUCKET)
            .createSignedUrl(path = path, expiresIn = 60.minutes)
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, currentUserId)) {
            "The active account changed. Please retry."
        }
        return signed
    }

    // =====================================================
    // INCOMING FRIEND REQUESTS
    // =====================================================

    suspend fun loadIncomingFriendRequests():
        List<NexoIncomingFriendRequest> {

        requireUserId()

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_get_incoming_friend_requests"
            )
            .decodeList<NexoIncomingFriendRequest>()
    }

    // =====================================================
    // SEND FRIEND REQUEST
    // =====================================================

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
                parameters = buildJsonObject {
                    put("p_receiver_id", receiverId)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // ACCEPT / REJECT FRIEND REQUEST
    // =====================================================

    suspend fun acceptFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "accepted"
        )
    }

    suspend fun rejectFriendRequest(
        requestId: String
    ): NexoRelationshipActionResult {
        return respondFriendRequest(
            requestId = requestId,
            decision = "rejected"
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
            decision == "accepted" || decision == "rejected"
        ) {
            "Invalid friend request decision."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_respond_friend_request",
                parameters = buildJsonObject {
                    put("p_request_id", requestId)
                    put("p_decision", decision)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // GET OUTGOING FRIEND REQUEST ID
    // =====================================================

    suspend fun getOutgoingFriendRequestId(
        receiverId: String
    ): String? {
        val currentUserId = requireUserId()

        require(receiverId.isNotBlank()) {
            "Invalid member ID."
        }

        require(receiverId != currentUserId) {
            "Cannot retrieve a friend request for yourself."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_get_outgoing_friend_request",
                parameters = buildJsonObject {
                    put("p_receiver_id", receiverId)
                }
            )
            .decodeList<OutgoingFriendRequestIdResponse>()
            .firstOrNull()
            ?.requestId
    }

    // =====================================================
    // CANCEL FRIEND REQUEST
    // =====================================================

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
                parameters = buildJsonObject {
                    put("p_request_id", requestId)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // UNFRIEND USER
    // =====================================================

    suspend fun unfriendUser(
        otherUserId: String
    ): NexoRelationshipActionResult {
        requireUserId()

        require(otherUserId.isNotBlank()) {
            "Invalid member ID."
        }

        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_unfriend_user",
                parameters = buildJsonObject {
                    put("p_other_user_id", otherUserId)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // FOLLOW USER
    // =====================================================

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
                parameters = buildJsonObject {
                    put("p_following_id", followingId)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // UNFOLLOW USER
    // =====================================================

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
                parameters = buildJsonObject {
                    put("p_following_id", followingId)
                }
            )
            .decodeAs<NexoRelationshipActionResult>()
    }

    // =====================================================
    // GET RELATIONSHIP STATUS
    // =====================================================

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
                parameters = buildJsonObject {
                    put("p_other_user_id", otherUserId)
                }
            )
            .decodeAs<NexoRelationshipStatus>()
    }

    // =====================================================
    // BLOCKED MEMBERS
    // =====================================================

    suspend fun isUserBlockedByMe(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_is_user_blocked_by_me",
                parameters = buildJsonObject { put("p_other_user_id", otherUserId) }
            )
            .decodeAs<Boolean>()
    }

    suspend fun blockUser(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_block_user",
                parameters = buildJsonObject { put("p_blocked_user_id", otherUserId) }
            )
            .decodeAs<Boolean>()
    }

    suspend fun unblockUser(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest
            .rpc(
                function = "nexo_unblock_user",
                parameters = buildJsonObject { put("p_blocked_user_id", otherUserId) }
            )
            .decodeAs<Boolean>()
    }

    suspend fun loadBlockedUsers(): List<NexoBlockedMember> {
        requireUserId()
        return NexoSupabase.client.postgrest
            .rpc(function = "nexo_get_blocked_users")
            .decodeList<NexoBlockedMember>()
    }

    // RESTRICTED MEMBERS
    suspend fun isUserRestrictedByMe(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_is_user_restricted_by_me",
            parameters = buildJsonObject { put("p_other_user_id", otherUserId) }
        ).decodeAs<Boolean>()
    }

    suspend fun restrictUser(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_restrict_user",
            parameters = buildJsonObject { put("p_restricted_user_id", otherUserId) }
        ).decodeAs<Boolean>()
    }

    suspend fun unrestrictUser(otherUserId: String): Boolean {
        requireUserId()
        require(otherUserId.isNotBlank()) { "Invalid member ID." }
        return NexoSupabase.client.postgrest.rpc(
            function = "nexo_unrestrict_user",
            parameters = buildJsonObject { put("p_restricted_user_id", otherUserId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadRestrictedUsers(): List<NexoRestrictedMember> {
        requireUserId()
        return NexoSupabase.client.postgrest.rpc(function = "nexo_get_restricted_users")
            .decodeList<NexoRestrictedMember>()
    }

    private suspend fun <T> extendedProfileResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    suspend fun loadExtendedProfileDetails(memberUserId: String): Result<NexoProfileExtendedDetails> =
        extendedProfileResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val viewerId = requireUserId()
            require(memberUserId.isNotBlank()) { "Member profile is unavailable." }
            val result = client.postgrest.rpc(
                function = "nexo_profile_get_extended_details",
                parameters = buildJsonObject {
                    put("p_member_user_id", memberUserId)
                }
            ).decodeAs<NexoProfileExtendedDetails>()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, viewerId)) {
                "The active account changed. Please retry."
            }
            result
        }

    suspend fun upsertProfileNote(
        noteText: String,
        visibility: String = "friends"
    ): Result<NexoProfileNote> = extendedProfileResult {
        requireUserId()
        val cleanNote = noteText.trim()
        require(cleanNote.length in 1..60) { "Note must be between 1 and 60 characters." }
        require(visibility in setOf("public", "friends", "followers", "only_me")) {
            "Choose a valid note audience."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_upsert_note",
            parameters = buildJsonObject {
                put("p_note_text", cleanNote)
                put("p_visibility", visibility)
            }
        ).decodeAs<NexoProfileNote>()
    }

    suspend fun clearProfileNote(): Result<Boolean> = extendedProfileResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(function = "nexo_profile_clear_note")
            .decodeAs<Boolean>()
    }

    suspend fun upsertProfileLink(
        id: String? = null,
        platform: String,
        label: String,
        url: String,
        visibility: String = "friends"
    ): Result<NexoProfileLink> = extendedProfileResult {
        requireUserId()
        val cleanPlatform = platform.trim()
        val cleanLabel = label.trim()
        val cleanUrl = validateHttpProfileUrl(url)
            ?: throw IllegalArgumentException("Enter a valid link URL starting with https:// or http://.")
        require(cleanPlatform.length in 1..40 && cleanLabel.length in 1..80) {
            "Link platform and label cannot be empty."
        }
        require(visibility in setOf("public", "friends", "only_me")) {
            "Choose a valid visibility option."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_upsert_link",
            parameters = buildJsonObject {
                if (id.isNullOrBlank()) put("p_id", kotlinx.serialization.json.JsonNull)
                else put("p_id", id)
                put("p_platform", cleanPlatform)
                put("p_label", cleanLabel)
                put("p_url", cleanUrl)
                put("p_visibility", visibility)
            }
        ).decodeAs<NexoProfileLink>()
    }

    suspend fun deleteProfileLink(id: String): Result<Boolean> = extendedProfileResult {
        requireUserId()
        require(id.isNotBlank()) { "Invalid link ID." }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_delete_link",
            parameters = buildJsonObject { put("p_id", id) }
        ).decodeAs<Boolean>()
    }

    suspend fun upsertProfileExperience(
        id: String? = null,
        entryType: String,
        organization: String,
        roleOrDegree: String? = null,
        subtitle: String? = null,
        isCurrent: Boolean = false,
        visibility: String = "friends"
    ): Result<NexoProfileExperienceItem> = extendedProfileResult {
        requireUserId()
        val cleanType = entryType.trim().lowercase()
        val cleanOrg = organization.trim()
        require(cleanType in setOf("work", "education", "high_school")) { "Choose Work, College, or High school." }
        require(cleanOrg.length in 1..120) { "Organization name must be 1 to 120 characters." }
        require(visibility in setOf("public", "friends", "only_me")) {
            "Choose a valid visibility option."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_upsert_experience",
            parameters = buildJsonObject {
                if (id.isNullOrBlank()) put("p_id", kotlinx.serialization.json.JsonNull)
                else put("p_id", id)
                put("p_entry_type", cleanType)
                put("p_organization", cleanOrg)
                roleOrDegree?.trim()?.takeIf { it.isNotEmpty() }?.let { put("p_role_or_degree", it) }
                    ?: put("p_role_or_degree", kotlinx.serialization.json.JsonNull)
                subtitle?.trim()?.takeIf { it.isNotEmpty() }?.let { put("p_subtitle", it) }
                    ?: put("p_subtitle", kotlinx.serialization.json.JsonNull)
                put("p_is_current", isCurrent)
                put("p_visibility", visibility)
            }
        ).decodeAs<NexoProfileExperienceItem>()
    }

    suspend fun deleteProfileExperience(id: String): Result<Boolean> = extendedProfileResult {
        requireUserId()
        require(id.isNotBlank()) { "Invalid experience ID." }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_delete_experience",
            parameters = buildJsonObject { put("p_id", id) }
        ).decodeAs<Boolean>()
    }

    suspend fun updateProfilePreferences(
        proModeEnabled: Boolean,
        verifiedBadgeVisible: Boolean,
        actionButtonLabel: String = "",
        actionButtonUrl: String? = null,
        cameraRollSuggestionsEnabled: Boolean = true
    ): Result<NexoProfilePreferences> = extendedProfileResult {
        requireUserId()
        val cleanLabel = actionButtonLabel.trim()
        require(cleanLabel.length <= 40) { "Action button label must be 40 characters or fewer." }
        val cleanUrl = actionButtonUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            validateHttpProfileUrl(raw)
                ?: throw IllegalArgumentException("Action button URL must start with https:// or http://.")
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_update_preferences",
            parameters = buildJsonObject {
                put("p_pro_mode_enabled", proModeEnabled)
                put("p_verified_badge_visible", verifiedBadgeVisible)
                put("p_action_button_label", cleanLabel)
                if (cleanUrl == null) put("p_action_button_url", kotlinx.serialization.json.JsonNull)
                else put("p_action_button_url", cleanUrl)
                put("p_camera_roll_suggestions_enabled", cameraRollSuggestionsEnabled)
            }
        ).decodeAs<NexoProfilePreferences>()
    }

    suspend fun setPostArchived(postId: String, archive: Boolean = true): Result<Boolean> =
        extendedProfileResult {
            requireUserId()
            require(postId.isNotBlank()) { "Invalid post." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_profile_archive_post",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_archive", archive)
                }
            ).decodeAs<Boolean>()
        }

    suspend fun loadArchivedPosts(
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoProfileArchivedPost>> = extendedProfileResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val viewerId = requireUserId()
        val rows = client.postgrest.rpc(
            function = "nexo_profile_get_archive",
            parameters = buildJsonObject {
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoProfileArchivedPost>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, viewerId)) {
            "The active account changed. Please retry."
        }
        rows
    }

    suspend fun loadMyStoriesArchive(
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoStoryArchiveItem>> = extendedProfileResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val viewerId = requireUserId()
        val rows = client.postgrest.rpc(
            function = "nexo_stories_my_archive",
            parameters = buildJsonObject {
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoStoryArchiveItem>()
        rows.map { item ->
            val signed = item.mediaPath?.takeIf { it.isNotBlank() }?.let { path ->
                try {
                    StoriesRepository.getSignedMediaUrl(path)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, viewerId)) {
                "The active account changed. Please retry."
            }
            item.copy(signedUrl = signed)
        }
    }

    suspend fun loadMyReelsFiltered(
        filter: String = "all",
        limit: Int = 20,
        offset: Int = 0
    ): Result<List<NexoShortVideoItem>> = extendedProfileResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val viewerId = requireUserId()
        val normalizedFilter = filter.trim().lowercase()
        require(normalizedFilter in setOf("all", "saved", "liked", "shared")) {
            "Invalid Reels filter."
        }
        val rows = client.postgrest.rpc(
            function = "nexo_posts_get_my_reels_filtered",
            parameters = buildJsonObject {
                put("p_filter", normalizedFilter)
                put("p_limit", limit.coerceIn(1, 30))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoShortVideoItem>()
        rows.map { item ->
            val signedVideo = if (item.videoStorageBucket == "nexo-post-media" && item.videoStoragePath.isNotBlank()) {
                try {
                    client.storage.from(item.videoStorageBucket).createSignedUrl(
                        item.videoStoragePath,
                        expiresIn = with(kotlin.time.Duration.Companion) { 60.minutes }
                    )
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            } else null
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, viewerId)) {
                "The active account changed. Please retry."
            }
            item.copy(videoSignedUrl = signedVideo)
        }
    }

    suspend fun loadTaggedPhotos(
        memberUserId: String,
        limit: Int = 60,
        offset: Int = 0
    ): Result<List<NexoPostAttachment>> = extendedProfileResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val viewerId = requireUserId()
        require(memberUserId.isNotBlank()) { "Member profile is unavailable." }
        val rows = client.postgrest.rpc(
            function = "nexo_posts_get_tagged_photos",
            parameters = buildJsonObject {
                put("p_member_user_id", memberUserId)
                put("p_limit", limit.coerceIn(1, 60))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoPostAttachment>()
        rows.map { attachment ->
            val signedUrl = if (attachment.storageBucket == "nexo-post-media" && attachment.storagePath.isNotBlank()) {
                try {
                    client.storage.from(attachment.storageBucket).createSignedUrl(
                        attachment.storagePath,
                        expiresIn = with(kotlin.time.Duration.Companion) { 60.minutes }
                    )
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            } else null
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, viewerId)) {
                "The active account changed. Please retry."
            }
            attachment.copy(signedUrl = signedUrl)
        }
    }

    suspend fun loadProfileAboutDetails(
        memberUserId: String? = null
    ): Result<NexoProfileAboutDetails> = extendedProfileResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_get_about_details",
            parameters = buildJsonObject {
                if (memberUserId.isNullOrBlank()) put("p_member_user_id", JsonNull)
                else put("p_member_user_id", memberUserId)
            }
        ).decodeAs<NexoProfileAboutDetails>()
    }

    suspend fun upsertProfileAboutDetails(
        details: NexoProfileAboutDetails
    ): Result<NexoProfileAboutDetails> = extendedProfileResult {
        requireUserId()
        val payload = Json { encodeDefaults = true }.encodeToJsonElement(details).jsonObject
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_profile_upsert_about_details",
            parameters = buildJsonObject {
                put("p_payload", payload)
            }
        ).decodeAs<NexoProfileAboutDetails>()
    }

}
