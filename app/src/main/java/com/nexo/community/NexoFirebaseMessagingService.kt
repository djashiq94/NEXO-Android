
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
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val NEXO_PUSH_PREFS = "nexo_push_preferences"
private const val NEXO_FCM_TOKEN_KEY = "fcm_token"
private const val NEXO_DEVICE_ID_KEY = "registered_device_id"
private const val NEXO_CHANNEL_ID = "nexo_notifications"

class NexoFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)

        NexoPushManager.saveToken(this, token)
        NexoPushManager.registerTokenIfAuthenticated(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.data["title"]
            ?: message.notification?.title
            ?: "NEXO"

        val body = message.data["body"]
            ?: message.notification?.body
            ?: "You have a new notification."

        showNotification(
            title = title,
            body = body,
            conversationId = message.data["conversation_id"],
            eventType = message.data["event_type"],
            notificationId = message.data["notification_id"]
        )
    }

    private fun showNotification(
        title: String,
        body: String,
        conversationId: String?,
        eventType: String?,
        notificationId: String?
    ) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NEXO_CHANNEL_ID,
                "NEXO Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            )

            manager.createNotificationChannel(channel)
        }

        val launchIntent =
            packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                conversationId?.let { putExtra("conversation_id", it) }
                eventType?.let { putExtra("event_type", it) }
                notificationId?.let { putExtra("notification_id", it) }
            }

        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                (notificationId ?: conversationId ?: System.currentTimeMillis().toString()).hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(this, NEXO_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    android.app.Notification.BigTextStyle().bigText(body)
                )
                .setAutoCancel(true)
                .apply {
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
                .setAutoCancel(true)
                .apply {
                    if (pendingIntent != null) {
                        setContentIntent(pendingIntent)
                    }
                }
                .build()
        }

        manager.notify(
            (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            notification
        )
    }
}

object NexoPushManager {

    fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(
            NEXO_PUSH_PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putString(NEXO_FCM_TOKEN_KEY, token)
            .apply()
    }

    fun syncToken(context: Context) {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                saveToken(context, token)
                registerTokenIfAuthenticated(context, token)
            }
    }


    suspend fun unregisterCurrentDevice(context: Context): Boolean {
        val preferences = context.getSharedPreferences(
            NEXO_PUSH_PREFS,
            Context.MODE_PRIVATE
        )
        val deviceId = preferences.getString(NEXO_DEVICE_ID_KEY, null)
            ?: return true

        if (NexoSupabase.client.auth.currentUserOrNull() == null) {
            return false
        }

        return try {
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_push_remove_device",
                parameters = buildJsonObject {
                    put("p_device_id", deviceId)
                }
            ).decodeAs<Boolean>()

            // A successful RPC means the device is no longer eligible for pushes.
            preferences.edit().remove(NEXO_DEVICE_ID_KEY).apply()
            true
        } catch (e: Exception) {
            android.util.Log.e(
                "NEXO_PUSH",
                "Could not unregister this device before sign-out.",
                e
            )
            false
        }
    }

    fun registerTokenIfAuthenticated(
        context: Context,
        token: String
    ) {
        if (NexoSupabase.client.auth.currentUserOrNull() == null) {
            return
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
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

                val deviceId = NexoSupabase.client.postgrest.rpc(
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

                context.getSharedPreferences(
                    NEXO_PUSH_PREFS,
                    Context.MODE_PRIVATE
                ).edit()
                    .putString(NEXO_DEVICE_ID_KEY, deviceId)
                    .apply()
            } catch (e: Exception) {
                android.util.Log.e(
                    "NEXO_PUSH",
                    "Device registration failed",
                    e
                )
            }
        }
    }
}
