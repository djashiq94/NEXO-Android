package com.nexo.community

import java.util.Locale

/**
 * Converts backend/SDK exception text into a short, user-facing NEXO note.
 * Technical details should remain in logs/Crashlytics, never in the UI.
 */
internal fun nexoUserMessage(
    rawMessage: String?,
    fallback: String = "Something went wrong. Please try again."
): String {
    val raw = rawMessage.orEmpty().trim()
    if (raw.isBlank()) return fallback

    val normalized = raw.lowercase(Locale.ROOT)

    return when {
        normalized.contains("network") ||
            normalized.contains("unknownhost") ||
            normalized.contains("unable to resolve host") ||
            normalized.contains("connection") ||
            normalized.contains("connectexception") ||
            normalized.contains("socket") -> {
            "We couldn’t connect to NEXO. Please check your internet connection and try again."
        }

        normalized.contains("timeout") ||
            normalized.contains("timed out") -> {
            "The request took too long. Please try again."
        }

        normalized.contains("jwt") ||
            normalized.contains("token") ||
            normalized.contains("bearer") ||
            normalized.contains("authorization") ||
            normalized.contains("unauthorized") ||
            normalized.contains("forbidden") ||
            normalized.contains("permission denied") ||
            normalized.contains("row-level security") -> {
            "NEXO couldn’t authorize this change. Refresh your sign-in session and complete any requested two-step verification, then try again."
        }

        // Treat backend/SDK diagnostics before generic "not found" wording:
        // PostgREST schema-cache errors often contain "does not exist" but
        // must use the caller's safe fallback rather than a misleading result.
        normalized.contains("postgrest") ||
            normalized.contains("supabase") ||
            normalized.contains("http://") ||
            normalized.contains("https://") ||
            normalized.contains("sql") ||
            normalized.contains("database") ||
            normalized.contains("exception") ||
            normalized.contains("stack trace") ||
            normalized.contains("at com.") ||
            normalized.contains("at io.") -> {
            fallback
        }

        normalized.contains("not found") ||
            normalized.contains("does not exist") ||
            normalized.contains("no rows") -> {
            "We couldn’t find what you’re looking for."
        }

        normalized.contains("already exists") ||
            normalized.contains("duplicate") ||
            normalized.contains("conflict") -> {
            "This information has changed. Please refresh and try again."
        }

        normalized.contains("storage") ||
            normalized.contains("upload") -> {
            "We couldn’t upload this file. Please try again."
        }

        else -> fallback
    }
}
