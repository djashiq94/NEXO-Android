package com.nexo.community

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import java.util.concurrent.ConcurrentHashMap

enum class NexoPresenceVisualStatus(val label: String, val dotColor: Color) {
    ACTIVE("Active", Color(0xFF31A24C)),
    BUSY("Busy", Color(0xFFF59E0B)),
    OFFLINE("Offline", Color(0xFF9CA3AF))
}

fun resolvePresenceVisualStatus(
    isOnline: Boolean?,
    isBusy: Boolean = false
): NexoPresenceVisualStatus = when {
    isBusy -> NexoPresenceVisualStatus.BUSY
    isOnline == true -> NexoPresenceVisualStatus.ACTIVE
    else -> NexoPresenceVisualStatus.OFFLINE
}

object NexoAvailabilityPrefs {
    private fun prefsName(accountSlotId: String): String {
        val safe = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "nexo_presence_status_$safe"
    }

    fun getMyStatus(context: Context, accountSlotId: String): NexoPresenceVisualStatus {
        val raw = context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
            .getString("status", NexoPresenceVisualStatus.ACTIVE.name)
        return NexoPresenceVisualStatus.entries.firstOrNull { it.name == raw }
            ?: NexoPresenceVisualStatus.ACTIVE
    }

    fun setMyStatus(context: Context, accountSlotId: String, status: NexoPresenceVisualStatus) {
        context.getSharedPreferences(prefsName(accountSlotId), Context.MODE_PRIVATE)
            .edit()
            .putString("status", status.name)
            .apply()
    }
}

fun computeAvatarInitials(displayName: String?): String {
    val parts = displayName.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "N"
    }
}

fun avatarBackgroundColorForName(seed: String): Color {
    val palette = listOf(
        Color(0xFF2563EB),
        Color(0xFF7C3AED),
        Color(0xFFDB2777),
        Color(0xFF0D9488),
        Color(0xFFEA580C),
        Color(0xFF4F46E5)
    )
    val index = (seed.hashCode() and 0x7FFFFFFF) % palette.size
    return palette[index]
}

/**
 * Account-isolated in-memory cache that signs private `nexo-profile-media` storage paths
 * into HTTPS URLs so Coil can render member profile pictures across Messenger, Notes, Chat, and Calls.
 */
object NexoProfilePhotoCache {
    private data class CachedEntry(val url: String, val expiresAtMs: Long)
    private const val TTL_MS = 45L * 60L * 1000L
    private val cache = ConcurrentHashMap<String, CachedEntry>()

    suspend fun resolve(userId: String?, rawPathOrUrl: String?): String? {
        val cleaned = rawPathOrUrl?.trim().orEmpty()
        if (cleaned.isBlank()) return null
        if (cleaned.startsWith("https://", ignoreCase = true) || cleaned.startsWith("http://", ignoreCase = true)) {
            return cleaned
        }
        val uid = userId?.trim().orEmpty()
        if (uid.isBlank()) return null
        val slot = NexoSupabase.activeAccountSlotId()
        val key = "$slot|$uid|$cleaned"
        val now = System.currentTimeMillis()
        cache[key]?.takeIf { it.expiresAtMs > now }?.let { return it.url }

        val currentUserId = runCatching { NexoSupabase.client.auth.currentUserOrNull()?.id }.getOrNull()
        val signed = try {
            if (currentUserId != null && uid == currentUserId) {
                ProfileRepository.getPhotoSignedUrl(cleaned)
            } else {
                ProfileRepository.getOtherMemberPhotoSignedUrl(uid, cleaned)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (!signed.isNullOrBlank()) {
            cache[key] = CachedEntry(signed, now + TTL_MS)
        }
        return signed
    }
}

@Composable
fun rememberResolvedProfilePhotoUrl(
    userId: String?,
    rawPathOrUrl: String?
): String? {
    val slot = NexoSupabase.activeAccountSlotId()
    val initial = remember(rawPathOrUrl) {
        rawPathOrUrl?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
    }
    var resolved by remember(slot, userId, rawPathOrUrl) { mutableStateOf(initial) }
    LaunchedEffect(slot, userId, rawPathOrUrl) {
        val cleaned = rawPathOrUrl?.trim().orEmpty()
        if (cleaned.isBlank()) {
            resolved = null
            return@LaunchedEffect
        }
        if (cleaned.startsWith("https://", ignoreCase = true) || cleaned.startsWith("http://", ignoreCase = true)) {
            resolved = cleaned
            return@LaunchedEffect
        }
        resolved = NexoProfilePhotoCache.resolve(userId, cleaned)
    }
    return resolved
}

@Composable
fun rememberObservedPresenceStatus(
    userId: String?,
    enabled: Boolean = true
): NexoPresenceVisualStatus {
    val hasSession = remember {
        runCatching { NexoSupabase.client.auth.currentUserOrNull()?.id != null }.getOrDefault(false)
    }
    var isOnline by remember(userId) { mutableStateOf(false) }
    LaunchedEffect(userId, enabled, hasSession) {
        val target = userId?.trim().orEmpty()
        if (!enabled || !hasSession || target.isBlank()) {
            isOnline = false
            return@LaunchedEffect
        }
        try {
            PresenceRepository.observeOnlineStatus(target).collect { online ->
                isOnline = online
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            isOnline = false
        }
    }
    return resolvePresenceVisualStatus(isOnline = isOnline)
}

/**
 * Messenger-grade circular member avatar with signed-photo resolution, crisp colored initials fallback,
 * and optional Active (green) / Busy (amber) / Offline (grey) presence indicator dot.
 */
@Composable
fun NexoMessengerMemberAvatar(
    userId: String?,
    displayName: String,
    rawPhotoPath: String?,
    size: Dp = 52.dp,
    isGroup: Boolean = false,
    presenceStatus: NexoPresenceVisualStatus? = null,
    ringBackgroundColor: Color = MaterialTheme.colorScheme.background,
    modifier: Modifier = Modifier
) {
    val resolvedPhotoUrl = if (isGroup) null else rememberResolvedProfilePhotoUrl(userId, rawPhotoPath)
    val initials = remember(displayName) { computeAvatarInitials(displayName) }
    val fallbackBg = remember(userId, displayName) {
        avatarBackgroundColorForName(userId?.ifBlank { displayName } ?: displayName)
    }
    val dotSize = (size.value * 0.27f).coerceIn(11f, 16f).dp

    Box(modifier = modifier.size(size)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            color = if (isGroup) MaterialTheme.colorScheme.secondaryContainer else fallbackBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isGroup) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = displayName,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(size * 0.52f)
                    )
                } else {
                    Text(
                        text = initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.36f).coerceIn(11f, 38f).sp,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    if (!resolvedPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedPhotoUrl,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    }
                }
            }
        }
        if (presenceStatus != null && !isGroup) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(ringBackgroundColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(presenceStatus.dotColor)
                    .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
            )
        }
    }
}
