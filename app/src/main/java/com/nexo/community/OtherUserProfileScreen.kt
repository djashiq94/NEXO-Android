package com.nexo.community

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FbMemberBlue = Color(0xFF0866FF)
private val FbMemberBlueSoft = Color(0xFFE7F3FF)
private val FbMemberBlueSoftDark = Color(0xFF263951)
private val FbMemberOnlineGreen = Color(0xFF31A24C)

internal class NexoOtherMemberProfileTransientState {
    val isActionLoading = mutableStateOf(false)
    val isMessagingLoading = mutableStateOf(false)
    val errorMessage = mutableStateOf<String?>(null)
    val successMessage = mutableStateOf<String?>(null)
    val incomingRequestId = mutableStateOf<String?>(null)
    val outgoingRequestId = mutableStateOf<String?>(null)
    val showUnfriendDialog = mutableStateOf(false)
    val showBlockDialog = mutableStateOf(false)
}

@Composable
internal fun rememberNexoOtherMemberProfileTransientState(
    userId: String
): NexoOtherMemberProfileTransientState = remember(userId) {
    NexoOtherMemberProfileTransientState()
}

@Composable
fun OtherUserProfileScreen(
    userId: String,
    onBack: () -> Unit,
    onOpenConversation: (String, String) -> Unit = { _, _ -> },
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenPost: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var profile by remember(userId) {
        mutableStateOf<NexoOtherMemberProfile?>(null)
    }
    var extendedDetails by remember(userId) {
        mutableStateOf(NexoProfileExtendedDetails())
    }
    var previewFriends by remember(userId) {
        mutableStateOf<List<NexoFriendListMember>>(emptyList())
    }

    var isLoading by remember(userId) { mutableStateOf(true) }
    val transientState = rememberNexoOtherMemberProfileTransientState(userId)
    var isActionLoading by transientState.isActionLoading
    var isMessagingLoading by transientState.isMessagingLoading
    var errorMessage by transientState.errorMessage
    var successMessage by transientState.successMessage

    var showMemberFriendsDialog by rememberSaveable(userId) { mutableStateOf(false) }
    var memberFriends by remember(userId) { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var memberFriendsLoading by remember(userId) { mutableStateOf(false) }
    var memberFriendsLoadingMore by remember(userId) { mutableStateOf(false) }
    var memberFriendsError by remember(userId) { mutableStateOf<String?>(null) }
    var memberFriendsHasMore by remember(userId) { mutableStateOf(true) }
    var memberRelationshipListType by rememberSaveable(userId) { mutableStateOf("friends") }
    var memberFriendsSearchQuery by rememberSaveable(userId) { mutableStateOf("") }

    var incomingRequestId by transientState.incomingRequestId
    var outgoingRequestId by transientState.outgoingRequestId
    var showUnfriendDialog by transientState.showUnfriendDialog

    var isBlockedByMe by remember(userId) { mutableStateOf(false) }
    var isRestrictedByMe by remember(userId) { mutableStateOf(false) }
    var showBlockDialog by transientState.showBlockDialog
    var showOptionsDialog by remember(userId) { mutableStateOf(false) }
    var showSeeMoreDetailsDialog by remember(userId) { mutableStateOf(false) }
    var viewerMedia by remember(userId) { mutableStateOf<NexoPostAttachment?>(null) }

    var selectedProfileSection by rememberSaveable(userId) {
        mutableStateOf(NexoOtherProfileSectionTab.ALL.key)
    }
    var photosFilter by rememberSaveable(userId) {
        mutableStateOf(NexoProfilePhotosFilter.ALL)
    }

    var isMemberOnline by remember(userId) { mutableStateOf(false) }
    var lastActiveAt by remember(userId) { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun friendlyError(rawMessage: String?, fallback: String): String {
        val raw = rawMessage.orEmpty()
        val normalized = raw.lowercase(Locale.ROOT)
        return when {
            normalized.contains("not accepting private messages") ||
                normalized.contains("cannot send private messages") ||
                normalized.contains("friends only") -> {
                "This member isn't accepting private messages from you. You can send a friend request or check back later."
            }
            normalized.contains("recipient") && normalized.contains("privacy") -> {
                "This member's messaging privacy settings don't allow this conversation."
            }
            normalized.contains("blocked") -> "This conversation isn't available."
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
                normalized.contains("http://") -> fallback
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
                    memberFriends = if (refresh) result.friends else memberFriends + result.friends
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
                val loadedProfile = ProfileRepository.loadOtherMemberProfile(userId)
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

                incomingRequestId = null
                outgoingRequestId = null

                if (loadedProfile.incomingRequestPending) {
                    try {
                        val requests = ProfileRepository.loadIncomingFriendRequests()
                        incomingRequestId = requests.firstOrNull { it.senderUserId == userId }?.requestId
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        incomingRequestId = null
                    }
                }

                if (loadedProfile.outgoingRequestPending) {
                    try {
                        outgoingRequestId = ProfileRepository.getOutgoingFriendRequestId(receiverId = userId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        outgoingRequestId = null
                        errorMessage = "Unable to load the pending friend request."
                    }
                }

                extendedDetails = if (loadedProfile.canViewProfileDetails && !isBlockedByMe) {
                    ProfileRepository.loadExtendedProfileDetails(userId)
                        .getOrDefault(NexoProfileExtendedDetails())
                } else {
                    NexoProfileExtendedDetails()
                }

                previewFriends = if (loadedProfile.canViewProfileDetails && loadedProfile.canViewFriendList && !isBlockedByMe) {
                    runCatching {
                        val res = FriendsRepository.loadMemberFriends(targetUserId = userId, limit = 6, offset = 0)
                        if (res.success) res.friends else emptyList()
                    }.getOrElse { emptyList() }
                } else {
                    emptyList()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                profile = null
                errorMessage = "Unable to load this member's profile. Please try again."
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
                val result = MessagingRepository.startDirectConversation(recipientId = userId)
                if (result.success && !result.data.isNullOrBlank()) {
                    val member = profile
                    val otherUserName = fullDisplayName(member?.firstName, member?.lastName, member?.username)
                    val requestResult = MessagingRepository.loadMyMessageRequests()
                    val pendingRequest = requestResult.data.orEmpty().firstOrNull {
                        it.conversationId == result.data && it.direction == "outgoing" && it.status == "pending"
                    }
                    if (pendingRequest != null) {
                        successMessage = "Message request sent. You can chat after this member accepts."
                    } else {
                        onOpenConversation(result.data, otherUserName)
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
                val result = ProfileRepository.sendFriendRequest(userId)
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
                val result = ProfileRepository.cancelFriendRequest(requestId)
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
                    refreshAfterAction(if (accept) "Friend request accepted." else "Friend request rejected.")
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
                val result = ProfileRepository.followUser(userId)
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
                val result = ProfileRepository.unfollowUser(userId)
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

    LaunchedEffect(userId) {
        loadProfile()
    }

    LaunchedEffect(userId) {
        lastActiveAt = PresenceRepository.getLastActive(userId)
        try {
            PresenceRepository.observeOnlineStatus(userId).collect { online ->
                isMemberOnline = online
                lastActiveAt = if (online) null else PresenceRepository.getLastActive(userId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            isMemberOnline = false
            lastActiveAt = PresenceRepository.getLastActive(userId)
        }
    }

    BackHandler {
        onBack()
    }

    val surfaceBg = MaterialTheme.colorScheme.surface
    val dark = isSystemInDarkTheme()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {
        when {
            isLoading && profile == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceBg)
                        .statusBarsPadding()
                        .padding(horizontal = NexoSpacing.xs, vertical = NexoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoIconActionButton(
                        image = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    NexoHeadingText(
                        "Member Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                NexoLoadingState(
                    message = "Loading member profile…",
                    modifier = Modifier.fillMaxSize()
                )
            }

            profile == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceBg)
                        .statusBarsPadding()
                        .padding(horizontal = NexoSpacing.xs, vertical = NexoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoIconActionButton(
                        image = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    NexoHeadingText(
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
                val displayName = fullDisplayName(member.firstName, member.lastName, member.username)
                val visibleCoverPath = if (member.canViewProfileDetails && !isBlockedByMe) member.coverPhotoUrl else null
                val visibleAvatarPath = if (member.canViewProfileDetails && !isBlockedByMe) member.profilePhotoUrl else null
                val resolvedCoverUrl = rememberResolvedProfilePhotoUrl(member.userId, visibleCoverPath)
                val resolvedAvatarUrl = rememberResolvedProfilePhotoUrl(member.userId, visibleAvatarPath)
                val (effectiveOnline, presenceText) = remember(
                    isBlockedByMe,
                    isRestrictedByMe,
                    isMemberOnline,
                    lastActiveAt
                ) {
                    resolveOtherProfilePresenceDisplay(
                        isBlockedByMe = isBlockedByMe,
                        isRestrictedByMe = isRestrictedByMe,
                        isMemberOnline = isMemberOnline,
                        formattedLastSeen = formatNexoLastSeen(lastActiveAt)
                    )
                }
                val hasActiveNote = member.canViewProfileDetails &&
                    !isBlockedByMe &&
                    isProfileNoteActive(extendedDetails.note)
                val displayProfile = remember(member) { member.toDisplayProfile() }
                val displayPrivateInfo = remember(member) { member.toDisplayPrivateInfo() }
                val experienceInlineEntries = remember(
                    extendedDetails.experienceItems,
                    member.workplace,
                    member.education
                ) {
                    buildProfileExperienceInlineEntries(
                        experienceItems = extendedDetails.experienceItems,
                        legacyWorkplace = member.workplace,
                        legacyEducation = member.education
                    )
                }
                val visibleTabs = remember(member.canViewFriendList) {
                    resolveVisibleOtherProfileTabs(member.canViewFriendList)
                }
                val activeTab = visibleTabs.firstOrNull { it.key == selectedProfileSection }
                    ?: NexoOtherProfileSectionTab.ALL

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // 1. Facebook Cover Photo + Overlapping Avatar + Note + Translucent Top Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surfaceBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(276.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(228.dp)
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0xFF1D4ED8),
                                                Color(0xFF2563EB),
                                                Color(0xFF0F172A)
                                            )
                                        )
                                    )
                                    .clickable(
                                        enabled = !resolvedCoverUrl.isNullOrBlank(),
                                        onClickLabel = "View cover photo",
                                        role = Role.Button
                                    ) {
                                        resolvedCoverUrl?.let { signed ->
                                            viewerMedia = NexoPostAttachment(
                                                attachmentId = "cover-${member.userId}",
                                                postId = "cover-${member.userId}",
                                                mediaType = "image",
                                                mimeType = "image/jpeg",
                                                storageBucket = "nexo-profile-media",
                                                storagePath = visibleCoverPath.orEmpty(),
                                                fileName = "$displayName cover photo",
                                                fileSizeBytes = 0L,
                                                sortOrder = 0,
                                                createdAt = "",
                                                signedUrl = signed
                                            )
                                        }
                                    }
                            ) {
                                if (!resolvedCoverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = resolvedCoverUrl,
                                        contentDescription = "Cover photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(96.dp)
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.55f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Translucent top overlay header: ←  |  Name  |  Refresh  |  •••
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OtherHeroFrostedIconButton(
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        onClick = onBack
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.42f),
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Text(
                                            text = displayName,
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    OtherHeroFrostedIconButton(
                                        icon = Icons.Default.Refresh,
                                        contentDescription = "Refresh profile",
                                        enabled = !isLoading,
                                        onClick = { loadProfile() }
                                    )
                                    OtherHeroFrostedIconButton(
                                        icon = Icons.Default.MoreHoriz,
                                        contentDescription = "Profile options",
                                        onClick = { showOptionsDialog = true }
                                    )
                                }
                            }

                            // Overlapping 118dp circular avatar bottom-left
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 16.dp)
                                    .size(122.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(118.dp)
                                        .align(Alignment.Center)
                                        .clip(CircleShape)
                                        .background(surfaceBg)
                                        .padding(4.dp)
                                        .then(
                                            if (effectiveOnline) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .border(2.5.dp, FbMemberOnlineGreen, CircleShape)
                                                    .padding(3.dp)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(
                                            enabled = !resolvedAvatarUrl.isNullOrBlank(),
                                            onClickLabel = "View profile picture",
                                            role = Role.Button
                                        ) {
                                            resolvedAvatarUrl?.let { signed ->
                                                viewerMedia = NexoPostAttachment(
                                                    attachmentId = "avatar-${member.userId}",
                                                    postId = "avatar-${member.userId}",
                                                    mediaType = "image",
                                                    mimeType = "image/jpeg",
                                                    storageBucket = "nexo-profile-media",
                                                    storagePath = visibleAvatarPath.orEmpty(),
                                                    fileName = "$displayName profile picture",
                                                    fileSizeBytes = 0L,
                                                    sortOrder = 0,
                                                    createdAt = "",
                                                    signedUrl = signed
                                                )
                                            }
                                        }
                                ) {
                                    NexoMessengerMemberAvatar(
                                        userId = member.userId,
                                        displayName = displayName,
                                        rawPhotoPath = visibleAvatarPath,
                                        size = if (effectiveOnline) 104.dp else 110.dp,
                                        isGroup = false,
                                        presenceStatus = if (effectiveOnline) NexoPresenceVisualStatus.ACTIVE else null,
                                        ringBackgroundColor = surfaceBg
                                    )
                                }
                            }

                            // Floating 24h Note bubble overlapping avatar when visible
                            if (hasActiveNote) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 96.dp, bottom = 92.dp, end = 16.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = surfaceBg,
                                        shadowElevation = 6.dp,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.widthIn(max = 216.dp)
                                    ) {
                                        Text(
                                            text = extendedDetails.note?.noteText.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 18.dp, top = 2.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(surfaceBg)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                                    )
                                }
                            }
                        }

                        // 2. Identity Block: Name, Verified, Badges, Presence, Stats, Bio, Work/Edu Summary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NexoHeadingText(
                                    text = displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (member.canViewProfileDetails && !isBlockedByMe && extendedDetails.preferences.verifiedBadgeVisible) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified profile",
                                        tint = FbMemberBlue,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                if (!member.canViewProfileDetails) {
                                    Surface(
                                        color = if (dark) FbMemberBlueSoftDark else FbMemberBlueSoft,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = if (dark) NexoColors.BrandBlueDark else FbMemberBlue,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Locked",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (dark) NexoColors.BrandBlueDark else FbMemberBlue
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                member.username?.takeIf { it.isNotBlank() }?.let { handle ->
                                    Text(
                                        text = "@$handle",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Member #${member.memberId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (member.isFollowedBy) {
                                    Surface(
                                        color = if (dark) FbMemberBlueSoftDark else FbMemberBlueSoft,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Follows you",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (dark) NexoColors.BrandBlueDark else FbMemberBlue,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (member.canViewProfileDetails && !isBlockedByMe && extendedDetails.preferences.proModeEnabled) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Creator",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            // Live Online Status / Last Seen Row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (effectiveOnline) FbMemberOnlineGreen
                                            else MaterialTheme.colorScheme.outline
                                        )
                                )
                                Text(
                                    text = presenceText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (effectiveOnline) FbMemberOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Tappable Friends / Followers / Following inline summary
                            if (member.canViewFriendList && !isBlockedByMe) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                            append(formatCompactProfileCount(member.friendsCount))
                                        }
                                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                            append(" friends")
                                        }
                                        append("  ·  ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                            append(formatCompactProfileCount(member.followersCount))
                                        }
                                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                            append(" followers")
                                        }
                                        append("  ·  ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                            append(formatCompactProfileCount(member.followingCount))
                                        }
                                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                            append(" following")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.clickable(
                                        onClickLabel = "View friends and followers",
                                        role = Role.Button
                                    ) { openMemberRelationshipList("friends") }
                                )
                            }

                            if (member.canViewProfileDetails && !isBlockedByMe) {
                                member.bio?.takeIf { it.isNotBlank() }?.let { bioText ->
                                    Text(
                                        text = bioText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                experienceInlineEntries.take(2).forEach { (type, org) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (type == "education") Icons.Default.School else Icons.Default.Work,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = buildAnnotatedString {
                                                append(if (type == "education") "Studied at " else "Works at ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                                    append(org)
                                                }
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Facebook Member Action Row
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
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

                            val customUrl = validateHttpProfileUrl(extendedDetails.preferences.actionButtonUrl)
                            val customLabel = extendedDetails.preferences.actionButtonLabel.trim()
                            if (member.canViewProfileDetails && !isBlockedByMe && customLabel.isNotBlank() && customUrl != null) {
                                Spacer(Modifier.height(8.dp))
                                val pillBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
                                val pillFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)
                                Surface(
                                    color = pillBg,
                                    contentColor = pillFg,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .clickable(
                                            onClickLabel = customLabel,
                                            role = Role.Button
                                        ) { runCatching { uriHandler.openUri(customUrl) } }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = customLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (isActionLoading) {
                                Spacer(Modifier.height(NexoSpacing.sm))
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    NexoInlineProgressIndicator(
                                        description = "Updating profile relationship",
                                        size = 24.dp
                                    )
                                }
                            }

                            errorMessage?.let { msg ->
                                Spacer(Modifier.height(NexoSpacing.sm))
                                ProfileMessageCard(
                                    message = msg,
                                    isError = true,
                                    onDismiss = { errorMessage = null }
                                )
                            }

                            successMessage?.let { msg ->
                                Spacer(Modifier.height(NexoSpacing.sm))
                                ProfileMessageCard(
                                    message = msg,
                                    isError = false,
                                    onDismiss = { successMessage = null }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // 4. Privacy-gated Content & Facebook Tabs
                    NexoMemberProfilePrivacyGate(
                        canViewProfileDetails = member.canViewProfileDetails
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OtherProfileTabsRow(
                                tabs = visibleTabs,
                                selectedTab = activeTab,
                                onSelectTab = { selectedProfileSection = it.key }
                            )

                            Spacer(Modifier.height(8.dp))

                            when (activeTab) {
                                NexoOtherProfileSectionTab.ALL -> {
                                    NexoAdaptiveTwoPane(
                                        modifier = Modifier.fillMaxWidth(),
                                        primary = {
                                            NexoFacebookProfileDetailsSection(
                                                profile = displayProfile,
                                                privateInfo = displayPrivateInfo,
                                                privacy = null,
                                                links = extendedDetails.links,
                                                experienceItems = extendedDetails.experienceItems,
                                                onEditProfile = {},
                                                onOpenSeeMoreDetails = { showSeeMoreDetailsDialog = true },
                                                onOpenLink = { safeUrl ->
                                                    runCatching { uriHandler.openUri(safeUrl) }
                                                },
                                                onAddOrEditLink = {},
                                                onAddOrEditExperience = { _, _ -> },
                                                isOwnProfile = false
                                            )

                                            if (member.canViewFriendList) {
                                                Spacer(Modifier.height(8.dp))
                                                NexoFacebookProfileFriendsStrip(
                                                    friends = previewFriends,
                                                    totalFriendsCount = member.friendsCount ?: 0L,
                                                    onlineFriendIds = emptySet(),
                                                    onOpenFriends = { openMemberRelationshipList("friends") },
                                                    onOpenMemberProfile = onOpenMemberProfile,
                                                    actionLabel = "See all"
                                                )
                                            }

                                            Spacer(Modifier.height(8.dp))
                                            NexoProfileTimeline(
                                                memberUserId = member.userId,
                                                isOwnProfile = false
                                            )
                                        },
                                        secondary = {
                                            Surface(
                                                color = surfaceBg,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(Modifier.padding(16.dp)) {
                                                    NexoProfileFeaturedSection(
                                                        memberUserId = member.userId,
                                                        isOwnProfile = false
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                    )
                                }

                                NexoOtherProfileSectionTab.REELS -> {
                                    Surface(color = surfaceBg, modifier = Modifier.fillMaxWidth()) {
                                        NexoProfileReelsSection(
                                            memberUserId = member.userId,
                                            isOwnProfile = false,
                                            onOpenMemberProfile = onOpenMemberProfile,
                                            onOpenPost = onOpenPost
                                        )
                                    }
                                }

                                NexoOtherProfileSectionTab.PHOTOS -> {
                                    NexoFacebookProfilePhotosTab(
                                        userId = member.userId,
                                        profile = displayProfile,
                                        selectedFilter = photosFilter,
                                        onSelectFilter = { photosFilter = it },
                                        onEditProfilePhoto = {},
                                        onEditCoverPhoto = {},
                                        isOwnProfile = false
                                    )
                                }

                                NexoOtherProfileSectionTab.VIDEOS -> {
                                    Surface(color = surfaceBg, modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Videos",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            NexoProfileMediaGallery(
                                                memberUserId = member.userId,
                                                isOwnProfile = false,
                                                mediaTypeFilter = "video"
                                            )
                                        }
                                    }
                                }

                                NexoOtherProfileSectionTab.FRIENDS -> {
                                    Surface(color = surfaceBg, modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            NexoHeadingText(
                                                "Connections",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "Explore ${displayName}'s friends, followers, and following lists according to their privacy settings.",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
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
                                            if (previewFriends.isNotEmpty()) {
                                                NexoFacebookProfileFriendsStrip(
                                                    friends = previewFriends,
                                                    totalFriendsCount = member.friendsCount ?: 0L,
                                                    onlineFriendIds = emptySet(),
                                                    onOpenFriends = { openMemberRelationshipList("friends") },
                                                    onOpenMemberProfile = onOpenMemberProfile,
                                                    actionLabel = "See all"
                                                )
                                            } else {
                                                NexoPrimaryButton(
                                                    text = "View friends",
                                                    onClick = { openMemberRelationshipList("friends") },
                                                    containerColor = FbMemberBlue,
                                                    contentColor = Color.White,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }

                                NexoOtherProfileSectionTab.ABOUT -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NexoFacebookProfileDetailsSection(
                                            profile = displayProfile,
                                            privateInfo = displayPrivateInfo,
                                            privacy = null,
                                            links = extendedDetails.links,
                                            experienceItems = extendedDetails.experienceItems,
                                            onEditProfile = {},
                                            onOpenSeeMoreDetails = { showSeeMoreDetailsDialog = true },
                                            onOpenLink = { safeUrl ->
                                                runCatching { uriHandler.openUri(safeUrl) }
                                            },
                                            onAddOrEditLink = {},
                                            onAddOrEditExperience = { _, _ -> },
                                            isOwnProfile = false
                                        )

                                        Surface(color = surfaceBg, modifier = Modifier.fillMaxWidth()) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Member transparency",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                ProfileDetailRow("Member ID", "#${member.memberId}")
                                                member.username?.takeIf { it.isNotBlank() }?.let { handle ->
                                                    ProfileDetailRow("Username", "@$handle")
                                                }
                                                member.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                                                    ProfileDetailRow("Bio", bio)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(30.dp))
                        }
                    }
                }
            }
        }
    }

    if (showOptionsDialog && profile != null) {
        val member = profile!!
        val memberName = fullDisplayName(member.firstName, member.lastName, member.username)
        val shareUrl = buildNexoProfileShareUrl(member.username, member.userId)
        NexoAlertDialog(
            onDismissRequest = { showOptionsDialog = false },
            title = { Text("$memberName's profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfileOptionDialogItem(
                        icon = Icons.Default.ContentCopy,
                        label = "Copy profile link"
                    ) {
                        clipboardManager.setText(AnnotatedString(shareUrl))
                        showOptionsDialog = false
                        successMessage = "Profile link copied to clipboard."
                    }
                    ProfileOptionDialogItem(
                        icon = Icons.Default.Share,
                        label = "Share profile"
                    ) {
                        showOptionsDialog = false
                        runCatching {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "$memberName on NEXO: $shareUrl")
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share profile"))
                        }
                    }
                    if (member.canViewFriendList && !isBlockedByMe) {
                        ProfileOptionDialogItem(
                            icon = Icons.Default.People,
                            label = "View friends & followers"
                        ) {
                            showOptionsDialog = false
                            openMemberRelationshipList("friends")
                        }
                    }
                    HorizontalDivider()
                    ProfileOptionDialogItem(
                        icon = Icons.Default.Shield,
                        label = if (isRestrictedByMe) "Remove restriction" else "Restrict profile",
                        enabled = !isBlockedByMe && !isActionLoading
                    ) {
                        showOptionsDialog = false
                        updateMemberRestrictionStatus(!isRestrictedByMe)
                    }
                    ProfileOptionDialogItem(
                        icon = Icons.Default.Block,
                        label = if (isBlockedByMe) "Unblock member" else "Block member",
                        destructive = !isBlockedByMe,
                        enabled = !isActionLoading
                    ) {
                        showOptionsDialog = false
                        if (isBlockedByMe) updateMemberBlockStatus(false)
                        else showBlockDialog = true
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showOptionsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSeeMoreDetailsDialog && profile != null) {
        val member = profile!!
        NexoProfileSeeMoreDetailsDialog(
            profile = member.toDisplayProfile(),
            privateInfo = member.toDisplayPrivateInfo(),
            links = extendedDetails.links,
            experienceItems = extendedDetails.experienceItems,
            onEditProfile = {},
            onDismiss = { showSeeMoreDetailsDialog = false },
            isOwnProfile = false
        )
    }

    viewerMedia?.let { media ->
        NexoMediaViewer(media = media, onDismiss = { viewerMedia = null })
    }

    if (showMemberFriendsDialog) {
        NexoMemberRelationshipListDialog(
            memberName = memberNameForRelationshipDialog(profile),
            listType = memberRelationshipListType,
            members = memberFriends,
            isLoading = memberFriendsLoading,
            isLoadingMore = memberFriendsLoadingMore,
            error = memberFriendsError,
            hasMore = memberFriendsHasMore,
            searchQuery = memberFriendsSearchQuery,
            onSearchQueryChange = { memberFriendsSearchQuery = it },
            onLoadMore = { loadMemberFriends(refresh = false) },
            onRetry = {
                loadMemberFriends(
                    refresh = memberFriends.isEmpty(),
                    listType = memberRelationshipListType
                )
            },
            onDismiss = { showMemberFriendsDialog = false }
        )
    }

    if (showUnfriendDialog) {
        val memberName = memberNameForRelationshipDialog(profile)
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
        val memberName = memberNameForRelationshipDialog(profile)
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

@Composable
private fun OtherHeroFrostedIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.42f),
        shape = CircleShape,
        modifier = Modifier
            .size(38.dp)
            .clickable(
                enabled = enabled,
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun OtherProfileTabsRow(
    tabs: List<NexoOtherProfileSectionTab>,
    selectedTab: NexoOtherProfileSectionTab,
    onSelectTab: (NexoOtherProfileSectionTab) -> Unit
) {
    val dark = isSystemInDarkTheme()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val bg = when {
                    isSelected && dark -> FbMemberBlueSoftDark
                    isSelected -> FbMemberBlueSoft
                    else -> Color.Transparent
                }
                val fg = when {
                    isSelected && dark -> NexoColors.BrandBlueDark
                    isSelected -> FbMemberBlue
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = bg,
                    contentColor = fg,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .semantics { selected = isSelected }
                        .clickable(
                            onClickLabel = "Show ${tab.label} tab",
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun ProfileOptionDialogItem(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                enabled = enabled,
                onClickLabel = label,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}

private fun formatNexoLastSeen(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return "Last seen unavailable"
    return try {
        val instant = try {
            Instant.parse(timestamp)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            java.time.OffsetDateTime.parse(timestamp).toInstant()
        }
        val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault())
        "Last seen " + instant.atZone(ZoneId.systemDefault()).format(formatter)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        "Last seen unavailable"
    }
}

@Composable
internal fun NexoMemberProfileRoute(
    userId: String?,
    onBack: () -> Unit,
    onOpenConversation: (String, String) -> Unit,
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenPost: (String) -> Unit = {},
    profileContent: @Composable (
        String,
        () -> Unit,
        (String, String) -> Unit
    ) -> Unit = { memberId, back, openConversation ->
        OtherUserProfileScreen(
            userId = memberId,
            onBack = back,
            onOpenConversation = openConversation,
            onOpenMemberProfile = onOpenMemberProfile,
            onOpenPost = onOpenPost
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
    val dark = isSystemInDarkTheme()
    val neutralBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val neutralFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)
    val softBlueBg = if (dark) FbMemberBlueSoftDark else FbMemberBlueSoft
    val softBlueFg = if (dark) NexoColors.BrandBlueDark else FbMemberBlue
    val relationshipActionsEnabled = !isBlockedByMe && !isActionLoading && !isMessagingLoading

    // Primary Facebook Action Row: Friendship Status + Message
    when {
        member.isFriend -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoPrimaryButton(
                    text = "Friends",
                    onClick = onFriendButton,
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = relationshipActionsEnabled,
                    containerColor = neutralBg,
                    contentColor = neutralFg,
                    leadingIcon = { Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                )
                NexoPrimaryButton(
                    text = "Message",
                    onClick = onMessage,
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = !isBlockedByMe && !isActionLoading,
                    loading = isMessagingLoading,
                    containerColor = FbMemberBlue,
                    contentColor = Color.White,
                    leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                )
            }
        }

        member.incomingRequestPending -> {
            if (hasIncomingRequestId) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoPrimaryButton(
                        text = "Accept",
                        onClick = { onRespondToRequest(true) },
                        modifier = Modifier.weight(1f).height(40.dp),
                        enabled = relationshipActionsEnabled,
                        containerColor = FbMemberBlue,
                        contentColor = Color.White,
                        leadingIcon = { Icon(Icons.Default.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    )
                    NexoOutlinedActionButton(
                        text = "Reject",
                        onClick = { onRespondToRequest(false) },
                        modifier = Modifier.weight(1f).height(40.dp),
                        enabled = relationshipActionsEnabled
                    )
                }
            } else {
                NexoOutlinedActionButton(
                    text = "Friend request received",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    enabled = false
                )
            }
            Spacer(Modifier.height(8.dp))
            NexoPrimaryButton(
                text = "Message",
                onClick = onMessage,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                enabled = !isBlockedByMe && !isActionLoading,
                loading = isMessagingLoading,
                containerColor = neutralBg,
                contentColor = neutralFg,
                leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            )
        }

        member.outgoingRequestPending -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasOutgoingRequestId) {
                    NexoOutlinedActionButton(
                        text = "Cancel Request",
                        onClick = onCancelRequest,
                        modifier = Modifier.weight(1f).height(40.dp),
                        enabled = relationshipActionsEnabled
                    )
                } else {
                    NexoOutlinedActionButton(
                        text = "Request Pending",
                        onClick = {},
                        modifier = Modifier.weight(1f).height(40.dp),
                        enabled = false
                    )
                }
                NexoPrimaryButton(
                    text = "Message",
                    onClick = onMessage,
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = !isBlockedByMe && !isActionLoading,
                    loading = isMessagingLoading,
                    containerColor = FbMemberBlue,
                    contentColor = Color.White,
                    leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                )
            }
        }

        else -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoPrimaryButton(
                    text = "Add Friend",
                    onClick = onSendFriendRequest,
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = relationshipActionsEnabled,
                    containerColor = FbMemberBlue,
                    contentColor = Color.White,
                    leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                )
                NexoPrimaryButton(
                    text = "Message",
                    onClick = onMessage,
                    modifier = Modifier.weight(1f).height(40.dp),
                    enabled = !isBlockedByMe && !isActionLoading,
                    loading = isMessagingLoading,
                    containerColor = neutralBg,
                    contentColor = neutralFg,
                    leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                )
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    // Secondary Facebook Action Row: Follow/Following + Restrict + Block
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexoPrimaryButton(
            text = if (member.isFollowing) "Following" else "Follow",
            onClick = onToggleFollow,
            modifier = Modifier.weight(1f).height(38.dp),
            enabled = relationshipActionsEnabled,
            containerColor = if (member.isFollowing) softBlueBg else neutralBg,
            contentColor = if (member.isFollowing) softBlueFg else neutralFg,
            leadingIcon = {
                Icon(
                    imageVector = if (member.isFollowing) Icons.Default.Check else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        )
        NexoTextButton(
            onClick = onToggleRestriction,
            enabled = !isActionLoading && !isMessagingLoading && !isBlockedByMe
        ) {
            Text(
                text = if (isRestrictedByMe) "Remove restriction" else "Restrict",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        NexoTextButton(
            onClick = onToggleBlock,
            enabled = !isActionLoading && !isMessagingLoading
        ) {
            Text(
                text = if (isBlockedByMe) "Unblock" else "Block",
                color = MaterialTheme.colorScheme.error,
                maxLines = 1
            )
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
        val dark = isSystemInDarkTheme()
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (dark) FbMemberBlueSoftDark else FbMemberBlueSoft,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = if (dark) NexoColors.BrandBlueDark else FbMemberBlue
                        )
                    }
                }
                Text(
                    text = "This profile is locked or private",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Only approved viewers can see this member’s full profile information, posts and media. Send a friend request to connect if you know them.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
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
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                enabled = onClick != null,
                onClickLabel = onClick?.let { "Open $label list" },
                role = if (onClick != null) Role.Button else null,
                onClick = { onClick?.invoke() }
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            formatCompactProfileCount(value),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = FbMemberBlue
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
            .padding(vertical = 5.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = FbMemberBlue,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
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
