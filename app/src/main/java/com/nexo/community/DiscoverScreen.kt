package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen() {

    val scope = rememberCoroutineScope()

    var searchText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }

    val members = remember {
        mutableStateListOf<NexoDiscoverMember>()
    }

    val busyUsers = remember {
        mutableStateListOf<String>()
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

            val result = DiscoverRepository.searchMembers(
                search = searchText,
                limit = 20,
                offset = if (loadMore) offset else 0
            )

            if (result.success) {
                members.addAll(result.members)
                offset = members.size
                hasMore = result.members.size == 20
                errorMessage = null
            } else {
                errorMessage = result.error
                if (!loadMore) {
                    members.clear()
                }
            }

            isLoading = false
            isLoadingMore = false
        }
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

        Spacer(modifier = Modifier.height(18.dp))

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

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        errorMessage?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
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
                    isBusy = member.userId in busyUsers,
                    onSendRequest = {
                        scope.launch {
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
                                    errorMessage =
                                        result.status
                                }
                            } catch (e: Exception) {
                                errorMessage =
                                    e.message ?: "Unable to send request."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },
                    onFollow = {
                        scope.launch {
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
                                    errorMessage =
                                        result.status
                                }
                            } catch (e: Exception) {
                                errorMessage =
                                    e.message ?: "Unable to follow member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },
                    onUnfollow = {
                        scope.launch {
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
                                    errorMessage =
                                        result.status
                                }
                            } catch (e: Exception) {
                                errorMessage =
                                    e.message ?: "Unable to unfollow member."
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

@Composable
private fun MemberCard(
    member: NexoDiscoverMember,
    isBusy: Boolean,
    onSendRequest: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit
) {

    val displayName = listOfNotNull(
        member.firstName?.takeIf { it.isNotBlank() },
        member.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ")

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

            Text(
                text = displayName.ifBlank {
                    member.username?.let { "@$it" }
                        ?: "NEXO Member"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            member.username?.let {
                Text(
                    text = "@$it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Text(
                text = "Member ID: ${member.memberId}",
                style = MaterialTheme.typography.bodySmall
            )

            member.bio?.takeIf { it.isNotBlank() }?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it)
            }

            member.city?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "City: $it",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (member.isFriend) {
                Text(
                    text = "Already Friends",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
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
