package com.nexo.community

/**
 * Returns only the first occurrence of each member not already present in the
 * current Discover result set. This protects LazyColumn's stable user-id keys
 * when adjacent server pages overlap.
 */
internal fun appendUniqueNexoDiscoverMembers(
    existing: List<NexoDiscoverMember>,
    incoming: List<NexoDiscoverMember>
): List<NexoDiscoverMember> {
    val knownUserIds = existing.mapTo(mutableSetOf()) { it.userId }
    return incoming.filter { knownUserIds.add(it.userId) }
}
