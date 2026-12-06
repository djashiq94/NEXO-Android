package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun NexoContentModerationDialog(
    onDismiss: () -> Unit,
    loadReportsPage: suspend (String?, Int, Int) -> Result<List<NexoContentModerationReport>> = { status, limit, offset ->
        PostsRepository.loadContentModerationReports(status = status, limit = limit, offset = offset)
    },
    reviewReportAction: suspend (String, String, String) -> Result<Boolean> = { reportId, status, note ->
        PostsRepository.reviewContentModerationReport(
            reportId = reportId,
            newStatus = status,
            resolutionNote = note
        )
    }
) {
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf(emptyList<NexoContentModerationReport>()) }
    var selectedFilter by remember { mutableStateOf<String?>(null) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var canLoadMore by remember { mutableStateOf(false) }
    var processingReportId by remember { mutableStateOf<String?>(null) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }
    var loadMoreErrorMessage by remember { mutableStateOf<String?>(null) }
    var actionErrorMessage by remember { mutableStateOf<String?>(null) }

    val filters = listOf(
        null to "All reports",
        "pending" to "Pending",
        "reviewing" to "Under review",
        "resolved" to "Resolved",
        "dismissed" to "Dismissed"
    )

    suspend fun loadReports(reset: Boolean) {
        if (reset) {
            isLoading = true
            loadErrorMessage = null
            loadMoreErrorMessage = null
        } else {
            if (isLoading || isLoadingMore || !canLoadMore) return
            isLoadingMore = true
            loadMoreErrorMessage = null
        }
        try {
            val offset = if (reset) 0 else reports.size
            val result = loadReportsPage(selectedFilter, 50, offset)
            if (result.isSuccess) {
                val page = result.getOrDefault(emptyList())
                reports = if (reset) page else (reports + page).distinctBy(NexoContentModerationReport::reportId)
                canLoadMore = page.size == 50
                if (reset) loadErrorMessage = null else loadMoreErrorMessage = null
            } else {
                val message = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "Content reports couldn't be loaded."
                if (reset) loadErrorMessage = message else loadMoreErrorMessage = message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "Content reports couldn't be loaded."
            if (reset) loadErrorMessage = message else loadMoreErrorMessage = message
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    fun reviewReport(reportId: String, status: String, note: String) {
        if (processingReportId != null) return
        scope.launch {
            processingReportId = reportId
            actionErrorMessage = null
            try {
                val result = reviewReportAction(reportId, status, note)
                if (result.isSuccess && result.getOrDefault(false)) {
                    loadReports(reset = true)
                } else {
                    actionErrorMessage = result.exceptionOrNull()?.message
                        ?: "The moderation action couldn't be saved."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                actionErrorMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "The moderation action couldn't be saved."
            } finally {
                processingReportId = null
            }
        }
    }

    LaunchedEffect(selectedFilter) {
        reports = emptyList()
        canLoadMore = false
        actionErrorMessage = null
        loadReports(reset = true)
    }

    AlertDialog(
        onDismissRequest = { if (processingReportId == null) onDismiss() },
        title = { Text("Content moderation") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                Text(
                    "Review reports about posts and attached media, including MP4 video uploads. The server rechecks administrator permissions for every request.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.foundation.layout.Box {
                    NexoOutlinedActionButton(
                        text = filters.first { it.first == selectedFilter }.second,
                        onClick = { filterMenuExpanded = true },
                        enabled = processingReportId == null
                    )
                    DropdownMenu(
                        expanded = filterMenuExpanded,
                        onDismissRequest = { filterMenuExpanded = false }
                    ) {
                        filters.forEach { (status, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    selectedFilter = status
                                    filterMenuExpanded = false
                                },
                                enabled = processingReportId == null
                            )
                        }
                    }
                }
                actionErrorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                if (loadErrorMessage != null && reports.isNotEmpty()) {
                    NexoErrorState(
                        message = loadErrorMessage.orEmpty(),
                        onRetry = {
                            if (!isLoading && !isLoadingMore) scope.launch { loadReports(reset = true) }
                        }
                    )
                }
                when {
                    isLoading -> NexoLoadingState(
                        message = "Loading content reports…",
                        modifier = Modifier.heightIn(min = 96.dp)
                    )
                    loadErrorMessage != null && reports.isEmpty() -> NexoErrorState(
                        message = loadErrorMessage.orEmpty(),
                        onRetry = {
                            if (!isLoading && !isLoadingMore) scope.launch { loadReports(reset = true) }
                        }
                    )
                    reports.isEmpty() -> NexoEmptyState(
                        title = "Queue is clear",
                        message = "No content reports match this filter.",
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
                            val mediaLabel = when {
                                report.attachmentMimeType?.startsWith("video/") == true -> "Video attachment report"
                                report.attachmentMimeType?.startsWith("image/") == true -> "Image attachment report"
                                report.attachmentFileName != null -> "Media attachment report"
                                else -> "Content report"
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
                                        "${mediaLabel} · ${report.reason.replace('_', ' ')} · ${report.status.replace('_', ' ')}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(report.contentSnapshot, style = MaterialTheme.typography.bodyMedium)
                                    if (!report.attachmentFileName.isNullOrBlank() ||
                                        !report.attachmentMimeType.isNullOrBlank()
                                    ) {
                                        Text(
                                            listOfNotNull(
                                                report.attachmentFileName?.takeIf { it.isNotBlank() },
                                                report.attachmentMimeType?.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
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
                                            onValueChange = { resolutionNote = it.take(2000) },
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
                                                        NexoInlineProgressIndicator(
                                                            description = "Opening content report review",
                                                            size = 14.dp
                                                        )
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
                        if (loadMoreErrorMessage != null) {
                            item(key = "content-moderation-page-error") {
                                NexoErrorState(
                                    message = loadMoreErrorMessage.orEmpty(),
                                    onRetry = {
                                        if (!isLoading && !isLoadingMore) scope.launch { loadReports(reset = false) }
                                    }
                                )
                            }
                        } else if (canLoadMore) {
                            item(key = "content-moderation-load-more") {
                                NexoTextButton(
                                    onClick = { scope.launch { loadReports(reset = false) } },
                                    enabled = !isLoadingMore && processingReportId == null
                                ) {
                                    if (isLoadingMore) {
                                        NexoInlineProgressIndicator(
                                            description = "Loading more content reports",
                                            size = 16.dp
                                        )
                                    } else {
                                        Text("Load more reports")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                onClick = onDismiss,
                enabled = processingReportId == null
            ) { Text("Close") }
        }
    )
}
