package com.nexo.community

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream
import kotlin.math.max


private suspend fun prepareGroupAvatar(context: Context, uri: Uri): ByteArray =
    withContext(Dispatchers.IO) {
        val source = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: throw IllegalStateException("Android could not read this photo.")

        val scale = minOf(1f, 1280f / max(source.width, source.height))
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else source

        var quality = 86
        var bytes: ByteArray
        do {
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            bytes = output.toByteArray()
            quality -= 8
        } while (bytes.size > 5 * 1024 * 1024 && quality >= 46)

        if (bitmap !== source) bitmap.recycle()
        source.recycle()

        require(bytes.size <= 5 * 1024 * 1024) {
            "Please choose a smaller group photo."
        }
        bytes
    }

@Composable
fun GroupsScreen(
    onOpenGroup: (String, String) -> Unit,
    openInvitationsInitially: Boolean = false,
    onInitialInvitationsShown: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<NexoGroupSummary>>(emptyList()) }
    var groupPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var invitations by remember { mutableStateOf<List<NexoGroupInvitation>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showInvitations by remember { mutableStateOf(false) }
    var createDialog by remember { mutableStateOf(false) }
    var leaveTarget by remember { mutableStateOf<NexoGroupSummary?>(null) }
    var manageTarget by remember { mutableStateOf<NexoGroupSummary?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            groups = GroupRepository.loadMyGroups()
            invitations = GroupRepository.loadMyInvitations()
        } catch (e: Exception) {
            error = e.message ?: "Groups could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    // Group avatar paths are private. Resolve short-lived URLs only after the
    // member's active membership has been confirmed by GroupRepository.
    LaunchedEffect(groups.map { it.conversation.id to it.conversation.avatarPath }) {
        val signed = mutableMapOf<String, String>()
        groups.forEach { group ->
            val path = group.conversation.avatarPath?.takeIf { it.isNotBlank() }
                ?: return@forEach
            try {
                GroupRepository.getMyGroupAvatarSignedUrl(group.conversation.id, path)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { signed[group.conversation.id] = it }
            } catch (_: Exception) {
                // Keep the branded initials/icon fallback when a photo is unavailable.
            }
        }
        groupPhotoUrls = signed
    }

    LaunchedEffect(openInvitationsInitially) {
        if (openInvitationsInitially) {
            showInvitations = true
            onInitialInvitationsShown()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
            FilterChip(!showInvitations, { showInvitations = false }, label = { Text("My groups (${groups.size})") }, leadingIcon = { Icon(Icons.Default.Groups, null) })
            FilterChip(showInvitations, { showInvitations = true }, label = { Text("Invitations (${invitations.size})") })
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { scope.launch { refresh() } }) { Text("Try again") }
            }

            if (error == null && !showInvitations) {
                if (groups.isEmpty()) {
                    EmptyGroupState("No groups yet", "Create a group or accept an invitation to get started.")
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(groups, key = { it.conversation.id }) { group ->
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val avatarUrl = groupPhotoUrls[group.conversation.id]
                                        if (avatarUrl != null) {
                                            AsyncImage(
                                                model = avatarUrl,
                                                contentDescription = "${group.conversation.title ?: "Group"} photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(54.dp).clip(CircleShape)
                                            )
                                        } else {
                                            Surface(
                                                modifier = Modifier.size(54.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.Groups,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(29.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                group.conversation.title ?: "Untitled group",
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                "${group.memberCount} members · ${group.myRole.replaceFirstChar { it.uppercase() }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { leaveTarget = group }) { Icon(Icons.Default.ExitToApp, "Leave group") }
                                    }
                                    group.conversation.description?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { manageTarget = group },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Manage") }
                                        Button(
                                            onClick = { onOpenGroup(group.conversation.id, group.conversation.title ?: "NEXO Group") },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Open chat") }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (error == null) {
                if (invitations.isEmpty()) {
                    EmptyGroupState("No pending invitations", "New group invitations will appear here.")
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(invitations, key = { it.invitationId }) { invitation ->
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(invitation.groupTitle, fontWeight = FontWeight.SemiBold)
                                    Text("You've been invited to join this group.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            modifier = Modifier.weight(1f), enabled = !working,
                                            onClick = { scope.launch {
                                                working = true
                                                error = null
                                                try {
                                                    GroupRepository.acceptInvitation(invitation.invitationId)
                                                    refresh()
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Could not accept invitation."
                                                } finally { working = false }
                                            } }
                                        ) { Text("Accept") }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f), enabled = !working,
                                            onClick = { scope.launch {
                                                working = true
                                                error = null
                                                try {
                                                    GroupRepository.declineInvitation(invitation.invitationId)
                                                    refresh()
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Could not decline invitation."
                                                } finally { working = false }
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
    }

    if (createDialog) {
        CreateNexoGroupDialog(
            enabled = !working,
            onDismiss = { createDialog = false },
            onCreate = { title, description ->
                scope.launch {
                    working = true
                    error = null
                    try {
                        GroupRepository.createGroup(title, description)
                        createDialog = false
                        showInvitations = false
                        refresh()
                    } catch (e: Exception) {
                        error = e.message ?: "Group could not be created."
                    } finally { working = false }
                }
            }
        )
    }

    manageTarget?.let { group ->
        GroupManagementDialog(
            group = group,
            onDismiss = { manageTarget = null },
            onChanged = { scope.launch { refresh() } }
        )
    }

    leaveTarget?.let { group ->
        AlertDialog(
            onDismissRequest = { if (!working) leaveTarget = null },
            title = { Text("Leave group?") },
            text = { Text("You will leave ${group.conversation.title ?: "this group"}. A sole group admin must promote another admin before leaving.") },
            confirmButton = {
                TextButton(enabled = !working, onClick = { scope.launch {
                    working = true
                    error = null
                    try {
                        GroupRepository.leaveGroup(group.conversation.id)
                        leaveTarget = null
                        refresh()
                    } catch (e: Exception) {
                        error = e.message ?: "Could not leave group."
                    } finally { working = false }
                } }) { Text("Leave group") }
            },
            dismissButton = { TextButton(enabled = !working, onClick = { leaveTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GroupManagementDialog(
    group: NexoGroupSummary,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isAdmin = group.myRole == "admin"
    var title by remember(group.conversation.id) { mutableStateOf(group.conversation.title.orEmpty()) }
    var description by remember(group.conversation.id) { mutableStateOf(group.conversation.description.orEmpty()) }
    var invitePolicy by remember(group.conversation.id) { mutableStateOf(group.conversation.memberInvitePolicy) }
    var members by remember(group.conversation.id) { mutableStateOf<List<NexoGroupMemberDetails>>(emptyList()) }
    var pending by remember(group.conversation.id) { mutableStateOf<List<NexoPendingGroupInvitation>>(emptyList()) }
    var friends by remember(group.conversation.id) { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var avatarPath by remember(group.conversation.id) { mutableStateOf(group.conversation.avatarPath) }
    val context = LocalContext.current

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                working = true
                error = null
                try {
                    val imageBytes = prepareGroupAvatar(context, uri)
                    val uploadedPath = GroupRepository.uploadGroupAvatar(
                        group.conversation.id,
                        imageBytes
                    )
                    GroupRepository.updateGroupProfile(
                        group.conversation.id,
                        title,
                        description,
                        uploadedPath
                    )
                    avatarPath = uploadedPath
                    onChanged()
                } catch (e: Exception) {
                    error = e.message ?: "Group photo could not be uploaded."
                } finally {
                    working = false
                }
            }
        }
    }

    suspend fun reload() {
        loading = true
        error = null
        try {
            members = GroupRepository.loadGroupMembers(group.conversation.id)
            if (isAdmin) {
                pending = GroupRepository.loadPendingInvitations(group.conversation.id)
            }
            val friendResult = FriendsRepository.loadMyFriends(limit = 100)
            friends = if (friendResult.success) friendResult.friends else emptyList()
        } catch (e: Exception) {
            error = e.message ?: "Group details could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(group.conversation.id) { reload() }

    val memberIds = members.map { it.membership.userId }.toSet()
    val pendingIds = pending.map { it.invitedUserId }.toSet()
    val inviteCandidates = friends.filter { it.userId !in memberIds && it.userId !in pendingIds }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("Manage group") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(group.conversation.title ?: "NEXO Group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (isAdmin) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !working
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        enabled = !working
                    )
                    OutlinedButton(
                        onClick = { avatarPicker.launch("image/*") },
                        enabled = !working,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (avatarPath == null) "Add group photo" else "Change group photo")
                    }
                    Text(
                        "Group photos are stored privately and are only accessible to active group members.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                working = true
                                error = null
                                try {
                                    GroupRepository.updateGroupProfile(
                                        group.conversation.id,
                                        title,
                                        description,
                                        avatarPath
                                    )
                                    onChanged()
                                } catch (e: Exception) {
                                    error = e.message ?: "Group details could not be saved."
                                } finally { working = false }
                            }
                        },
                        enabled = !working && title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save group details") }

                    Text("Who can invite members?", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = invitePolicy == "admins_only",
                            onClick = {
                                scope.launch {
                                    working = true
                                    try {
                                        GroupRepository.setInvitePolicy(group.conversation.id, "admins_only")
                                        invitePolicy = "admins_only"
                                        onChanged()
                                    } catch (e: Exception) {
                                        error = e.message ?: "Invite settings could not be changed."
                                    } finally { working = false }
                                }
                            },
                            enabled = !working,
                            label = { Text("Admins only") }
                        )
                        FilterChip(
                            selected = invitePolicy == "all_members",
                            onClick = {
                                scope.launch {
                                    working = true
                                    try {
                                        GroupRepository.setInvitePolicy(group.conversation.id, "all_members")
                                        invitePolicy = "all_members"
                                        onChanged()
                                    } catch (e: Exception) {
                                        error = e.message ?: "Invite settings could not be changed."
                                    } finally { working = false }
                                }
                            },
                            enabled = !working,
                            label = { Text("All members") }
                        )
                    }
                } else {
                    Text("Group details can only be edited by an admin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Invitation policy: ${if (invitePolicy == "all_members") "All members" else "Admins only"}", style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()
                Text("Members (${members.size})", fontWeight = FontWeight.SemiBold)
                if (loading) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else if (members.isEmpty()) {
                    Text("No member details available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    members.forEach { member ->
                        val memberName = if (member.membership.userId == MessagingRepository.currentUserId()) {
                            "You"
                        } else {
                            listOfNotNull(member.profile?.firstName, member.profile?.lastName)
                                .joinToString(" ")
                                .ifBlank { member.profile?.username ?: "NEXO member" }
                        }
                        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(memberName, fontWeight = FontWeight.Medium)
                                    Text(member.membership.memberRole.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isAdmin && member.membership.userId != MessagingRepository.currentUserId()) {
                                    TextButton(
                                        enabled = !working,
                                        onClick = {
                                            scope.launch {
                                                working = true
                                                error = null
                                                try {
                                                    val newRole = if (member.membership.memberRole == "admin") "member" else "admin"
                                                    GroupRepository.changeMemberRole(group.conversation.id, member.membership.userId, newRole)
                                                    reload()
                                                    onChanged()
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Member role could not be changed."
                                                } finally { working = false }
                                            }
                                        }
                                    ) { Text(if (member.membership.memberRole == "admin") "Demote" else "Promote") }
                                    TextButton(
                                        enabled = !working,
                                        onClick = {
                                            scope.launch {
                                                working = true
                                                error = null
                                                try {
                                                    GroupRepository.removeMember(group.conversation.id, member.membership.userId)
                                                    reload()
                                                    onChanged()
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Member could not be removed."
                                                } finally { working = false }
                                            }
                                        }
                                    ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }

                if (isAdmin || invitePolicy == "all_members") {
                    Text("Invite friends", fontWeight = FontWeight.SemiBold)
                    if (inviteCandidates.isEmpty()) {
                        Text("No friends available to invite right now.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    } else {
                        inviteCandidates.forEach { friend ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                val name = listOfNotNull(friend.firstName, friend.lastName).joinToString(" ").ifBlank { friend.username ?: "NEXO member" }
                                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                TextButton(
                                    enabled = !working,
                                    onClick = {
                                        scope.launch {
                                            working = true
                                            error = null
                                            try {
                                                GroupRepository.inviteMember(group.conversation.id, friend.userId)
                                                reload()
                                                onChanged()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Invitation could not be sent."
                                            } finally { working = false }
                                        }
                                    }
                                ) { Text("Invite") }
                            }
                        }
                    }
                }

                if (isAdmin) {
                    HorizontalDivider()
                    Text("Pending invitations (${pending.size})", fontWeight = FontWeight.SemiBold)
                    if (pending.isEmpty()) {
                        Text("There are no pending invitations.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    } else {
                        pending.forEach { invitation ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                val friend = friends.firstOrNull { it.userId == invitation.invitedUserId }
                                val name = friend?.let {
                                    listOfNotNull(it.firstName, it.lastName).joinToString(" ").ifBlank { it.username ?: "NEXO member" }
                                } ?: "Invited member"
                                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                TextButton(
                                    enabled = !working,
                                    onClick = {
                                        scope.launch {
                                            working = true
                                            error = null
                                            try {
                                                GroupRepository.revokeInvitation(invitation.invitationId)
                                                reload()
                                                onChanged()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Invitation could not be revoked."
                                            } finally { working = false }
                                        }
                                    }
                                ) { Text("Revoke") }
                            }
                        }
                    }
                }

                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (loading) {
                    Text("Loading group information…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !working) { Text("Done") }
        }
    )
}

@Composable
private fun EmptyGroupState(title: String, message: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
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
