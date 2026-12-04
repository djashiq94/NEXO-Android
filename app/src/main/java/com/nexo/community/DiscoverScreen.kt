
package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(
    onOpenMemberProfile: (String) -> Unit = {}
) {

    val scope = rememberCoroutineScope()

    var searchText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var isLoadingRequests by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }

    var memberToUnfriend by remember {
        mutableStateOf<NexoDiscoverMember?>(null)
    }

    val members = remember {
        mutableStateListOf<NexoDiscoverMember>()
    }
    var memberPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val incomingRequests = remember {
        mutableStateListOf<NexoIncomingFriendRequest>()
    }
    var requestPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val busyUsers = remember {
        mutableStateListOf<String>()
    }

    val busyRequests = remember {
        mutableStateListOf<String>()
    }

    suspend fun loadIncomingRequests() {
        isLoadingRequests = true

        try {
            val requests =
                ProfileRepository.loadIncomingFriendRequests()

            incomingRequests.clear()
            incomingRequests.addAll(requests)
        } catch (e: Exception) {
            errorMessage = e.message
                ?: "Unable to load incoming friend requests."
        } finally {
            isLoadingRequests = false
        }
    }

    fun searchMembers(loadMore: Boolean = false) {
        if (isLoading || isLoadingMore) return

        scope.launch {
            if (loadMore) {
                isLoadingMore = true
            } else {
                isLoading = true
                offset = 0
                members.clear()
                errorMessage = null
            }

            hasSearched = true

            try {
                val result = DiscoverRepository.searchMembers(
                    search = searchText,
                    limit = 20,
                    offset = if (loadMore) offset else 0
                )

                if (result.success) {
                    members.addAll(result.members)
                    offset = members.size
                    hasMore = result.members.size == 20
                } else {
                    errorMessage = result.error
                    if (!loadMore) {
                        members.clear()
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message
                    ?: "Unable to search members."
            } finally {
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadIncomingRequests()
    }

    // The discovery RPC only exposes profile-photo paths allowed by the
    // member's privacy settings. Use signed URLs and keep initials as fallback.
    LaunchedEffect(members.map { it.userId to it.profilePhotoUrl }) {
        memberPhotoUrls = emptyMap()
        members.forEach { member ->
            val path = member.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    val signedUrl = ProfileRepository.getOtherMemberPhotoSignedUrl(member.userId, path)
                    memberPhotoUrls = memberPhotoUrls + (member.userId to signedUrl)
                } catch (_: Exception) {
                    // The card continues to show initials when no photo is available.
                }
            }
        }
    }

    LaunchedEffect(incomingRequests.map { it.senderUserId to it.profilePhotoUrl }) {
        requestPhotoUrls = emptyMap()
        incomingRequests.forEach { request ->
            val path = request.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    val signedUrl = ProfileRepository.getOtherMemberPhotoSignedUrl(request.senderUserId, path)
                    requestPhotoUrls = requestPhotoUrls + (request.senderUserId to signedUrl)
                } catch (_: Exception) {
                    // Retain initials when the member's photo is unavailable.
                }
            }
        }
    }

    // =====================================================
    // UNFRIEND CONFIRMATION DIALOG
    // =====================================================

    memberToUnfriend?.let { member ->

        val displayName = listOfNotNull(
            member.firstName?.takeIf { it.isNotBlank() },
            member.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            member.username?.let { "@$it" } ?: "this member"
        }

        AlertDialog(
            onDismissRequest = {
                if (member.userId !in busyUsers) {
                    memberToUnfriend = null
                }
            },
            title = {
                Text("Unfriend member?")
            },
            text = {
                Text(
                    "Are you sure you want to remove $displayName " +
                        "from your friends? This will not change your " +
                        "following status."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = member.userId !in busyUsers,
                    onClick = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.unfriendUser(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                isFriend = false
                                            )
                                    }

                                    memberToUnfriend = null
                                    errorMessage = null
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to unfriend this member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    }
                ) {
                    Text("Unfriend")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = member.userId !in busyUsers,
                    onClick = {
                        memberToUnfriend = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Text(
            text = "Discover NEXO",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Find people and connect with your community.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(12.dp))

        ContactQrActions(
            onOpenMemberProfile = onOpenMemberProfile
        )

        Spacer(modifier = Modifier.height(16.dp))

        // =================================================
        // INCOMING FRIEND REQUESTS
        // =================================================

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Incoming Friend Requests",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedButton(
                onClick = {
                    scope.launch {
                        loadIncomingRequests()
                    }
                },
                enabled = !isLoadingRequests
            ) {
                Text("Refresh")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isLoadingRequests && incomingRequests.isEmpty()) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else if (incomingRequests.isEmpty()) {
            Text(
                text = "You have no pending friend requests.",
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            Text(
                text = "${incomingRequests.size} pending request(s)",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.height(
                    minOf(incomingRequests.size * 150, 450).dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = incomingRequests,
                    key = { it.requestId }
                ) { request ->

                    IncomingRequestCard(
                        request = request,
                        photoUrl = requestPhotoUrls[request.senderUserId],
                        isBusy = request.requestId in busyRequests,
                        onOpenProfile = {
                            onOpenMemberProfile(request.senderUserId)
                        },

                        onAccept = {
                            scope.launch {
                                if (request.requestId in busyRequests) {
                                    return@launch
                                }

                                busyRequests.add(request.requestId)

                                try {
                                    val result =
                                        ProfileRepository.acceptFriendRequest(
                                            request.requestId
                                        )

                                    if (result.success) {
                                        incomingRequests.removeAll {
                                            it.requestId == request.requestId
                                        }

                                        val memberIndex =
                                            members.indexOfFirst {
                                                it.userId == request.senderUserId
                                            }

                                        if (memberIndex >= 0) {
                                            members[memberIndex] =
                                                members[memberIndex].copy(
                                                    isFriend = true,
                                                    incomingRequestPending = false,
                                                    outgoingRequestPending = false
                                                )
                                        }
                                    } else {
                                        errorMessage = result.status
                                    }
                                } catch (e: Exception) {
                                    errorMessage = e.message
                                        ?: "Unable to accept friend request."
                                } finally {
                                    busyRequests.remove(request.requestId)
                                }
                            }
                        },

                        onReject = {
                            scope.launch {
                                if (request.requestId in busyRequests) {
                                    return@launch
                                }

                                busyRequests.add(request.requestId)

                                try {
                                    val result =
                                        ProfileRepository.rejectFriendRequest(
                                            request.requestId
                                        )

                                    if (result.success) {
                                        incomingRequests.removeAll {
                                            it.requestId == request.requestId
                                        }

                                        val memberIndex =
                                            members.indexOfFirst {
                                                it.userId == request.senderUserId
                                            }

                                        if (memberIndex >= 0) {
                                            members[memberIndex] =
                                                members[memberIndex].copy(
                                                    incomingRequestPending = false
                                                )
                                        }
                                    } else {
                                        errorMessage = result.status
                                    }
                                } catch (e: Exception) {
                                    errorMessage = e.message
                                        ?: "Unable to reject friend request."
                                } finally {
                                    busyRequests.remove(request.requestId)
                                }
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // =================================================
        // MEMBER SEARCH
        // =================================================

        Text(
            text = "Find Members",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text("Search by name or username")
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                searchMembers(false)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = searchText.isNotBlank() &&
                !isLoading &&
                !isLoadingMore
        ) {
            Text("Search Members")
        }

        Spacer(modifier = Modifier.height(12.dp))

        errorMessage?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        if (
            hasSearched &&
            !isLoading &&
            members.isEmpty() &&
            errorMessage == null
        ) {
            Text(
                text = "No members found. Try another name or username.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (!hasSearched) {
            Text(
                text = "Search for a member to get started.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            items(
                items = members,
                key = { it.userId }
            ) { member ->

                MemberCard(
                    member = member,
                    photoUrl = memberPhotoUrls[member.userId],
                    isBusy = member.userId in busyUsers,
                    onOpenProfile = {
                        onOpenMemberProfile(member.userId)
                    },

                    onSendRequest = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.sendFriendRequest(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                outgoingRequestPending = true
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to send request."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },

                    onUnfriend = {
                        memberToUnfriend = member
                    },

                    onFollow = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.followUser(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                isFollowing = true
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to follow member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },

                    onUnfollow = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.unfollowUser(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                isFollowing = false
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to unfollow member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    }
                )
            }

            if (hasMore && members.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = {
                            searchMembers(true)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoadingMore
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator()
                        } else {
                            Text("Load More")
                        }
                    }
                }
            }
        }
    }
}

// =====================================================
// INCOMING REQUEST CARD
// =====================================================

@Composable
private fun IncomingRequestCard(
    request: NexoIncomingFriendRequest,
    photoUrl: String?,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {

    val displayName = listOfNotNull(
        request.firstName?.takeIf { it.isNotBlank() },
        request.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        request.username?.let { "@$it" } ?: "NEXO Member"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenProfile),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val initials = listOfNotNull(
                    request.firstName?.firstOrNull(),
                    request.lastName?.firstOrNull()
                ).joinToString("").ifBlank {
                    request.username?.firstOrNull()?.uppercase() ?: "N"
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "$displayName profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            initials,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    request.username?.let {
                        Text(
                            text = "@$it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Member ID: ${request.senderMemberId}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    request.city?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Button(
                    onClick = onAccept,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Accept")
                }

                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Reject")
                }

                if (isBusy) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

// =====================================================
// DISCOVER MEMBER CARD
// =====================================================

@Composable
private fun MemberCard(
    member: NexoDiscoverMember,
    photoUrl: String?,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onSendRequest: () -> Unit,
    onUnfriend: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit
) {

    val displayName = listOfNotNull(
        member.firstName?.takeIf { it.isNotBlank() },
        member.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        member.username?.let { "@$it" } ?: "NEXO Member"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenProfile),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val initials = listOfNotNull(
                    member.firstName?.firstOrNull(),
                    member.lastName?.firstOrNull()
                ).joinToString("").ifBlank {
                    member.username?.firstOrNull()?.uppercase() ?: "N"
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "$displayName profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            initials,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    member.username?.let {
                        Text(
                            text = "@$it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Member ID: ${member.memberId}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    member.city?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            member.bio?.takeIf { it.isNotBlank() }?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (member.isFriend) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Friends",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    OutlinedButton(
                        onClick = onUnfriend,
                        enabled = !isBusy
                    ) {
                        Text("Unfriend")
                    }
                }
            } else if (member.incomingRequestPending) {
                Text(
                    text = "They sent you a friend request",
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (member.outgoingRequestPending) {
                Text(
                    text = "Friend request pending",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Button(
                    onClick = onSendRequest,
                    enabled = !isBusy
                ) {
                    Text("Add Friend")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                if (member.isFollowing) {
                    OutlinedButton(
                        onClick = onUnfollow,
                        enabled = !isBusy
                    ) {
                        Text("Following")
                    }
                } else {
                    Button(
                        onClick = onFollow,
                        enabled = !isBusy
                    ) {
                        Text("Follow")
                    }
                }

                if (isBusy) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}
