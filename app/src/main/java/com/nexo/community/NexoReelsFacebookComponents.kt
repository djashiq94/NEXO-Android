package com.nexo.community

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

fun formatCompactSocialCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0).removeSuffix(".0M")
            .let { if (it.endsWith("M")) it else "${it}M" }
        safe >= 1_000L -> {
            val formatted = String.format(Locale.US, "%.1f", safe / 1_000.0)
            if (formatted.endsWith(".0")) "${formatted.dropLast(2)}K" else "${formatted}K"
        }
        else -> safe.toString()
    }
}

object NexoReelsLibraryStore {
    private fun prefsName(accountSlotId: String): String {
        val safe = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "nexo_reels_library_$safe"
    }

    private fun readSet(context: Context, slot: String, key: String): Set<String> =
        context.getSharedPreferences(prefsName(slot), Context.MODE_PRIVATE)
            .getStringSet(key, emptySet())
            ?.toSet()
            .orEmpty()

    private fun writeSet(context: Context, slot: String, key: String, values: Set<String>) {
        context.getSharedPreferences(prefsName(slot), Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, values.toSet())
            .apply()
    }

    fun getSavedIds(context: Context, slot: String): Set<String> = readSet(context, slot, "saved")
    fun toggleSavedId(context: Context, slot: String, postId: String): Set<String> {
        val current = getSavedIds(context, slot)
        val next = if (postId in current) current - postId else current + postId
        writeSet(context, slot, "saved", next)
        return next
    }

    fun getSharedIds(context: Context, slot: String): Set<String> = readSet(context, slot, "shared")
    fun recordSharedId(context: Context, slot: String, postId: String): Set<String> {
        val next = getSharedIds(context, slot) + postId
        writeSet(context, slot, "shared", next)
        return next
    }

    fun getWatchedIds(context: Context, slot: String): Set<String> = readSet(context, slot, "watched")
    fun recordWatchedId(context: Context, slot: String, postId: String): Set<String> {
        val next = (getWatchedIds(context, slot) + postId).take(100).toSet()
        writeSet(context, slot, "watched", next)
        return next
    }

    fun isDataSaverOn(context: Context, slot: String): Boolean =
        context.getSharedPreferences(prefsName(slot), Context.MODE_PRIVATE)
            .getBoolean("cellular_data_saver", false)

    fun setDataSaverOn(context: Context, slot: String, enabled: Boolean) {
        context.getSharedPreferences(prefsName(slot), Context.MODE_PRIVATE)
            .edit()
            .putBoolean("cellular_data_saver", enabled)
            .apply()
    }
}

/**
 * Facebook-style dark transparent top overlay for Reels:
 * Bold "Reels" title + subtle scope pills + Search + Create Reel + Circular "..." (Your Library).
 */
@Composable
fun NexoReelsTopBar(
    feedScope: String,
    searchVisible: Boolean,
    searchQuery: String,
    onSelectScope: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCreateReel: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Reels",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(4.dp))
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("all" to "For You", "friends" to "Friends", "following" to "Following").forEach { (value, label) ->
                    val selected = feedScope == value
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { if (feedScope != value) onSelectScope(value) }
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onCreateReel, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Create Reel", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Search, contentDescription = "Search Reels", tint = Color.White, modifier = Modifier.size(23.dp))
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .clickable(onClick = onOpenLibrary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "Your library",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (searchVisible) {
            NexoOutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Filter loaded reels by caption or creator…", color = Color.White.copy(alpha = 0.7f)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Facebook-style right-side vertical action rail on Reels (Like, Comment, Share, Save, Mute, More).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoReelActionRail(
    viewerReaction: String?,
    reactionCount: Long,
    commentCount: Long,
    isSaved: Boolean,
    isMuted: Boolean,
    canManage: Boolean,
    onQuickReact: (String) -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenPost: () -> Unit,
    onReport: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reactionPickerVisible by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    val selectedReaction = NexoCommentReactions.find(viewerReaction)

    Column(
        modifier = modifier.padding(end = 10.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Like / Reactions
        Box(contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = { onQuickReact(viewerReaction ?: "like") },
                        onLongClick = { reactionPickerVisible = true }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                if (selectedReaction != null && selectedReaction.id != "like") {
                    Text(selectedReaction.emoji, fontSize = 26.sp)
                } else {
                    Icon(
                        imageVector = if (selectedReaction != null) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "Like reel",
                        tint = if (selectedReaction != null) Color(0xFF1877F2) else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = formatCompactSocialCount(reactionCount),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            NexoReactionPicker(
                visible = reactionPickerVisible,
                selectedReaction = viewerReaction,
                onDismiss = { reactionPickerVisible = false },
                onSelect = { reaction ->
                    reactionPickerVisible = false
                    onQuickReact(reaction)
                }
            )
        }

        // Comments
        ReelRailIconButton(
            icon = Icons.Default.ChatBubbleOutline,
            label = formatCompactSocialCount(commentCount),
            contentDescription = "Comments",
            onClick = onOpenComments
        )

        // Share
        ReelRailIconButton(
            icon = Icons.Default.Share,
            label = "Share",
            contentDescription = "Share reel",
            onClick = onShare
        )

        // Save / Bookmark
        ReelRailIconButton(
            icon = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
            label = if (isSaved) "Saved" else "Save",
            contentDescription = if (isSaved) "Remove saved reel" else "Save reel",
            tint = if (isSaved) Color(0xFFFACC15) else Color.White,
            onClick = onToggleSave
        )

        // Mute / Unmute
        ReelRailIconButton(
            icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            label = if (isMuted) "Muted" else "Sound",
            contentDescription = if (isMuted) "Unmute" else "Mute",
            onClick = onToggleMute
        )

        // Overflow (...)
        Box {
            IconButton(
                onClick = { moreMenuExpanded = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "More reel options",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            DropdownMenu(
                expanded = moreMenuExpanded,
                onDismissRequest = { moreMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Open post") },
                    onClick = { moreMenuExpanded = false; onOpenPost() }
                )
                if (canManage) {
                    DropdownMenuItem(
                        text = { Text("Edit Reel") },
                        onClick = { moreMenuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Reel", color = MaterialTheme.colorScheme.error) },
                        onClick = { moreMenuExpanded = false; onDelete() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Report") },
                    onClick = { moreMenuExpanded = false; onReport() }
                )
            }
        }
    }
}

@Composable
private fun ReelRailIconButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Facebook-style bottom-left creator overlay on Reels (Avatar + Name + Globe + Follow pill + Audio ticker + Caption).
 */
@Composable
fun NexoReelBottomCreatorOverlay(
    item: NexoShortVideoItem,
    isOwnReel: Boolean,
    isFollowingCreator: Boolean,
    isFollowBusy: Boolean,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayName = item.authorName.ifBlank { "NEXO member" }
    Column(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .padding(start = 14.dp, end = 8.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoMessengerMemberAvatar(
                userId = item.authorId,
                displayName = displayName,
                rawPhotoPath = item.profilePhotoUrl,
                size = 38.dp,
                isGroup = false,
                presenceStatus = null,
                modifier = Modifier.clickable(onClick = onOpenProfile)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    NexoShortVideoAuthorAction(
                        authorName = item.authorName,
                        onOpenProfile = onOpenProfile
                    )
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Original audio · $displayName",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!isOwnReel) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isFollowingCreator) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isFollowBusy, onClick = onToggleFollow)
                ) {
                    Text(
                        text = if (isFollowingCreator) "Following" else "Follow",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (!item.sharedAuthorName.isNullOrBlank()) {
            Text(
                text = "Shared from ${item.sharedAuthorName}",
                color = Color.White.copy(alpha = 0.82f),
                style = MaterialTheme.typography.labelSmall
            )
        }
        val caption = item.content.ifBlank { item.sharedContent.orEmpty() }
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Facebook-style dark "Your library" Reels hub (Screenshot 5):
 * Recently saved reels portrait cards + Liked, Shared, Watched, Your profile, Cellular data use.
 */
@Composable
fun NexoReelsLibraryOverlay(
    allVideos: List<NexoShortVideoItem>,
    savedIds: Set<String>,
    sharedIds: Set<String>,
    watchedIds: Set<String>,
    dataSaverEnabled: Boolean,
    currentUserId: String?,
    onSelectVideo: (NexoShortVideoItem) -> Unit,
    onOpenOwnProfile: () -> Unit,
    onToggleDataSaver: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) { onDismiss() }

    val savedReels = remember(allVideos, savedIds) { allVideos.filter { it.postId in savedIds } }
    val likedReels = remember(allVideos) { allVideos.filter { !it.viewerReaction.isNullOrBlank() } }
    val sharedReels = remember(allVideos, sharedIds) { allVideos.filter { it.postId in sharedIds } }
    val watchedReels = remember(allVideos, watchedIds) { allVideos.filter { it.postId in watchedIds } }
    var activeCollectionTitle by remember { mutableStateOf<String?>(null) }
    var activeCollectionItems by remember { mutableStateOf<List<NexoShortVideoItem>>(emptyList()) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF18191A)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (activeCollectionTitle != null) activeCollectionTitle = null
                    else onDismiss()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Text(
                    text = activeCollectionTitle ?: "Your library",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(end = 48.dp)
                )
            }

            if (activeCollectionTitle != null) {
                if (activeCollectionItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No reels here yet.",
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activeCollectionItems.forEach { reel ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF242526),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelectVideo(reel)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    NexoMessengerMemberAvatar(
                                        userId = reel.authorId,
                                        displayName = reel.authorName.ifBlank { "Creator" },
                                        rawPhotoPath = reel.profilePhotoUrl,
                                        size = 44.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = reel.authorName.ifBlank { "NEXO Creator" },
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = reel.content.ifBlank { "Short video" },
                                            color = Color.White.copy(alpha = 0.75f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                }
                            }
                        }
                    }
                }
            } else {
                // Recently saved reels header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recently saved reels",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "See all",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                activeCollectionTitle = "Saved reels"
                                activeCollectionItems = savedReels
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                if (savedReels.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF242526),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Tap the Bookmark icon on any Reel to save it to your library.",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(savedReels, key = { it.videoAttachmentId }) { reel ->
                            val creatorName = reel.authorName.ifBlank { "Creator" }
                            Box(
                                modifier = Modifier
                                    .width(124.dp)
                                    .height(198.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF1F2937), Color(0xFF111827))
                                        )
                                    )
                                    .clickable {
                                        onSelectVideo(reel)
                                        onDismiss()
                                    }
                            ) {
                                if (!reel.videoSignedUrl.isNullOrBlank()) {
                                    NexoVideoPoster(
                                        source = reel.videoSignedUrl,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        description = "$creatorName saved reel"
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NexoMessengerMemberAvatar(
                                        userId = reel.authorId,
                                        displayName = creatorName,
                                        rawPhotoPath = reel.profilePhotoUrl,
                                        size = 24.dp
                                    )
                                    Text(
                                        text = creatorName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Dark circular icon menu rows (exact Screenshot 5!)
                ReelsLibraryMenuRow(
                    icon = Icons.Filled.ThumbUp,
                    label = "Liked reels",
                    trailing = likedReels.size.takeIf { it > 0 }?.toString(),
                    onClick = {
                        activeCollectionTitle = "Liked reels"
                        activeCollectionItems = likedReels
                    }
                )
                ReelsLibraryMenuRow(
                    icon = Icons.Default.Share,
                    label = "Shared reels",
                    trailing = sharedReels.size.takeIf { it > 0 }?.toString(),
                    onClick = {
                        activeCollectionTitle = "Shared reels"
                        activeCollectionItems = sharedReels
                    }
                )
                ReelsLibraryMenuRow(
                    icon = Icons.Default.PlayArrow,
                    label = "Watched reels",
                    trailing = watchedReels.size.takeIf { it > 0 }?.toString(),
                    onClick = {
                        activeCollectionTitle = "Watched reels"
                        activeCollectionItems = watchedReels
                    }
                )
                if (!currentUserId.isNullOrBlank()) {
                    ReelsLibraryMenuRow(
                        icon = Icons.Default.Person,
                        label = "Your profile",
                        onClick = {
                            onDismiss()
                            onOpenOwnProfile()
                        }
                    )
                }
                ReelsLibraryMenuRow(
                    icon = Icons.Default.Smartphone,
                    label = "Cellular data use",
                    trailing = if (dataSaverEnabled) "Data Saver On" else "Standard",
                    onClick = { onToggleDataSaver(!dataSaverEnabled) }
                )
            }
        }
    }
}

@Composable
private fun ReelsLibraryMenuRow(
    icon: ImageVector,
    label: String,
    trailing: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF3A3B3C)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = Color.White.copy(alpha = 0.65f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
