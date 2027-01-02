package com.nexo.community

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class NexoQuickCreateAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
) {
    POST(
        title = "Post",
        subtitle = "Share an update, photo, feeling or check-in",
        icon = Icons.Default.EditNote,
        accent = Color(0xFF1877F2)
    ),
    STORY(
        title = "Story",
        subtitle = "Share a photo, video or text moment for 24h",
        icon = Icons.Default.AutoAwesome,
        accent = Color(0xFF8B5CF6)
    ),
    REEL(
        title = "Reel",
        subtitle = "Create and trim a short vertical video",
        icon = Icons.Default.PlayCircleOutline,
        accent = Color(0xFFE11D48)
    ),
    LIVE_VIDEO(
        title = "Live Video",
        subtitle = "Go live with real-time comments and reactions",
        icon = Icons.Default.LiveTv,
        accent = Color(0xFFE11D48)
    ),
    EVENT(
        title = "Event",
        subtitle = "Host an in-person or online meetup with RSVPs",
        icon = Icons.Default.Event,
        accent = Color(0xFFDC2626)
    ),
    PAGE(
        title = "Page",
        subtitle = "Launch a creator or community Page with followers",
        icon = Icons.Default.Flag,
        accent = Color(0xFFEA580C)
    ),
    MARKETPLACE_LISTING(
        title = "Marketplace Listing",
        subtitle = "Sell an item locally with photos",
        icon = Icons.Default.Store,
        accent = Color(0xFF0D9488)
    ),
    NEW_CHAT(
        title = "New Message",
        subtitle = "Start a chat, poll or call in Messenger",
        icon = Icons.AutoMirrored.Filled.Chat,
        accent = Color(0xFF0EA5E9)
    ),
    GROUP(
        title = "Community / Group",
        subtitle = "Start or join a group conversation",
        icon = Icons.Default.Groups,
        accent = Color(0xFF16A34A)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexoQuickCreateSheet(
    onDismiss: () -> Unit,
    onSelectAction: (NexoQuickCreateAction) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Create",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
            NexoQuickCreateAction.entries.forEach { action ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onSelectAction(action)
                        },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(action.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = action.accent
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = action.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private data class NexoMenuShortcutCardModel(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val badge: String? = null,
    val onClick: () -> Unit
)

@Composable
internal fun NexoFacebookMenuDrawerContent(
    selectedTab: NexoTab,
    messageUnreadCount: Long,
    notificationUnreadCount: Long,
    themeMode: NexoThemeMode,
    onSelectTab: (NexoTab) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenEvents: () -> Unit = {},
    onOpenPages: () -> Unit = {},
    onOpenMemories: () -> Unit = {},
    onOpenLiveVideo: () -> Unit = {},
    onOpenGlobalSearch: () -> Unit,
    onSelectThemeMode: (NexoThemeMode) -> Unit
) {
    val shortcuts = listOf(
        NexoMenuShortcutCardModel(
            title = "Friends",
            icon = Icons.Default.People,
            tint = Color(0xFF1877F2),
            onClick = { onSelectTab(NexoTab.Friends) }
        ),
        NexoMenuShortcutCardModel(
            title = "Saved",
            icon = Icons.Default.Bookmark,
            tint = Color(0xFF9333EA),
            onClick = onOpenSaved
        ),
        NexoMenuShortcutCardModel(
            title = "Memories",
            icon = Icons.Default.History,
            tint = Color(0xFF2563EB),
            onClick = onOpenMemories
        ),
        NexoMenuShortcutCardModel(
            title = "Live Video",
            icon = Icons.Default.LiveTv,
            tint = Color(0xFFE11D48),
            onClick = onOpenLiveVideo
        ),
        NexoMenuShortcutCardModel(
            title = "Events",
            icon = Icons.Default.Event,
            tint = Color(0xFFDC2626),
            onClick = onOpenEvents
        ),
        NexoMenuShortcutCardModel(
            title = "Pages",
            icon = Icons.Default.Flag,
            tint = Color(0xFFEA580C),
            onClick = onOpenPages
        ),
        NexoMenuShortcutCardModel(
            title = "Marketplace",
            icon = Icons.Default.Store,
            tint = Color(0xFF0D9488),
            onClick = { onSelectTab(NexoTab.Marketplace) }
        ),
        NexoMenuShortcutCardModel(
            title = "Communities",
            icon = Icons.Default.Groups,
            tint = Color(0xFF2563EB),
            onClick = { onSelectTab(NexoTab.Groups) }
        ),
        NexoMenuShortcutCardModel(
            title = "Reels",
            icon = Icons.Default.PlayCircleOutline,
            tint = Color(0xFFE11D48),
            onClick = { onSelectTab(NexoTab.Videos) }
        ),
        NexoMenuShortcutCardModel(
            title = "Channels",
            icon = Icons.Default.Campaign,
            tint = Color(0xFFD97706),
            onClick = { onSelectTab(NexoTab.Channels) }
        ),
        NexoMenuShortcutCardModel(
            title = "Discover",
            icon = Icons.Default.Explore,
            tint = Color(0xFF0284C7),
            onClick = { onSelectTab(NexoTab.Discover) }
        ),
        NexoMenuShortcutCardModel(
            title = "Chats",
            icon = Icons.AutoMirrored.Filled.Chat,
            tint = Color(0xFF0084FF),
            badge = formatNexoUnreadBadgeCount(messageUnreadCount),
            onClick = { onSelectTab(NexoTab.Messages) }
        )
    )

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
    ) {
        // Brand & Quick Search Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexo_logo),
                    contentDescription = "NEXO",
                    modifier = Modifier
                        .width(120.dp)
                        .height(34.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenGlobalSearch) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Discover NEXO",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            // Profile shortcut card (Facebook Menu style)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(NexoTab.Profile) },
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Profile",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "View your profile, albums & timeline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "ALL SHORTCUTS",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )

        // Facebook-style 2-column Shortcut Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shortcuts.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { card ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = card.onClick),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = card.icon,
                                        contentDescription = null,
                                        tint = card.tint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    card.badge?.let { badgeLabel ->
                                        Badge { Text(badgeLabel) }
                                    }
                                }
                                Text(
                                    text = card.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        NexoDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))

        if (NexoDrawerSecondaryDestinations.contains(NexoTab.Notifications)) {
            NavigationDrawerItem(
                label = { Text("Notifications") },
                selected = selectedTab == NexoTab.Notifications,
                icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                badge = {
                    formatNexoUnreadBadgeCount(notificationUnreadCount)?.let { badgeLabel ->
                        Badge { Text(badgeLabel) }
                    }
                },
                onClick = { onSelectTab(NexoTab.Notifications) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        if (NexoDrawerSecondaryDestinations.contains(NexoTab.Settings)) {
            NavigationDrawerItem(
                label = { Text("Settings & privacy") },
                selected = selectedTab == NexoTab.Settings,
                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                onClick = { onSelectTab(NexoTab.Settings) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        NexoDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        Text(
            text = "APPEARANCE",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NexoThemeMode.entries.forEach { mode ->
                val modeIcon = when (mode) {
                    NexoThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
                    NexoThemeMode.LIGHT -> Icons.Default.LightMode
                    NexoThemeMode.DARK -> Icons.Default.DarkMode
                }
                FilterChip(
                    selected = themeMode == mode,
                    onClick = { onSelectThemeMode(mode) },
                    leadingIcon = {
                        Icon(modeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
