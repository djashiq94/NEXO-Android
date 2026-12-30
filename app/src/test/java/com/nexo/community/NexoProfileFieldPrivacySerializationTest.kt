package com.nexo.community

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoProfileFieldPrivacySerializationTest {
    @Test
    fun privacyUpdateSerializesOnlyColumnsPresentInDeployedProfilePrivacySchema() {
        val encoded = Json.encodeToString(
            NexoProfilePrivacyUpdate(
                profileVisibility = "friends",
                dobVisibility = "only_me",
                friendListVisibility = "only_me",
                onlineStatusVisibility = "friends",
                lastActiveVisibility = "friends",
                friendRequestPermission = "friends_of_friends",
                followingPermission = "everyone",
                allowNameDiscovery = false,
                allowUsernameDiscovery = false,
                profileLocked = false
            )
        )

        val json = Json.parseToJsonElement(encoded).jsonObject
        assertEquals(setOf(
            "profile_visibility",
            "dob_visibility",
            "friend_list_visibility",
            "online_status_visibility",
            "last_active_visibility",
            "friend_request_permission",
            "following_permission",
            "allow_name_discovery",
            "allow_username_discovery",
            "profile_locked"
        ), json.keys)
        assertTrue(json.keys.none { it in setOf(
            "workplace_visibility",
            "education_visibility",
            "default_post_visibility",
            "default_story_visibility",
            "who_can_post_on_profile",
            "who_can_tag_me",
            "review_profile_posts_before_appearing",
            "review_tags_before_appearing"
        ) })
    }

    @Test
    fun clearingPrivateDetailsSerializesExplicitNulls() {
        val encoded = Json.encodeToString(
            NexoPrivateProfileDetailsUpdate(
                education = null,
                workplace = null
            )
        )

        assertTrue(encoded.contains("\"education\":null"))
        assertTrue(encoded.contains("\"workplace\":null"))
    }
}
