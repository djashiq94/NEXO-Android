package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun NexoCommentModerationDialog(
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf(emptyList<NexoCommentModerationReport>()) }
    var selectedFilter by remember { mutableStateOf<String?>(null) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var canLoadMore by remember { mutableStateOf(false) }
    var processingReportId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filters = listOf(
        null to "All comment reports",
        "pending" to "Pending",
        "reviewing" to "Under review",
        "resolved" to "Resolved",
        "dismissed" to "Dismissed"
    )

    suspend fun loadReports(reset: Boolean) {
        if (reset) {
            isLoading = true
            errorMessage = null
        } else {
            isLoadingMore = true
        }
        try {
            val offset = if (reset) 0 else reports.size
            val result = PostsRepository.loadCommentModerationReports(
                status = selectedFilter,
                limit = 50,
                offset = offset
            )
            if (result.isSuccess) {
                val page = result.getOrDefault(emptyList())
                reports = if (reset) page else (reports + page).distinctBy(NexoCommentModerationReport::reportId)
                canLoadMore = page.size == 50
            } else {
                errorMessage = result.exceptionOrNull()?.message
                    ?: "Comment reports couldn't be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            errorMessage = exception.message?.takeIf { it.isNotBlank() }
                ?: "Comment reports couldn't be loaded."
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    fun reviewReport(
        reportId: String,
        status: String,
        resolutionNote: String
    ) {
        if (processingReportId != null) return
        scope.launch {
            processingReportId = reportId
            errorMessage = null
            try {
                val result = PostsRepository.reviewCommentModerationReport(
                    reportId = reportId,
                    newStatus = status,
                    resolutionNote = resolutionNote
                )
                if (result.isSuccess && result.getOrDefault(false)) {
                    loadReports(reset = true)
                } else {
                    errorMessage = result.exceptionOrNull()?.message
                        ?: "The moderation action couldn't be saved."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                errorMessage = exception.message?.takeIf { it.isNotBlank() }
                    ?: "The moderation action couldn't be saved."
            } finally {
                processingReportId = null
            }
        }
    }

    LaunchedEffect(selectedFilter) {
        reports = emptyList()
        canLoadMore = false
        loadReports(reset = true)
    }

    AlertDialog(
        onDismissRequest = { if (processingReportId == null) onDismiss() },
        title = { Text("Comment moderation") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                Box {
                    NexoOutlinedActionButton(
                        text = filters.first { it.first == selectedFilter }.second,
                        onClick = { filterMenuExpanded = true },
                        enabled = processingReportId == null
                    )
                    DropdownMenu(
                        expanded = filterMenuExpanded,
                        onDismissRequest = { filterMenuExpanded = false }
                    ) {
                        filters.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.second) },
                                onClick = {
                                    selectedFilter = option.first
                                    filterMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                if (errorMessage != null && reports.isNotEmpty()) {
                    Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
                when {
                    isLoading -> NexoLoadingState(
                        message = "Loading moderation reports…",
                        modifier = Modifier.heightIn(min = 96.dp)
                    )
                    errorMessage != null && reports.isEmpty() -> NexoErrorState(
                        message = errorMessage.orEmpty(),
                        onRetry = {
                            if (!isLoading && !isLoadingMore) {
                                scope.launch { loadReports(reset = true) }
                            }
                        }
                    )
                    reports.isEmpty() -> NexoEmptyState(
                        title = "Queue is clear",
                        message = "No comment reports match this filter.",
                        modifier = Modifier.heightIn(min = 96.dp)
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                    ) {
                        items(reports, key = { it.reportId }) { report ->
                            var resolutionNote by remember(report.reportId) {
                                mutableStateOf(report.resolutionNote.orEmpty())
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(NexoSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                ) {
                                    Text(
                                        "${report.reason.replace('_', ' ')} · ${report.status.replace('_', ' ')}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(report.contentSnapshot, style = MaterialTheme.typography.bodyMedium)
                                    report.details?.takeIf { it.isNotBlank() }?.let {
                                        Text("Reporter details: $it", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "Reported member: ${report.reportedUserId.take(8)}… · ${report.createdAt.replace("T", " ").take(16)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (report.status == "pending" || report.status == "reviewing") {
                                        OutlinedTextField(
                                            value = resolutionNote,
                                            onValueChange = { resolutionNote = it.take(1000) },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("Moderator note (optional)") },
                                            minLines = 1,
                                            maxLines = 3,
                                            enabled = processingReportId == null
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                        ) {
                                            if (report.status == "pending") {
                                                NexoTextButton(
                                                    onClick = { reviewReport(report.reportId, "reviewing", resolutionNote) },
                                                    enabled = processingReportId == null
                                                ) {
                                                    if (processingReportId == report.reportId) {
                                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                                    } else Text("Review")
                                                }
                                            }
                                            NexoTextButton(
                                                onClick = { reviewReport(report.reportId, "resolved", resolutionNote) },
                                                enabled = processingReportId == null
                                            ) { Text("Resolve") }
                                            NexoTextButton(
                                                onClick = { reviewReport(report.reportId, "dismissed", resolutionNote) },
                                                enabled = processingReportId == null
                                            ) { Text("Dismiss") }
                                        }
                                    } else {
                                        report.resolutionNote?.takeIf { it.isNotBlank() }?.let {
                                            Text("Moderator note: $it", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        if (canLoadMore) {
                            item(key = "moderation-load-more") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    NexoOutlinedActionButton(
                                        text = "Load more reports",
                                        onClick = { scope.launch { loadReports(reset = false) } },
                                        enabled = !isLoadingMore,
                                        loading = isLoadingMore
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss, enabled = processingReportId == null) {
                Text("Close")
            }
        }
    )
}
