
package com.nexo.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

@Composable
fun SettingsScreen(
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean,
    logoutError: String?,
    onDismissLogoutError: () -> Unit,
    onOpenPrivacySettings: () -> Unit = {}
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showCallDiagnostics by remember { mutableStateOf(false) }
    var diagnosticText by remember { mutableStateOf(CallDiagnostics.exportText()) }
    var databaseAuditEvents by remember { mutableStateOf<List<String>>(emptyList()) }
    val diagnosticsScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    fun refreshDiagnosticsReport() {
        diagnosticText = CallDiagnostics.exportText(databaseAuditEvents)
        diagnosticsScope.launch {
            val result = DiagnosticsRepository.loadRecentDatabaseAudit()
            databaseAuditEvents = if (result.success) {
                result.rows.map { row ->
                    "[" + row.occurredAt + "] table=" + row.tableName + "; operation=" + row.operation +
                        "; changed_columns=" + row.changedColumns.joinToString() + "; transaction_id=" + row.transactionId
                }
            } else {
                listOf("Database audit unavailable: " + (result.error ?: "unknown error"))
            }
            diagnosticText = CallDiagnostics.exportText(databaseAuditEvents)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    refreshDiagnosticsReport()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{row.occurredAt}] table=${'

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{row.tableName}; operation=${'

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{row.operation}; changed_columns=${'

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{row.changedColumns.joinToString()}; transaction_id=${'

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{row.transactionId}"
                }
            } else {
                listOf("Database audit unavailable: ${'

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
}{result.error ?: \"unknown error\"}")
            }
            diagnosticText = CallDiagnostics.exportText(databaseAuditEvents)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DarkMode, contentDescription = null)

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Text("Dark mode", fontWeight = FontWeight.Medium)
                    Text(
                        "Choose your preferred appearance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkModeChange
                )
            }
        }

        SettingsSection(title = "Calling diagnostics") {
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "RealtimeKit diagnostics",
                description = "View app actions, database activity, realtime events, errors and calling diagnostics.",
                onClick = {
                    val actionId = NexoDiagnostics.beginAction("Settings", "Open diagnostics")
                    diagnosticText = CallDiagnostics.exportText()
                    NexoDiagnostics.actionResult(actionId, "completed", "report_opened=true")
                    showCallDiagnostics = true
                }
            )
        }

        NotificationPreferencesSection()
        MessagingReadReceiptPrivacySection()

        SettingsSection(title = "Account") {
            SettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Manage your account details.",
                onClick = {}
            )
        }

        SettingsSection(title = "Privacy & Security") {
            SettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage your privacy preferences.",
                onClick = onOpenPrivacySettings
            )

            SettingsItem(
                icon = Icons.Default.Lock,
                title = "Security",
                description = "Account security options.",
                onClick = {}
            )
        }

        SettingsSection(title = "Legal & Privacy") {
            SettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
        }

        SettingsSection(title = "About NEXO") {
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = {}
            )

            Text(
                text = "Version ${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection(title = "Account Actions") {
            SettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = {
                    showLogoutDialog = true
                }
            )
        }
    }

    if (showCallDiagnostics) {
        AlertDialog(
            onDismissRequest = { showCallDiagnostics = false },
            title = { Text("RealtimeKit diagnostics") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Refresh after reproducing a problem, then copy the report. Private message contents and credentials are not collected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = diagnosticText,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    TextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    TextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isLoggingOut) {
                    showLogoutDialog = false
                }
            },
            icon = {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = null
                )
            },
            title = {
                Text("Log out of NEXO?")
            },
            text = {
                Text(
                    "Are you sure you want to log out? " +
                        "You will need to sign in again to access your account."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    enabled = !isLoggingOut
                ) {
                    if (isLoggingOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    },
                    enabled = !isLoggingOut
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (logoutError != null) {
        AlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                Text(logoutError)
            },
            confirmButton = {
                TextButton(onClick = onDismissLogoutError) {
                    Text("OK")
                }
            }
        )
    }
}


@Composable
private fun NotificationPreferencesSection() {
    val scope = rememberCoroutineScope()
    var preferences by remember { mutableStateOf<NexoNotificationPreferences?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var quietStart by remember { mutableStateOf("22:00") }
    var quietEnd by remember { mutableStateOf("07:00") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        val result = NotificationPreferencesRepository.load()
        if (result.success) {
            preferences = result.data
            result.data?.let {
                quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
            }
        } else {
            errorMessage = result.error ?: "Notification preferences could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        scope.launch {
            isSaving = true
            errorMessage = null
            val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
            if (result.success) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Your change could not be saved."
            }
            isSaving = false
        }
    }

    SettingsSection(title = "Notifications") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        when {
            isLoading && preferences == null -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            }

            preferences == null -> {
                Text(
                    errorMessage ?: "Notification preferences are unavailable.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { scope.launch { loadPreferences() } }) {
                    Text("Try again")
                }
            }

            else -> {
                val current = preferences!!
                NotificationPreferenceRow(
                    title = "Messages",
                    description = "Direct message notifications",
                    checked = current.messagesEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("messages_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Group activity",
                    description = "Messages and activity in your groups",
                    checked = current.groupNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("group_notifications_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Incoming calls",
                    description = "Audio and video call invitations",
                    checked = current.callsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("calls_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Friend requests",
                    description = "New friend requests and responses",
                    checked = current.friendRequestsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("friend_requests_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Reactions",
                    description = "Reactions to your activity",
                    checked = current.reactionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("reactions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Comments",
                    description = "Comments and replies to your activity",
                    checked = current.commentsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("comments_enabled", it) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            val result = NotificationPreferencesRepository.updateQuietHours(enabled, quietStart, quietEnd, current.timezone)
                            if (result.success) preferences = result.data
                            else errorMessage = result.error ?: "Quiet hours could not be saved."
                            isSaving = false
                        }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule (" + current.timezone + ")", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Use 24-hour time. These hours follow the timezone shown above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                errorMessage = null
                                val result = NotificationPreferencesRepository.updateQuietHours(true, quietStart, quietEnd, current.timezone)
                                if (result.success) preferences = result.data
                                else errorMessage = result.error ?: "Quiet hours could not be saved."
                                isSaving = false
                            }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun NotificationPreferenceRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            content()
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontWeight = FontWeight.Medium
            )

            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Open"
        )
    }
}
