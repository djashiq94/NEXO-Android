package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun MarketplaceScreen(onOpenMemberProfile: (String) -> Unit = {}, onContactSeller: (String, String) -> Unit = { _, _ -> }) {
    val scope = rememberCoroutineScope()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("For you") }
    var selectedCategory by rememberSaveable { mutableStateOf("For you") }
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

    val categories = remember { listOf("For you", "Vehicles", "Electronics", "Home", "Fashion", "Jobs", "Free") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris -> selectedPhotoUris = uris.take(5) }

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
            imageUrls = listings.associate { listing -> listing.id to runCatching { MarketplaceRepository.loadListingImages(listing.id) }.getOrDefault(emptyList()) }
            sellerProfiles = listings.mapNotNull { listing -> runCatching { ProfileRepository.loadOtherMemberProfile(listing.sellerUserId) }.getOrNull()?.let { listing.sellerUserId to it } }.toMap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Marketplace listings could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(searchQuery, selectedFilter, selectedCategory) { refresh() }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText("Marketplace", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Discover local listings and sell safely", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NexoPrimaryButton(text = "Sell", onClick = { error = null; showCreate = true }, loading = publishing)
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("For you", "Saved", "My listings").forEach { item ->
                FilterChip(selected = selectedFilter == item, onClick = { selectedFilter = item }, label = { Text(item) })
            }
        }

        if (selectedFilter != "My listings") {
            NexoOutlinedTextField(
                value = searchQuery,
            onValueChange = { searchQuery = it.take(100) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search Marketplace") },
            trailingIcon = { if (searchQuery.isNotBlank()) NexoTextButton(onClick = { searchQuery = "" }) { Text("Clear") } }
        )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { item ->
                    FilterChip(selected = selectedCategory == item, onClick = { selectedCategory = item }, label = { Text(item) })
                }
            }
        }

        error?.let { NexoErrorState(message = it, onRetry = { scope.launch { refresh() } }) }

        if (loading) {
            NexoLoadingState(message = "Loading Marketplace", modifier = Modifier.weight(1f))
        } else if (listings.isEmpty() && error == null) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, tonalElevation = 2.dp) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("No listings yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Be the first to list something for your community.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    NexoTextButton(onClick = { showCreate = true }) { Text("Create a listing") }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(listings, key = { it.id }) { listing ->
                    val isMine = selectedFilter == "My listings"
                    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, tonalElevation = 1.dp, onClick = { selectedListing = listing }) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(listing.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (!isMine) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val next = listing.id !in savedIds
                                            try {
                                                MarketplaceRepository.setSaved(listing.id, next)
                                                savedIds = if (next) savedIds + listing.id else savedIds - listing.id
                                            } catch (e: Exception) {
                                                error = e.message ?: "Saved item could not be updated."
                                            }
                                        }
                                    },
                                    contentDescription = if (listing.id in savedIds) "Remove from saved" else "Save listing"
                                ) {
                                    Icon(
                                        if (listing.id in savedIds) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null
                                    )
                                }
                                }
                            }
                            imageUrls[listing.id]?.firstOrNull()?.let { url ->
                                AsyncImage(model = url, contentDescription = listing.title, modifier = Modifier.fillMaxWidth())
                            }
                            Text(
                                listing.price?.let { "৳%.2f · %s".format(it, listing.category) } ?: listing.category,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            listing.locationText?.takeIf { it.isNotBlank() }?.let { place ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null)
                                    Text(place, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (!isMine) {
                                Text("Seller · " + (sellerProfiles[listing.sellerUserId]?.let { profile -> listOfNotNull(profile.firstName, profile.lastName).joinToString(" ").ifBlank { profile.username ?: "NEXO member" } } ?: "NEXO member"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            listing.description?.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 3, style = MaterialTheme.typography.bodyMedium) }
                            if (isMine) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NexoTextButton(onClick = {
                                        editingListing = listing
                                        title = listing.title
                                        description = listing.description.orEmpty()
                                        price = listing.price?.toString().orEmpty()
                                        location = listing.locationText.orEmpty()
                                        category = listing.category
                                    }, enabled = busyListingId == null) {
                                        Icon(Icons.Default.Edit, contentDescription = null); Text("Edit")
                                    }
                                    NexoTextButton(onClick = { managingPhotosFor = listing }, enabled = busyListingId == null) {
                                        Icon(Icons.Default.Add, contentDescription = null); Text("Photos")
                                    }
                                    if (listing.status != "sold" && listing.status != "removed") {
                                        NexoTextButton(onClick = {
                                            scope.launch {
                                                busyListingId = listing.id
                                                try { MarketplaceRepository.setListingStatus(listing.id, "sold"); refresh() }
                                                catch (e: Exception) { error = e.message ?: "Listing status could not be updated." }
                                                finally { busyListingId = null }
                                            }
                                        }, enabled = busyListingId == null) {
                                            Icon(Icons.Default.Done, contentDescription = null); Text("Mark sold")
                                        }
                                    }
                                    NexoTextButton(onClick = { deleteConfirm = listing }, enabled = busyListingId == null) {
                                        Icon(Icons.Default.Delete, contentDescription = null); Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedListing?.let { listing ->
        val sellerName = sellerProfiles[listing.sellerUserId]?.let { profile -> listOfNotNull(profile.firstName, profile.lastName).joinToString(" ").ifBlank { profile.username ?: "NEXO member" } } ?: "NEXO member"
        AlertDialog(
            onDismissRequest = { selectedListing = null },
            title = { Text(listing.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    imageUrls[listing.id]?.forEach { url -> AsyncImage(model = url, contentDescription = listing.title, modifier = Modifier.fillMaxWidth()) }
                    Text(listing.price?.let { "৳%.2f".format(it) } ?: "Price not specified", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    listing.locationText?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    Text(listing.description?.ifBlank { "No description provided." } ?: "No description provided.")
                    Text("Seller · " + (sellerProfiles[listing.sellerUserId]?.let { profile -> listOfNotNull(profile.firstName, profile.lastName).joinToString(" ").ifBlank { profile.username ?: "NEXO member" } } ?: "NEXO member"))
                }
            },
            confirmButton = { NexoPrimaryButton(text = "Message seller", onClick = { selectedListing = null; onContactSeller(listing.sellerUserId, sellerName) }) },
            dismissButton = { NexoTextButton(onClick = { selectedListing = null }) { Text("Close") } }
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
                    val records = NexoSupabase.client.from("marketplace_listing_images").select { filter { eq("listing_id", listing.id) } }.decodeList<NexoMarketplaceListingImage>().sortedBy { it.sortOrder }
                    photoPaths = records.map { it.storagePath }
                    photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                    refresh()
                } catch (e: Exception) { error = e.message ?: "Listing photos could not be updated." }
                finally { photoBusy = false }
            }
        }
        LaunchedEffect(listing.id) {
            runCatching {
                val records = NexoSupabase.client.from("marketplace_listing_images").select { filter { eq("listing_id", listing.id) } }.decodeList<NexoMarketplaceListingImage>().sortedBy { it.sortOrder }
                photoPaths = records.map { it.storagePath }
                photoUrls = MarketplaceRepository.loadListingImages(listing.id)
            }
        }
        AlertDialog(
            onDismissRequest = { if (!photoBusy) managingPhotosFor = null },
            title = { Text("Manage photos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The first photo is the listing cover.", style = MaterialTheme.typography.bodySmall)
                    photoUrls.forEachIndexed { index, url ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(model = url, contentDescription = null, modifier = Modifier.weight(1f))
                            Column {
                                IconButton(onClick = {
                                    if (index > 0) scope.launch {
                                        val paths = photoPaths.toMutableList(); val t = paths[index - 1]; paths[index - 1] = paths[index]; paths[index] = t
                                        photoBusy = true
                                        try { MarketplaceRepository.reorderListingImages(listing.id, paths); photoPaths = paths; photoUrls = MarketplaceRepository.loadListingImages(listing.id); refresh() }
                                        catch (e: Exception) { error = e.message ?: "Photo order could not be updated." }
                                        finally { photoBusy = false }
                                    }
                                }, enabled = index > 0 && !photoBusy) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                }
                                IconButton(onClick = {
                                    if (index < photoUrls.lastIndex) scope.launch {
                                        val paths = photoPaths.toMutableList(); val t = paths[index + 1]; paths[index + 1] = paths[index]; paths[index] = t
                                        photoBusy = true
                                        try { MarketplaceRepository.reorderListingImages(listing.id, paths); photoPaths = paths; photoUrls = MarketplaceRepository.loadListingImages(listing.id); refresh() }
                                        catch (e: Exception) { error = e.message ?: "Photo order could not be updated." }
                                        finally { photoBusy = false }
                                    }
                                }, enabled = index < photoUrls.lastIndex && !photoBusy) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        photoBusy = true
                                        try {
                                            val records = NexoSupabase.client.from("marketplace_listing_images").select {
                                                filter { eq("listing_id", listing.id) }
                                            }.decodeList<NexoMarketplaceListingImage>().sortedBy { it.sortOrder }
                                            if (index < records.size) MarketplaceRepository.deleteListingImage(listing.id, records[index].storagePath)
                                            photoUrls = MarketplaceRepository.loadListingImages(listing.id)
                                            refresh()
                                        } catch (e: Exception) { error = e.message ?: "Photo could not be removed." }
                                        finally { photoBusy = false }
                                    }
                                }, enabled = !photoBusy) { Icon(Icons.Default.Delete, contentDescription = "Remove photo") }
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
        AlertDialog(
            onDismissRequest = { if (!publishing) showCreate = false },
            title = { Text("Sell on Marketplace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexoOutlinedTextField(title, { title = it.take(120) }, label = { Text("Title") }, singleLine = true)
                    NexoOutlinedTextField(description, { description = it.take(5000) }, label = { Text("Description") }, minLines = 3)
                    NexoOutlinedTextField(price, { price = it.filter { ch -> ch.isDigit() || ch == "." }.take(12) }, label = { Text("Price in BDT") }, singleLine = true)
                    NexoOutlinedTextField(location, { location = it.take(160) }, label = { Text("Location") }, singleLine = true)
                    NexoOutlinedTextField(category, { category = it.take(40) }, label = { Text("Category") }, singleLine = true)
                    NexoTextButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (selectedPhotoUris.isEmpty()) "Add up to 5 photos" else selectedPhotoUris.size.toString() + " photos selected")
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = {
                    scope.launch {
                        publishing = true
                        try {
                            val created = MarketplaceRepository.createListing(title, description, category.ifBlank { "Other" }, price.toDoubleOrNull(), location)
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
                        } finally { publishing = false }
                    }
                }, enabled = title.trim().length >= 3 && !publishing) { Text("Publish") }
            },
            dismissButton = { NexoTextButton(onClick = { showCreate = false }, enabled = !publishing) { Text("Cancel") } }
        )
    }
}