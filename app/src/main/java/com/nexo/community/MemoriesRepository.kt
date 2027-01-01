package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoMemoryShareVisibility(val visibilityKey: String, val label: String) {
    FRIENDS("friends", "Friends"),
    PUBLIC("public", "Public"),
    ONLY_ME("only_me", "Only me")
}

fun formatNexoMemoryHeadline(yearsAgo: Int, memoryKind: String): String {
    val safeYears = yearsAgo.coerceAtLeast(0)
    return if (memoryKind.equals("on_this_day", ignoreCase = true) && safeYears >= 1) {
        if (safeYears == 1) "1 year ago today" else "$safeYears years ago today"
    } else if (safeYears >= 1) {
        if (safeYears == 1) "From 1 year ago" else "From $safeYears years ago"
    } else {
        "Throwback highlight"
    }
}

fun validateNexoMemoryShareCaption(raw: String): String? =
    if (raw.trim().length > 5000) "Caption must be 5,000 characters or fewer." else null

fun partitionNexoMemories(
    memories: List<NexoMemoryItem>
): Pair<List<NexoMemoryItem>, List<NexoMemoryItem>> =
    memories.partition { it.memoryKind.equals("on_this_day", ignoreCase = true) }

@Serializable
data class NexoMemoryItem(
    @SerialName("post_id") val postId: String,
    val content: String = "",
    val visibility: String = "friends",
    @SerialName("feeling_activity") val feelingActivity: String? = null,
    @SerialName("location_name") val locationName: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("years_ago") val yearsAgo: Int = 0,
    @SerialName("memory_kind") val memoryKind: String = "throwback"
)

object MemoriesRepository {

    suspend fun loadMemories(
        date: LocalDate = LocalDate.now(),
        includeThrowbacks: Boolean = true,
        limit: Int = 30
    ): Result<List<NexoMemoryItem>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_memories_list",
            buildJsonObject {
                put("p_month", date.monthValue)
                put("p_day", date.dayOfMonth)
                put("p_include_throwbacks", includeThrowbacks)
                put("p_limit", limit.coerceIn(1, 50))
            }
        ).decodeList<NexoMemoryItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Memories could not be loaded.")
            )
        )
    }

    suspend fun hideMemory(postId: String): Result<Boolean> = try {
        val ok = NexoSupabase.client.postgrest.rpc(
            "nexo_memories_hide_item",
            buildJsonObject { put("p_post_id", postId) }
        ).decodeAs<Boolean>()
        Result.success(ok)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Memory could not be hidden.")
            )
        )
    }

    suspend fun unhideMemory(postId: String): Result<Boolean> = try {
        val ok = NexoSupabase.client.postgrest.rpc(
            "nexo_memories_unhide_item",
            buildJsonObject { put("p_post_id", postId) }
        ).decodeAs<Boolean>()
        Result.success(ok)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Memory could not be restored.")
            )
        )
    }

    suspend fun shareMemoryToFeed(
        postId: String,
        caption: String,
        visibility: NexoMemoryShareVisibility = NexoMemoryShareVisibility.FRIENDS
    ): Result<String> = try {
        val validationError = validateNexoMemoryShareCaption(caption)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val newPostId = NexoSupabase.client.postgrest.rpc(
            "nexo_memories_share_to_feed",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_caption", caption.trim())
                put("p_visibility", visibility.visibilityKey)
            }
        ).decodeAs<String>()
        Result.success(newPostId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Memory could not be shared.")
            )
        )
    }
}
