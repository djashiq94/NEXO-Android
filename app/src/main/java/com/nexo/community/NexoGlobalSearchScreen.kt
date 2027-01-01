package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NexoGlobalSearchScreen(
    currentUserId: String?,
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenMarketplace: () -> Unit,
    onOpenChannel: (String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedScopeKey by rememberSaveable { mutableStateOf(NexoSearchScope.ALL.key) }
    val selectedScope = NexoSearchScope.fromKey(selectedScopeKey)

    var recentSearches by remember(currentUserId) {
        mutableStateOf(GlobalSearchRepository.loadRecentSearches(context, currentUserId))
    }
    var results by remember { mutableStateOf<List<NexoGlobalSearchResult>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, selectedScopeKey) {
        val clean = normalizeNexoGlobalSearchQuery(query)
        if (clean == null) {
            results = emptyList()
            errorMessage = null
            isLoading = false
            return@LaunchedEffect
        }
        delay(260)
        isLoading = true
        errorMessage = null
        val outcome = GlobalSearchRepository.search(query = clean, scope = selectedScope)
        outcome.onSuccess { rows ->
            results = rows
            recentSearches = GlobalSearchRepository.recordRecentSearch(context, currentUserId, clean)
        }.onFailure { err ->
            errorMessage = err.message ?: "Search failed. Please try again."
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Facebook-style pill search top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(120) },
                placeholder = { Text("Search NEXO people, posts, Marketplace...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
        }

        // Category scope chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(NexoSearchScope.entries) { filterScope ->
                FilterChip(
                    selected = selectedScope == filterScope,
                    onClick = { selectedScopeKey = filterScope.key },
                    label = { Text(filterScope.label) }
                )
            }
        }

        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (isLoading) {
            NexoLinearProgressIndicator(description = "Searching NEXO")
        }

        errorMessage?.let { err ->
            Text(
                text = err,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        val cleanQuery = normalizeNexoGlobalSearchQuery(query)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (cleanQuery == null) {
                if (recentSearches.isEmpty()) {
                    item {
                        NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Search across NEXO",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Type at least 2 characters to search people, posts, Marketplace listings, and public channels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Recent searches",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                GlobalSearchRepository.clearRecentSearches(context, currentUserId)
                                recentSearches = emptyList()
                            }) {
                                Text("Clear all")
                            }
                        }
                    }
                    items(recentSearches, key = { it }) { itemQuery ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { query = itemQuery }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = itemQuery,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = {
                                    recentSearches = GlobalSearchRepository.removeRecentSearch(
                                        context,
                                        currentUserId,
                                        itemQuery
                                    )
                                }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove recent search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (!isLoading && results.isEmpty() && errorMessage == null) {
                item {
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No results for \"$cleanQuery\"",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Try another keyword or switch the search filter above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(results, key = { "${it.resultType}:${it.resultId}" }) { item ->
                    NexoGlobalSearchResultCard(
                        item = item,
                        onClick = {
                            scope.launch {
                                recentSearches = GlobalSearchRepository.recordRecentSearch(
                                    context,
                                    currentUserId,
                                    cleanQuery
                                )
                            }
                            when (item.resultType) {
                                "person" -> onOpenPerson(item.resultId)
                                "post" -> onOpenPost(item.resultId)
                                "marketplace" -> onOpenMarketplace()
                                "channel" -> onOpenChannel(item.resultId, item.title.ifBlank { "Channel" })
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NexoGlobalSearchResultCard(
    item: NexoGlobalSearchResult,
    onClick: () -> Unit
) {
    val badgeLabel = when (item.resultType) {
        "person" -> "Person"
        "post" -> "Post"
        "marketplace" -> "Marketplace"
        "channel" -> "Channel"
        else -> item.resultType
    }
    val fallbackIcon = when (item.resultType) {
        "person" -> Icons.Default.Person
        "post" -> Icons.Default.Description
        "marketplace" -> Icons.Default.Store
        "channel" -> Icons.Default.Campaign
        else -> Icons.Default.Search
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!item.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.avatarUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title.ifBlank { "NEXO" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (item.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
