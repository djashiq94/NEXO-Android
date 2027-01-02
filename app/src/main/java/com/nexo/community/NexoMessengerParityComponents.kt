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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Facebook Messenger-grade visual theme spec with vertical gradient outgoing bubbles,
 * accent tint for top-bar/composer icons, incoming bubble fill, and canvas surface.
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
        incomingLight = Color(0xFFF0F2F5),
        incomingDark = Color(0xFF303030),
        canvasLight = Color.Transparent,
        canvasDark = Color.Transparent
    ),
    NexoMessengerThemeSpec(
        key = "ocean",
        label = "Ocean",
        gradientColors = listOf(Color(0xFF00C6FF), Color(0xFF0072FF)),
        accentColor = Color(0xFF0088E8),
        incomingLight = Color(0xFFE3F4FA),
        incomingDark = Color(0xFF1A3342),
        canvasLight = Color(0xFFF2FAFD),
        canvasDark = Color(0xFF0C1A24)
    ),
    NexoMessengerThemeSpec(
        key = "forest",
        label = "Forest",
        gradientColors = listOf(Color(0xFF11998E), Color(0xFF2ECC71)),
        accentColor = Color(0xFF11998E),
        incomingLight = Color(0xFFE5F4EB),
        incomingDark = Color(0xFF1A3327),
        canvasLight = Color(0xFFF3FAF5),
        canvasDark = Color(0xFF0C1E16)
    ),
    NexoMessengerThemeSpec(
        key = "sunset",
        label = "Love & Sunset",
        gradientColors = listOf(Color(0xFFFF512F), Color(0xFFDD2476)),
        accentColor = Color(0xFFE63962),
        incomingLight = Color(0xFFFCEBE8),
        incomingDark = Color(0xFF3B1E28),
        canvasLight = Color(0xFFFFF6F4),
        canvasDark = Color(0xFF1F0E15)
    ),
    NexoMessengerThemeSpec(
        key = "lavender",
        label = "Berry",
        gradientColors = listOf(Color(0xFF7F00FF), Color(0xFFE100FF)),
        accentColor = Color(0xFF9333EA),
        incomingLight = Color(0xFFF2E8FF),
        incomingDark = Color(0xFF2F1D47),
        canvasLight = Color(0xFFFAF5FF),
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

fun sanitizeNexoQuickEmoji(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed in NEXO_QUICK_REACTION_EMOJIS) trimmed else "👍"
}

/**
 * Resolves the reaction emoji dropped when double-tapping a message bubble.
 * Uses ❤️ by default (matching Messenger's classic double-tap heart), or the chat's
 * customized quick emoji if the user changed it away from 👍.
 */
fun resolveDoubleTapReactionEmoji(quickEmoji: String): String {
    val sanitized = sanitizeNexoQuickEmoji(quickEmoji)
    return if (sanitized == "👍") "❤️" else sanitized
}

/**
 * Account-isolated local preference store for per-conversation Messenger quick-reaction emojis.
 */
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

/**
 * Deterministic 24-bar audio waveform heights in [0.22f, 1.0f] seeded from attachment ID,
 * matching Messenger's voice-note waveform visual signature.
 */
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
 * Authentic Facebook Messenger Chat top bar: Back, peer avatar + live green dot,
 * display name + live status subtitle, and 3 theme-tinted actions (Audio Call, Video Call, Info).
 */
@Composable
fun NexoMessengerChatHeader(
    displayName: String,
    subtitle: String,
    subtitleColor: Color,
    avatarUrl: String?,
    isOnline: Boolean,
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
                Box(modifier = Modifier.size(38.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (!isGroupConversation && !avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isGroupConversation) Icons.Default.Groups else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if (!isGroupConversation && !isBroadcastChannel && isOnline) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF31A24C))
                        )
                    }
                }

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

/**
 * Messenger-style Vanish Mode / Disappearing Messages banner shown below the chat header.
 */
@Composable
fun NexoMessengerVanishBanner(
    disappearingTimerSeconds: Int,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (disappearingTimerSeconds <= 0) return
    val durationLabel = when {
        disappearingTimerSeconds >= 86400 -> "${disappearingTimerSeconds / 86400}d"
        disappearingTimerSeconds >= 3600 -> "${disappearingTimerSeconds / 3600}h"
        else -> "${(disappearingTimerSeconds / 60).coerceAtLeast(1)}m"
    }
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
 * Facebook Messenger Chat Info & Customization hub dialog (uses NexoAlertDialog for CI dialog contract).
 */
@Composable
fun NexoMessengerChatInfoDialog(
    displayName: String,
    subtitle: String,
    avatarUrl: String?,
    isGroupConversation: Boolean,
    isBroadcastChannel: Boolean,
    isMuted: Boolean,
    isE2eeActive: Boolean,
    isVanishModeOn: Boolean,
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
    onOpenE2ee: (() -> Unit)?,
    onToggleVanishMode: () -> Unit,
    onOpenDisappearingTimer: () -> Unit,
    onOpenPinnedMessages: () -> Unit,
    onOpenStarredMessages: () -> Unit,
    onOpenSharedAlbum: () -> Unit,
    onOpenGroupManagement: (() -> Unit)?,
    onOpenMoreOptions: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!isGroupConversation && !avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = if (isGroupConversation) Icons.Default.Groups else Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                Text(
                    "Customization",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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
                Text(
                    "Privacy & support",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (onOpenE2ee != null) {
                    MessengerInfoRow(
                        icon = if (isE2eeActive) Icons.Default.Lock else Icons.Default.LockOpen,
                        title = "End-to-end encryption",
                        trailingText = if (isE2eeActive) "On" else "Off",
                        onClick = { onDismiss(); onOpenE2ee() }
                    )
                }
                if (!isBroadcastChannel) {
                    MessengerInfoRow(
                        icon = Icons.Default.AutoAwesome,
                        title = "Vanish Mode",
                        trailingText = if (isVanishModeOn) "On" else "Off",
                        onClick = { onDismiss(); onToggleVanishMode() }
                    )
                    MessengerInfoRow(
                        icon = Icons.Default.Timer,
                        title = "Disappearing messages",
                        onClick = { onDismiss(); onOpenDisappearingTimer() }
                    )
                }
                MessengerInfoRow(
                    icon = Icons.Default.PushPin,
                    title = "Pinned messages",
                    onClick = { onDismiss(); onOpenPinnedMessages() }
                )
                MessengerInfoRow(
                    icon = Icons.Default.Star,
                    title = "Starred messages",
                    onClick = { onDismiss(); onOpenStarredMessages() }
                )
                if (!isBroadcastChannel) {
                    MessengerInfoRow(
                        icon = Icons.Default.Collections,
                        title = "Shared album",
                        onClick = { onDismiss(); onOpenSharedAlbum() }
                    )
                }
                if (onOpenGroupManagement != null) {
                    MessengerInfoRow(
                        icon = Icons.Default.Groups,
                        title = "Manage group",
                        onClick = { onDismiss(); onOpenGroupManagement() }
                    )
                }
                MessengerInfoRow(
                    icon = Icons.Default.Block,
                    title = "More options (Block, Report, Clear)",
                    onClick = { onDismiss(); onOpenMoreOptions() }
                )
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Done") }
        }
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
            modifier = Modifier.size(38.dp),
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
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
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

/**
 * Messenger-style swipe-left inbox conversation row revealing Mute, Mark Unread, and Archive pills.
 */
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
        // Revealed right-side Messenger quick actions when swiping left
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
