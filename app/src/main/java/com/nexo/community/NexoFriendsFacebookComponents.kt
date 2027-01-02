package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.Instant

private val FbFriendsBlue = Color(0xFF1877F2)
private val FbFriendsSecondaryBg = Color(0xFFE4E6EB)
private val FbFriendsActiveGreen = Color(0xFF31A24C)
private val FbFriendsAlertRed = Color(0xFFE41E3F)

enum class NexoFriendsSubView {
    HUB,
    YOUR_FRIENDS,
    SUGGESTIONS,
    ONLINE
}

enum class NexoFriendsSortOrder(val label: String) {
    DEFAULT("Default"),
    ONLINE_FIRST("Online first"),
    NAME_ASC("Name (A–Z)"),
    NEWEST("Newest friends")
}

fun sortNexoFriends(
    friends: List<NexoFriendListMember>,
    sortOrder: NexoFriendsSortOrder,
    onlineUserIds: Set<String>
): List<NexoFriendListMember> = when (sortOrder) {
    NexoFriendsSortOrder.DEFAULT -> friends
    NexoFriendsSortOrder.ONLINE_FIRST -> friends.sortedWith(
        compareByDescending<NexoFriendListMember> { it.userId in onlineUserIds }
            .thenBy { fullDisplayName(it.firstName, it.lastName, it.username).lowercase() }
    )
    NexoFriendsSortOrder.NAME_ASC -> friends.sortedBy {
        fullDisplayName(it.firstName, it.lastName, it.username).lowercase()
    }
    NexoFriendsSortOrder.NEWEST -> friends.sortedByDescending { it.friendSince.orEmpty() }
}

fun formatFriendRequestAge(isoTimestamp: String?, nowEpochMs: Long = System.currentTimeMillis()): String {
    val raw = isoTimestamp?.trim().orEmpty()
    if (raw.isBlank()) return ""
    val instant = runCatching { Instant.parse(raw) }.getOrNull() ?: return ""
    val mins = Duration.between(instant, Instant.ofEpochMilli(nowEpochMs)).toMinutes().coerceAtLeast(0L)
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m"
        mins < 24L * 60L -> "${mins / 60L}h"
        mins < 7L * 24L * 60L -> "${mins / (24L * 60L)}d"
        else -> "${(mins / (7L * 24L * 60L)).coerceAtLeast(1L)}w"
    }
}

internal fun fullDisplayName(firstName: String?, lastName: String?, username: String?): String =
    listOfNotNull(
        firstName?.takeIf { it.isNotBlank() },
        lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { username?.takeIf { it.isNotBlank() } ?: "NEXO Member" }

/**
 * Facebook-style soft pill navigation bar for the Friends Hub:
 * [ ● N online ]  [ Suggestions ]  [ Your friends ]
 */
@Composable
fun NexoFriendsPillNavBar(
    activeView: NexoFriendsSubView,
    onlineCount: Int,
    onSelectView: (NexoFriendsSubView) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FriendsNavPill(
            label = "$onlineCount online",
            selected = activeView == NexoFriendsSubView.ONLINE,
            showGreenDot = true,
            onClick = {
                onSelectView(
                    if (activeView == NexoFriendsSubView.ONLINE) NexoFriendsSubView.HUB
                    else NexoFriendsSubView.ONLINE
                )
            }
        )
        FriendsNavPill(
            label = "Suggestions",
            selected = activeView == NexoFriendsSubView.SUGGESTIONS,
            onClick = { onSelectView(NexoFriendsSubView.SUGGESTIONS) }
        )
        FriendsNavPill(
            label = "Your friends",
            selected = activeView == NexoFriendsSubView.YOUR_FRIENDS,
            onClick = { onSelectView(NexoFriendsSubView.YOUR_FRIENDS) }
        )
    }
}

@Composable
private fun FriendsNavPill(
    label: String,
    selected: Boolean,
    showGreenDot: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (selected) {
        FbFriendsBlue.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showGreenDot) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(FbFriendsActiveGreen)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) FbFriendsBlue else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Borderless soft-grey Facebook search pill preserving testTag("friends-search").
 */
@Composable
fun NexoFriendsSearchPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("friends-search"),
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        placeholder = {
            Text(
                "Search friends",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                NexoTextButton(onClick = { onQueryChange("") }) { Text("Clear") }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

/**
 * Facebook-style section heading with optional red counter badge (e.g., "Friend requests 4") and "See all".
 */
@Composable
fun NexoFriendsSectionHeader(
    title: String,
    redBadgeCount: Int? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (redBadgeCount != null && redBadgeCount > 0) {
                Text(
                    text = redBadgeCount.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = FbFriendsAlertRed
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = FbFriendsBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Screenshot 6 Friend Request row:
 * Large 84dp circular signed avatar + bold name + age/city subtitle + vivid blue [Confirm] & grey [Delete].
 */
@Composable
fun NexoFriendRequestRowCard(
    request: NexoIncomingFriendRequest,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onConfirm: () -> Unit,
    onDelete: () -> Unit
) {
    val name = fullDisplayName(request.firstName, request.lastName, request.username)
    val age = remember(request.createdAt) { formatFriendRequestAge(request.createdAt) }
    val subtitle = listOfNotNull(
        request.city?.takeIf { it.isNotBlank() },
        request.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
        age.takeIf { it.isNotBlank() }
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = "Open $name profile",
                role = Role.Button,
                onClick = onOpenProfile
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoMessengerMemberAvatar(
            userId = request.senderUserId,
            displayName = name,
            rawPhotoPath = request.profilePhotoUrl,
            size = 82.dp,
            isGroup = false,
            presenceStatus = null
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FacebookSolidActionButton(
                    text = "Confirm",
                    primary = true,
                    enabled = !isBusy,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f)
                )
                FacebookSolidActionButton(
                    text = "Delete",
                    primary = false,
                    enabled = !isBusy,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Screenshots 6 & 8 "People you may know" row:
 * Large 84dp circular signed avatar + bold name + city/handle subtitle + vivid blue [Add friend] & grey [Remove].
 */
@Composable
fun NexoFriendSuggestionRowCard(
    member: NexoDiscoverMember,
    isRequestSent: Boolean,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onAddFriend: () -> Unit,
    onRemove: () -> Unit
) {
    val name = fullDisplayName(member.firstName, member.lastName, member.username)
    val subtitle = listOfNotNull(
        member.city?.takeIf { it.isNotBlank() },
        member.hometown?.takeIf { it.isNotBlank() && it != member.city },
        member.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
    ).take(2).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = "Open $name profile",
                role = Role.Button,
                onClick = onOpenProfile
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoMessengerMemberAvatar(
            userId = member.userId,
            displayName = name,
            rawPhotoPath = member.profilePhotoUrl,
            size = 82.dp,
            isGroup = false,
            presenceStatus = null
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FacebookSolidActionButton(
                    text = if (isRequestSent) "Request sent" else "Add friend",
                    primary = !isRequestSent,
                    enabled = !isBusy && !isRequestSent,
                    onClick = onAddFriend,
                    modifier = Modifier.weight(1f)
                )
                FacebookSolidActionButton(
                    text = "Remove",
                    primary = false,
                    enabled = !isBusy,
                    onClick = onRemove,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Screenshot 7 "Your friends" compact row:
 * 58dp circular signed avatar + real live green dot (only when online!) + bold name + handle/city + "..." menu.
 */
@Composable
fun NexoYourFriendRow(
    friend: NexoFriendListMember,
    isOnline: Boolean,
    isBusy: Boolean,
    isMessaging: Boolean,
    onOpenProfile: () -> Unit,
    onMessage: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit,
    onUnfriend: () -> Unit
) {
    val fullName = fullDisplayName(friend.firstName, friend.lastName, friend.username)
    var menuExpanded by remember { mutableStateOf(false) }
    val subtitle = buildString {
        if (isOnline) append("Active now")
        friend.city?.takeIf { it.isNotBlank() }?.let {
            if (isNotEmpty()) append(" · ")
            append(it)
        }
        friend.username?.takeIf { it.isNotBlank() }?.let {
            if (isNotEmpty()) append(" · ")
            append("@$it")
        }
    }.ifBlank { "Friends on NEXO" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = "Open $fullName profile",
                role = Role.Button,
                onClick = onOpenProfile
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NexoMessengerMemberAvatar(
            userId = friend.userId,
            displayName = fullName,
            rawPhotoPath = friend.profilePhotoUrl,
            size = 58.dp,
            isGroup = false,
            presenceStatus = if (isOnline) NexoPresenceVisualStatus.ACTIVE else null,
            ringBackgroundColor = MaterialTheme.colorScheme.background
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = fullName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isOnline) FbFriendsActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                enabled = !isBusy && !isMessaging
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "Options for $fullName",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Message $fullName") },
                    onClick = { menuExpanded = false; onMessage() }
                )
                DropdownMenuItem(
                    text = { Text("View profile") },
                    onClick = { menuExpanded = false; onOpenProfile() }
                )
                DropdownMenuItem(
                    text = { Text(if (friend.isFollowing) "Unfollow" else "Follow") },
                    onClick = {
                        menuExpanded = false
                        if (friend.isFollowing) onUnfollow() else onFollow()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Unfriend", color = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; onUnfriend() }
                )
            }
        }
    }
}

@Composable
private fun FacebookSolidActionButton(
    text: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        primary && enabled -> FbFriendsBlue
        primary -> FbFriendsBlue.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
    }
    val fgColor = when {
        primary -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
