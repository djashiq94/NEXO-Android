package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoSecurityPolicyTest {
    @Test
    fun accountsWithoutEnrolledMfaDoNotGetAnMfaChallenge() {
        assertFalse(requiresMfaChallenge(currentIsAal2 = false, nextIsAal2 = false))
    }

    @Test
    fun aal1SessionWithVerifiedFactorMustCompleteMfa() {
        assertTrue(requiresMfaChallenge(currentIsAal2 = false, nextIsAal2 = true))
    }

    @Test
    fun aal2SessionIsNotChallengedAgain() {
        assertFalse(requiresMfaChallenge(currentIsAal2 = true, nextIsAal2 = true))
    }

    @Test
    fun unexpectedNextLevelDoesNotRequireMfa() {
        assertFalse(requiresMfaChallenge(currentIsAal2 = true, nextIsAal2 = false))
    }
}
