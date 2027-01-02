package com.nexo.community

import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NexoProfileSectionTab(val key: String, val label: String) {
    ALL("all", "All"),
    REELS("reels", "Reels"),
    PHOTOS("photos", "Photos"),
    MEMORIES("memories", "Memories"),
    EVENTS("events", "Events")
}

enum class NexoProfileReelsFilter(val key: String, val label: String) {
    ALL("all", "All"),
    SAVED("saved", "Saved"),
    LIKED("liked", "Liked"),
    SHARED("shared", "Shared"),
    NEEDS_REVIEW("needs_review", "Needs review")
}

enum class NexoProfilePhotosFilter(val key: String, val label: String) {
    ALL("all", "All"),
    TAGGED("tagged", "Tagged photos"),
    PROFILE_PICTURES("profile_pictures", "Profile pictures"),
    COVER_PHOTOS("cover_photos", "Cover photos"),
    ALBUMS("albums", "Albums")
}

fun formatCompactProfileCount(count: Long?): String {
    val value = (count ?: 0L).coerceAtLeast(0L)
    return when {
        value < 1_000L -> value.toString()
        value < 1_000_000L -> {
            val scaled = value / 100L
            val whole = scaled / 10L
            val tenth = scaled % 10L
            if (tenth == 0L) "${whole}K" else "${whole}.${tenth}K"
        }
        else -> {
            val scaled = value / 100_000L
            val whole = scaled / 10L
            val tenth = scaled % 10L
            if (tenth == 0L) "${whole}M" else "${whole}.${tenth}M"
        }
    }
}

fun buildNexoProfileShareUrl(username: String?, userId: String): String {
    val cleanUser = username?.trim()?.removePrefix("@").orEmpty()
    return if (cleanUser.isNotBlank()) {
        "https://nexo.community/@$cleanUser"
    } else {
        "https://nexo.community/profile/${userId.trim()}"
    }
}

fun validateHttpProfileUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.length > 500 || trimmed.any { it.isWhitespace() }) return null
    val uri = try {
        URI(trimmed)
    } catch (_: Exception) {
        return null
    }
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.takeIf { it.isNotBlank() && it.contains('.') } ?: return null
    return if (host.isNotBlank()) trimmed else null
}

fun isProfileNoteActive(
    note: NexoProfileNote?,
    nowEpochMs: Long = System.currentTimeMillis()
): Boolean {
    if (note == null || note.noteText.isBlank()) return false
    val rawExpiry = note.expiresAt?.trim().takeIf { !it.isNullOrEmpty() } ?: return true
    val expiryMs = try {
        Instant.parse(rawExpiry).toEpochMilli()
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(rawExpiry).toInstant().toEpochMilli()
        } catch (_: Exception) {
            return true
        }
    }
    return expiryMs > nowEpochMs
}

private val PROFILE_BIRTHDAY_MONTH_DAY_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM d", Locale.US)

fun formatBirthdayMonthDay(rawDate: String?): String? {
    val clean = rawDate?.trim().orEmpty()
    if (clean.isEmpty()) return null
    val datePart = clean.take(10)
    return try {
        LocalDate.parse(datePart).format(PROFILE_BIRTHDAY_MONTH_DAY_FORMATTER)
    } catch (_: Exception) {
        clean
    }
}

fun buildProfileExperienceInlineEntries(
    experienceItems: List<NexoProfileExperienceItem>,
    legacyWorkplace: String?,
    legacyEducation: String?
): List<Pair<String, String>> {
    val entries = experienceItems
        .filter { it.organization.isNotBlank() }
        .map { item ->
            val type = if (item.entryType.equals("education", ignoreCase = true)) "education" else "work"
            type to item.organization.trim()
        }
        .toMutableList()
    val workFallback = legacyWorkplace?.trim().orEmpty()
    if (workFallback.isNotBlank() && entries.none { it.first == "work" && it.second.equals(workFallback, ignoreCase = true) }) {
        entries.add("work" to workFallback)
    }
    val eduFallback = legacyEducation?.trim().orEmpty()
    if (eduFallback.isNotBlank() && entries.none { it.first == "education" && it.second.equals(eduFallback, ignoreCase = true) }) {
        entries.add("education" to eduFallback)
    }
    return entries
}

fun resolvePrimaryProfileActionMode(preferences: NexoProfilePreferences): String = when {
    preferences.proModeEnabled -> "dashboard"
    preferences.actionButtonLabel.isNotBlank() -> "action_button"
    else -> "standard"
}

enum class NexoOtherProfileSectionTab(val key: String, val label: String) {
    ALL("all", "All"),
    REELS("reels", "Reels"),
    PHOTOS("photos", "Photos"),
    VIDEOS("videos", "Videos"),
    FRIENDS("friends", "Friends"),
    ABOUT("about", "About")
}

fun resolveVisibleOtherProfileTabs(canViewFriendList: Boolean): List<NexoOtherProfileSectionTab> =
    if (canViewFriendList) {
        NexoOtherProfileSectionTab.entries
    } else {
        NexoOtherProfileSectionTab.entries.filterNot { it == NexoOtherProfileSectionTab.FRIENDS }
    }

/**
 * Ensures blocked or restricted profiles never display an active green online indicator.
 */
fun resolveOtherProfilePresenceDisplay(
    isBlockedByMe: Boolean,
    isRestrictedByMe: Boolean,
    isMemberOnline: Boolean,
    formattedLastSeen: String
): Pair<Boolean, String> {
    if (isBlockedByMe) return false to "Blocked"
    if (isRestrictedByMe) return false to "Restricted"
    return if (isMemberOnline) {
        true to "Online"
    } else {
        false to formattedLastSeen.ifBlank { "Last seen unavailable" }
    }
}

fun NexoOtherMemberProfile.toDisplayProfile(): NexoProfile = NexoProfile(
    id = userId,
    memberId = memberId,
    username = username.orEmpty(),
    firstName = firstName.orEmpty(),
    lastName = lastName.orEmpty(),
    profilePhotoUrl = profilePhotoUrl,
    coverPhotoUrl = coverPhotoUrl,
    bio = bio,
    city = city,
    hometown = hometown,
    accountStatus = "active",
    emailVerified = false,
    phoneVerified = false
)

fun NexoOtherMemberProfile.toDisplayPrivateInfo(): NexoPrivateInfo = NexoPrivateInfo(
    userId = userId,
    dateOfBirth = dateOfBirth,
    education = education,
    workplace = workplace
)

