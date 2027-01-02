package com.nexo.community

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val NexoFacebookBlue = Color(0xFF1877F2)
private val NexoFacebookSoftPillBg = Color(0xFFE7F3FF)

data class NexoSavedPostDraft(
    val text: String = "",
    val feeling: String? = null,
    val location: String? = null,
    val backgroundStyle: String? = null,
    val visibility: String = "friends"
) {
    val isNotEmpty: Boolean
        get() = text.isNotBlank() || !feeling.isNullOrBlank() || !location.isNullOrBlank()
}

fun hasUnsavedPostComposerContent(
    text: String,
    mediaCount: Int,
    feeling: String?,
    location: String?
): Boolean = text.isNotBlank() || mediaCount > 0 || !feeling.isNullOrBlank() || !location.isNullOrBlank()

object NexoPostDraftStore {
    private fun prefsName(accountSlotId: String): String {
        val safe = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "nexo_post_draft_$safe"
    }

    fun load(context: Context, accountSlotId: String): NexoSavedPostDraft? {
        val prefs = context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
        val draft = NexoSavedPostDraft(
            text = prefs.getString("text", "").orEmpty(),
            feeling = prefs.getString("feeling", null)?.takeIf { it.isNotBlank() },
            location = prefs.getString("location", null)?.takeIf { it.isNotBlank() },
            backgroundStyle = prefs.getString("backgroundStyle", null)?.takeIf { it.isNotBlank() },
            visibility = prefs.getString("visibility", "friends") ?: "friends"
        )
        return draft.takeIf { it.isNotEmpty }
    }

    fun save(context: Context, accountSlotId: String, draft: NexoSavedPostDraft) {
        val prefs = context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
        prefs.edit()
            .putString("text", draft.text)
            .putString("feeling", draft.feeling)
            .putString("location", draft.location)
            .putString("backgroundStyle", draft.backgroundStyle)
            .putString("visibility", draft.visibility)
            .apply()
    }

    fun clear(context: Context, accountSlotId: String) {
        context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

val NEXO_SUPPORTED_POST_MEDIA_MIMES: Set<String> = setOf(
    "image/jpeg",
    "image/png",
    "image/webp",
    "video/mp4"
)

fun isSupportedNexoPostMediaMime(mimeType: String?): Boolean {
    return mimeType?.trim()?.lowercase() in NEXO_SUPPORTED_POST_MEDIA_MIMES
}

fun <T> mergeSelectedPostMedia(
    existing: List<T>,
    newlySelected: List<T>,
    maxItems: Int = 10
): Pair<List<T>, Int> {
    if (maxItems <= 0) return emptyList<T>() to newlySelected.size
    val merged = existing.toMutableList()
    var droppedCount = 0
    newlySelected.forEach { item ->
        if (item !in merged) {
            if (merged.size < maxItems) {
                merged += item
            } else {
                droppedCount += 1
            }
        }
    }
    return merged.toList() to droppedCount
}

fun computeNexoFeedPrecedingItemCount(
    networkAvailable: Boolean,
    hasStoriesError: Boolean
): Int {
    val offlineBannerCount = if (!networkAvailable) 1 else 0
    val composerBarCount = 1
    val storiesTrayCount = 1
    val storiesErrorCount = if (hasStoriesError) 1 else 0
    val scopePillsCount = 1
    return offlineBannerCount + composerBarCount + storiesTrayCount + storiesErrorCount + scopePillsCount
}

val NexoPostMusicVibes: List<String> = listOf(
    "🎵 Lo-Fi Chill Beats",
    "🎸 Acoustic Vibes",
    "🌙 Late Night Drive",
    "🔥 Trending Hits",
    "🎹 Peaceful Piano",
    "🎶 Bangla Classics",
    "⚡ Workout Energy"
)

/**
 * Compact Facebook-style News Feed composer bar:
 * Circular user avatar + rounded "What's on your mind?" pill + Photo gallery shortcut.
 */
@Composable
fun NexoFeedComposerLaunchBar(
    userId: String?,
    displayName: String,
    rawPhotoPath: String?,
    hasSavedDraft: Boolean,
    onOpenComposer: () -> Unit,
    onOpenGalleryDirect: () -> Unit,
    onResumeDraft: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexoMessengerMemberAvatar(
                    userId = userId,
                    displayName = displayName.ifBlank { "You" },
                    rawPhotoPath = rawPhotoPath,
                    size = 42.dp,
                    isGroup = false,
                    presenceStatus = null
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenComposer),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "What's on your mind?",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onOpenGalleryDirect) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Add photo or video",
                        tint = Color(0xFF45BD62),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            if (hasSavedDraft) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onResumeDraft),
                    shape = RoundedCornerShape(12.dp),
                    color = NexoFacebookSoftPillBg.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = NexoFacebookBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "You have a saved post draft · Tap to finish",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NexoFacebookBlue,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean, eye-catching Facebook feed scope pill strip + compact Refresh / Reset actions.
 */
@Composable
fun NexoFeedScopePillRow(
    selectedScope: String,
    isBusy: Boolean,
    onSelectScope: (String) -> Unit,
    onRefresh: () -> Unit,
    onResetPreferences: () -> Unit
) {
    val tabs = listOf(
        "all" to "For you",
        "friends" to "Friends",
        "following" to "Following",
        "latest" to "Latest",
        "favorites" to "Favorites"
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { (key, label) ->
                    val isSelected = selectedScope == key
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) {
                            NexoFacebookBlue.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onSelectScope(key) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) NexoFacebookBlue else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isBusy,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh feed",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onResetPreferences,
                enabled = !isBusy,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.RestartAlt,
                    contentDescription = "Reset feed preferences",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Full-screen Facebook-style "New post" composer overlay with:
 * - Top bar: Close (X), "New post", and pill "Post" button
 * - Author avatar & name + feeling/location summary
 * - Feature pill row: Music, Tag/collaborate, Location, Feeling/activity, Background
 * - Spacious borderless canvas (or vivid gradient background card)
 * - Bottom elevated square action cards: Gallery, GIF, Background color, Feeling, Location
 * - Bottom audience pill selector + "Want to finish your post later?" draft bottom sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexoFacebookNewPostOverlay(
    currentUserId: String?,
    authorName: String,
    authorPhotoPath: String?,
    draft: String,
    backgroundStyle: String?,
    feeling: String?,
    location: String?,
    visibility: String,
    selectedMediaUris: List<Uri>,
    friends: List<NexoFriendListMember>,
    audienceFriends: List<NexoCustomFriendAudienceMember>,
    customPostAudienceIds: Set<String>,
    posting: Boolean,
    errorMessage: String?,
    onDraftChange: (String) -> Unit,
    onBackgroundStyleChange: (String?) -> Unit,
    onFeelingChange: (String?) -> Unit,
    onLocationChange: (String?) -> Unit,
    onVisibilityChange: (String) -> Unit,
    onCustomAudienceChange: (Set<String>) -> Unit,
    onPickMedia: () -> Unit,
    onRemoveMediaAt: (Int) -> Unit,
    onPublish: () -> Unit,
    onSaveDraftAndClose: () -> Unit,
    onDiscardAndClose: () -> Unit,
    onCloseDirectly: () -> Unit,
    onPickVideo: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var showDraftSheet by remember { mutableStateOf(false) }
    var showFeelingDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showMusicDialog by remember { mutableStateOf(false) }
    var showTagFriendsDialog by remember { mutableStateOf(false) }
    var showBackgroundPalette by remember(backgroundStyle) { mutableStateOf(backgroundStyle != null) }
    var showVisibilityMenu by remember { mutableStateOf(false) }
    var showCustomAudienceDialog by remember { mutableStateOf(false) }
    var locationInput by remember(location) { mutableStateOf(location.orEmpty()) }
    var backgroundHint by remember(selectedMediaUris.size, draft.length > 280) { mutableStateOf<String?>(null) }
    val musicTrack = remember(feeling) {
        feeling?.takeIf { it.startsWith("listening to ", ignoreCase = true) }
    }
    val taggedFriendsActive = remember(draft, friends) {
        friends.any { friend ->
            val name = listOfNotNull(friend.firstName, friend.lastName).joinToString(" ").trim()
            val tagToken = friend.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: name
            tagToken.isNotBlank() && draft.contains(tagToken, ignoreCase = true)
        }
    }

    val hasUnsaved = hasUnsavedPostComposerContent(
        text = draft,
        mediaCount = selectedMediaUris.size,
        feeling = feeling,
        location = location
    )
    val canPublish = (draft.isNotBlank() || selectedMediaUris.isNotEmpty()) &&
        !posting && (visibility != "custom" || customPostAudienceIds.isNotEmpty())

    fun handleRequestClose() {
        if (posting) return
        if (hasUnsaved) showDraftSheet = true else onCloseDirectly()
    }

    BackHandler(enabled = true) { handleRequestClose() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { handleRequestClose() }, enabled = !posting) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close new post",
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "New post",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (canPublish) NexoFacebookBlue else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canPublish, onClick = onPublish)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (posting) {
                            NexoInlineProgressIndicator(
                                description = "Publishing post",
                                size = 16.dp
                            )
                        } else {
                            Text(
                                text = "Post",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (canPublish) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Scrollable middle canvas
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Author header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NexoMessengerMemberAvatar(
                        userId = currentUserId,
                        displayName = authorName.ifBlank { "You" },
                        rawPhotoPath = authorPhotoPath,
                        size = 48.dp,
                        isGroup = false,
                        presenceStatus = null
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = authorName.ifBlank { "You" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        formatNexoPostMetaLine(feeling, location)?.let { meta ->
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoFacebookBlue,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Feature pill chips row (Music, Tag/collaborate, Location, Feeling/activity, Background)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComposerTopFeaturePill(
                        icon = Icons.Default.MusicNote,
                        label = musicTrack?.removePrefix("listening to ")?.take(18) ?: "Music",
                        active = musicTrack != null,
                        onClick = { showMusicDialog = true }
                    )
                    ComposerTopFeaturePill(
                        icon = Icons.Default.PersonAddAlt1,
                        label = "Tag/collaborate",
                        active = taggedFriendsActive,
                        onClick = { showTagFriendsDialog = true }
                    )
                    ComposerTopFeaturePill(
                        icon = Icons.Default.LocationOn,
                        label = location?.take(18) ?: "Location",
                        active = !location.isNullOrBlank(),
                        onClick = {
                            locationInput = location.orEmpty()
                            showLocationDialog = true
                        }
                    )
                    ComposerTopFeaturePill(
                        icon = Icons.Default.SentimentSatisfiedAlt,
                        label = feeling?.take(18) ?: "Feeling/activity",
                        active = !feeling.isNullOrBlank(),
                        onClick = { showFeelingDialog = true }
                    )
                }

                backgroundHint?.let { hint ->
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorMessage?.let { msg ->
                    NexoInlineError(msg, modifier = Modifier.fillMaxWidth())
                }

                // Main text / gradient background canvas
                if (backgroundStyle != null && selectedMediaUris.isEmpty() && draft.length <= 280) {
                    val preset = NexoPostBackgroundStyles.find(backgroundStyle)
                    val bgBrush = preset?.let { Brush.linearGradient(it.colors) }
                        ?: Brush.linearGradient(listOf(NexoFacebookBlue, Color(0xFF7C3AED)))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(bgBrush)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = draft,
                            onValueChange = { next ->
                                val trimmed = next.take(5000)
                                onDraftChange(trimmed)
                                if (trimmed.length > 280) onBackgroundStyleChange(null)
                            },
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 32.sp
                            ),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = "What's on your mind?",
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                } else {
                    BasicTextField(
                        value = draft,
                        onValueChange = { next ->
                            val trimmed = next.take(5000)
                            onDraftChange(trimmed)
                            if (trimmed.length > 280) onBackgroundStyleChange(null)
                        },
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp,
                            lineHeight = 28.sp
                        ),
                        cursorBrush = SolidColor(NexoFacebookBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = "What's on your mind?",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        fontSize = 20.sp
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }

                // Inline vivid color swatch strip when background picker is toggled
                if (showBackgroundPalette && selectedMediaUris.isEmpty() && draft.length <= 280) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "bg_none") {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(
                                        width = if (backgroundStyle == null) 2.5.dp else 1.dp,
                                        color = if (backgroundStyle == null) NexoFacebookBlue else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onBackgroundStyleChange(null) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "No background",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(NexoPostBackgroundStyles.presets, key = { it.id }) { preset ->
                            val selected = backgroundStyle == preset.id
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(preset.colors))
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) Color.White else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        onBackgroundStyleChange(if (selected) null else preset.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = preset.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected media preview rail
                if (selectedMediaUris.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(selectedMediaUris.size) { index ->
                            val uri = selectedMediaUris[index]
                            val mime = remember(uri) { context.contentResolver.getType(uri).orEmpty() }
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (mime.startsWith("image/")) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Selected photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    NexoVideoPoster(
                                        source = uri.toString(),
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        description = "Selected video"
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(24.dp)
                                        .clickable { onRemoveMediaAt(index) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove media",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedMediaUris.size < 10) {
                            item(key = "add_more_media") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onPickMedia)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add more media")
                                        Text("${selectedMediaUris.size}/10", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom elevated square action cards (matching Screenshot 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ComposerBottomTileCard(
                    icon = Icons.Default.AddPhotoAlternate,
                    iconTint = Color(0xFF45BD62),
                    label = "Gallery",
                    onClick = {
                        backgroundHint = null
                        onPickMedia()
                    }
                )
                ComposerBottomTileCard(
                    icon = Icons.Default.Videocam,
                    iconTint = Color(0xFF0EA5E9),
                    label = "Video",
                    onClick = {
                        backgroundHint = null
                        onPickVideo?.invoke() ?: onPickMedia()
                    }
                )
                ComposerBottomTileCard(
                    icon = Icons.Default.AutoAwesome,
                    iconTint = Color(0xFFE11D48),
                    label = "Background",
                    rainbowBadge = true,
                    onClick = {
                        when {
                            selectedMediaUris.isNotEmpty() -> {
                                backgroundHint = "Remove attached photos or videos to use a colored background."
                            }
                            draft.length > 280 -> {
                                backgroundHint = "Background colors are available for posts up to 280 characters."
                            }
                            else -> {
                                backgroundHint = null
                                showBackgroundPalette = !showBackgroundPalette
                                if (showBackgroundPalette && backgroundStyle == null) {
                                    onBackgroundStyleChange(NexoPostBackgroundStyles.presets.firstOrNull()?.id)
                                }
                            }
                        }
                    }
                )
                ComposerBottomTileCard(
                    icon = Icons.Default.SentimentSatisfiedAlt,
                    iconTint = Color(0xFFF59E0B),
                    label = "Feeling",
                    onClick = { showFeelingDialog = true }
                )
                ComposerBottomTileCard(
                    icon = Icons.Default.LocationOn,
                    iconTint = Color(0xFFEF4444),
                    label = "Location",
                    onClick = {
                        locationInput = location.orEmpty()
                        showLocationDialog = true
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Bottom audience pill bar (matching Screenshot 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val audienceMeta = when (visibility) {
                    "public" -> Icons.Default.Public to "Public"
                    "followers" -> Icons.Default.Group to "Followers"
                    "only_me" -> Icons.Default.Lock to "Only me"
                    "custom" -> Icons.Default.Tune to "Custom (${customPostAudienceIds.size})"
                    else -> Icons.Default.Group to "Friends"
                }
                Box {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showVisibilityMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = audienceMeta.first,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = audienceMeta.second,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showVisibilityMenu,
                        onDismissRequest = { showVisibilityMenu = false }
                    ) {
                        listOf(
                            "public" to "Public",
                            "friends" to "Friends",
                            "followers" to "Followers",
                            "only_me" to "Only me",
                            "custom" to "Custom audience…"
                        ).forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onVisibilityChange(key)
                                    showVisibilityMenu = false
                                    if (key == "custom") showCustomAudienceDialog = true
                                }
                            )
                        }
                    }
                }
                if (visibility == "custom") {
                    NexoTextButton(onClick = { showCustomAudienceDialog = true }) {
                        Text("Edit list (${customPostAudienceIds.size})")
                    }
                }
            }
        }
    }

    // Draft confirmation bottom sheet (Screenshot 3!)
    if (showDraftSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDraftSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Want to finish your post later?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                DraftSheetOptionRow(
                    icon = Icons.Default.Description,
                    label = "Save as draft",
                    onClick = {
                        showDraftSheet = false
                        onSaveDraftAndClose()
                    }
                )
                DraftSheetOptionRow(
                    icon = Icons.Default.DeleteOutline,
                    label = "Discard post",
                    onClick = {
                        showDraftSheet = false
                        onDiscardAndClose()
                    }
                )
                DraftSheetOptionRow(
                    icon = Icons.Default.Check,
                    label = "Continue editing",
                    onClick = { showDraftSheet = false }
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showFeelingDialog) {
        NexoAlertDialog(
            onDismissRequest = { showFeelingDialog = false },
            title = { Text("How are you feeling?") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NexoPostFeelingCatalog.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onFeelingChange(item)
                                    showFeelingDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                if (!feeling.isNullOrBlank()) {
                    NexoTextButton(onClick = { onFeelingChange(null); showFeelingDialog = false }) { Text("Clear") }
                }
                NexoTextButton(onClick = { showFeelingDialog = false }) { Text("Close") }
            }
        )
    }

    if (showLocationDialog) {
        NexoAlertDialog(
            onDismissRequest = { showLocationDialog = false },
            title = { Text("Check in") },
            text = {
                NexoOutlinedTextField(
                    value = locationInput,
                    onValueChange = { locationInput = it.take(120) },
                    label = { Text("City or place") },
                    placeholder = { Text("e.g. Dhaka, Bangladesh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                NexoTextButton(onClick = {
                    onLocationChange(sanitizeNexoLocation(locationInput))
                    showLocationDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                NexoTextButton(onClick = {
                    onLocationChange(null)
                    showLocationDialog = false
                }) { Text("Clear") }
            }
        )
    }

    if (showMusicDialog) {
        NexoAlertDialog(
            onDismissRequest = { showMusicDialog = false },
            title = { Text("Add a music vibe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NexoPostMusicVibes.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onFeelingChange("listening to $track")
                                    showMusicDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text(track, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showMusicDialog = false }) { Text("Close") }
            },
            dismissButton = if (musicTrack != null) {
                {
                    NexoTextButton(
                        onClick = {
                            onFeelingChange(null)
                            showMusicDialog = false
                        }
                    ) { Text("Clear") }
                }
            } else null
        )
    }

    if (showTagFriendsDialog) {
        NexoAlertDialog(
            onDismissRequest = { showTagFriendsDialog = false },
            title = { Text("Tag a friend") },
            text = {
                if (friends.isEmpty()) {
                    Text("Add friends to tag or collaborate on posts.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        friends.forEach { friend ->
                            val name = listOfNotNull(friend.firstName, friend.lastName).joinToString(" ")
                                .ifBlank { friend.username ?: "Friend" }
                            val tagToken = friend.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: name
                            val alreadyTagged = draft.contains(tagToken, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (!alreadyTagged) {
                                            val appended = if (draft.isBlank()) "$tagToken " else "$draft $tagToken "
                                            onDraftChange(appended.take(5000))
                                        }
                                        showTagFriendsDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NexoMessengerMemberAvatar(
                                    userId = friend.userId,
                                    displayName = name,
                                    rawPhotoPath = friend.profilePhotoUrl,
                                    size = 36.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, fontWeight = FontWeight.SemiBold)
                                    friend.username?.let {
                                        Text("@$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (alreadyTagged) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Tagged",
                                        tint = NexoFacebookBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showTagFriendsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showCustomAudienceDialog) {
        NexoAlertDialog(
            onDismissRequest = { showCustomAudienceDialog = false },
            title = { Text("Custom audience") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (audienceFriends.isEmpty()) {
                        Text("Add friends before creating a custom audience.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        audienceFriends.forEach { friend ->
                            val selected = friend.userId in customPostAudienceIds
                            val label = listOfNotNull(friend.firstName, friend.lastName).joinToString(" ")
                                .ifBlank { friend.username ?: "NEXO member" }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = if (selected) customPostAudienceIds - friend.userId
                                        else if (customPostAudienceIds.size < 500) customPostAudienceIds + friend.userId
                                        else customPostAudienceIds
                                        onCustomAudienceChange(next)
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = selected, onCheckedChange = null)
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showCustomAudienceDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun ComposerTopFeaturePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (active) NexoFacebookBlue.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) NexoFacebookBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) NexoFacebookBlue else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = if (active) NexoFacebookBlue else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ComposerBottomTileCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    rainbowBadge: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .width(96.dp)
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (rainbowBadge) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFF4D6D), Color(0xFFFFB703), Color(0xFF06D6A0), Color(0xFF1877F2))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("A", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DraftSheetOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}
