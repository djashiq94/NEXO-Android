package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private const val FRIENDS_PAGE_SIZE = 30

@Composable
fun FriendsScreen() {
    var friends by remember {
        mutableStateOf<List<NexoFriendListMember>>(emptyList())
    }

    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(true) }

    val scope = rememberCoroutineScope()

    fun loadFriends(refresh: Boolean) {
        if (isLoadingMore || (isLoading && !refresh)) return

        if (refresh) {
            isLoading = true
            errorMessage = null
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
                    if (refresh) {
                        friends = result.friends
                    } else {
                        friends = friends + result.friends
                    }

                    hasMore = result.friends.size == FRIENDS_PAGE_SIZE
                    errorMessage = null
                } else {
                    errorMessage = result.error ?: "Unable to load friends."
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to load friends."
            } finally {
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadFriends(refresh = true)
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
                    .padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        errorMessage ?: "Something went wrong.",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )

                    TextButton(
                        onClick = { loadFriends(refresh = true) }
                    ) {
                        Text("Try again")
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
                        FriendListCard(friend)
                    }

                    if (hasMore) {
                        item {
                            Button(
                                onClick = { loadFriends(refresh = false) },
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
}

@Composable
private fun FriendListCard(
    friend: NexoFriendListMember
) {
    val fullName = listOfNotNull(
        friend.firstName?.takeIf { it.isNotBlank() },
        friend.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { friend.username ?: "NEXO Member" }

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                Text(
                    initials,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    fullName,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium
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

                Spacer(Modifier.height(7.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("Friends") },
                        icon = {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                }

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
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Icon(
                Icons.Default.Person,
                contentDescription = "Friend",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
