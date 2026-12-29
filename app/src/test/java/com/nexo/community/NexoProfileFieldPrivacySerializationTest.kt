package com.nexo.community

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoProfileFieldPrivacySerializationTest {
    @Test
    fun privacyUpdateAlwaysSendsWorkplaceAndEducationAudienceValues() {
        val encoded = Json.encodeToString(
            NexoProfilePrivacyUpdate(
                profileVisibility = "friends",
                dobVisibility = "only_me",
                friendListVisibility = "friends",
                workplaceVisibility = "only_me",
                educationVisibility = "friends",
                onlineStatusVisibility = "friends",
                lastActiveVisibility = "friends",
                friendRequestPermission = "friends_of_friends",
                followingPermission = "everyone",
                allowNameDiscovery = false,
                allowUsernameDiscovery = false,
                profileLocked = false
            )
        )

        assertTrue(encoded.contains("\"workplace_visibility\":\"only_me\""))
        assertTrue(encoded.contains("\"education_visibility\":\"friends\""))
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
