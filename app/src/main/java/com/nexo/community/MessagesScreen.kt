package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun MessagesScreen(
    onOpenConversation: (NexoConversationSummary) -> Unit
) {
    val conversations = remember { mutableStateListOf<NexoConversationSummary>() }
    val requests = remember { mutableStateListOf<NexoMessageRequestRow>() }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refreshInbox() {
        isLoading = conversations.isEmpty()
        errorMessage = null

        try {
            val friendsResult = FriendsRepository.loadMyFriends(limit = 100)
            val unreadResult = MessagingRepository.loadUnreadCounts()
            val result = MessagingRepository.loadMyConversations(
                friends = friendsResult.friends,
                unreadCounts = unreadResult.data.orEmpty(),
                limit = 100
            )
            val requestsResult = MessagingRepository.loadMyMessageRequests()

            if (result.success) {
                conversations.clear()
                val pendingConversationIds = requestsResult.data.orEmpty()
                    .filter { it.status == "pending" }
                    .map { it.conversationId }
                    .toSet()
                conversations.addAll(
                    result.data.orEmpty().filterNot { it.conversationId in pendingConversationIds }
                )
            } else {
                errorMessage = result.error ?: "Unable to load messages."
            }
            if (requestsResult.success) {
                requests.clear()
                requests.addAll(requestsResult.data.orEmpty())
            } else if (errorMessage == null) {
                errorMessage = requestsResult.error ?: "Unable to load message requests."
            }
        } catch (_: Exception) {
            errorMessage = "Unable to load messages. Please try again."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refreshInbox()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Messages",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Your direct and group conversations",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { scope.launch { refreshInbox() } },
                enabled = !isLoading
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh inbox")
            }
        }

        HorizontalDivider()

        val incomingRequests = requests.filter { it.direction == "incoming" && it.status == "pending" }
        val outgoingRequests = requests.filter { it.direction == "outgoing" && it.status == "pending" }

        if (incomingRequests.isNotEmpty() || outgoingRequests.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (incomingRequests.isNotEmpty()) {
                    Text("Message requests (${incomingRequests.size})", fontWeight = FontWeight.Bold)
                    incomingRequests.forEach { request ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    request.requesterName?.takeIf { it.isNotBlank() } ?: "NEXO member",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Wants to start a conversation with you.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        scope.launch {
                                            val response = MessagingRepository.respondToMessageRequest(request.requestId, true)
                                            if (response.success) {
                                                refreshInbox()
                                                onOpenConversation(
                                                    NexoConversationSummary(
                                                        conversationId = request.conversationId,
                                                        conversationType = "direct",
                                                        otherUserId = request.requesterId,
                                                        otherUserName = request.requesterName?.takeIf { it.isNotBlank() } ?: "NEXO member",
                                                        otherUserPhoto = request.requesterPhotoUrl
                                                    )
                                                )
                                            } else {
                                                errorMessage = response.error ?: "Unable to accept request."
                                            }
                                        }
                                    }) { Text("Accept") }
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            val response = MessagingRepository.respondToMessageRequest(request.requestId, false)
                                            if (response.success) refreshInbox()
                                            else errorMessage = response.error ?: "Unable to decline request."
                                        }
                                    }) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
                if (outgoingRequests.isNotEmpty()) {
                    Text("Sent requests", fontWeight = FontWeight.SemiBold)
                    outgoingRequests.forEach {
                        Text(
                            "Your message request is waiting for the recipient to accept.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        when {
            isLoading && conversations.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            errorMessage != null && conversations.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { scope.launch { refreshInbox() } }) {
                        Text("Try again")
                    }
                }
            }

            conversations.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Chat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No conversations yet", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Open a friend's profile or the Groups tab to start a conversation.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(conversations, key = { it.conversationId }) { conversation ->
                        val isGroup = conversation.conversationType != "direct"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenConversation(conversation) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isGroup) Icons.Default.Groups else Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    conversation.otherUserName,
                                    fontWeight = if (conversation.unreadCount > 0) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.SemiBold
                                    },
                                    maxLines = 1
                                )
                                Text(
                                    conversation.lastMessage?.takeIf { it.isNotBlank() }
                                        ?: "No messages yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            if (conversation.unreadCount > 0) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        conversation.unreadCount.coerceAtMost(99).toString(),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}
