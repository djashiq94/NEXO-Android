package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
private fun NexoMessengerFriendNoteItem(
    friend: NexoFriendListMember,
    note: NexoUserNoteRow?,
    onClick: () -> Unit
) {
    val isOnline by remember(friend.userId) {
        PresenceRepository.observeOnlineStatus(friend.userId)
    }.collectAsState(initial = false)

    Column(
        modifier = Modifier
            .size(width = 76.dp, height = 104.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (note != null) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    note.noteText,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                    maxLines = 2,
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp)
                )
            }
        } else {
            Spacer(Modifier.height(28.dp))
        }
        Box {
            Surface(
                modifier = Modifier.size(52.dp).clip(CircleShape),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                AsyncImage(
                    model = friend.profilePhotoUrl,
                    contentDescription = friend.username ?: "NEXO member",
                    modifier = Modifier.size(52.dp).clip(CircleShape)
                )
            }
            if (isOnline) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).size(14.dp),
                    shape = CircleShape,
                    color = Color(0xFF31A24C),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background)
                ) {}
            }
        }
        Text(
            listOfNotNull(friend.firstName, friend.lastName).joinToString(" ").ifBlank { "Friend" },
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
fun NexoMessengerNotesStrip(
    friends: List<NexoFriendListMember>,
    currentUserId: String?,
    notes: List<NexoUserNoteRow>,
    onSaveNote: suspend (String) -> NexoMessagingResult<Boolean>,
    onClearNote: suspend () -> NexoMessagingResult<Boolean>,
    onReload: suspend () -> Unit,
    onOpenFriend: (NexoFriendListMember) -> Unit = {}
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
                    modifier = Modifier.size(width = 76.dp, height = 104.dp).clickable {
                        noteText = myNote?.noteText.orEmpty()
                        noteError = null
                        noteDialogOpen = true
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (myNote != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                myNote.noteText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp),
                                maxLines = 2,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else {
                        Spacer(Modifier.height(28.dp))
                    }
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Surface(
                            modifier = Modifier.size(52.dp),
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
                    Text(
                        if (myNote == null) "Leave a note" else "Your note",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            items(friends.take(12), key = { it.userId }) { friend ->
                NexoMessengerFriendNoteItem(
                    friend = friend,
                    note = notes.firstOrNull { it.userId == friend.userId },
                    onClick = { onOpenFriend(friend) }
                )
            }
        }
    }

    if (noteDialogOpen) {
        NexoAlertDialog(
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
