package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun MessagingReadReceiptPrivacySection(
    loadReadReceiptPreference: suspend () -> NexoMessagingResult<Boolean> = {
        MessagingRepository.loadReadReceiptPreference()
    },
    updateReadReceiptPreference: suspend (Boolean) -> NexoMessagingResult<Boolean> = { enabled ->
        MessagingRepository.updateReadReceiptPreference(enabled)
    },
    loadMessagingPrivacy: suspend () -> NexoMessagingResult<String> = {
        MessagingRepository.loadMessagingPrivacy()
    },
    updateMessagingPrivacy: suspend (String) -> NexoMessagingResult<Boolean> = { setting ->
        MessagingRepository.updateMessagingPrivacy(setting)
    }
) {
    val scope = rememberCoroutineScope()
    var readReceiptsEnabled by remember { mutableStateOf(true) }
    var readReceiptLoading by remember { mutableStateOf(true) }
    var readReceiptLoaded by remember { mutableStateOf(false) }
    var readReceiptSaving by remember { mutableStateOf(false) }
    var readReceiptError by remember { mutableStateOf<String?>(null) }

    var messageAudience by remember { mutableStateOf("friends_only") }
    var audienceLoading by remember { mutableStateOf(true) }
    var audienceLoaded by remember { mutableStateOf(false) }
    var audienceSaving by remember { mutableStateOf(false) }
    var audienceError by remember { mutableStateOf<String?>(null) }

    suspend fun reloadReadReceiptPreference() {
        readReceiptLoading = true
        readReceiptError = null
        try {
            val result = loadReadReceiptPreference()
            if (result.success) {
                readReceiptsEnabled = result.data ?: true
                readReceiptLoaded = true
            } else {
                readReceiptError = result.error ?: "Read receipt preference could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            readReceiptError = "Read receipt preference could not be loaded. Please try again."
        } finally {
            readReceiptLoading = false
        }
    }

    suspend fun reloadMessagingPrivacy() {
        audienceLoading = true
        audienceError = null
        try {
            val result = loadMessagingPrivacy()
            val setting = result.data
            if (result.success && setting in setOf("everyone", "friends_only", "nobody")) {
                messageAudience = setting
                audienceLoaded = true
            } else {
                audienceError = result.error ?: "Messaging privacy preference could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            audienceError = "Messaging privacy preference could not be loaded. Please try again."
        } finally {
            audienceLoading = false
        }
    }

    LaunchedEffect(Unit) {
        reloadReadReceiptPreference()
        reloadMessagingPrivacy()
    }

    NexoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
        ) {
            Text(
                "Messaging Privacy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text("Who can message you?", fontWeight = FontWeight.SemiBold)
            Text(
                "Choose who can start a new direct conversation with you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (audienceLoading && !audienceLoaded) {
                NexoLoadingState(
                    message = "Loading message privacy…",
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (audienceError != null && !audienceLoaded) {
                NexoErrorState(
                    message = audienceError.orEmpty(),
                    onRetry = { scope.launch { reloadMessagingPrivacy() } }
                )
            } else {
                val audienceOptions = listOf(
                    Triple(
                        "everyone",
                        "Everyone",
                        "Anyone may start a direct conversation."
                    ),
                    Triple(
                        "friends_only",
                        "Friends only",
                        "Friends can message directly; others must send a message request."
                    ),
                    Triple(
                        "nobody",
                        "Nobody",
                        "New direct conversations and message requests are blocked."
                    )
                )
                audienceOptions.forEach { (value, title, description) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = audienceLoaded && !audienceSaving && !audienceLoading) {
                                val previous = messageAudience
                                messageAudience = value
                                audienceSaving = true
                                audienceError = null
                                scope.launch {
                                    try {
                                        val result = updateMessagingPrivacy(value)
                                        if (!result.success) {
                                            messageAudience = previous
                                            audienceError = result.error
                                                ?: "Messaging privacy preference could not be saved."
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        messageAudience = previous
                                        audienceError = "Messaging privacy preference could not be saved. Please try again."
                                    } finally {
                                        audienceSaving = false
                                    }
                                }
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = messageAudience == value,
                            onClick = {
                                if (audienceLoaded && !audienceSaving && !audienceLoading) {
                                    val previous = messageAudience
                                    messageAudience = value
                                    audienceSaving = true
                                    audienceError = null
                                    scope.launch {
                                        try {
                                            val result = updateMessagingPrivacy(value)
                                            if (!result.success) {
                                                messageAudience = previous
                                                audienceError = result.error
                                                    ?: "Messaging privacy preference could not be saved."
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            messageAudience = previous
                                            audienceError = "Messaging privacy preference could not be saved. Please try again."
                                        } finally {
                                            audienceSaving = false
                                        }
                                    }
                                }
                            },
                            enabled = audienceLoaded && !audienceSaving && !audienceLoading
                        )
                        Spacer(Modifier.width(NexoSpacing.xs))
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.Medium)
                            Text(
                                description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (audienceSaving || (audienceLoading && audienceLoaded)) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            audienceError?.takeIf { audienceLoaded }?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Read receipts", fontWeight = FontWeight.Medium)
                    Text(
                        "When off, other members won't see when you've read their messages. Your chats will still mark as read for unread counts and disappearing-message timing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = readReceiptsEnabled,
                    enabled = readReceiptLoaded && !readReceiptLoading && !readReceiptSaving,
                    onCheckedChange = { next ->
                        val previous = readReceiptsEnabled
                        readReceiptsEnabled = next
                        readReceiptSaving = true
                        readReceiptError = null
                        scope.launch {
                            try {
                                val result = updateReadReceiptPreference(next)
                                if (!result.success) {
                                    readReceiptsEnabled = previous
                                    readReceiptError = result.error
                                        ?: "Read receipt setting could not be saved."
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                readReceiptsEnabled = previous
                                readReceiptError = "Read receipt setting could not be saved. Please try again."
                            } finally {
                                readReceiptSaving = false
                            }
                        }
                    }
                )
            }
            if (readReceiptLoading && !readReceiptLoaded) {
                NexoLoadingState(
                    message = "Loading read receipt preference…",
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (readReceiptError != null && !readReceiptLoaded) {
                NexoErrorState(
                    message = readReceiptError.orEmpty(),
                    onRetry = { scope.launch { reloadReadReceiptPreference() } }
                )
            }
            if (readReceiptSaving || (readReceiptLoading && readReceiptLoaded)) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            readReceiptError?.takeIf { readReceiptLoaded }?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
