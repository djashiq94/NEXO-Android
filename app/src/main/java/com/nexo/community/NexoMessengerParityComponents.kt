package com.nexo.community

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Facebook Messenger-grade visual theme spec with vertical gradient outgoing bubbles,
 * high-contrast incoming bubble surfaces, accent tint, and clean canvas surfaces.
 */
data class NexoMessengerThemeSpec(
    val key: String,
    val label: String,
    val gradientColors: List<Color>,
    val accentColor: Color,
    val incomingLight: Color,
    val incomingDark: Color,
    val canvasLight: Color,
    val canvasDark: Color
) {
    fun outgoingBrush(): Brush = Brush.verticalGradient(colors = gradientColors)
}

val NEXO_MESSENGER_THEMES: List<NexoMessengerThemeSpec> = listOf(
    NexoMessengerThemeSpec(
        key = "default",
        label = "Classic Messenger",
        gradientColors = listOf(Color(0xFF0084FF), Color(0xFF6B5BFF), Color(0xFFA033FF)),
        accentColor = Color(0xFF0084FF),
        incomingLight = Color(0xFFE4E6EB),
        incomingDark = Color(0xFF303030),
        canvasLight = Color(0xFFFFFFFF),
        canvasDark = Color(0xFF121316)
    ),
    NexoMessengerThemeSpec(
        key = "ocean",
        label = "Ocean",
        gradientColors = listOf(Color(0xFF00C6FF), Color(0xFF0072FF)),
        accentColor = Color(0xFF0088E8),
        incomingLight = Color(0xFFD9EEF8),
        incomingDark = Color(0xFF1A3342),
        canvasLight = Color(0xFFF5FBFE),
        canvasDark = Color(0xFF0C1A24)
    ),
    NexoMessengerThemeSpec(
        key = "forest",
        label = "Forest",
        gradientColors = listOf(Color(0xFF11998E), Color(0xFF2ECC71)),
        accentColor = Color(0xFF11998E),
        incomingLight = Color(0xFFDCEEE2),
        incomingDark = Color(0xFF1A3327),
        canvasLight = Color(0xFFF4FBF6),
        canvasDark = Color(0xFF0C1E16)
    ),
    NexoMessengerThemeSpec(
        key = "sunset",
        label = "Love & Sunset",
        gradientColors = listOf(Color(0xFFFF512F), Color(0xFFDD2476)),
        accentColor = Color(0xFFE63962),
        incomingLight = Color(0xFFF8E0DC),
        incomingDark = Color(0xFF3B1E28),
        canvasLight = Color(0xFFFFF7F6),
        canvasDark = Color(0xFF1F0E15)
    ),
    NexoMessengerThemeSpec(
        key = "lavender",
        label = "Berry",
        gradientColors = listOf(Color(0xFF7F00FF), Color(0xFFE100FF)),
        accentColor = Color(0xFF9333EA),
        incomingLight = Color(0xFFEBDCFF),
        incomingDark = Color(0xFF2F1D47),
        canvasLight = Color(0xFFFAF6FF),
        canvasDark = Color(0xFF160E24)
    ),
    NexoMessengerThemeSpec(
        key = "midnight",
        label = "Midnight",
        gradientColors = listOf(Color(0xFF4F46E5), Color(0xFF1E293B)),
        accentColor = Color(0xFF6366F1),
        incomingLight = Color(0xFF283548),
        incomingDark = Color(0xFF283548),
        canvasLight = Color(0xFF0F172A),
        canvasDark = Color(0xFF0F172A)
    )
)

fun resolveNexoMessengerTheme(themeKey: String?): NexoMessengerThemeSpec {
    val normalized = themeKey?.trim()?.lowercase().orEmpty()
    return NEXO_MESSENGER_THEMES.firstOrNull { it.key == normalized } ?: NEXO_MESSENGER_THEMES.first()
}

val NEXO_QUICK_REACTION_EMOJIS: List<String> = listOf(
    "👍", "❤️", "😂", "🔥", "🎉", "😮", "😢", "🙏", "💯"
)

val NEXO_MESSENGER_LONG_PRESS_REACTIONS: List<String> = listOf(
    "❤️", "😂", "😮", "😢", "😡", "👍"
)

fun sanitizeNexoQuickEmoji(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed in NEXO_QUICK_REACTION_EMOJIS) trimmed else "👍"
}

fun resolveDoubleTapReactionEmoji(quickEmoji: String): String {
    val sanitized = sanitizeNexoQuickEmoji(quickEmoji)
    return if (sanitized == "👍") "❤️" else sanitized
}

fun shouldShowJumpToNewestButton(lastVisibleIndex: Int, totalItemsCount: Int): Boolean {
    if (totalItemsCount <= 0) return false
    return lastVisibleIndex < totalItemsCount - 2
}

fun formatVanishModeStatusLabel(timerSeconds: Int): String = when {
    timerSeconds <= 0 -> "Off"
    timerSeconds == 86400 -> "24h"
    timerSeconds > 86400 -> "${timerSeconds / 86400}d"
    timerSeconds >= 3600 -> "${timerSeconds / 3600}h"
    else -> "${(timerSeconds / 60).coerceAtLeast(1)}m"
}

object NexoMessengerQuickEmojiStore {
    private fun prefsName(accountSlotId: String): String {
        val safeSlot = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "nexo_messenger_quick_emoji_$safeSlot"
    }

    fun getQuickEmoji(context: Context, accountSlotId: String, conversationId: String): String {
        if (conversationId.isBlank()) return "👍"
        val prefs = context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
        return sanitizeNexoQuickEmoji(prefs.getString(conversationId, "👍"))
    }

    fun setQuickEmoji(context: Context, accountSlotId: String, conversationId: String, emoji: String): String {
        val sanitized = sanitizeNexoQuickEmoji(emoji)
        if (conversationId.isNotBlank()) {
            val prefs = context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
            prefs.edit().putString(conversationId, sanitized).apply()
        }
        return sanitized
    }
}

fun generateNexoVoiceWaveformBars(seed: String, barCount: Int = 24): List<Float> {
    val count = barCount.coerceIn(8, 48)
    var hash = seed.hashCode().toLong() * 2654435761L + 0x9E3779B9L
    return List(count) { index ->
        hash = (hash * 1103515245L + 12345L + index * 31L) and 0x7FFFFFFFL
        val envelope = 1f - abs((index.toFloat() / (count - 1).coerceAtLeast(1)) - 0.5f) * 0.55f
        val jitter = ((hash % 1000L) / 1000f)
        (0.22f + jitter * 0.78f * envelope).coerceIn(0.22f, 1f)
    }
}

fun computeVoiceSeekPositionMs(tapFraction: Float, durationMs: Int): Int {
    if (durationMs <= 0) return 0
    return (tapFraction.coerceIn(0f, 1f) * durationMs).roundToInt().coerceIn(0, durationMs)
}

enum class NexoMessengerHubSection(val label: String) {
    CHATS("Chats"),
    PEOPLE("People"),
    CALLS("Calls")
}

@Composable
fun NexoVoiceWaveformBarStrip(
    seed: String,
    progressFraction: Float,
    isMine: Boolean,
    accentColor: Color,
    enabled: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars = remember(seed) { generateNexoVoiceWaveformBars(seed, barCount = 24) }
    val clampedProgress = progressFraction.coerceIn(0f, 1f)
    val playedColor = if (isMine) Color.White else accentColor
    val unplayedColor = if (isMine) Color.White.copy(alpha = 0.38f) else accentColor.copy(alpha = 0.30f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .pointerInput(enabled, seed) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        onSeekFraction((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bars.forEachIndexed { index, heightFraction ->
            val barPosition = (index + 0.5f) / bars.size.toFloat()
            val isPlayed = barPosition <= clampedProgress
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((28.dp * heightFraction).coerceAtLeast(5.dp))
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isPlayed) playedColor else unplayedColor)
            )
        }
    }
}

/**
 * Authentic Facebook Messenger Chat top bar with signed member avatar, Active/Busy/Offline dot,
 * display name + live status subtitle, and 3 theme-tinted actions (Audio Call, Video Call, Info).
 */
@Composable
fun NexoMessengerChatHeader(
    peerUserId: String?,
    displayName: String,
    subtitle: String,
    subtitleColor: Color,
    rawPhotoPath: String?,
    presenceStatus: NexoPresenceVisualStatus?,
    isGroupConversation: Boolean,
    isBroadcastChannel: Boolean,
    isE2eeActive: Boolean,
    accentColor: Color,
    isBusy: Boolean,
    isStartingCall: Boolean,
    onBack: () -> Unit,
    onHeaderClick: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    onOpenChatInfo: () -> Unit,
    onToggleSearch: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = accentColor
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onHeaderClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexoMessengerMemberAvatar(
                    userId = peerUserId,
                    displayName = displayName,
                    rawPhotoPath = rawPhotoPath,
                    size = 40.dp,
                    isGroup = isGroupConversation,
                    presenceStatus = if (!isGroupConversation && !isBroadcastChannel) presenceStatus else null,
                    ringBackgroundColor = MaterialTheme.colorScheme.surface
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isE2eeActive) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "End-to-end encrypted",
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        color = subtitleColor,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isBroadcastChannel) {
                IconButton(
                    onClick = onAudioCall,
                    enabled = !isBusy && !isStartingCall
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Start audio call",
                        tint = accentColor
                    )
                }
                IconButton(
                    onClick = onVideoCall,
                    enabled = !isBusy && !isStartingCall
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "Start video call",
                        tint = accentColor
                    )
                }
            } else {
                IconButton(onClick = onToggleSearch, enabled = !isBusy) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search messages",
                        tint = accentColor
                    )
                }
            }

            IconButton(
                onClick = onOpenChatInfo,
                enabled = !isBusy
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Chat info",
                    tint = accentColor
                )
            }
        }
    }
}

@Composable
fun NexoMessengerVanishBanner(
    disappearingTimerSeconds: Int,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (disappearingTimerSeconds <= 0) return
    val durationLabel = formatVanishModeStatusLabel(disappearingTimerSeconds)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E1B4B)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = Color(0xFFC4B5FD),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Vanish Mode · Messages disappear after $durationLabel",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Turn off",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFA5B4FC),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onTurnOff)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Clean, zero-duplicate Facebook Messenger Chat Info & Settings hub (merges Vanish Mode & Disappearing
 * into a single Vanish Mode control and replaces the old bloated 22-item dropdown menu).
 */
@Composable
fun NexoMessengerChatInfoDialog(
    peerUserId: String?,
    displayName: String,
    subtitle: String,
    rawPhotoPath: String?,
    presenceStatus: NexoPresenceVisualStatus?,
    isGroupConversation: Boolean,
    isBroadcastChannel: Boolean,
    isMuted: Boolean,
    isE2eeActive: Boolean,
    vanishModeLabel: String,
    pinnedCount: Int,
    starredCount: Int,
    currentTheme: NexoMessengerThemeSpec,
    quickEmoji: String,
    onDismiss: () -> Unit,
    onOpenProfile: (() -> Unit)?,
    onToggleMute: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenQuickEmojiPicker: () -> Unit,
    onOpenNicknames: () -> Unit,
    onOpenVanishMode: () -> Unit,
    onOpenE2ee: (() -> Unit)?,
    onOpenPinnedMessages: () -> Unit,
    onOpenStarredMessages: () -> Unit,
    onOpenSharedAlbum: () -> Unit,
    onOpenReadReceipts: () -> Unit,
    onOpenMessagePermissions: () -> Unit,
    onOpenNotificationsSettings: () -> Unit,
    onCreateGroupWithPeer: (() -> Unit)?,
    onShareContact: (() -> Unit)?,
    onMarkUnread: () -> Unit,
    onArchiveConversation: () -> Unit,
    onRestrictPeer: (() -> Unit)?,
    onBlockPeer: (() -> Unit)?,
    onReportPeer: (() -> Unit)?,
    onDeleteConversation: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NexoMessengerMemberAvatar(
                    userId = peerUserId,
                    displayName = displayName,
                    rawPhotoPath = rawPhotoPath,
                    size = 68.dp,
                    isGroup = isGroupConversation,
                    presenceStatus = if (!isGroupConversation && !isBroadcastChannel) presenceStatus else null,
                    ringBackgroundColor = MaterialTheme.colorScheme.surface
                )
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (onOpenProfile != null) {
                        MessengerQuickCircleAction(
                            icon = Icons.Default.Person,
                            label = "Profile",
                            onClick = { onDismiss(); onOpenProfile() }
                        )
                    }
                    MessengerQuickCircleAction(
                        icon = if (isMuted) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                        label = if (isMuted) "Unmute" else "Mute",
                        onClick = { onDismiss(); onToggleMute() }
                    )
                    MessengerQuickCircleAction(
                        icon = Icons.Default.Search,
                        label = "Search",
                        onClick = { onDismiss(); onOpenSearch() }
                    )
                    MessengerQuickCircleAction(
                        icon = Icons.Default.PhotoLibrary,
                        label = "Media",
                        onClick = { onDismiss(); onOpenMediaGallery() }
                    )
                }

                HorizontalDivider()
                MessengerSectionLabel("Customization")
                MessengerInfoRow(
                    icon = Icons.Default.Palette,
                    title = "Theme",
                    trailingText = currentTheme.label,
                    swatchBrush = currentTheme.outgoingBrush(),
                    onClick = { onDismiss(); onOpenThemePicker() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.AutoAwesome,
                    title = "Quick reaction",
                    trailingText = quickEmoji,
                    onClick = { onDismiss(); onOpenQuickEmojiPicker() }
                )
                if (!isBroadcastChannel) {
                    MessengerInfoRow(
                        icon = Icons.Default.Edit,
                        title = "Nicknames",
                        onClick = { onDismiss(); onOpenNicknames() }
                    )
                }

                HorizontalDivider()
                MessengerSectionLabel("More actions")
                MessengerInfoRow(
                    icon = Icons.Default.PushPin,
                    title = "Pinned messages",
                    trailingText = if (pinnedCount > 0) "$pinnedCount" else null,
                    onClick = { onDismiss(); onOpenPinnedMessages() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.Star,
                    title = "Starred messages",
                    trailingText = if (starredCount > 0) "$starredCount" else null,
                    onClick = { onDismiss(); onOpenStarredMessages() }
                )
                if (!isBroadcastChannel) {
                    MessengerInfoRow(
                        icon = Icons.Default.Collections,
                        title = "Shared albums",
                        onClick = { onDismiss(); onOpenSharedAlbum() }
                    )
                }
                if (onCreateGroupWithPeer != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.GroupAdd,
                        title = "Create group chat",
                        onClick = { onDismiss(); onCreateGroupWithPeer() }
                    )
                }
                if (onShareContact != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.Share,
                        title = "Share contact",
                        onClick = { onDismiss(); onShareContact() }
                    )
                }
                MessengerInfoRow(
                    icon = Icons.Default.MarkChatUnread,
                    title = "Mark as unread",
                    onClick = { onDismiss(); onMarkUnread() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.Archive,
                    title = "Archive conversation",
                    onClick = { onDismiss(); onArchiveConversation() }
                )

                HorizontalDivider()
                MessengerSectionLabel("Privacy & support")
                if (!isBroadcastChannel) {
                    MessengerInfoRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Vanish Mode",
                        trailingText = vanishModeLabel,
                        onClick = { onDismiss(); onOpenVanishMode() }
                    )
                }
                if (onOpenE2ee != null) {
                    MessengerInfoRow(
                        icon = if (isE2eeActive) Icons.Default.Lock else Icons.Default.LockOpen,
                        title = "End-to-end encryption",
                        trailingText = if (isE2eeActive) "On" else "Off",
                        onClick = { onDismiss(); onOpenE2ee() }
                    )
                }
                MessengerInfoRow(
                    icon = Icons.Default.Notifications,
                    title = "Notifications & sounds",
                    onClick = { onDismiss(); onOpenNotificationsSettings() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.DoneAll,
                    title = "Read receipts",
                    onClick = { onDismiss(); onOpenReadReceipts() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.Security,
                    title = "Message permissions",
                    onClick = { onDismiss(); onOpenMessagePermissions() }
                )
                if (onRestrictPeer != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.Shield,
                        title = "Restrict",
                        onClick = { onDismiss(); onRestrictPeer() }
                    )
                }
                if (onBlockPeer != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.Block,
                        title = "Block",
                        destructive = true,
                        onClick = { onDismiss(); onBlockPeer() }
                    )
                }
                if (onReportPeer != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.Report,
                        title = "Report",
                        destructive = true,
                        onClick = { onDismiss(); onReportPeer() }
                    )
                }
                MessengerInfoRow(
                    icon = Icons.Default.DeleteSweep,
                    title = "Delete conversation",
                    destructive = true,
                    onClick = { onDismiss(); onDeleteConversation() }
                )
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun MessengerSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
private fun MessengerQuickCircleAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MessengerInfoRow(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    swatchBrush: Brush? = null,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val contentColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = iconColor)
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            fontWeight = if (destructive) FontWeight.Medium else FontWeight.Normal
        )
        if (swatchBrush != null) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(swatchBrush)
            )
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = iconColor
        )
    }
}

/**
 * Authentic Facebook Messenger Long-Press Message Overlay:
 * Top 6-emoji reaction pill + message snippet + 4 core Messenger circular icons (Reply, Copy, Forward, Pin)
 * + clean compact secondary list (Star, Edit, Translate, Unsend/Delete). Zero horizontal cutoff.
 */
@Composable
fun NexoMessengerMessageActionDialog(
    messageSnippet: String,
    canReply: Boolean,
    canCopy: Boolean,
    canForward: Boolean,
    canPin: Boolean,
    isPinned: Boolean,
    isStarred: Boolean,
    canEdit: Boolean,
    canTranslate: Boolean,
    canDelete: Boolean,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onQuickReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleStar: () -> Unit,
    onEdit: () -> Unit,
    onTranslate: () -> Unit,
    onDelete: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NEXO_MESSENGER_LONG_PRESS_REACTIONS.forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onDismiss()
                                        onQuickReact(emoji)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 23.sp)
                            }
                        }
                    }
                }
                if (messageSnippet.isNotBlank()) {
                    Text(
                        text = messageSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (canReply) {
                        MessengerQuickCircleAction(
                            icon = Icons.AutoMirrored.Filled.Reply,
                            label = "Reply",
                            onClick = { onDismiss(); onReply() }
                        )
                    }
                    if (canCopy) {
                        MessengerQuickCircleAction(
                            icon = Icons.Default.ContentCopy,
                            label = "Copy",
                            onClick = { onDismiss(); onCopy() }
                        )
                    }
                    if (canForward) {
                        MessengerQuickCircleAction(
                            icon = Icons.AutoMirrored.Filled.Forward,
                            label = "Forward",
                            onClick = { onDismiss(); onForward() }
                        )
                    }
                    if (canPin) {
                        MessengerQuickCircleAction(
                            icon = Icons.Default.PushPin,
                            label = if (isPinned) "Unpin" else "Pin",
                            onClick = { onDismiss(); onTogglePin() }
                        )
                    }
                }

                HorizontalDivider()

                MessengerInfoRow(
                    icon = if (isStarred) Icons.Default.Star else Icons.Default.StarOutline,
                    title = if (isStarred) "Remove star" else "Star message",
                    onClick = { onDismiss(); onToggleStar() }
                )
                if (canEdit) {
                    MessengerInfoRow(
                        icon = Icons.Default.Edit,
                        title = "Edit message",
                        onClick = { onDismiss(); onEdit() }
                    )
                }
                if (canTranslate) {
                    MessengerInfoRow(
                        icon = Icons.Default.Translate,
                        title = "Translate",
                        onClick = { onDismiss(); onTranslate() }
                    )
                }
                if (canDelete) {
                    MessengerInfoRow(
                        icon = Icons.Default.Delete,
                        title = if (isMine) "Unsend / Delete" else "Remove for you",
                        destructive = true,
                        onClick = { onDismiss(); onDelete() }
                    )
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NexoQuickEmojiPickerDialog(
    selectedEmoji: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick reaction emoji") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose the one-tap emoji shown in the chat bar and used for double-tap reactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NEXO_QUICK_REACTION_EMOJIS.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { emoji ->
                            val isSelected = emoji == selectedEmoji
                            Surface(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        } else Modifier
                                    )
                                    .clickable { onSelect(emoji) },
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(emoji, fontSize = 26.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun NexoSwipeableInboxRow(
    isMuted: Boolean,
    isArchived: Boolean,
    onToggleMute: () -> Unit,
    onMarkUnread: (() -> Unit)?,
    onToggleArchive: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val revealWidthPx = with(density) { (if (onMarkUnread != null) 156.dp else 108.dp).toPx() }
    val offsetX = remember { Animatable(0f) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = Color(0xFF6B7280)
            ) {
                IconButton(
                    onClick = {
                        scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                        onToggleMute()
                    }
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                        contentDescription = if (isMuted) "Unmute notifications" else "Mute notifications",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (onMarkUnread != null) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = Color(0xFF0084FF)
                ) {
                    IconButton(
                        onClick = {
                            scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                            onMarkUnread()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.MarkChatUnread,
                            contentDescription = "Mark as unread",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = Color(0xFF7C3AED)
            ) {
                IconButton(
                    onClick = {
                        scope.launch { offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                        onToggleArchive()
                    }
                ) {
                    Icon(
                        imageVector = if (isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                        contentDescription = if (isArchived) "Unarchive conversation" else "Archive conversation",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(revealWidthPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val target = if (offsetX.value < -revealWidthPx * 0.45f) -revealWidthPx else 0f
                                offsetX.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f) }
                        }
                    ) { change, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-revealWidthPx, 0f)
                        if (abs(dragAmount) > 1f) {
                            change.consume()
                            scope.launch { offsetX.snapTo(next) }
                        }
                    }
                },
            color = MaterialTheme.colorScheme.background
        ) {
            content()
        }
    }
}

data class NexoSavedMessageEntry(
    val messageId: String,
    val displayText: String,
    val formattedTime: String
)

@Composable
fun NexoSavedMessagesListDialog(
    title: String,
    emptyMessage: String,
    loadingMessage: String,
    removeActionLabel: String?,
    isLoading: Boolean,
    errorMessage: String?,
    entries: List<NexoSavedMessageEntry>,
    onRetry: () -> Unit,
    onJumpToMessage: (String) -> Unit,
    onRemove: ((String) -> Unit)?,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            when {
                isLoading && entries.isEmpty() -> NexoLoadingState(
                    message = loadingMessage,
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                )
                errorMessage != null && entries.isEmpty() -> NexoErrorState(
                    message = errorMessage,
                    onRetry = onRetry
                )
                entries.isEmpty() -> Text(
                    emptyMessage,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEach { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onJumpToMessage(entry.messageId)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = entry.displayText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.formattedTime,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (removeActionLabel != null && onRemove != null) {
                                    NexoTextButton(onClick = { onRemove(entry.messageId) }) {
                                        Text(removeActionLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun NexoVanishModeTimerDialog(
    selectedSeconds: Int,
    isUpdating: Boolean,
    onSelectSeconds: (Int) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        title = { Text("Vanish Mode") },
        text = {
            Column {
                Text(
                    "Turn on Vanish Mode so messages automatically disappear after they are read. " +
                        "Changing this timer applies to new and unread messages."
                )
                Spacer(Modifier.height(10.dp))
                listOf(
                    0 to "Off",
                    86400 to "24 hours",
                    604800 to "7 days",
                    7776000 to "90 days"
                ).forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selectedSeconds == option.first,
                                enabled = !isUpdating,
                                role = Role.RadioButton,
                                onClick = { onSelectSeconds(option.first) }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedSeconds == option.first,
                            onClick = null,
                            enabled = !isUpdating
                        )
                        Text(option.second)
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onSave) {
                if (isUpdating) {
                    NexoInlineProgressIndicator(
                        description = "Saving Vanish Mode timer",
                        size = 16.dp
                    )
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun NexoChatThemePickerDialog(
    selectedThemeKey: String,
    isUpdating: Boolean,
    onSelectThemeKey: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        title = { Text("Chat theme") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                Text(
                    "Pick a Messenger gradient theme for this chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NEXO_MESSENGER_THEMES.forEach { spec ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(NexoRadii.medium),
                        color = if (selectedThemeKey == spec.key) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedThemeKey == spec.key,
                                    enabled = !isUpdating,
                                    role = Role.RadioButton,
                                    onClick = { onSelectThemeKey(spec.key) }
                                )
                                .padding(horizontal = 10.dp, vertical = NexoSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(spec.outgoingBrush())
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(spec.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            RadioButton(
                                selected = selectedThemeKey == spec.key,
                                onClick = null,
                                enabled = !isUpdating
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onApply) {
                if (isUpdating) {
                    NexoInlineProgressIndicator(
                        description = "Updating chat theme",
                        size = 16.dp
                    )
                } else {
                    Text("Apply")
                }
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
