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

@Serializable
data class NexoProfileNote(
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("note_text")
    val noteText: String = "",
    val visibility: String = "friends",
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("expires_at")
    val expiresAt: String? = null
)

@Serializable
data class NexoProfileLink(
    val id: String = "",
    @SerialName("user_id")
    val userId: String? = null,
    val platform: String = "Website",
    val label: String = "",
    val url: String = "",
    val visibility: String = "friends",
    @SerialName("sort_order")
    val sortOrder: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class NexoProfileExperienceItem(
    val id: String = "",
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("entry_type")
    val entryType: String = "work",
    val organization: String = "",
    @SerialName("role_or_degree")
    val roleOrDegree: String? = null,
    val subtitle: String? = null,
    @SerialName("is_current")
    val isCurrent: Boolean = false,
    val visibility: String = "friends",
    @SerialName("sort_order")
    val sortOrder: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class NexoProfilePreferences(
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("pro_mode_enabled")
    val proModeEnabled: Boolean = false,
    @SerialName("verified_badge_visible")
    val verifiedBadgeVisible: Boolean = true,
    @SerialName("action_button_label")
    val actionButtonLabel: String = "",
    @SerialName("action_button_url")
    val actionButtonUrl: String? = null,
    @SerialName("camera_roll_suggestions_enabled")
    val cameraRollSuggestionsEnabled: Boolean = true,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class NexoProfileExtendedDetails(
    val note: NexoProfileNote? = null,
    val links: List<NexoProfileLink> = emptyList(),
    @SerialName("experience_items")
    val experienceItems: List<NexoProfileExperienceItem> = emptyList(),
    val preferences: NexoProfilePreferences = NexoProfilePreferences()
)

@Serializable
data class NexoProfileArchivedPost(
    @SerialName("post_id")
    val postId: String,
    val content: String = "",
    val visibility: String = "friends",
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("updated_at")
    val updatedAt: String = ""
)

@Serializable
data class NexoStoryArchiveItem(
    @SerialName("story_id")
    val storyId: String,
    @SerialName("story_type")
    val storyType: String = "text",
    val caption: String = "",
    @SerialName("media_path")
    val mediaPath: String? = null,
    @SerialName("mime_type")
    val mimeType: String? = null,
    val visibility: String = "friends",
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("expires_at")
    val expiresAt: String = "",
    @kotlinx.serialization.Transient
    val signedUrl: String? = null
)

@Serializable
data class NexoProfileFamilyMember(
    val name: String = "",
    val relation: String = "Family"
)

@Serializable
data class NexoProfileAboutDetails(
    @SerialName("user_id")
    val userId: String? = null,
    val category: String = "",
    @SerialName("pinned_detail_keys")
    val pinnedDetailKeys: List<String> = emptyList(),
    @SerialName("city_visibility")
    val cityVisibility: String = "public",
    @SerialName("hometown_visibility")
    val hometownVisibility: String = "public",
    @SerialName("relationship_status")
    val relationshipStatus: String = "",
    @SerialName("relationship_partner")
    val relationshipPartner: String = "",
    @SerialName("relationship_visibility")
    val relationshipVisibility: String = "friends",
    @SerialName("family_members")
    val familyMembers: List<NexoProfileFamilyMember> = emptyList(),
    @SerialName("family_visibility")
    val familyVisibility: String = "friends",
    @SerialName("gender_visibility")
    val genderVisibility: String = "only_me",
    val languages: List<String> = emptyList(),
    @SerialName("languages_visibility")
    val languagesVisibility: String = "only_me",
    val hobbies: List<String> = emptyList(),
    @SerialName("hobbies_visibility")
    val hobbiesVisibility: String = "public",
    @SerialName("interests_music")
    val interestsMusic: String = "",
    @SerialName("interests_tv")
    val interestsTv: String = "",
    @SerialName("interests_movies")
    val interestsMovies: String = "",
    @SerialName("interests_games")
    val interestsGames: String = "",
    @SerialName("interests_sports")
    val interestsSports: String = "",
    @SerialName("places_lived")
    val placesLived: String = "",
    @SerialName("contact_email")
    val contactEmail: String = "",
    @SerialName("contact_email_visibility")
    val contactEmailVisibility: String = "only_me",
    @SerialName("phone_visibility")
    val phoneVisibility: String = "only_me",
    @SerialName("promo_offer_title")
    val promoOfferTitle: String = "",
    @SerialName("promo_offer_url")
    val promoOfferUrl: String? = null,
    @SerialName("social_handles_visibility")
    val socialHandlesVisibility: String = "friends"
)

