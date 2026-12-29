package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

@Composable
internal fun NexoPollMessageCard(
    messageId: String,
    isMine: Boolean,
    canClose: Boolean,
    refreshKey: Int = 0,
    onStatus: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var rows by remember(messageId) { mutableStateOf<List<NexoPollRow>>(emptyList()) }
    var loading by remember(messageId) { mutableStateOf(true) }
    var error by remember(messageId) { mutableStateOf<String?>(null) }
    var voting by remember(messageId) { mutableStateOf(false) }
    var selectedOptions by remember(messageId) { mutableStateOf<Set<String>>(emptySet()) }

    suspend fun refresh() {
        loading = true
        val result = MessagingRepository.loadPoll(messageId)
        if (result.success) {
            rows = result.data.orEmpty()
            error = null
        } else {
            error = result.error ?: "Poll could not be loaded."
        }
        loading = false
    }

    LaunchedEffect(messageId, refreshKey) { refresh() }
\n    LaunchedEffect(messageId) {\n        val channel = NexoSupabase.client.channel("nexo:poll:$messageId")\n        val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {\n            table = "message_poll_votes"\n            filter("poll_message_id", FilterOperator.EQ, messageId)\n        }\n        val collector = launch { changes.collect { refresh() } }\n        try {\n            channel.subscribe(blockUntilSubscribed = true)\n            awaitCancellation()\n        } catch (cancelled: CancellationException) {\n            throw cancelled\n        } catch (_: Exception) {\n            onStatus("Live poll updates are reconnecting.")\n        } finally {\n            collector.cancel()\n            withContext(NonCancellable) {\n                runCatching { NexoSupabase.client.realtime.removeChannel(channel) }\n            }\n        }\n    }\n
    fun closePoll() {
        if (voting) return
        voting = true
        scope.launch {
            val result = MessagingRepository.closePoll(messageId)
            if (result.success) {
                onStatus("Poll closed.")
                refresh()
            } else {
                onStatus(result.error ?: "Poll could not be closed.")
            }
            voting = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                rows.firstOrNull()?.question ?: "Poll",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            when {
                loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                rows.isEmpty() -> Text("This poll is no longer available.")
                else -> {
                    val total = rows.sumOf { it.voteCount }.coerceAtLeast(1L)
                    val closed = rows.first().closedAt != null
                    val closesAt = rows.first().closesAt
                    val closeLabel = if (closed) "Poll closed" else {
                        closesAt?.let {
                            runCatching {
                                val seconds = java.time.Duration.between(Instant.now(), Instant.parse(it)).seconds
                                when {
                                    seconds <= 0 -> "Poll closed"
                                    seconds < 60 -> "Closes in " + seconds + "s"
                                    seconds < 3600 -> "Closes in " + (seconds / 60) + "m"
                                    seconds < 86400 -> "Closes in " + (seconds / 3600) + "h"
                                    else -> "Closes in " + (seconds / 86400) + "d"
                                }
                            }.getOrNull()
                        } ?: "No closing time"
                    }
                    rows.forEach { option ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (rows.first().allowsMultiple) {
                                Checkbox(
                                    checked = option.viewerVoted || option.optionId in selectedOptions,
                                    enabled = !closed && !voting,
                                    onCheckedChange = { checked ->
                                        selectedOptions = if (checked) {
                                            selectedOptions + option.optionId
                                        } else {
                                            selectedOptions - option.optionId
                                        }
                                    }
                                )
                            } else {
                                RadioButton(
                                    selected = option.viewerVoted,
                                    enabled = !closed && !voting,
                                    onClick = {
                                        if (voting) return@RadioButton
                                        voting = true
                                        scope.launch {
                                            val result = MessagingRepository.votePoll(messageId, option.optionId)
                                            if (result.success) {
                                                onStatus("Vote saved.")
                                                refresh()
                                            } else {
                                                onStatus(result.error ?: "Poll vote could not be saved.")
                                            }
                                            voting = false
                                        }
                                    }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.optionText)
                                LinearProgressIndicator(
                                    progress = { option.voteCount.toFloat() / total.toFloat() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(option.voteCount.toString(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (rows.first().allowsMultiple && selectedOptions.isNotEmpty() && !closed) {
                        Button(
                            onClick = {
                                if (voting) return@Button
                                voting = true
                                scope.launch {
                                    var success = true
                                    for (optionId in selectedOptions) {
                                        val result = MessagingRepository.votePoll(messageId, optionId)
                                        if (!result.success) {
                                            success = false
                                            onStatus(result.error ?: "Poll vote could not be saved.")
                                            break
                                        }
                                    }
                                    if (success) {
                                        selectedOptions = emptySet()
                                        onStatus("Votes saved.")
                                        refresh()
                                    }
                                    voting = false
                                }
                            },
                            enabled = !voting
                        ) { Text("Vote") }
                    }
                    Text(
                        "Total votes: " + rows.sumOf { it.voteCount },
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(closeLabel, style = MaterialTheme.typography.labelSmall)
                    if (!closed && canClose) {
                        NexoTextButton(onClick = { closePoll() }, enabled = !voting) { Text("Close poll") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NexoPollComposerDialog(
    onDismiss: () -> Unit,
    onCreate: suspend (String, List<String>, Boolean) -> NexoMessagingResult<String>
) {
    val scope = rememberCoroutineScope()
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf(listOf("", "")) }
    var multiple by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    NexoAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Create poll") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoOutlinedTextField(
                    value = question,
                    onValueChange = { question = it.take(300) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Question") },
                    enabled = !saving
                )
                options.forEachIndexed { index, value ->
                    NexoOutlinedTextField(
                        value = value,
                        onValueChange = { next ->
                            options = options.mapIndexed { i, old -> if (i == index) next.take(120) else old }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Option " + (index + 1)) },
                        singleLine = true,
                        enabled = !saving
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = multiple,
                        onClick = { multiple = !multiple },
                        label = { Text(if (multiple) "Multiple answers" else "Single answer") },
                        enabled = !saving
                    )
                    Spacer(Modifier.weight(1f))
                    if (options.size < 10) NexoTextButton(
                        onClick = { options = options + "" },
                        enabled = !saving
                    ) { Text("Add option") }
                }
                if (options.size > 2) NexoTextButton(
                    onClick = { options = options.dropLast(1) },
                    enabled = !saving
                ) { Text("Remove last option") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !saving && question.trim().isNotBlank() && options.count { it.trim().isNotBlank() } >= 2,
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        val result = onCreate(question, options, multiple)
                        if (result.success) onDismiss()
                        else {
                            error = result.error ?: "Poll could not be created."
                            saving = false
                        }
                    }
                }
            ) { Text(if (saving) "Creating..." else "Create poll") }
        },
        dismissButton = { NexoTextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") } }
    )
}
