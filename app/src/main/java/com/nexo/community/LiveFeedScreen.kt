package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun LiveFeedScreen() {
    val scope = rememberCoroutineScope()
    val currentUserId = remember { PostsRepository.currentUserId() }
    var posts by remember { mutableStateOf(emptyList<NexoPost>()) }
    var draft by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("friends") }
    var visibilityMenu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            val result = PostsRepository.loadFeed()
            if (result.success) {
                posts = result.posts
                error = null
            } else {
                error = result.error ?: "Unable to load the feed."
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Your community, together.", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Share an update with your NEXO world.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(5000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("What's on your mind?") },
                        minLines = 3,
                        maxLines = 7,
                        shape = RoundedCornerShape(15.dp),
                        supportingText = { Text("${draft.length}/5000") }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            OutlinedButton(onClick = { visibilityMenu = true }) {
                                Text(when (visibility) {
                                    "public" -> "Public"
                                    "followers" -> "Followers"
                                    "only_me" -> "Only me"
                                    else -> "Friends"
                                })
                            }
                            DropdownMenu(expanded = visibilityMenu, onDismissRequest = { visibilityMenu = false }) {
                                listOf("public" to "Public", "friends" to "Friends", "followers" to "Followers", "only_me" to "Only me").forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.second) },
                                        onClick = { visibility = option.first; visibilityMenu = false }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            enabled = draft.isNotBlank() && !posting,
                            onClick = {
                                scope.launch {
                                    posting = true
                                    error = null
                                    val result = PostsRepository.createPost(draft, visibility)
                                    if (result.isSuccess) {
                                        draft = ""
                                        refresh()
                                    } else {
                                        error = result.exceptionOrNull()?.message ?: "Your post could not be published."
                                    }
                                    posting = false
                                }
                            }
                        ) {
                            if (posting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Post")
                        }
                    }
                    Text("Text posts are live. Photo and video attachments are the next feed step.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your feed", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { refresh() }) { Text("Refresh") }
            }
        }

        if (loading && posts.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (posts.isEmpty()) {
            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Your feed is ready", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Be the first to share an update, or connect with friends to see their posts.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(posts, key = { it.postId }) { post ->
                LivePostCard(
                    post = post,
                    isOwnPost = post.authorId == currentUserId,
                    onLike = {
                        scope.launch {
                            val result = PostsRepository.toggleLike(post.postId)
                            if (result.isSuccess) {
                                val updated = result.getOrNull()
                                posts = posts.map { item ->
                                    if (item.postId == post.postId) item.copy(
                                        viewerReaction = if (updated?.reacted == true) "like" else null,
                                        reactionCount = updated?.reactionCount ?: item.reactionCount
                                    ) else item
                                }
                            } else error = result.exceptionOrNull()?.message ?: "Reaction failed."
                        }
                    },
                    onComment = { body ->
                        val result = PostsRepository.addComment(post.postId, body)
                        if (result.isSuccess) {
                            posts = posts.map { if (it.postId == post.postId) it.copy(commentCount = it.commentCount + 1) else it }
                        }
                        result
                    },
                    onDelete = {
                        scope.launch {
                            val result = PostsRepository.deletePost(post.postId)
                            if (result.getOrDefault(false)) posts = posts.filterNot { it.postId == post.postId }
                            else if (result.isFailure) error = result.exceptionOrNull()?.message ?: "Post could not be deleted."
                        }
                    }
                )
            }
        }

        if (error != null) {
            item { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp)) }
        }
    }
}

@Composable
private fun LivePostCard(
    post: NexoPost,
    isOwnPost: Boolean,
    onLike: () -> Unit,
    onComment: suspend (String) -> Result<Unit>,
    onDelete: () -> Unit
) {
    var commentDialog by remember(post.postId) { mutableStateOf(false) }
    var commentDraft by remember(post.postId) { mutableStateOf("") }
    var comments by remember(post.postId) { mutableStateOf(emptyList<NexoPostComment>()) }
    var commentsLoading by remember(post.postId) { mutableStateOf(false) }
    var commentsError by remember(post.postId) { mutableStateOf<String?>(null) }
    var submittingComment by remember(post.postId) { mutableStateOf(false) }
    var deleteMenu by remember(post.postId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(commentDialog) {
        if (commentDialog) {
            commentsLoading = true
            commentsError = null
            val result = PostsRepository.loadComments(post.postId)
            if (result.isSuccess) comments = result.getOrDefault(emptyList())
            else commentsError = result.exceptionOrNull()?.message ?: "Comments could not be loaded."
            commentsLoading = false
        }
    }

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(post.authorName.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.ifBlank { "N" }, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName.ifBlank { "NEXO member" }, fontWeight = FontWeight.SemiBold)
                    Text("@${post.username.orEmpty()} · ${post.createdAt.replace("T", " ").take(16)} · ${post.visibility.replace("_", " ")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isOwnPost) {
                    Box {
                        IconButton(onClick = { deleteMenu = true }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Post options") }
                        DropdownMenu(expanded = deleteMenu, onDismissRequest = { deleteMenu = false }) {
                            DropdownMenuItem(text = { Text("Delete post") }, onClick = { deleteMenu = false; onDelete() })
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(post.content, fontSize = 14.sp, lineHeight = 21.sp)
            HorizontalDivider(Modifier.padding(top = 13.dp, bottom = 5.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLike) {
                    Icon(if (post.viewerReaction == "like") Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = "Like")
                    Spacer(Modifier.width(5.dp))
                    Text("Like ${post.reactionCount}")
                }
                TextButton(onClick = { commentDialog = true }) {
                    Icon(Icons.Default.Send, contentDescription = "Comment")
                    Spacer(Modifier.width(5.dp))
                    Text("Comment ${post.commentCount}")
                }
            }
        }
    }

    if (commentDialog) {
        AlertDialog(
            onDismissRequest = { if (!submittingComment) commentDialog = false },
            title = { Text("Comments (\${post.commentCount})") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        commentsLoading -> Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        commentsError != null -> Text(commentsError.orEmpty(), color = MaterialTheme.colorScheme.error)
                        comments.isEmpty() -> Text("No comments yet. Start the conversation.")
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(comments, key = { it.commentId }) { comment ->
                                Column(Modifier.fillMaxWidth()) {
                                    Text(
                                        comment.authorName.ifBlank { "NEXO member" } +
                                            (if (comment.isOwnComment) " · You" else ""),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(comment.body, fontSize = 14.sp)
                                    Text(
                                        comment.createdAt.replace("T", " ").take(16),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Write a comment…") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !submittingComment
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = commentDraft.isNotBlank() && !submittingComment,
                    onClick = {
                        val body = commentDraft
                        scope.launch {
                            submittingComment = true
                            commentsError = null
                            val result = onComment(body)
                            if (result.isSuccess) {
                                commentDraft = ""
                                val refreshed = PostsRepository.loadComments(post.postId)
                                if (refreshed.isSuccess) comments = refreshed.getOrDefault(emptyList())
                                else commentsError = refreshed.exceptionOrNull()?.message ?: "Comment was added, but the list could not refresh."
                            } else {
                                commentsError = result.exceptionOrNull()?.message ?: "Comment could not be added."
                            }
                            submittingComment = false
                        }
                    }
                ) {
                    if (submittingComment) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Comment")
                }
            },
            dismissButton = {
                TextButton(onClick = { commentDialog = false }, enabled = !submittingComment) { Text("Close") }
            }
        )
    }
}
