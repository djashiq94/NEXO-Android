package com.nexo.community

import android.content.Context
import android.content.ActivityNotFoundException
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import java.time.Instant
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

internal suspend fun nexoGetCurrentLocation(context: Context): android.location.Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    // Prefer the network provider for a quick indoor fix, then fall back to GPS.
    val providers = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER
    ).filter { provider ->
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
    }
    if (providers.isEmpty()) return null

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        for (provider in providers) {
            val current = withTimeoutOrNull(8_000L) {
                suspendCancellableCoroutine<android.location.Location?> { continuation ->
                    val cancellation = android.os.CancellationSignal()
                    continuation.invokeOnCancellation { cancellation.cancel() }
                    try {
                        manager.getCurrentLocation(provider, cancellation, context.mainExecutor) { location ->
                            if (continuation.isActive) continuation.resume(location)
                        }
                    } catch (_: SecurityException) {
                        if (continuation.isActive) continuation.resume(null)
                    } catch (_: RuntimeException) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            }
            if (current != null) return current
        }
    }

    // Some devices cannot obtain a fresh fix (indoors or with weak GPS). Use the
    // freshest available cached fix only after trying every enabled provider.
    return providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
}

@Composable
internal fun NexoLocationMessageCard(
    location: NexoMessageLocationRow,
    isMine: Boolean
) {
    val context = LocalContext.current
    val expiry = runCatching { Instant.parse(location.expiresAt) }.getOrNull()
    var expiredNow by androidx.compose.runtime.remember(location.messageId) {
        androidx.compose.runtime.mutableStateOf(
            expiry == null || !expiry.isAfter(Instant.now())
        )
    }
    androidx.compose.runtime.LaunchedEffect(location.messageId, location.expiresAt) {
        while (true) {
            val target = expiry ?: break
            val remaining = java.time.Duration.between(Instant.now(), target).toMillis()
            if (remaining <= 0L) {
                expiredNow = true
                break
            }
            expiredNow = false
            kotlinx.coroutines.delay(minOf(remaining, 1_000L))
        }
    }
    val label = "%.5f, %.5f".format(location.latitude, location.longitude)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Shared location", style = MaterialTheme.typography.titleSmall)
            }
            if (expiredNow) {
                Text("This location has expired.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
            if (!expiredNow) {
                NexoTextButton(
                    onClick = {
                        val geoUri = Uri.parse(
                            "geo:" + location.latitude + "," + location.longitude + "?q=" + location.latitude + "," + location.longitude
                        )
                        try {
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, geoUri), "Open location"))
                        } catch (_: ActivityNotFoundException) {
                            val webUri = Uri.parse(
                                "https://www.google.com/maps/search/?api=1&query=" + location.latitude + "," + location.longitude
                            )
                            runCatching {
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, webUri), "Open location"))
                            }
                        }
                    }
                ) { Text("Open in maps") }
            }
            Text(
                "Expires ${location.expiresAt}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


@Composable
internal fun NexoLocationMessageContainer(
    messageId: String,
    isMine: Boolean,
    onStatus: (String) -> Unit = {}
) {
    var location by androidx.compose.runtime.remember(messageId) {
        androidx.compose.runtime.mutableStateOf<NexoMessageLocationRow?>(null)
    }
    var loading by androidx.compose.runtime.remember(messageId) { androidx.compose.runtime.mutableStateOf(true) }
    var failed by androidx.compose.runtime.remember(messageId) { androidx.compose.runtime.mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(messageId) {
        loading = true
        failed = false
        val result = MessagingRepository.loadMessageLocation(messageId)
        location = result.data
        failed = !result.success
        if (failed) onStatus(result.error ?: "Location could not be loaded.")
        loading = false
    }

    when {
        loading -> androidx.compose.material3.LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth()
        )
        location != null -> NexoLocationMessageCard(location!!, isMine)
        failed -> Text(
            "Shared location is unavailable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> Text(
            "This location has expired.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
