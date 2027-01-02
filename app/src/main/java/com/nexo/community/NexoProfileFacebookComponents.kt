package com.nexo.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val FbProfileBlue = Color(0xFF0866FF)
private val FbProfileBlueSoft = Color(0xFFE7F3FF)
private val FbProfileBlueSoftDark = Color(0xFF263951)
private val FbProfileOnlineGreen = Color(0xFF31A24C)
private val FbProfileGalleryGreen = Color(0xFF45BD62)
private val FbProfileReelPink = Color(0xFFF3425F)
private val FbProfileLiveRed = Color(0xFFFA383E)

@Composable
fun NexoFacebookProfileCoverHero(
    profile: NexoProfile?,
    userId: String?,
    displayName: String,
    activeNote: NexoProfileNote?,
    preferences: NexoProfilePreferences,
    onOpenDrawer: () -> Unit,
    onOpenFeed: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenProfileSettings: () -> Unit,
    onEditCoverPhoto: () -> Unit,
    onEditProfilePhoto: () -> Unit,
    onEditNote: () -> Unit,
    onOpenAccountSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceBg = MaterialTheme.colorScheme.surface
    val resolvedCoverUrl = rememberResolvedProfilePhotoUrl(userId, profile?.coverPhotoUrl)
    val hasActiveNote = remember(activeNote) { isProfileNoteActive(activeNote) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(surfaceBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
        ) {
            // 1. Cover photo banner (top 228dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1D4ED8),
                                Color(0xFF2563EB),
                                Color(0xFF0F172A)
                            )
                        )
                    )
                    .clickable(
                        onClickLabel = "Edit cover photo",
                        role = Role.Button,
                        onClick = onEditCoverPhoto
                    )
            ) {
                if (!resolvedCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = resolvedCoverUrl,
                        contentDescription = "Cover photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Subtle top scrim for crisp translucent header contrast
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.52f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Translucent top overlay header: ≡  |  For you  |  Discover  |  •••
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroFrostedIconButton(
                        icon = Icons.Default.Menu,
                        contentDescription = "Open menu",
                        onClick = onOpenDrawer
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.42f),
                        shape = CircleShape,
                        modifier = Modifier.clickable(
                            onClickLabel = "Open For you feed",
                            role = Role.Button,
                            onClick = onOpenFeed
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DynamicFeed,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "For you",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        color = Color.Black.copy(alpha = 0.42f),
                        shape = CircleShape,
                        modifier = Modifier.clickable(
                            onClickLabel = "Discover",
                            role = Role.Button,
                            onClick = onOpenDiscover
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Discover",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HeroFrostedIconButton(
                        icon = Icons.Default.MoreHoriz,
                        contentDescription = "Profile settings",
                        onClick = onOpenProfileSettings
                    )
                }

                // Cover camera button bottom-right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 12.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(2.dp, surfaceBg, CircleShape)
                        .clickable(
                            onClickLabel = "Edit cover photo",
                            role = Role.Button,
                            onClick = onEditCoverPhoto
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Edit cover photo",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 2. Overlapping circular profile avatar bottom-left
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp)
                    .size(122.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(118.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(surfaceBg)
                        .padding(4.dp)
                        .clickable(
                            onClickLabel = "Edit profile picture",
                            role = Role.Button,
                            onClick = onEditProfilePhoto
                        )
                ) {
                    NexoMessengerMemberAvatar(
                        userId = userId,
                        displayName = displayName,
                        rawPhotoPath = profile?.profilePhotoUrl,
                        size = 110.dp,
                        isGroup = false,
                        presenceStatus = null,
                        ringBackgroundColor = surfaceBg
                    )
                }

                // Avatar camera icon badge bottom-right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(2.dp, surfaceBg, CircleShape)
                        .clickable(
                            onClickLabel = "Edit profile picture",
                            role = Role.Button,
                            onClick = onEditProfilePhoto
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Edit profile picture",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 3. Floating 24h Note bubble overlapping above avatar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 94.dp, bottom = 92.dp, end = 16.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .widthIn(max = 210.dp)
                        .clickable(
                            onClickLabel = if (hasActiveNote) "Edit profile note" else "Add profile note",
                            role = Role.Button,
                            onClick = onEditNote
                        )
                ) {
                    Text(
                        text = if (hasActiveNote) {
                            activeNote?.noteText.orEmpty()
                        } else {
                            "Share a thought..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (hasActiveNote) FontWeight.Medium else FontWeight.Normal,
                        color = if (hasActiveNote) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(start = 18.dp, top = 2.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                )
            }
        }

        // 4. Name + Verified badge + [⌄] account switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NexoHeadingText(
                    text = displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (preferences.verifiedBadgeVisible) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Verified profile",
                        tint = FbProfileBlue,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            onClickLabel = "Switch account",
                            role = Role.Button,
                            onClick = onOpenAccountSwitcher
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Switch account",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            profile?.username?.takeIf { it.isNotBlank() }?.let { handle ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "@$handle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (preferences.proModeEnabled) {
                        Surface(
                            color = if (isSystemInDarkTheme()) FbProfileBlueSoftDark else FbProfileBlueSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Professional mode",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSystemInDarkTheme()) NexoColors.BrandBlueDark else FbProfileBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroFrostedIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.42f),
        shape = CircleShape,
        modifier = Modifier
            .size(38.dp)
            .clickable(
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun NexoFacebookProfileIdentitySection(
    profile: NexoProfile?,
    privateInfo: NexoPrivateInfo?,
    counts: NexoProfileCounts,
    experienceItems: List<NexoProfileExperienceItem>,
    friends: List<NexoFriendListMember>,
    onOpenFriends: () -> Unit,
    onOpenFollowersDialog: () -> Unit,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceBg = MaterialTheme.colorScheme.surface
    val experienceEntries = remember(experienceItems, privateInfo?.workplace, privateInfo?.education) {
        buildProfileExperienceInlineEntries(
            experienceItems = experienceItems,
            legacyWorkplace = privateInfo?.workplace,
            legacyEducation = privateInfo?.education
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(surfaceBg)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Followers · Following stats row
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(formatCompactProfileCount(counts.followersCount))
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" followers")
                }
                append("  ·  ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(formatCompactProfileCount(counts.followingCount))
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(" following")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.clickable(
                onClickLabel = "Open friends and followers",
                role = Role.Button,
                onClick = onOpenFollowersDialog
            )
        )

        // Bio
        val bioText = profile?.bio?.trim().orEmpty()
        if (bioText.isNotBlank()) {
            Text(
                text = bioText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Text(
                text = "Add a bio to tell your story",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(
                    onClickLabel = "Edit bio",
                    role = Role.Button,
                    onClick = onEditProfile
                )
            )
        }

        // Inline Work / Education summary icons
        experienceEntries.take(2).forEach { (type, org) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (type == "education") Icons.Default.School else Icons.Default.Work,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = buildAnnotatedString {
                        append(if (type == "education") "Studied at " else "Works at ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append(org)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Overlapping friend avatars + count row
        if (friends.isNotEmpty() || counts.friendsCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        onClickLabel = "See friends",
                        role = Role.Button,
                        onClick = onOpenFriends
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val previewFriends = friends.take(3)
                if (previewFriends.isNotEmpty()) {
                    Box(modifier = Modifier.width((24 + (previewFriends.size - 1) * 16).dp).height(26.dp)) {
                        previewFriends.forEachIndexed { idx, friend ->
                            Box(
                                modifier = Modifier
                                    .offset(x = (idx * 16).dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(surfaceBg)
                                    .padding(1.5.dp)
                            ) {
                                NexoMessengerMemberAvatar(
                                    userId = friend.userId,
                                    displayName = fullDisplayName(friend.firstName, friend.lastName, friend.username),
                                    rawPhotoPath = friend.profilePhotoUrl,
                                    size = 23.dp,
                                    isGroup = false,
                                    presenceStatus = null,
                                    ringBackgroundColor = surfaceBg
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "${formatCompactProfileCount(counts.friendsCount)} friends",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun NexoFacebookProfileActionButtons(
    preferences: NexoProfilePreferences,
    onOpenDashboard: () -> Unit,
    onClickCustomAction: () -> Unit,
    onAddToStory: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenProfileSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actionMode = remember(preferences) { resolvePrimaryProfileActionMode(preferences) }
    val dark = isSystemInDarkTheme()
    val secondaryBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val secondaryFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (actionMode) {
            "dashboard" -> {
                NexoPrimaryButton(
                    text = "Dashboard",
                    onClick = onOpenDashboard,
                    containerColor = FbProfileBlue,
                    contentColor = Color.White,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                )
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable(
                            onClickLabel = "Add to story",
                            role = Role.Button,
                            onClick = onAddToStory
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add to story",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .clickable(
                            onClickLabel = "Edit profile",
                            role = Role.Button,
                            onClick = onEditProfile
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            "action_button" -> {
                NexoPrimaryButton(
                    text = preferences.actionButtonLabel.ifBlank { "Visit link" },
                    onClick = onClickCustomAction,
                    containerColor = FbProfileBlue,
                    contentColor = Color.White,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                )
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable(
                            onClickLabel = "Add to story",
                            role = Role.Button,
                            onClick = onAddToStory
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add to story",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .size(width = 46.dp, height = 40.dp)
                        .clickable(
                            onClickLabel = "Profile settings",
                            role = Role.Button,
                            onClick = onOpenProfileSettings
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "Profile settings")
                    }
                }
            }

            else -> {
                NexoPrimaryButton(
                    text = "Add to story",
                    onClick = onAddToStory,
                    containerColor = FbProfileBlue,
                    contentColor = Color.White,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                )
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable(
                            onClickLabel = "Edit profile",
                            role = Role.Button,
                            onClick = onEditProfile
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Edit profile",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = secondaryBg,
                    contentColor = secondaryFg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .size(width = 46.dp, height = 40.dp)
                        .clickable(
                            onClickLabel = "Profile settings",
                            role = Role.Button,
                            onClick = onOpenProfileSettings
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "Profile settings")
                    }
                }
            }
        }
    }
}

@Composable
fun NexoFacebookProfileTabsRow(
    selectedTab: NexoProfileSectionTab,
    onSelectTab: (NexoProfileSectionTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoProfileSectionTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val bg = when {
                    isSelected && dark -> FbProfileBlueSoftDark
                    isSelected -> FbProfileBlueSoft
                    else -> Color.Transparent
                }
                val fg = when {
                    isSelected && dark -> NexoColors.BrandBlueDark
                    isSelected -> FbProfileBlue
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = bg,
                    contentColor = fg,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .semantics { selected = isSelected }
                        .clickable(
                            onClickLabel = "Show ${tab.label} tab",
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
fun NexoFacebookProfileDetailsSection(
    profile: NexoProfile?,
    privateInfo: NexoPrivateInfo?,
    privacy: NexoProfilePrivacy?,
    links: List<NexoProfileLink>,
    experienceItems: List<NexoProfileExperienceItem>,
    onEditProfile: () -> Unit,
    onOpenSeeMoreDetails: () -> Unit,
    onOpenLink: (String) -> Unit,
    onAddOrEditLink: (NexoProfileLink?) -> Unit,
    onAddOrEditExperience: (String, NexoProfileExperienceItem?) -> Unit,
    isOwnProfile: Boolean = true,
    modifier: Modifier = Modifier
) {
    var workExpanded by remember { mutableStateOf(false) }
    var eduExpanded by remember { mutableStateOf(false) }
    val workItems = remember(experienceItems) {
        experienceItems.filter { it.entryType.equals("work", ignoreCase = true) }
    }
    val educationItems = remember(experienceItems) {
        experienceItems.filter { it.entryType.equals("education", ignoreCase = true) }
    }
    val formattedBirthday = remember(privateInfo?.dateOfBirth) {
        formatBirthdayMonthDay(privateInfo?.dateOfBirth)
    }

    val city = profile?.city?.trim().orEmpty()
    val hometown = profile?.hometown?.trim().orEmpty()
    val legacyWork = privateInfo?.workplace?.trim().orEmpty()
    val legacyEdu = privateInfo?.education?.trim().orEmpty()
    val hasPersonalDetails = city.isNotBlank() || hometown.isNotBlank() || !formattedBirthday.isNullOrBlank()
    val hasWork = workItems.isNotEmpty() || legacyWork.isNotBlank()
    val hasEdu = educationItems.isNotEmpty() || legacyEdu.isNotBlank()
    val hasAnyMemberDetails = hasPersonalDetails || links.isNotEmpty() || hasWork || hasEdu

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!isOwnProfile && !hasAnyMemberDetails) {
            Text(
                text = "Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "No additional profile details shared yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // 1. Personal details
        if (isOwnProfile || hasPersonalDetails) {
            SectionTitleWithAction(
                title = if (isOwnProfile) "Personal details" else "Details",
                actionIcon = if (isOwnProfile) Icons.Default.Edit else null,
                actionContentDescription = "Edit personal details",
                onAction = onEditProfile
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (city.isNotBlank()) {
                    ProfileDetailIconRow(
                        icon = Icons.Default.Home,
                        primary = buildAnnotatedString {
                            append("Lives in ")
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(city) }
                        }.text
                    )
                }
                if (hometown.isNotBlank()) {
                    ProfileDetailIconRow(
                        icon = Icons.Default.LocationOn,
                        primary = "From $hometown",
                        trailingIcon = if (privacy?.profileLocked == true) Icons.Default.Lock else null
                    )
                }
                if (!formattedBirthday.isNullOrBlank()) {
                    ProfileDetailIconRow(
                        icon = Icons.Default.Cake,
                        primary = "Birthday $formattedBirthday"
                    )
                }
                if (isOwnProfile && !hasPersonalDetails) {
                    Text(
                        text = "Add your city, hometown, or birthday to introduce yourself.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            onClickLabel = "See more details",
                            role = Role.Button,
                            onClick = onOpenSeeMoreDetails
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "See more details",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2. Links
        if (isOwnProfile || links.isNotEmpty()) {
            if (isOwnProfile || hasPersonalDetails) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
            SectionTitleWithAction(
                title = "Links",
                actionIcon = if (isOwnProfile) Icons.Default.Add else null,
                actionContentDescription = "Add link",
                onAction = { onAddOrEditLink(null) }
            )

            if (links.isEmpty()) {
                Text(
                    text = "Add website, LinkedIn, Instagram, or portfolio links.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            onClickLabel = "Add link",
                            role = Role.Button,
                            onClick = { onAddOrEditLink(null) }
                        )
                        .padding(vertical = 4.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    links.forEach { link ->
                        val safeUrl = validateHttpProfileUrl(link.url)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled = safeUrl != null,
                                    onClickLabel = "Open ${link.label}",
                                    role = Role.Button,
                                    onClick = { if (safeUrl != null) onOpenLink(safeUrl) }
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = link.label.ifBlank { link.platform },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (safeUrl != null) FbProfileBlue else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (isOwnProfile) "${link.platform} · ${link.visibility}" else link.platform,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isOwnProfile) {
                                IconButton(onClick = { onAddOrEditLink(link) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit ${link.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Work
        if (isOwnProfile || hasWork) {
            if (isOwnProfile || hasPersonalDetails || links.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
            SectionTitleWithAction(
                title = "Work",
                actionIcon = if (isOwnProfile) Icons.Default.Add else null,
                actionContentDescription = "Add work experience",
                onAction = { onAddOrEditExperience("work", null) }
            )

            val visibleWork = if (workExpanded) workItems else workItems.take(2)
            if (visibleWork.isEmpty()) {
                if (legacyWork.isNotBlank()) {
                    ProfileDetailIconRow(
                        icon = Icons.Default.Work,
                        primary = "Works at $legacyWork"
                    )
                } else if (isOwnProfile) {
                    Text(
                        text = "Add a workplace to show where you work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { onAddOrEditExperience("work", null) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleWork.forEach { item ->
                        ExperienceItemRow(
                            icon = Icons.Default.Work,
                            item = item,
                            showEdit = isOwnProfile,
                            onEdit = { onAddOrEditExperience("work", item) }
                        )
                    }
                    if (workItems.size > 2) {
                        Text(
                            text = if (workExpanded) "Show fewer work entries" else "See more work (${workItems.size - 2} more)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = FbProfileBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { workExpanded = !workExpanded }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 4. Education
        if (isOwnProfile || hasEdu) {
            if (isOwnProfile || hasPersonalDetails || links.isNotEmpty() || hasWork) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
            SectionTitleWithAction(
                title = "Education",
                actionIcon = if (isOwnProfile) Icons.Default.Add else null,
                actionContentDescription = "Add education",
                onAction = { onAddOrEditExperience("education", null) }
            )

            val visibleEdu = if (eduExpanded) educationItems else educationItems.take(2)
            if (visibleEdu.isEmpty()) {
                if (legacyEdu.isNotBlank()) {
                    ProfileDetailIconRow(
                        icon = Icons.Default.School,
                        primary = "Studied at $legacyEdu"
                    )
                } else if (isOwnProfile) {
                    Text(
                        text = "Add a school, college, or university.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { onAddOrEditExperience("education", null) }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleEdu.forEach { item ->
                        ExperienceItemRow(
                            icon = Icons.Default.School,
                            item = item,
                            showEdit = isOwnProfile,
                            onEdit = { onAddOrEditExperience("education", item) }
                        )
                    }
                    if (educationItems.size > 2) {
                        Text(
                            text = if (eduExpanded) "Show less education" else "See more education (${educationItems.size - 2} more)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = FbProfileBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { eduExpanded = !eduExpanded }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitleWithAction(
    title: String,
    actionIcon: ImageVector?,
    actionContentDescription: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionIcon != null) {
            IconButton(onClick = onAction, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionContentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileDetailIconRow(
    icon: ImageVector,
    primary: String,
    trailingIcon: ImageVector? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = primary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = "Locked",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun ExperienceItemRow(
    icon: ImageVector,
    item: NexoProfileExperienceItem,
    showEdit: Boolean = true,
    onEdit: () -> Unit
) {
    val headline = buildString {
        if (!item.roleOrDegree.isNullOrBlank()) {
            append(item.roleOrDegree)
            append(" at ")
        }
        append(item.organization)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp).size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val sub = buildList {
                item.subtitle?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (item.isCurrent) add("Current")
            }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showEdit) {
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit ${item.organization}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun NexoFacebookProfileFriendsStrip(
    friends: List<NexoFriendListMember>,
    totalFriendsCount: Long,
    onlineFriendIds: Set<String>,
    onOpenFriends: () -> Unit,
    onOpenMemberProfile: (String) -> Unit,
    actionLabel: String = "Find friends",
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val buttonBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val buttonFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Friends",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${formatCompactProfileCount(totalFriendsCount.coerceAtLeast(friends.size.toLong()))} friends",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = FbProfileBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        onClickLabel = actionLabel,
                        role = Role.Button,
                        onClick = onOpenFriends
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        if (friends.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(friends.take(10), key = { it.userId }) { friend ->
                    val name = fullDisplayName(friend.firstName, friend.lastName, friend.username)
                    val isOnline = friend.userId in onlineFriendIds
                    val resolvedPhoto = rememberResolvedProfilePhotoUrl(friend.userId, friend.profilePhotoUrl)

                    NexoSurfaceCard(
                        shape = RoundedCornerShape(12.dp),
                        elevation = 1.dp,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .width(114.dp)
                            .clickable(
                                onClickLabel = "Open $name profile",
                                role = Role.Button,
                                onClick = { onOpenMemberProfile(friend.userId) }
                            )
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(114.dp)
                                    .background(avatarBackgroundColorForName(friend.userId)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = computeAvatarInitials(name),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp
                                )
                                if (!resolvedPhoto.isNullOrBlank()) {
                                    AsyncImage(
                                        model = resolvedPhoto,
                                        contentDescription = name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isOnline) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                            .background(FbProfileOnlineGreen)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                friend.city?.takeIf { it.isNotBlank() }?.let { friendCity ->
                                    Text(
                                        text = friendCity,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = buttonBg,
            contentColor = buttonFg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clickable(
                    onClickLabel = "See all friends",
                    role = Role.Button,
                    onClick = onOpenFriends
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "See all friends",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun NexoFacebookProfileHighlightsStrip(
    featuredItems: List<NexoFeaturedContent>,
    onManageHighlights: () -> Unit,
    onClickFeatured: (NexoFeaturedContent) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Highlights",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Edit",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = FbProfileBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        onClickLabel = "Edit highlights",
                        role = Role.Button,
                        onClick = onManageHighlights
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "create_highlight_tile") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (dark) FbProfileBlueSoftDark else FbProfileBlueSoft,
                    modifier = Modifier
                        .size(width = 112.dp, height = 186.dp)
                        .clickable(
                            onClickLabel = "Create highlight",
                            role = Role.Button,
                            onClick = onManageHighlights
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(FbProfileBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Create highlight",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (dark) NexoColors.BrandBlueDark else FbProfileBlue,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            items(featuredItems, key = { it.featuredId ?: it.sourceId }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(width = 112.dp, height = 186.dp)
                        .clickable(
                            onClickLabel = "Open highlight ${item.title}",
                            role = Role.Button,
                            onClick = { onClickFeatured(item) }
                        )
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (!item.mediaUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = item.mediaUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center).size(32.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = when (item.itemType) {
                                    "album" -> "Album"
                                    "photo" -> "Photo"
                                    else -> "Post"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = item.title.ifBlank { "Featured" },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NexoFacebookProfileTimelineComposerBlock(
    userId: String?,
    displayName: String,
    profilePhotoUrl: String?,
    activeFilterLabel: String?,
    onCreatePost: () -> Unit,
    onCreateReel: () -> Unit,
    onGoLive: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenManagePosts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val secondaryBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val secondaryFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: "All posts" + Filters pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "All posts",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (activeFilterLabel != null) {
                    if (dark) FbProfileBlueSoftDark else FbProfileBlueSoft
                } else secondaryBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.clickable(
                    onClickLabel = "Filters",
                    role = Role.Button,
                    onClick = onOpenFilters
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = if (activeFilterLabel != null) FbProfileBlue else secondaryFg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = activeFilterLabel ?: "Filters",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeFilterLabel != null) FbProfileBlue else secondaryFg
                    )
                }
            }
        }

        // Inline Composer row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NexoMessengerMemberAvatar(
                userId = userId,
                displayName = displayName,
                rawPhotoPath = profilePhotoUrl,
                size = 40.dp,
                isGroup = false,
                presenceStatus = null,
                ringBackgroundColor = MaterialTheme.colorScheme.surface
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clickable(
                        onClickLabel = "Create a post",
                        role = Role.Button,
                        onClick = onCreatePost
                    )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "What's on your mind?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onCreatePost) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = "Add photo or video",
                    tint = FbProfileGalleryGreen
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        // Quick pills: Reel | Live
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clickable(
                        onClickLabel = "Create reel",
                        role = Role.Button,
                        onClick = onCreateReel
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = FbProfileReelPink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Reel",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clickable(
                        onClickLabel = "Go live",
                        role = Role.Button,
                        onClick = onGoLive
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = FbProfileLiveRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Live",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Manage posts tonal button
        Surface(
            color = secondaryBg,
            contentColor = secondaryFg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clickable(
                    onClickLabel = "Manage posts",
                    role = Role.Button,
                    onClick = onOpenManagePosts
                )
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Manage posts",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
