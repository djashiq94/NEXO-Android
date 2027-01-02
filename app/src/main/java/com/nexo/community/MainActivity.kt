
package com.nexo.community

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.mfa.AuthenticatorAssuranceLevel
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch


private const val NEXO_AUTH_CALLBACK_SCHEME = "com.nexo.community"
private const val NEXO_AUTH_CALLBACK_HOST = "login-callback"

class MainActivity : AppCompatActivity() {

    private val verificationCompleted = mutableStateOf(false)
    private val verificationError = mutableStateOf<String?>(null)
    private val passwordRecoveryRequested = mutableStateOf(false)
    private val notificationConversationId = mutableStateOf<String?>(null)
    private val notificationTargetDestination = mutableStateOf<NexoPushDestination?>(null)
    private val notificationTabRequested = mutableStateOf(false)
    private val openCallHistoryRequested = mutableStateOf(false)
    private val accountActionError = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NexoDiagnostics.initialize(applicationContext, packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown")
        NexoPushManager.ensureNotificationChannel(applicationContext)
        handleAuthIntent(intent)
        applyPushIntent(intent)

        setContent {
            NexoFoldableProvider {
                NexoApp(
                    verificationCompleted = verificationCompleted.value,
                    verificationError = verificationError.value,
                    passwordRecoveryRequested = passwordRecoveryRequested.value,
                    notificationConversationId = notificationConversationId.value,
                    notificationTargetDestination = notificationTargetDestination.value,
                    openNotificationsRequested = notificationTabRequested.value,
                    openCallHistoryRequested = openCallHistoryRequested.value,
                    accountActionError = accountActionError.value,
                    onDismissAccountActionError = { accountActionError.value = null },
                    onNotificationConversationHandled = { notificationConversationId.value = null },
                    onNotificationTargetHandled = { notificationTargetDestination.value = null },
                    onNotificationTabRequestHandled = { notificationTabRequested.value = false },
                    onCallHistoryRequested = { openCallHistoryRequested.value = true },
                    onCallHistoryRequestHandled = { openCallHistoryRequested.value = false },
                    onContinueAfterVerification = {
                        verificationCompleted.value = false
                    },
                    onDismissVerificationError = {
                        verificationError.value = null
                    },
                    onPasswordRecoveryCompleted = {
                        passwordRecoveryRequested.value = false
                        verificationCompleted.value = false
                        verificationError.value = null
                    },
                    onAddAccount = {
                        lifecycleScope.launch {
                            try {
                                NexoSupabase.addAccountSlot()
                                recreate()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                accountActionError.value = "Unable to add another account. Please try again."
                            }
                        }
                    },
                    onSwitchAccount = { slotId ->
                        lifecycleScope.launch {
                            try {
                                NexoSupabase.switchAccount(slotId)
                                recreate()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                accountActionError.value = "Unable to switch accounts. Please try again."
                            }
                        }
                    },
                    onRemoveAccount = { slotId ->
                        lifecycleScope.launch {
                            try {
                                NexoSupabase.removeAccount(slotId)
                                recreate()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                accountActionError.value = "Unable to remove this saved account. Please try again."
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
        applyPushIntent(intent)
    }

    private fun applyPushIntent(intent: Intent?) {
        // PendingIntents can outlive the Activity process and can be tapped after
        // an account switch. New push payloads carry the intended recipient, so
        // never route an intent belonging to another account.
        val recipientId = intent?.getStringExtra("recipient_id")
        if (!recipientId.isNullOrBlank()) {
            val currentUserId = NexoSupabase.client.auth.currentUserOrNull()?.id
            if (currentUserId == null || currentUserId != recipientId) {
                notificationConversationId.value = null
                notificationTargetDestination.value = null
                notificationTabRequested.value = false
                openCallHistoryRequested.value = false
                if (intent != null) {
                    setIntent(Intent(intent).apply {
                        removeExtra("recipient_id")
                        removeExtra("event_type")
                        removeExtra("notification_type")
                        removeExtra("conversation_id")
                        removeExtra("target_type")
                        removeExtra("target_id")
                        removeExtra("notification_id")
                    })
                }
                NexoDiagnostics.record(
                    "push_navigation_skipped",
                    "reason=recipient_account_mismatch; authenticated_user_present=" + (currentUserId != null)
                )
                return
            }
        }

        val destination = resolveNexoPushDestination(
            eventType = intent?.getStringExtra("event_type")
                ?: intent?.getStringExtra("notification_type"),
            conversationId = intent?.getStringExtra("conversation_id"),
            targetType = intent?.getStringExtra("target_type"),
            targetId = intent?.getStringExtra("target_id"),
            notificationId = intent?.getStringExtra("notification_id")
        )

        // Clear a previously tapped notification before applying the latest target.
        notificationConversationId.value = null
        notificationTargetDestination.value = null
        notificationTabRequested.value = false
        openCallHistoryRequested.value = false

        when (destination) {
            is NexoPushDestination.Conversation -> {
                notificationConversationId.value = destination.conversationId
            }
            NexoPushDestination.CallHistory -> openCallHistoryRequested.value = true
            NexoPushDestination.Notifications -> notificationTabRequested.value = true
            NexoPushDestination.None -> Unit
            else -> notificationTargetDestination.value = destination
        }

        // A push Intent is a one-shot navigation event. Consume its routing
        // extras after applying them so an account switch/recreate cannot
        // replay a notification that belonged to the previous account.
        if (intent != null) {
            val consumedIntent = Intent(intent).apply {
                removeExtra("recipient_id")
                removeExtra("event_type")
                removeExtra("notification_type")
                removeExtra("conversation_id")
                removeExtra("target_type")
                removeExtra("target_id")
                removeExtra("notification_id")
            }
            setIntent(consumedIntent)
        }
    }

    private fun handleAuthIntent(intent: Intent?) {
        if (intent == null) return

        val callbackUri = intent.data ?: return
        val trustedCallback =
            intent.action == Intent.ACTION_VIEW &&
                callbackUri.scheme.equals(NEXO_AUTH_CALLBACK_SCHEME, ignoreCase = true) &&
                callbackUri.host.equals(NEXO_AUTH_CALLBACK_HOST, ignoreCase = true) &&
                (callbackUri.path.isNullOrEmpty() || callbackUri.path == "/")

        if (!trustedCallback) {
            NexoDiagnostics.record(
                "auth_deeplink_rejected",
                "reason=untrusted_scheme_or_host"
            )
            return
        }

        val fragmentUri = Uri.parse(
            "https://nexo.invalid/?${callbackUri.fragment.orEmpty()}"
        )

        val authType =
            callbackUri?.getQueryParameter("type")
                ?: fragmentUri.getQueryParameter("type")

        val isPasswordRecovery =
            authType.equals("recovery", ignoreCase = true)

        val errorDescription =
            callbackUri?.getQueryParameter("error_description")
                ?: fragmentUri.getQueryParameter("error_description")
                ?: callbackUri?.getQueryParameter("error")
                ?: fragmentUri.getQueryParameter("error")

        if (!errorDescription.isNullOrBlank()) {
            passwordRecoveryRequested.value = false
            verificationCompleted.value = false

            verificationError.value =
                if (
                    errorDescription.contains("expired", ignoreCase = true) ||
                    errorDescription.contains("otp", ignoreCase = true)
                ) {
                    "This link has expired or is no longer valid. Please request a new email link."
                } else {
                    "We couldn't complete this request. Please try again with a new email link."
                }
        }

        // Bind this one-shot deep-link exchange to the account/client that
        // received it. A delayed callback must not change the UI after a switch.
        val callbackClient = NexoSupabase.client
        val callbackSlotId = NexoSupabase.activeAccountSlotId()
        callbackClient.handleDeeplinks(
            intent = intent,
            onSessionSuccess = {
                if (
                    callbackSlotId == NexoSupabase.activeAccountSlotId() &&
                    callbackClient === NexoSupabase.client
                ) {
                    if (isPasswordRecovery) {
                        passwordRecoveryRequested.value = true
                        verificationCompleted.value = false
                        verificationError.value = null
                    } else {
                        verificationCompleted.value = true
                        verificationError.value = null
                        passwordRecoveryRequested.value = false
                    }
                }
            }
        )

        setIntent(Intent(intent).apply {
            data = null
        })
    }
}

private enum class AuthUiState {
    Loading,
    SignedOut,
    MfaRequired,
    SecurityCheckFailed,
    SignedIn
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexoApp(
    verificationCompleted: Boolean,
    verificationError: String?,
    passwordRecoveryRequested: Boolean,
    notificationConversationId: String?,
    notificationTargetDestination: NexoPushDestination?,
    openNotificationsRequested: Boolean,
    openCallHistoryRequested: Boolean,
    accountActionError: String?,
    onDismissAccountActionError: () -> Unit,
    onNotificationConversationHandled: () -> Unit,
    onNotificationTargetHandled: () -> Unit,
    onNotificationTabRequestHandled: () -> Unit,
    onCallHistoryRequested: () -> Unit,
    onCallHistoryRequestHandled: () -> Unit,
    onContinueAfterVerification: () -> Unit,
    onDismissVerificationError: () -> Unit,
    onPasswordRecoveryCompleted: () -> Unit,
    onAddAccount: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(accountActionError) {
        accountActionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            onDismissAccountActionError()
        }
    }
    val availableWindowWidth = LocalConfiguration.current.screenWidthDp.dp
    val foldLayout = LocalNexoFoldLayoutInfo.current
    val useNavigationRail = availableWindowWidth >= 600.dp
    val useTwoPaneMessages = shouldUseNexoTwoPane(
        availableWidth = availableWindowWidth,
        defaultBreakpoint = 840.dp,
        foldLayout = foldLayout
    )
    val messagesPaneGap = resolveNexoTwoPaneGap(1.dp, foldLayout)
    val lifecycleOwner = LocalLifecycleOwner.current

    // Track whether the app is currently in the foreground.
    var appInForeground by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(
                Lifecycle.State.STARTED
            )
        )
    }

    DisposableEffect(lifecycleOwner) {

        val observer = LifecycleEventObserver { _, event ->

            when (event) {

                Lifecycle.Event.ON_START -> {
                    appInForeground = true
                    NexoDiagnostics.record("app_foreground")
                }

                Lifecycle.Event.ON_STOP -> {
                    appInForeground = false
                    NexoDiagnostics.record("app_background")
                }

                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val systemDark = isSystemInDarkTheme()

    var selected by rememberNexoSelectedTab()
    var notificationUnreadCount by remember { mutableStateOf(0L) }
    var messageUnreadCount by remember { mutableStateOf(0L) }
    var focusDiscoverSearch by remember { mutableStateOf(false) }
    var conversationToOpenFromNotification by remember { mutableStateOf(notificationConversationId) }

    var startupAppUpdate by remember { mutableStateOf<NexoAppUpdateManifest?>(null) }

    LaunchedEffect(Unit) {
        startupAppUpdate = AppUpdateRepository.checkForUpdate(context).getOrNull()
    }

    LaunchedEffect(selected) {
        NexoDiagnostics.record("screen_visible", "screen=${selected.name}")
    }

    var showGlobalSearch by rememberSaveable { mutableStateOf(false) }
    var showSavedItems by rememberSaveable { mutableStateOf(false) }
    var showEventsHub by rememberSaveable { mutableStateOf(false) }
    var openEventsCreateInitially by remember { mutableStateOf(false) }
    var showPagesHub by rememberSaveable { mutableStateOf(false) }
    var openPagesCreateInitially by remember { mutableStateOf(false) }
    var showMemoriesHub by rememberSaveable { mutableStateOf(false) }
    var showLiveVideoHub by rememberSaveable { mutableStateOf(false) }
    var openGoLiveInitially by remember { mutableStateOf(false) }
    var activeCommunityFeedGroup by remember { mutableStateOf<NexoGroupSummary?>(null) }
    var showQuickCreateSheet by remember { mutableStateOf(false) }

    val clearAllModalOverlays: () -> Unit = {
        showGlobalSearch = false
        showSavedItems = false
        showEventsHub = false
        openEventsCreateInitially = false
        showPagesHub = false
        openPagesCreateInitially = false
        showMemoriesHub = false
        showLiveVideoHub = false
        openGoLiveInitially = false
        activeCommunityFeedGroup = null
        showQuickCreateSheet = false
    }

    startupAppUpdate?.let { update ->
        NexoAlertDialog(
            onDismissRequest = { startupAppUpdate = null },
            title = { Text("NEXO update available") },
            text = {
                Text(
                    "Version ${update.versionName} is ready. Open Settings to download it. " +
                        "NEXO will always ask before starting installation."
                )
            },
            confirmButton = {
                NexoTextButton(onClick = {
                    startupAppUpdate = null
                    clearAllModalOverlays()
                    selected = NexoTab.Settings
                }) { Text("Open updater") }
            },
            dismissButton = {
                NexoTextButton(onClick = { startupAppUpdate = null }) { Text("Later") }
            }
        )
    }

    // Notification taps must open the Messages tab before its inbox can
    // resolve the target conversation, including when the app was on Home.
    LaunchedEffect(notificationConversationId) {
        if (notificationConversationId != null) {
            clearAllModalOverlays()
            conversationToOpenFromNotification = notificationConversationId
            selected = NexoTab.Messages
        }
    }

    LaunchedEffect(openNotificationsRequested) {
        if (openNotificationsRequested) {
            clearAllModalOverlays()
            selected = NexoTab.Notifications
            onNotificationTabRequestHandled()
        }
    }

    LaunchedEffect(openCallHistoryRequested) {
        if (openCallHistoryRequested) {
            clearAllModalOverlays()
            selected = NexoTab.Messages
        }
    }


    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var themeMode by remember { mutableStateOf(NexoThemeMode.SYSTEM) }
    val dark = themeMode.resolveIsDark(systemDark)

    var themeOwnerId by remember {
        mutableStateOf<String?>(null)
    }
    // Persist the identity key used by the tab-state holder so it can be
    // restored before the authenticated-session flow finishes after recreation.
    var saveableUiOwnerId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    val themePreferences = remember(context) {
        context.getSharedPreferences(
            "nexo_theme_preferences",
            android.content.Context.MODE_PRIVATE
        )
    }

    var editingProfile by remember { mutableStateOf(false) }
    var editingProfilePhotoTarget by remember { mutableStateOf<String?>(null) }

    var editingPrivacySettings by remember {
        mutableStateOf(false)
    }

    var selectedMemberUserId by remember {
        mutableStateOf<String?>(null)
    }

    var selectedConversationId by remember {
        mutableStateOf<String?>(null)
    }

    var selectedConversationUserName by remember {
        mutableStateOf("")
    }

    var selectedConversationOtherUserId by remember {
        mutableStateOf<String?>(null)
    }

    var selectedConversationIsGroup by remember {
        mutableStateOf(false)
    }

    var selectedConversationIsChannel by remember {
        mutableStateOf(false)
    }

    var selectedConversationInitialDraft by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }

    LaunchedEffect(selectedConversationId) {
        if (selectedConversationId == null || selectedConversationInitialDraft?.first != selectedConversationId) {
            selectedConversationInitialDraft = null
        }
    }

    var openGroupInvitationsFromNotification by remember { mutableStateOf(false) }
    var postNotificationTargetId by remember { mutableStateOf<String?>(null) }
    var openPostComposerFromMain by remember { mutableStateOf(false) }
    var openStoryCreatorFromMain by remember { mutableStateOf(false) }
    var openMarketplaceCreateFromMain by remember { mutableStateOf(false) }

    // All transient navigation/selection state below belongs to the active
    // account. Clear it when the saved-account slot changes so a destination
    // from the previous account cannot survive account recreation.
    val activeAccountSlotId = NexoSupabase.activeAccountSlotId()
    LaunchedEffect(activeAccountSlotId) {
        clearAllModalOverlays()
        editingProfile = false
        editingProfilePhotoTarget = null
        conversationToOpenFromNotification = null
        selectedMemberUserId = null
        selectedConversationId = null
        selectedConversationUserName = ""
        selectedConversationOtherUserId = null
        selectedConversationIsGroup = false
        selectedConversationIsChannel = false
        selectedConversationInitialDraft = null
        openGroupInvitationsFromNotification = false
        postNotificationTargetId = null
        openPostComposerFromMain = false
        openStoryCreatorFromMain = false
        openMarketplaceCreateFromMain = false
        focusDiscoverSearch = false
    }

    var authUiState by remember {
        mutableStateOf(AuthUiState.Loading)
    }

    // Guards the authenticated-session notification permission request so the
    // Android 13+ system prompt is launched at most once per Activity lifetime.
    var notificationPermissionRequested by remember {
        mutableStateOf(false)
    }

    // Android 13+ requires an explicit runtime grant before NEXO can display
    // notifications. Ask once after the user is authenticated, not during the
    // sign-in screen, and never loop the prompt after a denial.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        NexoDiagnostics.record(
            "push_notification_permission_result",
            "granted=$granted"
        )
        if (granted) {
            NexoPushManager.ensureNotificationChannel(context.applicationContext)
            NexoPushManager.syncToken(context.applicationContext)
        }
    }

    LaunchedEffect(authUiState) {
        if (authUiState != AuthUiState.SignedIn || Build.VERSION.SDK_INT < 33) {
            return@LaunchedEffect
        }
        val permissionGranted =
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (permissionGranted) {
            NexoDiagnostics.record("push_notification_permission", "status=granted")
            return@LaunchedEffect
        }

        // Let the authenticated home UI settle before showing the system prompt.
        delay(700)
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(notificationTargetDestination, authUiState, activeAccountSlotId) {
        val destination = notificationTargetDestination ?: return@LaunchedEffect
        if (authUiState != AuthUiState.SignedIn) return@LaunchedEffect

        if (destination != NexoPushDestination.None) {
            clearAllModalOverlays()
        }
        when (destination) {
            is NexoPushDestination.Profile -> selectedMemberUserId = destination.userId
            is NexoPushDestination.Post -> {
                postNotificationTargetId = destination.postId
                selected = NexoTab.Home
            }
            is NexoPushDestination.Conversation -> {
                conversationToOpenFromNotification = destination.conversationId
                selected = NexoTab.Messages
            }
            NexoPushDestination.GroupInvitations -> {
                openGroupInvitationsFromNotification = true
                selected = NexoTab.Groups
            }
            NexoPushDestination.Notifications -> selected = NexoTab.Notifications
            NexoPushDestination.CallHistory -> selected = NexoTab.Messages
            NexoPushDestination.None -> Unit
        }
        onNotificationTargetHandled()
    }

    var rememberedAccountId by remember { mutableStateOf<String?>(null) }
    var mfaRequiredFactors by remember { mutableStateOf<List<NexoMfaFactorOption>>(emptyList()) }

    // Keep the Alerts badge current even while another tab is visible.
    LaunchedEffect(authUiState, appInForeground, NexoSupabase.activeAccountSlotId()) {
        if (authUiState != AuthUiState.SignedIn || !appInForeground) {
            if (authUiState != AuthUiState.SignedIn) notificationUnreadCount = 0L
            return@LaunchedEffect
        }
        val userId = MessagingRepository.currentUserId()
        if (userId.isNullOrBlank()) return@LaunchedEffect

        suspend fun refreshNotificationBadge() {
            val result = NotificationsRepository.unreadCount()
            if (result.success) notificationUnreadCount = result.data ?: 0L
        }

        val realtimeClient = NexoSupabase.client
        val channel = realtimeClient.channel("nexo:notifications-badge:$userId")
        val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "member_notifications"
            filter("recipient_id", FilterOperator.EQ, userId)
        }
        val collector = launch {
            changes.collect { action ->
                if (action is PostgresAction.Insert) {
                    val notifType = action.record["notification_type"]?.toString()?.trim('"')
                    if (notifType != "incoming_call" && notifType != "message" && notifType != "group_message") {
                        NexoSoundEngine.playNotificationSound(context)
                    }
                }
                refreshNotificationBadge()
            }
        }
        launch {
            NexoSoundPreferencesStore.refreshFromBackendIfSignedIn(context)
        }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            refreshNotificationBadge()
            while (true) {
                delay(45_000)
                refreshNotificationBadge()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            while (true) {
                delay(45_000)
                refreshNotificationBadge()
            }
        } finally {
            collector.cancel()
            withContext(NonCancellable) {
                try {
                    realtimeClient.realtime.removeChannel(channel)
                } catch (_: Exception) {
                    // Best-effort channel cleanup must not replace the effect's cancellation.
                }
            }
        }
    }
    
    // Keep the Messages badge current across tabs using the authenticated,
    // privacy-filtered unread-count RPC. Realtime events trigger an immediate
    // refresh; the periodic refresh recovers from missed/disconnected events.
    LaunchedEffect(authUiState, appInForeground, NexoSupabase.activeAccountSlotId()) {
        if (authUiState != AuthUiState.SignedIn || !appInForeground) {
            if (authUiState != AuthUiState.SignedIn) messageUnreadCount = 0L
            return@LaunchedEffect
        }
        val userId = MessagingRepository.currentUserId()
        if (userId.isNullOrBlank()) {
            messageUnreadCount = 0L
            return@LaunchedEffect
        }

        suspend fun refreshMessageBadge() {
            val result = MessagingRepository.loadUnreadCounts()
            if (result.success) {
                messageUnreadCount = result.data.orEmpty().sumOf { it.unreadCount.coerceAtLeast(0L) }
            }
        }

        val realtimeClient = NexoSupabase.client
        val channel = realtimeClient.channel("nexo:messages-badge:$userId")
        val newMessages = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
        }
        val membershipUpdates = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "conversation_members"
            filter("user_id", FilterOperator.EQ, userId)
        }
        val messageCollector = launch {
            newMessages.collect { action ->
                val senderId = action.record["sender_id"]?.toString()?.trim('"')
                val msgConversationId = action.record["conversation_id"]?.toString()?.trim('"')
                if (
                    !senderId.isNullOrBlank() &&
                    senderId != userId &&
                    !NexoCallRuntimeState.shouldSuppressMessageSound(msgConversationId)
                ) {
                    NexoSoundEngine.playMessageSound(context)
                }
                refreshMessageBadge()
            }
        }
        val membershipCollector = launch {
            membershipUpdates.collect { refreshMessageBadge() }
        }

        try {
            channel.subscribe(blockUntilSubscribed = true)
            refreshMessageBadge()
            while (true) {
                delay(45_000)
                refreshMessageBadge()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            while (true) {
                delay(45_000)
                refreshMessageBadge()
            }
        } finally {
            messageCollector.cancel()
            membershipCollector.cancel()
            withContext(NonCancellable) {
                try {
                    realtimeClient.realtime.removeChannel(channel)
                } catch (_: Exception) {
                    // Best-effort channel cleanup must not replace the effect's cancellation.
                }
            }
        }
    }



    var legalDocument by remember {
        mutableStateOf<String?>(null)
    }

    var logoutInProgress by remember {
        mutableStateOf(false)
    }

    var logoutError by remember {
        mutableStateOf<String?>(null)
    }

    val navigateToTab: (NexoTab) -> Unit = { destination ->
        val actionId = NexoDiagnostics.beginAction("Navigation", "Open tab")
        NexoDiagnostics.actionResult(actionId, "navigated", "destination=${destination.name}")
        selected = destination
        editingProfile = false
        editingPrivacySettings = false
        clearAllModalOverlays()
        selectedMemberUserId = null
        selectedConversationId = null
        selectedConversationUserName = ""
        selectedConversationOtherUserId = null
        selectedConversationIsGroup = false
        selectedConversationIsChannel = false
        coroutineScope.launch {
            if (drawerState.isOpen) drawerState.close()
        }
    }

    val selectThemeMode: (NexoThemeMode) -> Unit = { mode ->
        themeMode = mode
        NexoThemePreferences.save(themePreferences, themeOwnerId, mode, systemDark)
    }

    val hasFullScreenHubOverlay = showGlobalSearch ||
        showSavedItems ||
        showEventsHub ||
        showPagesHub ||
        showMemoriesHub ||
        showLiveVideoHub ||
        activeCommunityFeedGroup != null

    val showAdaptiveMessages = useTwoPaneMessages &&
        selected == NexoTab.Messages &&
        selectedMemberUserId == null &&
        legalDocument == null &&
        !editingPrivacySettings &&
        !hasFullScreenHubOverlay

    val messagesInboxContent: @Composable () -> Unit = {
        MessagesScreen(
            openConversationId = conversationToOpenFromNotification,
            openCallHistoryRequested = openCallHistoryRequested,
            onCallHistoryRequestHandled = onCallHistoryRequestHandled,
            onNotificationConversationHandled = {
                conversationToOpenFromNotification = null
                onNotificationConversationHandled()
            },
            onOpenConversation = { conversation ->
                selectedConversationId = conversation.conversationId
                selectedConversationUserName = conversation.otherUserName
                selectedConversationIsGroup = conversation.conversationType != "direct"
                selectedConversationIsChannel = conversation.conversationType == "channel"
                selectedConversationOtherUserId =
                    if (conversation.conversationType == "direct") conversation.otherUserId else null
            },
            onOpenConversationById = { conversationId ->
                // Reuse the privacy-filtered, paginated inbox resolver so
                // call-history entries never guess membership or conversation type.
                conversationToOpenFromNotification = conversationId
                selected = NexoTab.Messages
            }
        )
    }

    val selectedChatContent: @Composable () -> Unit = {
        selectedConversationId?.let { conversationId ->
            ChatScreen(
                conversationId = conversationId,
                otherUserName = selectedConversationUserName,
                otherUserId = selectedConversationOtherUserId,
                onOpenProfile = { memberUserId ->
                    selectedConversationId = null
                    selectedConversationInitialDraft = null
                    selectedMemberUserId = memberUserId
                },
                onOpenGroupConversation = { groupId, groupTitle ->
                    selectedMemberUserId = null
                    selectedConversationId = groupId
                    selectedConversationUserName = groupTitle
                    selectedConversationOtherUserId = null
                    selectedConversationIsGroup = true
                    selectedConversationIsChannel = false
                    selectedConversationInitialDraft = null
                    selected = NexoTab.Messages
                },
                isGroupConversation = selectedConversationIsGroup,
                isBroadcastChannel = selectedConversationIsChannel,
                initialDraftText = selectedConversationInitialDraft?.takeIf { it.first == conversationId }?.second,
                onOpenPost = { postId ->
                    selectedConversationId = null
                    selectedConversationUserName = ""
                    selectedConversationOtherUserId = null
                    selectedConversationIsGroup = false
                    selectedConversationIsChannel = false
                    selectedConversationInitialDraft = null
                    selectedMemberUserId = null
                    postNotificationTargetId = postId
                    selected = NexoTab.Home
                },
                onBack = {
                    selectedConversationId = null
                    selectedConversationUserName = ""
                    selectedConversationOtherUserId = null
                    selectedConversationIsGroup = false
                    selectedConversationIsChannel = false
                    selectedConversationInitialDraft = null
                }
            )
        }
    }

    val emptyMessagesSelectionContent: @Composable () -> Unit = {
        NexoEmptyState(
            title = "Your messages",
            message = "Select a conversation from your inbox to open it here.",
            icon = Icons.Default.Chat
        )
    }

    // AUTHENTICATION SESSION. Capture the client/slot pair so a late event from the old account cannot be recorded under a newly selected slot.
    val sessionAccountSlotId = NexoSupabase.activeAccountSlotId()
    val sessionSupabaseClient = NexoSupabase.client

    fun isCurrentSessionOwner(): Boolean =
        sessionAccountSlotId == NexoSupabase.activeAccountSlotId() &&
            sessionSupabaseClient === NexoSupabase.client

    suspend fun evaluateMfaGate() {
        val assurance = sessionSupabaseClient.auth.mfa.getAuthenticatorAssuranceLevel()
        if (!isCurrentSessionOwner()) return
        if (
            requiresMfaChallenge(
                currentIsAal2 = assurance.current == AuthenticatorAssuranceLevel.AAL2,
                nextIsAal2 = assurance.next == AuthenticatorAssuranceLevel.AAL2
            )
        ) {
            val factors = sessionSupabaseClient.auth.mfa.retrieveFactorsForCurrentUser()
                .filter { it.isVerified }
                .map { factor ->
                    NexoMfaFactorOption(
                        id = factor.id,
                        label = factor.friendlyName
                            ?: if (factor.factorType == "totp") "Authenticator app" else "Phone verification",
                        type = factor.factorType
                    )
                }
            if (!isCurrentSessionOwner()) return
            check(factors.isNotEmpty()) { "Your account requires a second factor, but no verified factor is available." }
            mfaRequiredFactors = factors
            authUiState = AuthUiState.MfaRequired
        } else {
            mfaRequiredFactors = emptyList()
            authUiState = AuthUiState.SignedIn
        }
    }

    LaunchedEffect(sessionAccountSlotId, sessionSupabaseClient) {
        sessionSupabaseClient.auth.sessionStatus.collect { status ->
            // A closed/old Supabase client can still have a queued auth event.
            // Never let that event mutate the newly selected account's UI or registry.
            if (!isCurrentSessionOwner()) {
                return@collect
            }

            when (status) {

                is SessionStatus.Authenticated -> {
                    // Fail closed while checking whether this account has opted into MFA.
                    authUiState = AuthUiState.Loading
                    try {
                        evaluateMfaGate()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (securityError: Exception) {
                        mfaRequiredFactors = emptyList()
                        authUiState = AuthUiState.SecurityCheckFailed
                        NexoDiagnostics.record(
                            "mfa_security_check_failed",
                            "reason=${securityError::class.simpleName}"
                        )
                    }

                    if (!isCurrentSessionOwner()) {
                        return@collect
                    }

                    val authenticatedUser = status.session.user
                    val authenticatedUserId = authenticatedUser?.id
                    if (!authenticatedUserId.isNullOrBlank() && saveableUiOwnerId != authenticatedUserId) {
                        saveableUiOwnerId = authenticatedUserId
                        clearAllModalOverlays()
                    }
                    if (!authenticatedUserId.isNullOrBlank() && rememberedAccountId != authenticatedUserId) {
                        NexoSupabase.rememberCurrentAccount(authenticatedUserId, authenticatedUser.email, sessionAccountSlotId)
                        rememberedAccountId = authenticatedUserId
                    }

                    val accountId = MessagingRepository.currentUserId()

                    if (
                        !accountId.isNullOrBlank() &&
                        themeOwnerId != accountId
                    ) {
                        themeOwnerId = accountId
                        themeMode = NexoThemePreferences.load(themePreferences, accountId)
                    }

                    if (authUiState == AuthUiState.SignedIn) {
                        NexoPushManager.syncToken(context.applicationContext)
                    }

                    if (authUiState == AuthUiState.SignedIn &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !notificationPermissionRequested
                    ) {
                        notificationPermissionRequested = true

                        if (
                            context.checkSelfPermission(
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            NexoDiagnostics.record("push_notification_permission_requested", "source=authenticated_session")
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        } else {
                            NexoDiagnostics.record("push_notification_permission_already_granted")
                        }
                    }
                }

                is SessionStatus.NotAuthenticated -> {

                    rememberedAccountId = null
                    mfaRequiredFactors = emptyList()
                    authUiState = AuthUiState.SignedOut

                    themeOwnerId = null
                    saveableUiOwnerId = null
                    themeMode = NexoThemeMode.SYSTEM
                    clearAllModalOverlays()

                    selected = NexoTab.Home
                    editingProfile = false
                    editingPrivacySettings = false
                    selectedMemberUserId = null
                    selectedConversationId = null
                    selectedConversationUserName = ""
                    selectedConversationOtherUserId = null
                    selectedConversationIsGroup = false
                                            selectedConversationIsChannel = false
                    legalDocument = null
                }

                SessionStatus.Initializing -> {
                    // Initial app startup.
                }

                is SessionStatus.RefreshFailure -> {
                    // Do not leave the app on an infinite "Restoring your NEXO session" screen.
                    // A refresh can fail transiently; if a usable local session still exists,
                    // continue into the app and let the SDK retry refresh in the background.
                    val localSession = sessionSupabaseClient.auth.currentSessionOrNull()
                    if (localSession != null) {
                        NexoDiagnostics.record("auth_restore_refresh_failed_with_local_session")
                        try {
                            evaluateMfaGate()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (securityError: Exception) {
                            mfaRequiredFactors = emptyList()
                            authUiState = AuthUiState.SecurityCheckFailed
                            NexoDiagnostics.record(
                                "mfa_security_check_failed",
                                "reason=" + securityError::class.simpleName
                            )
                        }

                        if (!isCurrentSessionOwner()) {
                            return@collect
                        }

                        val localUserId = localSession.user?.id
                        if (!localUserId.isNullOrBlank() && saveableUiOwnerId != localUserId) {
                            saveableUiOwnerId = localUserId
                            clearAllModalOverlays()
                        }
                    } else {
                        if (!isCurrentSessionOwner()) {
                            return@collect
                        }
                        NexoDiagnostics.record("auth_restore_refresh_failed_no_local_session")
                        rememberedAccountId = null
                        mfaRequiredFactors = emptyList()
                        authUiState = AuthUiState.SignedOut
                    }
                }
            }
        }
    }

    // Startup safety net: an auth storage/refresh failure must never strand the UI in Loading forever.
    LaunchedEffect(sessionAccountSlotId, sessionSupabaseClient) {
        delay(8_000)
        if (!isCurrentSessionOwner()) {
            return@LaunchedEffect
        }
        if (authUiState == AuthUiState.Loading) {
            NexoDiagnostics.record("auth_restore_timeout")
            try {
                if (sessionSupabaseClient.auth.currentSessionOrNull() != null) {
                    evaluateMfaGate()
                    if (!isCurrentSessionOwner()) {
                        return@LaunchedEffect
                    }
                    NexoDiagnostics.record("auth_restore_timeout_recovered_from_local_session")
                } else {
                    authUiState = AuthUiState.SignedOut
                    NexoDiagnostics.record("auth_restore_timeout_no_local_session")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (restoreError: Exception) {
                authUiState = AuthUiState.SignedOut
                NexoDiagnostics.record(
                    "auth_restore_timeout_failed",
                    "reason=" + restoreError::class.simpleName
                )
            }
        }
    }

    // ONLINE PRESENCE LIFECYCLE
    //
    // Signed in + foreground = publish online presence.
    // Background or signed out = stop publishing presence.
    //
    // Supabase Realtime also removes presence when the connection
    // is disconnected unexpectedly.

    LaunchedEffect(authUiState, appInForeground, NexoSupabase.activeAccountSlotId()) {

        if (
            authUiState == AuthUiState.SignedIn &&
            appInForeground
        ) {
            val userId = MessagingRepository.currentUserId()

            if (!userId.isNullOrBlank()) {
                try {
                    PresenceRepository.startTracking(userId)

                    android.util.Log.d(
                        "NEXO_PRESENCE",
                        "Online presence started."
                    )

                } catch (e: CancellationException) {
                    throw e

                } catch (e: Exception) {
                    android.util.Log.e(
                        "NEXO_PRESENCE",
                        "Could not start online presence.",
                        e
                    )
                }
            }

        } else {

            try {
                PresenceRepository.stopTracking()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e(
                    "NEXO_PRESENCE",
                    "Could not stop online presence.",
                    e
                )
            }
        }
    }

    // CENTRAL ANDROID BACK NAVIGATION
    //
    // ChatScreen handles its own back action.
    // This handler is disabled while a conversation is open.

    BackHandler(
        enabled = authUiState == AuthUiState.SignedIn &&
            (
                hasFullScreenHubOverlay ||
                (
                    selectedConversationId == null &&
                    (
                        selectedMemberUserId != null ||
                        editingPrivacySettings ||
                        legalDocument != null ||
                        editingProfile ||
                        selected != NexoTab.Home
                    )
                )
            )
    ) {
        when {
            showGlobalSearch -> {
                showGlobalSearch = false
            }

            showSavedItems -> {
                showSavedItems = false
            }

            showEventsHub -> {
                showEventsHub = false
                openEventsCreateInitially = false
            }

            showPagesHub -> {
                showPagesHub = false
                openPagesCreateInitially = false
            }

            showMemoriesHub -> {
                showMemoriesHub = false
            }

            showLiveVideoHub -> {
                showLiveVideoHub = false
                openGoLiveInitially = false
            }

            activeCommunityFeedGroup != null -> {
                activeCommunityFeedGroup = null
            }

            selectedMemberUserId != null -> {
                selectedMemberUserId = null
            }

            editingPrivacySettings -> {
                editingPrivacySettings = false
            }

            legalDocument != null -> {
                legalDocument = null
            }

            editingProfile -> {
                editingProfile = false
            }

            selected != NexoTab.Home -> {
                selected = NexoTab.Home
            }
        }
    }

    // Familiar, restrained social-network surfaces: white cards on a soft
    // neutral canvas, with NEXO blue as the primary interaction color.
    NexoTheme(darkMode = dark) {
        Box(modifier = Modifier.fillMaxSize()) {

        when {

            verificationError != null -> {
                VerificationErrorScreen(
                    message = verificationError,
                    onBackToSignIn = onDismissVerificationError
                )
            }

            passwordRecoveryRequested -> {
                PasswordRecoveryScreen(
                    onCompleted = {
                        selected = NexoTab.Home
                        editingProfile = false
                        editingPrivacySettings = false
                        selectedMemberUserId = null
                        selectedConversationId = null
                        clearAllModalOverlays()
                        onPasswordRecoveryCompleted()
                    }
                )
            }

            verificationCompleted -> {
                EmailVerifiedScreen {
                    selected = NexoTab.Home
                    editingProfile = false
                    editingPrivacySettings = false
                    selectedMemberUserId = null
                    selectedConversationId = null
                    clearAllModalOverlays()
                    onContinueAfterVerification()
                }
            }

            authUiState == AuthUiState.Loading -> {
                SessionLoadingScreen()
            }

            authUiState == AuthUiState.SignedOut -> {
                AuthScreen(
                    onAuthenticated = {
                        selected = NexoTab.Home
                        editingProfile = false
                        editingPrivacySettings = false
                        selectedMemberUserId = null
                        selectedConversationId = null
                        clearAllModalOverlays()
                    },
                    onSwitchSavedAccount = onSwitchAccount
                )
            }

            authUiState == AuthUiState.MfaRequired -> {
                NexoMfaChallengeScreen(
                    factors = mfaRequiredFactors,
                    onVerified = { authUiState = AuthUiState.Loading },
                    onSignOut = {
                        coroutineScope.launch {
                            try {
                                NexoPushManager.unregisterDeviceAndSignOut(context.applicationContext)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                snackbarHostState.showSnackbar("Could not safely sign out. Check your connection and retry.")
                            }
                        }
                    }
                )
            }

            authUiState == AuthUiState.SecurityCheckFailed -> {
                NexoMfaCheckFailedScreen(
                    onRetry = {
                        coroutineScope.launch {
                            authUiState = AuthUiState.Loading
                            try {
                                sessionSupabaseClient.auth.refreshCurrentSession()
                                evaluateMfaGate()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                authUiState = AuthUiState.SecurityCheckFailed
                            }
                        }
                    },
                    onSignOut = {
                        coroutineScope.launch {
                            try {
                                NexoPushManager.unregisterDeviceAndSignOut(context.applicationContext)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                snackbarHostState.showSnackbar("Could not safely sign out. Check your connection and retry.")
                            }
                        }
                    }
                )
            }

            authUiState == AuthUiState.SignedIn -> {

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = selectedConversationId == null &&
                        selectedMemberUserId == null &&
                        legalDocument == null &&
                        !editingPrivacySettings &&
                        !hasFullScreenHubOverlay,
                    drawerContent = {
                        ModalDrawerSheet {
                            NexoFacebookMenuDrawerContent(
                                selectedTab = selected,
                                messageUnreadCount = messageUnreadCount,
                                notificationUnreadCount = notificationUnreadCount,
                                themeMode = themeMode,
                                onSelectTab = navigateToTab,
                                onOpenSaved = {
                                    clearAllModalOverlays()
                                    showSavedItems = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onOpenEvents = {
                                    clearAllModalOverlays()
                                    showEventsHub = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onOpenPages = {
                                    clearAllModalOverlays()
                                    showPagesHub = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onOpenMemories = {
                                    clearAllModalOverlays()
                                    showMemoriesHub = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onOpenLiveVideo = {
                                    clearAllModalOverlays()
                                    showLiveVideoHub = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onOpenGlobalSearch = {
                                    clearAllModalOverlays()
                                    showGlobalSearch = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                    coroutineScope.launch {
                                        if (drawerState.isOpen) drawerState.close()
                                    }
                                },
                                onSelectThemeMode = selectThemeMode
                            )
                        }
                    }
                ) {
                Scaffold(
                    snackbarHost = { NexoSnackbarHost(hostState = snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        if (
                            (selectedConversationId == null || showAdaptiveMessages) &&
                            selectedMemberUserId == null &&
                            legalDocument == null &&
                            !editingPrivacySettings &&
                            !hasFullScreenHubOverlay &&
                            !(!useNavigationRail && selected == NexoTab.Profile && !editingProfile)
                        ) {
                            NexoTopBar(
                                notificationUnreadCount = notificationUnreadCount,
                                messageUnreadCount = messageUnreadCount,
                                onCreate = { showQuickCreateSheet = true },
                                onOpenMenu = { coroutineScope.launch { drawerState.open() } },
                                onSearch = {
                                    val actionId = NexoDiagnostics.beginAction("TopBar", "Discover")
                                    NexoDiagnostics.actionResult(
                                        actionId,
                                        "navigated",
                                        "destination=Discover"
                                    )
                                    clearAllModalOverlays()
                                    showGlobalSearch = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                },
                                onNavigate = navigateToTab
                            )
                        }
                    },

                    bottomBar = {
                        if (
                            !useNavigationRail &&
                            selectedMemberUserId == null &&
                            selectedConversationId == null &&
                            legalDocument == null &&
                            !editingPrivacySettings &&
                            !hasFullScreenHubOverlay
                        ) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = NexoElevation.raised
                            ) {
                                NexoPhonePrimaryDestinations.forEach { tab ->
                                    NavigationBarItem(
                                        selected = selected == tab,
                                        onClick = {
                                            navigateToTab(tab)
                                        },
                                        icon = {
                                            Icon(
                                                when (tab) {
                                                    NexoTab.Home -> Icons.Default.Home
                                                    NexoTab.Videos -> Icons.Default.PlayCircleOutline
                                                    NexoTab.Discover -> Icons.Default.Explore
                                                    NexoTab.Friends -> Icons.Default.People
                                                    NexoTab.Messages -> Icons.Default.Chat
                                                    NexoTab.Groups -> Icons.Default.Groups
                                                    NexoTab.Channels -> Icons.Default.Groups
                                                    NexoTab.Marketplace -> Icons.Default.Store
                                                    NexoTab.Notifications -> Icons.Default.Notifications
                                                    NexoTab.Profile -> Icons.Default.Person
                                                    NexoTab.Settings -> Icons.Default.Settings
                                                },
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->

                    Row(Modifier.fillMaxSize()) {
                        if (
                            useNavigationRail &&
                            selectedMemberUserId == null &&
                            (selectedConversationId == null || showAdaptiveMessages) &&
                            legalDocument == null &&
                            !editingPrivacySettings &&
                            !hasFullScreenHubOverlay
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                NexoPhonePrimaryDestinations.forEach { tab ->
                                    NavigationRailItem(
                                        selected = selected == tab,
                                        onClick = { navigateToTab(tab) },
                                        icon = {
                                            Icon(
                                                when (tab) {
                                                    NexoTab.Home -> Icons.Default.Home
                                                    NexoTab.Videos -> Icons.Default.PlayCircleOutline
                                                    NexoTab.Discover -> Icons.Default.Explore
                                                    NexoTab.Friends -> Icons.Default.People
                                                    NexoTab.Messages -> Icons.Default.Chat
                                                    NexoTab.Groups -> Icons.Default.Groups
                                                    NexoTab.Channels -> Icons.Default.Groups
                                                    NexoTab.Marketplace -> Icons.Default.Store
                                                    NexoTab.Notifications -> Icons.Default.Notifications
                                                    NexoTab.Profile -> Icons.Default.Person
                                                    NexoTab.Settings -> Icons.Default.Settings
                                                },
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        alwaysShowLabel = false
                                    )
                                }
                            }
                        }

                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(
                                    when {
                                        (selectedConversationId != null && !showAdaptiveMessages) ||
                                        hasFullScreenHubOverlay -> PaddingValues(0.dp)
                                        !useNavigationRail &&
                                            selected == NexoTab.Profile &&
                                            !editingProfile &&
                                            selectedMemberUserId == null &&
                                            legalDocument == null &&
                                            !editingPrivacySettings ->
                                            PaddingValues(bottom = padding.calculateBottomPadding())
                                        else -> padding
                                    }
                                )
                        ) {

                            NexoAccountTabContent(
                                accountId = saveableUiOwnerId,
                                tab = selected
                            ) {
                        if (showGlobalSearch) {
                            DiscoverScreen(
                                currentUserId = saveableUiOwnerId,
                                initialCategory = NexoSearchScope.ALL.key,
                                focusSearchInitially = true,
                                showBackButton = true,
                                onBack = { showGlobalSearch = false },
                                onOpenMemberProfile = { memberId ->
                                    showGlobalSearch = false
                                    selectedMemberUserId = memberId
                                },
                                onOpenPost = { postId ->
                                    showGlobalSearch = false
                                    postNotificationTargetId = postId
                                    selected = NexoTab.Home
                                },
                                onOpenMarketplace = {
                                    showGlobalSearch = false
                                    selected = NexoTab.Marketplace
                                },
                                onOpenChannel = { channelId, channelTitle ->
                                    showGlobalSearch = false
                                    coroutineScope.launch {
                                        val joined = try {
                                            ChannelRepository.join(channelId)
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            false
                                        }
                                        if (joined) {
                                            selectedConversationId = channelId
                                            selectedConversationUserName = channelTitle
                                            selectedConversationOtherUserId = null
                                            selectedConversationIsGroup = true
                                            selectedConversationIsChannel = true
                                        } else {
                                            selected = NexoTab.Channels
                                            snackbarHostState.showSnackbar("Open Channels to view $channelTitle.")
                                        }
                                    }
                                }
                            )
                        } else if (showSavedItems) {
                            NexoSavedItemsScreen(
                                onBack = { showSavedItems = false },
                                onOpenPost = { postId ->
                                    showSavedItems = false
                                    postNotificationTargetId = postId
                                    selected = NexoTab.Home
                                },
                                onOpenMarketplace = {
                                    showSavedItems = false
                                    selected = NexoTab.Marketplace
                                },
                                onOpenReels = {
                                    showSavedItems = false
                                    selected = NexoTab.Videos
                                }
                            )
                        } else if (showEventsHub) {
                            NexoEventsScreen(
                                currentUserId = saveableUiOwnerId,
                                openCreateInitially = openEventsCreateInitially,
                                onInitialCreateConsumed = { openEventsCreateInitially = false },
                                onBack = {
                                    showEventsHub = false
                                    openEventsCreateInitially = false
                                }
                            )
                        } else if (showPagesHub) {
                            NexoPagesScreen(
                                currentUserId = saveableUiOwnerId,
                                openCreateInitially = openPagesCreateInitially,
                                onInitialCreateConsumed = { openPagesCreateInitially = false },
                                onBack = {
                                    showPagesHub = false
                                    openPagesCreateInitially = false
                                }
                            )
                        } else if (showMemoriesHub) {
                            NexoMemoriesScreen(
                                currentUserId = saveableUiOwnerId,
                                onBack = { showMemoriesHub = false },
                                onOpenPost = { postId ->
                                    showMemoriesHub = false
                                    postNotificationTargetId = postId
                                    selected = NexoTab.Home
                                }
                            )
                        } else if (showLiveVideoHub) {
                            NexoLiveVideoScreen(
                                currentUserId = saveableUiOwnerId,
                                openGoLiveInitially = openGoLiveInitially,
                                onInitialGoLiveConsumed = { openGoLiveInitially = false },
                                onBack = {
                                    showLiveVideoHub = false
                                    openGoLiveInitially = false
                                }
                            )
                        } else if (activeCommunityFeedGroup != null) {
                            val feedGroup = activeCommunityFeedGroup!!
                            NexoCommunityGroupFeedScreen(
                                group = feedGroup,
                                currentUserId = saveableUiOwnerId,
                                fullScreenInsets = true,
                                onBack = { activeCommunityFeedGroup = null },
                                onOpenGroupChat = {
                                    activeCommunityFeedGroup = null
                                    selectedConversationIsGroup = true
                                    selectedConversationIsChannel = false
                                    selectedConversationId = feedGroup.conversation.id
                                    selectedConversationUserName = feedGroup.conversation.title ?: "NEXO Group"
                                    selectedConversationOtherUserId = null
                                },
                                onOpenMemberProfile = { memberId ->
                                    activeCommunityFeedGroup = null
                                    selectedMemberUserId = memberId
                                }
                            )
                        } else if (
                            selected == NexoTab.Messages &&
                            selectedMemberUserId == null &&
                            legalDocument == null &&
                            !editingPrivacySettings
                        ) {
                            NexoAdaptiveMessagesLayout(
                                useTwoPane = useTwoPaneMessages,
                                conversationSelected = selectedConversationId != null,
                                conversationStateKey = selectedConversationId,
                                paneGap = messagesPaneGap,
                                inboxContent = messagesInboxContent,
                                conversationContent = selectedChatContent,
                                emptySelectionContent = emptyMessagesSelectionContent
                            )
                        } else if (selectedConversationId != null) {
                            selectedChatContent()
                        } else if (editingPrivacySettings) {

                            PrivacySettingsScreen(
                                onBack = {
                                    editingPrivacySettings = false
                                }
                            )

                        } else if (legalDocument != null) {

                            LegalDocumentScreen(
                                title = legalDocument!!,
                                onBack = {
                                    legalDocument = null
                                }
                            )

                        } else if (selectedMemberUserId != null) {

                            NexoMemberProfileRoute(
                                userId = selectedMemberUserId,
                                onBack = {
                                    selectedMemberUserId = null
                                },
                                onOpenConversation = { conversationId, otherUserName ->
                                    selectedConversationId = conversationId
                                    selectedConversationUserName = otherUserName
                                    selectedConversationOtherUserId = selectedMemberUserId
                                    selectedConversationIsGroup = false
                                    selectedConversationIsChannel = false
                                    selectedMemberUserId = null
                                },
                                onOpenMemberProfile = { memberId ->
                                    selectedMemberUserId = memberId
                                },
                                onOpenPost = { postId ->
                                    selectedMemberUserId = null
                                    postNotificationTargetId = postId
                                    selected = NexoTab.Home
                                }
                            )

                        } else {

                            when (selected) {

                                NexoTab.Home -> {
                                    LiveFeedScreen(
                                        onOpenMemberProfile = { selectedMemberUserId = it },
                                        highlightPostId = postNotificationTargetId,
                                        onNotificationPostHandled = { postNotificationTargetId = null },
                                        openPostComposerRequested = openPostComposerFromMain,
                                        onPostComposerRequestHandled = { openPostComposerFromMain = false },
                                        openStoryCreatorRequested = openStoryCreatorFromMain,
                                        onStoryCreatorRequestHandled = { openStoryCreatorFromMain = false },
                                        onOpenPost = { postId ->
                                            postNotificationTargetId = postId
                                            selected = NexoTab.Home
                                        }
                                    )
                                }

                                NexoTab.Videos -> {
                                    NexoShortVideoScreen(
                                        onOpenMemberProfile = { selectedMemberUserId = it },
                                        onOpenPost = { postId ->
                                            postNotificationTargetId = postId
                                            selected = NexoTab.Home
                                        }
                                    )
                                }

                                NexoTab.Discover -> {
                                    DiscoverScreen(
                                        currentUserId = saveableUiOwnerId,
                                        focusSearchInitially = focusDiscoverSearch,
                                        onSearchFocusHandled = { focusDiscoverSearch = false },
                                        onOpenMemberProfile = { memberUserId ->
                                            selectedMemberUserId = memberUserId
                                        },
                                        onOpenPost = { postId ->
                                            postNotificationTargetId = postId
                                            selected = NexoTab.Home
                                        },
                                        onOpenMarketplace = {
                                            selected = NexoTab.Marketplace
                                        },
                                        onOpenChannel = { conversationId, channelTitle ->
                                            selectedConversationId = conversationId
                                            selectedConversationUserName = channelTitle
                                            selectedConversationOtherUserId = null
                                            selectedConversationIsGroup = true
                                            selectedConversationIsChannel = true
                                            selected = NexoTab.Messages
                                        }
                                    )
                                }

                                NexoTab.Friends -> {
                                    FriendsScreen(
                                        onOpenMemberProfile = { memberUserId ->
                                            selectedMemberUserId = memberUserId
                                        },
                                        onOpenConversation = { conversationId, friend ->
                                            selectedConversationIsGroup = false
                                            selectedConversationIsChannel = false
                                            selectedConversationId = conversationId
                                            selectedConversationOtherUserId = friend.userId

                                            selectedConversationUserName =
                                                listOf(
                                                    friend.firstName.orEmpty(),
                                                    friend.lastName.orEmpty()
                                                )
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" ")
                                                    .ifBlank { "NEXO Member" }
                                        }
                                    )
                                }

                                NexoTab.Messages -> messagesInboxContent()

                                NexoTab.Groups -> {
                                    GroupsScreen(
                                        openInvitationsInitially = openGroupInvitationsFromNotification,
                                        onInitialInvitationsShown = { openGroupInvitationsFromNotification = false },
                                        onOpenGroup = { conversationId, groupTitle ->
                                            selectedConversationIsGroup = true
                                            selectedConversationIsChannel = false
                                            selectedConversationId = conversationId
                                            selectedConversationUserName = groupTitle
                                            selectedConversationOtherUserId = null
                                        },
                                        onOpenGroupFeed = { group ->
                                            clearAllModalOverlays()
                                            activeCommunityFeedGroup = group
                                        },
                                        onOpenEvents = {
                                            clearAllModalOverlays()
                                            showEventsHub = true
                                        },
                                        onOpenMemberProfile = { memberId ->
                                            selectedMemberUserId = memberId
                                        }
                                    )
                                }

                                NexoTab.Marketplace -> {
                                    MarketplaceScreen(
                                        onOpenMemberProfile = { selectedMemberUserId = it },
                                        onContactSeller = { sellerId, sellerName, initialDraft ->
                                            coroutineScope.launch {
                                                try {
                                                    val result = MessagingRepository.startDirectConversation(recipientId = sellerId)
                                                    if (result.success && !result.data.isNullOrBlank()) {
                                                        selectedConversationId = result.data
                                                        selectedConversationUserName = sellerName
                                                        selectedConversationOtherUserId = sellerId
                                                        selectedConversationIsGroup = false
                                                        selectedConversationIsChannel = false
                                                        selectedConversationInitialDraft = initialDraft
                                                            .takeIf { it.isNotBlank() }
                                                            ?.let { result.data to it }
                                                    } else {
                                                        selectedMemberUserId = sellerId
                                                    }
                                                } catch (_: Exception) {
                                                    selectedMemberUserId = sellerId
                                                }
                                            }
                                        },
                                        onOpenGroups = { selected = NexoTab.Groups },
                                        onOpenEvents = {
                                            clearAllModalOverlays()
                                            showEventsHub = true
                                        },
                                        onOpenMessagesInbox = { selected = NexoTab.Messages },
                                        onOpenNotifications = { selected = NexoTab.Notifications },
                                        onOpenSettings = { selected = NexoTab.Settings },
                                        openCreateListingRequested = openMarketplaceCreateFromMain,
                                        onCreateListingRequestHandled = { openMarketplaceCreateFromMain = false }
                                    )
                                }

                                NexoTab.Channels -> {


                                    ChannelsScreen(


                                        onOpenChannel = { conversationId, channelTitle ->


                                            selectedConversationId = conversationId


                                            selectedConversationUserName = channelTitle


                                            selectedConversationOtherUserId = null


                                            selectedConversationIsGroup = true


                                            selectedConversationIsChannel = true


                                        }


                                    )


                                }



                                NexoTab.Notifications -> {
                                    NotificationsScreen(
                                        currentUserId = MessagingRepository.currentUserId(),
                                        onOpenDiscover = {
                                            clearAllModalOverlays()
                                            showGlobalSearch = true
                                        },
                                        onOpenNotification = { notification ->
                                            if (notification.notificationType == "missed_call") {
                                                onCallHistoryRequested()
                                                selected = NexoTab.Messages
                                            } else when (notification.targetType) {
                                                "profile" -> {
                                                    (notification.targetId ?: notification.actorId)?.let {
                                                        selectedMemberUserId = it
                                                    }
                                                }
                                                "conversation", "group" -> {
                                                    if (notification.notificationType == "group_invitation") {
                                                        openGroupInvitationsFromNotification = true
                                                        selected = NexoTab.Groups
                                                    } else {
                                                        notification.targetId?.let {
                                                            conversationToOpenFromNotification = it
                                                            selected = NexoTab.Messages
                                                        }
                                                    }
                                                }
                                                "post" -> {
                                                    postNotificationTargetId = notification.targetId
                                                    selected = NexoTab.Home
                                                }
                                                "marketplace", "listing" -> {
                                                    selected = NexoTab.Marketplace
                                                }
                                                else -> {
                                                    if (notification.notificationType == "friend_request" ||
                                                        notification.notificationType == "friend_request_accepted"
                                                    ) {
                                                        (notification.targetId ?: notification.actorId)?.let {
                                                            selectedMemberUserId = it
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }

                                NexoTab.Profile -> {
                                    if (editingProfile) {
                                        EditProfileScreen(
                                            onBack = {
                                                editingProfile = false
                                                editingProfilePhotoTarget = null
                                            },
                                            onSaved = {
                                                editingProfile = false
                                                editingProfilePhotoTarget = null
                                            },
                                            initialPhotoTarget = editingProfilePhotoTarget,
                                            onInitialPhotoTargetConsumed = {
                                                editingProfilePhotoTarget = null
                                            }
                                        )
                                    } else {
                                        ProfileScreen(
                                            onEditProfile = {
                                                editingProfilePhotoTarget = null
                                                editingProfile = true
                                            },
                                            onOpenFriends = {
                                                selected = NexoTab.Friends
                                                selectedMemberUserId = null
                                            },
                                            onCreatePost = {
                                                selected = NexoTab.Home
                                                selectedMemberUserId = null
                                                openPostComposerFromMain = true
                                            },
                                            onOpenDrawer = {
                                                coroutineScope.launch { drawerState.open() }
                                            },
                                            onOpenFeed = {
                                                navigateToTab(NexoTab.Home)
                                            },
                                            onOpenDiscover = {
                                                clearAllModalOverlays()
                                                showGlobalSearch = true
                                                focusDiscoverSearch = true
                                            },
                                            onEditPhotoTarget = { target ->
                                                editingProfilePhotoTarget = target
                                                editingProfile = true
                                            },
                                            onCreateStory = {
                                                navigateToTab(NexoTab.Home)
                                                openStoryCreatorFromMain = true
                                            },
                                            onCreateReel = {
                                                navigateToTab(NexoTab.Videos)
                                            },
                                            onGoLive = {
                                                clearAllModalOverlays()
                                                showLiveVideoHub = true
                                                openGoLiveInitially = true
                                            },
                                            onOpenEventsHub = { createInitially ->
                                                clearAllModalOverlays()
                                                showEventsHub = true
                                                openEventsCreateInitially = createInitially
                                            },
                                            onOpenMemoriesHub = {
                                                clearAllModalOverlays()
                                                showMemoriesHub = true
                                            },
                                            onOpenPrivacySettings = {
                                                editingPrivacySettings = true
                                            },
                                            onOpenMemberProfile = { memberId ->
                                                selectedMemberUserId = memberId
                                            },
                                            onOpenPost = { postId ->
                                                postNotificationTargetId = postId
                                                selected = NexoTab.Home
                                            },
                                            onSwitchAccount = onSwitchAccount,
                                            onAddAccount = onAddAccount
                                        )
                                    }
                                }

                                NexoTab.Settings -> {
                                    SettingsScreen(
                                        onOpenTerms = {
                                            legalDocument = "Terms & Conditions"
                                        },
                                        onOpenPrivacy = {
                                            legalDocument = "Privacy Policy"
                                        },
                                        darkMode = dark,
                                        onDarkModeChange = { newDarkMode ->
                                            selectThemeMode(
                                                if (newDarkMode) NexoThemeMode.DARK else NexoThemeMode.LIGHT
                                            )
                                        },
                                        onLogout = {
                                            if (!logoutInProgress) {
                                                coroutineScope.launch {
                                                    logoutInProgress = true
                                                    logoutError = null

                                                    try {
                                                        // Stop presence before ending the session.
                                                        try {
                                                            PresenceRepository.stopTracking()
                                                        } catch (cancelled: CancellationException) {
                                                            throw cancelled
                                                        } catch (presenceError: Exception) {
                                                            android.util.Log.w(
                                                                "NEXO_PRESENCE",
                                                                "Presence cleanup failed during logout.",
                                                                presenceError
                                                            )
                                                        }

                                                        val signOutCompleted = NexoPushManager.unregisterDeviceAndSignOut(
                                                            context.applicationContext
                                                        )
                                                        if (!signOutCompleted) {
                                                            logoutError = "We couldn't securely unregister this device from notifications. Please check your connection and try logging out again."
                                                            return@launch
                                                        }

                                                    } catch (cancelled: CancellationException) {
                                                        throw cancelled
                                                    } catch (e: Exception) {
                                                        logoutError =
                                                            "We couldn't complete logout. Please check your internet connection and try again."
                                                    } finally {
                                                        logoutInProgress = false
                                                    }
                                                }
                                            }
                                        },
                                        isLoggingOut = logoutInProgress,
                                        logoutError = logoutError,
                                        onDismissLogoutError = {
                                            logoutError = null
                                        },
                                        onOpenPrivacySettings = {
                                            editingPrivacySettings = true
                                        },
                                        onOpenAccountInformation = {
                                            selected = NexoTab.Profile
                                            editingProfile = true
                                        },
                                        onAddAccount = onAddAccount,
                                        onSwitchAccount = onSwitchAccount,
                                        onRemoveAccount = onRemoveAccount
                                    )
                                }
                            }
                        }
                        }
                    }
                        }
                    }
                }
                if (showQuickCreateSheet) {
                    NexoQuickCreateSheet(
                        onDismiss = { showQuickCreateSheet = false },
                        onSelectAction = { action ->
                            when (action) {
                                NexoQuickCreateAction.POST -> {
                                    navigateToTab(NexoTab.Home)
                                    openPostComposerFromMain = true
                                }
                                NexoQuickCreateAction.STORY -> {
                                    navigateToTab(NexoTab.Home)
                                    openStoryCreatorFromMain = true
                                }
                                NexoQuickCreateAction.REEL -> navigateToTab(NexoTab.Videos)
                                NexoQuickCreateAction.LIVE_VIDEO -> {
                                    clearAllModalOverlays()
                                    showLiveVideoHub = true
                                    openGoLiveInitially = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                }
                                NexoQuickCreateAction.EVENT -> {
                                    clearAllModalOverlays()
                                    showEventsHub = true
                                    openEventsCreateInitially = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                }
                                NexoQuickCreateAction.PAGE -> {
                                    clearAllModalOverlays()
                                    showPagesHub = true
                                    openPagesCreateInitially = true
                                    selectedConversationId = null
                                    legalDocument = null
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                }
                                NexoQuickCreateAction.MARKETPLACE_LISTING -> {
                                    navigateToTab(NexoTab.Marketplace)
                                    openMarketplaceCreateFromMain = true
                                }
                                NexoQuickCreateAction.NEW_CHAT -> navigateToTab(NexoTab.Messages)
                                NexoQuickCreateAction.GROUP -> navigateToTab(NexoTab.Groups)
                            }
                        }
                    )
                }
                }
            }
            NexoGlobalIncomingCallHost(
                signedIn = authUiState == AuthUiState.SignedIn,
                appInForeground = appInForeground
            )
        }
    }
}

@Composable
private fun PasswordRecoveryScreen(
    onCompleted: () -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext

    val passwordPattern = remember {
        Regex(
            "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$"
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Text(
                "NEXO",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(24.dp))

            Icon(
                Icons.Default.LockReset,
                contentDescription = "Reset password",
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(20.dp))

            NexoHeadingText(
                "Create a New Password",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(10.dp))

            Text(
                "Enter a new password for your NEXO account.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(26.dp))

            NexoOutlinedTextField(
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    errorMessage = ""
                },
                label = { Text("New password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                )
            )

            Spacer(Modifier.height(14.dp))

            NexoOutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    errorMessage = ""
                },
                label = { Text("Confirm new password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                )
            )

            Spacer(Modifier.height(18.dp))

            NexoSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        "Password requirements",
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(6.dp))

                    Text("• At least 8 characters")
                    Text("• At least one uppercase letter")
                    Text("• At least one lowercase letter")
                    Text("• At least one number")
                    Text("• At least one special character")
                }
            }

            if (errorMessage.isNotBlank()) {
                Spacer(Modifier.height(16.dp))

                Text(
                    nexoUserMessage(errorMessage, "Password could not be updated. Please try again."),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(24.dp))

            NexoPrimaryButton(
                text = "Update Password",
                onClick = {
                    when {
                        !passwordPattern.matches(newPassword) -> {
                            errorMessage =
                                "Your password does not meet all the requirements."
                        }

                        newPassword != confirmPassword -> {
                            errorMessage = "Passwords do not match."
                        }

                        else -> {
                            scope.launch {
                                isLoading = true
                                errorMessage = ""

                                try {
                                    NexoSupabase.client.auth.updateUser {
                                        password = newPassword
                                    }

                                    check(
                                        NexoPushManager.unregisterDeviceAndSignOut(context)
                                    ) {
                                        "Could not safely sign out after the password was updated."
                                    }

                                    onCompleted()

                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (e: Exception) {
                                    errorMessage =
                                        "Password could not be updated. Your recovery link may have expired. Please request a new one."
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                enabled = !isLoading,
                loading = isLoading
            )
        }
    }
}

@Composable
private fun SessionLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        NexoLoadingState(
            message = "Restoring your NEXO session...",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EmailVerifiedScreen(
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(Color(0xFFE4F7EC)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.MarkEmailRead,
                contentDescription = "Email verified",
                tint = Color(0xFF16834A),
                modifier = Modifier.size(56.dp)
            )
        }

        Spacer(Modifier.height(25.dp))

        Text(
            "Email Verified!",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Your email address has been successfully verified.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Welcome to NEXO. Your account is ready.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(30.dp))

        NexoPrimaryButton(
            text = "Continue to NEXO",
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp)
        )
    }
}

@Composable
private fun VerificationErrorScreen(
    message: String,
    onBackToSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.MarkEmailUnread,
            contentDescription = "Verification problem",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(76.dp)
        )

        Spacer(Modifier.height(22.dp))

        Text(
            "Verification Unsuccessful",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            nexoUserMessage(message, "We couldn’t verify your account. Please try again."),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(28.dp))

        NexoPrimaryButton(
            text = "Back to Sign In",
            onClick = onBackToSignIn,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        )
    }
}

@Composable
private fun NexoTopBar(
    notificationUnreadCount: Long,
    messageUnreadCount: Long,
    onCreate: () -> Unit,
    onSearch: () -> Unit,
    onNavigate: (NexoTab) -> Unit,
    onOpenMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            // The custom toolbar replaces Material's TopAppBar, so it must
            // explicitly consume the Android status-bar/cutout inset.
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.nexo_logo),
                contentDescription = "NEXO",
                modifier = Modifier
                    .width(120.dp)
                    .height(34.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.width(6.dp))
            Spacer(Modifier.weight(1f))

            NexoIconActionButton(
                image = Icons.Default.AddCircleOutline,
                contentDescription = "Create post, story, reel, event, page or listing",
                onClick = onCreate
            )

            NexoIconActionButton(
                image = Icons.Default.Search,
                contentDescription = "Discover NEXO",
                onClick = onSearch
            )

            NexoIconActionButton(
                image = Icons.Default.Chat,
                contentDescription = if (messageUnreadCount > 0L) {
                    "Messages, $messageUnreadCount unread"
                } else {
                    "Messages"
                },
                onClick = { onNavigate(NexoTab.Messages) },
                badgeLabel = formatNexoUnreadBadgeCount(messageUnreadCount)
            )

            NexoIconActionButton(
                image = Icons.Default.Notifications,
                contentDescription = if (notificationUnreadCount > 0L) {
                    "Notifications, $notificationUnreadCount unread"
                } else {
                    "Notifications"
                },
                onClick = { onNavigate(NexoTab.Notifications) },
                badgeLabel = formatNexoUnreadBadgeCount(notificationUnreadCount)
            )

            NexoIconActionButton(
                image = Icons.Default.Menu,
                contentDescription = "Open navigation menu",
                onClick = onOpenMenu
            )
        }
        NexoDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    }
}
