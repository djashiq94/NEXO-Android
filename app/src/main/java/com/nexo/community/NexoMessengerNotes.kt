package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun NexoMessengerNotesStrip(
    friends: List<NexoFriendListMember>,
    currentUserId: String?,
    notes: List<NexoUserNoteRow>,
    onSaveNote: suspend (String) -> NexoMessagingResult<Boolean>,
    onClearNote: suspend () -> NexoMessagingResult<Boolean>,
    onReload: suspend () -> Unit
) {
    var noteDialogOpen by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }
    var noteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val myNote = notes.firstOrNull { it.userId == currentUserId }

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.size(width = 72.dp, height = 96.dp).clickable {
                        noteText = myNote?.noteText.orEmpty()
                        noteError = null
                        noteDialogOpen = true
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Surface(
                            modifier = Modifier.size(60.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("N", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            modifier = Modifier.size(22.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Leave a note", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(myNote?.noteText ?: "Leave a note", maxLines = 2, style = MaterialTheme.typography.labelSmall)
                }
            }
            items(friends.take(20), key = { it.userId }) { friend ->
                val note = notes.firstOrNull { it.userId == friend.userId }
                Column(
                    modifier = Modifier.size(width = 72.dp, height = 96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(60.dp).clip(CircleShape),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        AsyncImage(
                            model = friend.profilePhotoUrl,
                            contentDescription = friend.username ?: "NEXO member",
                            modifier = Modifier.size(60.dp).clip(CircleShape)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        note?.noteText ?: listOfNotNull(friend.firstName, friend.lastName).joinToString(" ").ifBlank { "Friend" },
                        maxLines = 2,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }

    if (noteDialogOpen) {
        AlertDialog(
            onDismissRequest = { noteDialogOpen = false },
            title = { Text(if (myNote == null) "Leave a note" else "Edit your note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 80) noteText = it },
                        label = { Text("Note") },
                        placeholder = { Text("What's on your mind?") },
                        supportingText = { Text("${noteText.length}/80 · expires in 24 hours") },
                        singleLine = false
                    )
                    noteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            val result = onSaveNote(noteText)
                            if (result.success) {
                                noteDialogOpen = false
                                onReload()
                            } else noteError = result.error
                        }
                    },
                    enabled = noteText.trim().isNotEmpty()
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (myNote != null) {
                        TextButton(onClick = {
                            scope.launch {
                                val result = onClearNote()
                                if (result.success) {
                                    noteDialogOpen = false
                                    onReload()
                                } else noteError = result.error
                            }
                        }) { Text("Clear") }
                    }
                    TextButton(onClick = { noteDialogOpen = false }) { Text("Cancel") }
                }
            }
        )
    }
}
