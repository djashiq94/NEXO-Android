package com.nexo.community

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

private val FbSubBlue = Color(0xFF0866FF)
private val FbSubBlueSoft = Color(0xFFE7F3FF)
private val FbSubBlueSoftDark = Color(0xFF263951)

@Composable
fun NexoFacebookProfileReelsTab(
    selectedFilter: NexoProfileReelsFilter,
    onSelectFilter: (NexoProfileReelsFilter) -> Unit,
    onCreateReel: () -> Unit,
    onOpenPost: (String) -> Unit,
    refreshNonce: Int = 0,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    var reels by remember(selectedFilter, refreshNonce) { mutableStateOf<List<NexoShortVideoItem>>(emptyList()) }
    var pendingPosts by remember { mutableStateOf<List<NexoPendingProfilePostReview>>(emptyList()) }
    var pendingTags by remember { mutableStateOf<List<NexoPendingTagReview>>(emptyList()) }
    var loading by remember(selectedFilter, refreshNonce) { mutableStateOf(true) }
    var errorMessage by remember(selectedFilter, refreshNonce) { mutableStateOf<String?>(null) }
    var activeReviewIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activePlayerReel by remember { mutableStateOf<NexoShortVideoItem?>(null) }

    suspend fun loadReelsOrReviews() {
        loading = true
        errorMessage = null
        try {
            if (selectedFilter == NexoProfileReelsFilter.NEEDS_REVIEW) {
                val postRes = ProfileReviewRepository.loadPendingProfilePosts()
                val tagRes = ProfileReviewRepository.loadMyPendingTags()
                if (postRes.isSuccess && tagRes.isSuccess) {
                    pendingPosts = postRes.getOrDefault(emptyList())
                    pendingTags = tagRes.getOrDefault(emptyList())
                } else {
                    errorMessage = postRes.exceptionOrNull()?.message
                        ?: tagRes.exceptionOrNull()?.message
                        ?: "Review queue could not be loaded."
                }
            } else {
                val res = ProfileRepository.loadMyReelsFiltered(filter = selectedFilter.key, limit = 30, offset = 0)
                if (res.isSuccess) {
                    reels = res.getOrDefault(emptyList())
                } else {
                    errorMessage = res.exceptionOrNull()?.message ?: "Reels could not be loaded."
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            errorMessage = err.message ?: "Could not load Reels."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedFilter, refreshNonce) {
        loadReelsOrReviews()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Horizontal sub-filter chips: Saved, Liked, Shared, Needs review
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                NexoProfileReelsFilter.SAVED,
                NexoProfileReelsFilter.LIKED,
                NexoProfileReelsFilter.SHARED,
                NexoProfileReelsFilter.NEEDS_REVIEW
            ).forEach { chip ->
                val isSelected = selectedFilter == chip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = when {
                        isSelected && dark -> FbSubBlueSoftDark
                        isSelected -> FbSubBlueSoft
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.clickable(
                        onClickLabel = "Filter reels by ${chip.label}",
                        role = Role.Tab,
                        onClick = {
                            onSelectFilter(if (isSelected) NexoProfileReelsFilter.ALL else chip)
                        }
                    )
                ) {
                    Text(
                        text = chip.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) {
                            if (dark) NexoColors.BrandBlueDark else FbSubBlue
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        when {
            loading -> NexoLoadingState(message = "Loading Reels…", modifier = Modifier.fillMaxWidth().padding(24.dp))
            errorMessage != null -> NexoErrorState(
                message = errorMessage.orEmpty(),
                onRetry = { scope.launch { loadReelsOrReviews() } },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            selectedFilter == NexoProfileReelsFilter.NEEDS_REVIEW -> {
                if (pendingPosts.isEmpty() && pendingTags.isEmpty()) {
                    NexoEmptyState(
                        title = "Nothing pending review",
                        message = "Posts or tags awaiting your profile approval will appear here.",
                        icon = Icons.Default.VerifiedUser,
                        expandToFill = false,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pendingPosts.forEach { request ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${request.authorName.ifBlank { "Member" }} posted on your profile",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(request.content, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NexoPrimaryButton(
                                            text = "Approve",
                                            enabled = request.postId !in activeReviewIds,
                                            onClick = {
                                                scope.launch {
                                                    activeReviewIds = activeReviewIds + request.postId
                                                    val ok = ProfileReviewRepository.reviewProfilePost(request.postId, "approve")
                                                        .getOrDefault(false)
                                                    if (ok) pendingPosts = pendingPosts.filterNot { it.postId == request.postId }
                                                    activeReviewIds = activeReviewIds - request.postId
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        NexoOutlinedActionButton(
                                            text = "Reject",
                                            enabled = request.postId !in activeReviewIds,
                                            onClick = {
                                                scope.launch {
                                                    activeReviewIds = activeReviewIds + request.postId
                                                    val ok = ProfileReviewRepository.reviewProfilePost(request.postId, "reject")
                                                        .getOrDefault(false)
                                                    if (ok) pendingPosts = pendingPosts.filterNot { it.postId == request.postId }
                                                    activeReviewIds = activeReviewIds - request.postId
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                        pendingTags.forEach { tag ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${tag.taggerName.ifBlank { "Member" }} tagged you",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(tag.postContent, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NexoPrimaryButton(
                                            text = "Approve",
                                            enabled = tag.tagId !in activeReviewIds,
                                            onClick = {
                                                scope.launch {
                                                    activeReviewIds = activeReviewIds + tag.tagId
                                                    val ok = ProfileReviewRepository.reviewTag(tag.tagId, "approve")
                                                        .getOrDefault(false)
                                                    if (ok) pendingTags = pendingTags.filterNot { it.tagId == tag.tagId }
                                                    activeReviewIds = activeReviewIds - tag.tagId
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        NexoOutlinedActionButton(
                                            text = "Reject",
                                            enabled = tag.tagId !in activeReviewIds,
                                            onClick = {
                                                scope.launch {
                                                    activeReviewIds = activeReviewIds + tag.tagId
                                                    val ok = ProfileReviewRepository.reviewTag(tag.tagId, "reject")
                                                        .getOrDefault(false)
                                                    if (ok) pendingTags = pendingTags.filterNot { it.tagId == tag.tagId }
                                                    activeReviewIds = activeReviewIds - tag.tagId
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val showCreateTile = selectedFilter == NexoProfileReelsFilter.ALL
                val totalSlots = (if (showCreateTile) 1 else 0) + reels.size
                if (totalSlots == 0) {
                    NexoEmptyState(
                        title = "No ${selectedFilter.label.lowercase()} reels yet",
                        message = "Reels matching ${selectedFilter.label} will appear here.",
                        icon = Icons.Default.PlayArrow,
                        expandToFill = false,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                } else {
                    val cells = buildList<NexoShortVideoItem?> {
                        if (showCreateTile) add(null)
                        reels.forEach { add(it) }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        cells.chunked(3).forEach { rowCells ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowCells.forEach { reel ->
                                    if (reel == null) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(9f / 15f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFF1877F2), Color(0xFF7652D6))
                                                    )
                                                )
                                                .clickable(
                                                    onClickLabel = "Create reel",
                                                    role = Role.Button,
                                                    onClick = onCreateReel
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = null,
                                                        tint = FbSubBlue,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Create reel",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(9f / 15f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF141518))
                                                .clickable(
                                                    onClickLabel = "Play reel",
                                                    role = Role.Button,
                                                    onClick = { activePlayerReel = reel }
                                                )
                                        ) {
                                            val videoUrl = reel.videoSignedUrl.orEmpty()
                                            if (videoUrl.isNotBlank()) {
                                                NexoVideoPoster(
                                                    source = videoUrl,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    description = reel.content.ifBlank { "Reel video" }
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(54.dp)
                                                    .align(Alignment.BottomCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                                        )
                                                    )
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = formatCompactProfileCount(reel.reactionCount + reel.commentCount),
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(3 - rowCells.size) {
                                    Spacer(Modifier.weight(1f).aspectRatio(9f / 15f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activePlayerReel?.let { reel ->
        Dialog(
            onDismissRequest = { activePlayerReel = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val url = reel.videoSignedUrl.orEmpty()
                if (url.isNotBlank()) {
                    NexoVideoPlayer(
                        url = url,
                        modifier = Modifier.fillMaxSize(),
                        shouldPlay = true,
                        repeat = true,
                        muted = false,
                        showControls = true
                    )
                }
                IconButton(
                    onClick = { activePlayerReel = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close reel", tint = Color.White)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = reel.authorName.ifBlank { "NEXO member" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    if (reel.content.isNotBlank()) {
                        Text(
                            text = reel.content,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    NexoTextButton(
                        onClick = {
                            val postId = reel.postId
                            activePlayerReel = null
                            onOpenPost(postId)
                        }
                    ) {
                        Text("Open original post", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun NexoFacebookProfilePhotosTab(
    userId: String,
    profile: NexoProfile?,
    selectedFilter: NexoProfilePhotosFilter,
    onSelectFilter: (NexoProfilePhotosFilter) -> Unit,
    onEditProfilePhoto: () -> Unit,
    onEditCoverPhoto: () -> Unit,
    isOwnProfile: Boolean = true,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    var taggedPhotos by remember(userId, selectedFilter) { mutableStateOf<List<NexoPostAttachment>>(emptyList()) }
    var loadingTagged by remember(userId, selectedFilter) { mutableStateOf(false) }
    var taggedError by remember(userId, selectedFilter) { mutableStateOf<String?>(null) }
    var viewerMedia by remember { mutableStateOf<NexoPostAttachment?>(null) }
    val resolvedAvatar = rememberResolvedProfilePhotoUrl(userId, profile?.profilePhotoUrl)
    val resolvedCover = rememberResolvedProfilePhotoUrl(userId, profile?.coverPhotoUrl)

    suspend fun loadTagged() {
        loadingTagged = true
        taggedError = null
        try {
            val res = ProfileRepository.loadTaggedPhotos(userId, limit = 60, offset = 0)
            if (res.isSuccess) {
                taggedPhotos = res.getOrDefault(emptyList())
            } else {
                taggedError = res.exceptionOrNull()?.message ?: "Tagged photos could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            taggedError = err.message ?: "Tagged photos could not be loaded."
        } finally {
            loadingTagged = false
        }
    }

    LaunchedEffect(userId, selectedFilter) {
        if (selectedFilter == NexoProfilePhotosFilter.TAGGED) {
            loadTagged()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Horizontal sub-filter chips: Tagged photos, Profile pictures, Cover photos, Albums
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                NexoProfilePhotosFilter.TAGGED,
                NexoProfilePhotosFilter.PROFILE_PICTURES,
                NexoProfilePhotosFilter.COVER_PHOTOS,
                NexoProfilePhotosFilter.ALBUMS
            ).forEach { chip ->
                val isSelected = selectedFilter == chip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = when {
                        isSelected && dark -> FbSubBlueSoftDark
                        isSelected -> FbSubBlueSoft
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.clickable(
                        onClickLabel = "Show ${chip.label}",
                        role = Role.Tab,
                        onClick = {
                            onSelectFilter(if (isSelected) NexoProfilePhotosFilter.ALL else chip)
                        }
                    )
                ) {
                    Text(
                        text = chip.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) {
                            if (dark) NexoColors.BrandBlueDark else FbSubBlue
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        when (selectedFilter) {
            NexoProfilePhotosFilter.ALBUMS -> {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    NexoProfileAlbumsScreen(
                        memberUserId = userId,
                        isOwnProfile = isOwnProfile
                    )
                }
            }

            NexoProfilePhotosFilter.TAGGED -> {
                when {
                    loadingTagged -> NexoLoadingState(message = "Loading tagged photos…", modifier = Modifier.padding(24.dp))
                    taggedError != null -> NexoErrorState(
                        message = taggedError.orEmpty(),
                        onRetry = { scope.launch { loadTagged() } },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    taggedPhotos.isEmpty() -> NexoEmptyState(
                        title = "No tagged photos yet",
                        message = "Photos friends tag you in and approved tags appear here.",
                        icon = Icons.Default.AddPhotoAlternate,
                        expandToFill = false,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            taggedPhotos.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    rowItems.forEach { photo ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable(
                                                    onClickLabel = "Open photo",
                                                    role = Role.Button,
                                                    onClick = { viewerMedia = photo }
                                                )
                                        ) {
                                            AsyncImage(
                                                model = photo.signedUrl,
                                                contentDescription = photo.fileName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            NexoProfilePhotosFilter.PROFILE_PICTURES -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Profile pictures",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isOwnProfile) {
                            NexoTextButton(onClick = onEditProfilePhoto) {
                                Text("Update photo")
                            }
                        }
                    }
                    if (!resolvedAvatar.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedAvatar,
                            contentDescription = "Current profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(164.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewerMedia = NexoPostAttachment(
                                        attachmentId = "profile-$userId",
                                        postId = "profile-$userId",
                                        mediaType = "image",
                                        mimeType = "image/jpeg",
                                        storageBucket = "nexo-profile-media",
                                        storagePath = profile?.profilePhotoUrl.orEmpty(),
                                        fileName = "Profile picture",
                                        fileSizeBytes = 0L,
                                        sortOrder = 0,
                                        createdAt = "",
                                        signedUrl = resolvedAvatar
                                    )
                                }
                        )
                    } else {
                        NexoEmptyState(
                            title = if (isOwnProfile) "No profile picture uploaded" else "No profile picture",
                            message = if (isOwnProfile) {
                                "Upload a clear profile picture so friends recognize you."
                            } else {
                                "This member hasn't uploaded a profile picture yet."
                            },
                            icon = Icons.Default.AddPhotoAlternate,
                            expandToFill = false
                        )
                    }
                }
            }

            NexoProfilePhotosFilter.COVER_PHOTOS -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cover photos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isOwnProfile) {
                            NexoTextButton(onClick = onEditCoverPhoto) {
                                Text("Update cover")
                            }
                        }
                    }
                    if (!resolvedCover.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedCover,
                            contentDescription = "Current cover photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewerMedia = NexoPostAttachment(
                                        attachmentId = "cover-$userId",
                                        postId = "cover-$userId",
                                        mediaType = "image",
                                        mimeType = "image/jpeg",
                                        storageBucket = "nexo-profile-media",
                                        storagePath = profile?.coverPhotoUrl.orEmpty(),
                                        fileName = "Cover photo",
                                        fileSizeBytes = 0L,
                                        sortOrder = 0,
                                        createdAt = "",
                                        signedUrl = resolvedCover
                                    )
                                }
                        )
                    } else {
                        NexoEmptyState(
                            title = if (isOwnProfile) "No cover photo uploaded" else "No cover photo",
                            message = if (isOwnProfile) {
                                "Add a wide landscape cover photo at the top of your profile."
                            } else {
                                "This member hasn't added a cover photo yet."
                            },
                            icon = Icons.Default.AddPhotoAlternate,
                            expandToFill = false
                        )
                    }
                }
            }

            NexoProfilePhotosFilter.ALL -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isOwnProfile) "Your photos" else "Photos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    NexoProfileMediaGallery(
                        memberUserId = userId,
                        isOwnProfile = isOwnProfile,
                        mediaTypeFilter = "image"
                    )
                }
            }
        }
    }

    viewerMedia?.let { media ->
        NexoMediaViewer(media = media, onDismiss = { viewerMedia = null })
    }
}

@Composable
fun NexoFacebookProfileMemoriesTab(
    userId: String,
    preferences: NexoProfilePreferences,
    onOpenMemoriesHub: () -> Unit,
    onOpenMemoriesSettings: () -> Unit,
    onOpenPost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var memories by remember(userId) { mutableStateOf<List<NexoMemoryItem>>(emptyList()) }
    var storyArchive by remember(userId) { mutableStateOf<List<NexoStoryArchiveItem>>(emptyList()) }
    var loading by remember(userId) { mutableStateOf(true) }
    var errorMessage by remember(userId) { mutableStateOf<String?>(null) }
    var dismissedStoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shareTarget by remember { mutableStateOf<NexoMemoryItem?>(null) }
    var shareError by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }

    suspend fun loadAllMemories() {
        loading = true
        errorMessage = null
        try {
            val memRes = MemoriesRepository.loadMemories(date = LocalDate.now(), includeThrowbacks = true, limit = 20)
            val storyRes = ProfileRepository.loadMyStoriesArchive(limit = 20, offset = 0)
            memories = memRes.getOrDefault(emptyList())
            storyArchive = storyRes.getOrDefault(emptyList())
            if (memRes.isFailure && storyRes.isFailure) {
                errorMessage = memRes.exceptionOrNull()?.message ?: "Memories could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            errorMessage = err.message ?: "Memories could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId) { loadAllMemories() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Privacy & Settings header matching Screenshot 7: "Only you can see your memories." + [Settings]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Only you can see your memories.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.clickable(
                    onClickLabel = "Memories settings",
                    role = Role.Button,
                    onClick = onOpenMemoriesSettings
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        when {
            loading -> NexoLoadingState(message = "Loading memories…", modifier = Modifier.fillMaxWidth().padding(20.dp))
            errorMessage != null -> NexoErrorState(
                message = errorMessage.orEmpty(),
                onRetry = { scope.launch { loadAllMemories() } }
            )
            memories.isEmpty() && storyArchive.none { it.storyId !in dismissedStoryIds } -> {
                NexoEmptyState(
                    title = "No memories for today yet",
                    message = if (preferences.cameraRollSuggestionsEnabled) {
                        "Posts and stories you share on NEXO appear here on anniversaries."
                    } else {
                        "Your past posts and archived stories appear here when available."
                    },
                    icon = Icons.Default.History,
                    expandToFill = false,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                )
                NexoOutlinedActionButton(
                    text = "Open Memories Hub",
                    onClick = onOpenMemoriesHub,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            else -> {
                val visibleStories = storyArchive.filterNot { it.storyId in dismissedStoryIds }.take(6)
                visibleStories.forEach { story ->
                    NexoSurfaceCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Your story memory",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = story.createdAt.take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { dismissedStoryIds = dismissedStoryIds + story.storyId },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss story memory", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (!story.signedUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = story.signedUrl,
                                    contentDescription = story.caption.ifBlank { "Archived story" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            if (story.caption.isNotBlank()) {
                                Text(story.caption, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                memories.forEach { memory ->
                    NexoSurfaceCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatNexoMemoryHeadline(memory.yearsAgo, memory.memoryKind),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = FbSubBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val hidden = MemoriesRepository.hideMemory(memory.postId).isSuccess
                                            if (hidden) memories = memories.filterNot { it.postId == memory.postId }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Hide memory", modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = memory.content.ifBlank { "(Photo or video post)" },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NexoOutlinedActionButton(
                                    text = "View post",
                                    onClick = { onOpenPost(memory.postId) },
                                    modifier = Modifier.weight(1f)
                                )
                                NexoPrimaryButton(
                                    text = "Share",
                                    onClick = {
                                        shareError = null
                                        shareTarget = memory
                                    },
                                    containerColor = FbSubBlue,
                                    contentColor = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                NexoTextButton(onClick = onOpenMemoriesHub, modifier = Modifier.fillMaxWidth()) {
                    Text("See all in Memories")
                }
            }
        }
    }

    shareTarget?.let { memory ->
        var caption by rememberSaveable(memory.postId) { mutableStateOf("") }
        var shareOnlyMe by rememberSaveable(memory.postId) {
            mutableStateOf(memory.visibility.equals("only_me", ignoreCase = true))
        }
        NexoAlertDialog(
            onDismissRequest = { if (!sharing) shareTarget = null },
            title = { Text("Share memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexoOutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Say something about this memory…") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = !shareOnlyMe, onCheckedChange = { shareOnlyMe = !it })
                        Text("Share with Friends")
                    }
                    shareError?.let { NexoInlineError(it) }
                }
            },
            confirmButton = {
                NexoPrimaryButton(
                    text = "Post memory",
                    loading = sharing,
                    onClick = {
                        scope.launch {
                            sharing = true
                            shareError = null
                            val vis = if (shareOnlyMe) NexoMemoryShareVisibility.ONLY_ME else NexoMemoryShareVisibility.FRIENDS
                            MemoriesRepository.shareMemoryToFeed(memory.postId, caption, vis)
                                .onSuccess { newId ->
                                    shareTarget = null
                                    onOpenPost(newId)
                                }
                                .onFailure { err ->
                                    shareError = err.message ?: "Memory could not be shared."
                                }
                            sharing = false
                        }
                    }
                )
            },
            dismissButton = {
                NexoTextButton(enabled = !sharing, onClick = { shareTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun NexoMemoriesSettingsSubScreen(
    cameraRollSuggestionsEnabled: Boolean,
    saving: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onToggleCameraRollSuggestions: (Boolean) -> Unit,
    onOpenMemoriesHub: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            NexoHeadingText(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        NexoDivider()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Camera roll sharing suggestions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Show helpful throwbacks and memory prompts from photos you shared on NEXO.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = cameraRollSuggestionsEnabled,
                        enabled = !saving,
                        onCheckedChange = onToggleCameraRollSuggestions
                    )
                }
            }

            NexoSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = "Memories settings",
                        role = Role.Button,
                        onClick = onOpenMemoriesHub
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Memories settings",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Manage On This Day alerts, hidden memories, and throwbacks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }

            errorMessage?.let { NexoInlineError(it) }
        }
    }
}

@Composable
fun NexoFacebookProfileEventsTab(
    onOpenCreateEvent: () -> Unit,
    onOpenEventsHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var upcoming by remember { mutableStateOf<List<NexoEventItem>>(emptyList()) }
    var past by remember { mutableStateOf<List<NexoEventItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadTabEvents() {
        loading = true
        errorMessage = null
        try {
            val upRes = EventsRepository.loadEvents(NexoEventsFilter.UPCOMING, limit = 5, offset = 0)
            val pastRes = EventsRepository.loadEvents(NexoEventsFilter.PAST, limit = 3, offset = 0)
            upcoming = upRes.getOrDefault(emptyList())
            past = pastRes.getOrDefault(emptyList())
            if (upRes.isFailure && pastRes.isFailure) {
                errorMessage = upRes.exceptionOrNull()?.message ?: "Events could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            errorMessage = err.message ?: "Events could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadTabEvents() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero CTA matching Screenshot 7: "Have something coming up?" + bright blue Create an event button
        NexoSurfaceCard(
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Event,
                    contentDescription = null,
                    tint = FbSubBlue,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Have something coming up?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Create an event and invite your friends or community.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                NexoPrimaryButton(
                    text = "Create an event",
                    onClick = onOpenCreateEvent,
                    containerColor = FbSubBlue,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (loading) {
            NexoLoadingState(message = "Loading events…", modifier = Modifier.fillMaxWidth().padding(16.dp))
        } else if (errorMessage != null) {
            NexoErrorState(message = errorMessage.orEmpty(), onRetry = { scope.launch { loadTabEvents() } })
        } else {
            if (upcoming.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Upcoming events",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "See all",
                        color = FbSubBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenEventsHub() }
                    )
                }
                upcoming.forEach { event ->
                    CompactProfileEventCard(event = event, onOpenHub = onOpenEventsHub)
                }
            }

            if (past.isNotEmpty()) {
                Text(
                    text = "Past events",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                past.forEach { event ->
                    CompactProfileEventCard(event = event, onOpenHub = onOpenEventsHub)
                }
            }
        }
    }
}

@Composable
private fun CompactProfileEventCard(
    event: NexoEventItem,
    onOpenHub: () -> Unit
) {
    val (monthText, dayText) = remember(event.startsAt) { extractNexoEventMonthDay(event.startsAt) }
    val formattedDate = remember(event.startsAt) { formatNexoEventDateTime(event.startsAt) }
    NexoSurfaceCard(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenHub)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.width(50.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(monthText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(dayText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(formattedDate, style = MaterialTheme.typography.labelSmall, color = FbSubBlue, fontWeight = FontWeight.SemiBold)
                Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val loc = if (event.isOnline) "Online event" else event.locationText.ifBlank { "Community event" }
                Text(loc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
fun NexoFacebookProfileSettingsScreen(
    userId: String,
    profile: NexoProfile?,
    displayName: String,
    preferences: NexoProfilePreferences,
    onBack: () -> Unit,
    onToggleVerifiedBadge: (Boolean) -> Unit,
    onToggleProMode: (Boolean) -> Unit,
    onOpenEditHighlights: () -> Unit,
    onOpenProfileStatus: () -> Unit,
    onOpenActionButtonDialog: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenViewAs: () -> Unit,
    onOpenActivityLog: () -> Unit,
    onOpenReviewPostsAndTags: () -> Unit,
    onOpenPrivacyCenter: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenFanEngagement: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val dark = isSystemInDarkTheme()
    val profileLink = remember(profile?.username, userId) {
        buildNexoProfileShareUrl(profile?.username, userId)
    }
    var copiedNotice by remember { mutableStateOf(false) }
    var confirmProToggleTarget by remember { mutableStateOf<Boolean?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header bar matching Screenshot 9: <- Profile Settings + circular avatar badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            NexoHeadingText(
                text = "Profile Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            NexoMessengerMemberAvatar(
                userId = userId,
                displayName = displayName,
                rawPhotoPath = profile?.profilePhotoUrl,
                size = 34.dp,
                isGroup = false,
                presenceStatus = null,
                ringBackgroundColor = MaterialTheme.colorScheme.surface
            )
            Spacer(Modifier.width(8.dp))
        }
        NexoDivider()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = FbSubBlue)
                        Text(
                            text = "Show your profile is verified",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.verifiedBadgeVisible,
                            onCheckedChange = onToggleVerifiedBadge
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ProfileSettingsRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Edit highlights",
                        onClick = onOpenEditHighlights
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.VerifiedUser,
                        title = "Profile status",
                        onClick = onOpenProfileStatus
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.TouchApp,
                        title = "Add action button",
                        subtitle = preferences.actionButtonLabel.takeIf { it.isNotBlank() },
                        onClick = onOpenActionButtonDialog
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Archive,
                        title = "Archive",
                        onClick = onOpenArchive
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Visibility,
                        title = "View as",
                        onClick = onOpenViewAs
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.History,
                        title = "Activity log",
                        onClick = onOpenActivityLog
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Label,
                        title = "Review posts and tags",
                        onClick = onOpenReviewPostsAndTags
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Lock,
                        title = "Privacy Center",
                        onClick = onOpenPrivacyCenter
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Search,
                        title = "Discover",
                        onClick = onOpenDiscover
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Badge,
                        title = if (preferences.proModeEnabled) "Turn off pro mode" else "Turn on pro mode",
                        onClick = { confirmProToggleTarget = !preferences.proModeEnabled }
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Share,
                        title = "Share profile",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Connect with $displayName on NEXO: $profileLink")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share profile"))
                        }
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.PersonAdd,
                        title = "Invite people to connect",
                        onClick = {
                            val inviteIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join me on NEXO: $profileLink")
                            }
                            context.startActivity(Intent.createChooser(inviteIntent, "Invite friends"))
                        }
                    )
                    ProfileSettingsRow(
                        icon = Icons.Default.Star,
                        title = "Fan engagement",
                        onClick = onOpenFanEngagement
                    )
                }
            }

            // Bottom "Your profile link" block matching Screenshot 9
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Your profile link",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your personalized link on NEXO.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = profileLink,
                        style = MaterialTheme.typography.bodyMedium,
                        color = FbSubBlue,
                        fontWeight = FontWeight.Medium
                    )
                    val copyBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
                    val copyFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)
                    Surface(
                        color = copyBg,
                        contentColor = copyFg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clickable(
                                onClickLabel = "Copy link",
                                role = Role.Button,
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(profileLink))
                                    copiedNotice = true
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (copiedNotice) "Link copied" else "Copy link",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    confirmProToggleTarget?.let { nextState ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { confirmProToggleTarget = null },
            title = if (nextState) "Turn on professional mode?" else "Turn off professional mode?",
            message = if (nextState) {
                "You'll get the creator Dashboard button and fan engagement insights right on your profile."
            } else {
                "Your profile buttons will switch back to standard Add to story and Edit profile controls."
            },
            confirmLabel = if (nextState) "Turn on" else "Turn off",
            dismissLabel = "Cancel",
            onConfirm = {
                confirmProToggleTarget = null
                onToggleProMode(nextState)
            }
        )
    }
}

@Composable
private fun ProfileSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = title,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 52.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    }
}

@Composable
fun NexoProfileNoteDialog(
    initialNote: NexoProfileNote?,
    onDismiss: () -> Unit,
    onSaved: (NexoProfileNote?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var noteText by remember { mutableStateOf(initialNote?.noteText.orEmpty()) }
    var visibility by remember { mutableStateOf(initialNote?.visibility ?: "friends") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    NexoAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Share a thought") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Visible on your profile for 24 hours (up to 60 characters).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexoOutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 60) noteText = it },
                    label = { Text("Your note (${noteText.length}/60)") },
                    placeholder = { Text("What's on your mind right now?") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("friends" to "Friends", "followers" to "Followers", "public" to "Public", "only_me" to "Only me").forEach { (key, label) ->
                        FilterChip(
                            selected = visibility == key,
                            onClick = { visibility = key },
                            label = { Text(label) }
                        )
                    }
                }
                error?.let { NexoInlineError(it) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (initialNote != null) {
                    NexoTextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                ProfileRepository.clearProfileNote()
                                    .onSuccess { onSaved(null) }
                                    .onFailure { err -> error = err.message ?: "Could not clear note." }
                                busy = false
                            }
                        }
                    ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
                }
                NexoPrimaryButton(
                    text = "Share",
                    loading = busy,
                    enabled = noteText.trim().isNotEmpty(),
                    containerColor = FbSubBlue,
                    contentColor = Color.White,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            ProfileRepository.upsertProfileNote(noteText, visibility)
                                .onSuccess { saved -> onSaved(saved) }
                                .onFailure { err -> error = err.message ?: "Note could not be saved." }
                            busy = false
                        }
                    }
                )
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NexoProfileLinkDialog(
    editingLink: NexoProfileLink?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var platform by remember { mutableStateOf(editingLink?.platform ?: "Website") }
    var label by remember { mutableStateOf(editingLink?.label.orEmpty()) }
    var url by remember { mutableStateOf(editingLink?.url.orEmpty()) }
    var visibility by remember { mutableStateOf(editingLink?.visibility ?: "friends") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    NexoAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (editingLink == null) "Add social or web link" else "Edit link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Website", "LinkedIn", "Instagram", "GitHub", "YouTube", "X").forEach { preset ->
                        FilterChip(
                            selected = platform.equals(preset, ignoreCase = true),
                            onClick = {
                                platform = preset
                                if (label.isBlank()) label = preset
                            },
                            label = { Text(preset) }
                        )
                    }
                }
                NexoOutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Display label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NexoOutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("public" to "Public", "friends" to "Friends", "only_me" to "Only me").forEach { (key, title) ->
                        FilterChip(selected = visibility == key, onClick = { visibility = key }, label = { Text(title) })
                    }
                }
                error?.let { NexoInlineError(it) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (editingLink != null) {
                    NexoTextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                ProfileRepository.deleteProfileLink(editingLink.id)
                                    .onSuccess { onSaved() }
                                    .onFailure { err -> error = err.message ?: "Could not delete link." }
                                busy = false
                            }
                        }
                    ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                NexoPrimaryButton(
                    text = "Save",
                    loading = busy,
                    containerColor = FbSubBlue,
                    contentColor = Color.White,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            ProfileRepository.upsertProfileLink(
                                id = editingLink?.id,
                                platform = platform,
                                label = label.ifBlank { platform },
                                url = url,
                                visibility = visibility
                            )
                                .onSuccess { onSaved() }
                                .onFailure { err -> error = err.message ?: "Link could not be saved." }
                            busy = false
                        }
                    }
                )
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NexoProfileExperienceDialog(
    entryType: String,
    editingItem: NexoProfileExperienceItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isEducation = entryType.equals("education", ignoreCase = true)
    var organization by remember { mutableStateOf(editingItem?.organization.orEmpty()) }
    var roleOrDegree by remember { mutableStateOf(editingItem?.roleOrDegree.orEmpty()) }
    var subtitle by remember { mutableStateOf(editingItem?.subtitle.orEmpty()) }
    var isCurrent by remember { mutableStateOf(editingItem?.isCurrent ?: false) }
    var visibility by remember { mutableStateOf(editingItem?.visibility ?: "friends") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    NexoAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (isEducation) "Education details" else "Work experience") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoOutlinedTextField(
                    value = organization,
                    onValueChange = { organization = it },
                    label = { Text(if (isEducation) "School / University" else "Company / Organization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NexoOutlinedTextField(
                    value = roleOrDegree,
                    onValueChange = { roleOrDegree = it },
                    label = { Text(if (isEducation) "Degree / Field of study" else "Role / Job title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NexoOutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Time period or location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isCurrent, onCheckedChange = { isCurrent = it })
                    Text(if (isEducation) "Currently studying here" else "Currently working here")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("public" to "Public", "friends" to "Friends", "only_me" to "Only me").forEach { (key, title) ->
                        FilterChip(selected = visibility == key, onClick = { visibility = key }, label = { Text(title) })
                    }
                }
                error?.let { NexoInlineError(it) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (editingItem != null) {
                    NexoTextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                ProfileRepository.deleteProfileExperience(editingItem.id)
                                    .onSuccess { onSaved() }
                                    .onFailure { err -> error = err.message ?: "Could not delete entry." }
                                busy = false
                            }
                        }
                    ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                NexoPrimaryButton(
                    text = "Save",
                    loading = busy,
                    containerColor = FbSubBlue,
                    contentColor = Color.White,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            ProfileRepository.upsertProfileExperience(
                                id = editingItem?.id,
                                entryType = if (isEducation) "education" else "work",
                                organization = organization,
                                roleOrDegree = roleOrDegree,
                                subtitle = subtitle,
                                isCurrent = isCurrent,
                                visibility = visibility
                            )
                                .onSuccess { onSaved() }
                                .onFailure { err -> error = err.message ?: "Entry could not be saved." }
                            busy = false
                        }
                    }
                )
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NexoProfileActionButtonDialog(
    preferences: NexoProfilePreferences,
    onDismiss: () -> Unit,
    onSaved: (NexoProfilePreferences) -> Unit
) {
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf(preferences.actionButtonLabel) }
    var url by remember { mutableStateOf(preferences.actionButtonUrl.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    NexoAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Profile action button") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Visitors can tap this button on your profile (when professional mode is off).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Contact us", "Book now", "Learn more", "Watch", "Shop now").forEach { preset ->
                        FilterChip(selected = label == preset, onClick = { label = preset }, label = { Text(preset) })
                    }
                }
                NexoOutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 40) label = it },
                    label = { Text("Button label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                NexoOutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Destination URL (https://...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { NexoInlineError(it) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (preferences.actionButtonLabel.isNotBlank()) {
                    NexoTextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                ProfileRepository.updateProfilePreferences(
                                    proModeEnabled = preferences.proModeEnabled,
                                    verifiedBadgeVisible = preferences.verifiedBadgeVisible,
                                    actionButtonLabel = "",
                                    actionButtonUrl = null,
                                    cameraRollSuggestionsEnabled = preferences.cameraRollSuggestionsEnabled
                                )
                                    .onSuccess { onSaved(it) }
                                    .onFailure { err -> error = err.message ?: "Could not remove button." }
                                busy = false
                            }
                        }
                    ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
                }
                NexoPrimaryButton(
                    text = "Save",
                    loading = busy,
                    containerColor = FbSubBlue,
                    contentColor = Color.White,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            ProfileRepository.updateProfilePreferences(
                                proModeEnabled = preferences.proModeEnabled,
                                verifiedBadgeVisible = preferences.verifiedBadgeVisible,
                                actionButtonLabel = label,
                                actionButtonUrl = url,
                                cameraRollSuggestionsEnabled = preferences.cameraRollSuggestionsEnabled
                            )
                                .onSuccess { onSaved(it) }
                                .onFailure { err -> error = err.message ?: "Action button could not be saved." }
                            busy = false
                        }
                    }
                )
            }
        },
        dismissButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NexoProfileDashboardDialog(
    counts: NexoProfileCounts,
    preferences: NexoProfilePreferences,
    onDismiss: () -> Unit,
    onToggleProMode: (Boolean) -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Professional Dashboard") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Overview of your reach and profile connections on NEXO.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexoSurfaceCard(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        DashboardMetricColumn("Followers", formatCompactProfileCount(counts.followersCount))
                        DashboardMetricColumn("Following", formatCompactProfileCount(counts.followingCount))
                        DashboardMetricColumn("Friends", formatCompactProfileCount(counts.friendsCount))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Professional mode enabled", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = preferences.proModeEnabled, onCheckedChange = onToggleProMode)
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun DashboardMetricColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = FbSubBlue)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun NexoProfileManagePostsDialog(
    userId: String,
    onDismiss: () -> Unit,
    onPostsChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var posts by remember(userId) { mutableStateOf<List<NexoPost>>(emptyList()) }
    var pinnedPostId by remember(userId) { mutableStateOf<String?>(null) }
    var loading by remember(userId) { mutableStateOf(true) }
    var workingId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val res = PostsRepository.loadMemberPosts(userId, limit = 30, offset = 0)
            pinnedPostId = ProfilePinRepository.loadPinnedPostId(userId).getOrNull()
            if (res.success) posts = res.posts else error = res.error ?: "Posts could not be loaded."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            error = err.message ?: "Could not load posts."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(userId) { refresh() }

    NexoAlertDialog(
        onDismissRequest = { if (workingId == null) onDismiss() },
        title = { Text("Manage posts") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    loading -> NexoLoadingState(message = "Loading your posts…", modifier = Modifier.height(100.dp))
                    error != null -> NexoErrorState(message = error.orEmpty(), onRetry = { scope.launch { refresh() } })
                    posts.isEmpty() -> Text("No active posts on your timeline yet.")
                    else -> {
                        posts.forEach { post ->
                            val busy = workingId == post.postId
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = post.content.ifBlank { "(Media post)" },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${post.visibility} · ${post.createdAt.take(10)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NexoTextButton(
                                            enabled = !busy,
                                            onClick = {
                                                scope.launch {
                                                    workingId = post.postId
                                                    val shouldPin = pinnedPostId != post.postId
                                                    val ok = if (shouldPin) {
                                                        ProfilePinRepository.pinPost(post.postId).getOrDefault(false)
                                                    } else {
                                                        ProfilePinRepository.unpinPost().getOrDefault(false)
                                                    }
                                                    if (ok) {
                                                        pinnedPostId = if (shouldPin) post.postId else null
                                                        onPostsChanged()
                                                    }
                                                    workingId = null
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (pinnedPostId == post.postId) "Unpin" else "Pin")
                                        }
                                        NexoTextButton(
                                            enabled = !busy,
                                            onClick = {
                                                scope.launch {
                                                    workingId = post.postId
                                                    val ok = ProfileRepository.setPostArchived(post.postId, true).getOrDefault(false)
                                                    if (ok) {
                                                        posts = posts.filterNot { it.postId == post.postId }
                                                        onPostsChanged()
                                                    }
                                                    workingId = null
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Archive")
                                        }
                                        NexoTextButton(
                                            enabled = !busy,
                                            onClick = {
                                                scope.launch {
                                                    workingId = post.postId
                                                    val ok = PostsRepository.deletePost(post.postId).getOrDefault(false)
                                                    if (ok) {
                                                        posts = posts.filterNot { it.postId == post.postId }
                                                        onPostsChanged()
                                                    }
                                                    workingId = null
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfileArchiveDialog(
    onDismiss: () -> Unit,
    onPostRestored: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0 = posts, 1 = stories
    var archivedPosts by remember { mutableStateOf<List<NexoProfileArchivedPost>>(emptyList()) }
    var archivedStories by remember { mutableStateOf<List<NexoStoryArchiveItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var restoringId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            val postRes = ProfileRepository.loadArchivedPosts(limit = 30)
            val storyRes = ProfileRepository.loadMyStoriesArchive(limit = 30)
            archivedPosts = postRes.getOrDefault(emptyList())
            archivedStories = storyRes.getOrDefault(emptyList())
            if (postRes.isFailure && storyRes.isFailure) {
                error = postRes.exceptionOrNull()?.message ?: "Archive could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            error = err.message ?: "Could not load archive."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    NexoAlertDialog(
        onDismissRequest = { if (restoringId == null) onDismiss() },
        title = { Text("Profile Archive") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Post archive") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Story archive") })
                }
                when {
                    loading -> NexoLoadingState(message = "Loading archive…", modifier = Modifier.height(100.dp))
                    error != null -> NexoErrorState(message = error.orEmpty(), onRetry = { scope.launch { refresh() } })
                    tab == 0 -> {
                        if (archivedPosts.isEmpty()) {
                            Text("No archived posts. Posts you archive from Manage posts appear here.")
                        } else {
                            archivedPosts.forEach { item ->
                                NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(item.content.ifBlank { "(Media post)" }, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        Text("Archived · ${item.updatedAt.take(10)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        NexoTextButton(
                                            enabled = restoringId != item.postId,
                                            onClick = {
                                                scope.launch {
                                                    restoringId = item.postId
                                                    val ok = ProfileRepository.setPostArchived(item.postId, false).getOrDefault(false)
                                                    if (ok) {
                                                        archivedPosts = archivedPosts.filterNot { it.postId == item.postId }
                                                        onPostRestored()
                                                    }
                                                    restoringId = null
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore to profile")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (archivedStories.isEmpty()) {
                            Text("No archived stories yet.")
                        } else {
                            archivedStories.forEach { story ->
                                NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (!story.signedUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = story.signedUrl,
                                                contentDescription = "Story thumbnail",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(story.caption.ifBlank { "Story (${story.storyType})" }, maxLines = 2)
                                            Text(story.createdAt.take(10), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NexoProfileViewAsDialog(
    friends: List<NexoFriendListMember>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var viewerUserId by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<NexoOtherMemberProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewerUserId) {
        loading = true
        error = null
        try {
            preview = ProfileRepository.loadMyProfilePreview(viewerUserId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            error = err.message ?: "Preview could not be loaded."
        } finally {
            loading = false
        }
    }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("View as") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(
                        selected = viewerUserId == null,
                        onClick = { viewerUserId = null },
                        label = { Text("Public") }
                    )
                    friends.take(5).forEach { friend ->
                        val name = fullDisplayName(friend.firstName, friend.lastName, friend.username)
                        FilterChip(
                            selected = viewerUserId == friend.userId,
                            onClick = { viewerUserId = friend.userId },
                            label = { Text(name, maxLines = 1) }
                        )
                    }
                }
                when {
                    loading -> NexoLoadingState(message = "Loading preview…", modifier = Modifier.height(100.dp))
                    error != null -> NexoInlineError(error.orEmpty())
                    preview != null -> {
                        val p = preview!!
                        val name = listOfNotNull(p.firstName?.takeIf { it.isNotBlank() }, p.lastName?.takeIf { it.isNotBlank() })
                            .joinToString(" ").ifBlank { p.username ?: "NEXO Member" }
                        NexoSurfaceCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (viewerUserId == null) "Public audience view" else "Friend audience view",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FbSubBlue,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                p.username?.let { Text("@$it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                if (p.canViewProfileDetails) {
                                    p.bio?.takeIf { it.isNotBlank() }?.let { Text(it) }
                                    p.city?.takeIf { it.isNotBlank() }?.let { Text("Lives in $it") }
                                    p.hometown?.takeIf { it.isNotBlank() }?.let { Text("From $it") }
                                } else {
                                    Text("Profile details are hidden from this viewer.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (p.canViewFriendList) {
                                        "${p.friendsCount ?: 0} friends · ${p.followersCount ?: 0} followers"
                                    } else {
                                        "Friend list is hidden from this viewer."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfileReviewQueueDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<NexoPendingProfilePostReview>>(emptyList()) }
    var tags by remember { mutableStateOf<List<NexoPendingTagReview>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) {
        loading = true
        posts = ProfileReviewRepository.loadPendingProfilePosts().getOrDefault(emptyList())
        tags = ProfileReviewRepository.loadMyPendingTags().getOrDefault(emptyList())
        loading = false
    }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review posts and tags") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    loading -> NexoLoadingState(message = "Loading review requests…", modifier = Modifier.height(100.dp))
                    posts.isEmpty() && tags.isEmpty() -> Text("All clear! No pending profile posts or tags to review.")
                    else -> {
                        posts.forEach { req ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${req.authorName.ifBlank { "Member" }} posted on your timeline", fontWeight = FontWeight.SemiBold)
                                    Text(req.content, maxLines = 3)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NexoTextButton(enabled = req.postId !in busyIds, onClick = {
                                            scope.launch {
                                                busyIds = busyIds + req.postId
                                                if (ProfileReviewRepository.reviewProfilePost(req.postId, "approve").getOrDefault(false)) {
                                                    posts = posts.filterNot { it.postId == req.postId }
                                                }
                                                busyIds = busyIds - req.postId
                                            }
                                        }) { Text("Approve") }
                                        NexoTextButton(enabled = req.postId !in busyIds, onClick = {
                                            scope.launch {
                                                busyIds = busyIds + req.postId
                                                if (ProfileReviewRepository.reviewProfilePost(req.postId, "reject").getOrDefault(false)) {
                                                    posts = posts.filterNot { it.postId == req.postId }
                                                }
                                                busyIds = busyIds - req.postId
                                            }
                                        }) { Text("Reject") }
                                    }
                                }
                            }
                        }
                        tags.forEach { tag ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${tag.taggerName.ifBlank { "Member" }} tagged you", fontWeight = FontWeight.SemiBold)
                                    Text(tag.postContent, maxLines = 3)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        NexoTextButton(enabled = tag.tagId !in busyIds, onClick = {
                                            scope.launch {
                                                busyIds = busyIds + tag.tagId
                                                if (ProfileReviewRepository.reviewTag(tag.tagId, "approve").getOrDefault(false)) {
                                                    tags = tags.filterNot { it.tagId == tag.tagId }
                                                }
                                                busyIds = busyIds - tag.tagId
                                            }
                                        }) { Text("Approve") }
                                        NexoTextButton(enabled = tag.tagId !in busyIds, onClick = {
                                            scope.launch {
                                                busyIds = busyIds + tag.tagId
                                                if (ProfileReviewRepository.reviewTag(tag.tagId, "reject").getOrDefault(false)) {
                                                    tags = tags.filterNot { it.tagId == tag.tagId }
                                                }
                                                busyIds = busyIds - tag.tagId
                                            }
                                        }) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfilePostFiltersDialog(
    selectedFilterMode: String,
    onSelectFilterMode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filters") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Choose which timeline posts to show on your profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(
                    "all" to "All posts",
                    "photos" to "Photos & media",
                    "videos" to "Videos & Reels",
                    "text" to "Text posts"
                ).forEach { (mode, label) ->
                    FilterChip(
                        selected = selectedFilterMode == mode,
                        onClick = {
                            onSelectFilterMode(mode)
                            onDismiss()
                        },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfileActivityLogDialog(
    userId: String,
    onDismiss: () -> Unit
) {
    var recentPosts by remember(userId) { mutableStateOf<List<NexoPost>>(emptyList()) }
    var archivedCount by remember(userId) { mutableIntStateOf(0) }
    var storiesCount by remember(userId) { mutableIntStateOf(0) }
    var loading by remember(userId) { mutableStateOf(true) }

    LaunchedEffect(userId) {
        loading = true
        recentPosts = PostsRepository.loadMemberPosts(userId, limit = 15, offset = 0).posts
        archivedCount = ProfileRepository.loadArchivedPosts(limit = 50).getOrDefault(emptyList()).size
        storiesCount = ProfileRepository.loadMyStoriesArchive(limit = 50).getOrDefault(emptyList()).size
        loading = false
    }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Activity log") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loading) {
                    NexoLoadingState(message = "Loading your activity…", modifier = Modifier.height(100.dp))
                } else {
                    Text(
                        text = "$archivedCount archived posts · $storiesCount stories saved",
                        style = MaterialTheme.typography.labelMedium,
                        color = FbSubBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (recentPosts.isEmpty()) {
                        Text("No recent timeline posts recorded.")
                    } else {
                        recentPosts.forEach { post ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = post.content.ifBlank { "(Media post)" },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${post.createdAt.take(10)} · ${post.visibility} · ${post.reactionCount} reactions · ${post.commentCount} comments",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NexoProfileSeeMoreDetailsDialog(
    profile: NexoProfile?,
    privateInfo: NexoPrivateInfo?,
    links: List<NexoProfileLink>,
    experienceItems: List<NexoProfileExperienceItem>,
    onEditProfile: () -> Unit,
    onDismiss: () -> Unit,
    isOwnProfile: Boolean = true
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About details") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                profile?.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                    Text("Bio", fontWeight = FontWeight.Bold)
                    Text(bio)
                }
                val city = profile?.city?.trim().orEmpty()
                val hometown = profile?.hometown?.trim().orEmpty()
                val bday = formatBirthdayMonthDay(privateInfo?.dateOfBirth)
                if (city.isNotBlank() || hometown.isNotBlank() || !bday.isNullOrBlank()) {
                    Text("Basic info", fontWeight = FontWeight.Bold)
                    if (city.isNotBlank()) Text("Lives in $city")
                    if (hometown.isNotBlank()) Text("From $hometown")
                    if (!bday.isNullOrBlank()) Text("Birthday: $bday")
                }
                if (experienceItems.isNotEmpty() || !privateInfo?.workplace.isNullOrBlank() || !privateInfo?.education.isNullOrBlank()) {
                    Text("Work & Education", fontWeight = FontWeight.Bold)
                    experienceItems.forEach { item ->
                        Text("${if (item.entryType == "education") "Education" else "Work"}: ${item.roleOrDegree?.let { "$it at " } ?: ""}${item.organization}")
                    }
                    if (experienceItems.none { it.entryType == "work" } && !privateInfo?.workplace.isNullOrBlank()) {
                        Text("Work: ${privateInfo?.workplace}")
                    }
                    if (experienceItems.none { it.entryType == "education" } && !privateInfo?.education.isNullOrBlank()) {
                        Text("Education: ${privateInfo?.education}")
                    }
                }
                if (links.isNotEmpty()) {
                    Text("Websites & Social links", fontWeight = FontWeight.Bold)
                    links.forEach { link ->
                        Text("${link.platform}: ${link.url}", color = FbSubBlue)
                    }
                }
            }
        },
        confirmButton = {
            if (isOwnProfile) {
                NexoTextButton(onClick = {
                    onDismiss()
                    onEditProfile()
                }) { Text("Edit details") }
            } else {
                NexoTextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (isOwnProfile) {
                NexoTextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
fun NexoProfileAccountSwitcherDialog(
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val accounts = remember { NexoSupabase.savedAccounts() }
    val activeSlot = remember { NexoSupabase.activeAccountSlotId() }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { account ->
                    val isActive = account.slotId == activeSlot
                    NexoSurfaceCard(
                        shape = RoundedCornerShape(12.dp),
                        border = if (isActive) BorderStroke(1.5.dp, FbSubBlue) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isActive) {
                                onDismiss()
                                onSwitchAccount(account.slotId)
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(account.displayName, fontWeight = FontWeight.SemiBold)
                                Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isActive) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active account", tint = FbSubBlue)
                            }
                        }
                    }
                }
                NexoOutlinedActionButton(
                    text = "Add another NEXO account",
                    onClick = {
                        onDismiss()
                        onAddAccount()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfileStatusDialog(
    privacy: NexoProfilePrivacy?,
    preferences: NexoProfilePreferences,
    onOpenPrivacyCenter: () -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profile status") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Account standing: Active & in good standing", fontWeight = FontWeight.SemiBold, color = Color(0xFF15803D))
                Text("Verified badge: ${if (preferences.verifiedBadgeVisible) "Visible" else "Hidden"}")
                Text("Profile lock: ${if (privacy?.profileLocked == true) "Locked (Friends only)" else "Standard (${privacy?.profileVisibility ?: "friends"})"}")
                Text("Professional mode: ${if (preferences.proModeEnabled) "On" else "Off"}")
            }
        },
        confirmButton = {
            NexoTextButton(onClick = {
                onDismiss()
                onOpenPrivacyCenter()
            }) { Text("Privacy Center") }
        },
        dismissButton = { NexoTextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NexoProfileFanEngagementDialog(
    counts: NexoProfileCounts,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fan engagement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Followers: ${formatCompactProfileCount(counts.followersCount)}", fontWeight = FontWeight.SemiBold)
                Text("Friends: ${formatCompactProfileCount(counts.friendsCount)}")
                Text("Following: ${formatCompactProfileCount(counts.followingCount)}")
                Text(
                    text = "Share interactive Reels, Highlights, and public posts to grow top fans on NEXO.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { NexoTextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NexoProfileHighlightsManagerDialog(
    memberUserId: String,
    initialItems: List<NexoFeaturedContent>,
    onDismiss: () -> Unit,
    onChanged: (List<NexoFeaturedContent>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var featuredItems by remember(initialItems) { mutableStateOf(initialItems) }
    var candidates by remember(memberUserId) { mutableStateOf<List<NexoFeaturedContent>>(emptyList()) }
    var loadingCandidates by remember(memberUserId) { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun reloadBoth() {
        loadingCandidates = true
        val latestRes = ProfileFeaturedRepository.loadFeatured(memberUserId)
        val candRes = ProfileFeaturedRepository.loadCandidates()
        if (latestRes.isSuccess) {
            featuredItems = latestRes.getOrDefault(emptyList())
            onChanged(featuredItems)
        }
        candidates = candRes.getOrDefault(emptyList())
        if (candRes.isFailure) error = candRes.exceptionOrNull()?.message
        loadingCandidates = false
    }

    LaunchedEffect(memberUserId) {
        reloadBoth()
    }

    NexoAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Edit Highlights (${featuredItems.size}/6)") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (featuredItems.isNotEmpty()) {
                    Text("Current highlights", fontWeight = FontWeight.Bold)
                    featuredItems.forEach { item ->
                        NexoSurfaceCard(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title.ifBlank { item.itemType }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.itemType.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                NexoTextButton(
                                    enabled = !busy,
                                    onClick = {
                                        val fid = item.featuredId ?: return@NexoTextButton
                                        scope.launch {
                                            busy = true
                                            error = null
                                            ProfileFeaturedRepository.remove(fid)
                                                .onSuccess { reloadBoth() }
                                                .onFailure { error = it.message ?: "Could not remove highlight." }
                                            busy = false
                                        }
                                    }
                                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
                Text("Add from your photos, albums & posts", fontWeight = FontWeight.Bold)
                when {
                    loadingCandidates -> NexoLoadingState(message = "Loading eligible items…", modifier = Modifier.height(80.dp))
                    candidates.isEmpty() -> Text("No eligible items available to add yet.")
                    else -> {
                        candidates.forEach { cand ->
                            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(cand.title.ifBlank { cand.itemType }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        cand.summary?.takeIf { it.isNotBlank() }?.let {
                                            Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    NexoTextButton(
                                        enabled = !busy && featuredItems.size < 6,
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                error = null
                                                ProfileFeaturedRepository.add(cand.itemType, cand.sourceId)
                                                    .onSuccess { reloadBoth() }
                                                    .onFailure { error = it.message ?: "Could not add highlight." }
                                                busy = false
                                            }
                                        }
                                    ) { Text("Add") }
                                }
                            }
                        }
                    }
                }
                error?.let { NexoInlineError(it) }
            }
        },
        confirmButton = { NexoTextButton(enabled = !busy, onClick = onDismiss) { Text("Done") } }
    )
}

