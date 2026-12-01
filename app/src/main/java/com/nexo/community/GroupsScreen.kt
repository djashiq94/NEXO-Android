package com.nexo.community

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun GroupsScreen(onOpenGroup: (String, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<NexoGroupSummary>>(emptyList()) }
    var invitations by remember { mutableStateOf<List<NexoGroupInvitation>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showInvitations by remember { mutableStateOf(false) }
    var createDialog by remember { mutableStateOf(false) }
    var leaveTarget by remember { mutableStateOf<NexoGroupSummary?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            groups = GroupRepository.loadMyGroups()
            invitations = GroupRepository.loadMyInvitations()
        } catch (e: Exception) {
            error = e.message ?: "Groups could not be loaded."
        } finally { loading = false }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your communities", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Connect and chat with your groups.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { createDialog = true }, enabled = !working) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(5.dp))
                Text("Create")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!showInvitations, { showInvitations = false }, label = { Text("My groups (\${groups.size})") }, leadingIcon = { Icon(Icons.Default.Groups, null) })
            FilterChip(showInvitations, { showInvitations = true }, label = { Text("Invitations (\${invitations.size})") })
        }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { scope.launch { refresh() } }) { Text("Try again") }
            }
            if (error == null && !showInvitations) {
                if (groups.isEmpty()) EmptyGroupState("No groups yet", "Create a group or accept an invitation to get started.")
                else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(groups, key = { it.conversation.id }) { group ->
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Groups, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(group.conversation.title ?: "Untitled group", fontWeight = FontWeight.SemiBold)
                                        Text("\${group.memberCount} members · \${group.myRole.replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { leaveTarget = group }) { Icon(Icons.Default.ExitToApp, "Leave group") }
                                }
                                group.conversation.description?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                                }
                                OutlinedButton(
                                    onClick = { onOpenGroup(group.conversation.id, group.conversation.title ?: "NEXO Group") },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Open group chat") }
                            }
                        }
                    }
                }
            } else if (error == null) {
                if (invitations.isEmpty()) EmptyGroupState("No pending invitations", "New group invitations will appear here.")
                else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(invitations, key = { it.invitationId }) { invitation ->
                        Card(shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(invitation.groupTitle, fontWeight = FontWeight.SemiBold)
                                Text("You've been invited to join this group.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        modifier = Modifier.weight(1f), enabled = !working,
                                        onClick = { scope.launch {
                                            working = true; error = null
                                            try { GroupRepository.acceptInvitation(invitation.invitationId); refresh() }
                                            catch (e: Exception) { error = e.message ?: "Could not accept invitation." }
                                            finally { working = false }
                                        } }
                                    ) { Text("Accept") }
                                    OutlinedButton(
                                        modifier = Modifier.weight(1f), enabled = !working,
                                        onClick = { scope.launch {
                                            working = true; error = null
                                            try { GroupRepository.declineInvitation(invitation.invitationId); refresh() }
                                            catch (e: Exception) { error = e.message ?: "Could not decline invitation." }
                                            finally { working = false }
                                        } }
                                    ) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createDialog) {
        CreateNexoGroupDialog(
            enabled = !working,
            onDismiss = { createDialog = false },
            onCreate = { title, description ->
                scope.launch {
                    working = true; error = null
                    try {
                        GroupRepository.createGroup(title, description)
                        createDialog = false
                        showInvitations = false
                        refresh()
                    } catch (e: Exception) { error = e.message ?: "Group could not be created." }
                    finally { working = false }
                }
            }
        )
    }

    leaveTarget?.let { group ->
        AlertDialog(
            onDismissRequest = { if (!working) leaveTarget = null },
            title = { Text("Leave group?") },
            text = { Text("You will leave \${group.conversation.title ?: "this group"}. A sole group admin must promote another admin before leaving.") },
            confirmButton = {
                TextButton(enabled = !working, onClick = { scope.launch {
                    working = true; error = null
                    try { GroupRepository.leaveGroup(group.conversation.id); leaveTarget = null; refresh() }
                    catch (e: Exception) { error = e.message ?: "Could not leave group." }
                    finally { working = false }
                } }) { Text("Leave group") }
            },
            dismissButton = { TextButton(enabled = !working, onClick = { leaveTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EmptyGroupState(title: String, message: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Groups, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
        Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(message, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CreateNexoGroupDialog(
    enabled: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create a group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it.take(100); error = null }, label = { Text("Group name") }, singleLine = true, enabled = enabled)
                OutlinedTextField(description, { description = it.take(1000); error = null }, label = { Text("Description (optional)") }, minLines = 2, enabled = enabled)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = enabled, onClick = {
                if (title.isBlank()) error = "Enter a group name."
                else onCreate(title.trim(), description.trim().takeIf { it.isNotEmpty() })
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = enabled) { Text("Cancel") } }
    )
}
