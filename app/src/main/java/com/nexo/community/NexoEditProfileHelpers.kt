package com.nexo.community

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val NexoProfileCategoryPresets = listOf(
    "Digital creator",
    "Artist",
    "Blogger",
    "Gamer",
    "Entrepreneur",
    "Public figure",
    "Software engineer",
    "Musician",
    "Photographer"
)

internal val NexoRelationshipStatusPresets = listOf(
    "Single",
    "In a relationship",
    "Engaged",
    "Married",
    "It's complicated",
    "Prefer not to say"
)

internal val NexoHobbyPresets = listOf(
    "Traveling",
    "Cooking",
    "Listening to Music",
    "Video Games",
    "Reading",
    "Photography",
    "Fitness",
    "Movies",
    "Cricket",
    "Football",
    "Coding",
    "Cycling"
)

internal val NexoLanguagePresets = listOf(
    "English language",
    "Bangla",
    "Urdu",
    "Hindi",
    "Arabic",
    "Spanish",
    "French"
)

internal val NexoGenderPresets = listOf(
    "Male",
    "Female",
    "Non-binary",
    "Prefer not to say"
)

internal fun formatEditProfileAudienceLabel(visibility: String?): String = when (visibility?.lowercase()) {
    "public" -> "Public"
    "friends" -> "Your friends"
    "followers" -> "Followers"
    "only_me" -> "Only me"
    else -> "Your friends"
}

internal fun splitBirthdayForFacebookDisplay(dateOfBirth: String?): Pair<String, String?>? {
    val clean = dateOfBirth?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val parsed = try {
        LocalDate.parse(clean.take(10))
    } catch (_: Exception) {
        return clean to null
    }
    val month = parsed.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    return "$month ${parsed.dayOfMonth}" to parsed.year.toString()
}

internal fun formatRelationshipSummary(
    status: String,
    partner: String
): String {
    val cleanStatus = status.trim()
    val cleanPartner = partner.trim()
    if (cleanStatus.isEmpty()) return "Add relationship status"
    if (cleanPartner.isEmpty()) return cleanStatus
    return when {
        cleanStatus.equals("Married", ignoreCase = true) -> "Married to $cleanPartner"
        cleanStatus.equals("Engaged", ignoreCase = true) -> "Engaged to $cleanPartner"
        cleanStatus.equals("In a relationship", ignoreCase = true) -> "In a relationship with $cleanPartner"
        else -> "$cleanStatus · $cleanPartner"
    }
}

internal fun buildPinnedIntroSummary(
    profile: NexoProfile?,
    aboutDetails: NexoProfileAboutDetails,
    experienceItems: List<NexoProfileExperienceItem>
): String {
    if (aboutDetails.pinnedDetailKeys.isNotEmpty()) {
        return aboutDetails.pinnedDetailKeys.joinToString(" · ")
    }
    val parts = buildList {
        experienceItems.forEach { item ->
            val cleanOrg = item.organization.trim()
            if (cleanOrg.isNotEmpty()) add(cleanOrg)
        }
        profile?.city?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Lives in $it") }
        profile?.hometown?.trim()?.takeIf { it.isNotEmpty() }?.let { add("From $it") }
    }.distinct().take(6)
    return if (parts.isEmpty()) "Select details to feature in your Intro" else parts.joinToString(" · ")
}

internal fun formatFamilySummary(members: List<NexoProfileFamilyMember>): String {
    val names = members.mapNotNull { member ->
        val n = member.name.trim()
        if (n.isEmpty()) null else if (member.relation.isNotBlank() && member.relation != "Family") "$n (${member.relation})" else n
    }
    return if (names.isEmpty()) "Add family member" else names.joinToString(" · ")
}

internal fun formatDotListSummary(items: List<String>, emptyFallback: String): String {
    val clean = items.map(String::trim).filter(String::isNotEmpty)
    return if (clean.isEmpty()) emptyFallback else clean.joinToString(" · ")
}

internal fun buildProfileLinksSummary(links: List<NexoProfileLink>): String {
    if (links.isEmpty()) return "Add websites or social links"
    return links.joinToString(" · ") { link ->
        link.url
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
            .ifBlank { link.label.ifBlank { link.platform } }
    }
}

internal fun buildEarnedBadgesSummary(profile: NexoProfile?): String {
    if (profile == null) return "You haven't earned any badges this week."
    val badges = buildList {
        if (profile.emailVerified) add("Verified Email")
        if (profile.phoneVerified) add("Verified Phone")
    }
    return if (badges.isEmpty()) "You haven't earned any badges this week." else badges.joinToString(" · ")
}

internal fun isHighSchoolItem(item: NexoProfileExperienceItem): Boolean =
    item.entryType.equals("high_school", ignoreCase = true) ||
        (item.entryType.equals("education", ignoreCase = true) &&
            (item.roleOrDegree?.contains("high school", ignoreCase = true) == true))
