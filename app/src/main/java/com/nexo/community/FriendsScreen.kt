
package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val FRIENDS_PAGE_SIZE = 30
private val NEXO_MESSAGE_TEAL = Color(0xFF16A6A1)

@Composable
fun FriendsScreen(
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenConversation: (String, NexoFriendListMember) -> Unit = { _, _ -> }
) {

    var friends by remember {
        mutableStateOf<List<NexoFriendListMember>>(emptyList())
    }
    var friendPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    var hasMore by remember { mutableStateOf(true) }

    var busyUserIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    var messagingUserIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }

    var friendToUnfriend by remember {
        mutableStateOf<NexoFriendListMember?>(null)
    }

    val scope = rememberCoroutineScope()

    fun loadFriends(refresh: Boolean) {

        if (isLoadingMore || (isLoading && !refresh)) return

        if (refresh) {
            isLoading = true
            errorMessage = null
            successMessage = null
            hasMore = true
        } else {
            isLoadingMore = true
        }

        scope.launch {
            try {
                val offset = if (refresh) 0 else friends.size

                val result = FriendsRepository.loadMyFriends(
                    limit = FRIENDS_PAGE_SIZE,
                    offset = offset
                )

                if (result.success) {
                    friends = if (refresh) {
                        result.friends
                    } else {
                        friends + result.friends
                    }

                    hasMore = result.friends.size == FRIENDS_PAGE_SIZE
                    errorMessage = null

                } else {
                    errorMessage =
                        result.error ?: "Unable to load friends."
                }

            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Unable to load friends."
            } finally {
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    fun updateFriendFollowing(
        userId: String,
        following: Boolean
    ) {
        friends = friends.map { friend ->
            if (friend.userId == userId) {
                friend.copy(isFollowing = following)
            } else {
                friend
            }
        }
    }

    fun startRelationshipAction(userId: String) {
        busyUserIds = busyUserIds + userId
        errorMessage = null
        successMessage = null
    }

    fun finishRelationshipAction(userId: String) {
        busyUserIds = busyUserIds - userId
    }

    fun followMember(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return

        startRelationshipAction(friend.userId)

        scope.launch {
            try {
                val result = ProfileRepository.followUser(friend.userId)

                if (result.success) {
                    updateFriendFollowing(friend.userId, true)
                    successMessage = "You are now following this friend."
                } else {
                    errorMessage = result.status
                }

            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Unable to follow this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    fun unfollowMember(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return

        startRelationshipAction(friend.userId)

        scope.launch {
            try {
                val result = ProfileRepository.unfollowUser(friend.userId)

                if (result.success) {
                    updateFriendFollowing(friend.userId, false)
                    successMessage = "You have unfollowed this friend."
                } else {
                    errorMessage = result.status
                }

            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Unable to unfollow this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    fun openMessageConversation(friend: NexoFriendListMember) {
        if (
            friend.userId in messagingUserIds ||
            friend.userId in busyUserIds
        ) return

        messagingUserIds = messagingUserIds + friend.userId
        errorMessage = null
        successMessage = null

        scope.launch {
            try {
                val result = MessagingRepository.startDirectConversation(
                    recipientId = friend.userId
                )

                if (result.success && !result.data.isNullOrBlank()) {
                    onOpenConversation(result.data!!, friend)
                } else {
                    errorMessage = result.error
                        ?: "Unable to open this conversation."
                }

            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Unable to open this conversation."
            } finally {
                messagingUserIds = messagingUserIds - friend.userId
            }
        }
    }

    fun confirmUnfriend(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return

        startRelationshipAction(friend.userId)
        friendToUnfriend = null

        scope.launch {
            try {
                val result = ProfileRepository.unfriendUser(friend.userId)

                if (result.success) {
                    friends = friends.filterNot {
                        it.userId == friend.userId
                    }

                    successMessage = "Friend removed successfully."
                } else {
                    errorMessage = result.status
                }

            } catch (e: Exception) {
                errorMessage =
                    e.message ?: "Unable to unfriend this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    LaunchedEffect(Unit) {
        loadFriends(refresh = true)
    }

    // Friend-list RPC photo paths are already privacy-filtered. Sign only the
    // approved paths and fall back to initials if a photo cannot be loaded.
    LaunchedEffect(friends.map { it.userId to it.profilePhotoUrl }) {
        friendPhotoUrls = emptyMap()
        friends.take(FRIENDS_PAGE_SIZE).forEach { friend ->
            val path = friend.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    val signedUrl = ProfileRepository.getOtherMemberPhotoSignedUrl(friend.userId, path)
                    friendPhotoUrls = friendPhotoUrls + (friend.userId to signedUrl)
                } catch (_: Exception) {
                    // Keep the initials avatar when the private image is unavailable.
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "My Friends",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "${friends.size} loaded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = { loadFriends(refresh = true) },
                enabled = !isLoading && !isLoadingMore
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh friends"
                )
            }
        }

        if (errorMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        errorMessage ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )

                    TextButton(
                        onClick = { errorMessage = null }
                    ) {
                        Text("Dismiss")
                    }
                }
            }
        }

        if (successMessage != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        successMessage ?: "",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    TextButton(
                        onClick = { successMessage = null }
                    ) {
                        Text("OK")
                    }
                }
            }
        }

        when {

            isLoading && friends.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            friends.isEmpty() && errorMessage == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.People,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            "No friends yet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            "Accepted friend connections will appear here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    items(
                        items = friends,
                        key = { it.userId }
                    ) { friend ->

                        FriendListCard(
                            friend = friend,
                            photoUrl = friendPhotoUrls[friend.userId],
                            isBusy = friend.userId in busyUserIds,
                            isMessaging = friend.userId in messagingUserIds,
                            onOpenProfile = {
                                onOpenMemberProfile(friend.userId)
                            },
                            onFollow = {
                                followMember(friend)
                            },
                            onUnfollow = {
                                unfollowMember(friend)
                            },
                            onMessage = {
                                openMessageConversation(friend)
                            },
                            onUnfriend = {
                                friendToUnfriend = friend
                            }
                        )
                    }

                    if (hasMore) {
                        item {
                            Button(
                                onClick = {
                                    loadFriends(refresh = false)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                enabled = !isLoadingMore
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Load more friends")
                                }
                            }
                        }
                    } else if (friends.isNotEmpty()) {
                        item {
                            Text(
                                "You've reached the end of your friends list.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    friendToUnfriend?.let { friend ->

        val name = listOfNotNull(
            friend.firstName?.takeIf { it.isNotBlank() },
            friend.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            friend.username ?: "this member"
        }

        AlertDialog(
            onDismissRequest = {
                friendToUnfriend = null
            },
            title = {
                Text("Unfriend member?")
            },
            text = {
                Text(
                    "Are you sure you want to remove $name from your friends? Your following relationship will remain unchanged."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmUnfriend(friend)
                    }
                ) {
                    Text(
                        "Unfriend",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        friendToUnfriend = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FriendListCard(
    friend: NexoFriendListMember,
    photoUrl: String?,
    isBusy: Boolean,
    isMessaging: Boolean,
    onOpenProfile: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit,
    onMessage: () -> Unit,
    onUnfriend: () -> Unit
) {

    val fullName = listOfNotNull(
        friend.firstName?.takeIf { it.isNotBlank() },
        friend.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        friend.username ?: "NEXO Member"
    }

    val initials = listOfNotNull(
        friend.firstName?.firstOrNull(),
        friend.lastName?.firstOrNull()
    ).joinToString("").ifBlank {
        friend.username?.firstOrNull()?.uppercase() ?: "N"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenProfile),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF7652D6),
                                    Color(0xFF356AE6)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "$fullName profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            initials,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        fullName,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    friend.username?.let {
                        Text(
                            "@$it",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (!friend.city.isNullOrBlank()) {
                        Text(
                            friend.city,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(5.dp))

                    Text(
                        "Friends",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (friend.isFollowing || friend.isFollowedBy) {
                        Text(
                            when {
                                friend.isFollowing && friend.isFollowedBy ->
                                    "You follow each other"

                                friend.isFollowing ->
                                    "You follow this member"

                                else ->
                                    "Follows you"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Spacer(Modifier.height(9.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                if (friend.isFollowing) {
                    OutlinedButton(
                        onClick = onUnfollow,
                        enabled = !isBusy && !isMessaging,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            horizontal = 6.dp,
                            vertical = 8.dp
                        )
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Unfollow")
                        }
                    }
                } else {
                    Button(
                        onClick = onFollow,
                        enabled = !isBusy && !isMessaging,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            horizontal = 6.dp,
                            vertical = 8.dp
                        )
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Follow")
                        }
                    }
                }

                // NEXO teal Message button, matching OtherUserProfileScreen.
                Button(
                    onClick = onMessage,
                    enabled = !isMessaging && !isBusy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NEXO_MESSAGE_TEAL,
                        contentColor = Color.White,
                        disabledContainerColor = NEXO_MESSAGE_TEAL.copy(alpha = 0.45f),
                        disabledContentColor = Color.White.copy(alpha = 0.75f)
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 6.dp,
                        vertical = 8.dp
                    )
                ) {
                    if (isMessaging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text("Message")
                    }
                }

                OutlinedButton(
                    onClick = onUnfriend,
                    enabled = !isBusy && !isMessaging,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 6.dp,
                        vertical = 8.dp
                    )
                ) {
                    Text("Unfriend")
                }
            }
        }
    }
}
