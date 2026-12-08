package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import java.net.URL
import java.util.Locale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun OtherUserProfileScreen(
    userId: String,
    onBack: () -> Unit,
    onOpenConversation: (String, String) -> Unit = { _, _ -> }
) {
    var profile by remember(userId) {
        mutableStateOf<NexoOtherMemberProfile?>(null)
    }

    var profilePhoto by remember(userId) {
        mutableStateOf<Bitmap?>(null)
    }

    var coverPhoto by remember(userId) {
        mutableStateOf<Bitmap?>(null)
    }

    var isLoading by remember(userId) {
        mutableStateOf(true)
    }

    var isActionLoading by remember {
        mutableStateOf(false)
    }

    var isMessagingLoading by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    var successMessage by remember {
        mutableStateOf<String?>(null)
    }

    var showMemberFriendsDialog by remember(userId) {
        mutableStateOf(false)
    }
    var memberFriends by remember(userId) {
        mutableStateOf<List<NexoFriendListMember>>(emptyList())
    }
    var memberFriendsLoading by remember(userId) {
        mutableStateOf(false)
    }
    var memberFriendsLoadingMore by remember(userId) {
        mutableStateOf(false)
    }
    var memberFriendsError by remember(userId) {
        mutableStateOf<String?>(null)
    }
    var memberFriendsHasMore by remember(userId) {
        mutableStateOf(true)
    }
    var memberRelationshipListType by remember(userId) {
        mutableStateOf("friends")
    }
    var memberFriendsSearchQuery by remember(userId) {
        mutableStateOf("")
    }

    var incomingRequestId by remember {
        mutableStateOf<String?>(null)
    }

    var outgoingRequestId by remember {
        mutableStateOf<String?>(null)
    }

    var showUnfriendDialog by remember {
        mutableStateOf(false)
    }

    var isBlockedByMe by remember(userId) {
        mutableStateOf(false)
    }

    var isRestrictedByMe by remember(userId) {
        mutableStateOf(false)
    }

    var showBlockDialog by remember {
        mutableStateOf(false)
    }

    var selectedProfileSection by remember(userId) {
        mutableStateOf("posts")
    }

    // Online status and last-seen state
    var isMemberOnline by remember(userId) {
        mutableStateOf(false)
    }

    var lastActiveAt by remember(userId) {
        mutableStateOf<String?>(null)
    }

    val scope = rememberCoroutineScope()

    // Convert technical backend errors into safe messages.
    fun friendlyError(
        rawMessage: String?,
        fallback: String
    ): String {
        val raw = rawMessage.orEmpty()
        val normalized = raw.lowercase(Locale.ROOT)

        return when {
            normalized.contains("not accepting private messages") ||
            normalized.contains("cannot send private messages") ||
            normalized.contains("friends only") -> {
                "This member isn't accepting private messages from you. You can send a friend request or check back later."
            }

            normalized.contains("recipient") &&
            normalized.contains("privacy") -> {
                "This member's messaging privacy settings don't allow this conversation."
            }

            normalized.contains("blocked") -> {
                "This conversation isn't available."
            }

            normalized.contains("permission denied") ||
            normalized.contains("row-level security") ||
            normalized.contains("unauthorized") ||
            normalized.contains("forbidden") -> {
                "You don't currently have permission to start this conversation."
            }

            normalized.contains("network") ||
            normalized.contains("timeout") ||
            normalized.contains("connection") -> {
                "Unable to connect. Please check your internet connection and try again."
            }

            normalized.contains("jwt") ||
            normalized.contains("token") ||
            normalized.contains("authorization") ||
            normalized.contains("bearer") ||
            normalized.contains("http method") ||
            normalized.contains("headers") ||
            normalized.contains("postgrest") ||
            normalized.contains("supabase") ||
            normalized.contains("https://") ||
            normalized.contains("http://") -> {
                fallback
            }

            raw.isBlank() -> fallback

            else -> fallback
        }
    }


    fun loadMemberFriends(
        refresh: Boolean,
        listType: String = memberRelationshipListType
    ) {
        if (memberFriendsLoading || memberFriendsLoadingMore) return

        if (refresh) {
            memberFriendsLoading = true
            memberFriendsError = null
            memberFriendsHasMore = true
        } else {
            if (!memberFriendsHasMore) return
            memberFriendsLoadingMore = true
        }
        memberFriendsError = null

        scope.launch {
            try {
                val offset = if (refresh) 0 else memberFriends.size
                val result = if (listType == "friends") {
                    FriendsRepository.loadMemberFriends(
                        targetUserId = userId,
                        limit = 30,
                        offset = offset
                    )
                } else {
                    FriendsRepository.loadMemberFollowList(
                        targetUserId = userId,
                        listType = listType,
                        limit = 30,
                        offset = offset
                    )
                }

                if (result.success) {
                    memberFriends = if (refresh) {
                        result.friends
                    } else {
                        memberFriends + result.friends
                    }
                    memberFriendsHasMore = result.friends.size == 30
                    memberFriendsError = null
                } else {
                    memberFriendsError = "This member's list is unavailable."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                memberFriendsError = "Unable to load this member's list. Please try again."
            } finally {
                memberFriendsLoading = false
                memberFriendsLoadingMore = false
            }
        }
    }

    fun openMemberRelationshipList(listType: String) {
        if (listType !in setOf("friends", "followers", "following")) return
        memberRelationshipListType = listType
        memberFriendsSearchQuery = ""
        memberFriends = emptyList()
        memberFriendsError = null
        memberFriendsHasMore = true
        showMemberFriendsDialog = true
        loadMemberFriends(refresh = true, listType = listType)
    }

    fun loadProfile() {
        scope.launch {
            isLoading = true
            errorMessage = null

            try {
                val loadedProfile =
                    ProfileRepository.loadOtherMemberProfile(userId)

                profile = loadedProfile

                isBlockedByMe = try {
                    ProfileRepository.isUserBlockedByMe(userId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
                isRestrictedByMe = try {
                    ProfileRepository.isUserRestrictedByMe(userId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }

                profilePhoto = null
                coverPhoto = null

                incomingRequestId = null
                outgoingRequestId = null

                if (loadedProfile.incomingRequestPending) {
                    try {
                        val requests =
                            ProfileRepository.loadIncomingFriendRequests()

                        incomingRequestId = requests
                            .firstOrNull {
                                it.senderUserId == userId
                            }
                            ?.requestId
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        incomingRequestId = null
                    }
                }

                if (loadedProfile.outgoingRequestPending) {
                    try {
                        outgoingRequestId =
                            ProfileRepository.getOutgoingFriendRequestId(
                                receiverId = userId
                            )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        outgoingRequestId = null
                        errorMessage =
                            "Unable to load the pending friend request."
                    }
                }

                if (loadedProfile.canViewProfileDetails) {

                    loadedProfile.profilePhotoUrl
                        ?.takeIf { it.isNotBlank() }
                        ?.let { path ->
                            try {
                                val signedUrl =
                                    ProfileRepository.getOtherMemberPhotoSignedUrl(
                                        memberUserId = userId,
                                        path = path
                                    )

                                profilePhoto =
                                    downloadMemberPhoto(signedUrl)

                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                profilePhoto = null
                            }
                        }

                    loadedProfile.coverPhotoUrl
                        ?.takeIf { it.isNotBlank() }
                        ?.let { path ->
                            try {
                                val signedUrl =
                                    ProfileRepository.getOtherMemberPhotoSignedUrl(
                                        memberUserId = userId,
                                        path = path
                                    )

                                coverPhoto =
                                    downloadMemberPhoto(signedUrl)

                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                coverPhoto = null
                            }
                        }
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                profile = null
                errorMessage =
                    "Unable to load this member's profile. Please try again."
            } finally {
                isLoading = false
            }
        }
    }

    fun refreshAfterAction(message: String) {
        successMessage = message
        loadProfile()
    }

    fun openMessageConversation() {
        if (isMessagingLoading || isActionLoading) return

        scope.launch {
            isMessagingLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result =
                    MessagingRepository.startDirectConversation(
                        recipientId = userId
                    )

                if (result.success && !result.data.isNullOrBlank()) {
                    val member = profile

                    val otherUserName = listOf(
                        member?.firstName.orEmpty(),
                        member?.lastName.orEmpty()
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank {
                            member?.username ?: "NEXO Member"
                        }

                    val requestResult = MessagingRepository.loadMyMessageRequests()
                    val pendingRequest = requestResult.data.orEmpty().firstOrNull {
                        it.conversationId == result.data && it.direction == "outgoing" && it.status == "pending"
                    }
                    if (pendingRequest != null) {
                        successMessage = "Message request sent. You can chat after this member accepts."
                    } else {
                        onOpenConversation(
                            result.data!!,
                            otherUserName
                        )
                    }
                } else {
                    errorMessage = friendlyError(
                        result.error,
                        "Unable to start this conversation. Please try again later."
                    )
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = friendlyError(
                    e.message,
                    "Unable to start this conversation. Please try again later."
                )
            } finally {
                isMessagingLoading = false
            }
        }
    }

    fun sendRequest() {
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result =
                    ProfileRepository.sendFriendRequest(userId)

                if (result.success) {
                    outgoingRequestId = result.requestId
                    refreshAfterAction("Friend request sent.")
                } else {
                    errorMessage = result.status
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Unable to send friend request."
            } finally {
                isActionLoading = false
            }
        }
    }

    fun cancelRequest() {
        val requestId = outgoingRequestId ?: return
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result =
                    ProfileRepository.cancelFriendRequest(requestId)

                if (result.success) {
                    outgoingRequestId = null
                    refreshAfterAction("Friend request cancelled.")
                } else {
                    errorMessage = result.status
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Unable to cancel friend request."
            } finally {
                isActionLoading = false
            }
        }
    }

    fun respondToRequest(accept: Boolean) {
        val requestId = incomingRequestId ?: return
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result = if (accept) {
                    ProfileRepository.acceptFriendRequest(requestId)
                } else {
                    ProfileRepository.rejectFriendRequest(requestId)
                }

                if (result.success) {
                    incomingRequestId = null

                    refreshAfterAction(
                        if (accept) {
                            "Friend request accepted."
                        } else {
                            "Friend request rejected."
                        }
                    )
                } else {
                    errorMessage = result.status
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Unable to respond to friend request."
            } finally {
                isActionLoading = false
            }
        }
    }

    fun followMember() {
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result =
                    ProfileRepository.followUser(userId)

                if (result.success) {
                    refreshAfterAction("You are now following this member.")
                } else {
                    errorMessage = result.status
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Unable to follow this member."
            } finally {
                isActionLoading = false
            }
        }
    }

    fun unfollowMember() {
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result =
                    ProfileRepository.unfollowUser(userId)

                if (result.success) {
                    refreshAfterAction("You have unfollowed this member.")
                } else {
                    errorMessage = result.status
                }

            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Unable to unfollow this member."
            } finally {
                isActionLoading = false
            }
        }
    }

    fun unfriendMember() {
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result = ProfileRepository.unfriendUser(userId)
                showUnfriendDialog = false
                if (result.success) {
                    refreshAfterAction("Friend removed successfully.")
                } else {
                    errorMessage = result.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                showUnfriendDialog = false
                errorMessage = "Unable to unfriend this member."
            } finally {
                isActionLoading = false
            }
        }
    }


    fun updateMemberBlockStatus(shouldBlock: Boolean) {
        if (isActionLoading) return

        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null

            try {
                val result = if (shouldBlock) {
                    ProfileRepository.blockUser(userId)
                } else {
                    ProfileRepository.unblockUser(userId)
                }

                if (result) {
                    isBlockedByMe = shouldBlock
                    if (shouldBlock) {
                        isMemberOnline = false
                        lastActiveAt = null
                        showBlockDialog = false
                    }
                    successMessage = if (shouldBlock) {
                        "Member blocked. Direct messaging and relationship actions are disabled."
                    } else {
                        "Member unblocked. You can interact again if their privacy settings allow it."
                    }
                } else {
                    if (shouldBlock) showBlockDialog = false
                    errorMessage = "Unable to update the block setting."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (shouldBlock) showBlockDialog = false
                errorMessage = friendlyError(
                    e.message,
                    if (shouldBlock) "Unable to block this member." else "Unable to unblock this member."
                )
            } finally {
                isActionLoading = false
            }
        }
    }

    fun updateMemberRestrictionStatus(shouldRestrict: Boolean) {
        if (isActionLoading || isBlockedByMe) return
        scope.launch {
            isActionLoading = true
            errorMessage = null
            successMessage = null
            try {
                val result = if (shouldRestrict) {
                    ProfileRepository.restrictUser(userId)
                } else {
                    ProfileRepository.unrestrictUser(userId)
                }
                if (result) {
                    isRestrictedByMe = shouldRestrict
                    successMessage = if (shouldRestrict) {
                        "Member restricted. Your friendship and follow relationship remain unchanged."
                    } else {
                        "Member restriction removed."
                    }
                } else {
                    errorMessage = "Unable to update the restriction setting."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = friendlyError(
                    e.message,
                    if (shouldRestrict) "Unable to restrict this member." else "Unable to remove this restriction."
                )
            } finally {
                isActionLoading = false
            }
        }
    }

    // Load the member profile.
    LaunchedEffect(userId) {
        loadProfile()
    }

    // Observe live online presence and retrieve last-seen
    // information when the member is offline.
    LaunchedEffect(userId) {
        // Load last-seen immediately instead of waiting for the first
        // Realtime presence event to arrive.
        lastActiveAt = PresenceRepository.getLastActive(userId)

        try {
            PresenceRepository.observeOnlineStatus(userId).collect { online ->
                isMemberOnline = online

                lastActiveAt = if (online) {
                    null
                } else {
                    PresenceRepository.getLastActive(userId)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Realtime can fail independently of the last-seen RPC.
            // Keep the timestamp visible when the privacy rules allow it.
            isMemberOnline = false
            lastActiveAt = PresenceRepository.getLastActive(userId)
        }
    }

    BackHandler {
        onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = NexoSpacing.xs, vertical = NexoSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoIconActionButton(
                image = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )

            Text(
                "Member Profile",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.weight(1f))

            NexoIconActionButton(
                image = Icons.Default.Refresh,
                contentDescription = "Refresh profile",
                onClick = { loadProfile() },
                enabled = !isLoading
            )
        }

        when {

            isLoading && profile == null -> {
                NexoLoadingState(
                    message = "Loading member profile…",
                    modifier = Modifier.fillMaxSize()
                )
            }

            profile == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(NexoSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(58.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(NexoSpacing.sm))
                    NexoErrorState(
                        message = errorMessage ?: "This profile is unavailable.",
                        onRetry = { loadProfile() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            else -> {
                val member = profile!!

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {

                    // Match the signed-in profile's familiar cover/avatar layout.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(222.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF356AE6),
                                            Color(0xFF7652D6),
                                            Color(0xFF16A6A1)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            coverPhoto?.let { bitmap ->
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Cover photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 18.dp)
                                .size(126.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profilePhoto != null) {
                                Image(
                                    bitmap = profilePhoto!!.asImageBitmap(),
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                val initials = listOfNotNull(
                                    member.firstName?.firstOrNull()?.uppercaseChar(),
                                    member.lastName?.firstOrNull()?.uppercaseChar()
                                ).joinToString("").ifBlank { "N" }

                                Text(
                                    initials,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        Spacer(Modifier.height(10.dp))
                        val fullName = listOfNotNull(
                            member.firstName?.takeIf { it.isNotBlank() },
                            member.lastName?.takeIf { it.isNotBlank() }
                        ).joinToString(" ").ifBlank {
                            member.username ?: "NEXO Member"
                        }

                        Text(
                            fullName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )

                        member.username?.let {
                            Text(
                                "@$it",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Text(
                            "Member ID: ${member.memberId}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )

                        // ONLINE STATUS / LAST SEEN
                        Spacer(Modifier.height(7.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isMemberOnline) {
                                            Color(0xFF22C55E)
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    )
                            )

                            Spacer(Modifier.width(7.dp))

                            Text(
                                text = if (isMemberOnline) {
                                    "Online"
                                } else {
                                    formatNexoLastSeen(lastActiveAt)
                                },
                                color = if (isMemberOnline) {
                                    Color(0xFF16A34A)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (member.isFollowedBy) {
                            Spacer(Modifier.height(5.dp))

                            Text(
                                "Follows you",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(Modifier.height(NexoSpacing.md))

                        NexoOtherMemberProfileActions(
                            member = member,
                            isBlockedByMe = isBlockedByMe,
                            isRestrictedByMe = isRestrictedByMe,
                            isActionLoading = isActionLoading,
                            isMessagingLoading = isMessagingLoading,
                            hasIncomingRequestId = incomingRequestId != null,
                            hasOutgoingRequestId = outgoingRequestId != null,
                            onFriendButton = { showUnfriendDialog = true },
                            onRespondToRequest = { accept -> respondToRequest(accept) },
                            onCancelRequest = { cancelRequest() },
                            onSendFriendRequest = { sendRequest() },
                            onMessage = { openMessageConversation() },
                            onToggleFollow = {
                                if (member.isFollowing) unfollowMember() else followMember()
                            },
                            onToggleBlock = {
                                if (isBlockedByMe) updateMemberBlockStatus(false)
                                else showBlockDialog = true
                            },
                            onToggleRestriction = {
                                updateMemberRestrictionStatus(!isRestrictedByMe)
                            }
                        )

                        if (isActionLoading) {
                            Spacer(Modifier.height(NexoSpacing.sm))
                            NexoInlineProgressIndicator(
                                description = "Updating profile relationship",
                                size = 24.dp
                            )
                        }

                        if (errorMessage != null) {
                            Spacer(Modifier.height(NexoSpacing.sm))

                            ProfileMessageCard(
                                message = errorMessage!!,
                                isError = true,
                                onDismiss = {
                                    errorMessage = null
                                }
                            )
                        }

                        if (successMessage != null) {
                            Spacer(Modifier.height(NexoSpacing.sm))

                            ProfileMessageCard(
                                message = successMessage!!,
                                isError = false,
                                onDismiss = {
                                    successMessage = null
                                }
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        NexoMemberProfilePrivacyGate(
                            canViewProfileDetails = member.canViewProfileDetails
                        ) {
                            if (member.canViewFriendList) {
                                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 17.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        NexoProfileCount(
                                            value = member.friendsCount,
                                            label = "Friends",
                                            onClick = { openMemberRelationshipList("friends") }
                                        )
                                        NexoProfileCount(
                                            value = member.followersCount,
                                            label = "Followers",
                                            onClick = { openMemberRelationshipList("followers") }
                                        )
                                        NexoProfileCount(
                                            value = member.followingCount,
                                            label = "Following",
                                            onClick = { openMemberRelationshipList("following") }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                            }

                            NexoAdaptiveTwoPane(
                                modifier = Modifier.fillMaxWidth(),
                                primary = {
                            val profileSections = buildList {
                                add("posts" to "Posts")
                                add("photos" to "Photos")
                                add("videos" to "Videos")
                                add("reels" to "Reels")
                                add("albums" to "Albums")
                                if (member.canViewFriendList) add("friends" to "Friends")
                                add("about" to "About")
                            }
                            val activeProfileSection =
                                if (selectedProfileSection == "friends" && !member.canViewFriendList) "posts"
                                else selectedProfileSection
                            ScrollableTabRow(
                                selectedTabIndex = profileSections.indexOfFirst {
                                    it.first == activeProfileSection
                                }.coerceAtLeast(0),
                                edgePadding = 0.dp
                            ) {
                                profileSections.forEach { (section, label) ->
                                    Tab(
                                        selected = activeProfileSection == section,
                                        onClick = { selectedProfileSection = section },
                                        text = { Text(label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))

                            when (activeProfileSection) {
                                "posts" -> NexoProfileTimeline(
                                    memberUserId = member.userId,
                                    isOwnProfile = false
                                )
                                "photos" -> NexoProfileMediaGallery(
                                    memberUserId = member.userId,
                                    isOwnProfile = false,
                                    mediaTypeFilter = "image"
                                )
                                "videos" -> NexoProfileMediaGallery(
                                    memberUserId = member.userId,
                                    isOwnProfile = false,
                                    mediaTypeFilter = "video"
                                )
                                "reels" -> NexoProfileReelsSection(
                                    memberUserId = member.userId,
                                    isOwnProfile = false
                                )
                                "albums" -> NexoProfileAlbumsScreen(
                                    memberUserId = member.userId,
                                    isOwnProfile = false
                                )
                                "friends" -> NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                                    ) {
                                        Text(
                                            "Friends",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "View this member's friends and shared connections. This section is shown only when their friend-list privacy settings allow it.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            "${member.friendsCount ?: 0} friends",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        NexoPrimaryButton(
                                            text = "View friends",
                                            onClick = { openMemberRelationshipList("friends") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                else -> NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(NexoSpacing.md)) {
                                        Text(
                                            "About",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(NexoSpacing.sm))
                                        if (!member.bio.isNullOrBlank()) {
                                            ProfileDetailRow("Bio", member.bio)
                                        }
                                        if (!member.city.isNullOrBlank()) {
                                            ProfileDetailRow("Current city", member.city)
                                        }
                                        if (!member.hometown.isNullOrBlank()) {
                                            ProfileDetailRow("Hometown", member.hometown)
                                        }
                                        if (!member.dateOfBirth.isNullOrBlank()) {
                                            ProfileDetailRow("Date of birth", member.dateOfBirth)
                                        }
                                        if (
                                            member.bio.isNullOrBlank() &&
                                            member.city.isNullOrBlank() &&
                                            member.hometown.isNullOrBlank() &&
                                            member.dateOfBirth.isNullOrBlank()
                                        ) {
                                            Text(
                                                "No additional information available.",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                                },
                                secondary = {
                                    NexoProfileFeaturedSection(
                                        memberUserId = member.userId,
                                        isOwnProfile = false
                                    )
                                    Spacer(Modifier.height(14.dp))
                                }
                            )
                        Spacer(Modifier.height(30.dp))
                    }
                }
            }
        }
    }


    if (showMemberFriendsDialog) {
        val memberName = listOfNotNull(
            profile?.firstName?.takeIf { it.isNotBlank() },
            profile?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            profile?.username ?: "Member"
        }
        val relationshipLabel = when (memberRelationshipListType) {
            "followers" -> "followers"
            "following" -> "following"
            else -> "friends"
        }
        val visibleMemberFriends = filterNexoFriends(memberFriends, memberFriendsSearchQuery)

        AlertDialog(
            onDismissRequest = { showMemberFriendsDialog = false },
            title = { Text("$memberName's $relationshipLabel") },
            text = {
                Column {
                    if (memberFriends.isNotEmpty()) {
                        OutlinedTextField(
                            value = memberFriendsSearchQuery,
                            onValueChange = { memberFriendsSearchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search $relationshipLabel") },
                            placeholder = { Text("Name, username, city or hometown") },
                            supportingText = {
                                Text(
                                    if (memberFriendsHasMore) {
                                        "Load more to search additional pages."
                                    } else {
                                        "Search all members currently loaded."
                                    }
                                )
                            }
                        )
                        Spacer(Modifier.height(NexoSpacing.xs))
                    }

                    when {
                        memberFriendsLoading && memberFriends.isEmpty() -> {
                            NexoLoadingState(
                                message = "Loading member list…",
                                modifier = Modifier.height(120.dp)
                            )
                        }

                        memberFriendsError != null && memberFriends.isEmpty() -> {
                            NexoErrorState(
                                message = memberFriendsError ?: "Unable to load this member's list.",
                                onRetry = {
                                    loadMemberFriends(
                                        refresh = true,
                                        listType = memberRelationshipListType
                                    )
                                }
                            )
                        }

                        memberFriends.isEmpty() -> {
                            Text("No $relationshipLabel to show.")
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 380.dp)
                            ) {
                                if (visibleMemberFriends.isEmpty() && memberFriendsSearchQuery.isNotBlank()) {
                                    item(key = "member-relationship-search-empty") {
                                        NexoEmptyState(
                                            title = "No loaded $relationshipLabel match",
                                            message = if (memberFriendsHasMore) {
                                                "Load more to search the next page, or try another name."
                                            } else {
                                                "Try another name, username, city or hometown."
                                            }
                                        )
                                    }
                                }

                                items(
                                    items = visibleMemberFriends,
                                    key = { it.userId }
                                ) { friend ->
                                    val friendName = listOfNotNull(
                                        friend.firstName?.takeIf { it.isNotBlank() },
                                        friend.lastName?.takeIf { it.isNotBlank() }
                                    ).joinToString(" ").ifBlank {
                                        friend.username ?: "NEXO Member"
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 9.dp)
                                    ) {
                                        Text(
                                            friendName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        friend.username?.takeIf { it.isNotBlank() }?.let {
                                            Text(
                                                "@$it",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    NexoDivider()
                                }

                                if (memberFriendsHasMore) {
                                    item {
                                        NexoTextButton(
                                            onClick = { loadMemberFriends(refresh = false) },
                                            enabled = !memberFriendsLoadingMore,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (memberFriendsLoadingMore) {
                                                NexoInlineProgressIndicator(
                                                    description = "Loading more $relationshipLabel",
                                                    size = 18.dp
                                                )
                                            } else {
                                                Text("Load more")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (memberFriendsError != null && memberFriends.isNotEmpty()) {
                        NexoErrorState(
                            message = memberFriendsError ?: "Unable to load more members.",
                            onRetry = {
                                loadMemberFriends(
                                    refresh = false,
                                    listType = memberRelationshipListType
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showMemberFriendsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showUnfriendDialog) {
        val memberName = listOfNotNull(
            profile?.firstName?.takeIf { it.isNotBlank() },
            profile?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            profile?.username ?: "this member"
        }

        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!isActionLoading) showUnfriendDialog = false },
            title = "Unfriend member?",
            message = "Are you sure you want to remove $memberName from your friends? Your following relationship will remain unchanged.",
            confirmLabel = "Unfriend",
            dismissLabel = "Cancel",
            destructive = true,
            loading = isActionLoading,
            onConfirm = { unfriendMember() }
        )
    }


    if (showBlockDialog) {
        val memberName = listOfNotNull(
            profile?.firstName?.takeIf { it.isNotBlank() },
            profile?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            profile?.username ?: "this member"
        }

        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!isActionLoading) showBlockDialog = false },
            title = "Block $memberName?",
            message = "They won't be able to message you, send friend requests, or follow you. " +
                "Your existing direct conversation will be hidden while the block is active. " +
                "Shared group conversations are not affected.",
            confirmLabel = "Block",
            dismissLabel = "Cancel",
            destructive = true,
            loading = isActionLoading,
            onConfirm = { updateMemberBlockStatus(true) }
        )
    }
    }
}

private fun formatNexoLastSeen(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) {
        return "Last seen unavailable"
    }

    return try {
        val instant = try {
            Instant.parse(timestamp)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            java.time.OffsetDateTime.parse(timestamp).toInstant()
        }

        val formatter = DateTimeFormatter.ofPattern(
            "dd MMM yyyy, hh:mm a",
            Locale.getDefault()
        )

        "Last seen " + instant
            .atZone(ZoneId.systemDefault())
            .format(formatter)

    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        "Last seen unavailable"
    }
}

private suspend fun downloadMemberPhoto(
    signedUrl: String
): Bitmap? {
    return withContext(Dispatchers.IO) {
        try {
            URL(signedUrl).openStream().use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}



@Composable
internal fun NexoMemberProfileRoute(
    userId: String?,
    onBack: () -> Unit,
    onOpenConversation: (String, String) -> Unit,
    profileContent: @Composable (
        String,
        () -> Unit,
        (String, String) -> Unit
    ) -> Unit = { memberId, back, openConversation ->
        OtherUserProfileScreen(
            userId = memberId,
            onBack = back,
            onOpenConversation = openConversation
        )
    }
) {
    userId?.let { memberId ->
        profileContent(memberId, onBack, onOpenConversation)
    }
}

@Composable
internal fun NexoOtherMemberProfileActions(
    member: NexoOtherMemberProfile,
    isBlockedByMe: Boolean,
    isRestrictedByMe: Boolean,
    isActionLoading: Boolean,
    isMessagingLoading: Boolean,
    hasIncomingRequestId: Boolean,
    hasOutgoingRequestId: Boolean,
    onFriendButton: () -> Unit,
    onRespondToRequest: (Boolean) -> Unit,
    onCancelRequest: () -> Unit,
    onSendFriendRequest: () -> Unit,
    onMessage: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleBlock: () -> Unit,
    onToggleRestriction: () -> Unit
) {
    val relationshipActionsEnabled = !isBlockedByMe && !isActionLoading && !isMessagingLoading
    if (member.isFriend) {
        NexoPrimaryButton(
            text = "Friends",
            onClick = onFriendButton,
            modifier = Modifier.fillMaxWidth(),
            enabled = relationshipActionsEnabled
        )
    } else if (member.incomingRequestPending) {
        if (hasIncomingRequestId) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                NexoPrimaryButton(
                    text = "Accept",
                    onClick = { onRespondToRequest(true) },
                    modifier = Modifier.weight(1f),
                    enabled = relationshipActionsEnabled
                )
                NexoOutlinedActionButton(
                    text = "Reject",
                    onClick = { onRespondToRequest(false) },
                    modifier = Modifier.weight(1f),
                    enabled = relationshipActionsEnabled
                )
            }
        } else {
            NexoOutlinedActionButton(
                text = "Friend request received",
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                enabled = false
            )
        }
    } else if (member.outgoingRequestPending) {
        if (hasOutgoingRequestId) {
            NexoOutlinedActionButton(
                text = "Cancel Request",
                onClick = onCancelRequest,
                modifier = Modifier.fillMaxWidth(),
                enabled = relationshipActionsEnabled
            )
        } else {
            NexoOutlinedActionButton(
                text = "Request Pending",
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                enabled = false
            )
        }
    } else {
        NexoPrimaryButton(
            text = "Add Friend",
            onClick = onSendFriendRequest,
            modifier = Modifier.fillMaxWidth(),
            enabled = relationshipActionsEnabled
        )
    }

    Spacer(Modifier.height(9.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexoPrimaryButton(
            text = "Message",
            onClick = onMessage,
            modifier = Modifier.weight(1f),
            enabled = !isBlockedByMe && !isActionLoading,
            loading = isMessagingLoading,
            leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null) },
            containerColor = Color(0xFF16A6A1),
            contentColor = Color.White
        )
        NexoOutlinedActionButton(
            text = if (member.isFollowing) "Following" else "Follow",
            onClick = onToggleFollow,
            modifier = Modifier.weight(1f),
            enabled = relationshipActionsEnabled
        )
    }

    Spacer(Modifier.height(NexoSpacing.xxs))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexoTextButton(
            onClick = onToggleBlock,
            enabled = !isActionLoading && !isMessagingLoading
        ) {
            Text(
                if (isBlockedByMe) "Unblock" else "Block",
                color = MaterialTheme.colorScheme.error
            )
        }
        NexoTextButton(
            onClick = onToggleRestriction,
            enabled = !isActionLoading && !isMessagingLoading && !isBlockedByMe
        ) {
            Text(if (isRestrictedByMe) "Remove restriction" else "Restrict")
        }
    }

    if (isRestrictedByMe) {
        Spacer(Modifier.height(6.dp))
        Text(
            "This member is restricted. Your friendship and follow status are unchanged.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
    if (isBlockedByMe) {
        Spacer(Modifier.height(6.dp))
        Text(
            "You have blocked this member. Direct messages and relationship actions are disabled.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
internal fun NexoMemberProfilePrivacyGate(
    canViewProfileDetails: Boolean,
    content: @Composable () -> Unit
) {
    if (canViewProfileDetails) {
        content()
    } else {
        NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(NexoSpacing.sm))
                Text(
                    "This profile is locked or private",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Only approved viewers can see this member’s full profile information, posts and media. Send a friend request to connect if you know them.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
internal fun NexoProfileCount(
    value: Long?,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.clickable(
            enabled = onClick != null,
            onClickLabel = onClick?.let { "Open $label list" },
            role = if (onClick != null) Role.Button else null,
            onClick = { onClick?.invoke() }
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value?.toString() ?: "0",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileDetailRow(
    label: String,
    value: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(3.dp))

        Text(
            value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ProfileMessageCard(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }

    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    NexoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = containerColor
    ) {
        Row(
            modifier = Modifier.padding(NexoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                message,
                modifier = Modifier.weight(1f),
                color = contentColor,
                style = MaterialTheme.typography.bodySmall
            )

            NexoTextButton(onClick = onDismiss) {
                Text("OK", color = contentColor)
            }
        }
    }


}
