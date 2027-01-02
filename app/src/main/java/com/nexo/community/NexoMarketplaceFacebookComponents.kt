package com.nexo.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val FbMarketplaceBlue = Color(0xFF0866FF)

private fun isDarkColorScheme(color: Color): Boolean = color.red < 0.35f

internal fun marketplaceCategoryIcon(category: String): ImageVector = when (category) {
    "Vehicles", "Auto Parts" -> Icons.Default.DirectionsCar
    "Rentals", "Housing for Sale", "Home Improvement" -> Icons.Default.HomeWork
    "Womenswear", "Menswear", "Fashion" -> Icons.Default.Checkroom
    "Furniture", "Home" -> Icons.Default.Weekend
    "Electronics" -> Icons.Default.Headphones
    "Antiques & Collectibles" -> Icons.Default.AutoAwesome
    "Arts & Crafts" -> Icons.Default.Palette
    "Baby", "Kidswear & Baby" -> Icons.Default.ChildCare
    "Books, Movies & Music" -> Icons.Default.MenuBook
    "Free" -> Icons.Default.LocalOffer
    "Garage Sale", "Miscellaneous" -> Icons.Default.Inventory2
    "Health & Beauty" -> Icons.Default.Spa
    "Home & Kitchen" -> Icons.Default.Kitchen
    "Jewelry & Watches" -> Icons.Default.Star
    "Jobs" -> Icons.Default.WorkOutline
    "Luggage & Bags" -> Icons.Default.Luggage
    "Musical Instruments" -> Icons.Default.MusicNote
    "Patio & Garden" -> Icons.Default.Yard
    "Pet Supplies" -> Icons.Default.Pets
    "Sporting Goods" -> Icons.Default.SportsBasketball
    "Toys & Games" -> Icons.Default.SportsEsports
    else -> Icons.Default.ShoppingBag
}

@Composable
internal fun NexoFacebookMarketplaceHeaderBar(
    title: String,
    menuExpanded: Boolean,
    onMenuExpandChange: (Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMoreOptions: () -> Unit
) {
    val isDark = isDarkColorScheme(MaterialTheme.colorScheme.background)
    val circleBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFE4E6EB)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Surface(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenSearch),
            shape = CircleShape,
            color = circleBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search Marketplace",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Box {
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { onMenuExpandChange(true) },
                shape = CircleShape,
                color = circleBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Marketplace options",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text("Inbox") },
                    leadingIcon = { Icon(Icons.Default.Inbox, contentDescription = null) },
                    onClick = {
                        onMenuExpandChange(false)
                        onOpenInbox()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Saved") },
                    leadingIcon = { Icon(Icons.Default.BookmarkBorder, contentDescription = null) },
                    onClick = {
                        onMenuExpandChange(false)
                        onOpenSaved()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Recents") },
                    leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                    onClick = {
                        onMenuExpandChange(false)
                        onOpenRecents()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Marketplace profile") },
                    leadingIcon = { Icon(Icons.Default.PersonOutline, contentDescription = null) },
                    onClick = {
                        onMenuExpandChange(false)
                        onOpenProfile()
                    }
                )
                DropdownMenuItem(
                    text = { Text("More options") },
                    leadingIcon = { Icon(Icons.Default.MoreHoriz, contentDescription = null) },
                    onClick = {
                        onMenuExpandChange(false)
                        onOpenMoreOptions()
                    }
                )
            }
        }
    }
}

@Composable
internal fun NexoFacebookMarketplaceTabRow(
    selectedTab: NexoMarketplaceBrowseTab,
    userLocation: String,
    onSelectSell: () -> Unit,
    onSelectExplore: () -> Unit,
    onSelectLocal: () -> Unit,
    onSelectMore: () -> Unit,
    onOpenLocation: () -> Unit
) {
    val isDark = isDarkColorScheme(MaterialTheme.colorScheme.background)
    val selectedBg = if (isDark) Color(0xFF1E3A5F) else Color(0xFFE7F3FF)
    val selectedFg = if (isDark) Color(0xFF60A5FA) else FbMarketplaceBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MarketplacePillChip(
                label = "Sell",
                selected = false,
                selectedBg = selectedBg,
                selectedFg = selectedFg,
                onClick = onSelectSell
            )
            MarketplacePillChip(
                label = "Explore",
                selected = selectedTab == NexoMarketplaceBrowseTab.EXPLORE,
                selectedBg = selectedBg,
                selectedFg = selectedFg,
                onClick = onSelectExplore
            )
            MarketplacePillChip(
                label = "Local",
                selected = selectedTab == NexoMarketplaceBrowseTab.LOCAL,
                selectedBg = selectedBg,
                selectedFg = selectedFg,
                onClick = onSelectLocal
            )
            MarketplacePillChip(
                label = "More",
                selected = selectedTab == NexoMarketplaceBrowseTab.MORE,
                selectedBg = selectedBg,
                selectedFg = selectedFg,
                trailingChevron = true,
                onClick = onSelectMore
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        )

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenLocation)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Set Marketplace location",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
            if (userLocation.isNotBlank()) {
                Text(
                    text = userLocation,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(64.dp)
                )
            }
        }
    }
}

@Composable
private fun MarketplacePillChip(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    trailingChevron: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) selectedBg else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) selectedFg else MaterialTheme.colorScheme.onSurface
            )
            if (trailingChevron) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (selected) selectedFg else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun NexoFacebookMarketplaceNewForYouStrip(
    onMoreClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "New for you",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onMoreClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE0F2FE)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = FbMarketplaceBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "Browse top picks near you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onMoreClick, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "New picks options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun NexoFacebookLocalListingsBanner(
    onDismiss: () -> Unit
) {
    val isDark = isDarkColorScheme(MaterialTheme.colorScheme.background)
    val cardColor = if (isDark) Color(0xFF242526) else Color(0xFFF7F8FA)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = cardColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = FbMarketplaceBlue,
                    modifier = Modifier.size(22.dp).padding(top = 2.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Local listings live here",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Only see listings in your area. To set a custom radius, tap Distance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss local banner",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(40.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FbMarketplaceBlue,
                    contentColor = Color.White
                )
            ) {
                Text("Got it", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun NexoFacebookListedNearYouHeader(
    userLocation: String,
    distanceKm: Int,
    onOpenDistance: () -> Unit
) {
    val locationSubtitle = buildString {
        if (userLocation.isNotBlank()) {
            append(userLocation)
            if (distanceKm > 0) append(" · ")
        }
        if (distanceKm > 0) append("${distanceKm} km")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Listed near you",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (locationSubtitle.isNotBlank()) {
                Text(
                    text = locationSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenDistance)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = null,
                tint = FbMarketplaceBlue,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Distance",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = FbMarketplaceBlue
            )
        }
    }
}

@Composable
internal fun NexoFacebookMarketplaceProductTile(
    listing: NexoMarketplaceListing,
    coverUrl: String?,
    isSaved: Boolean,
    showNearbyBadge: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit
) {
    val priceText = formatMarketplacePrice(listing.price, listing.currency)
    val compareAtText = formatMarketplaceCompareAtPrice(listing)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val subtleColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = listing.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = marketplaceCategoryIcon(listing.category),
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = subtleColor.copy(alpha = 0.65f)
                )
            }

            if (listing.status != "active") {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = marketplaceStatusBadgeLabel(listing.status),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (showNearbyBadge) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = "Nearby",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF1C1E21),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(30.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f)
            ) {
                IconButton(onClick = onToggleSave, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isSaved) "Remove from saved listings" else "Save listing",
                        tint = if (isSaved) Color(0xFFF43F5E) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = onSurface)) {
                    append(priceText)
                }
                if (compareAtText != null) {
                    append(" ")
                    withStyle(
                        SpanStyle(
                            color = subtleColor,
                            textDecoration = TextDecoration.LineThrough
                        )
                    ) {
                        append(compareAtText)
                    }
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = onSurface)) {
                    append(" · ")
                    append(listing.title)
                }
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
internal fun NexoFacebookMarketplaceSellingScreen(
    currentUserId: String?,
    myProfile: NexoProfile?,
    myListings: List<NexoMarketplaceListing>,
    imageUrls: Map<String, List<String>>,
    unreadChatCount: Int,
    busyListingId: String?,
    isPublishing: Boolean,
    showYourListingsOnlyInitially: Boolean = false,
    onBack: () -> Unit,
    onCreateListing: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenListingDetail: (NexoMarketplaceListing) -> Unit,
    onEditListing: (NexoMarketplaceListing) -> Unit,
    onManagePhotos: (NexoMarketplaceListing) -> Unit,
    onUpdateListingStatus: (NexoMarketplaceListing, String) -> Unit,
    onRemoveListing: (NexoMarketplaceListing) -> Unit
) {
    val isDark = isDarkColorScheme(MaterialTheme.colorScheme.background)
    val pillBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFE4E6EB)
    var selectedSection by remember(showYourListingsOnlyInitially) {
        mutableStateOf(if (showYourListingsOnlyInitially) "Your listings" else "Overview")
    }
    var showCreateHint by remember { mutableStateOf(true) }

    val activeCount = myListings.count { it.status == "active" }
    val pendingOrSoldCount = myListings.count { it.status == "reserved" || it.status == "sold" }
    val soldCount = myListings.count { it.status == "sold" }
    val totalPhotosCount = imageUrls.values.sumOf { it.size }
    val myDisplayName = listOfNotNull(myProfile?.firstName, myProfile?.lastName)
        .joinToString(" ").ifBlank { myProfile?.username ?: "You" }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Selling Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Marketplace")
            }
            Text(
                text = "Selling",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(onClick = onCreateListing) {
                Icon(Icons.Default.Add, contentDescription = "Create listing")
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
            NexoMessengerMemberAvatar(
                userId = currentUserId,
                displayName = myDisplayName,
                rawPhotoPath = myProfile?.profilePhotoUrl,
                size = 32.dp
            )
            Spacer(Modifier.width(6.dp))
        }

        // Selling Quick Navigation Pills
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                SellingTopPill(label = "Inbox", bg = pillBg, onClick = onOpenInbox)
            }
            item {
                SellingTopPill(
                    label = "Your listings",
                    bg = if (selectedSection == "Your listings") Color(0xFFE7F3FF) else pillBg,
                    textColor = if (selectedSection == "Your listings") FbMarketplaceBlue else MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        selectedSection = if (selectedSection == "Your listings") "Overview" else "Your listings"
                    }
                )
            }
            item {
                SellingTopPill(
                    label = "Announcements",
                    bg = pillBg,
                    onClick = { selectedSection = "Announcements" }
                )
            }
            item {
                SellingTopPill(
                    label = "Insights",
                    bg = if (selectedSection == "Overview") Color(0xFFE7F3FF) else pillBg,
                    textColor = if (selectedSection == "Overview") FbMarketplaceBlue else MaterialTheme.colorScheme.onSurface,
                    onClick = { selectedSection = "Overview" }
                )
            }
            item {
                SellingTopPill(label = "Notifications", bg = pillBg, onClick = onOpenNotifications)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Avatar + Primary "+ Create listing" CTA
            item(key = "create_cta") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexoMessengerMemberAvatar(
                        userId = currentUserId,
                        displayName = myDisplayName,
                        rawPhotoPath = myProfile?.profilePhotoUrl,
                        size = 40.dp
                    )
                    Button(
                        onClick = onCreateListing,
                        enabled = !isPublishing,
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FbMarketplaceBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create listing", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (showCreateHint) {
                item(key = "create_tooltip") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCreateHint = false },
                        shape = RoundedCornerShape(10.dp),
                        color = FbMarketplaceBlue
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tap here to list items, vehicles, homes or jobs",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss tip",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (selectedSection == "Announcements") {
                item(key = "selling_announcements") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Marketplace tips & status", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Listings with clear photos, prices, and neighborhood details appear in Explore and Local searches right away.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (selectedSection != "Your listings") {
                item(key = "selling_overview_title") {
                    Text(
                        text = "Overview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                item(key = "selling_overview_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = unreadChatCount.toString(),
                                label = "Chats to answer",
                                icon = Icons.Default.ChatBubbleOutline,
                                onClick = onOpenInbox
                            )
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = activeCount.toString(),
                                label = "Active listings",
                                icon = Icons.Default.LocalOffer,
                                onClick = { selectedSection = "Your listings" }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = pendingOrSoldCount.toString(),
                                label = "Pending & sold",
                                icon = Icons.Default.ArrowUpward,
                                onClick = { selectedSection = "Your listings" }
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                item(key = "selling_performance_title") {
                    Text(
                        text = "Performance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                item(key = "selling_performance_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = myListings.size.toString(),
                                label = "Total listings",
                                subLabel = "All listings",
                                icon = null,
                                onClick = { selectedSection = "Your listings" }
                            )
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = "$soldCount ★",
                                label = "Completed sales",
                                subLabel = if (soldCount == 0) "Active seller" else "$soldCount marked sold",
                                icon = null,
                                onClick = { selectedSection = "Your listings" }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SellingStatCard(
                                modifier = Modifier.weight(1f),
                                value = totalPhotosCount.toString(),
                                label = "Uploaded photos",
                                subLabel = "Across your listings",
                                icon = null,
                                onClick = { selectedSection = "Your listings" }
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item(key = "your_listings_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your listings (${myListings.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (myListings.isEmpty()) {
                item(key = "empty_seller_listings") {
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = FbMarketplaceBlue)
                            Text("You haven't listed anything yet", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Create your first Marketplace listing to reach local buyers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(myListings, key = { it.id }) { listing ->
                    MarketplaceOwnerListingCard(
                        listing = listing,
                        coverUrl = imageUrls[listing.id]?.firstOrNull(),
                        busy = busyListingId != null,
                        onOpenDetail = { onOpenListingDetail(listing) },
                        onEdit = { onEditListing(listing) },
                        onManagePhotos = { onManagePhotos(listing) },
                        onUpdateStatus = { nextStatus -> onUpdateListingStatus(listing, nextStatus) },
                        onRemove = { onRemoveListing(listing) }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SellingTopPill(
    label: String,
    bg: Color,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SellingStatCard(
    modifier: Modifier,
    value: String,
    label: String,
    subLabel: String? = null,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun NexoFacebookMarketplaceSearchCategoriesScreen(
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    listings: List<NexoMarketplaceListing>,
    imageUrls: Map<String, List<String>>,
    savedIds: Set<String>,
    userLocation: String,
    loading: Boolean,
    selectedPriceFilter: NexoMarketplacePriceFilter,
    selectedSortOrder: NexoMarketplaceSortOrder,
    onSelectPriceFilter: (NexoMarketplacePriceFilter) -> Unit,
    onSelectSortOrder: (NexoMarketplaceSortOrder) -> Unit,
    onBack: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenBuySellGroups: () -> Unit,
    onOpenSaleEvents: () -> Unit,
    onOpenSavedItems: () -> Unit,
    onOpenListing: (NexoMarketplaceListing) -> Unit,
    onToggleSave: (NexoMarketplaceListing) -> Unit
) {
    val isDark = isDarkColorScheme(MaterialTheme.colorScheme.background)
    val pillBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFF0F2F5)
    val iconCircleBg = if (isDark) Color(0xFF2B2D31) else Color(0xFFE4E6EB)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search Bar Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Marketplace")
            }

            Surface(
                modifier = Modifier.weight(1f).height(42.dp),
                shape = RoundedCornerShape(21.dp),
                color = pillBg
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "What do you want to buy?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { onQueryChange(it.take(100)) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            ),
                            cursorBrush = SolidColor(FbMarketplaceBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
        }

        if (searchQuery.isNotBlank()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(NexoMarketplacePriceFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedPriceFilter == filter,
                        onClick = { onSelectPriceFilter(filter) },
                        label = { Text(filter.label) }
                    )
                }
                items(NexoMarketplaceSortOrder.entries) { sort ->
                    FilterChip(
                        selected = selectedSortOrder == sort,
                        onClick = { onSelectSortOrder(sort) },
                        label = { Text(sort.label) }
                    )
                }
            }

            if (loading) {
                NexoLoadingState(message = "Loading listings…", modifier = Modifier.weight(1f))
            } else if (listings.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No Marketplace listings match \"$searchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(listings, key = { it.id }) { listing ->
                        NexoFacebookMarketplaceProductTile(
                            listing = listing,
                            coverUrl = imageUrls[listing.id]?.firstOrNull(),
                            isSaved = listing.id in savedIds,
                            showNearbyBadge = isMarketplaceListingNearby(listing.locationText, userLocation),
                            onClick = { onOpenListing(listing) },
                            onToggleSave = { onToggleSave(listing) }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item(key = "shortcut_groups") {
                    MarketplaceCategoryRow(
                        icon = Icons.Default.Groups,
                        label = "Buy & sell groups",
                        circleBg = iconCircleBg,
                        onClick = onOpenBuySellGroups
                    )
                }
                item(key = "shortcut_events") {
                    MarketplaceCategoryRow(
                        icon = Icons.Default.Event,
                        label = "Sale events",
                        circleBg = iconCircleBg,
                        onClick = onOpenSaleEvents
                    )
                }
                item(key = "shortcut_saved") {
                    MarketplaceCategoryRow(
                        icon = Icons.Default.Bookmark,
                        label = "Saved items",
                        circleBg = iconCircleBg,
                        onClick = onOpenSavedItems
                    )
                }
                item(key = "top_categories_header") {
                    Text(
                        text = "Top categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
                items(NEXO_MARKETPLACE_TOP_CATEGORIES, key = { "top_$it" }) { cat ->
                    MarketplaceCategoryRow(
                        icon = marketplaceCategoryIcon(cat),
                        label = cat,
                        circleBg = iconCircleBg,
                        onClick = { onSelectCategory(cat) }
                    )
                }
                item(key = "all_categories_header") {
                    Text(
                        text = "All categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
                items(NEXO_MARKETPLACE_ALL_CATEGORIES, key = { "all_$it" }) { cat ->
                    MarketplaceCategoryRow(
                        icon = marketplaceCategoryIcon(cat),
                        label = cat,
                        circleBg = iconCircleBg,
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketplaceCategoryRow(
    icon: ImageVector,
    label: String,
    circleBg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(circleBg),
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
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun NexoFacebookMarketplaceYouScreen(
    userLocation: String,
    activeCount: Int,
    savedCount: Int,
    recentCount: Int,
    onBack: () -> Unit,
    onOpenYourListings: () -> Unit,
    onCreateListing: () -> Unit,
    onOpenSellingHub: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenLocation: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Marketplace")
            }
            Text(
                text = "You",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.width(48.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            MarketplaceYouSectionHeader("Selling")
            MarketplaceYouRow(
                icon = Icons.Default.LocalOffer,
                title = "Your listings",
                subtitle = "$activeCount active",
                onClick = onOpenYourListings
            )
            MarketplaceYouRow(
                icon = Icons.Default.FlashOn,
                title = "Quick actions",
                subtitle = "Create a new listing",
                onClick = onCreateListing
            )
            MarketplaceYouRow(
                icon = Icons.Default.AutoAwesome,
                title = "All selling activities",
                onClick = onOpenSellingHub
            )

            MarketplaceYouSectionHeader("Preferences")
            MarketplaceYouRow(
                icon = Icons.Default.Bookmark,
                title = "Saved items",
                subtitle = "$savedCount saved",
                onClick = onOpenSaved
            )
            MarketplaceYouRow(
                icon = Icons.Default.Schedule,
                title = "Recents",
                subtitle = "$recentCount viewed",
                onClick = onOpenRecents
            )

            MarketplaceYouSectionHeader("Account")
            MarketplaceYouRow(
                icon = Icons.Default.VerifiedUser,
                title = "Marketplace status",
                subtitle = "You have full access.",
                onClick = onOpenSellingHub
            )
            MarketplaceYouRow(
                icon = Icons.Default.LocationOn,
                title = "Location",
                subtitle = userLocation.ifBlank { "Tap to set your area" },
                onClick = onOpenLocation
            )
            MarketplaceYouRow(
                icon = Icons.Default.Notifications,
                title = "Notifications",
                onClick = onOpenNotifications
            )

            MarketplaceYouSectionHeader("More")
            MarketplaceYouRow(
                icon = Icons.Default.Settings,
                title = "Settings",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun MarketplaceYouSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun MarketplaceYouRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Normal
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun NexoMarketplaceLocationDistanceDialog(
    initialLocation: String,
    initialDistanceKm: Int,
    onApply: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var locationInput by remember(initialLocation) { mutableStateOf(initialLocation) }
    var distanceInput by remember(initialDistanceKm) { mutableStateOf(initialDistanceKm) }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Location & distance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexoOutlinedTextField(
                    value = locationInput,
                    onValueChange = { locationInput = it.take(120) },
                    label = { Text("City or neighborhood (optional)") },
                    placeholder = { Text("e.g. Dhaka, Chattogram") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Custom radius",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                NexoMarketplaceDistanceKm.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { distanceInput = preset.km }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = distanceInput == preset.km,
                            onClick = { distanceInput = preset.km }
                        )
                        Text(preset.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = "Apply",
                onClick = { onApply(locationInput.trim(), distanceInput) }
            )
        },
        dismissButton = {
            Row {
                if (locationInput.isNotBlank()) {
                    NexoTextButton(onClick = { onApply("", 0) }) { Text("Clear") }
                }
                NexoTextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
