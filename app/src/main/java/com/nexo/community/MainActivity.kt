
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

private val NexoBlue = Color(0xFF356AE6)
private val NexoPurple = Color(0xFF7652D6)
private val NexoTeal = Color(0xFF16A6A1)

class MainActivity : AppCompatActivity() {

    private val verificationCompleted = mutableStateOf(false)
    private val verificationError = mutableStateOf<String?>(null)
    private val passwordRecoveryRequested = mutableStateOf(false)
    private val notificationConversationId = mutableStateOf<String?>(null)
    private val notificationTabRequested = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NexoDiagnostics.initialize(applicationContext, packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown")
        NexoPushManager.ensureNotificationChannel(applicationContext)
        handleAuthIntent(intent)
        notificationConversationId.value = intent.getStringExtra("conversation_id")
        notificationTabRequested.value = shouldOpenNotificationTab(intent)

        setContent {
            NexoApp(
                verificationCompleted = verificationCompleted.value,
                verificationError = verificationError.value,
                passwordRecoveryRequested = passwordRecoveryRequested.value,
                notificationConversationId = notificationConversationId.value,
                openNotificationsRequested = notificationTabRequested.value,
                onNotificationConversationHandled = { notificationConversationId.value = null },
                onNotificationTabRequestHandled = { notificationTabRequested.value = false },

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
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
        intent.getStringExtra("conversation_id")?.let { notificationConversationId.value = it }
        if (shouldOpenNotificationTab(intent)) notificationTabRequested.value = true
    }

    private fun shouldOpenNotificationTab(intent: Intent?): Boolean {
        val eventType = intent?.getStringExtra("event_type")?.lowercase()
        return eventType in setOf(
            "friend_request", "friend_request_accepted", "group_invitation",
            "post_comment", "post_reaction", "new_follower", "missed_call", "system_announcement"
        ) || (
            intent?.getStringExtra("notification_id") != null &&
                intent.getStringExtra("conversation_id").isNullOrBlank() &&
                eventType != "incoming_call"
        )
    }

    private fun handleAuthIntent(intent: Intent?) {
        if (intent == null) return

        val callbackUri = intent.data

        val fragmentUri = Uri.parse(
            "https://nexo.invalid/?${callbackUri?.fragment.orEmpty()}"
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

        NexoSupabase.client.handleDeeplinks(
            intent = intent,
            onSessionSuccess = {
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
        )
    }
}

private enum class Tab(val label: String) {
    Home("Home"),
    Videos("Videos"),
    Discover("Discover"),
    Friends("Friends"),
    Messages("Messages"),
    Groups("Groups"),
    Channels("Channels"),
    Notifications("Alerts"),
    Profile("Profile"),
    Settings("Settings"),
    More("More")
}

private enum class AuthUiState {
    Loading,
    SignedOut,
    SignedIn
}

@Composable
private fun NexoApp(
    verificationCompleted: Boolean,
    verificationError: String?,
    passwordRecoveryRequested: Boolean,
    notificationConversationId: String?,
    openNotificationsRequested: Boolean,
    onNotificationConversationHandled: () -> Unit,
    onNotificationTabRequestHandled: () -> Unit,
    onContinueAfterVerification: () -> Unit,
    onDismissVerificationError: () -> Unit,
    onPasswordRecoveryCompleted: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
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

    var selected by remember { mutableStateOf(Tab.Home) }
    var notificationUnreadCount by remember { mutableStateOf(0L) }
    var conversationToOpenFromNotification by remember { mutableStateOf(notificationConversationId) }

    var startupAppUpdate by remember { mutableStateOf<NexoAppUpdateManifest?>(null) }

    LaunchedEffect(Unit) {
        startupAppUpdate = AppUpdateRepository.checkForUpdate(context).getOrNull()
    }

    LaunchedEffect(selected) {
        NexoDiagnostics.record("screen_visible", "screen=${selected.name}")
    }

    startupAppUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { startupAppUpdate = null },
            title = { Text("NEXO update available") },
            text = {
                Text(
                    "Version ${update.versionName} is ready. Open Settings to download it. " +
                        "NEXO will always ask before starting installation."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    startupAppUpdate = null
                    selected = Tab.Settings
                }) { Text("Open updater") }
            },
            dismissButton = {
                TextButton(onClick = { startupAppUpdate = null }) { Text("Later") }
            }
        )
    }

    // Notification taps must open the Messages tab before its inbox can
    // resolve the target conversation, including when the app was on Home.
    LaunchedEffect(notificationConversationId) {
        if (notificationConversationId != null) {
            conversationToOpenFromNotification = notificationConversationId
            selected = Tab.Messages
        }
    }

    LaunchedEffect(openNotificationsRequested) {
        if (openNotificationsRequested) {
            selected = Tab.Notifications
            onNotificationTabRequestHandled()
        }
    }


    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var dark by remember { mutableStateOf(systemDark) }

    var themeOwnerId by remember {
        mutableStateOf<String?>(null)
    }

    val themePreferences = remember(context) {
        context.getSharedPreferences(
            "nexo_theme_preferences",
            android.content.Context.MODE_PRIVATE
        )
    }

    var editingProfile by remember { mutableStateOf(false) }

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

    var openGroupInvitationsFromNotification by remember { mutableStateOf(false) }
    var postNotificationTargetId by remember { mutableStateOf<String?>(null) }

    var authUiState by remember {
        mutableStateOf(AuthUiState.Loading)
    }

    // Keep the Alerts badge current even while another tab is visible.
    LaunchedEffect(authUiState) {
        if (authUiState != AuthUiState.SignedIn) {
            notificationUnreadCount = 0L
            return@LaunchedEffect
        }
        val userId = MessagingRepository.currentUserId()
        if (userId.isNullOrBlank()) return@LaunchedEffect

        suspend fun refreshNotificationBadge() {
            val result = NotificationsRepository.unreadCount()
            if (result.success) notificationUnreadCount = result.data ?: 0L
        }

        val channel = NexoSupabase.client.channel("nexo:notifications-badge:$userId")
        val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "member_notifications"
            filter("recipient_id", FilterOperator.EQ, userId)
        }
        val collector = launch {
            changes.collect { refreshNotificationBadge() }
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
            try {
                NexoSupabase.client.realtime.removeChannel(channel)
            } catch (_: Exception) {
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

    val navigateToTab: (Tab) -> Unit = { destination ->
        val actionId = NexoDiagnostics.beginAction("Navigation", "Open tab")
        NexoDiagnostics.actionResult(actionId, "navigated", "destination=${destination.name}")
        selected = destination
        editingProfile = false
        editingPrivacySettings = false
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

    val toggleTheme: () -> Unit = {
        val newDarkMode = !dark
        dark = newDarkMode
        themeOwnerId?.let { accountId ->
            themePreferences.edit()
                .putBoolean("dark_mode_$accountId", newDarkMode)
                .apply()
        }
    }

    var notificationPermissionRequested by remember {
        mutableStateOf(false)
    }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            NexoDiagnostics.record("push_notification_permission_result", "granted=$isGranted")
        }

    // AUTHENTICATION SESSION
    LaunchedEffect(Unit) {
        NexoSupabase.client.auth.sessionStatus.collect { status ->
            when (status) {

                is SessionStatus.Authenticated -> {

                    val accountId = MessagingRepository.currentUserId()

                    if (
                        !accountId.isNullOrBlank() &&
                        themeOwnerId != accountId
                    ) {
                        themeOwnerId = accountId

                        dark = themePreferences.getBoolean(
                            "dark_mode_$accountId",
                            systemDark
                        )
                    }

                    authUiState = AuthUiState.SignedIn

                    NexoPushManager.syncToken(context.applicationContext)

                    if (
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

                    authUiState = AuthUiState.SignedOut

                    themeOwnerId = null
                    dark = systemDark

                    selected = Tab.Home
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
                    // Keep current UI while Supabase handles refresh.
                }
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

    LaunchedEffect(authUiState, appInForeground) {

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
            selectedConversationId == null &&
            (
                selectedMemberUserId != null ||
                editingPrivacySettings ||
                legalDocument != null ||
                editingProfile ||
                selected != Tab.Home
            )
    ) {
        when {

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

            selected != Tab.Home -> {
                selected = Tab.Home
            }
        }
    }

    // Familiar, restrained social-network surfaces: white cards on a soft
    // neutral canvas, with NEXO blue as the primary interaction color.
    val colorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF4599FF),
            secondary = Color(0xFFB0B3B8),
            tertiary = Color(0xFF57C7C2),
            background = Color(0xFF18191A),
            surface = Color(0xFF242526),
            surfaceVariant = Color(0xFF3A3B3C),
            onBackground = Color(0xFFE4E6EB),
            onSurface = Color(0xFFE4E6EB),
            onSurfaceVariant = Color(0xFFB0B3B8)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0866FF),
            secondary = Color(0xFF65676B),
            tertiary = NexoTeal,
            background = Color(0xFFF0F2F5),
            surface = Color.White,
            surfaceVariant = Color(0xFFE4E6EB),
            onBackground = Color(0xFF1C1E21),
            onSurface = Color(0xFF1C1E21),
            onSurfaceVariant = Color(0xFF65676B)
        )
    }

    val nexoShapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp)
    )

    MaterialTheme(colorScheme = colorScheme, shapes = nexoShapes) {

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
                        selected = Tab.Home
                        editingProfile = false
                        editingPrivacySettings = false
                        selectedMemberUserId = null
                        selectedConversationId = null
                        onPasswordRecoveryCompleted()
                    }
                )
            }

            verificationCompleted -> {
                EmailVerifiedScreen {
                    authUiState = AuthUiState.SignedIn
                    selected = Tab.Home
                    editingProfile = false
                    editingPrivacySettings = false
                    selectedMemberUserId = null
                    selectedConversationId = null
                    onContinueAfterVerification()
                }
            }

            authUiState == AuthUiState.Loading -> {
                SessionLoadingScreen()
            }

            authUiState == AuthUiState.SignedOut -> {
                AuthScreen(
                    onAuthenticated = {
                        authUiState = AuthUiState.SignedIn
                        selected = Tab.Home
                        editingProfile = false
                        editingPrivacySettings = false
                        selectedMemberUserId = null
                        selectedConversationId = null
                    }
                )
            }

            authUiState == AuthUiState.SignedIn -> {

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = selectedConversationId == null &&
                        selectedMemberUserId == null &&
                        legalDocument == null &&
                        !editingPrivacySettings,
                    drawerContent = {
                        ModalDrawerSheet {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.nexo_logo),
                                    contentDescription = "NEXO",
                                    modifier = Modifier.size(48.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "NEXO",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "Your World. Your People.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                "EXPLORE",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            NavigationDrawerItem(
                                label = { Text("Discover people") },
                                selected = selected == Tab.Discover,
                                icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                                onClick = { navigateToTab(Tab.Discover) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text("Broadcast channels") },
                                selected = selected == Tab.Channels,
                                icon = { Icon(Icons.Default.Groups, contentDescription = null) },
                                onClick = { navigateToTab(Tab.Channels) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text(
                                "YOUR ACTIVITY",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            NavigationDrawerItem(
                                label = { Text("Notifications") },
                                selected = selected == Tab.Notifications,
                                icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                                badge = {
                                    if (notificationUnreadCount > 0L) {
                                        Badge {
                                            Text(if (notificationUnreadCount > 99L) "99+" else notificationUnreadCount.toString())
                                        }
                                    }
                                },
                                onClick = { navigateToTab(Tab.Notifications) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text(
                                "PREFERENCES",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                            NavigationDrawerItem(
                                label = { Text("Settings & privacy") },
                                selected = selected == Tab.Settings,
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = { navigateToTab(Tab.Settings) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            NavigationDrawerItem(
                                label = { Text(if (dark) "Switch to light mode" else "Switch to dark mode") },
                                selected = false,
                                icon = {
                                    Icon(
                                        if (dark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = null
                                    )
                                },
                                onClick = toggleTheme,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                ) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,

                    bottomBar = {
                        if (
                            selectedMemberUserId == null &&
                            selectedConversationId == null &&
                            legalDocument == null &&
                            !editingPrivacySettings
                        ) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp
                            ) {
                                listOf(Tab.Home, Tab.Friends, Tab.Videos, Tab.Groups, Tab.Profile).forEach { tab ->
                                    NavigationBarItem(
                                        selected = tab != Tab.More && selected == tab,
                                        onClick = {
                                            navigateToTab(tab)
                                        },
                                        icon = {
                                            Icon(
                                                when (tab) {
                                                    Tab.Home -> Icons.Default.Home
                                                    Tab.Videos -> Icons.Default.PlayCircleOutline
                                                    Tab.Discover -> Icons.Default.Explore
                                                    Tab.Friends -> Icons.Default.People
                                                    Tab.Messages -> Icons.Default.Chat
                                                    Tab.Groups -> Icons.Default.Groups
                                                     Tab.Channels -> Icons.Default.Groups
                                                    Tab.Notifications -> Icons.Default.Notifications
                                                    Tab.Profile -> Icons.Default.Person
                                                    Tab.Settings -> Icons.Default.Settings
                                                    Tab.More -> Icons.Default.MoreHoriz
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

                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(
                                if (selectedConversationId != null) {
                                    PaddingValues(0.dp)
                                } else {
                                    padding
                                }
                            )
                    ) {

                        if (selectedConversationId != null) {

                            ChatScreen(
                                conversationId = selectedConversationId!!,
                                otherUserName = selectedConversationUserName,
                                otherUserId = selectedConversationOtherUserId,
                                isGroupConversation = selectedConversationIsGroup,
                                isBroadcastChannel = selectedConversationIsChannel,
                                onOpenPost = { postId ->
                                    selectedConversationId = null
                                    selectedConversationUserName = ""
                                    selectedConversationOtherUserId = null
                                    selectedConversationIsGroup = false
                                    selectedConversationIsChannel = false
                                    selectedMemberUserId = null
                                    postNotificationTargetId = postId
                                    selected = Tab.Home
                                },
                                onBack = {
                                    selectedConversationId = null
                                    selectedConversationUserName = ""
                                    selectedConversationOtherUserId = null
                                    selectedConversationIsGroup = false
                                            selectedConversationIsChannel = false
                                }
                            )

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

                            OtherUserProfileScreen(
                                userId = selectedMemberUserId!!,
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
                                }
                            )

                        } else {

                            NexoTopBar(
                                notificationUnreadCount = notificationUnreadCount,
                                onOpenMenu = { coroutineScope.launch { drawerState.open() } },
                                onSearch = {
                                    val actionId = NexoDiagnostics.beginAction("TopBar", "Search")
                                    NexoDiagnostics.actionResult(actionId, "navigated", "destination=Discover")
                                    selected = Tab.Discover
                                    editingProfile = false
                                    editingPrivacySettings = false
                                    selectedMemberUserId = null
                                },
                                onNavigate = navigateToTab
                            )

                            when (selected) {

                                Tab.Home -> {
                                    LiveFeedScreen(
                                        onOpenMemberProfile = { selectedMemberUserId = it },
                                        highlightPostId = postNotificationTargetId,
                                        onNotificationPostHandled = { postNotificationTargetId = null }
                                    )
                                }

                                Tab.Videos -> {
                                    NexoShortVideoScreen(
                                        onOpenMemberProfile = { selectedMemberUserId = it },
                                        onOpenPost = { postId ->
                                            postNotificationTargetId = postId
                                            selected = Tab.Home
                                        }
                                    )
                                }

                                Tab.Discover -> {
                                    DiscoverScreen(
                                        onOpenMemberProfile = { memberUserId ->
                                            selectedMemberUserId = memberUserId
                                        }
                                    )
                                }

                                Tab.Friends -> {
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

                                Tab.Messages -> {
                                    MessagesScreen(
                                        openConversationId = conversationToOpenFromNotification,
                                        onNotificationConversationHandled = {
                                            conversationToOpenFromNotification = null
                                            onNotificationConversationHandled()
                                        },
                                        onOpenConversation = { conversation ->
                                            selectedConversationId = conversation.conversationId
                                            selectedConversationUserName = conversation.otherUserName
                                            selectedConversationIsGroup =
                                                conversation.conversationType != "direct"
                                            selectedConversationIsChannel =
                                                conversation.conversationType == "channel"
                                            selectedConversationOtherUserId =
                                                if (conversation.conversationType == "direct") conversation.otherUserId else null
                                        }
                                    )
                                }

                                Tab.Groups -> {
                                    GroupsScreen(
                                        openInvitationsInitially = openGroupInvitationsFromNotification,
                                        onInitialInvitationsShown = { openGroupInvitationsFromNotification = false },
                                        onOpenGroup = { conversationId, groupTitle ->
                                            selectedConversationIsGroup = true
                                            selectedConversationIsChannel = false
                                            selectedConversationId = conversationId
                                            selectedConversationUserName = groupTitle
                                            selectedConversationOtherUserId = null
                                        }
                                    )
                                }

                                Tab.Channels -> {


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



                                Tab.Notifications -> {
                                    NotificationsScreen(
                                        onOpenNotification = { notification ->
                                            when (notification.targetType) {
                                                "profile" -> {
                                                    notification.targetId?.let { selectedMemberUserId = it }
                                                }
                                                "conversation", "group" -> {
                                                    if (notification.notificationType == "group_invitation") {
                                                        openGroupInvitationsFromNotification = true
                                                        selected = Tab.Groups
                                                    } else {
                                                        notification.targetId?.let {
                                                            conversationToOpenFromNotification = it
                                                            selected = Tab.Messages
                                                        }
                                                    }
                                                }
                                                "post" -> {
                                                    postNotificationTargetId = notification.targetId
                                                    selected = Tab.Home
                                                }
                                                else -> Unit
                                            }
                                        }
                                    )
                                }

                                Tab.Profile -> {
                                    if (editingProfile) {
                                        EditProfileScreen(
                                            onBack = {
                                                editingProfile = false
                                            },
                                            onSaved = {
                                                editingProfile = false
                                            }
                                        )
                                    } else {
                                        ProfileScreen(
                                            onEditProfile = {
                                                editingProfile = true
                                            },
                                            onOpenFriends = {
                                                selected = Tab.Friends
                                                selectedMemberUserId = null
                                            },
                                            onCreatePost = {
                                                selected = Tab.Home
                                                selectedMemberUserId = null
                                            }
                                        )
                                    }
                                }

                                Tab.More -> {
                                    LiveFeedScreen(onOpenMemberProfile = { selectedMemberUserId = it })
                                }

                                Tab.Settings -> {
                                    SettingsScreen(
                                        onOpenTerms = {
                                            legalDocument = "Terms & Conditions"
                                        },
                                        onOpenPrivacy = {
                                            legalDocument = "Privacy Policy"
                                        },
                                        darkMode = dark,
                                        onDarkModeChange = { newDarkMode ->

                                            dark = newDarkMode

                                            themeOwnerId?.let { accountId ->
                                                themePreferences.edit()
                                                    .putBoolean(
                                                        "dark_mode_$accountId",
                                                        newDarkMode
                                                    )
                                                    .apply()
                                            }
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
                                                        } catch (presenceError: Exception) {
                                                            android.util.Log.w(
                                                                "NEXO_PRESENCE",
                                                                "Presence cleanup failed during logout.",
                                                                presenceError
                                                            )
                                                        }

                                                        val pushDeviceRemoved = NexoPushManager.unregisterCurrentDevice(
                                                            context.applicationContext
                                                        )
                                                        if (!pushDeviceRemoved) {
                                                            logoutError = "We couldn't unregister this device from notifications. Please check your connection and try logging out again."
                                                            return@launch
                                                        }

                                                        NexoSupabase.client.auth.signOut()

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
                                            selected = Tab.Profile
                                            editingProfile = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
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

            Text(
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

            OutlinedTextField(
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

            OutlinedTextField(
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

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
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
                    errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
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

                                    NexoSupabase.client.auth.signOut()

                                    onCompleted()

                                } catch (e: Exception) {
                                    errorMessage =
                                        e.message
                                            ?: "Password could not be updated. Your recovery link may have expired. Please request a new one."
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "Update Password",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionLoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()

        Spacer(Modifier.height(18.dp))

        Text(
            "Restoring your NEXO session...",
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Your email address has been successfully verified.",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Welcome to NEXO. Your account is ready.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(30.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(15.dp)
        ) {
            Text(
                "Continue to NEXO",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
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
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onBackToSignIn,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Back to Sign In")
        }
    }
}

@Composable
private fun NexoTopBar(
    notificationUnreadCount: Long,
    onSearch: () -> Unit,
    onNavigate: (Tab) -> Unit,
    onOpenMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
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
                    .size(36.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "NEXO",
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 25.sp,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = (-0.6).sp
            )

            IconButton(onClick = onSearch) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "Search NEXO",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(onClick = { onNavigate(Tab.Messages) }) {
                Icon(
                    Icons.Default.Chat,
                    contentDescription = "Messages",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Box {
                IconButton(onClick = { onNavigate(Tab.Notifications) }) {
                    Box {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = if (notificationUnreadCount > 0L) {
                                "Notifications, $notificationUnreadCount unread"
                            } else {
                                "Notifications"
                            },
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        if (notificationUnreadCount > 0L) {
                            Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                                Text(
                                    if (notificationUnreadCount > 99L) "99+"
                                    else notificationUnreadCount.toString()
                                )
                            }
                        }
                    }
                }
            }

            IconButton(onClick = onOpenMenu) {
                Icon(
                    Icons.Default.Menu,
                    contentDescription = "Open navigation menu",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    }
}

private data class DemoPost(
    val name: String,
    val handle: String,
    val time: String,
    val text: String,
    val initials: String,
    val likes: String,
    val comments: String
)

@Composable
private fun FeedScreen() {
    var draft by remember { mutableStateOf("") }

    val posts = listOf(
        DemoPost(
            "NEXO Community",
            "@nexo",
            "Just now",
            "Welcome to NEXO — a place to connect with friends, family and communities. This is a sample preview post.",
            "N",
            "128",
            "24"
        ),
        DemoPost(
            "Ayesha Rahman",
            "@ayesha",
            "2 hours ago",
            "A little progress every day adds up to something wonderful. What is everyone working on this week?",
            "A",
            "46",
            "8"
        ),
        DemoPost(
            "Travel & Discovery",
            "@travelcommunity",
            "Yesterday",
            "Share your favorite places, travel memories and local recommendations with the community.",
            "T",
            "73",
            "15"
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 14.dp,
            bottom = 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text(
                        "Your community, together.",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "See what's happening across your NEXO world.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("What's on your mind?")
                        },
                        minLines = 2,
                        shape = RoundedCornerShape(15.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AssistChip(
                            onClick = {},
                            label = { Text("Photo") },
                            leadingIcon = {
                                Icon(Icons.Default.Image, null)
                            }
                        )

                        Spacer(Modifier.width(7.dp))

                        AssistChip(
                            onClick = {},
                            label = { Text("Video") },
                            leadingIcon = {
                                Icon(Icons.Default.Videocam, null)
                            }
                        )

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = {},
                            enabled = draft.isNotBlank()
                        ) {
                            Text("Post")
                        }
                    }

                    Text(
                        "Preview only: publishing will be connected to the NEXO backend.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                "Your feed",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(
            count = posts.size,
            key = { index -> index }
        ) { index ->
            PostCard(posts[index])
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    "This starter build uses sample content. Live feeds, messaging, uploads and notifications require backend integration.",
                    Modifier.padding(15.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PostCard(post: DemoPost) {
    var liked by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.initials)

                Spacer(Modifier.width(10.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        post.name,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        "${post.handle} · ${post.time}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = {}) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = "More post options"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                post.text,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            Spacer(Modifier.height(13.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { liked = !liked }
                ) {
                    Icon(
                        if (liked) Icons.Default.Favorite
                        else Icons.Default.FavoriteBorder,
                        null,
                        tint = if (liked) Color(0xFFE25378)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.width(5.dp))
                    Text(if (liked) "Liked" else "Like")
                }

                TextButton(onClick = {}) {
                    Icon(Icons.Default.ModeComment, null)
                    Spacer(Modifier.width(5.dp))
                    Text(post.comments)
                }

                TextButton(onClick = {}) {
                    Icon(Icons.Default.Share, null)
                    Spacer(Modifier.width(5.dp))
                    Text("Share")
                }
            }

            Text(
                "${post.likes} reactions · ${post.comments} comments",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Avatar(initials: String) {
    Box(
        Modifier
            .size(43.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(NexoPurple, NexoBlue)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SimpleScreen(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            null,
            modifier = Modifier.size(54.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(15.dp))

        Text(
            title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            description,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))

        Text(
            "This module is planned for the next development phase.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
