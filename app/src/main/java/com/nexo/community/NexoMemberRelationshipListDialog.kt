package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal fun memberNameForRelationshipDialog(profile: NexoOtherMemberProfile?): String =
    listOfNotNull(
        profile?.firstName?.takeIf { it.isNotBlank() },
        profile?.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        profile?.username ?: "Member"
    }

/**
 * Dialog for a profile viewer's privacy-authorized Friends / Followers / Following
 * page. Search never triggers a new request; it filters the rows supplied by the
 * existing paginated, server-authorized loader.
 */
@Composable
internal fun NexoMemberRelationshipListDialog(
    memberName: String,
    listType: String,
    members: List<NexoFriendListMember>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    error: String?,
    hasMore: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val relationshipLabel = when (listType) {
        "followers" -> "followers"
        "following" -> "following"
        else -> "friends"
    }
    val visibleMembers = filterNexoFriends(members, searchQuery)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$memberName's $relationshipLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth().testTag("member-relationship-search"),
                    singleLine = true,
                    label = { Text("Search $relationshipLabel") },
                    placeholder = { Text("Name, username, city or hometown") },
                    supportingText = {
                        Text(
                            if (hasMore) {
                                "Load more to search additional pages."
                            } else {
                                "Search all members currently loaded."
                            }
                        )
                    }
                )

                when {
                    isLoading && members.isEmpty() -> {
                        NexoLoadingState(
                            message = "Loading $relationshipLabel…",
                            modifier = Modifier.height(120.dp)
                        )
                    }

                    error != null && members.isEmpty() -> {
                        NexoErrorState(
                            message = error,
                            onRetry = onRetry
                        )
                    }

                    members.isEmpty() -> {
                        Text("No $relationshipLabel to show.")
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                        ) {
                            if (visibleMembers.isEmpty() && searchQuery.isNotBlank()) {
                                item(key = "member-relationship-search-empty") {
                                    NexoEmptyState(
                                        title = "No loaded $relationshipLabel match",
                                        message = if (hasMore) {
                                            "Load more to search the next page, or try another name."
                                        } else {
                                            "Try another name, username, city or hometown."
                                        }
                                    )
                                }
                            }

                            items(visibleMembers, key = { it.userId }) { member ->
                                val name = listOfNotNull(
                                    member.firstName?.takeIf { it.isNotBlank() },
                                    member.lastName?.takeIf { it.isNotBlank() }
                                ).joinToString(" ").ifBlank {
                                    member.username ?: "NEXO Member"
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp)
                                ) {
                                    Text(
                                        name,
                                        style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    member.username?.takeIf { it.isNotBlank() }?.let {
                                        Text(
                                            "@$it",
                                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                NexoDivider()
                            }

                            if (hasMore) {
                                item(key = "member-relationship-load-more") {
                                    NexoTextButton(
                                        onClick = onLoadMore,
                                        enabled = !isLoadingMore,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (isLoadingMore) {
                                            NexoInlineProgressIndicator(
                                                description = "Loading more $relationshipLabel",
                                                size = 18.dp
                                            )
                                        } else {
                                            Text("Load more")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (error != null && members.isNotEmpty()) {
                    NexoErrorState(
                        message = error,
                        onRetry = onRetry
                    )
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
