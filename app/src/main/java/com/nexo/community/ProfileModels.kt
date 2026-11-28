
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
    val allowUsernameDiscovery: Boolean = true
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
data class NexoProfilePrivacyUpdate(
    @SerialName("profile_visibility")
    val profileVisibility: String,
    @SerialName("dob_visibility")
    val dobVisibility: String,
    @SerialName("friend_list_visibility")
    val friendListVisibility: String,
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
    val allowUsernameDiscovery: Boolean
)
