package com.nexo.community

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage

internal data class NexoCommentUiItem(
    val commentId: String,
    val parentCommentId: String? = null,
    val authorId: String,
    val authorName: String,
    val profilePhotoUrl: String? = null,
    val body: String,
    val createdAt: String? = null,
    val isOwnComment: Boolean = false,
    val isPostAuthor: Boolean = false,
    val isVerified: Boolean = false,
    val isFollowingAuthor: Boolean = true,
    val reactionCount: Long = 0L,
    val viewerReaction: String? = null,
    val viewerDownvoted: Boolean = false,
    val topReactions: List<String> = emptyList(),
    val attachments: List<NexoPostCommentAttachment> = emptyList()
)

internal data class NexoCommentPendingAttachmentUi(
    val fileName: String,
    val mimeType: String,
    val model: Any
)

private val FbCommentBlue = Color(0xFF1877F2)
private val FbCommentPillLight = Color(0xFFF0F2F5)
private val FbCommentPillDark = Color(0xFF3A3B3C)
private val FbCommentSheetBgLight = Color(0xFFFFFFFF)
private val FbCommentSheetBgDark = Color(0xFF242526)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NexoFacebookCommentsBottomSheet(
    postReactionCount: Long,
    postShareCount: Long,
    postTopReactions: List<String>,
    comments: List<NexoCommentUiItem>,
    sortOrder: NexoCommentSortOrder,
    onSortOrderChange: (NexoCommentSortOrder) -> Unit,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMoreComments: Boolean,
    commentsLoadError: String?,
    olderCommentsLoadError: String?,
    commentActionError: String?,
    onRetryLoad: () -> Unit,
    onLoadMore: () -> Unit,
    viewerDisplayName: String?,
    draftText: String,
    onDraftChange: (String) -> Unit,
    replyingTo: NexoCommentUiItem?,
    onStartReply: (NexoCommentUiItem) -> Unit,
    onCancelReply: () -> Unit,
    pendingAttachments: List<NexoCommentPendingAttachmentUi> = emptyList(),
    loadingMedia: Boolean = false,
    onAttachMediaClick: (() -> Unit)? = null,
    onRemovePendingAttachment: ((Int) -> Unit)? = null,
    onSendComment: () -> Unit,
    onQuickStickerSend: ((String) -> Unit)? = null,
    isSending: Boolean,
    reactingCommentIds: Set<String> = emptySet(),
    downvotingCommentIds: Set<String> = emptySet(),
    onToggleReaction: (NexoCommentUiItem, String) -> Unit,
    onToggleDownvote: ((NexoCommentUiItem) -> Unit)? = null,
    onFollowAuthor: ((String) -> Unit)? = null,
    onOpenMemberProfile: ((String) -> Unit)? = null,
    editingCommentId: String? = null,
    editingDraft: String = "",
    onEditingDraftChange: ((String) -> Unit)? = null,
    onStartEdit: ((NexoCommentUiItem) -> Unit)? = null,
    onCancelEdit: (() -> Unit)? = null,
    onSaveEdit: ((NexoCommentUiItem) -> Unit)? = null,
    savingEdit: Boolean = false,
    onDeleteComment: ((NexoCommentUiItem) -> Unit)? = null,
    onReportComment: ((NexoCommentUiItem) -> Unit)? = null,
    canModerateComments: Boolean = false,
    supportsSortSelector: Boolean = true,
    canComment: Boolean = true,
    onDismiss: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val sheetBg = if (dark) FbCommentSheetBgDark else FbCommentSheetBgLight
    val pillBg = if (dark) FbCommentPillDark else FbCommentPillLight
    val mutedText = if (dark) Color(0xFFB0B3B8) else Color(0xFF65676B)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSortSheet by remember { mutableStateOf(false) }
    var showStickerTray by remember { mutableStateOf(false) }
    var reactionMenuCommentId by remember { mutableStateOf<String?>(null) }

    val authorNameByCommentId = remember(comments) {
        comments.associate { it.commentId to it.authorName }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSending) onDismiss() },
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // 1. Header summary bar (Reaction stack + count on left, Shares count on right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeIds = remember(postTopReactions, postReactionCount) {
                    when {
                        postTopReactions.isNotEmpty() -> postTopReactions.take(3)
                        postReactionCount > 0L -> listOf("like")
                        else -> emptyList()
                    }
                }
                if (badgeIds.isNotEmpty()) {
                    StackedReactionBadges(reactionIds = badgeIds)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = postReactionCount.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = "Comments",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.weight(1f))
                val rightLabel = when {
                    postShareCount > 0L ->
                        if (postShareCount == 1L) "1 share" else "$postShareCount shares"
                    comments.isNotEmpty() ->
                        if (comments.size == 1) "1 comment" else "${comments.size} comments"
                    else -> ""
                }
                if (rightLabel.isNotBlank()) {
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedText
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (supportsSortSelector) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showSortSheet = true }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = sortOrder.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Change comment sort order",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 2. Scrollable comments feed
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when {
                    isLoading && comments.isEmpty() -> {
                        item(key = "comments-loading") {
                            NexoLoadingState(
                                message = "Loading comments…",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp)
                            )
                        }
                    }

                    commentsLoadError != null && comments.isEmpty() -> {
                        item(key = "comments-error") {
                            NexoErrorState(
                                message = commentsLoadError,
                                onRetry = onRetryLoad,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            )
                        }
                    }

                    comments.isEmpty() -> {
                        item(key = "comments-empty") {
                            NexoEmptyState(
                                title = "No comments yet",
                                message = "Be the first to comment.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp)
                            )
                        }
                    }

                    else -> {
                        if (commentsLoadError != null) {
                            item(key = "comments-inline-error") {
                                NexoInlineError(
                                    commentsLoadError,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                            }
                        }

                        items(comments, key = { it.commentId }) { item ->
                            val parentAuthor = item.parentCommentId?.let { authorNameByCommentId[it] }
                            FacebookCommentRow(
                                item = item,
                                parentAuthorName = parentAuthor,
                                dark = dark,
                                mutedText = mutedText,
                                isEditing = editingCommentId == item.commentId,
                                editingDraft = editingDraft,
                                onEditingDraftChange = onEditingDraftChange,
                                onCancelEdit = onCancelEdit,
                                onSaveEdit = { onSaveEdit?.invoke(item) },
                                savingEdit = savingEdit,
                                reactionBusy = item.commentId in reactingCommentIds,
                                downvoteBusy = item.commentId in downvotingCommentIds,
                                reactionMenuOpen = reactionMenuCommentId == item.commentId,
                                onOpenReactionMenu = { reactionMenuCommentId = item.commentId },
                                onDismissReactionMenu = { reactionMenuCommentId = null },
                                onSelectReaction = { reaction ->
                                    reactionMenuCommentId = null
                                    onToggleReaction(item, reaction)
                                },
                                onQuickLike = {
                                    onToggleReaction(item, item.viewerReaction ?: "like")
                                },
                                onToggleDownvote = if (onToggleDownvote != null) {
                                    { onToggleDownvote(item) }
                                } else null,
                                onReply = { onStartReply(item) },
                                onFollowAuthor = if (onFollowAuthor != null && !item.isOwnComment && !item.isFollowingAuthor) {
                                    { onFollowAuthor(item.authorId) }
                                } else null,
                                onOpenMemberProfile = onOpenMemberProfile,
                                onStartEdit = if (item.isOwnComment && onStartEdit != null) {
                                    { onStartEdit(item) }
                                } else null,
                                onDelete = if ((item.isOwnComment || canModerateComments) && onDeleteComment != null) {
                                    { onDeleteComment(item) }
                                } else null,
                                onReport = if (!item.isOwnComment && onReportComment != null) {
                                    { onReportComment(item) }
                                } else null
                            )
                        }

                        when {
                            olderCommentsLoadError != null -> {
                                item(key = "older-comments-error") {
                                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                        NexoErrorState(
                                            message = olderCommentsLoadError,
                                            onRetry = onLoadMore
                                        )
                                    }
                                }
                            }

                            hasMoreComments -> {
                                item(key = "load-older-comments") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        NexoOutlinedActionButton(
                                            text = if (isLoadingMore) "Loading comments…" else "Load older comments",
                                            onClick = onLoadMore,
                                            enabled = !isLoadingMore,
                                            loading = isLoadingMore
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Sticky Facebook Footer (Error banner, Replying indicator, Pending attachments, Emoji strip, Pill input + actions)
            if (canComment) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sheetBg)
                        .padding(top = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                commentActionError?.let { err ->
                    NexoInlineError(
                        message = err,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    )
                }

                replyingTo?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Replying to ",
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedText
                        )
                        Text(
                            text = target.authorName.ifBlank { "NEXO member" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = " · ",
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedText
                        )
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = mutedText,
                            modifier = Modifier.clickable(enabled = !isSending) { onCancelReply() }
                        )
                    }
                }

                if (pendingAttachments.isNotEmpty() || loadingMedia) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(pendingAttachments.size) { index ->
                            val att = pendingAttachments[index]
                            Box(modifier = Modifier.size(64.dp)) {
                                if (att.mimeType.startsWith("image/")) {
                                    SubcomposeAsyncImage(
                                        model = att.model,
                                        contentDescription = att.fileName,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.size(64.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = pillBg
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Default.PlayCircleOutline,
                                                contentDescription = att.fileName,
                                                tint = FbCommentBlue,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(20.dp)
                                        .clickable(enabled = !isSending && !loadingMedia) {
                                            onRemovePendingAttachment?.invoke(index)
                                        },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.7f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove attachment",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (loadingMedia) {
                            item {
                                NexoInlineProgressIndicator(
                                    description = "Preparing attachment",
                                    size = 20.dp
                                )
                            }
                        }
                    }
                }

                if (showStickerTray) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onAttachMediaClick != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = pillBg,
                                modifier = Modifier.clickable(
                                    enabled = !isSending && !loadingMedia &&
                                        pendingAttachments.size < NexoCommentMediaRules.MAX_ATTACHMENTS
                                ) {
                                    showStickerTray = false
                                    onAttachMediaClick()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.AddPhotoAlternate,
                                        contentDescription = "Photo or Video",
                                        tint = FbCommentBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Photo/Video", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(NexoQuickCommentStickers) { (emoji, desc) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = pillBg,
                                    modifier = Modifier.clickable(enabled = !isSending) {
                                        showStickerTray = false
                                        if (onQuickStickerSend != null) {
                                            onQuickStickerSend(emoji)
                                        } else {
                                            onDraftChange((draftText + emoji).take(2000))
                                        }
                                    }
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 22.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick emoji bar matching Screenshots 4, 5 & 7
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoQuickCommentEmojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !isSending) {
                                    onDraftChange((draftText + emoji).take(2000))
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }

                // Rounded pill input container + '+' and Send actions (matching Screenshots 4 & 5!)
                val cleanViewerName = viewerDisplayName?.trim()?.takeIf { it.isNotEmpty() }
                val placeholderText = when {
                    replyingTo != null -> "Write a reply…"
                    cleanViewerName != null -> "Comment as $cleanViewerName"
                    else -> "Write a comment"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = pillBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = draftText,
                                onValueChange = { onDraftChange(it.take(2000)) },
                                enabled = !isSending && !loadingMedia,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(FbCommentBlue),
                                maxLines = 5,
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (draftText.isEmpty()) {
                                            Text(
                                                text = placeholderText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                            if (draftText.length >= 1800) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${draftText.length}/2000",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (draftText.length >= 1950) MaterialTheme.colorScheme.error else mutedText
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(34.dp)
                                .border(1.5.dp, mutedText.copy(alpha = 0.6f), CircleShape)
                                .clickable(enabled = !isSending && !loadingMedia) {
                                    showStickerTray = !showStickerTray
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add sticker, photo or GIF",
                                    tint = mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (onAttachMediaClick != null) {
                            IconButton(
                                onClick = onAttachMediaClick,
                                enabled = !isSending && !loadingMedia &&
                                    pendingAttachments.size < NexoCommentMediaRules.MAX_ATTACHMENTS,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Attach photo or video",
                                    tint = mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { showStickerTray = !showStickerTray },
                                enabled = !isSending,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEmotions,
                                    contentDescription = "Choose sticker",
                                    tint = mutedText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        val canSend = (draftText.trim().isNotEmpty() || pendingAttachments.isNotEmpty()) &&
                            !isSending && !loadingMedia
                        IconButton(
                            onClick = onSendComment,
                            enabled = canSend,
                            modifier = Modifier
                                .size(36.dp)
                                .semantics(mergeDescendants = true) {
                                    text = AnnotatedString("Send")
                                    contentDescription = "Send"
                                }
                        ) {
                            if (isSending) {
                                NexoInlineProgressIndicator(description = "Sending comment", size = 18.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    tint = if (canSend) FbCommentBlue else mutedText.copy(alpha = 0.45f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = sheetBg,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            ) {
                NexoCommentSortOrder.entries.forEach { order ->
                    val selected = order == sortOrder
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    onSortOrderChange(order)
                                    showSortSheet = false
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = order.subtitleDescription(),
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedText
                            )
                        }
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = FbCommentBlue)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FacebookCommentRow(
    item: NexoCommentUiItem,
    parentAuthorName: String?,
    dark: Boolean,
    mutedText: Color,
    isEditing: Boolean,
    editingDraft: String,
    onEditingDraftChange: ((String) -> Unit)?,
    onCancelEdit: (() -> Unit)?,
    onSaveEdit: () -> Unit,
    savingEdit: Boolean,
    reactionBusy: Boolean,
    downvoteBusy: Boolean,
    reactionMenuOpen: Boolean,
    onOpenReactionMenu: () -> Unit,
    onDismissReactionMenu: () -> Unit,
    onSelectReaction: (String) -> Unit,
    onQuickLike: () -> Unit,
    onToggleDownvote: (() -> Unit)?,
    onReply: () -> Unit,
    onFollowAuthor: (() -> Unit)?,
    onOpenMemberProfile: ((String) -> Unit)?,
    onStartEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onReport: (() -> Unit)?
) {
    val isReply = item.parentCommentId != null
    val hasActionsMenu = onStartEdit != null || onDelete != null || onReport != null
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isReply) 52.dp else 14.dp,
                end = 14.dp,
                top = 6.dp,
                bottom = 6.dp
            )
            .combinedClickable(
                onClick = {},
                onLongClick = { if (hasActionsMenu) menuExpanded = true }
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .clickable(enabled = onOpenMemberProfile != null && item.authorId.isNotBlank()) {
                    onOpenMemberProfile?.invoke(item.authorId)
                }
        ) {
            NexoMessengerMemberAvatar(
                userId = item.authorId,
                displayName = item.authorName,
                rawPhotoPath = item.profilePhotoUrl,
                size = if (isReply) 28.dp else 36.dp
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Author name + Verified badge + age + Author badge + Follow link + More menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.authorName.ifBlank { "NEXO member" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(
                            enabled = onOpenMemberProfile != null && item.authorId.isNotBlank()
                        ) {
                            onOpenMemberProfile?.invoke(item.authorId)
                        }
                    )
                    if (item.isVerified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified",
                            tint = FbCommentBlue,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = " · ${formatFacebookCommentAge(item.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedText,
                        maxLines = 1
                    )
                    if (item.isPostAuthor) {
                        Spacer(Modifier.width(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = FbCommentBlue,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Author",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = FbCommentBlue
                            )
                        }
                    } else if (onFollowAuthor != null) {
                        Text(
                            text = " · ",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText
                        )
                        Text(
                            text = "Follow",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = FbCommentBlue,
                            modifier = Modifier.clickable { onFollowAuthor() }
                        )
                    }
                }

                if (hasActionsMenu) {
                    Box {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Comment options",
                            tint = mutedText,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { menuExpanded = true }
                                .padding(2.dp)
                        )
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            onStartEdit?.let { startEdit ->
                                DropdownMenuItem(
                                    text = { Text("Edit comment") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        startEdit()
                                    }
                                )
                            }
                            onDelete?.let { deleteComment ->
                                DropdownMenuItem(
                                    text = { Text("Delete comment") },
                                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        deleteComment()
                                    }
                                )
                            }
                            onReport?.let { reportComment ->
                                DropdownMenuItem(
                                    text = { Text("Report comment") },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        reportComment()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (isEditing) {
                NexoOutlinedTextField(
                    value = editingDraft,
                    onValueChange = { onEditingDraftChange?.invoke(it.take(2000)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    enabled = !savingEdit
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    NexoTextButton(
                        onClick = { onCancelEdit?.invoke() },
                        enabled = !savingEdit
                    ) { Text("Cancel") }
                    NexoTextButton(
                        onClick = onSaveEdit,
                        enabled = !savingEdit && editingDraft.isNotBlank() &&
                            editingDraft.trim() != item.body
                    ) {
                        if (savingEdit) {
                            NexoInlineProgressIndicator(description = "Saving edit", size = 15.dp)
                        } else {
                            Text("Save")
                        }
                    }
                }
            } else {
                val accent = if (dark) NexoColors.BrandBlueDark else FbCommentBlue
                if (isPureEmojiStickerComment(item.body) && item.attachments.isEmpty()) {
                    Text(
                        text = item.body.trim(),
                        fontSize = 48.sp,
                        lineHeight = 54.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    val annotated = remember(item.body, parentAuthorName, accent) {
                        buildFacebookCommentBodyAnnotatedString(item.body, parentAuthorName, accent)
                    }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                item.attachments.forEach { attachment ->
                    val mediaUrl = attachment.signedUrl
                    if (attachment.mediaType == "image" && !mediaUrl.isNullOrBlank()) {
                        Box(modifier = Modifier.padding(top = 4.dp)) {
                            SubcomposeAsyncImage(
                                model = mediaUrl,
                                contentDescription = "Comment attachment: ${attachment.fileName}",
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .heightIn(max = 220.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                    } else if (attachment.mediaType == "video" && !mediaUrl.isNullOrBlank()) {
                        NexoInlineVideoPreview(
                            source = mediaUrl,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit,
                            description = "Comment video: ${attachment.fileName}"
                        )
                    }
                }
            }

            // Action footer (Reply + reaction summary on left, 👍 and 👎 on right!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reply",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onReply() }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                )

                if (item.reactionCount > 0L) {
                    Spacer(Modifier.width(12.dp))
                    val commentBadges = remember(item.topReactions, item.viewerReaction, item.reactionCount) {
                        when {
                            item.topReactions.isNotEmpty() -> item.topReactions.take(2)
                            item.viewerReaction != null -> listOf(item.viewerReaction)
                            else -> listOf("like")
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !reactionBusy) { onOpenReactionMenu() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        StackedReactionBadges(reactionIds = commentBadges, sizeDp = 16)
                        Text(
                            text = item.reactionCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = mutedText
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Box {
                    val selectedReaction = NexoCommentReactions.find(item.viewerReaction)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .combinedClickable(
                                enabled = !reactionBusy,
                                onClick = onQuickLike,
                                onLongClick = onOpenReactionMenu
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            selectedReaction != null && selectedReaction.id != "like" -> {
                                Text(text = selectedReaction.emoji, fontSize = 15.sp)
                            }
                            selectedReaction?.id == "like" -> {
                                Icon(
                                    imageVector = Icons.Filled.ThumbUp,
                                    contentDescription = "Liked comment",
                                    tint = FbCommentBlue,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.ThumbUp,
                                    contentDescription = "Like comment",
                                    tint = mutedText,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    NexoReactionPicker(
                        visible = reactionMenuOpen,
                        selectedReaction = item.viewerReaction,
                        onDismiss = onDismissReactionMenu,
                        onSelect = onSelectReaction
                    )
                }

                if (onToggleDownvote != null) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !downvoteBusy) { onToggleDownvote() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.viewerDownvoted) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                            contentDescription = "Dislike comment",
                            tint = if (item.viewerDownvoted) Color(0xFFE41E3F) else mutedText,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StackedReactionBadges(
    reactionIds: List<String>,
    sizeDp: Int = 18
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        reactionIds.distinct().take(3).forEachIndexed { idx, id ->
            val circleColor = reactionBadgeBgColor(id)
            Box(
                modifier = Modifier
                    .offset(x = (-4 * idx).dp)
                    .size(sizeDp.dp)
                    .clip(CircleShape)
                    .background(circleColor)
                    .border(1.2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = reactionEmojiFor(id),
                    fontSize = (sizeDp * 0.56f).sp,
                    color = Color.White
                )
            }
        }
    }
}
