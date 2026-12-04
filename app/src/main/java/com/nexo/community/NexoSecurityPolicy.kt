package com.nexo.community

/**
 * A session requires an authenticator challenge only when Supabase reports
 * that AAL2 is the next attainable level and the current session is below AAL2.
 *
 * Kept free of SDK/network dependencies so the security gate can be unit tested.
 */
internal fun requiresMfaChallenge(
    currentIsAal2: Boolean,
    nextIsAal2: Boolean
): Boolean = nextIsAal2 && !currentIsAal2
