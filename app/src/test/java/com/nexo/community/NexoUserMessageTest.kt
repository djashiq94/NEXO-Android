package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoUserMessageTest {

    @Test
    fun authorizationFailuresExplainSessionAndTwoStepVerificationRecovery() {
        assertEquals(
            "NEXO couldn’t authorize this change. Refresh your sign-in session and complete any requested two-step verification, then try again.",
            nexoUserMessage("permission denied", "Unable to save privacy settings.")
        )
    }

    @Test
    fun missingPreviewRpcDoesNotExposeDatabaseDiagnostics() {
        val fallback =
            "We couldn’t load this profile preview. Your privacy settings remain in effect. Please try again later."

        assertEquals(
            fallback,
            nexoUserMessage(
                "PostgrestException: function nexo_get_my_profile_preview_v2 does not exist in schema cache",
                fallback
            )
        )
    }
}
