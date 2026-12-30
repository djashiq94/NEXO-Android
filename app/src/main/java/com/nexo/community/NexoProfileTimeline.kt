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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val currentUserId = remember { currentUserIdProvider() }

    var posts by remember(memberUserId) { mutableStateOf(emptyList<NexoPost>()) }
    var nextPageOffset by remember(memberUserId) { mutableStateOf(0) }
    var pinnedPostId by remember(memberUserId) { mutableStateOf<String?>(null) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingMore by remember(memberUserId) { mutableStateOf(false) }
    var hasMore by remember(memberUserId) { mutableStateOf(true) }
    var loadErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var actionErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }

    suspend fun loadPosts(refresh: Boolean) {
        if (isLoading || isLoadingMore) return
        if (!refresh && !hasMore) return

        if (refresh) {
            isLoading = true
            loadErrorMessage = null
            loadMoreError = null
        } else {
            isLoadingMore = true
            loadMoreError = null
        }

        try {
            val offset = if (refresh) 0 else nextPageOffset
            val result = loadMemberPostsPage(memberUserId, 20, offset)
            pinnedPostId = loadPinnedPost(memberUserId).getOrNull()

            if (result.success) {
                val serverPage = result.posts
                val page = serverPage.map { it.copy(isPinned = it.postId == pinnedPostId) }
                posts = appendUniqueNexoProfilePosts(
                    existing = if (refresh) emptyList() else posts,
                    incoming = page
                )
                nextPageOffset = advanceNexoProfileTimelineOffset(offset, serverPage.size)
                hasMore = serverPage.size == 20
                if (refresh) loadErrorMessage = null else loadMoreError = null
            } else {
                val message = result.error ?: "Posts could not be loaded."
                if (refresh) loadErrorMessage = message else loadMoreError = message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "Posts could not be loaded. Please try again."
            if (refresh) loadErrorMessage = message else loadMoreError = message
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
                NexoLoadingState(message = "Loading posts…")
            }
        } else if (posts.isEmpty() && loadErrorMessage == null) {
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

        loadErrorMessage?.let { message ->
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                NexoErrorState(
                    message = message,
                    onRetry = {
                        if (!isLoading && !isLoadingMore) {
                            scope.launch { loadPosts(refresh = true) }
                        }
                    },
                    modifier = Modifier.padding(NexoSpacing.sm)
                )
            }
        }
        actionErrorMessage?.let { message ->
            NexoInlineError(
                message,
                modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.xs)
            )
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
                            actionErrorMessage = result.exceptionOrNull()?.message
                                ?: "Your reaction could not be updated."
                        }
                    }
                },
                onComment = { body, parentCommentId, media ->
                    val result = if (media.isNotEmpty()) {
                        PostsRepository.addCommentWithMedia(context, post.postId, body, parentCommentId, media)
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
                onEdit = { content, audience, audienceUserIds ->
                    val result = if (audience == "custom") {
                        PostsRepository.updatePostCustom(post.postId, content, audienceUserIds)
                    } else {
                        PostsRepository.updatePost(post.postId, content, audience)
                    }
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
                            actionErrorMessage = result.exceptionOrNull()?.message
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
                            actionErrorMessage = result.exceptionOrNull()?.message
                                ?: "The profile pin could not be updated."
                        }
                    }
                }
            )
        }

        if (loadMoreError != null && posts.isNotEmpty()) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                NexoErrorState(
                    message = loadMoreError.orEmpty(),
                    onRetry = {
                        if (!isLoading && !isLoadingMore) {
                            scope.launch { loadPosts(refresh = false) }
                        }
                    },
                    modifier = Modifier.padding(NexoSpacing.sm)
                )
            }
        } else if (hasMore && posts.isNotEmpty()) {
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
