package com.nexo.community

import kotlinx.coroutines.CancellationException
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.mfa.FactorType
import io.github.jan.supabase.auth.user.UserMfaFactor
import kotlinx.coroutines.launch

private data class NexoMfaEnrollment(
    val factorId: String,
    val secret: String,
    val uri: String,
    val challengeId: String
)

data class NexoMfaFactorOption(
    val id: String,
    val label: String,
    val type: String
)

/**
 * Opt-in TOTP enrollment and factor management. Supabase Auth remains the
 * source of truth; the app never stores the authenticator secret locally.
 */
@Composable
fun NexoMfaSettingsSection() {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var factors by remember { mutableStateOf<List<UserMfaFactor>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var setup by remember { mutableStateOf<NexoMfaEnrollment?>(null) }
    var verificationCode by remember { mutableStateOf("") }
    var factorToRemove by remember { mutableStateOf<UserMfaFactor?>(null) }

    suspend fun refreshFactors() {
        factors = NexoSupabase.client.auth.mfa.retrieveFactorsForCurrentUser()
        loading = false
    }

    suspend fun beginEnrollment() {
        busy = true
        error = null
        try {
            val enrolled = NexoSupabase.client.auth.mfa.enroll(
                factorType = FactorType.TOTP,
                friendlyName = "NEXO authenticator " + (factors.count { it.isVerified } + 1)
            ) {
                issuer = "NEXO"
            }
            val challenge = NexoSupabase.client.auth.mfa.createChallenge(enrolled.id)
            setup = NexoMfaEnrollment(
                factorId = enrolled.id,
                secret = enrolled.data.secret,
                uri = enrolled.data.uri,
                challengeId = challenge.id
            )
            verificationCode = ""
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Could not start authenticator setup."
        } finally {
            busy = false
        }
    }

    LaunchedEffect(NexoSupabase.activeAccountSlotId()) {
        loading = true
        error = null
        try {
            refreshFactors()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Could not load your authenticator settings."
            loading = false
        }
    }

    val verifiedFactors = factors.filter { it.isVerified }
    val pendingFactors = factors.filter { !it.isVerified && it.factorType == "totp" }

    NexoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(Icons.Default.Security, contentDescription = null)
                Text(
                    "Two-factor authentication",
                    modifier = Modifier.padding(start = 10.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                "Protect your account with a time-based code from an authenticator app. NEXO never stores your authenticator secret.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (loading) {
                NexoLoadingState(
                    message = "Loading authenticator settings…",
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (verifiedFactors.isNotEmpty()) {
                Text(
                    "Authenticator protection is enabled",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                verifiedFactors.forEach { factor ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(factor.friendlyName ?: "Authenticator app", fontWeight = FontWeight.Medium)
                            Text(
                                if (factor.factorType == "totp") "Verified authenticator factor" else "Verified phone factor",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        NexoTextButton(onClick = { factorToRemove = factor }, enabled = !busy) {
                            Text("Remove")
                        }
                    }
                }
                Text(
                    "Keep access to your authenticator app. If you lose every enrolled factor, NEXO cannot bypass Supabase's verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Two-factor authentication is currently off.")
                NexoPrimaryButton(
                    text = "Set up authenticator",
                    onClick = { scope.launch { beginEnrollment() } },
                    enabled = !busy,
                    loading = busy
                )
            }

            if (!loading && verifiedFactors.isNotEmpty() && setup == null) {
                NexoOutlinedActionButton(
                    text = "Add backup authenticator",
                    onClick = { scope.launch { beginEnrollment() } },
                    enabled = !busy
                )
            }

            if (pendingFactors.isNotEmpty() && setup == null) {
                Text(
                    "An unfinished authenticator setup exists. Remove it and start again to generate a new QR code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pendingFactors.forEach { factor ->
                    NexoTextButton(
                        onClick = { factorToRemove = factor },
                        enabled = !busy
                    ) { Text("Remove unfinished setup") }
                }
            }

            setup?.let { enrollment ->
                Spacer(Modifier.height(NexoSpacing.xxs))
                Text("1. Scan this QR code", fontWeight = FontWeight.SemiBold)
                val qrBitmap = remember(enrollment.uri) {
                    val matrix = QRCodeWriter().encode(
                        enrollment.uri,
                        BarcodeFormat.QR_CODE,
                        640,
                        640
                    )
                    Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        for (y in 0 until matrix.height) {
                            for (x in 0 until matrix.width) {
                                bitmap.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
                            }
                        }
                    }.asImageBitmap()
                }
                Image(
                    bitmap = qrBitmap,
                    contentDescription = "NEXO authenticator setup QR code",
                    modifier = Modifier.size(210.dp).align(Alignment.CenterHorizontally)
                )
                Text("Use Google Authenticator, Microsoft Authenticator, 1Password or another TOTP app.")
                Text("Can't scan? Enter this setup key manually:", fontWeight = FontWeight.SemiBold)
                Text(enrollment.secret, style = MaterialTheme.typography.bodyLarge)
                NexoOutlinedActionButton(
                    text = "Copy setup key",
                    onClick = { clipboard.setText(AnnotatedString(enrollment.secret)) }
                )
                Text("2. Enter the current six-digit code", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = verificationCode,
                    onValueChange = { verificationCode = it.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Authenticator code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = !busy
                )
                Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    NexoPrimaryButton(
                        text = "Verify and enable",
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    require(verificationCode.length == 6) { "Enter the six-digit code from your authenticator app." }
                                    NexoSupabase.client.auth.mfa.verifyChallenge(
                                        factorId = enrollment.factorId,
                                        challengeId = enrollment.challengeId,
                                        code = verificationCode
                                    )
                                    setup = null
                                    verificationCode = ""
                                    refreshFactors()
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (e: Exception) {
                                    error = e.message ?: "The authenticator code could not be verified."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy && verificationCode.length == 6,
                        loading = busy
                    )
                    NexoOutlinedActionButton(
                        text = "Cancel",
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    NexoSupabase.client.auth.mfa.unenroll(enrollment.factorId)
                                    setup = null
                                    refreshFactors()
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (e: Exception) {
                                    error = e.message ?: "Could not cancel authenticator setup."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        loading = busy
                    )
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    factorToRemove?.let { factor ->
        AlertDialog(
            onDismissRequest = { if (!busy) factorToRemove = null },
            icon = { androidx.compose.material3.Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("Remove authenticator?") },
            text = {
                Text("This removes this verified factor from your NEXO account. You may need to verify your current session with another factor first.")
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                NexoSupabase.client.auth.mfa.unenroll(factor.id)
                                NexoSupabase.client.auth.refreshCurrentSession()
                                factorToRemove = null
                                setup = null
                                refreshFactors()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Could not remove this authenticator."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Remove authenticator") }
            },
            dismissButton = {
                NexoTextButton(onClick = { factorToRemove = null }, enabled = !busy) { Text("Keep it") }
            }
        )
    }
}

/** Login gate displayed before any authenticated NEXO destination is rendered. */
@Composable
fun NexoMfaChallengeScreen(
    factors: List<NexoMfaFactorOption>,
    onVerified: () -> Unit,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedFactorId by remember(factors) { mutableStateOf(factors.firstOrNull()?.id.orEmpty()) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(NexoSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.material3.Icon(
            Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text("Verify it's you", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "This account has two-factor authentication enabled. Enter the current code from your authenticator app to continue.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (factors.size > 1) {
            factors.forEach { factor ->
                androidx.compose.material3.RadioButton(
                    selected = selectedFactorId == factor.id,
                    onClick = { selectedFactorId = factor.id }
                )
                Text(factor.label)
            }
        } else {
            Text(factors.firstOrNull()?.label ?: "Authenticator app")
        }
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.filter(Char::isDigit).take(6) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Six-digit code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            enabled = !busy
        )
        NexoPrimaryButton(
            text = "Verify and continue",
            onClick = {
                scope.launch {
                    busy = true
                    error = null
                    try {
                        require(selectedFactorId.isNotBlank()) { "No verified authenticator is available." }
                        require(code.length == 6) { "Enter the six-digit authenticator code." }
                        val challenge = NexoSupabase.client.auth.mfa.createChallenge(selectedFactorId)
                        NexoSupabase.client.auth.mfa.verifyChallenge(
                            factorId = selectedFactorId,
                            challengeId = challenge.id,
                            code = code
                        )
                        onVerified()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        error = e.message ?: "The code could not be verified. Check it and try again."
                        code = ""
                    } finally {
                        busy = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && code.length == 6,
            loading = busy
        )
        NexoOutlinedActionButton(text = "Sign out", onClick = onSignOut, enabled = !busy)
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun NexoMfaCheckFailedScreen(onRetry: () -> Unit, onSignOut: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(NexoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        Text("We couldn't verify your security status", style = MaterialTheme.typography.titleLarge)
        Text(
            "NEXO keeps your account locked until it can confirm whether an additional verification step is required. Check your connection and retry.",
            style = MaterialTheme.typography.bodyMedium
        )
        NexoPrimaryButton(text = "Retry security check", onClick = onRetry)
        NexoOutlinedActionButton(text = "Sign out", onClick = onSignOut)
    }
}


/** Registered push devices and server-backed security alerts. */
@Composable
fun NexoDeviceSecuritySection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var devices by remember { mutableStateOf<List<NexoRegisteredDevice>>(emptyList()) }
    var sessions by remember { mutableStateOf<List<NexoAuthSession>>(emptyList()) }
    var events by remember { mutableStateOf<List<NexoSecurityEvent>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var deviceToRemove by remember { mutableStateOf<NexoRegisteredDevice?>(null) }
    var sessionToRevoke by remember { mutableStateOf<NexoAuthSession?>(null) }
    var confirmSignOutOthers by remember { mutableStateOf(false) }
    val currentDeviceId = NexoPushManager.currentRegisteredDeviceId(context)

    suspend fun refresh() {
        sessions = NexoSecurityRepository.loadSessions()
        devices = NexoSecurityRepository.loadDevices()
        events = NexoSecurityRepository.loadSecurityEvents()
        loading = false
    }

    LaunchedEffect(NexoSupabase.activeAccountSlotId()) {
        loading = true
        error = null
        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Could not load device security information."
            loading = false
        }
    }

    NexoSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Devices and sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Registered notification devices are listed below. Removing a device stops NEXO push notifications on it; use the session action to revoke other logins.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Active login sessions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (loading) {
                NexoListRowSkeleton(description = "Loading active login sessions")
                NexoListRowSkeleton(
                    description = "Loading another active session",
                    avatarSize = 36.dp
                )
            } else if (sessions.isEmpty()) {
                Text("No active login sessions were returned.")
            } else {
                sessions.forEach { session ->
                    NexoDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (session.isCurrent) "This session" else "Signed-in session",
                                fontWeight = FontWeight.Medium,
                                color = if (session.isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                session.userAgent?.takeIf { it.isNotBlank() } ?: "Unknown device or app",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Last active " + (session.refreshedAt ?: session.updatedAt ?: session.createdAt ?: "unavailable") +
                                    " • " + (session.aal ?: "aal1").uppercase(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!session.isCurrent) {
                            NexoTextButton(
                                onClick = { sessionToRevoke = session },
                                enabled = !busy
                            ) { Text("Revoke") }
                        }
                    }
                }
            }

            Text("Registered notification devices", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (loading) {
                NexoListRowSkeleton(description = "Loading registered notification devices")
                NexoListRowSkeleton(
                    description = "Loading another registered device",
                    avatarSize = 36.dp
                )
            } else if (devices.isEmpty()) {
                Text("No registered notification devices.")
            } else {
                devices.forEach { device ->
                    NexoDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val name = device.deviceName?.takeIf { it.isNotBlank() } ?: "Unknown device"
                            Text(name, fontWeight = FontWeight.Medium)
                            Text(
                                listOfNotNull(
                                    device.platform.uppercase(),
                                    device.appVersion?.takeIf { it.isNotBlank() }?.let { "App $it" },
                                    if (device.deviceId == currentDeviceId) "This device" else null
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (device.isActive) "Push notifications active • Last seen " + device.lastSeenAt
                                else "Push notifications disabled • Last seen " + device.lastSeenAt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NexoTextButton(
                            onClick = { deviceToRemove = device },
                            enabled = !busy && device.isActive && device.deviceId != currentDeviceId
                        ) { Text(if (device.deviceId == currentDeviceId) "This device" else "Remove") }
                    }
                }
            }

            NexoPrimaryButton(
                text = "Sign out of other sessions",
                onClick = { confirmSignOutOthers = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && sessions.any { !it.isCurrent },
                loading = busy
            )
            Text(
                "Supabase revokes the other refresh-token sessions. NEXO's PostgREST, Storage, Realtime and call-session checks reject their old access tokens immediately; other registered push devices are disabled too.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            NexoDivider()
            Text("Security alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (!loading && events.isEmpty()) {
                Text("No recent security alerts.")
            }
            events.forEach { event ->
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)) {
                    Text(
                        when (event.eventType) {
                            "new_device_registered" -> "New device registered"
                            "session_revoked" -> "Login session revoked"
                            else -> "Account security activity"
                        },
                        fontWeight = FontWeight.Medium,
                        color = if (event.readAt == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        listOfNotNull(
                            event.deviceName?.takeIf { it.isNotBlank() },
                            event.platform?.uppercase(),
                            event.appVersion?.takeIf { it.isNotBlank() }?.let { "App $it" }
                        ).joinToString(" • ").ifBlank {
                            if (event.eventType == "session_revoked") "A signed-in session was revoked."
                            else "A device was added to this account."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(event.createdAt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (event.readAt == null) {
                        NexoTextButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        NexoSecurityRepository.markSecurityEventRead(event.eventId)
                                        events = NexoSecurityRepository.loadSecurityEvents()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        error = e.message ?: "Could not update this alert."
                                    }
                                }
                            }
                        ) { Text("Mark as read") }
                    }
                }
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            NexoOutlinedActionButton(
                text = "Refresh devices and alerts",
                onClick = {
                    scope.launch {
                        loading = true
                        error = null
                        try {
                            refresh()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = e.message ?: "Could not refresh device security information."
                            loading = false
                        }
                    }
                },
                enabled = !busy && !loading,
                loading = loading
            )
        }
    }

    sessionToRevoke?.let { session ->
        AlertDialog(
            onDismissRequest = { if (!busy) sessionToRevoke = null },
            title = { Text("Revoke this session?") },
            text = {
                Text("This will delete the selected Supabase Auth session, invalidate its refresh token, and disable push notifications associated with it. Its already-issued access token will also be rejected by NEXO's session checks.")
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            message = null
                            try {
                                val revoked = NexoSecurityRepository.revokeSession(session.sessionId)
                                check(revoked) { "That session is no longer available. Refresh the list." }
                                sessionToRevoke = null
                                refresh()
                                message = "The selected login session was revoked."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Could not revoke that session."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Revoke session") }
            },
            dismissButton = {
                NexoTextButton(onClick = { sessionToRevoke = null }, enabled = !busy) { Text("Cancel") }
            }
        )
    }

    deviceToRemove?.let { device ->
        AlertDialog(
            onDismissRequest = { if (!busy) deviceToRemove = null },
            title = { Text("Remove notification device?") },
            text = {
                Text("NEXO will stop sending push notifications to " + (device.deviceName ?: "this device") + ". This does not sign the account out of that device.")
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            message = null
                            try {
                                val removed = NexoSecurityRepository.removeDevice(device.deviceId)
                                check(removed) { "That device could not be removed. Refresh the list and try again." }
                                NexoPushManager.clearLocalDeviceIdIfMatches(context, device.deviceId)
                                deviceToRemove = null
                                refresh()
                                message = "Push notifications were disabled for that device."
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Could not remove that device."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Remove device") }
            },
            dismissButton = {
                NexoTextButton(onClick = { deviceToRemove = null }, enabled = !busy) { Text("Cancel") }
            }
        )
    }

    if (confirmSignOutOthers) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmSignOutOthers = false },
            title = { Text("Sign out of other sessions?") },
            text = {
                Text("NEXO will revoke other Supabase refresh-token sessions and disable push notifications on other registered devices. This device stays signed in, and NEXO's protected services will reject the revoked sessions immediately.")
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            error = null
                            message = null
                            try {
                                val result = NexoPushManager.signOutOtherSessions(context.applicationContext)
                                confirmSignOutOthers = false
                                refresh()
                                message = if (result.otherDevicesDeactivated) {
                                    "Other login sessions were revoked and other push devices were disabled."
                                } else {
                                    "Other login sessions were revoked, but some push-device registrations could not be disabled. Review the device list."
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                error = e.message ?: "Could not revoke other sessions."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Sign out other sessions") }
            },
            dismissButton = {
                NexoTextButton(onClick = { confirmSignOutOthers = false }, enabled = !busy) { Text("Cancel") }
            }
        )
    }
}
