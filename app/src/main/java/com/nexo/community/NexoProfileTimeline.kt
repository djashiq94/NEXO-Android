package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Privacy-filtered profile timeline. Posts are loaded through the dedicated
 * database RPC so the timeline does not depend on what happened to fit in the
 * signed-in member's Home feed.
 */
@Composable
fun NexoProfileTimeline(
    memberUserId: String,
    isOwnProfile: Boolean,
    modifier: Modifier = Modifier,
    loadMemberPostsPage: suspend (String, Int, Int) -> NexoPostsResult = { userId, limit, offset ->
        PostsRepository.loadMemberPosts(userId, limit, offset)
    },
    loadPinnedPost: suspend (String) -> Result<String?> = { userId ->
        ProfilePinRepository.loadPinnedPostId(userId)
    },
    currentUserIdProvider: () -> String? = { PostsRepository.currentUserId() }
) {
    val scope = rememberCoroutineScope()
    val currentUserId = remember { currentUserIdProvider() }

    var posts by remember(memberUserId) { mutableStateOf(emptyList<NexoPost>()) }
    var pinnedPostId by remember(memberUserId) { mutableStateOf<String?>(null) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingMore by remember(memberUserId) { mutableStateOf(false) }
    var hasMore by remember(memberUserId) { mutableStateOf(true) }
    var errorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var retryRefresh by remember(memberUserId) { mutableStateOf(true) }

    suspend fun loadPosts(refresh: Boolean) {
        if (isLoading || isLoadingMore) return
        if (!refresh && !hasMore) return

        if (refresh) {
            isLoading = true
            errorMessage = null
        } else {
            isLoadingMore = true
            errorMessage = null
        }

        retryRefresh = refresh
        try {
            val offset = if (refresh) 0 else posts.size
            val result = loadMemberPostsPage(memberUserId, 20, offset)
            pinnedPostId = loadPinnedPost(memberUserId).getOrNull()

            if (result.success) {
                val page = result.posts.map { it.copy(isPinned = it.postId == pinnedPostId) }
                posts = if (refresh) page else (posts + page).distinctBy { it.postId }
                hasMore = page.size == 20
                errorMessage = null
            } else {
                errorMessage = result.error ?: "Posts could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "Posts could not be loaded. Please try again."
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(memberUserId) {
        loadPosts(refresh = true)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Posts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isOwnProfile) "Your recent updates" else "Recent updates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoOutlinedActionButton(
                text = "Refresh",
                onClick = { scope.launch { loadPosts(refresh = true) } },
                enabled = !isLoading && !isLoadingMore,
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
            )
        }

        if (isLoading && posts.isEmpty()) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text("Loading posts…")
                }
            }
        } else if (posts.isEmpty() && errorMessage == null) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        if (isOwnProfile) "Your timeline starts here" else "No posts to show",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (isOwnProfile) {
                            "Share an update from Home and it will appear on your profile."
                        } else {
                            "This member has no posts available to you yet."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        errorMessage?.let { message ->
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    NexoOutlinedActionButton(
                        text = "Try again",
                        onClick = { scope.launch { loadPosts(refresh = retryRefresh) } },
                        enabled = !isLoading && !isLoadingMore
                    )
                }
            }
        }

        posts.forEach { post ->
            LivePostCard(
                post = post,
                isOwnPost = post.authorId == currentUserId,
                isHighlighted = false,
                onReact = { reaction ->
                    scope.launch {
                        val result = PostsRepository.toggleReaction(post.postId, reaction)
                        val updated = result.getOrNull()
                        if (updated != null) {
                            posts = posts.map { item ->
                                if (item.postId == post.postId) {
                                    item.copy(
                                        reactionCount = updated.reactionCount,
                                        viewerReaction = if (updated.reacted) reaction else null
                                    )
                                } else item
                            }
                        } else {
                            errorMessage = result.exceptionOrNull()?.message
                                ?: "Your reaction could not be updated."
                        }
                    }
                },
                onComment = { body, parentCommentId, media ->
                    val result = if (media != null) {
                        PostsRepository.addCommentWithMedia(post.postId, body, parentCommentId, media)
                    } else if (parentCommentId == null) {
                        PostsRepository.addComment(post.postId, body)
                    } else {
                        PostsRepository.addCommentReply(post.postId, parentCommentId, body)
                    }
                    if (result.isSuccess) {
                        posts = posts.map { item ->
                            if (item.postId == post.postId) {
                                item.copy(commentCount = item.commentCount + 1)
                            } else item
                        }
                    }
                    result
                },
                onEditComment = { commentId, body ->
                    PostsRepository.updateComment(commentId, body)
                },
                onDeleteComment = { commentId ->
                    PostsRepository.deleteComment(commentId)
                },
                onEdit = { content, audience ->
                    val result = PostsRepository.updatePost(post.postId, content, audience)
                    if (result.isSuccess && result.getOrDefault(false)) {
                        loadPosts(refresh = true)
                    }
                    result
                },
                canPinPost = isOwnProfile,
                onDelete = {
                    scope.launch {
                        val result = PostsRepository.deletePost(post.postId)
                        if (result.getOrDefault(false)) {
                            posts = posts.filterNot { it.postId == post.postId }
                        } else {
                            errorMessage = result.exceptionOrNull()?.message
                                ?: "The post could not be deleted."
                        }
                    }
                },
                onPinToggle = { shouldPin ->
                    scope.launch {
                        val result = if (shouldPin) {
                            ProfilePinRepository.pinPost(post.postId)
                        } else {
                            ProfilePinRepository.unpinPost()
                        }
                        if (result.isSuccess && result.getOrDefault(false)) {
                            pinnedPostId = if (shouldPin) post.postId else null
                            posts = posts
                                .map { it.copy(isPinned = it.postId == pinnedPostId) }
                                .sortedByDescending { it.isPinned }
                            loadPosts(refresh = true)
                        } else {
                            errorMessage = result.exceptionOrNull()?.message
                                ?: "The profile pin could not be updated."
                        }
                    }
                }
            )
        }

        if (hasMore && posts.isNotEmpty()) {
            NexoPrimaryButton(
                text = if (isLoadingMore) "Loading…" else "Load more posts",
                onClick = { scope.launch { loadPosts(refresh = false) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && !isLoadingMore,
                loading = isLoadingMore
            )
        }
    }
}
