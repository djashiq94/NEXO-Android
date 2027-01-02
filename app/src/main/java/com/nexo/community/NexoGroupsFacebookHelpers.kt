package com.nexo.community

enum class NexoGroupsHubTab(val key: String) {
    MY_GROUPS("my_groups"),
    FOR_YOU("for_you"),
    INVITATIONS("invitations"),
    EVENTS("events")
}

enum class NexoGroupDetailTab(val key: String, val label: String) {
    FEED("feed", "Feed"),
    PENDING("pending", "Pending"),
    MEMBERS("members", "Members"),
    RULES("rules", "About & Rules")
}

data class NexoAggregatedGroupPost(
    val group: NexoGroupSummary,
    val post: NexoCommunityGroupPost
)

fun filterVisibleGroupDetailTabs(showPendingTab: Boolean): List<NexoGroupDetailTab> =
    if (showPendingTab) {
        NexoGroupDetailTab.entries
    } else {
        NexoGroupDetailTab.entries.filterNot { it == NexoGroupDetailTab.PENDING }
    }

fun mergeForYouGroupFeedPosts(
    groups: List<NexoGroupSummary>,
    postsByGroup: Map<String, List<NexoCommunityGroupPost>>,
    limit: Int = 30
): List<NexoAggregatedGroupPost> {
    if (groups.isEmpty() || postsByGroup.isEmpty() || limit <= 0) return emptyList()
    val groupsById = groups.associateBy { it.conversation.id }
    val seenPostIds = LinkedHashSet<String>()
    return postsByGroup.entries
        .flatMap { (groupId, posts) ->
            val summary = groupsById[groupId] ?: return@flatMap emptyList()
            posts
                .filter { it.approvalStatus == "approved" }
                .map { post -> NexoAggregatedGroupPost(group = summary, post = post) }
        }
        .filter { seenPostIds.add(it.post.postId) }
        .sortedWith(
            compareByDescending<NexoAggregatedGroupPost> { it.post.createdAt.orEmpty() }
                .thenByDescending { it.post.isPinned }
                .thenByDescending { it.post.reactionCount }
        )
        .take(limit)
}

fun formatGroupInvitePolicyLabel(policy: String?): String = when (policy?.trim()?.lowercase()) {
    "all_members" -> "All members can invite"
    else -> "Admins only can invite"
}

fun buildGroupHeroSubtitle(
    memberCount: Int,
    role: String,
    requirePostApproval: Boolean
): String = buildString {
    val memberWord = if (memberCount == 1) "member" else "members"
    append("Private group · ")
    append(formatCompactProfileCount(memberCount.toLong()))
    append(" ")
    append(memberWord)
    append(" · ")
    append(role.trim().ifBlank { "member" }.replaceFirstChar { it.uppercase() })
    if (requirePostApproval) {
        append(" · Approval on")
    }
}

fun resolveGroupMemberDisplayName(
    member: NexoGroupMemberDetails,
    currentUserId: String?,
    currentUserProfile: NexoProfile?
): String {
    if (currentUserId != null && member.membership.userId == currentUserId && currentUserProfile != null) {
        val ownName = fullDisplayName(
            currentUserProfile.firstName,
            currentUserProfile.lastName,
            currentUserProfile.username
        )
        if (ownName.isNotBlank() && ownName != "NEXO member") return ownName
    }
    return fullDisplayName(
        member.profile?.firstName,
        member.profile?.lastName,
        member.profile?.username
    )
}

fun buildGroupMembersPhotoMap(
    members: List<NexoGroupMemberDetails>,
    currentUserId: String?,
    currentUserProfile: NexoProfile?
): Map<String, String?> {
    val map = HashMap<String, String?>(members.size + 1)
    members.forEach { member ->
        val raw = if (currentUserId != null && member.membership.userId == currentUserId) {
            currentUserProfile?.profilePhotoUrl ?: member.profile?.profilePhotoUrl
        } else {
            member.profile?.profilePhotoUrl
        }
        map[member.membership.userId] = raw
    }
    if (currentUserId != null && currentUserProfile != null && !map.containsKey(currentUserId)) {
        map[currentUserId] = currentUserProfile.profilePhotoUrl
    }
    return map
}
