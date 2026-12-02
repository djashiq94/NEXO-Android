package com.nexo.community

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun MessagingReadReceiptPrivacySection() {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val result = MessagingRepository.loadReadReceiptPreference()
        if (result.success) {
            enabled = result.data ?: true
            loaded = true
            error = null
        } else {
            error = result.error ?: "Read receipt preference could not be loaded."
        }
        loading = false
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Messaging Privacy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Read receipts", fontWeight = FontWeight.Medium)
                    Text(
                        "When off, other members won't see when you've read their messages. Your chats will still mark as read for unread counts and disappearing-message timing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    enabled = loaded && !loading && !saving,
                    onCheckedChange = { next ->
                        val previous = enabled
                        enabled = next
                        saving = true
                        error = null
                        scope.launch {
                            val result = MessagingRepository.updateReadReceiptPreference(next)
                            if (!result.success) {
                                enabled = previous
                                error = result.error ?: "Read receipt setting could not be saved."
                            }
                            saving = false
                        }
                    }
                )
            }
            if (loading || saving) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
