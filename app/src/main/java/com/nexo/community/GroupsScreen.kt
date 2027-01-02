package com.nexo.community

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

private val FbGroupsBlue = Color(0xFF0866FF)
private val FbGroupsBlueSoft = Color(0xFFE7F3FF)
private val FbGroupsBlueSoftDark = Color(0xFF263951)

private suspend fun prepareGroupAvatar(context: Context, uri: Uri): ByteArray =
    withContext(Dispatchers.IO) {
        val source = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: throw IllegalStateException("Android could not read this photo.")

        val scale = minOf(1f, 1280f / max(source.width, source.height))
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else source

        var quality = 86
        var bytes: ByteArray
        do {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            bytes = output.toByteArray()
            quality -= 8
        } while (bytes.size > 5 * 1024 * 1024 && quality >= 46)

        if (bitmap !== source) bitmap.recycle()
        source.recycle()

        require(bytes.size <= 5 * 1024 * 1024) {
            "Please choose a smaller group photo."
        }
        bytes
    }

@Composable
fun GroupsScreen(
    onOpenGroup: (String, String) -> Unit,
    openInvitationsInitially: Boolean = false,
    onInitialInvitationsShown: () -> Unit = {},
    loadGroups: suspend () -> List<NexoGroupSummary> = { GroupRepository.loadMyGroups() },
    loadInvitations: suspend () -> List<NexoGroupInvitation> = { GroupRepository.loadMyInvitations() },
    createGroup: suspend (String, String?) -> Unit = { title, description ->
        GroupRepository.createGroup(title, description)
        Unit
    },
    onOpenGroupFeed: ((NexoGroupSummary) -> Unit)? = null,
    onOpenEvents: () -> Unit = {},
    onOpenMemberProfile: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<NexoGroupSummary>>(emptyList()) }
    var groupPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var invitations by remember { mutableStateOf<List<NexoGroupInvitation>>(emptyList()) }
    var groupsLoading by remember { mutableStateOf(true) }
    var invitationsLoading by remember { mutableStateOf(true) }
    var groupsError by remember { mutableStateOf<String?>(null) }
    var invitationsError by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var createError by remember { mutableStateOf<String?>(null) }
    var showInvitations by rememberSaveable { mutableStateOf(false) }
    var selectedHubTab by rememberSaveable { mutableStateOf(NexoGroupsHubTab.MY_GROUPS) }
    var groupSearchText by rememberSaveable { mutableStateOf("") }
    var createDialog by remember { mutableStateOf(false) }
    var leaveTarget by remember { mutableStateOf<NexoGroupSummary?>(null) }
    var manageTarget by remember { mutableStateOf<NexoGroupSummary?>(null) }
    var activeFeedGroupId by rememberSaveable { mutableStateOf<String?>(null) }

    // For you aggregated feed state (loaded on demand when "For you" tab is selected)
    var forYouPosts by remember { mutableStateOf<List<NexoAggregatedGroupPost>>(emptyList()) }
    var forYouLoading by remember { mutableStateOf(false) }
    var forYouError by remember { mutableStateOf<String?>(null) }

    // Group Events preview state (loaded on demand when "Events" tab is selected)
    var upcomingEvents by remember { mutableStateOf<List<NexoEventItem>>(emptyList()) }
    var eventsLoading by remember { mutableStateOf(false) }
    var eventsError by remember { mutableStateOf<String?>(null) }

    val activeFeedGroup = remember(activeFeedGroupId, groups) {
        activeFeedGroupId?.let { id -> groups.firstOrNull { it.conversation.id == id } }
    }

    suspend fun loadGroupsNow() {
        groupsLoading = true
        groupsError = null
        try {
            groups = loadGroups()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            groupsError = e.message ?: "Groups could not be loaded."
        } finally {
            groupsLoading = false
        }
    }

    suspend fun loadInvitationsNow() {
        invitationsLoading = true
        invitationsError = null
        try {
            invitations = loadInvitations()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            invitationsError = e.message ?: "Group invitations could not be loaded."
        } finally {
            invitationsLoading = false
        }
    }

    suspend fun loadForYouNow() {
        if (groups.isEmpty()) {
            forYouPosts = emptyList()
            forYouError = null
            return
        }
        forYouLoading = true
        forYouError = null
        try {
            val targetGroups = groups.take(10)
            val perGroup = coroutineScope {
                targetGroups.map { g ->
                    async {
                        g.conversation.id to CommunityGroupFeedRepository
                            .loadPosts(g.conversation.id, NexoGroupFeedTab.DISCUSSION, limit = 6, offset = 0)
                            .getOrDefault(emptyList())
                    }
                }.awaitAll()
            }.toMap()
            forYouPosts = mergeForYouGroupFeedPosts(targetGroups, perGroup, limit = 30)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            forYouError = e.message ?: "Could not load your group feed."
        } finally {
            forYouLoading = false
        }
    }

    suspend fun loadEventsNow() {
        eventsLoading = true
        eventsError = null
        try {
            EventsRepository.loadEvents(NexoEventsFilter.UPCOMING, limit = 15, offset = 0)
                .onSuccess { upcomingEvents = it }
                .onFailure { err -> eventsError = err.message ?: "Could not load events." }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            eventsLoading = false
        }
    }

    suspend fun refresh() {
        // These are independent reads. One failing must not hide the data
        // returned successfully by the other pane.
        coroutineScope {
            launch { loadGroupsNow() }
            launch { loadInvitationsNow() }
        }
        when (selectedHubTab) {
            NexoGroupsHubTab.FOR_YOU -> loadForYouNow()
            NexoGroupsHubTab.EVENTS -> loadEventsNow()
            else -> Unit
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LaunchedEffect(selectedHubTab, groups.size) {
        if (selectedHubTab == NexoGroupsHubTab.FOR_YOU && !groupsLoading) {
            loadForYouNow()
        } else if (selectedHubTab == NexoGroupsHubTab.EVENTS) {
            loadEventsNow()
        }
    }

    val normalizedGroupSearch = groupSearchText.trim()
    val visibleGroups = remember(groups, normalizedGroupSearch) {
        if (normalizedGroupSearch.isBlank()) {
            groups
        } else {
            groups.filter { group ->
                group.conversation.title.orEmpty().contains(normalizedGroupSearch, ignoreCase = true) ||
                    group.conversation.description.orEmpty().contains(normalizedGroupSearch, ignoreCase = true)
            }
        }
    }
    val isFilteringGroups = normalizedGroupSearch.isNotBlank()

    // Group avatar paths are private. Resolve short-lived URLs only after the
    // member's active membership has been confirmed by GroupRepository.
    LaunchedEffect(groups.map { it.conversation.id to it.conversation.avatarPath }) {
        val signed = mutableMapOf<String, String>()
        groups.forEach { group ->
            val path = group.conversation.avatarPath?.takeIf { it.isNotBlank() }
                ?: return@forEach
            try {
                GroupRepository.getMyGroupAvatarSignedUrl(group.conversation.id, path)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { signed[group.conversation.id] = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the branded initials/icon fallback when a photo is unavailable.
            }
        }
        groupPhotoUrls = signed
    }

    LaunchedEffect(openInvitationsInitially) {
        if (openInvitationsInitially) {
            showInvitations = true
            selectedHubTab = NexoGroupsHubTab.INVITATIONS
            onInitialInvitationsShown()
        }
    }

    fun respondToInvitation(invitation: NexoGroupInvitation, accept: Boolean) {
        scope.launch {
            working = true
            actionError = null
            try {
                if (accept) {
                    GroupRepository.acceptInvitation(invitation.invitationId)
                } else {
                    GroupRepository.declineInvitation(invitation.invitationId)
                }
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                actionError = e.message ?: if (accept) {
                    "Could not accept invitation."
                } else {
                    "Could not decline invitation."
                }
            } finally {
                working = false
            }
        }
    }

    val openFeed: (NexoGroupSummary) -> Unit = { group ->
        if (onOpenGroupFeed != null) {
            onOpenGroupFeed(group)
        } else {
            activeFeedGroupId = group.conversation.id
        }
    }

    if (onOpenGroupFeed == null) {
        activeFeedGroup?.let { feedGroup ->
            NexoCommunityGroupFeedScreen(
                group = feedGroup,
                fullScreenInsets = false,
                onBack = { activeFeedGroupId = null },
                onOpenGroupChat = {
                    activeFeedGroupId = null
                    onOpenGroup(
                        feedGroup.conversation.id,
                        feedGroup.conversation.title ?: "NEXO Group"
                    )
                },
                onOpenMemberProfile = onOpenMemberProfile
            )
            return
        }
    }

    val dark = isSystemInDarkTheme()
    val neutralPillBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val neutralPillFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
            .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        // Facebook-style Groups Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Groups",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Communities, discussions & events",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { if (!working) scope.launch { refresh() } },
                enabled = !working
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh groups"
                )
            }
            Button(
                onClick = { createError = null; createDialog = true },
                enabled = !working,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FbGroupsBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Create", fontWeight = FontWeight.SemiBold)
            }
        }

        actionError?.let { message ->
            NexoInlineError(message, modifier = Modifier.fillMaxWidth())
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val foldLayout = LocalNexoFoldLayoutInfo.current
            val useTwoPane = shouldUseNexoTwoPane(maxWidth, 840.dp, foldLayout)
            val paneGap = resolveNexoTwoPaneGap(NexoSpacing.lg, foldLayout)

            when {
                useTwoPane -> {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(paneGap),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.65f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GroupsHubPill(
                                    label = "My groups (${groups.size})",
                                    icon = Icons.Default.Groups,
                                    selected = selectedHubTab != NexoGroupsHubTab.FOR_YOU && selectedHubTab != NexoGroupsHubTab.EVENTS,
                                    onClick = {
                                        showInvitations = false
                                        selectedHubTab = NexoGroupsHubTab.MY_GROUPS
                                    }
                                )
                                GroupsHubPill(
                                    label = "For you",
                                    icon = Icons.Default.DynamicFeed,
                                    selected = selectedHubTab == NexoGroupsHubTab.FOR_YOU,
                                    onClick = {
                                        showInvitations = false
                                        selectedHubTab = NexoGroupsHubTab.FOR_YOU
                                    }
                                )
                                GroupsHubPill(
                                    label = "Events",
                                    icon = Icons.Default.Event,
                                    selected = selectedHubTab == NexoGroupsHubTab.EVENTS,
                                    onClick = {
                                        showInvitations = false
                                        selectedHubTab = NexoGroupsHubTab.EVENTS
                                    }
                                )
                            }

                            when (selectedHubTab) {
                                NexoGroupsHubTab.FOR_YOU -> {
                                    GroupForYouFeedContent(
                                        modifier = Modifier.weight(1f),
                                        posts = forYouPosts,
                                        groupPhotoUrls = groupPhotoUrls,
                                        loading = forYouLoading,
                                        error = forYouError,
                                        onRetry = { scope.launch { loadForYouNow() } },
                                        onOpenGroupFeed = openFeed
                                    )
                                }
                                NexoGroupsHubTab.EVENTS -> {
                                    GroupEventsPreviewContent(
                                        modifier = Modifier.weight(1f),
                                        events = upcomingEvents,
                                        loading = eventsLoading,
                                        error = eventsError,
                                        onRetry = { scope.launch { loadEventsNow() } },
                                        onOpenFullEvents = onOpenEvents
                                    )
                                }
                                else -> {
                                    GroupSearchField(
                                        value = groupSearchText,
                                        onValueChange = { groupSearchText = it }
                                    )
                                    GroupListSectionContent(
                                        modifier = Modifier.weight(1f),
                                        groups = visibleGroups,
                                        allGroupsCount = groups.size,
                                        searchActive = isFilteringGroups,
                                        groupPhotoUrls = groupPhotoUrls,
                                        loading = groupsLoading,
                                        error = groupsError,
                                        neutralBg = neutralPillBg,
                                        neutralFg = neutralPillFg,
                                        onRetry = { if (!groupsLoading) scope.launch { loadGroupsNow() } },
                                        onLeave = { leaveTarget = it },
                                        onManage = { manageTarget = it },
                                        onOpenFeed = openFeed,
                                        onOpen = { group ->
                                            onOpenGroup(group.conversation.id, group.conversation.title ?: "NEXO Group")
                                        }
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Invitations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${invitations.size} pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            GroupInvitationSectionContent(
                                modifier = Modifier.weight(1f),
                                invitations = invitations,
                                loading = invitationsLoading,
                                error = invitationsError,
                                onRetry = { if (!invitationsLoading) scope.launch { loadInvitationsNow() } },
                                working = working,
                                neutralBg = neutralPillBg,
                                neutralFg = neutralPillFg,
                                onAccept = { respondToInvitation(it, true) },
                                onDecline = { respondToInvitation(it, false) }
                            )
                        }
                    }
                }

                else -> {
                    val activeTab = if (showInvitations) NexoGroupsHubTab.INVITATIONS else selectedHubTab
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GroupsHubPill(
                                label = "My groups (${groups.size})",
                                icon = Icons.Default.Groups,
                                selected = activeTab == NexoGroupsHubTab.MY_GROUPS,
                                onClick = {
                                    showInvitations = false
                                    selectedHubTab = NexoGroupsHubTab.MY_GROUPS
                                }
                            )
                            GroupsHubPill(
                                label = "For you",
                                icon = Icons.Default.DynamicFeed,
                                selected = activeTab == NexoGroupsHubTab.FOR_YOU,
                                onClick = {
                                    showInvitations = false
                                    selectedHubTab = NexoGroupsHubTab.FOR_YOU
                                }
                            )
                            GroupsHubPill(
                                label = "Invitations (${invitations.size})",
                                icon = null,
                                selected = activeTab == NexoGroupsHubTab.INVITATIONS,
                                onClick = {
                                    showInvitations = true
                                    selectedHubTab = NexoGroupsHubTab.INVITATIONS
                                }
                            )
                            GroupsHubPill(
                                label = "Events",
                                icon = Icons.Default.Event,
                                selected = activeTab == NexoGroupsHubTab.EVENTS,
                                onClick = {
                                    showInvitations = false
                                    selectedHubTab = NexoGroupsHubTab.EVENTS
                                }
                            )
                        }

                        when (activeTab) {
                            NexoGroupsHubTab.INVITATIONS -> {
                                GroupInvitationSectionContent(
                                    modifier = Modifier.weight(1f),
                                    invitations = invitations,
                                    loading = invitationsLoading,
                                    error = invitationsError,
                                    onRetry = { if (!invitationsLoading) scope.launch { loadInvitationsNow() } },
                                    working = working,
                                    neutralBg = neutralPillBg,
                                    neutralFg = neutralPillFg,
                                    onAccept = { respondToInvitation(it, true) },
                                    onDecline = { respondToInvitation(it, false) }
                                )
                            }
                            NexoGroupsHubTab.FOR_YOU -> {
                                GroupForYouFeedContent(
                                    modifier = Modifier.weight(1f),
                                    posts = forYouPosts,
                                    groupPhotoUrls = groupPhotoUrls,
                                    loading = forYouLoading,
                                    error = forYouError,
                                    onRetry = { scope.launch { loadForYouNow() } },
                                    onOpenGroupFeed = openFeed
                                )
                            }
                            NexoGroupsHubTab.EVENTS -> {
                                GroupEventsPreviewContent(
                                    modifier = Modifier.weight(1f),
                                    events = upcomingEvents,
                                    loading = eventsLoading,
                                    error = eventsError,
                                    onRetry = { scope.launch { loadEventsNow() } },
                                    onOpenFullEvents = onOpenEvents
                                )
                            }
                            NexoGroupsHubTab.MY_GROUPS -> {
                                GroupSearchField(
                                    value = groupSearchText,
                                    onValueChange = { groupSearchText = it }
                                )
                                GroupListSectionContent(
                                    modifier = Modifier.weight(1f),
                                    groups = visibleGroups,
                                    allGroupsCount = groups.size,
                                    searchActive = isFilteringGroups,
                                    groupPhotoUrls = groupPhotoUrls,
                                    loading = groupsLoading,
                                    error = groupsError,
                                    neutralBg = neutralPillBg,
                                    neutralFg = neutralPillFg,
                                    onRetry = { if (!groupsLoading) scope.launch { loadGroupsNow() } },
                                    onLeave = { leaveTarget = it },
                                    onManage = { manageTarget = it },
                                    onOpenFeed = openFeed,
                                    onOpen = { group ->
                                        onOpenGroup(group.conversation.id, group.conversation.title ?: "NEXO Group")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (createDialog) {
        CreateNexoGroupDialog(
            enabled = !working,
            errorMessage = createError,
            onClearError = { createError = null },
            onDismiss = {
                if (!working) {
                    createDialog = false
                    createError = null
                }
            },
            onCreate = { title, description ->
                scope.launch {
                    working = true
                    createError = null
                    try {
                        createGroup(title, description)
                        createDialog = false
                        createError = null
                        showInvitations = false
                        selectedHubTab = NexoGroupsHubTab.MY_GROUPS
                        refresh()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        createError = e.message ?: "Group could not be created."
                    } finally { working = false }
                }
            }
        )
    }

    manageTarget?.let { group ->
        GroupManagementDialog(
            group = group,
            onDismiss = { manageTarget = null },
            onChanged = { scope.launch { refresh() } }
        )
    }

    leaveTarget?.let { group ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!working) leaveTarget = null },
            title = "Leave group?",
            message = "You will leave ${group.conversation.title ?: "this group"}. A sole group admin must promote another admin before leaving.",
            confirmLabel = "Leave group",
            dismissLabel = "Cancel",
            destructive = true,
            loading = working,
            onConfirm = {
                if (!working) {
                    scope.launch {
                        working = true
                        actionError = null
                        try {
                            GroupRepository.leaveGroup(group.conversation.id)
                            leaveTarget = null
                            refresh()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            actionError = e.message ?: "Could not leave group."
                        } finally {
                            working = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun GroupsHubPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val bg = when {
        selected && dark -> FbGroupsBlueSoftDark
        selected -> FbGroupsBlueSoft
        dark -> Color(0xFF3A3B3C)
        else -> Color(0xFFE4E6EB)
    }
    val fg = when {
        selected && dark -> NexoColors.BrandBlueDark
        selected -> FbGroupsBlue
        dark -> Color(0xFFE4E6EB)
        else -> Color(0xFF050505)
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .semantics { this.selected = selected }
            .clickable(
                onClickLabel = label,
                role = Role.Tab,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GroupSearchField(
    value: String,
    onValueChange: (String) -> Unit
) {
    NexoOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("groups-search"),
        singleLine = true,
        label = { Text("Search your groups") },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
        }
    )
}

@Composable
private fun GroupListSectionContent(
    modifier: Modifier = Modifier,
    groups: List<NexoGroupSummary>,
    allGroupsCount: Int,
    searchActive: Boolean = false,
    groupPhotoUrls: Map<String, String>,
    loading: Boolean,
    error: String?,
    neutralBg: Color,
    neutralFg: Color,
    onRetry: () -> Unit,
    onLeave: (NexoGroupSummary) -> Unit,
    onManage: (NexoGroupSummary) -> Unit,
    onOpenFeed: (NexoGroupSummary) -> Unit,
    onOpen: (NexoGroupSummary) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
        if (loading && groups.isEmpty()) {
            NexoLoadingState(
                message = "Loading groups…",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else {
            if (loading) {
                NexoInlineProgressIndicator(
                    description = "Refreshing groups",
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            error?.let { message ->
                NexoErrorState(
                    message = message,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (error == null || groups.isNotEmpty()) {
                GroupListContent(
                    modifier = Modifier.weight(1f),
                    groups = groups,
                    showQuickShelf = !searchActive && allGroupsCount > 1,
                    searchActive = searchActive,
                    groupPhotoUrls = groupPhotoUrls,
                    neutralBg = neutralBg,
                    neutralFg = neutralFg,
                    onLeave = onLeave,
                    onManage = onManage,
                    onOpenFeed = onOpenFeed,
                    onOpen = onOpen
                )
            }
        }
    }
}

@Composable
private fun GroupInvitationSectionContent(
    modifier: Modifier = Modifier,
    invitations: List<NexoGroupInvitation>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    working: Boolean,
    neutralBg: Color,
    neutralFg: Color,
    onAccept: (NexoGroupInvitation) -> Unit,
    onDecline: (NexoGroupInvitation) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
        if (loading && invitations.isEmpty()) {
            NexoLoadingState(
                message = "Loading invitations…",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        } else {
            if (loading) {
                NexoInlineProgressIndicator(
                    description = "Refreshing group invitations",
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            error?.let { message ->
                NexoErrorState(
                    message = message,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (error == null || invitations.isNotEmpty()) {
                GroupInvitationListContent(
                    modifier = Modifier.weight(1f),
                    invitations = invitations,
                    working = working,
                    neutralBg = neutralBg,
                    neutralFg = neutralFg,
                    onAccept = onAccept,
                    onDecline = onDecline
                )
            }
        }
    }
}

@Composable
private fun GroupForYouFeedContent(
    modifier: Modifier = Modifier,
    posts: List<NexoAggregatedGroupPost>,
    groupPhotoUrls: Map<String, String>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenGroupFeed: (NexoGroupSummary) -> Unit
) {
    when {
        loading && posts.isEmpty() -> {
            NexoLoadingState(
                message = "Loading your groups feed…",
                modifier = modifier.fillMaxWidth()
            )
        }
        error != null && posts.isEmpty() -> {
            NexoErrorState(message = error, onRetry = onRetry, modifier = modifier.fillMaxWidth())
        }
        posts.isEmpty() -> {
            NexoEmptyState(
                title = "Your Groups For You feed is empty",
                message = "Recent posts across groups you belong to will appear here.",
                icon = Icons.Default.DynamicFeed,
                modifier = modifier.fillMaxWidth()
            )
        }
        else -> {
            LazyColumn(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(posts, key = { it.post.postId }) { item ->
                    val groupTitle = item.group.conversation.title?.takeIf { it.isNotBlank() } ?: "NEXO Group"
                    NexoSurfaceCard(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenGroupFeed(item.group) }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NexoAvatar(
                                    imageUrl = groupPhotoUrls[item.group.conversation.id],
                                    displayName = groupTitle,
                                    size = 38.dp,
                                    fallbackIcon = Icons.Default.Groups
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = groupTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.post.authorName} · ${formatNexoLocalTimestamp(item.post.createdAt) ?: "Recent"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Visit",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = FbGroupsBlue
                                )
                            }
                            Text(
                                text = item.post.content,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.post.reactionCount} reactions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${item.post.commentCount} comments",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupEventsPreviewContent(
    modifier: Modifier = Modifier,
    events: List<NexoEventItem>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenFullEvents: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NexoPrimaryButton(
            text = "Open full Events hub",
            onClick = onOpenFullEvents,
            containerColor = FbGroupsBlue,
            contentColor = Color.White,
            leadingIcon = { Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.fillMaxWidth()
        )
        when {
            loading && events.isEmpty() -> {
                NexoLoadingState(
                    message = "Loading upcoming events…",
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
            error != null && events.isEmpty() -> {
                NexoErrorState(message = error, onRetry = onRetry, modifier = Modifier.fillMaxWidth())
            }
            events.isEmpty() -> {
                NexoEmptyState(
                    title = "No upcoming events",
                    message = "Create or RSVP to events in the full Events hub.",
                    icon = Icons.Default.Event,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(events, key = { it.eventId }) { event ->
                        val (month, day) = remember(event.startsAt) { extractNexoEventMonthDay(event.startsAt) }
                        NexoSurfaceCard(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFullEvents)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (dark) FbGroupsBlueSoftDark else FbGroupsBlueSoft,
                                    modifier = Modifier.size(width = 52.dp, height = 56.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = month,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (dark) NexoColors.BrandBlueDark else FbGroupsBlue
                                        )
                                        Text(
                                            text = day,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatNexoEventDateTime(event.startsAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FbGroupsBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (event.isOnline) Icons.Default.Videocam else Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (event.isOnline) "Online event" else event.locationText.ifBlank { "Location TBD" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupListContent(
    modifier: Modifier = Modifier,
    groups: List<NexoGroupSummary>,
    showQuickShelf: Boolean = false,
    searchActive: Boolean = false,
    groupPhotoUrls: Map<String, String>,
    neutralBg: Color,
    neutralFg: Color,
    onLeave: (NexoGroupSummary) -> Unit,
    onManage: (NexoGroupSummary) -> Unit,
    onOpenFeed: (NexoGroupSummary) -> Unit,
    onOpen: (NexoGroupSummary) -> Unit
) {
    val dark = isSystemInDarkTheme()
    if (groups.isEmpty()) {
        NexoEmptyState(
            title = if (searchActive) "No matching groups" else "No groups yet",
            message = if (searchActive) {
                "Try another group name or description."
            } else {
                "Create a group or accept an invitation to get started."
            },
            icon = if (searchActive) Icons.Default.Search else Icons.Default.Groups
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showQuickShelf) {
                item(key = "your-groups-quick-shelf") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(groups, key = { "shelf-" + it.conversation.id }) { group ->
                            val photo = groupPhotoUrls[group.conversation.id]
                            val title = group.conversation.title ?: "Group"
                            Column(
                                modifier = Modifier
                                    .width(84.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenFeed(group) },
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF0866FF), Color(0xFF1E40AF))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!photo.isNullOrBlank()) {
                                        AsyncImage(
                                            model = photo,
                                            contentDescription = title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Groups,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            items(groups, key = { it.conversation.id }) { group ->
                val groupTitle = group.conversation.title ?: "Untitled group"
                val coverUrl = groupPhotoUrls[group.conversation.id]
                val roleLabel = group.myRole.replaceFirstChar { it.uppercase() }

                NexoSurfaceCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        // Visual Facebook Cover Strip
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0866FF), Color(0xFF2563EB), Color(0xFF0F172A))
                                    )
                                )
                                .clickable { onOpenFeed(group) }
                        ) {
                            if (!coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = coverUrl,
                                    contentDescription = "$groupTitle cover",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.55f))
                                        )
                                    )
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "Private · $roleLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onLeave(group) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ExitToApp,
                                    contentDescription = "Leave group",
                                    tint = Color.White
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { onOpenFeed(group) }
                            ) {
                                NexoAvatar(
                                    imageUrl = coverUrl,
                                    displayName = groupTitle,
                                    size = 46.dp,
                                    fallbackIcon = Icons.Default.Groups
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = groupTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${group.memberCount} members · ${formatGroupInvitePolicyLabel(group.conversation.memberInvitePolicy)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            group.conversation.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenFeed(group) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FbGroupsBlue,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)
                                ) {
                                    Text("Feed", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = { onManage(group) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = neutralBg,
                                        contentColor = neutralFg
                                    ),
                                    elevation = null,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)
                                ) {
                                    Text("Manage", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = { onOpen(group) },
                                    modifier = Modifier.weight(1.2f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (dark) FbGroupsBlueSoftDark else FbGroupsBlueSoft,
                                        contentColor = if (dark) NexoColors.BrandBlueDark else FbGroupsBlue
                                    ),
                                    elevation = null,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)
                                ) {
                                    Text("Open chat", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupInvitationListContent(
    modifier: Modifier = Modifier,
    invitations: List<NexoGroupInvitation>,
    working: Boolean,
    neutralBg: Color,
    neutralFg: Color,
    onAccept: (NexoGroupInvitation) -> Unit,
    onDecline: (NexoGroupInvitation) -> Unit
) {
    val dark = isSystemInDarkTheme()
    if (invitations.isEmpty()) {
        NexoEmptyState(
            "No pending invitations",
            "New group invitations will appear here.",
            Icons.Default.Groups
        )
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
        ) {
            items(invitations, key = { it.invitationId }) { invitation ->
                NexoSurfaceCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(NexoSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (dark) FbGroupsBlueSoftDark else FbGroupsBlueSoft,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Groups,
                                        contentDescription = null,
                                        tint = if (dark) NexoColors.BrandBlueDark else FbGroupsBlue
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(invitation.groupTitle, fontWeight = FontWeight.Bold)
                                Text(
                                    "You've been invited to join this group.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onAccept(invitation) },
                                enabled = !working,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FbGroupsBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Accept", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { onDecline(invitation) },
                                enabled = !working,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = neutralBg,
                                    contentColor = neutralFg
                                ),
                                elevation = null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Decline", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NexoGroupMemberRemoveActionButton(
    enabled: Boolean,
    onRequestConfirmation: () -> Unit
) {
    NexoTextButton(
        enabled = enabled,
        onClick = onRequestConfirmation
    ) {
        Text("Remove", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun NexoGroupInvitationRevokeActionButton(
    enabled: Boolean,
    onRequestConfirmation: () -> Unit
) {
    NexoTextButton(
        enabled = enabled,
        onClick = onRequestConfirmation
    ) {
        Text("Revoke")
    }
}

@Composable
private fun GroupManagementDialog(
    group: NexoGroupSummary,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isAdmin = group.myRole == "admin"
    var title by remember(group.conversation.id) { mutableStateOf(group.conversation.title.orEmpty()) }
    var description by remember(group.conversation.id) { mutableStateOf(group.conversation.description.orEmpty()) }
    var invitePolicy by remember(group.conversation.id) { mutableStateOf(group.conversation.memberInvitePolicy) }
    var members by remember(group.conversation.id) { mutableStateOf<List<NexoGroupMemberDetails>>(emptyList()) }
    var pending by remember(group.conversation.id) { mutableStateOf<List<NexoPendingGroupInvitation>>(emptyList()) }
    var friends by remember(group.conversation.id) { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var loadError by remember(group.conversation.id) { mutableStateOf<String?>(null) }
    var actionError by remember(group.conversation.id) { mutableStateOf<String?>(null) }
    var avatarPath by remember(group.conversation.id) { mutableStateOf(group.conversation.avatarPath) }
    var inviteSearchText by remember(group.conversation.id) { mutableStateOf("") }
    var memberToRemove by remember(group.conversation.id) {
        mutableStateOf<NexoGroupMemberDetails?>(null)
    }
    var invitationToRevoke by remember(group.conversation.id) {
        mutableStateOf<NexoPendingGroupInvitation?>(null)
    }
    val context = LocalContext.current

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                working = true
                actionError = null
                try {
                    val imageBytes = prepareGroupAvatar(context, uri)
                    val uploadedPath = GroupRepository.uploadGroupAvatar(
                        group.conversation.id,
                        imageBytes
                    )
                    GroupRepository.updateGroupProfile(
                        group.conversation.id,
                        title,
                        description,
                        uploadedPath
                    )
                    avatarPath = uploadedPath
                    onChanged()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    actionError = e.message ?: "Group photo could not be uploaded."
                } finally {
                    working = false
                }
            }
        }
    }

    suspend fun reload() {
        loading = true
        loadError = null
        try {
            members = GroupRepository.loadGroupMembers(group.conversation.id)
            if (isAdmin) {
                pending = GroupRepository.loadPendingInvitations(group.conversation.id)
            }
            val friendResult = FriendsRepository.loadMyFriends(limit = 100)
            if (!friendResult.success) {
                throw IllegalStateException(friendResult.error ?: "Friends could not be loaded.")
            }
            friends = friendResult.friends
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.message ?: "Group details could not be loaded."
        } finally {
            loading = false
        }
    }

    fun removeGroupMember(member: NexoGroupMemberDetails) {
        if (working) return
        working = true
        actionError = null
        scope.launch {
            try {
                GroupRepository.removeMember(
                    group.conversation.id,
                    member.membership.userId
                )
                memberToRemove = null
                reload()
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                actionError = exception.message ?: "Member could not be removed."
                memberToRemove = null
            } finally {
                working = false
            }
        }
    }

    fun revokeGroupInvitation(invitation: NexoPendingGroupInvitation) {
        if (working) return
        working = true
        actionError = null
        scope.launch {
            try {
                GroupRepository.revokeInvitation(invitation.invitationId)
                invitationToRevoke = null
                reload()
                onChanged()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                actionError = exception.message ?: "Invitation could not be revoked."
                invitationToRevoke = null
            } finally {
                working = false
            }
        }
    }

    LaunchedEffect(group.conversation.id) { reload() }

    val memberIds = members.map { it.membership.userId }.toSet()
    val pendingIds = pending.map { it.invitedUserId }.toSet()
    val inviteCandidates = filterNexoGroupInviteCandidates(
        friends = friends,
        memberUserIds = memberIds,
        pendingInviteUserIds = pendingIds,
        query = ""
    )
    val visibleInviteCandidates = filterNexoGroupInviteCandidates(
        friends = inviteCandidates,
        memberUserIds = emptySet(),
        pendingInviteUserIds = emptySet(),
        query = inviteSearchText
    )

    NexoAlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Manage group") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(group.conversation.title ?: "NEXO Group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (isAdmin) {
                    NexoOutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !working && !loading
                    )
                    NexoOutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        enabled = !working && !loading
                    )
                    NexoOutlinedActionButton(
                        text = if (avatarPath == null) "Add group photo" else "Change group photo",
                        onClick = { avatarPicker.launch("image/*") },
                        enabled = !working && !loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Group photos are stored privately and are only accessible to active group members.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NexoPrimaryButton(
                        text = "Save group details",
                        onClick = {
                            scope.launch {
                                working = true
                                actionError = null
                                try {
                                    GroupRepository.updateGroupProfile(
                                        group.conversation.id,
                                        title,
                                        description,
                                        avatarPath
                                    )
                                    onChanged()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    actionError = e.message ?: "Group details could not be saved."
                                } finally { working = false }
                            }
                        },
                        enabled = !working && !loading && title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Who can invite members?", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                        FilterChip(
                            selected = invitePolicy == "admins_only",
                            onClick = {
                                scope.launch {
                                    working = true
                                    try {
                                        GroupRepository.setInvitePolicy(group.conversation.id, "admins_only")
                                        invitePolicy = "admins_only"
                                        onChanged()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Invite settings could not be changed."
                                    } finally { working = false }
                                }
                            },
                            enabled = !working && !loading,
                            label = { Text("Admins only") }
                        )
                        FilterChip(
                            selected = invitePolicy == "all_members",
                            onClick = {
                                scope.launch {
                                    working = true
                                    try {
                                        GroupRepository.setInvitePolicy(group.conversation.id, "all_members")
                                        invitePolicy = "all_members"
                                        onChanged()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Invite settings could not be changed."
                                    } finally { working = false }
                                }
                            },
                            enabled = !working && !loading,
                            label = { Text("All members") }
                        )
                    }
                } else {
                    Text("Group details can only be edited by an admin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Invitation policy: ${if (invitePolicy == "all_members") "All members" else "Admins only"}", style = MaterialTheme.typography.bodySmall)
                }

                NexoDivider()
                if (loading) {
                    NexoLoadingState(
                        message = "Loading group details",
                        modifier = Modifier.height(120.dp)
                    )
                } else if (loadError != null) {
                    NexoErrorState(
                        message = loadError.orEmpty(),
                        onRetry = {
                            if (!working && !loading) {
                                scope.launch { reload() }
                            }
                        }
                    )
                } else {
                    Text("Members (${members.size})", fontWeight = FontWeight.SemiBold)
                    if (members.isEmpty()) {
                        Text("No member details available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        members.forEach { member ->
                            val memberName = if (member.membership.userId == MessagingRepository.currentUserId()) {
                                "You"
                            } else {
                                listOfNotNull(member.profile?.firstName, member.profile?.lastName)
                                    .joinToString(" ")
                                    .ifBlank { member.profile?.username ?: "NEXO member" }
                            }
                            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(memberName, fontWeight = FontWeight.Medium)
                                        Text(
                                            member.membership.memberRole.replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin && member.membership.userId != MessagingRepository.currentUserId()) {
                                        NexoTextButton(
                                            enabled = !working && !loading,
                                            onClick = {
                                                scope.launch {
                                                    working = true
                                                    actionError = null
                                                    try {
                                                        val newRole = if (member.membership.memberRole == "admin") "member" else "admin"
                                                        GroupRepository.changeMemberRole(
                                                            group.conversation.id,
                                                            member.membership.userId,
                                                            newRole
                                                        )
                                                        reload()
                                                        onChanged()
                                                    } catch (e: CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        actionError = e.message ?: "Member role could not be changed."
                                                    } finally {
                                                        working = false
                                                    }
                                                }
                                            }
                                        ) {
                                            Text(if (member.membership.memberRole == "admin") "Demote" else "Promote")
                                        }
                                        NexoGroupMemberRemoveActionButton(
                                            enabled = !working && !loading,
                                            onRequestConfirmation = { memberToRemove = member }
                                        )
                                    }
                                }
                                NexoDivider()
                            }
                        }
                    }

                    if (isAdmin || invitePolicy == "all_members") {
                        Text("Invite friends", fontWeight = FontWeight.SemiBold)
                        if (inviteCandidates.isEmpty()) {
                            Text(
                                "No friends available to invite right now.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            NexoOutlinedTextField(
                                value = inviteSearchText,
                                onValueChange = { inviteSearchText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group-invite-search"),
                                singleLine = true,
                                label = { Text("Search friends to invite") },
                                enabled = !working && !loading
                            )
                            if (visibleInviteCandidates.isEmpty()) {
                                Text(
                                    "No friends match that search.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            visibleInviteCandidates.forEach { friend ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    val name = listOfNotNull(friend.firstName, friend.lastName)
                                        .joinToString(" ")
                                        .ifBlank { friend.username ?: "NEXO member" }
                                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    NexoTextButton(
                                        enabled = !working && !loading,
                                        onClick = {
                                            scope.launch {
                                                working = true
                                                actionError = null
                                                try {
                                                    GroupRepository.inviteMember(group.conversation.id, friend.userId)
                                                    reload()
                                                    onChanged()
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    actionError = e.message ?: "Invitation could not be sent."
                                                } finally {
                                                    working = false
                                                }
                                            }
                                        }
                                    ) { Text("Invite") }
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        NexoDivider()
                        Text("Pending invitations (${pending.size})", fontWeight = FontWeight.SemiBold)
                        if (pending.isEmpty()) {
                            Text(
                                "There are no pending invitations.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            pending.forEach { invitation ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    val friend = friends.firstOrNull { it.userId == invitation.invitedUserId }
                                    val name = friend?.let {
                                        listOfNotNull(it.firstName, it.lastName)
                                            .joinToString(" ")
                                            .ifBlank { it.username ?: "NEXO member" }
                                    } ?: "Invited member"
                                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    NexoGroupInvitationRevokeActionButton(
                                        enabled = !working && !loading,
                                        onRequestConfirmation = { invitationToRevoke = invitation }
                                    )
                                }
                            }
                        }
                    }
                }

                actionError?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss, enabled = !working) { Text("Done") }
        }
    )

    memberToRemove?.let { member ->
        val displayName = listOfNotNull(
            member.profile?.firstName?.takeIf { it.isNotBlank() },
            member.profile?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            member.profile?.username ?: "NEXO member"
        }
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!working) memberToRemove = null },
            title = "Remove group member?",
            message = "Remove $displayName from ${group.conversation.title ?: "this group"}? They will lose access to the group's messages and media.",
            confirmLabel = "Remove member",
            dismissLabel = "Cancel",
            destructive = true,
            loading = working,
            onConfirm = { removeGroupMember(member) }
        )
    }

    invitationToRevoke?.let { invitation ->
        val invitedName = friends.firstOrNull { it.userId == invitation.invitedUserId }?.let { friend ->
            listOfNotNull(friend.firstName?.takeIf { it.isNotBlank() }, friend.lastName?.takeIf { it.isNotBlank() })
                .joinToString(" ")
                .ifBlank { friend.username ?: "this member" }
        } ?: "this member"
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!working) invitationToRevoke = null },
            title = "Revoke group invitation?",
            message = "Cancel the pending invitation for $invitedName to join ${group.conversation.title ?: "this group"}?",
            confirmLabel = "Revoke invitation",
            dismissLabel = "Keep invitation",
            destructive = true,
            loading = working,
            onConfirm = { revokeGroupInvitation(invitation) }
        )
    }
}



@Composable
private fun CreateNexoGroupDialog(
    enabled: Boolean,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onDismiss: () -> Unit,
    onCreate: (String, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create a group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexoOutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100); error = null; onClearError() },
                    label = { Text("Group name") },
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                NexoOutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000); error = null; onClearError() },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
                errorMessage?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            NexoTextButton(enabled = enabled, onClick = {
                if (title.isBlank()) error = "Enter a group name."
                else onCreate(title.trim(), description.trim().takeIf { it.isNotEmpty() })
            }) { Text("Create group") }
        },
        dismissButton = { NexoTextButton(onClick = onDismiss, enabled = enabled) { Text("Cancel") } }
    )
}
