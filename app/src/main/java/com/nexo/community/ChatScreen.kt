package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private fun formatMessageTime(createdAt: String?): String {
    if (createdAt.isNullOrBlank()) return ""

    return try {
        val instant = try {
            Instant.parse(createdAt)
        } catch (_: Exception) {
            OffsetDateTime.parse(createdAt).toInstant()
        }

        val localTime = instant.atZone(ZoneId.systemDefault())

        DateTimeFormatter
            .ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(Locale.getDefault())
            .format(localTime)

    } catch (_: Exception) {
        ""
    }
}

@Composable
fun ChatScreen(
    conversationId: String,
    otherUserName: String,
    onBack: () -> Unit,
    isGroupConversation: Boolean = false
) {
    val messages = remember(conversationId) {
        mutableStateListOf<NexoMessageRow>()
    }

    val messageReceipts = remember(conversationId) {
        mutableStateMapOf<String, NexoMessageReceiptRow>()
    }

    var currentUserId by remember(conversationId) {
        mutableStateOf<String?>(null)
    }

    var messageDraft by remember {
        mutableStateOf("")
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var isSending by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    BackHandler {
        onBack()
    }

    fun safeError(raw: String?, fallback: String): String {
        val value = raw.orEmpty().lowercase(Locale.ROOT)

        return when {
            value.contains("network") ||
            value.contains("timeout") ||
            value.contains("connection") ->
                "Please check your internet connection and try again."

            value.contains("jwt") ||
            value.contains("token") ||
            value.contains("authorization") ||
            value.contains("bearer") ||
            value.contains("headers") ||
            value.contains("postgrest") ||
            value.contains("supabase") ||
            value.contains("https://") ||
            value.contains("http://") ||
            value.contains("row-level security") ||
            value.contains("permission denied") ->
                fallback

            else -> fallback
        }
    }

    suspend fun refreshMessageReceipts(
        loadedMessages: List<NexoMessageRow>
    ) {
        val myUserId = currentUserId ?: return

        val messageIds = loadedMessages
            .filter { it.senderId == myUserId }
            .map { it.id }
            .distinct()

        if (messageIds.isEmpty()) {
            messageReceipts.clear()
            return
        }

        try {
            val result =
                MessagingRepository.loadMessageReceipts(messageIds)

            if (result.success) {
                messageReceipts.clear()

                result.data.orEmpty()
                    .filter { it.userId != myUserId }
                    .forEach { receipt ->
                        messageReceipts[receipt.messageId] = receipt
                    }
            }
        } catch (_: Exception) {
            // Receipt loading must never interrupt messaging.
        }
    }

    suspend fun loadConversation() {
        isLoading = messages.isEmpty()
        errorMessage = null

        try {
            currentUserId = MessagingRepository.currentUserId()

            val result = MessagingRepository.loadMessages(
                conversationId = conversationId,
                limit = 100
            )

            if (result.success) {
                val loadedMessages = result.data.orEmpty()

                messages.clear()
                messages.addAll(loadedMessages)

                MessagingRepository.markConversationRead(
                    conversationId
                )

                val myUserId = currentUserId

                if (!myUserId.isNullOrBlank()) {
                    loadedMessages
                        .filter {
                            it.senderId != null &&
                            it.senderId != myUserId
                        }
                        .forEach { message ->
                            try {
                                MessagingRepository.markMessageDelivered(
                                    message.id
                                )

                                MessagingRepository.markMessageRead(
                                    message.id
                                )
                            } catch (_: Exception) {
                                // Keep message loading working.
                            }
                        }
                }

                refreshMessageReceipts(loadedMessages)

            } else {
                errorMessage = safeError(
                    result.error,
                    "Unable to load messages. Please try again."
                )
            }
        } catch (_: Exception) {
            errorMessage =
                "Unable to load this conversation. Please try again."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(conversationId) {
        loadConversation()
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(MaterialTheme.colorScheme.surface)
                .padding(
                    horizontal = 8.dp,
                    vertical = 6.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    otherUserName,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    if (isGroupConversation) "Group conversation" else "Direct message",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            IconButton(
                onClick = {
                    scope.launch {
                        loadConversation()
                    }
                },
                enabled = !isLoading
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh messages"
                )
            }
        }

        HorizontalDivider()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading && messages.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                messages.isEmpty() && errorMessage == null -> {
                    Text(
                        "No messages yet. Start the conversation!",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = messages,
                            key = { it.id }
                        ) { message ->

                            val isMine =
                                message.senderId == currentUserId

                            val receipt =
                                if (isMine) {
                                    messageReceipts[message.id]
                                } else {
                                    null
                                }

                            val receiptTextColor =
                                when {
                                    receipt?.readAt != null ->
                                        Color(0xFF16A6A1)

                                    receipt?.deliveredAt != null ->
                                        Color.White.copy(alpha = 0.9f)

                                    else ->
                                        Color.White.copy(alpha = 0.75f)
                                }

                            val receiptSymbol =
                                when {
                                    receipt?.deliveredAt != null -> "✓✓"
                                    else -> "✓"
                                }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) {
                                    Arrangement.End
                                } else {
                                    Arrangement.Start
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 300.dp)
                                        .background(
                                            color = if (isMine) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(
                                                topStart = 17.dp,
                                                topEnd = 17.dp,
                                                bottomStart = if (isMine) {
                                                    17.dp
                                                } else {
                                                    4.dp
                                                },
                                                bottomEnd = if (isMine) {
                                                    4.dp
                                                } else {
                                                    17.dp
                                                }
                                            )
                                        )
                                        .padding(
                                            horizontal = 14.dp,
                                            vertical = 10.dp
                                        )
                                ) {
                                    Text(
                                        message.body.orEmpty(),
                                        color = if (isMine) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        style = MaterialTheme.typography.bodyLarge
                                    )

                                    Spacer(Modifier.height(4.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            formatMessageTime(message.createdAt),
                                            color = if (isMine) {
                                                Color.White.copy(alpha = 0.75f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )

                                        if (isMine) {
                                            Spacer(Modifier.width(5.dp))

                                            Text(
                                                receiptSymbol,
                                                color = receiptTextColor,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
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

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(
                    horizontal = 14.dp,
                    vertical = 6.dp
                ),
                style = MaterialTheme.typography.bodySmall
            )
        }

        HorizontalDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(
                    horizontal = 10.dp,
                    vertical = 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = messageDraft,
                onValueChange = {
                    if (it.length <= 10000) {
                        messageDraft = it
                    }
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("Write a message...")
                },
                enabled = !isSending,
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                )
            )

            Spacer(Modifier.width(8.dp))

            IconButton(
                onClick = {
                    val textToSend = messageDraft.trim()

                    if (
                        textToSend.isNotEmpty() &&
                        !isSending
                    ) {
                        scope.launch {
                            isSending = true
                            errorMessage = null

                            try {
                                val result =
                                    MessagingRepository.sendTextMessage(
                                        conversationId = conversationId,
                                        message = textToSend
                                    )

                                if (result.success) {
                                    messageDraft = ""
                                    loadConversation()
                                } else {
                                    errorMessage = safeError(
                                        result.error,
                                        "Message could not be sent. Please try again."
                                    )
                                }
                            } catch (_: Exception) {
                                errorMessage =
                                    "Message could not be sent. Please try again."
                            } finally {
                                isSending = false
                            }
                        }
                    }
                },
                enabled = messageDraft.isNotBlank() && !isSending
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Default.Send,
                        contentDescription = "Send message",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
