package com.nexo.community

/**
 * Filters only the authenticated member's already-loaded friend rows.
 * Membership and pending-invitation exclusions are applied before name matching.
 */
internal fun filterNexoGroupInviteCandidates(
    friends: List<NexoFriendListMember>,
    memberUserIds: Set<String>,
    pendingInviteUserIds: Set<String>,
    query: String
): List<NexoFriendListMember> {
    val normalizedQuery = query.trim()
    return friends.filter { friend ->
        friend.userId !in memberUserIds &&
            friend.userId !in pendingInviteUserIds &&
            (normalizedQuery.isBlank() || listOf(
                friend.firstName,
                friend.lastName,
                friend.username,
                listOfNotNull(friend.firstName, friend.lastName)
                    .joinToString(" ")
            ).filterNotNull().any { value ->
                value.contains(normalizedQuery, ignoreCase = true)
            })
    }
}
