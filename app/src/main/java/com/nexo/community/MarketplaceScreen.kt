package com.nexo.community

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun MarketplaceScreen(
    onOpenMemberProfile: (String) -> Unit = {},
    onContactSeller: (sellerId: String, sellerName: String, initialDraft: String) -> Unit = { _, _, _ -> }
) {
    val scope = rememberCoroutineScope()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("For you") }
    var selectedCategory by rememberSaveable { mutableStateOf("For you") }
    var selectedPriceFilter by rememberSaveable { mutableStateOf(NexoMarketplacePriceFilter.ALL) }
    var selectedSortOrder by rememberSaveable { mutableStateOf(NexoMarketplaceSortOrder.NEWEST) }
    var listings by remember { mutableStateOf<List<NexoMarketplaceListing>>(emptyList()) }
    var savedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Other") }
    var publishing by remember { mutableStateOf(false) }
    var selectedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var imageUrls by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var sellerProfiles by remember { mutableStateOf<Map<String, NexoOtherMemberProfile>>(emptyMap()) }
    var selectedListing by remember { mutableStateOf<NexoMarketplaceListing?>(null) }
    var editingListing by remember { mutableStateOf<NexoMarketplaceListing?>(null) }
    var deleteConfirm by remember { mutableStateOf<NexoMarketplaceListing?>(null) }
    var busyListingId by remember { mutableStateOf<String?>(null) }
    var managingPhotosFor by remember { mutableStateOf<NexoMarketplaceListing?>(null) }

    val browseCategories = remember { listOf("For you") + NEXO_MARKETPLACE_CATEGORIES }
    val context = androidx.compose.ui.platform.LocalContext.current
    val currentUserId = remember { NexoSupabase.client.auth.currentUserOrNull()?.id }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        selectedPhotoUris = uris.take(5)
    }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            listings = when (selectedFilter) {
                "Saved" -> MarketplaceRepository.loadSavedListings(searchQuery, selectedCategory)
                "My listings" -> MarketplaceRepository.loadMyListings()
                else -> MarketplaceRepository.loadListings(searchQuery, selectedCategory)
            }
            savedIds = MarketplaceRepository.loadSavedListingIds()
            imageUrls = listings.associate { listing ->
                listing.id to runCatching { MarketplaceRepository.loadListingImages(listing.id) }.getOrDefault(emptyList())
            }
            sellerProfiles = listings.mapNotNull { listing ->
                runCatching { ProfileRepository.loadOtherMemberProfile(listing.sellerUserId) }.getOrNull()?.let { listing.sellerUserId to it }
            }.toMap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Marketplace listings could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(searchQuery, selectedFilter, selectedCategory) { refresh() }

    val displayedListings = remember(listings, selectedFilter, selectedPriceFilter, selectedSortOrder) {
        if (selectedFilter == "My listings") {
            listings.sortedByDescending { it.createdAt }
        } else {
            filterAndSortMarketplaceListings(listings, selectedPriceFilter, selectedSortOrder)
        }
    }

    fun sellerDisplayName(sellerUserId: String): String =
        sellerProfiles[sellerUserId]?.let { profile ->
            listOfNotNull(profile.firstName, profile.lastName).joinToString(" ").ifBlank {
                profile.username ?: "NEXO member"
            }
        } ?: "NEXO member"

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText("Marketplace", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Local buy & sell · Today's picks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoPrimaryButton(
                text = "Sell",
                onClick = {
                    error = null
                    title = ""
                    description = ""
                    price = ""
                    location = ""
                    category = "Other"
                    selectedPhotoUris = emptyList()
                    showCreate = true
                },
                loading = publishing
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("For you", "Saved", "My listings")) { item ->
                FilterChip(
                    selected = selectedFilter == item,
                    onClick = { selectedFilter = item },
                    label = { Text(item) }
                )
            }
        }

        if (selectedFilter != "My listings") {
            NexoOutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(100) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Marketplace") },
                placeholder = { Text("Search Marketplace") },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        NexoTextButton(onClick = { searchQuery = "" }) { Text("Clear") }
                    }
                }
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(browseCategories) { item ->
                    FilterChip(
                        selected = selectedCategory == item,
                        onClick = { selectedCategory = item },
                        label = { Text(item) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NexoMarketplacePriceFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedPriceFilter == filter,
                        onClick = { selectedPriceFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
                items(NexoMarketplaceSortOrder.entries) { sort ->
                    FilterChip(
                        selected = selectedSortOrder == sort,
                        onClick = { selectedSortOrder = sort },
                        label = { Text(sort.label) }
                    )
                }
            }
        }

        error?.let { NexoErrorState(message = it, onRetry = { scope.launch { refresh() } }) }

        if (loading) {
            NexoLoadingState(message = "Loading Marketplace", modifier = Modifier.weight(1f))
        } else if (displayedListings.isEmpty() && error == null) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, tonalElevation = 2.dp) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("No matching listings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (selectedFilter == "For you" && selectedPriceFilter != NexoMarketplacePriceFilter.ALL) {
                            "Try widening your price filter or search query."
                        } else {
                            "Be the first to list something for your community."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NexoTextButton(onClick = { showCreate = true }) { Text("Create a listing") }
                }
            }
        } else if (selectedFilter == "My listings") {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(displayedListings, key = { it.id }) { listing ->
                    MarketplaceOwnerListingCard(
                        listing = listing,
                        coverUrl = imageUrls[listing.id]?.firstOrNull(),
                        busy = busyListingId != null,
                        onOpenDetail = { selectedListing = listing },
                        onEdit = {
                            editingListing = listing
                            title = listing.title
                            description = listing.description.orEmpty()
                            price = listing.price?.toString().orEmpty()
                            location = listing.locationText.orEmpty()
                            category = normalizeMarketplaceCategory(listing.category)
                        },
                        onManagePhotos = { managingPhotosFor = listing },
                        onUpdateStatus = { nextStatus ->
                            scope.launch {
                                busyListingId = listing.id
                                try {
                                    MarketplaceRepository.setListingStatus(listing.id, nextStatus)
                                    refresh()
                                } catch (e: Exception) {
                                    error = e.message ?: "Listing status could not be updated."
                                } finally {
                                    busyListingId = null
                                }
                            }
                        },
                        onRemove = { deleteConfirm = listing }
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(displayedListings, key = { it.id }) { listing ->
                    val isSaved = listing.id in savedIds
                    MarketplaceGridCard(
                        listing = listing,
                        coverUrl = imageUrls[listing.id]?.firstOrNull(),
                        isSaved = isSaved,
                        onClick = { selectedListing = listing },
                        onToggleSave = {
                            scope.launch {
                                val next = !isSaved
                                try {
                                    MarketplaceRepository.setSaved(listing.id, next)
                                    savedIds = if (next) savedIds + listing.id else savedIds - listing.id
                                } catch (e: Exception) {
                                    error = e.message ?: "Saved item could not be updated."
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    selectedListing?.let { listing ->
        val sellerName = sellerDisplayName(listing.sellerUserId)
        val isOwnListing = currentUserId != null && currentUserId == listing.sellerUserId
        var inquiryDraft by remember(listing.id) { mutableStateOf(buildMarketplaceInquiryDraft(listing.title)) }
        val listingPhotos = imageUrls[listing.id].orEmpty()
        NexoAlertDialog(
            onDismissRequest = { selectedListing = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(listing.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatMarketplacePrice(listing.price, listing.currency)} · ${listing.category} · ${marketplaceStatusBadgeLabel(listing.status)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (listingPhotos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(listingPhotos) { index, url ->
                                Box(
                                    modifier = Modifier
                                        .width(220.dp)
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "${listing.title} photo ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (listingPhotos.size > 1) {
                                        Surface(
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.65f)
                                        ) {
                                            Text(
                                                "${index + 1}/${listingPhotos.size}",
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    listing.locationText?.takeIf { it.isNotBlank() }?.let { place ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.LocationOn, contentDescription = "Location", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(place, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        listing.description?.ifBlank { "No description provided." } ?: "No description provided.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            selectedListing = null
                            onOpenMemberProfile(listing.sellerUserId)
                        },
                        shape = RoundedCornerShape(10.dp),
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Seller", tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sellerName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Tap to view seller profile", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (!isOwnListing) {
                        NexoOutlinedTextField(
                            value = inquiryDraft,
                            onValueChange = { inquiryDraft = it.take(300) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Send seller a message") },
                            maxLines = 3
                        )
                    }
                }
            },
            confirmButton = {
                if (!isOwnListing) {
                    NexoPrimaryButton(
                        text = "Message seller",
                        onClick = {
                            val draft = inquiryDraft.trim().ifBlank { buildMarketplaceInquiryDraft(listing.title) }
                            selectedListing = null
                            onContactSeller(listing.sellerUserId, sellerName, draft)
                        }
                    )
                } else {
                    NexoPrimaryButton(text = "Done", onClick = { selectedListing = null })
                }
            },
            dismissButton = {
                if (!isOwnListing) {
                    NexoTextButton(onClick = { selectedListing = null }) { Text("Close") }
                }
            }
        )
    }

    editingListing?.let { target ->
        NexoAlertDialog(
            onDismissRequest = { if (!publishing) editingListing = null },
            title = { Text("Edit listing") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoOutlinedTextField(title, { title = it.take(120) }, label = { Text("Title") }, singleLine = true)
                    NexoOutlinedTextField(description, { description = it.take(5000) }, label = { Text("Description") }, minLines = 3)
                    NexoOutlinedTextField(
                        price,
                        { price = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                        label = { Text("Price in BDT") },
                        singleLine = true
                    )
                    NexoOutlinedTextField(location, { location = it.take(160) }, label = { Text("Location") }, singleLine = true)
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(NEXO_MARKETPLACE_CATEGORIES) { option ->
                            FilterChip(
                                selected = category == option,
                                onClick = { category = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                NexoPrimaryButton(
                    text = "Save",
                    loading = publishing,
                    enabled = title.trim().length >= 3 && !publishing,
                    onClick = {
                        scope.launch {
                            publishing = true
                            try {
                                MarketplaceRepository.updateListing(
                                    listingId = target.id,
                                    title = title,
                                    description = description,
                                    category = normalizeMarketplaceCategory(category),
                                    price = price.toDoubleOrNull(),
                                    locationText = location.ifBlank { null }
                                )
                                editingListing = null
                                refresh()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Listing could not be updated."
                            } finally {
                                publishing = false
                            }
                        }
                    }
                )
            },
            dismissButton = {
                NexoTextButton(onClick = { editingListing = null }, enabled = !publishing) { Text("Cancel") }
            }
        )
    }

    deleteConfirm?.let { target ->
        NexoAlertDialog(
            onDismissRequest = { if (busyListingId == null) deleteConfirm = null },
            title = { Text("Remove listing?") },
            text = { Text("Remove \"${target.title}\" from Marketplace? Buyers will no longer see it.") },
            confirmButton = {
                NexoPrimaryButton(
                    text = "Remove",
                    loading = busyListingId == target.id,
                    onClick = {
                        scope.launch {
                            busyListingId = target.id
                            try {
                                MarketplaceRepository.setListingStatus(target.id, "removed")
                                deleteConfirm = null
                                refresh()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Listing could not be removed."
                            } finally {
                                busyListingId = null
                            }
                        }
                    }
                )
            },
            dismissButton = {
                NexoTextButton(onClick = { deleteConfirm = null }, enabled = busyListingId == null) { Text("Cancel") }
            }
        )
    }

    managingPhotosFor?.let { listing ->
        var photoPaths by remember(listing.id) { mutableStateOf<List<String>>(emptyList()) }
        var photoUrls by remember(listing.id) { mutableStateOf<List<String>>(emptyList()) }
        var photoBusy by remember(listing.id) { mutableStateOf(false) }
        val managerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
            scope.launch {
                if (uris.isEmpty()) return@launch
                photoBusy = true
                try {
                    val bytes = uris.mapNotNull { uri ->
                        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                    }
                    if (bytes.isNotEmpty()) MarketplaceRepository.uploadListingImages(listing.id, bytes)
                    val records = MarketplaceRepository.loadListingImageRecords(listing.id)
                    photoPaths = records.map { it.storagePath }
                    photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                    refresh()
                } catch (e: Exception) {
                    error = e.message ?: "Listing photos could not be updated."
                } finally {
                    photoBusy = false
                }
            }
        }
        LaunchedEffect(listing.id) {
            runCatching {
                val records = MarketplaceRepository.loadListingImageRecords(listing.id)
                photoPaths = records.map { it.storagePath }
                photoUrls = MarketplaceRepository.loadListingImages(listing.id)
            }
        }
        NexoAlertDialog(
            onDismissRequest = { if (!photoBusy) managingPhotosFor = null },
            title = { Text("Manage photos") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("The first photo is the listing cover.", style = MaterialTheme.typography.bodySmall)
                    photoUrls.forEachIndexed { index, url ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = url,
                                contentDescription = "Listing photo ${index + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Column {
                                IconButton(
                                    onClick = {
                                        if (index > 0) scope.launch {
                                            val paths = photoPaths.toMutableList()
                                            val t = paths[index - 1]
                                            paths[index - 1] = paths[index]
                                            paths[index] = t
                                            photoBusy = true
                                            try {
                                                MarketplaceRepository.reorderListingImages(listing.id, paths)
                                                photoPaths = paths
                                                photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                                                refresh()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Photo order could not be updated."
                                            } finally {
                                                photoBusy = false
                                            }
                                        }
                                    },
                                    enabled = index > 0 && !photoBusy
                                ) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = "Move photo earlier")
                                }
                                IconButton(
                                    onClick = {
                                        if (index < photoUrls.lastIndex) scope.launch {
                                            val paths = photoPaths.toMutableList()
                                            val t = paths[index + 1]
                                            paths[index + 1] = paths[index]
                                            paths[index] = t
                                            photoBusy = true
                                            try {
                                                MarketplaceRepository.reorderListingImages(listing.id, paths)
                                                photoPaths = paths
                                                photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                                                refresh()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Photo order could not be updated."
                                            } finally {
                                                photoBusy = false
                                            }
                                        }
                                    },
                                    enabled = index < photoUrls.lastIndex && !photoBusy
                                ) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = "Move photo later")
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            photoBusy = true
                                            try {
                                                val records = MarketplaceRepository.loadListingImageRecords(listing.id)
                                                if (index < records.size) {
                                                    MarketplaceRepository.deleteListingImage(listing.id, records[index].storagePath)
                                                }
                                                photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                                                refresh()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Photo could not be removed."
                                            } finally {
                                                photoBusy = false
                                            }
                                        }
                                    },
                                    enabled = !photoBusy
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove photo")
                                }
                            }
                        }
                    }
                    NexoOutlinedActionButton(
                        text = "Add photos",
                        onClick = { managerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !photoBusy
                    )
                }
            },
            confirmButton = { NexoPrimaryButton(text = "Done", onClick = { managingPhotosFor = null }) }
        )
    }

    if (showCreate) {
        NexoAlertDialog(
            onDismissRequest = { if (!publishing) showCreate = false },
            title = { Text("Sell on Marketplace") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoOutlinedTextField(title, { title = it.take(120) }, label = { Text("Title") }, singleLine = true)
                    NexoOutlinedTextField(description, { description = it.take(5000) }, label = { Text("Description") }, minLines = 3)
                    NexoOutlinedTextField(
                        price,
                        { price = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
                        label = { Text("Price in BDT") },
                        singleLine = true
                    )
                    NexoOutlinedTextField(location, { location = it.take(160) }, label = { Text("Location") }, singleLine = true)
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(NEXO_MARKETPLACE_CATEGORIES) { option ->
                            FilterChip(
                                selected = category == option,
                                onClick = { category = option },
                                label = { Text(option) }
                            )
                        }
                    }
                    NexoTextButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (selectedPhotoUris.isEmpty()) "Add up to 5 photos" else "${selectedPhotoUris.size} photos selected")
                    }
                }
            },
            confirmButton = {
                NexoPrimaryButton(
                    text = "Publish",
                    loading = publishing,
                    enabled = title.trim().length >= 3 && !publishing,
                    onClick = {
                        scope.launch {
                            publishing = true
                            try {
                                val created = MarketplaceRepository.createListing(
                                    title = title,
                                    description = description,
                                    category = normalizeMarketplaceCategory(category),
                                    price = price.toDoubleOrNull(),
                                    locationText = location.ifBlank { null }
                                )
                                val bytes = selectedPhotoUris.mapNotNull { uri ->
                                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                                }
                                if (bytes.isNotEmpty()) MarketplaceRepository.uploadListingImages(created.id, bytes)
                                title = ""; description = ""; price = ""; location = ""; category = "Other"; selectedPhotoUris = emptyList()
                                showCreate = false
                                refresh()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Listing could not be published."
                            } finally {
                                publishing = false
                            }
                        }
                    }
                )
            },
            dismissButton = { NexoTextButton(onClick = { showCreate = false }, enabled = !publishing) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MarketplaceGridCard(
    listing: NexoMarketplaceListing,
    coverUrl: String?,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        onClick = onClick
    ) {
        Column {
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
                        Icons.Default.Storefront,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }

                if (listing.status != "active") {
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f)
                    ) {
                        Text(
                            marketplaceStatusBadgeLabel(listing.status),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f)
                ) {
                    IconButton(onClick = onToggleSave, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isSaved) "Remove from saved listings" else "Save listing",
                            tint = if (isSaved) Color(0xFFF43F5E) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    formatMarketplacePrice(listing.price, listing.currency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listing.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                listing.locationText?.takeIf { it.isNotBlank() }?.let { place ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            place,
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

@Composable
private fun MarketplaceOwnerListingCard(
    listing: NexoMarketplaceListing,
    coverUrl: String?,
    busy: Boolean,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onManagePhotos: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
        onClick = onOpenDetail
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(10.dp))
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
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(listing.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatMarketplacePrice(listing.price, listing.currency)} · ${listing.category}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Status: ${marketplaceStatusBadgeLabel(listing.status)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    NexoTextButton(onClick = onEdit, enabled = !busy) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                }
                item {
                    NexoTextButton(onClick = onManagePhotos, enabled = !busy) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photos")
                    }
                }
                if (listing.status == "active") {
                    item {
                        NexoTextButton(onClick = { onUpdateStatus("reserved") }, enabled = !busy) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pending")
                        }
                    }
                }
                if (listing.status != "sold" && listing.status != "removed") {
                    item {
                        NexoTextButton(onClick = { onUpdateStatus("sold") }, enabled = !busy) {
                            Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark sold")
                        }
                    }
                }
                if (listing.status == "reserved" || listing.status == "sold") {
                    item {
                        NexoTextButton(onClick = { onUpdateStatus("active") }, enabled = !busy) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Relist")
                        }
                    }
                }
                if (listing.status != "removed") {
                    item {
                        NexoTextButton(onClick = onRemove, enabled = !busy) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}