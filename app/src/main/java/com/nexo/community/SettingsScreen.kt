
package com.nexo.community

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalContext
import java.io.File

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import io.github.jan.supabase.auth.auth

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
    onOpenPrivacySettings: () -> Unit = {},
    onOpenAccountInformation: () -> Unit = {},
    onAddAccount: () -> Unit = {},
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            "${packageInfo.versionName ?: "Unknown"} (${versionCode})"
        }.getOrDefault("Unavailable")
    }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showAccountSwitcherDialog by remember { mutableStateOf(false) }
    var accountToRemove by remember { mutableStateOf<NexoSavedAccount?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyCheckup by remember { mutableStateOf(false) }
    var showCallDiagnostics by remember { mutableStateOf(false) }
    var canModerateComments by remember { mutableStateOf(false) }
    var showCommentModeration by remember { mutableStateOf(false) }
    var showContentModeration by remember { mutableStateOf(false) }
    var diagnosticText by remember { mutableStateOf(CallDiagnostics.exportText()) }
    var databaseAuditEvents by remember { mutableStateOf<List<String>>(emptyList()) }
    var crashlyticsVerificationStatus by remember { mutableStateOf<String?>(null) }
    var crashlyticsVerificationQueued by remember { mutableStateOf<Boolean?>(null) }
    val isDebuggableBuild = remember(context) {
        isNexoDebuggableBuild(context.applicationInfo.flags)
    }
    val diagnosticsScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    val signedInUserId = NexoSupabase.client.auth.currentUserOrNull()?.id
    LaunchedEffect(signedInUserId) {
        showCommentModeration = false
        showContentModeration = false
        canModerateComments = signedInUserId != null &&
            PostsRepository.isCurrentUserPlatformAdmin().getOrDefault(false)
    }

    LaunchedEffect(isLoggingOut, logoutError) {
        if (!isLoggingOut && logoutError != null) {
            showLogoutDialog = false
        }
    }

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
            .padding(NexoSpacing.md)
            .nexoResponsiveWidth(maxWidth = 960.dp),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.md)
    ) {
        NexoHeadingText(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Manage your NEXO experience.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsGroupHeading("Your account")
        SettingsSection(title = "Account") {
            NexoSettingsItem(
                icon = Icons.Default.Person,
                title = "Account information",
                description = "Edit your profile information and photos.",
                onClick = onOpenAccountInformation
            )
            NexoSettingsItem(
                icon = Icons.Default.People,
                title = "Switch accounts",
                description = "Add another account or switch between saved accounts on this device.",
                onClick = { showAccountSwitcherDialog = true }
            )
        }
        AppUpdateSection()
        SettingsSection(title = "Appearance") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = NexoSpacing.xs),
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
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
            }
        }
        SettingsSection(title = "Account actions") {
            NexoSettingsItem(
                icon = Icons.Default.Logout,
                title = "Log out",
                description = "Sign out of your NEXO account on this device.",
                onClick = { showLogoutDialog = true }
            )
        }

        SettingsGroupHeading("Audience & Visibility")
        SettingsSection(title = "Privacy settings") {
            NexoSettingsItem(
                icon = Icons.Default.Security,
                title = "Privacy settings",
                description = "Manage profile visibility, content audiences, discovery and blocked or restricted members.",
                onClick = onOpenPrivacySettings
            )
        }

        SettingsGroupHeading("Messages & Interactions")
        MessagingReadReceiptPrivacySection()
        if (canModerateComments) {
            SettingsSection(title = "Moderation") {
                NexoSettingsItem(
                    icon = Icons.Default.Security,
                    title = "Comment moderation",
                    description = "Review reports submitted about comments.",
                    onClick = { showCommentModeration = true }
                )
                NexoSettingsItem(
                    icon = Icons.Default.Report,
                    title = "Content moderation",
                    description = "Review reports about posts and attached media, including videos and Reels.",
                    onClick = { showContentModeration = true }
                )
            }
        }

        SettingsGroupHeading("Notifications")
        NotificationPreferencesSection()

        NexoNotificationSoundSettingsCard()
        SystemAnnouncementAdminSection()

        SettingsGroupHeading("Security")
        NexoMfaSettingsSection()
        NexoDeviceSecuritySection()
        SettingsSection(title = "Device & app security") {
            NexoSettingsItem(
                icon = Icons.Default.PhonelinkSetup,
                title = "Device permissions",
                description = "Manage NEXO permissions in Android settings.",
                onClick = {
                    val settingsIntent = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(settingsIntent)
                }
            )
            NexoSettingsItem(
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

        SettingsGroupHeading("Your information")
        SettingsSection(title = "Legal & NEXO information") {
            NexoSettingsItem(
                icon = Icons.Default.Description,
                title = "Terms & Conditions",
                description = "Read the NEXO Terms & Conditions.",
                onClick = onOpenTerms
            )
            NexoDivider()
            NexoSettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Privacy Policy",
                description = "Learn how NEXO handles your information.",
                onClick = onOpenPrivacy
            )
            NexoDivider()
            NexoSettingsItem(
                icon = Icons.Default.Info,
                title = "About NEXO",
                description = "Your World. Your People.",
                onClick = { showAboutDialog = true }
            )
            Text(
                text = "Version ${appVersion.substringBefore(" (")}",
                modifier = Modifier.padding(NexoSpacing.sm),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsGroupHeading("Privacy Checkup")
        SettingsSection(title = "Guided privacy review") {
            Text(
                "Review your audience, discovery, account security and information choices in a short guided walkthrough.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            NexoSettingsItem(
                icon = Icons.Default.PrivacyTip,
                title = "Start Privacy Checkup",
                description = "Walk through four privacy areas using your current settings.",
                onClick = { showPrivacyCheckup = true }
            )
        }
    }

    if (showPrivacyCheckup) {
        NexoPrivacyCheckupDialog(
            onDismiss = { showPrivacyCheckup = false },
            onOpenPrivacySettings = onOpenPrivacySettings
        )
    }

    if (showCommentModeration) {
        NexoCommentModerationDialog(
            onDismiss = { showCommentModeration = false }
        )
    }

    if (showContentModeration) {
        NexoContentModerationDialog(
            onDismiss = { showContentModeration = false }
        )
    }

    if (showAboutDialog) {
        NexoAlertDialog(
            onDismissRequest = { showAboutDialog = false },
            icon = { Icon(Icons.Default.Info, contentDescription = null) },
            title = { Text("About NEXO") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Text("Your World. Your People.", fontWeight = FontWeight.SemiBold)
                    Text("NEXO is a community app for connecting with friends, sharing updates, discovering communities and staying in touch.")
                    Text("Version $appVersion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }

    if (showCallDiagnostics) {
        NexoAlertDialog(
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
                    if (isDebuggableBuild) {
                        Spacer(Modifier.height(NexoSpacing.sm))
                        Text(
                            "Crashlytics delivery check",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Send one labelled non-fatal test report. This will not crash the app. Crashlytics normally uploads non-fatal reports on the next app launch; a queued report is not proof of receipt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NexoOutlinedActionButton(
                            text = "Send Crashlytics test report",
                            onClick = {
                                val actionId = NexoDiagnostics.beginAction(
                                    "Diagnostics",
                                    "Send Crashlytics verification report"
                                )
                                val queued = NexoDiagnostics.queueCrashlyticsVerificationReport()
                                crashlyticsVerificationQueued = queued
                                crashlyticsVerificationStatus = if (queued) {
                                    "Test report queued locally. Close and reopen NEXO with internet access, then check the Crashlytics dashboard."
                                } else {
                                    "The Crashlytics SDK could not queue the test report. Copy the diagnostics report for investigation."
                                }
                                NexoDiagnostics.actionResult(
                                    actionId,
                                    if (queued) "queued" else "failed",
                                    "report_type=debug_non_fatal"
                                )
                                diagnosticText = CallDiagnostics.exportText(databaseAuditEvents)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        crashlyticsVerificationStatus?.let { status ->
                            Text(
                                status,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (crashlyticsVerificationQueued == true) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.sm))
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
                NexoTextButton(onClick = {
                    val actionId = NexoDiagnostics.beginAction("Diagnostics", "Copy report")
                    clipboardManager.setText(AnnotatedString(diagnosticText))
                    NexoDiagnostics.actionResult(actionId, "completed", "clipboard_copy_requested=true")
                }) { Text("Copy report") }
            },
            dismissButton = {
                Row {
                    NexoTextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Clear report")
                        CallDiagnostics.clear()
                        NexoDiagnostics.actionResult(actionId, "completed")
                        diagnosticText = CallDiagnostics.exportText()
                    }) { Text("Clear") }
                    NexoTextButton(onClick = {
                        val actionId = NexoDiagnostics.beginAction("Diagnostics", "Refresh report")
                        diagnosticText = CallDiagnostics.exportText()
                        NexoDiagnostics.actionResult(actionId, "completed", "event_count=${NexoDiagnostics.snapshot().size}")
                    }) { Text("Refresh") }
                    NexoTextButton(onClick = {
                        showCallDiagnostics = false
                    }) { Text("Close") }
                }
            }
        )
    }

    if (showAccountSwitcherDialog) {
        val accounts = NexoSupabase.savedAccounts()
        NexoAlertDialog(
            onDismissRequest = { showAccountSwitcherDialog = false },
            title = { Text("Accounts on this device") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (accounts.isEmpty()) {
                        Text("No saved accounts yet. Add another account to switch between profiles.")
                    }
                    accounts.forEach { account ->
                        NexoSurfaceCard(shape = MaterialTheme.shapes.medium) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(account.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (account.slotId == NexoSupabase.activeAccountSlotId()) {
                                        Text("Current account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (account.slotId != NexoSupabase.activeAccountSlotId()) {
                                    NexoTextButton(onClick = { onSwitchAccount(account.slotId) }) { Text("Switch") }
                                }
                                NexoIconActionButton(
                                    image = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove saved account",
                                    onClick = { accountToRemove = account },
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    NexoOutlinedActionButton(
                        text = "Add another account",
                        onClick = onAddAccount,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showAccountSwitcherDialog = false }) { Text("Done") }
            }
        )
    }

    accountToRemove?.let { account ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { accountToRemove = null },
            title = "Remove saved account?",
            message = "This removes the encrypted sign-in session from this device. The NEXO account and its content will not be deleted.",
            confirmLabel = "Remove account",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                accountToRemove = null
                onRemoveAccount(account.slotId)
            }
        )
    }

    if (showLogoutDialog) {
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!isLoggingOut) showLogoutDialog = false },
            title = "Log out of NEXO?",
            message = "Are you sure you want to log out? You will need to sign in again to access your account.",
            confirmLabel = "Log out",
            dismissLabel = "Cancel",
            destructive = true,
            loading = isLoggingOut,
            onConfirm = { if (!isLoggingOut) onLogout() }
        )
    }

    if (logoutError != null) {
        NexoAlertDialog(
            onDismissRequest = onDismissLogoutError,
            title = {
                Text("Logout unsuccessful")
            },
            text = {
                NexoInlineError(logoutError, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                NexoTextButton(onClick = onDismissLogoutError) {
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
    var quietTimezone by remember { mutableStateOf("Asia/Dhaka") }

    suspend fun loadPreferences() {
        isLoading = true
        errorMessage = null
        try {
            val result = NotificationPreferencesRepository.load()
            if (result.success && result.data != null) {
                preferences = result.data
                result.data.let {
                    quietStart = it.quietHoursStart?.take(5) ?: "22:00"
                    quietEnd = it.quietHoursEnd?.take(5) ?: "07:00"
                    quietTimezone = it.timezone
                }
            } else {
                errorMessage = result.error ?: "Notification preferences could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            errorMessage = "Notification preferences could not be loaded. Please try again."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadPreferences()
    }

    fun updatePreference(key: String, enabled: Boolean) {
        if (isSaving) return
        scope.launch {
            isSaving = true
            errorMessage = null
            try {
                val result = NotificationPreferencesRepository.updateBoolean(key, enabled)
                if (result.success && result.data != null) {
                    preferences = result.data
                } else {
                    errorMessage = result.error ?: "Your change could not be saved."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Your change could not be saved. Please try again."
            } finally {
                isSaving = false
            }
        }
    }

    suspend fun updateQuietHours(enabled: Boolean) {
        if (isSaving) return
        isSaving = true
        errorMessage = null
        try {
            val result = NotificationPreferencesRepository.updateQuietHours(
                enabled,
                quietStart,
                quietEnd,
                quietTimezone
            )
            if (result.success && result.data != null) {
                preferences = result.data
            } else {
                errorMessage = result.error ?: "Quiet hours could not be saved."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            errorMessage = "Quiet hours could not be saved. Please try again."
        } finally {
            isSaving = false
        }
    }

    SettingsSection(title = "Notification preferences") {
        Text(
            "Choose which NEXO activity can send you notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(NexoSpacing.xs))

        when {
            isLoading && preferences == null -> {
                NexoLoadingState(
                    message = "Loading notification preferences",
                    modifier = Modifier.height(100.dp)
                )
            }

            preferences == null -> {
                NexoErrorState(
                    message = errorMessage ?: "Notification preferences are unavailable.",
                    onRetry = { scope.launch { loadPreferences() } }
                )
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
                    title = "New followers",
                    description = "When someone follows your profile",
                    checked = current.followsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("follows_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Mentions and tags",
                    description = "When someone mentions your username in a post or comment",
                    checked = current.mentionsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("mentions_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Birthdays",
                    description = "Birthdays of friends who share their birthday with friends",
                    checked = current.birthdaysEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("birthdays_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "Story views",
                    description = "When someone views one of your active stories",
                    checked = current.storyViewsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("story_views_enabled", it) }
                )
                NotificationPreferenceRow(
                    title = "System announcements",
                    description = "Important NEXO platform updates",
                    checked = current.systemNotificationsEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { updatePreference("system_notifications_enabled", it) }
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
                NexoDivider(modifier = Modifier.padding(vertical = NexoSpacing.xs))
                NotificationPreferenceRow(
                    title = "Quiet hours",
                    description = "Pause push notifications during your chosen hours",
                    checked = current.quietHoursEnabled,
                    enabled = !isSaving,
                    onCheckedChange = { enabled ->
                        scope.launch { updateQuietHours(enabled) }
                    }
                )
                if (current.quietHoursEnabled) {
                    Text("Quiet-hours schedule", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoOutlinedTextField(value = quietStart, onValueChange = { quietStart = it.take(5) }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        NexoOutlinedTextField(value = quietEnd, onValueChange = { quietEnd = it.take(5) }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    NexoOutlinedTextField(
                        value = quietTimezone,
                        onValueChange = { quietTimezone = it.take(64) },
                        label = { Text("Time zone (IANA)") },
                        placeholder = { Text("Asia/Kolkata") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Use 24-hour time and an IANA time zone. Quiet hours pause push alerts; in-app notifications remain in your inbox.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    NexoTextButton(
                        enabled = !isSaving && quietStart.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) && quietEnd.matches(Regex("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")),
                        onClick = {
                            scope.launch { updateQuietHours(true) }
                        }
                    ) { Text("Save quiet-hours schedule") }
                }
                if (isSaving) {
                    NexoLinearProgressIndicator(description = "Saving quiet-hours schedule")
                }
            }
        }

        if (errorMessage != null && preferences != null) {
            Spacer(Modifier.height(6.dp))
            NexoInlineError(errorMessage!!, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AppUpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packageInfo = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    val installedCode = remember {
        androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageInfo).toInt()
    }
    val installedName = packageInfo.versionName ?: "Unknown"

    var update by remember { mutableStateOf<NexoAppUpdateManifest?>(null) }
    var apkFile by remember { mutableStateOf<java.io.File?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Checking for updates…") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmInstall by remember { mutableStateOf(false) }

    fun openAndroidInstaller(file: java.io.File) {
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, AppUpdateRepository.APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (exception: Exception) {
            error = exception.message ?: "Android could not open the package installer."
        }
    }

    val sourcePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val file = apkFile
        if (file != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.canRequestPackageInstalls()
        ) {
            openAndroidInstaller(file)
        } else if (file != null) {
            error = "Allow NEXO to request app installation, then retry."
        }
    }

    suspend fun checkUpdates() {
        checking = true
        error = null
        val result = AppUpdateRepository.checkForUpdate(context)
        result.onSuccess { latest ->
            update = latest
            status = if (latest == null) {
                "You're using the latest available version."
            } else {
                "Version ${latest.versionName} is available."
            }
        }.onFailure { exception ->
            status = "Update check could not be completed."
            error = exception.message ?: "Check your internet connection and try again."
        }
        checking = false
    }

    LaunchedEffect(Unit) {
        checkUpdates()
    }

    SettingsSection(title = "App updates") {
        Text(
            "Installed version: $installedName (code $installedCode)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "NEXO checks for updates when it opens. Downloads are verified, and installation only starts after you approve it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (checking || downloading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexoInlineProgressIndicator(
                    description = if (checking) "Checking for app updates" else "Downloading and verifying app update",
                    size = 18.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(if (checking) "Checking for updates…" else "Downloading and verifying APK…")
            }
        } else {
            Text(status, fontWeight = FontWeight.Medium)
        }

        update?.let { latest ->
            Text(
                "Available: ${latest.versionName} (code ${latest.versionCode})",
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (latest.releaseNotes.isNotBlank()) {
                Text(latest.releaseNotes, style = MaterialTheme.typography.bodySmall)
            }
            if (latest.apkSizeBytes > 0L) {
                val sizeMb = latest.apkSizeBytes / (1024.0 * 1024.0)
                Text(
                    "Download size: ${"%.1f".format(java.util.Locale.getDefault(), sizeMb)} MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        error?.let {
            NexoInlineError(it, modifier = Modifier.fillMaxWidth())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
            NexoOutlinedActionButton(
                text = "Check now",
                enabled = !checking && !downloading,
                onClick = { scope.launch { checkUpdates() } }
            )

            val cachedApk = apkFile?.takeIf { it.exists() }
            if (cachedApk != null) {
                NexoPrimaryButton(
                    text = "Install update",
                    enabled = !checking && !downloading,
                    onClick = { confirmInstall = true }
                )
            } else if (update != null) {
                NexoPrimaryButton(
                    text = "Download update",
                    enabled = !checking && !downloading,
                    onClick = {
                        val selectedUpdate = update ?: return@NexoPrimaryButton
                        scope.launch {
                            downloading = true
                            error = null
                            val result = AppUpdateRepository.downloadAndVerify(context, selectedUpdate)
                            result.onSuccess { file ->
                                apkFile = file
                                status = "Update downloaded and verified."
                                confirmInstall = true
                            }.onFailure { exception ->
                                error = exception.message ?: "The update download failed."
                            }
                            downloading = false
                        }
                    }
                )
            }
        }
    }

    if (confirmInstall && apkFile?.exists() == true) {
        NexoAlertDialog(
            onDismissRequest = { confirmInstall = false },
            title = { Text("Install NEXO update?") },
            text = {
                Text(
                    "The APK has been downloaded and its SHA-256 checksum and package identity were verified. " +
                        "Continue to Android's installer? Android will ask you to confirm the installation too."
                )
            },
            confirmButton = {
                NexoTextButton(onClick = {
                    confirmInstall = false
                    val file = apkFile ?: return@NexoTextButton
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        !context.packageManager.canRequestPackageInstalls()
                    ) {
                        sourcePermissionLauncher.launch(
                            Intent(
                                AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    } else {
                        openAndroidInstaller(file)
                    }
                }) {
                    Text("Continue to installer")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { confirmInstall = false }) {
                    Text("Not now")
                }
            }
        )
    }
}

@Composable
private fun SystemAnnouncementAdminSection() {
    val scope = rememberCoroutineScope()
    var canPublish by remember { mutableStateOf<Boolean?>(null) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isPublishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        canPublish = SystemAnnouncementsRepository.canPublish()
    }

    if (canPublish == true) {
        SettingsSection(title = "Platform announcement") {
            Text(
                "Publish an important update to active NEXO members.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NexoOutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Announcement title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            NexoOutlinedTextField(
                value = body,
                onValueChange = { body = it.take(240) },
                label = { Text("Announcement message") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            NexoPrimaryButton(
                text = "Publish announcement",
                enabled = !isPublishing && title.isNotBlank() && body.isNotBlank(),
                loading = isPublishing,
                onClick = {
                    scope.launch {
                        isPublishing = true
                        errorMessage = null
                        successMessage = null
                        val result = SystemAnnouncementsRepository.publish(title, body)
                        result.onSuccess {
                            title = ""
                            body = ""
                            successMessage = "Announcement published."
                        }.onFailure {
                            errorMessage = it.message ?: "Announcement could not be published."
                        }
                        isPublishing = false
                    }
                }
            )
            if (successMessage != null) Text(successMessage!!, color = MaterialTheme.colorScheme.primary)
            errorMessage?.let {
                NexoInlineError(it, modifier = Modifier.fillMaxWidth())
            }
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
private fun SettingsGroupHeading(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(top = NexoSpacing.xs),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NexoSpacing.md)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(NexoSpacing.xs))

            content()
        }
    }
}

@Composable
internal fun NexoSettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = "Open $title",
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = NexoSpacing.sm),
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
            contentDescription = null
        )
    }
}
