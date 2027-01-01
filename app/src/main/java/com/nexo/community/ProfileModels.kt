package com.nexo.community

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NexoProfile(
    val id: String,
    @SerialName("member_id")
    val memberId: Long,
    val username: String,
    @SerialName("first_name")
    val firstName: String,
    @SerialName("last_name")
    val lastName: String,
    @SerialName("profile_photo_url")
    val profilePhotoUrl: String? = null,
    @SerialName("cover_photo_url")
    val coverPhotoUrl: String? = null,
    val bio: String? = null,
    val city: String? = null,
    val hometown: String? = null,
    @SerialName("account_status")
    val accountStatus: String = "active",
    @SerialName("email_verified")
    val emailVerified: Boolean = false,
    @SerialName("phone_verified")
    val phoneVerified: Boolean = false
)

@Serializable
data class NexoPrivateInfo(
    @SerialName("user_id")
    val userId: String,
    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,
    val gender: String? = null,
    val education: String? = null,
    val workplace: String? = null,
    @SerialName("mobile_number")
    val mobileNumber: String? = null
)

internal fun emptyNexoPrivateInfo(userId: String): NexoPrivateInfo =
    NexoPrivateInfo(userId = userId)

@Serializable
data class NexoProfilePrivacy(
    @SerialName("user_id")
    val userId: String,
    @SerialName("profile_visibility")
    val profileVisibility: String = "friends",
    @SerialName("dob_visibility")
    val dobVisibility: String = "only_me",
    @SerialName("friend_list_visibility")
    val friendListVisibility: String = "friends",
    @SerialName("workplace_visibility")
    val workplaceVisibility: String? = "only_me",
    @SerialName("education_visibility")
    val educationVisibility: String? = "only_me",
    @SerialName("online_status_visibility")
    val onlineStatusVisibility: String = "friends",
    @SerialName("last_active_visibility")
    val lastActiveVisibility: String = "friends",
    @SerialName("friend_request_permission")
    val friendRequestPermission: String = "friends_of_friends",
    @SerialName("following_permission")
    val followingPermission: String = "everyone",
    @SerialName("allow_name_discovery")
    val allowNameDiscovery: Boolean = true,
    @SerialName("allow_username_discovery")
    val allowUsernameDiscovery: Boolean = true,
    @SerialName("profile_locked")
    val profileLocked: Boolean = false,
    @SerialName("default_post_visibility")
    val defaultPostVisibility: String = "friends",
    @SerialName("default_story_visibility")
    val defaultStoryVisibility: String = "friends",
    @SerialName("who_can_post_on_profile")
    val whoCanPostOnProfile: String = "friends",
    @SerialName("who_can_tag_me")
    val whoCanTagMe: String = "friends",
    @SerialName("review_profile_posts_before_appearing")
    val reviewProfilePostsBeforeAppearing: Boolean = true,
    @SerialName("review_tags_before_appearing")
    val reviewTagsBeforeAppearing: Boolean = true
)

internal fun defaultNexoProfilePrivacy(userId: String): NexoProfilePrivacy =
    NexoProfilePrivacy(
        userId = userId,
        allowNameDiscovery = false,
        allowUsernameDiscovery = false,
        workplaceVisibility = "only_me",
        educationVisibility = "only_me"
    )

@Serializable
data class NexoProfileUpdate(
    @SerialName("first_name")
    val firstName: String,
    @SerialName("last_name")
    val lastName: String,
    val username: String,
    val bio: String? = null,
    val city: String? = null,
    val hometown: String? = null
)

@Serializable
data class NexoPrivateInfoUpdate(
    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,
    val gender: String? = null,
    val education: String? = null,
    val workplace: String? = null,
    @SerialName("mobile_number")
    val mobileNumber: String? = null
)

@Serializable
data class NexoPrivateProfileDetailsUpdate(
    val education: String?,
    val workplace: String?
)

@Serializable
data class NexoProfilePrivacyUpdate(
    // Aligned with all 18 user-editable columns deployed on public.profile_privacy.
    // Keep all properties without default values so kotlinx.serialization always
    // emits every column even when reverting to a default choice.
    @SerialName("profile_visibility")
    val profileVisibility: String,
    @SerialName("dob_visibility")
    val dobVisibility: String,
    @SerialName("friend_list_visibility")
    val friendListVisibility: String,
    @SerialName("workplace_visibility")
    val workplaceVisibility: String?,
    @SerialName("education_visibility")
    val educationVisibility: String?,
    @SerialName("online_status_visibility")
    val onlineStatusVisibility: String,
    @SerialName("last_active_visibility")
    val lastActiveVisibility: String,
    @SerialName("friend_request_permission")
    val friendRequestPermission: String,
    @SerialName("following_permission")
    val followingPermission: String,
    @SerialName("allow_name_discovery")
    val allowNameDiscovery: Boolean,
    @SerialName("allow_username_discovery")
    val allowUsernameDiscovery: Boolean,
    @SerialName("profile_locked")
    val profileLocked: Boolean,
    @SerialName("default_post_visibility")
    val defaultPostVisibility: String,
    @SerialName("default_story_visibility")
    val defaultStoryVisibility: String,
    @SerialName("who_can_post_on_profile")
    val whoCanPostOnProfile: String,
    @SerialName("who_can_tag_me")
    val whoCanTagMe: String,
    @SerialName("review_profile_posts_before_appearing")
    val reviewProfilePostsBeforeAppearing: Boolean,
    @SerialName("review_tags_before_appearing")
    val reviewTagsBeforeAppearing: Boolean
)

// =====================================================
// FRIEND REQUEST MODELS
// =====================================================

@Serializable
data class NexoFriendRequest(
    val id: String,
    @SerialName("sender_id")
    val senderId: String,
    @SerialName("receiver_id")
    val receiverId: String,
    val status: String = "pending",
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("responded_at")
    val respondedAt: String? = null
)

// =====================================================
// FRIENDSHIP MODEL
// =====================================================

@Serializable
data class NexoFriendship(
    val id: String,
    @SerialName("user_one_id")
    val userOneId: String,
    @SerialName("user_two_id")
    val userTwoId: String,
    @SerialName("created_at")
    val createdAt: String? = null
)

// =====================================================
// FOLLOW MODEL
// =====================================================

@Serializable
data class NexoFollow(
    val id: String,
    @SerialName("follower_id")
    val followerId: String,
    @SerialName("following_id")
    val followingId: String,
    @SerialName("created_at")
    val createdAt: String? = null
)

// =====================================================
// RELATIONSHIP STATUS
// =====================================================

@Serializable
data class NexoRelationshipStatus(
    val success: Boolean = true,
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
    val status: String? = null
)

// =====================================================
// FRIEND REQUEST ACTION RESULT
// =====================================================

@Serializable
data class NexoRelationshipActionResult(
    val success: Boolean,
    val status: String,
    @SerialName("request_id")
    val requestId: String? = null
)

// =====================================================
// INCOMING FRIEND REQUEST
// =====================================================

@Serializable
data class NexoIncomingFriendRequest(
    @SerialName("request_id")
    val requestId: String,

    @SerialName("sender_user_id")
    val senderUserId: String,

    @SerialName("sender_member_id")
    val senderMemberId: Long,

    val username: String? = null,

    @SerialName("first_name")
    val firstName: String? = null,

    @SerialName("last_name")
    val lastName: String? = null,

    @SerialName("profile_photo_url")
    val profilePhotoUrl: String? = null,

    val bio: String? = null,
    val city: String? = null,

    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class NexoProfileCounts(
    @SerialName("friends_count")
    val friendsCount: Long = 0,
    @SerialName("followers_count")
    val followersCount: Long = 0,
    @SerialName("following_count")
    val followingCount: Long = 0
)
