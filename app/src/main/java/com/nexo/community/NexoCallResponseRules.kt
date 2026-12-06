package com.nexo.community

/**
 * Validates the response envelope from the nexo-call-session Edge Function.
 *
 * A provider token must never override an explicit server rejection. Older
 * compatible start/join responses may omit the optional success flag, in
 * which case a non-empty participant token is still required.
 */
internal fun isNexoCallActionAccepted(
    action: String,
    serverSuccess: Boolean?,
    tokenPresent: Boolean
): Boolean {
    if (serverSuccess == false) return false

    return when (action) {
        "start", "join" -> tokenPresent
        "decline", "cancel", "end" -> serverSuccess == true
        else -> false
    }
}
