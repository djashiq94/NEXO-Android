
package com.nexo.community

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val NEXO_PUSH_PREFS = "nexo_push_preferences"
private const val NEXO_FCM_TOKEN_KEY = "fcm_token"
private const val NEXO_DEVICE_ID_KEY = "registered_device_id"
private const val NEXO_CHANNEL_ID = "nexo_notifications"

class NexoFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)

        NexoDiagnostics.record("push_fcm_token_refreshed", "token_available=true; token_value_not_logged=true")
        NexoPushManager.saveToken(this, token)
        NexoPushManager.registerTokenIfAuthenticated(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val notificationType = message.data["notification_type"]
            ?: message.data["event_type"]
            ?: "unknown"
        NexoDiagnostics.record(
            "push_message_received",
            "notification_type=$notificationType; notification_id_present=${!message.data["notification_id"].isNullOrBlank()}; has_notification_payload=${message.notification != null}"
        )

        // A push can be in flight while the user switches accounts. Once the
        // push worker includes recipient_id, never render an event belonging to
        // another account. Older payloads without this field retain the existing
        // behavior until the worker migration is deployed.
        val recipientId = message.data["recipient_id"]
        if (!recipientId.isNullOrBlank()) {
            val currentUserId = NexoSupabase.client.auth.currentUserOrNull()?.id
            if (currentUserId == null || currentUserId != recipientId) {
                NexoDiagnostics.record(
                    "push_display_skipped",
                    "reason=recipient_account_mismatch; recipient_present=true; authenticated_user_present=${currentUserId != null}"
                )
                return
            }
        }

        val incomingCallId = if (notificationType == "incoming_call") {
            message.data["call_id"] ?: message.data["target_id"]
        } else {
            null
        }
        if (!incomingCallId.isNullOrBlank()) {
            if (NexoCallRuntimeState.isBusyInCall() && NexoCallRuntimeState.activeCallId() != incomingCallId) {
                NexoDiagnostics.record("incoming_call_busy_declined", "source=fcm_push")
                CallRepository.declineCallInBackground(incomingCallId, reason = "in_another_call")
                return
            }
            CallRepository.acknowledgeRingingInBackground(incomingCallId)
        }

        val displayText = resolveNexoPushDisplayText(
            notificationType = notificationType,
            title = message.data["title"] ?: message.notification?.title,
            body = message.data["body"] ?: message.notification?.body
        )

        showNotification(
            title = displayText.title,
            body = displayText.body,
            conversationId = message.data["conversation_id"],
            eventType = message.data["event_type"] ?: message.data["notification_type"],
            eventId = message.data["event_id"],
            targetId = message.data["target_id"],
            targetType = message.data["target_type"],
            notificationId = message.data["notification_id"],
            recipientId = recipientId,
            callId = incomingCallId,
            callType = message.data["call_type"]
        )
    }

    private fun showNotification(
        title: String,
        body: String,
        conversationId: String?,
        eventType: String?,
        eventId: String?,
        targetId: String?,
        targetType: String?,
        notificationId: String?,
        recipientId: String?,
        callId: String? = null,
        callType: String? = null
    ) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            NexoDiagnostics.record("push_display_skipped", "reason=post_notifications_permission_missing")
            return
        }

        val manager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            NexoDiagnostics.record("push_display_skipped", "reason=app_notifications_disabled")
            return
        }

        NexoPushManager.syncNotificationChannels(this)
        val activeChannelId = NexoPushManager.channelIdForNotificationType(this, eventType)
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            (manager.getNotificationChannel(activeChannelId)?.importance == NotificationManager.IMPORTANCE_NONE ||
                manager.getNotificationChannel(NEXO_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE)
        ) {
            NexoDiagnostics.record("push_display_skipped", "reason=notification_channel_disabled")
            return
        }

        val notificationTag = nexoPushNotificationTag(
            notificationId = notificationId,
            eventType = eventType,
            targetType = targetType,
            targetId = targetId
        )
        val launchIntent =
            packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                notificationTag?.let { tag ->
                    // PendingIntent identity ignores extras. Include the same stable
                    // grouping key used for the notification card in its action too.
                    action = "$packageName.PUSH_NOTIFICATION.$tag"
                }
                conversationId?.let { putExtra("conversation_id", it) }
                eventType?.let { putExtra("event_type", it) }
                eventId?.let { putExtra("event_id", it) }
                targetId?.let { putExtra("target_id", it) }
                targetType?.let { putExtra("target_type", it) }
                notificationId?.let { putExtra("notification_id", it) }
                recipientId?.takeIf { it.isNotBlank() }?.let { putExtra("recipient_id", it) }
                callId?.takeIf { it.isNotBlank() }?.let { putExtra("call_id", it) }
                callType?.takeIf { it.isNotBlank() }?.let { putExtra("call_type", it) }
            }

        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                (notificationTag ?: conversationId ?: System.currentTimeMillis().toString()).hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )
        }

        val isIncomingCall = eventType == "incoming_call"
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(this, activeChannelId)
                .setSmallIcon(R.drawable.ic_nexo_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    android.app.Notification.BigTextStyle().bigText(body)
                )
                .setOnlyAlertOnce(!isIncomingCall)
                .setAutoCancel(true)
                .apply {
                    if (isIncomingCall) {
                        setCategory(android.app.Notification.CATEGORY_CALL)
                        setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
                    }
                    if (pendingIntent != null) {
                        setContentIntent(pendingIntent)
                    }
                }
                .build()
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(this)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setOnlyAlertOnce(!isIncomingCall)
                .setAutoCancel(true)
                .apply {
                    val soundCategory = when (eventType) {
                        "incoming_call" -> NexoSoundCategory.CALL
                        "message", "group_message", "direct_message" -> NexoSoundCategory.MESSAGE
                        else -> NexoSoundCategory.NOTIFICATION
                    }
                    val soundId = NexoSoundPreferencesStore.getSelectedSound(this@NexoFirebaseMessagingService, soundCategory)
                    NexoSoundCatalog.resolveSoundUri(this@NexoFirebaseMessagingService, soundCategory, soundId)?.let { uri ->
                        setSound(uri)
                    }
                    if (pendingIntent != null) {
                        setContentIntent(pendingIntent)
                    }
                }
                .build()
        }

        if (notificationTag != null) {
            // For post comments/reactions, this tag mirrors the verified server
            // group key. Other events retain their unique queue-job identity.
            manager.notify(notificationTag, 0, notification)
        } else {
            manager.notify(
                (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
                notification
            )
        }
        NexoDiagnostics.record(
            "push_display_requested",
            "event_type=${eventType ?: "unknown"}; notification_id_present=${!notificationId.isNullOrBlank()}; grouped_notification_tag_used=${notificationTag?.startsWith("nexo:group:") == true}"
        )
    }
}

data class NexoOtherSessionSignOutResult(
    val sessionsRevoked: Boolean,
    val otherDevicesDeactivated: Boolean
)

object NexoPushManager {
    private val deviceRegistrationMutex = Mutex()

    fun currentRegisteredDeviceId(context: Context): String? =
        context.getSharedPreferences(NEXO_PUSH_PREFS, Context.MODE_PRIVATE)
            .getString(NEXO_DEVICE_ID_KEY, null)

    fun clearLocalDeviceIdIfMatches(context: Context, deviceId: String) {
        val preferences = context.getSharedPreferences(NEXO_PUSH_PREFS, Context.MODE_PRIVATE)
        if (preferences.getString(NEXO_DEVICE_ID_KEY, null) == deviceId) {
            preferences.edit().remove(NEXO_DEVICE_ID_KEY).apply()
        }
    }

    /**
     * Revokes other Supabase refresh-token sessions while retaining this session,
     * then deactivates their registered FCM devices. Existing access JWTs remain
     * valid until their normal expiry, as defined by Supabase Auth.
     */
    suspend fun signOutOtherSessions(context: Context): NexoOtherSessionSignOutResult =
        deviceRegistrationMutex.withLock {
            val client = NexoSupabase.client
            check(client.auth.currentUserOrNull() != null) { "Sign in to manage sessions." }
            val keepDeviceId = currentRegisteredDeviceId(context)

            client.auth.signOut(SignOutScope.OTHERS)

            val devicesDeactivated = try {
                client.postgrest.rpc(
                    function = "nexo_push_deactivate_other_devices",
                    parameters = buildJsonObject {
                        if (keepDeviceId == null) put("p_keep_device_id", JsonNull)
                        else put("p_keep_device_id", keepDeviceId)
                    }
                ).decodeAs<Boolean>()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                android.util.Log.e("NEXO_SECURITY", "Other sessions were revoked, but push-device cleanup failed.", e)
                false
            }

            NexoOtherSessionSignOutResult(
                sessionsRevoked = true,
                otherDevicesDeactivated = devicesDeactivated
            )
        }


    fun channelIdForNotificationType(context: Context, eventType: String?): String {
        val cleanType = eventType?.trim()?.lowercase().orEmpty()
        val category = when (cleanType) {
            "incoming_call" -> NexoSoundCategory.CALL
            "message", "group_message", "direct_message" -> NexoSoundCategory.MESSAGE
            else -> NexoSoundCategory.NOTIFICATION
        }
        val soundId = NexoSoundPreferencesStore.getSelectedSound(context, category)
        return NexoSoundCatalog.channelIdFor(category, soundId)
    }

    fun syncNotificationChannels(
        context: Context,
        preferences: NexoNotificationPreferences? = null
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel(context)
        if (preferences != null) {
            NexoSoundPreferencesStore.syncFromPreferences(context, preferences)
        }
        val selections = NexoSoundPreferencesStore.getAllSelections(context)
        ensureCategorySoundChannel(context, manager, NexoSoundCategory.NOTIFICATION, selections.notificationSound)
        ensureCategorySoundChannel(context, manager, NexoSoundCategory.MESSAGE, selections.messageSound)
        ensureCategorySoundChannel(context, manager, NexoSoundCategory.CALL, selections.callSound)
    }

    private fun ensureCategorySoundChannel(
        context: Context,
        manager: NotificationManager,
        category: NexoSoundCategory,
        soundId: String
    ): String {
        val normalized = NexoSoundCatalog.normalizeSoundId(category, soundId)
        val channelId = NexoSoundCatalog.channelIdFor(category, normalized)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(channelId) == null) {
            val soundLabel = NexoSoundCatalog.labelFor(category, normalized)
            val channel = NotificationChannel(
                channelId,
                "${category.title} · $soundLabel",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = category.subtitle
                val soundUri = NexoSoundCatalog.resolveSoundUri(context, category, normalized)
                if (soundUri == null) {
                    setSound(null, null)
                } else {
                    val attrs = android.media.AudioAttributes.Builder()
                        .setUsage(
                            if (category == NexoSoundCategory.CALL) {
                                android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                            } else {
                                android.media.AudioAttributes.USAGE_NOTIFICATION
                            }
                        )
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(soundUri, attrs)
                }
                if (category == NexoSoundCategory.CALL) {
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 450L, 250L, 450L, 250L, 450L)
                }
            }
            manager.createNotificationChannel(channel)
        }
        return channelId
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(NEXO_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    NEXO_CHANNEL_ID,
                    "NEXO Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(
            NEXO_PUSH_PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putString(NEXO_FCM_TOKEN_KEY, token)
            .apply()
    }

    fun syncToken(context: Context) {
        NexoDiagnostics.record("push_token_sync_started", "source=authenticated_session")
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                NexoDiagnostics.record("push_token_sync_succeeded", "token_available=${token.isNotBlank()}; token_value_not_logged=true")
                saveToken(context, token)
                registerTokenIfAuthenticated(context, token)
            }
            .addOnFailureListener { error ->
                NexoDiagnostics.record("push_token_sync_failed", "reason=${error::class.simpleName}")
            }
    }


    suspend fun unregisterCurrentDevice(context: Context): Boolean =
        deviceRegistrationMutex.withLock {
            unregisterCurrentDeviceLocked(context, NexoSupabase.client)
        }

    /** Unregister the active device and sign out while holding the same lock used by token registration. */
    suspend fun unregisterDeviceAndSignOut(context: Context): Boolean =
        deviceRegistrationMutex.withLock {
            val client = NexoSupabase.client
            if (!unregisterCurrentDeviceLocked(context, client, clearLocalToken = true)) return@withLock false
            client.auth.signOut()
            true
        }

    private suspend fun unregisterCurrentDeviceLocked(
        context: Context,
        client: io.github.jan.supabase.SupabaseClient,
        clearLocalToken: Boolean = false
    ): Boolean {
        val preferences = context.getSharedPreferences(
            NEXO_PUSH_PREFS,
            Context.MODE_PRIVATE
        )
        val deviceId = preferences.getString(NEXO_DEVICE_ID_KEY, null) ?: return true
        if (client.auth.currentUserOrNull() == null) return false

        return try {
            val removed = client.postgrest.rpc(
                function = "nexo_push_remove_device",
                parameters = buildJsonObject { put("p_device_id", deviceId) }
            ).decodeAs<Boolean>()
            if (!removed) return false
            val editor = preferences.edit().remove(NEXO_DEVICE_ID_KEY)
            if (clearLocalToken) {
                editor.remove(NEXO_FCM_TOKEN_KEY)
            }
            editor.apply()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            android.util.Log.e("NEXO_PUSH", "Could not unregister this device before sign-out or account switch.", e)
            false
        }
    }

    fun registerTokenIfAuthenticated(
        context: Context,
        token: String
    ) {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        if (client.auth.currentUserOrNull() == null) {
            NexoDiagnostics.record("push_device_registration_skipped", "reason=not_authenticated")
            return
        }

        NexoDiagnostics.record("push_device_registration_started", "platform=android")
        (context.applicationContext as NexoApplication).applicationScope.launch {
            deviceRegistrationMutex.withLock {
                if (NexoSupabase.activeAccountSlotId() != accountSlotId || client.auth.currentUserOrNull() == null) {
                    NexoDiagnostics.record("push_device_registration_skipped", "reason=account_changed_before_registration")
                    return@withLock
                }
                try {
                    val deviceName =
                        "${Build.MANUFACTURER} ${Build.MODEL}".take(200)
    
                    val appVersion = try {
                        @Suppress("DEPRECATION")
                        context.packageManager
                            .getPackageInfo(context.packageName, 0)
                            .versionName
                            ?.take(100)
                    } catch (_: Exception) {
                        null
                    }
    
                    // The server upserts on the unique device_token, so retrying
                    // this exact token is idempotent when a response is lost or the
                    // network briefly drops. Authorization/validation failures are
                    // not retryable; cancellation is always propagated.
                    val deviceId = retryNexoTransientOperation(
                        onRetry = { nextAttempt, error ->
                            NexoDiagnostics.record(
                                "push_device_registration_retry",
                                "next_attempt=$nextAttempt; reason=${error::class.simpleName}"
                            )
                        }
                    ) {
                        client.postgrest.rpc(
                            function = "nexo_push_register_device",
                            parameters = buildJsonObject {
                                put("p_device_token", token)
                                put("p_platform", "android")
                                put("p_device_name", deviceName)
                                if (appVersion != null) {
                                    put("p_app_version", appVersion)
                                }
                            }
                        ).decodeAs<String>()
                    }
    
                    // The account can change while the RPC is in flight. Never
                    // persist an account-A device id into account-B's local slot.
                    if (NexoSupabase.activeAccountSlotId() != accountSlotId || client.auth.currentUserOrNull() == null) {
                        runCatching {
                            client.postgrest.rpc(
                                function = "nexo_push_remove_device",
                                parameters = buildJsonObject { put("p_device_id", deviceId) }
                            ).decodeAs<Boolean>()
                        }
                        NexoDiagnostics.record(
                            "push_device_registration_skipped",
                            "reason=account_changed_after_registration"
                        )
                        return@withLock
                    }

                    context.getSharedPreferences(
                        NEXO_PUSH_PREFS,
                        Context.MODE_PRIVATE
                    ).edit()
                        .putString(NEXO_DEVICE_ID_KEY, deviceId)
                        .apply()
                    NexoDiagnostics.record("push_device_registration_succeeded", "platform=android; registration_id_saved=true")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    NexoDiagnostics.record("push_device_registration_failed", "reason=${e::class.simpleName}")
                    android.util.Log.e(
                        "NEXO_PUSH",
                        "Device registration failed",
                        e
                    )
                }
            }
        }
    }
}
