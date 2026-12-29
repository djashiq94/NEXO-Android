package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

private suspend fun loadNexoPrivatePhoto(path: String?): Bitmap? {
    if (path.isNullOrBlank()) return null
    return try {
        val signedUrl = ProfileRepository.getPhotoSignedUrl(path)
        withContext(Dispatchers.IO) {
            URL(signedUrl).openConnection().apply {
                connectTimeout = 15000
                readTimeout = 15000
            }.getInputStream().use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onCreatePost: () -> Unit = {}
) {
    var profile by remember { mutableStateOf<NexoProfile?>(null) }
    var profileCounts by remember { mutableStateOf<NexoProfileCounts?>(null) }
    var privateInfo by remember { mutableStateOf<NexoPrivateInfo?>(null) }
    var profilePhoto by remember { mutableStateOf<Bitmap?>(null) }
    var coverPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedSection by rememberSaveable { mutableStateOf("posts") }

    val scope = rememberCoroutineScope()

    suspend fun loadProfile() {
        isLoading = true
        errorMessage = null
        profilePhoto = null
        coverPhoto = null
        privateInfo = null

        try {
            val loaded = ProfileRepository.loadCurrentProfile()
            profile = loaded

            // Private details are owner-only and optional; a missing row must
            // not prevent the public profile shell from loading.
            privateInfo = try {
                ProfileRepository.loadPrivateInfo()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }

            // Relationship totals are a separate owner-only RPC. A temporary
            // count failure must not prevent the member from opening their profile.
            profileCounts = try {
                ProfileRepository.loadMyProfileCounts()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }

            profilePhoto = loadNexoPrivatePhoto(loaded.profilePhotoUrl)
            coverPhoto = loadNexoPrivatePhoto(loaded.coverPhotoUrl)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            errorMessage = e.message ?: "Unable to load your profile."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadProfile()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = NexoSpacing.md, bottom = NexoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText(
                    "My Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Your NEXO identity and activity",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoIconActionButton(
                image = Icons.Default.Refresh,
                contentDescription = "Refresh profile",
                onClick = { scope.launch { loadProfile() } },
                enabled = !isLoading
            )
        }

        when {
            isLoading -> {
                NexoLoadingState(
                    message = "Loading your profile",
                    modifier = Modifier.height(340.dp)
                )
            }

            errorMessage != null -> {
                NexoSurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(NexoSpacing.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                    ) {
                        NexoInlineError(
                            errorMessage.orEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                        NexoPrimaryButton(
                            text = "Try again",
                            onClick = { scope.launch { loadProfile() } }
                        )
                    }
                }
            }

            profile != null -> {
                val member = profile!!
                val fullName = "${member.firstName} ${member.lastName}".trim()
                    .ifBlank { member.username }

                // Cover and overlapping profile picture follow a familiar
                // social-profile composition while keeping NEXO's own palette.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(222.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF356AE6),
                                        NexoColors.Purple,
                                        NexoColors.Teal
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverPhoto != null) {
                            Image(
                                bitmap = coverPhoto!!.asImageBitmap(),
                                contentDescription = "Your cover photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "Your NEXO world",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Add a cover photo to personalize your profile",
                                    color = Color.White.copy(alpha = .88f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 18.dp)
                            .size(126.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (profilePhoto != null) {
                            Image(
                                bitmap = profilePhoto!!.asImageBitmap(),
                                contentDescription = "Your profile picture",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                listOf(member.firstName.firstOrNull(), member.lastName.firstOrNull())
                                    .filterNotNull().joinToString("").ifBlank { "N" }.uppercase(),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                ) {
                    Spacer(Modifier.height(10.dp))
                    NexoHeadingText(
                        fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "@${member.username}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!member.bio.isNullOrBlank()) {
                        Spacer(Modifier.height(7.dp))
                        Text(member.bio.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!member.city.isNullOrBlank() || !member.hometown.isNullOrBlank()) {
                        Spacer(Modifier.height(7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Place,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                listOfNotNull(
                                    member.city?.takeIf { it.isNotBlank() },
                                    member.hometown?.takeIf { it.isNotBlank() }?.let { "From $it" }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NexoPrimaryButton(
                            text = "Edit profile",
                            onClick = onEditProfile,
                            modifier = Modifier.weight(1f),
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                        )
                        NexoOutlinedActionButton(
                            text = "Create post",
                            onClick = onCreatePost,
                            modifier = Modifier.weight(1f),
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 15.dp, horizontal = NexoSpacing.xs),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileStatistic(
                                value = profileCounts?.friendsCount,
                                label = "Friends",
                                onClick = onOpenFriends
                            )
                            ProfileStatistic(
                                value = profileCounts?.followersCount,
                                label = "Followers"
                            )
                            ProfileStatistic(
                                value = profileCounts?.followingCount,
                                label = "Following"
                            )
                        }
                    }

                    NexoAdaptiveTwoPane(
                        modifier = Modifier.fillMaxWidth(),
                        primary = {
                    val profileSections = listOf(
                        "posts" to "Posts",
                        "photos" to "Photos",
                        "videos" to "Videos",
                        "reels" to "Reels",
                        "albums" to "Albums",
                        "friends" to "Friends",
                        "featured" to "Featured",
                        "marketplace" to "Marketplace",
                        "about" to "About"
                    )
                    ScrollableTabRow(
                        selectedTabIndex = profileSections.indexOfFirst { it.first == selectedSection }.coerceAtLeast(0),
                        edgePadding = 0.dp
                    ) {
                        profileSections.forEach { (section, label) ->
                            Tab(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                text = { Text(label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    when (selectedSection) {
                        "posts" -> NexoProfileTimeline(
                            memberUserId = member.id,
                            isOwnProfile = true
                        )
                        "photos" -> NexoProfileMediaGallery(
                            memberUserId = member.id,
                            isOwnProfile = true,
                            mediaTypeFilter = "image"
                        )
                        "videos" -> NexoProfileMediaGallery(
                            memberUserId = member.id,
                            isOwnProfile = true,
                            mediaTypeFilter = "video"
                        )
                        "reels" -> NexoProfileReelsSection(
                            memberUserId = member.id,
                            isOwnProfile = true
                        )
                        "albums" -> NexoProfileAlbumsScreen(
                            memberUserId = member.id,
                            isOwnProfile = true
                        )
                        "featured" -> NexoProfileFeaturedSection(
                            memberUserId = member.id,
                            isOwnProfile = true
                        )
                        "marketplace" -> NexoProfileMarketplaceSection(member.id)
                        "friends" -> NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                            ) {
                                NexoHeadingText(
                                    "Your friends",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "See the people you have connected with on NEXO. Your friend-list privacy settings control who else can view this list.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfileStatistic(profileCounts?.friendsCount, "Friends", onOpenFriends)
                                    ProfileStatistic(profileCounts?.followersCount, "Followers")
                                    ProfileStatistic(profileCounts?.followingCount, "Following")
                                }
                                NexoPrimaryButton(
                                    text = "Open friends list",
                                    onClick = onOpenFriends,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        else -> NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                NexoHeadingText(
                                    "About you",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OwnProfileDetail("NEXO Member ID", member.memberId.toString())
                                OwnProfileDetail(
                                    "Bio",
                                    member.bio?.takeIf { it.isNotBlank() } ?: "No bio added yet"
                                )
                                OwnProfileDetail(
                                    "Current city",
                                    member.city?.takeIf { it.isNotBlank() } ?: "Not added"
                                )
                                OwnProfileDetail(
                                    "Hometown",
                                    member.hometown?.takeIf { it.isNotBlank() } ?: "Not added"
                                )
                                if (privateInfo != null) {
                                    OwnProfileDetail(
                                        "Date of birth",
                                        privateInfo?.dateOfBirth?.takeIf { it.isNotBlank() } ?: "Not added"
                                    )
                                    OwnProfileDetail(
                                        "Gender",
                                        privateInfo?.gender?.takeIf { it.isNotBlank() } ?: "Not added"
                                    )
                                    OwnProfileDetail(
                                        "Education",
                                        privateInfo?.education?.takeIf { it.isNotBlank() } ?: "Not added"
                                    )
                                    OwnProfileDetail(
                                        "Workplace",
                                        privateInfo?.workplace?.takeIf { it.isNotBlank() } ?: "Not added"
                                    )
                                } else {
                                    Text(
                                        "Private details are temporarily unavailable.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                OwnProfileDetail(
                                    "Account status",
                                    member.accountStatus.replaceFirstChar { it.uppercase() }
                                )
                                Text(
                                    "Private details such as your date of birth and mobile number are managed separately in your profile and privacy settings.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                NexoOutlinedActionButton(
                                    text = "Edit profile information",
                                    onClick = onEditProfile,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                        },
                        secondary = {
                    NexoProfileFeaturedSection(
                        memberUserId = member.id,
                        isOwnProfile = true
                    )
                    Spacer(Modifier.height(14.dp))
                        }
                    )
                }
                Spacer(Modifier.height(NexoSpacing.xl))
            }
        }
    }
}

@Composable
private fun ProfileStatistic(
    value: Long?,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(NexoRadii.medium))
            .then(if (onClick != null) Modifier.padding(3.dp) else Modifier)
            .let { base ->
                if (onClick != null) base.then(Modifier) else base
            }
            .widthIn(min = 78.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value?.toString() ?: "—",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (onClick != null) {
            NexoTextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OwnProfileDetail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun NexoProfileMarketplaceSection(memberUserId: String) {
    var listings by remember { mutableStateOf<List<NexoMarketplaceListing>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(memberUserId) {
        try {
            listings = MarketplaceRepository.loadMyListings()
                .filter { it.sellerUserId == memberUserId && it.status != "removed" }
        } catch (e: Exception) {
            error = e.message ?: "Marketplace listings could not be loaded."
        } finally {
            loading = false
        }
    }

    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                NexoHeadingText("Marketplace", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            when {
                loading -> Text("Loading your listings…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                error != null -> NexoInlineError(error.orEmpty())
                listings.isEmpty() -> Text("No Marketplace listings yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> listings.take(6).forEach { listing ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(listing.title, fontWeight = FontWeight.SemiBold)
                            Text(listing.price?.let { "৳%.2f".format(it) } ?: "Price not specified", color = MaterialTheme.colorScheme.primary)
                        }
                        Text(listing.status.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
