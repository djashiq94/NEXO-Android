
package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PrivacySettingsScreen(
    onBack: () -> Unit
) {
    var privacy by remember {
        mutableStateOf<NexoProfilePrivacy?>(null)
    }

    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var blockedMembers by remember { mutableStateOf<List<NexoBlockedMember>>(emptyList()) }
    var blockedMembersLoading by remember { mutableStateOf(false) }
    var blockedMembersError by remember { mutableStateOf<String?>(null) }
    var unblockingMemberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var restrictedMembers by remember { mutableStateOf<List<NexoRestrictedMember>>(emptyList()) }
    var restrictedMembersLoading by remember { mutableStateOf(false) }
    var restrictedMembersError by remember { mutableStateOf<String?>(null) }
    var unrestrictingMemberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customAudienceMembers by remember {
        mutableStateOf<List<NexoCustomFriendAudienceMember>>(emptyList())
    }
    var customAudienceSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customAudienceLoading by remember { mutableStateOf(false) }
    var customAudienceError by remember { mutableStateOf<String?>(null) }
    var customAudienceLoaded by remember { mutableStateOf(false) }
    var previewAudience by remember { mutableStateOf("public") }
    var previewFriendId by remember { mutableStateOf<String?>(null) }
    var previewFriends by remember {
        mutableStateOf<List<NexoCustomFriendAudienceMember>>(emptyList())
    }
    var previewFriendsLoading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<NexoOtherMemberProfile?>(null) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var pendingProfilePosts by remember { mutableStateOf<List<NexoPendingProfilePostReview>>(emptyList()) }
    var pendingTags by remember { mutableStateOf<List<NexoPendingTagReview>>(emptyList()) }
    var profileReviewLoading by remember { mutableStateOf(false) }
    var profileReviewLoaded by remember { mutableStateOf(false) }
    var profileReviewError by remember { mutableStateOf<String?>(null) }
    var reviewingProfilePostIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reviewingTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val scope = rememberCoroutineScope()

    fun refreshRestrictedMembers() {
        if (restrictedMembersLoading) return
        restrictedMembersLoading = true
        restrictedMembersError = null
        scope.launch {
            try {
                restrictedMembers = ProfileRepository.loadRestrictedUsers()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                restrictedMembersError = exception.message
                    ?: "Unable to load restricted members."
            } finally {
                restrictedMembersLoading = false
            }
        }
    }

    fun refreshBlockedMembers() {
        if (blockedMembersLoading) return
        blockedMembersLoading = true
        blockedMembersError = null
        scope.launch {
            try {
                blockedMembers = ProfileRepository.loadBlockedUsers()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                blockedMembersError = exception.message
                    ?: "Unable to load blocked members."
            } finally {
                blockedMembersLoading = false
            }
        }
    }

    fun loadCustomAudience() {
        if (customAudienceLoading || customAudienceLoaded) return
        customAudienceLoading = true
        customAudienceError = null
        scope.launch {
            try {
                val members = FriendsRepository.loadAllCustomFriendAudienceMembers()
                customAudienceMembers = members
                customAudienceSelectedIds = members
                    .filter { it.isSelected }
                    .map { it.userId }
                    .toSet()
                customAudienceLoaded = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                customAudienceError = exception.message
                    ?: "Unable to load your custom friend-list audience."
            } finally {
                customAudienceLoading = false
            }
        }
    }

    fun loadPreviewFriends() {
        if (previewFriendsLoading || previewFriends.isNotEmpty()) return
        previewFriendsLoading = true
        previewError = null
        scope.launch {
            try {
                previewFriends = FriendsRepository.loadAllCustomFriendAudienceMembers()
                if (previewFriendId == null) {
                    previewFriendId = previewFriends.firstOrNull()?.userId
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                previewError = exception.message ?: "Unable to load friends for preview."
            } finally {
                previewFriendsLoading = false
            }
        }
    }

    fun runProfilePreview() {
        val viewerId = if (previewAudience == "friend") previewFriendId else null
        if (previewAudience == "friend" && viewerId == null) {
            previewError = "Choose an active friend to preview your profile."
            return
        }
        previewLoading = true
        previewError = null
        preview = null
        scope.launch {
            try {
                preview = ProfileRepository.loadMyProfilePreview(viewerId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                previewError = exception.message ?: "Unable to generate your profile preview."
            } finally {
                previewLoading = false
            }
        }
    }

    fun unblockMember(member: NexoBlockedMember) {
        if (member.blockedUserId in unblockingMemberIds) return
        unblockingMemberIds = unblockingMemberIds + member.blockedUserId
        errorMessage = null
        successMessage = null
        scope.launch {
            try {
                if (ProfileRepository.unblockUser(member.blockedUserId)) {
                    blockedMembers = blockedMembers.filterNot {
                        it.blockedUserId == member.blockedUserId
                    }
                    successMessage = "Member unblocked successfully."
                } else {
                    errorMessage = "Unable to unblock this member."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to unblock this member."
            } finally {
                unblockingMemberIds = unblockingMemberIds - member.blockedUserId
            }
        }
    }

    fun unrestrictMember(member: NexoRestrictedMember) {
        if (member.restrictedUserId in unrestrictingMemberIds) return
        unrestrictingMemberIds = unrestrictingMemberIds + member.restrictedUserId
        errorMessage = null
        successMessage = null
        scope.launch {
            try {
                if (ProfileRepository.unrestrictUser(member.restrictedUserId)) {
                    restrictedMembers = restrictedMembers.filterNot {
                        it.restrictedUserId == member.restrictedUserId
                    }
                    successMessage = "Restriction removed successfully."
                } else {
                    errorMessage = "Unable to remove this restriction."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to remove this restriction."
            } finally {
                unrestrictingMemberIds = unrestrictingMemberIds - member.restrictedUserId
            }
        }
    }

    suspend fun refreshPrivacySettings() {
        loading = true
        errorMessage = null
        try {
            privacy = ProfileRepository.loadPrivacySettings()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            errorMessage = e.message ?: "Unable to load privacy settings."
        } finally {
            loading = false
        }
    }

    fun loadProfileReviewQueue() {
        if (profileReviewLoading) return
        profileReviewLoading = true
        profileReviewError = null
        scope.launch {
            try {
                val postsResult = ProfileReviewRepository.loadPendingProfilePosts()
                val tagsResult = ProfileReviewRepository.loadMyPendingTags()
                if (postsResult.isSuccess && tagsResult.isSuccess) {
                    pendingProfilePosts = postsResult.getOrThrow()
                    pendingTags = tagsResult.getOrThrow()
                    profileReviewLoaded = true
                } else {
                    profileReviewError = postsResult.exceptionOrNull()?.message
                        ?: tagsResult.exceptionOrNull()?.message
                        ?: "Review requests could not be loaded."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                profileReviewError = exception.message ?: "Review requests could not be loaded."
            } finally {
                profileReviewLoading = false
            }
        }
    }

    fun reviewProfilePostRequest(request: NexoPendingProfilePostReview, decision: String) {
        if (request.postId in reviewingProfilePostIds) return
        reviewingProfilePostIds = reviewingProfilePostIds + request.postId
        profileReviewError = null
        scope.launch {
            try {
                val result = ProfileReviewRepository.reviewProfilePost(request.postId, decision)
                if (result.getOrDefault(false)) {
                    pendingProfilePosts = pendingProfilePosts.filterNot { it.postId == request.postId }
                } else {
                    profileReviewError = result.exceptionOrNull()?.message
                        ?: "This profile post is no longer pending. Refresh the review list."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                profileReviewError = exception.message ?: "Unable to review this profile post."
            } finally {
                reviewingProfilePostIds = reviewingProfilePostIds - request.postId
            }
        }
    }

    fun reviewTagRequest(request: NexoPendingTagReview, decision: String) {
        if (request.tagId in reviewingTagIds) return
        reviewingTagIds = reviewingTagIds + request.tagId
        profileReviewError = null
        scope.launch {
            try {
                val result = ProfileReviewRepository.reviewTag(request.tagId, decision)
                if (result.getOrDefault(false)) {
                    pendingTags = pendingTags.filterNot { it.tagId == request.tagId }
                } else {
                    profileReviewError = result.exceptionOrNull()?.message
                        ?: "This tag request is no longer pending. Refresh the review list."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                profileReviewError = exception.message ?: "Unable to review this tag."
            } finally {
                reviewingTagIds = reviewingTagIds - request.tagId
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshPrivacySettings()
    }

    LaunchedEffect(Unit) {
        refreshRestrictedMembers()
        refreshBlockedMembers()
    }

    LaunchedEffect(privacy?.friendListVisibility) {
        if (privacy?.friendListVisibility == "custom") {
            loadCustomAudience()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(NexoSpacing.md)
            .nexoResponsiveWidth(maxWidth = 960.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoTextButton(onClick = onBack) {
                Text("← Back")
            }

            NexoHeadingText(
                text = "Privacy Settings",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        Spacer(modifier = Modifier.height(NexoSpacing.md))

        if (loading) {
            NexoLoadingState(message = "Loading privacy settings…")
        } else if (privacy == null) {
            NexoErrorState(
                message = errorMessage ?: "Privacy settings could not be loaded.",
                onRetry = {
                    if (!loading) scope.launch { refreshPrivacySettings() }
                }
            )
        } else {
            val current = privacy!!

            NexoHeadingText(
                text = "Discovery",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Choose how other people can find your account.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(NexoSpacing.xs))

            SwitchSetting(
                title = "Allow name discovery",
                description = "Allow people to find you using your first and last name.",
                checked = current.allowNameDiscovery,
                onCheckedChange = {
                    privacy = current.copy(allowNameDiscovery = it)
                    successMessage = null
                }
            )

            SwitchSetting(
                title = "Allow username discovery",
                description = "Allow people to find you using your username.",
                checked = current.allowUsernameDiscovery,
                onCheckedChange = {
                    privacy = current.copy(allowUsernameDiscovery = it)
                    successMessage = null
                }
            )

            Spacer(modifier = Modifier.height(NexoSpacing.lg))

            NexoHeadingText(
                text = "Profile Privacy",
                style = MaterialTheme.typography.titleLarge
            )

            NexoPrivacyChoice(
                title = "Profile visibility",
                description = "Controls who can view your profile details.",
                selectedValue = current.profileVisibility,
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(profileVisibility = it)
                    successMessage = null
                }
            )

            NexoHeadingText(
                text = "Content audiences",
                style = MaterialTheme.typography.titleMedium
            )

            NexoPrivacyChoice(
                title = "Default post audience",
                description = "Preselects the audience for new posts. You can still choose a different audience for each post.",
                selectedValue = current.defaultPostVisibility,
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "followers" to "Followers",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(defaultPostVisibility = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Default Story audience",
                description = "Preselects the audience for new Stories. You can still choose a different audience for each Story.",
                selectedValue = current.defaultStoryVisibility,
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "followers" to "Followers",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(defaultStoryVisibility = it)
                    successMessage = null
                }
            )

            NexoHeadingText(
                text = "Profile interactions",
                style = MaterialTheme.typography.titleMedium
            )

            NexoPrivacyChoice(
                title = "Who can post on your profile?",
                description = "Choose who can add a post to your profile timeline.",
                selectedValue = current.whoCanPostOnProfile,
                options = listOf(
                    "everyone" to "Everyone",
                    "friends" to "Friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(whoCanPostOnProfile = it)
                    successMessage = null
                }
            )

            SwitchSetting(
                title = "Review profile posts before they appear",
                description = "New posts other people add to your profile stay pending until you approve them.",
                checked = current.reviewProfilePostsBeforeAppearing,
                onCheckedChange = {
                    privacy = current.copy(reviewProfilePostsBeforeAppearing = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Who can tag you?",
                description = "Choose who can add your account as a tag on their posts.",
                selectedValue = current.whoCanTagMe,
                options = listOf(
                    "everyone" to "Everyone",
                    "friends" to "Friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(whoCanTagMe = it)
                    successMessage = null
                }
            )

            SwitchSetting(
                title = "Review tags before they appear",
                description = "Tags stay hidden until you approve them. A tag never gives someone access to a post they cannot otherwise view.",
                checked = current.reviewTagsBeforeAppearing,
                onCheckedChange = {
                    privacy = current.copy(reviewTagsBeforeAppearing = it)
                    successMessage = null
                }
            )

            NexoHeadingText(
                text = "Review requests",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Review posts added to your profile and tags that mention you. Only requests you are authorized to review are returned.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NexoTextButton(onClick = { loadProfileReviewQueue() }) {
                Text(
                    when {
                        profileReviewLoading -> "Loading review requests…"
                        profileReviewLoaded -> "Refresh review requests"
                        else -> "Load review requests"
                    }
                )
            }
            profileReviewError?.let { message ->
                NexoErrorState(message = message, onRetry = { loadProfileReviewQueue() })
            }
            if (profileReviewLoaded && pendingProfilePosts.isEmpty() && pendingTags.isEmpty()) {
                Text(
                    "There are no pending profile-post or tag reviews.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            pendingProfilePosts.forEach { request ->
                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(NexoSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        Text(
                            "Profile post from ${request.authorName.ifBlank { request.username ?: "NEXO member" }}",
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Text(request.content)
                        Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                            NexoTextButton(onClick = { reviewProfilePostRequest(request, "approve") }) {
                                Text(if (request.postId in reviewingProfilePostIds) "Saving…" else "Approve")
                            }
                            NexoTextButton(onClick = { reviewProfilePostRequest(request, "reject") }) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }
            pendingTags.forEach { request ->
                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(NexoSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        Text(
                            "${request.taggerName.ifBlank { request.username ?: "A NEXO member" }} tagged you",
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Text(request.postContent)
                        Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                            NexoTextButton(onClick = { reviewTagRequest(request, "approve") }) {
                                Text(if (request.tagId in reviewingTagIds) "Saving…" else "Approve")
                            }
                            NexoTextButton(onClick = { reviewTagRequest(request, "reject") }) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }

            SwitchSetting(
                title = "Lock your profile",
                description = "Only friends can view your full profile, timeline posts, stories, photos, videos, albums and friend list. Basic discovery details and friend requests still follow your other settings.",
                checked = current.profileLocked,
                onCheckedChange = {
                    privacy = current.copy(profileLocked = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Date of birth visibility",
                description = "Controls who can see your date of birth.",
                selectedValue = current.dobVisibility,
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(dobVisibility = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Workplace visibility",
                description = "Controls who can see your workplace on your profile.",
                selectedValue = current.workplaceVisibility ?: "only_me",
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(workplaceVisibility = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Education visibility",
                description = "Controls who can see your education on your profile.",
                selectedValue = current.educationVisibility ?: "only_me",
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "only_me" to "Only me"
                ),
                onSelect = {
                    privacy = current.copy(educationVisibility = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Friend-list visibility",
                description = "Controls who can see your friends.",
                selectedValue = current.friendListVisibility,
                options = listOf(
                    "public" to "Public",
                    "friends" to "Friends",
                    "only_me" to "Only me",
                    "custom" to "Custom"
                ),
                onSelect = {
                    privacy = current.copy(friendListVisibility = it)
                    successMessage = null
                }
            )

            if (current.friendListVisibility == "custom") {
                Spacer(modifier = Modifier.height(NexoSpacing.xs))
                Text(
                    text = "Custom audience",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Select which of your current friends can see your friend-list information. Access is removed automatically if either of you unfriends or blocks the other.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${customAudienceSelectedIds.size} selected (maximum 500)",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (customAudienceSelectedIds.size > 500) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                when {
                    customAudienceLoading -> NexoLoadingState(
                        message = "Loading custom audience…"
                    )
                    customAudienceError != null -> NexoErrorState(
                        message = customAudienceError ?: "Unable to load your custom friend-list audience.",
                        onRetry = { loadCustomAudience() }
                    )
                    customAudienceMembers.isEmpty() -> Text(
                        "You need to have friends before creating a custom audience.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> customAudienceMembers.forEach { member ->
                        val displayName = listOfNotNull(
                            member.firstName?.takeIf { it.isNotBlank() },
                            member.lastName?.takeIf { it.isNotBlank() }
                        ).joinToString(" ").ifBlank {
                            member.username ?: "NEXO Member"
                        }
                        NexoSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = NexoSpacing.sm, vertical = NexoSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayName, style = MaterialTheme.typography.titleSmall)
                                    member.username?.let {
                                        Text(
                                            "@$it",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = member.userId in customAudienceSelectedIds,
                                    enabled = member.userId in customAudienceSelectedIds ||
                                        customAudienceSelectedIds.size < 500,
                                    onCheckedChange = { checked ->
                                        customAudienceSelectedIds = if (checked) {
                                            customAudienceSelectedIds + member.userId
                                        } else {
                                            customAudienceSelectedIds - member.userId
                                        }
                                        successMessage = null
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(NexoSpacing.sm))
            }

            Spacer(modifier = Modifier.height(NexoSpacing.lg))

            NexoHeadingText(
                text = "View as others",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Save your privacy changes first. This preview uses the currently saved settings and NEXO's server-side visibility rules.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NexoPrivacyChoice(
                title = "Preview audience",
                description = "Choose a public visitor or one of your active friends.",
                selectedValue = previewAudience,
                options = listOf("public" to "Public visitor", "friend" to "Selected friend"),
                onSelect = {
                    previewAudience = it
                    preview = null
                    previewError = null
                    if (it == "friend") loadPreviewFriends()
                }
            )
            if (previewAudience == "friend") {
                when {
                    previewFriendsLoading -> NexoLoadingState(message = "Loading friends for preview…")
                    previewFriends.isEmpty() -> Text(
                        "You need an active friend to create a friend preview.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> NexoPrivacyChoice(
                        title = "Preview friend",
                        description = "The preview uses this friend's actual friendship and block relationship.",
                        selectedValue = previewFriendId.orEmpty(),
                        options = previewFriends.map { member ->
                            member.userId to listOfNotNull(
                                member.firstName?.takeIf { it.isNotBlank() },
                                member.lastName?.takeIf { it.isNotBlank() }
                            ).joinToString(" ").ifBlank { member.username ?: "NEXO Member" }
                        },
                        onSelect = {
                            previewFriendId = it
                            preview = null
                            previewError = null
                        }
                    )
                }
            }
            NexoPrimaryButton(
                text = "Preview profile",
                onClick = { runProfilePreview() },
                enabled = !previewLoading && !previewFriendsLoading &&
                    (previewAudience == "public" || previewFriendId != null),
                loading = previewLoading,
                modifier = Modifier.fillMaxWidth()
            )
            if (previewError != null) {
                Text(
                    text = previewError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            preview?.let { result ->
                val previewName = listOfNotNull(
                    result.firstName?.takeIf { it.isNotBlank() },
                    result.lastName?.takeIf { it.isNotBlank() }
                ).joinToString(" ").ifBlank { result.username ?: "NEXO Member" }
                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        Text(
                            if (previewAudience == "public") "Public profile preview" else "Friend profile preview",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(previewName, style = MaterialTheme.typography.titleLarge)
                        result.username?.let { Text("@$it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (result.canViewProfileDetails) {
                            result.bio?.takeIf { it.isNotBlank() }?.let { Text(it) }
                            result.city?.takeIf { it.isNotBlank() }?.let { Text("Current city: $it") }
                            result.hometown?.takeIf { it.isNotBlank() }?.let { Text("Hometown: $it") }
                            result.workplace?.takeIf { it.isNotBlank() }?.let { Text("Workplace: $it") }
                            result.education?.takeIf { it.isNotBlank() }?.let { Text("Education: $it") }
                        } else {
                            Text(
                                "Profile details are hidden from this audience.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        result.dateOfBirth?.let { Text("Date of birth: $it") }
                        if (result.canViewFriendList) {
                            Text(
                                "Friends: ${result.friendsCount ?: 0} · Followers: ${result.followersCount ?: 0} · Following: ${result.followingCount ?: 0}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Text(
                                "Friend and follower counts are hidden from this audience.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(NexoSpacing.lg))

            NexoHeadingText(
                text = "Activity Privacy",
                style = MaterialTheme.typography.titleLarge
            )

            NexoPrivacyChoice(
                title = "Online status",
                description = "Choose who can see when you are online.",
                selectedValue = current.onlineStatusVisibility,
                options = listOf(
                    "public" to "Everyone",
                    "friends" to "Friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(onlineStatusVisibility = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Last active",
                description = "Choose who can see when you were last active.",
                selectedValue = current.lastActiveVisibility,
                options = listOf(
                    "public" to "Everyone",
                    "friends" to "Friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(lastActiveVisibility = it)
                    successMessage = null
                }
            )

            Spacer(modifier = Modifier.height(NexoSpacing.lg))

            NexoHeadingText(
                text = "Friend & Follow Permissions",
                style = MaterialTheme.typography.titleLarge
            )

            NexoPrivacyChoice(
                title = "Who can send you friend requests?",
                description = "Choose who is allowed to send you a friend request.",
                selectedValue = current.friendRequestPermission,
                options = listOf(
                    "everyone" to "Everyone",
                    "friends_of_friends" to "Friends of friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(friendRequestPermission = it)
                    successMessage = null
                }
            )

            NexoPrivacyChoice(
                title = "Who can follow you?",
                description = "Choose who is allowed to follow your account.",
                selectedValue = current.followingPermission,
                options = listOf(
                    "everyone" to "Everyone",
                    "friends" to "Friends",
                    "nobody" to "Nobody"
                ),
                onSelect = {
                    privacy = current.copy(followingPermission = it)
                    successMessage = null
                }
            )


            Spacer(modifier = Modifier.height(NexoSpacing.lg))

            Spacer(modifier = Modifier.height(NexoSpacing.lg))
            NexoHeadingText(text = "Restricted Members", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Restricting someone does not remove your friendship or follow relationship.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(NexoSpacing.xs))
            when {
                restrictedMembersLoading -> NexoLoadingState(
                    message = "Loading restricted members…"
                )
                restrictedMembersError != null -> NexoErrorState(
                    message = restrictedMembersError ?: "Unable to load restricted members.",
                    onRetry = { refreshRestrictedMembers() }
                )
                restrictedMembers.isEmpty() -> Text(
                    "You haven't restricted anyone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> restrictedMembers.forEach { member ->
                    NexoSurfaceCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = NexoSpacing.xxs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    listOfNotNull(
                                        member.firstName?.takeIf { it.isNotBlank() },
                                        member.lastName?.takeIf { it.isNotBlank() }
                                    ).joinToString(" ").ifBlank { member.username ?: "NEXO Member" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                member.username?.let {
                                    Text(
                                        "@$it",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            NexoTextButton(
                                onClick = { unrestrictMember(member) },
                                enabled = member.restrictedUserId !in unrestrictingMemberIds
                            ) {
                                if (member.restrictedUserId in unrestrictingMemberIds) {
                                    NexoInlineProgressIndicator(description = "Removing member restriction", size = 18.dp)
                                } else Text("Unrestrict")
                            }
                        }
                    }
                }
            }

            NexoHeadingText(
                text = "Blocked Members",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "People you block cannot message you, send friend requests, or follow you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(NexoSpacing.xs))

            when {
                blockedMembersLoading -> {
                    NexoLoadingState(message = "Loading blocked members…")
                }
                blockedMembersError != null -> {
                    NexoErrorState(
                        message = blockedMembersError ?: "Unable to load blocked members.",
                        onRetry = { refreshBlockedMembers() }
                    )
                }
                blockedMembers.isEmpty() -> {
                    Text(
                        "You haven't blocked anyone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    blockedMembers.forEach { member ->
                        NexoSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = NexoSpacing.xxs)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(NexoSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        listOfNotNull(
                                            member.firstName?.takeIf { it.isNotBlank() },
                                            member.lastName?.takeIf { it.isNotBlank() }
                                        ).joinToString(" ").ifBlank {
                                            member.username ?: "NEXO Member"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    member.username?.let {
                                        Text(
                                            "@$it",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                NexoTextButton(
                                    onClick = { unblockMember(member) },
                                    enabled = member.blockedUserId !in unblockingMemberIds
                                ) {
                                    if (member.blockedUserId in unblockingMemberIds) {
                                        NexoInlineProgressIndicator(description = "Unblocking member", size = 18.dp)
                                    } else {
                                        Text("Unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = nexoUserMessage(errorMessage, "Unable to save privacy settings."),
                    color = MaterialTheme.colorScheme.error
                )

                Spacer(modifier = Modifier.height(NexoSpacing.xs))
            }

            if (successMessage != null) {
                Text(
                    text = successMessage!!,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(NexoSpacing.xs))
            }

            NexoPrimaryButton(
                text = "Save Privacy Settings",
                onClick = {
                    val settings = privacy ?: return@NexoPrimaryButton

                    scope.launch {
                        saving = true
                        errorMessage = null
                        successMessage = null

                        try {
                            if (settings.friendListVisibility == "custom") {
                                FriendsRepository.saveCustomFriendListAudience(
                                    customAudienceSelectedIds
                                )
                            }

                            ProfileRepository.savePrivacySettings(
                                NexoProfilePrivacyUpdate(
                                    profileVisibility = settings.profileVisibility,
                                    dobVisibility = settings.dobVisibility,
                                    friendListVisibility = settings.friendListVisibility,
                                    onlineStatusVisibility = settings.onlineStatusVisibility,
                                    lastActiveVisibility = settings.lastActiveVisibility,
                                    friendRequestPermission = settings.friendRequestPermission,
                                    followingPermission = settings.followingPermission,
                                    allowNameDiscovery = settings.allowNameDiscovery,
                                    allowUsernameDiscovery = settings.allowUsernameDiscovery,
                                    profileLocked = settings.profileLocked,
                                    defaultPostVisibility = settings.defaultPostVisibility,
                                    defaultStoryVisibility = settings.defaultStoryVisibility,
                                    whoCanPostOnProfile = settings.whoCanPostOnProfile,
                                    whoCanTagMe = settings.whoCanTagMe,
                                    reviewProfilePostsBeforeAppearing = settings.reviewProfilePostsBeforeAppearing,
                                    reviewTagsBeforeAppearing = settings.reviewTagsBeforeAppearing,
                                    workplaceVisibility = settings.workplaceVisibility ?: "only_me",
                                    educationVisibility = settings.educationVisibility ?: "only_me"
                                )
                            )

                            val hasPendingUnsupportedSettings =
                                (settings.workplaceVisibility ?: "only_me") != "only_me" ||
                                    (settings.educationVisibility ?: "only_me") != "only_me" ||
                                    settings.defaultPostVisibility != "friends" ||
                                    settings.defaultStoryVisibility != "friends" ||
                                    settings.whoCanPostOnProfile != "friends" ||
                                    settings.whoCanTagMe != "friends" ||
                                    !settings.reviewProfilePostsBeforeAppearing ||
                                    !settings.reviewTagsBeforeAppearing
                            successMessage = when {
                                hasPendingUnsupportedSettings ->
                                    "Supported privacy settings were saved. Workplace, education, post, story and tag controls are not yet available on the destination database."
                                settings.profileLocked -> "Profile lock and privacy settings saved successfully."
                                settings.friendListVisibility == "custom" -> "Privacy settings and custom friend-list audience saved successfully."
                                else -> "Privacy settings saved successfully."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            errorMessage = e.message ?: "Unable to save privacy settings."
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving && !loading && !customAudienceLoading &&
                    (privacy?.friendListVisibility != "custom" ||
                        customAudienceSelectedIds.size <= 500),
                loading = saving,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(NexoSpacing.xl))
        }
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    NexoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
internal fun NexoPrivacyChoice(
    title: String,
    description: String,
    selectedValue: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    val selectedLabel = options.firstOrNull {
        it.first == selectedValue
    }?.second ?: selectedValue

    NexoSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable(
                onClickLabel = "Choose $title",
                role = Role.Button,
                onClick = { showDialog = true }
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Current: $selectedLabel  ▾",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showDialog) {
        NexoAlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedValue == option.first,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onSelect(option.first)
                                        showDialog = false
                                    }
                                )
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedValue == option.first,
                                onClick = null
                            )

                            Text(
                                text = option.second,
                                modifier = Modifier.padding(start = NexoSpacing.xs)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
