package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun NexoShortVideoCommentsDialog(
    postId: String,
    onDismiss: () -> Unit,
    onCommentAdded: () -> Unit,
    loadCommentPageAction: suspend (String, String?, String?, Int) -> Result<NexoPostCommentPage> = { id, afterCreatedAt, afterCommentId, limit ->
        PostsRepository.loadCommentPage(id, afterCreatedAt, afterCommentId, limit)
    },
    toggleCommentReactionAction: suspend (String, String) -> Result<NexoPostCommentReactionResult> = { commentId, reaction ->
        PostsRepository.toggleCommentReaction(commentId, reaction)
    },
    addCommentAction: suspend (String, String) -> Result<Unit> = { id, body ->
        PostsRepository.addComment(id, body)
    },
    addCommentReplyAction: suspend (String, String, String) -> Result<Unit> = { id, parentId, body ->
        PostsRepository.addCommentReply(id, parentId, body)
    }
) {
    val scope = rememberCoroutineScope()
    var comments by remember(postId) { mutableStateOf(emptyList<NexoPostComment>()) }
    var commentText by remember(postId) { mutableStateOf("") }
    var commentToReport by remember(postId) { mutableStateOf<NexoPostComment?>(null) }
    var replyingToComment by remember(postId) { mutableStateOf<NexoPostComment?>(null) }
    var reactionMenuCommentId by remember(postId) { mutableStateOf<String?>(null) }
    var reactingCommentIds by remember(postId) { mutableStateOf(emptySet<String>()) }
    var isLoading by remember(postId) { mutableStateOf(false) }
    var isLoadingMore by remember(postId) { mutableStateOf(false) }
    var hasMoreComments by remember(postId) { mutableStateOf(false) }
    var nextCursorCreatedAt by remember(postId) { mutableStateOf<String?>(null) }
    var nextCursorCommentId by remember(postId) { mutableStateOf<String?>(null) }
    var isSending by remember(postId) { mutableStateOf(false) }
    var commentsLoadError by remember(postId) { mutableStateOf<String?>(null) }
    var olderCommentsLoadError by remember(postId) { mutableStateOf<String?>(null) }
    var commentActionError by remember(postId) { mutableStateOf<String?>(null) }

    suspend fun refreshComments() {
        if (isLoading) return
        isLoading = true
        commentsLoadError = null
        olderCommentsLoadError = null
        try {
            val result = loadCommentPageAction(postId, null, null, 20)
            if (result.isSuccess) {
                val page = result.getOrThrow()
                comments = page.comments
                hasMoreComments = page.hasMore
                nextCursorCreatedAt = page.nextCursorCreatedAt
                nextCursorCommentId = page.nextCursorCommentId
                commentsLoadError = null
            } else {
                commentsLoadError = result.exceptionOrNull()?.message
                    ?: "Comments couldn't be loaded. Please try again."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            commentsLoadError = exception.message?.takeIf { it.isNotBlank() }
                ?: "Comments couldn't be loaded. Please try again."
        } finally {
            isLoading = false
        }
    }

    fun loadMoreComments() {
        val cursorCreatedAt = nextCursorCreatedAt ?: return
        val cursorCommentId = nextCursorCommentId ?: return
        if (!hasMoreComments || isLoadingMore || isLoading) return
        scope.launch {
            isLoadingMore = true
            olderCommentsLoadError = null
            try {
                val result = loadCommentPageAction(
                    postId,
                    cursorCreatedAt,
                    cursorCommentId,
                    20
                )
                if (result.isSuccess) {
                    val page = result.getOrThrow()
                    comments = (comments + page.comments).distinctBy(NexoPostComment::commentId)
                    hasMoreComments = page.hasMore
                    nextCursorCreatedAt = page.nextCursorCreatedAt
                    nextCursorCommentId = page.nextCursorCommentId
                    olderCommentsLoadError = null
                } else {
                    olderCommentsLoadError = result.exceptionOrNull()?.message
                        ?: "Older comments couldn't be loaded."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                olderCommentsLoadError = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Older comments couldn't be loaded."
            } finally {
                isLoadingMore = false
            }
        }
    }

    fun toggleCommentReaction(commentId: String, reaction: String) {
        if (commentId in reactingCommentIds) return
        reactingCommentIds = reactingCommentIds + commentId
        commentActionError = null
        scope.launch {
            try {
                val result = toggleCommentReactionAction(commentId, reaction)
                if (result.isSuccess) {
                    val state = result.getOrThrow()
                    comments = comments.map { comment ->
                        if (comment.commentId == commentId) {
                            comment.copy(
                                reactionCount = state.reactionCount,
                                viewerReaction = state.viewerReaction
                            )
                        } else comment
                    }
                } else {
                    commentActionError = result.exceptionOrNull()?.message
                        ?: "The comment reaction couldn't be saved."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                commentActionError = exception.message?.takeIf { it.isNotBlank() }
                    ?: "The comment reaction couldn't be saved."
            } finally {
                reactingCommentIds = reactingCommentIds - commentId
            }
        }
    }


    LaunchedEffect(postId) { refreshComments() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comments") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (isLoading && comments.isEmpty()) {
                    NexoLoadingState(message = "Loading comments…")
                }
                comments.forEach { comment ->
                    Column(
                        modifier = Modifier.padding(start = if (comment.parentCommentId != null) 18.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(comment.authorName.ifBlank { "NEXO member" }, fontWeight = FontWeight.SemiBold)
                        Text(comment.body)
                        comment.attachments.forEach { attachment ->
                            val mediaUrl = attachment.signedUrl
                            if (attachment.mediaType == "image" && !mediaUrl.isNullOrBlank()) {
                                coil.compose.SubcomposeAsyncImage(
                                    model = mediaUrl,
                                    contentDescription = "Comment attachment: ${attachment.fileName}",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                                )
                            } else if (attachment.mediaType == "video" && !mediaUrl.isNullOrBlank()) {
                                NexoInlineVideoPreview(
                                    source = mediaUrl,
                                    modifier = Modifier.fillMaxWidth().height(200.dp),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    description = "Comment video: ${attachment.fileName}"
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                comment.createdAt,
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (comment.parentCommentId == null) {
                                NexoTextButton(onClick = { replyingToComment = comment }, enabled = !isSending) {
                                    Text("Reply")
                                }
                            }
                            if (!comment.isOwnComment) {
                                NexoTextButton(onClick = { commentToReport = comment }, enabled = !isSending) {
                                    Text("Report")
                                }
                            }
                            Box {
                                val selected = NexoCommentReactions.find(comment.viewerReaction)
                                NexoTextButton(
                                    onClick = { reactionMenuCommentId = comment.commentId },
                                    enabled = comment.commentId !in reactingCommentIds
                                ) {
                                    Text(selected?.let { "${it.emoji} ${it.label}" } ?: "React")
                                }
                                DropdownMenu(
                                    expanded = reactionMenuCommentId == comment.commentId,
                                    onDismissRequest = { reactionMenuCommentId = null }
                                ) {
                                    NexoCommentReactions.options.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text("${option.emoji} ${option.label}") },
                                            onClick = {
                                                reactionMenuCommentId = null
                                                toggleCommentReaction(comment.commentId, option.id)
                                            }
                                        )
                                    }
                                }
                            }
                            if (comment.reactionCount > 0) {
                                Text(
                                    comment.reactionCount.toString(),
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                commentsLoadError?.let { message ->
                    NexoErrorState(
                        message = message,
                        onRetry = {
                            if (!isLoading && !isLoadingMore) {
                                scope.launch { refreshComments() }
                            }
                        }
                    )
                }
                commentActionError?.let { message -> NexoInlineError(message) }
                when {
                    olderCommentsLoadError != null -> {
                        NexoErrorState(
                            message = olderCommentsLoadError.orEmpty(),
                            onRetry = {
                                if (!isLoading && !isLoadingMore) loadMoreComments()
                            }
                        )
                    }
                    hasMoreComments -> {
                        NexoOutlinedActionButton(
                            text = if (isLoadingMore) "Loading comments…" else "Load older comments",
                            onClick = { loadMoreComments() },
                            enabled = !isLoadingMore,
                            loading = isLoadingMore
                        )
                    }
                }
                if (!isLoading && comments.isEmpty() && commentsLoadError == null) {
                    NexoEmptyState(
                        title = "No comments yet",
                        message = "Start the conversation.",
                        modifier = Modifier.heightIn(min = 96.dp)
                    )
                }
                replyingToComment?.let { parent ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Replying to ${parent.authorName.ifBlank { "NEXO member" }}",
                            modifier = Modifier.weight(1f),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                        )
                        NexoTextButton(onClick = { replyingToComment = null }, enabled = !isSending) {
                            Text("Cancel")
                        }
                    }
                }
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it.take(2000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (replyingToComment == null) "Write a comment" else "Write a reply") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSending
                )
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = commentText.trim().isNotEmpty() && !isSending,
                onClick = {
                    scope.launch {
                        isSending = true
                        commentActionError = null
                        try {
                            val replyTarget = replyingToComment
                            val result = if (replyTarget == null) {
                                addCommentAction(postId, commentText)
                            } else {
                                addCommentReplyAction(postId, replyTarget.commentId, commentText)
                            }
                            if (result.isSuccess) {
                                commentText = ""
                                replyingToComment = null
                                onCommentAdded()
                                refreshComments()
                            } else {
                                commentActionError = result.exceptionOrNull()?.message
                                    ?: "Your comment couldn't be sent. Please try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            commentActionError = exception.message?.takeIf { it.isNotBlank() }
                                ?: "Your comment couldn't be sent. Please try again."
                        } finally {
                            isSending = false
                        }
                    }
                }
            ) {
                if (isSending) NexoInlineProgressIndicator(description = "Sending video", size = 18.dp)
                else Text("Send")
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    commentToReport?.let { selectedComment ->
        NexoCommentReportDialog(
            comment = selectedComment,
            onDismiss = { commentToReport = null }
        )
    }
}


@Composable
internal fun NexoShortVideoShareConversationOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
internal fun NexoShortVideoShareDialog(
    item: NexoShortVideoItem,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var mode by remember(item.videoAttachmentId) { mutableStateOf("chat") }
    var conversations by remember(item.videoAttachmentId) { mutableStateOf(emptyList<NexoConversationSummary>()) }
    var selectedConversationId by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }
    var isLoading by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var isSending by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var errorMessage by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }
    var optionsError by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }
    var statusMessage by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }
    var commentary by remember(item.videoAttachmentId) { mutableStateOf("") }
    var visibility by remember(item.videoAttachmentId) { mutableStateOf("friends") }
    var visibilityMenu by remember(item.videoAttachmentId) { mutableStateOf(false) }

    suspend fun loadShareOptions() {
        if (isLoading) return
        isLoading = true
        optionsError = null
        try {
            val friendsResult = FriendsRepository.loadMyFriends(limit = 100, offset = 0)
            if (friendsResult.success) {
                val inbox = MessagingRepository.loadMyConversations(
                    friends = friendsResult.friends,
                    limit = 100,
                    offset = 0,
                    includeArchived = false
                )
                if (inbox.success) {
                    conversations = inbox.data.orEmpty()
                        .filter { it.conversationType == "direct" || it.conversationType == "group" }
                } else {
                    optionsError = inbox.error ?: "Conversations couldn't be loaded."
                }
            } else {
                optionsError = friendsResult.error ?: "Friends couldn't be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            optionsError = exception.message?.takeIf { it.isNotBlank() }
                ?: "Conversations couldn't be loaded."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(item.videoAttachmentId) {
        loadShareOptions()
    }

    val sourcePostId = item.sharedPostId ?: item.postId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share video") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    NexoOutlinedActionButton(text = "Send to chat", onClick = { mode = "chat"; errorMessage = null; statusMessage = null })
                    NexoOutlinedActionButton(text = "Repost to feed", onClick = { mode = "repost"; errorMessage = null; statusMessage = null })
                }

                if (mode == "chat") {
                    Text("Choose a conversation", fontWeight = FontWeight.SemiBold)
                    when {
                        isLoading -> NexoLoadingState(message = "Loading conversations…")
                        optionsError != null -> NexoErrorState(
                            message = optionsError.orEmpty(),
                            onRetry = { scope.launch { loadShareOptions() } }
                        )
                        conversations.isEmpty() -> NexoEmptyState(
                            title = "No conversations available",
                            message = "Start a conversation before sharing a video.",
                            modifier = Modifier.heightIn(min = 96.dp)
                        )
                        else -> {
                        conversations.forEach { conversation ->
                            NexoShortVideoShareConversationOption(
                                title = conversation.otherUserName,
                                subtitle = if (conversation.conversationType == "direct") "Direct conversation"
                                else if (conversation.conversationType == "channel") "Channel"
                                else "Group conversation",
                                selected = selectedConversationId == conversation.conversationId,
                                enabled = !isSending && statusMessage == null,
                                onSelect = { selectedConversationId = conversation.conversationId }
                            )
                        }
                        }
                    }
                } else {
                    Text("Add a message (optional)")
                    OutlinedTextField(
                        value = commentary,
                        onValueChange = { commentary = it.take(5000) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    NexoOutlinedActionButton(
                        text = "Audience: " + when (visibility) {
                            "public" -> "Public"
                            "followers" -> "Followers"
                            "only_me" -> "Only me"
                            else -> "Friends"
                        },
                        onClick = { visibilityMenu = true }
                    )
                    DropdownMenu(expanded = visibilityMenu, onDismissRequest = { visibilityMenu = false }) {
                        listOf(
                            "public" to "Public",
                            "friends" to "Friends",
                            "followers" to "Followers",
                            "only_me" to "Only me"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.second) },
                                onClick = { visibility = option.first; visibilityMenu = false }
                            )
                        }
                    }
                    Text(
                        "The original video's privacy settings still apply. Reposting cannot make private content public.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                }
                errorMessage?.let { NexoInlineError(it) }
                statusMessage?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.primary) }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !isSending && statusMessage == null && (if (mode == "chat") selectedConversationId != null else true),
                onClick = {
                    scope.launch {
                        isSending = true
                        errorMessage = null
                        try {
                            if (mode == "chat") {
                                val conversationId = selectedConversationId
                                if (conversationId != null) {
                                    val result = MessagingRepository.sendPostShare(conversationId, sourcePostId)
                                    if (result.success) {
                                        statusMessage = "Video shared successfully. You can close this dialog."
                                    } else {
                                        errorMessage = result.error ?: "Video couldn't be shared."
                                    }
                                }
                            } else {
                                val result = PostsRepository.createRepost(sourcePostId, commentary, visibility)
                                if (result.isSuccess) {
                                    statusMessage = "Video reposted to your feed successfully. You can close this dialog."
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message
                                        ?: "Video couldn't be reposted. Check the original post's audience."
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            errorMessage = exception.message?.takeIf { it.isNotBlank() }
                                ?: "Video couldn't be shared. Please try again."
                        } finally {
                            isSending = false
                        }
                    }
                }
            ) {
                if (isSending) NexoInlineProgressIndicator(description = if (mode == "chat") "Sharing video to conversation" else "Reposting video", size = 18.dp)
                else Text(if (mode == "chat") "Send" else "Repost")
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun NexoShortVideoReportDialog(
    item: NexoShortVideoItem,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var reason by remember(item.videoAttachmentId) { mutableStateOf("spam") }
    var details by remember(item.videoAttachmentId) { mutableStateOf("") }
    var reasonMenu by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var isSending by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var errorMessage by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }
    var statusMessage by remember(item.videoAttachmentId) { mutableStateOf<String?>(null) }

    val reasons = listOf(
        "spam" to "Spam or misleading",
        "harassment" to "Harassment or bullying",
        "hate" to "Hate or discrimination",
        "violence" to "Violence or dangerous content",
        "sexual_content" to "Sexual content",
        "scam" to "Scam or fraud",
        "misinformation" to "Misinformation",
        "other" to "Other"
    )

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        title = { Text("Report video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Reports are private and reviewed by NEXO moderators.")
                NexoOutlinedActionButton(
                    text = reasons.first { it.first == reason }.second,
                    onClick = { reasonMenu = true }
                )
                DropdownMenu(expanded = reasonMenu, onDismissRequest = { reasonMenu = false }) {
                    reasons.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.second) },
                            onClick = { reason = option.first; reasonMenu = false }
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Additional details (optional)") },
                    minLines = 2,
                    maxLines = 4
                )
                errorMessage?.let { NexoInlineError(it) }
                statusMessage?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.primary) }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !isSending && statusMessage == null,
                onClick = {
                    scope.launch {
                        isSending = true
                        errorMessage = null
                        try {
                            val result = ShortVideoRepository.submitReport(
                                postId = item.videoPostId,
                                attachmentId = item.videoAttachmentId,
                                reason = reason,
                                details = details
                            )
                            if (result.isSuccess) {
                                statusMessage = "Report submitted. Thank you. You can close this dialog."
                            } else {
                                errorMessage = if (result.exceptionOrNull()?.message.orEmpty().contains("already reported", true)) {
                                    "You've already reported this video."
                                } else {
                                    result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                                        ?: "Your report couldn't be submitted. Please try again."
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            errorMessage = exception.message?.takeIf { it.isNotBlank() }
                                ?: "Your report couldn't be submitted. Please try again."
                        } finally {
                            isSending = false
                        }
                    }
                }
            ) {
                if (isSending) NexoInlineProgressIndicator(description = "Submitting video report", size = 18.dp)
                else Text("Submit report")
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isSending) { Text("Cancel") }
        }
    )
}


@Composable
internal fun NexoCommentReportDialog(
    comment: NexoPostComment,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var reason by remember(comment.commentId) { mutableStateOf("spam") }
    var details by remember(comment.commentId) { mutableStateOf("") }
    var reasonMenu by remember(comment.commentId) { mutableStateOf(false) }
    var isSending by remember(comment.commentId) { mutableStateOf(false) }
    var errorMessage by remember(comment.commentId) { mutableStateOf<String?>(null) }
    var statusMessage by remember(comment.commentId) { mutableStateOf<String?>(null) }

    val reasons = listOf(
        "spam" to "Spam or misleading",
        "harassment" to "Harassment or bullying",
        "hate" to "Hate or discrimination",
        "violence" to "Violence or dangerous content",
        "sexual_content" to "Sexual content",
        "scam" to "Scam or fraud",
        "misinformation" to "Misinformation",
        "other" to "Other"
    )

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        title = { Text("Report comment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Reports are private and reviewed by NEXO moderators.")
                NexoOutlinedActionButton(
                    text = reasons.first { it.first == reason }.second,
                    onClick = { reasonMenu = true },
                    enabled = !isSending && statusMessage == null
                )
                DropdownMenu(expanded = reasonMenu, onDismissRequest = { reasonMenu = false }) {
                    reasons.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.second) },
                            onClick = { reason = option.first; reasonMenu = false }
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Additional details (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSending && statusMessage == null
                )
                errorMessage?.let { NexoInlineError(it) }
                statusMessage?.let {
                    Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !isSending,
                onClick = {
                    if (statusMessage != null) {
                        onDismiss()
                    } else {
                        scope.launch {
                            isSending = true
                            errorMessage = null
                            try {
                                val result = PostsRepository.submitCommentReport(
                                    commentId = comment.commentId,
                                    reason = reason,
                                    details = details
                                )
                                if (result.isSuccess) {
                                    statusMessage = "Report submitted. Thank you. You can close this dialog."
                                } else {
                                    errorMessage = if (result.exceptionOrNull()?.message.orEmpty()
                                            .contains("already reported", true)
                                    ) {
                                        "You've already reported this comment."
                                    } else {
                                        result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                                            ?: "Your report couldn't be submitted. Please try again."
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (exception: Exception) {
                                errorMessage = exception.message?.takeIf { it.isNotBlank() }
                                    ?: "Your report couldn't be submitted. Please try again."
                            } finally {
                                isSending = false
                            }
                        }
                    }
                }
            ) {
                if (isSending) NexoInlineProgressIndicator(description = "Submitting report", size = 18.dp)
                else Text(if (statusMessage != null) "Close" else "Submit report")
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isSending) { Text("Cancel") }
        }
    )
}
