package com.nexo.community

/**
 * Filters only the current member's friend rows already loaded by the paginated
 * Friends screen. It never queries or reveals additional accounts.
 */
internal fun filterNexoFriends(
    friends: List<NexoFriendListMember>,
    query: String
): List<NexoFriendListMember> {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isBlank()) return friends

    return friends.filter { friend ->
        val searchableValues = listOfNotNull(
            friend.firstName,
            friend.lastName,
            listOfNotNull(friend.firstName, friend.lastName)
                .joinToString(" ")
                .takeIf { it.isNotBlank() },
            friend.username,
            friend.city,
            friend.hometown
        )
        searchableValues.any { it.contains(normalizedQuery, ignoreCase = true) }
    }
}
