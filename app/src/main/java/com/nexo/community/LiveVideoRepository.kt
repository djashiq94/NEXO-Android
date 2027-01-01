package com.nexo.community

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoLiveStreamsFilter(val filterKey: String, val label: String) {
    LIVE("live", "Live Now"),
    RECENT("recent", "Recent"),
    MINE("mine", "Your Lives")
}

enum class NexoLiveVisibility(val visibilityKey: String, val label: String) {
    FRIENDS("friends", "Friends"),
    PUBLIC("public", "Public")
}

fun validateNexoLiveBroadcastDraft(title: String, description: String): String? {
    val cleanTitle = title.trim()
    val cleanDesc = description.trim()
    return when {
        cleanTitle.length !in 2..120 -> "Live title must be between 2 and 120 characters."
        cleanDesc.length > 500 -> "Live description must be 500 characters or fewer."
        else -> null
    }
}

fun validateNexoLiveCommentBody(raw: String): String? {
    val clean = raw.trim()
    return when {
        clean.isEmpty() -> "Write a live comment first."
        clean.length > 500 -> "Live comments must be 500 characters or fewer."
        else -> null
    }
}

fun applyNexoLiveReactionCount(
    streams: List<NexoLiveStreamItem>,
    streamId: String,
    newCount: Long
): List<NexoLiveStreamItem> = streams.map { stream ->
    if (stream.streamId == streamId) {
        stream.copy(reactionCount = newCount.coerceAtLeast(0L))
    } else {
        stream
    }
}

@Serializable
data class NexoLiveStreamItem(
    @SerialName("stream_id") val streamId: String,
    @SerialName("host_user_id") val hostUserId: String,
    @SerialName("host_name") val hostName: String = "NEXO creator",
    val title: String = "",
    val description: String = "",
    val visibility: String = "friends",
    val status: String = "live",
    @SerialName("viewer_count") val viewerCount: Int = 0,
    @SerialName("peak_viewer_count") val peakViewerCount: Int = 0,
    @SerialName("reaction_count") val reactionCount: Long = 0L,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    @SerialName("is_host") val isHost: Boolean = false
)

@Serializable
data class NexoLiveCommentItem(
    @SerialName("comment_id") val commentId: String,
    @SerialName("stream_id") val streamId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "NEXO viewer",
    val body: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
private data class NexoLiveSessionResponse(
    @SerialName("stream_id") val streamId: String? = null,
    @SerialName("auth_token") val authToken: String? = null,
    val role: String? = null,
    val title: String? = null,
    val ended: Boolean? = null,
    val error: String? = null
)

data class NexoLiveSessionToken(
    val streamId: String,
    val authToken: String,
    val role: String,
    val title: String
)

object LiveVideoRepository {
    private val responseJson = Json { ignoreUnknownKeys = true }
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun endBroadcastInBackground(streamId: String) {
        val owningClient = NexoSupabase.client
        val owningSlotId = NexoSupabase.activeAccountSlotId()
        cleanupScope.launch {
            if (NexoSupabase.activeAccountSlotId() != owningSlotId) return@launch
            endBroadcast(streamId, clientOverride = owningClient)
        }
    }

    suspend fun loadStreams(
        filter: NexoLiveStreamsFilter = NexoLiveStreamsFilter.LIVE,
        limit: Int = 25,
        offset: Int = 0
    ): Result<List<NexoLiveStreamItem>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_live_list_streams",
            buildJsonObject {
                put("p_filter", filter.filterKey)
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoLiveStreamItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Live videos could not be loaded.")
            )
        )
    }

    suspend fun startBroadcast(
        title: String,
        description: String,
        visibility: NexoLiveVisibility = NexoLiveVisibility.FRIENDS
    ): Result<NexoLiveSessionToken> = try {
        val validationError = validateNexoLiveBroadcastDraft(title, description)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val response = NexoSupabase.client.functions.invoke(
            function = "nexo-live-session",
            body = buildJsonObject {
                put("action", "start")
                put("title", title.trim())
                put("description", description.trim())
                put("visibility", visibility.visibilityKey)
            }
        )
        val payload = responseJson.decodeFromString<NexoLiveSessionResponse>(response.bodyAsText())
        if (!payload.error.isNullOrBlank()) {
            Result.failure(IllegalStateException(payload.error))
        } else if (payload.streamId.isNullOrBlank() || payload.authToken.isNullOrBlank()) {
            Result.failure(IllegalStateException("Live streaming service did not return a broadcast token."))
        } else {
            Result.success(
                NexoLiveSessionToken(
                    streamId = payload.streamId,
                    authToken = payload.authToken,
                    role = payload.role ?: "host",
                    title = payload.title ?: title.trim()
                )
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Live broadcast could not be started.")
            )
        )
    }

    suspend fun joinStream(streamId: String): Result<NexoLiveSessionToken> = try {
        val response = NexoSupabase.client.functions.invoke(
            function = "nexo-live-session",
            body = buildJsonObject {
                put("action", "join")
                put("stream_id", streamId)
            }
        )
        val payload = responseJson.decodeFromString<NexoLiveSessionResponse>(response.bodyAsText())
        if (!payload.error.isNullOrBlank()) {
            Result.failure(IllegalStateException(payload.error))
        } else if (payload.streamId.isNullOrBlank() || payload.authToken.isNullOrBlank()) {
            Result.failure(IllegalStateException("Live streaming service did not return a viewer token."))
        } else {
            Result.success(
                NexoLiveSessionToken(
                    streamId = payload.streamId,
                    authToken = payload.authToken,
                    role = payload.role ?: "viewer",
                    title = payload.title ?: "NEXO Live"
                )
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not join this Live stream.")
            )
        )
    }

    suspend fun endBroadcast(
        streamId: String,
        clientOverride: SupabaseClient? = null
    ): Result<Boolean> = try {
        val client = clientOverride ?: NexoSupabase.client
        val response = client.functions.invoke(
            function = "nexo-live-session",
            body = buildJsonObject {
                put("action", "end")
                put("stream_id", streamId)
            }
        )
        val payload = responseJson.decodeFromString<NexoLiveSessionResponse>(response.bodyAsText())
        if (!payload.error.isNullOrBlank()) {
            Result.failure(IllegalStateException(payload.error))
        } else {
            Result.success(payload.ended == true)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not end this Live broadcast.")
            )
        )
    }

    suspend fun leaveBroadcast(streamId: String): Result<Boolean> = try {
        val response = NexoSupabase.client.functions.invoke(
            function = "nexo-live-session",
            body = buildJsonObject {
                put("action", "leave")
                put("stream_id", streamId)
            }
        )
        val payload = responseJson.decodeFromString<NexoLiveSessionResponse>(response.bodyAsText())
        if (!payload.error.isNullOrBlank()) {
            Result.failure(IllegalStateException(payload.error))
        } else {
            Result.success(true)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update viewer count.")
            )
        )
    }

    suspend fun loadComments(streamId: String, limit: Int = 50): Result<List<NexoLiveCommentItem>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_live_list_comments",
            buildJsonObject {
                put("p_stream_id", streamId)
                put("p_limit", limit.coerceIn(1, 100))
            }
        ).decodeList<NexoLiveCommentItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Live comments could not be loaded.")
            )
        )
    }

    suspend fun addComment(streamId: String, body: String): Result<String> = try {
        val validationError = validateNexoLiveCommentBody(body)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val commentId = NexoSupabase.client.postgrest.rpc(
            "nexo_live_add_comment",
            buildJsonObject {
                put("p_stream_id", streamId)
                put("p_body", body.trim())
            }
        ).decodeAs<String>()
        Result.success(commentId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Live comment could not be posted.")
            )
        )
    }

    suspend fun sendReaction(streamId: String, reaction: String = "love"): Result<Long> = try {
        val total = NexoSupabase.client.postgrest.rpc(
            "nexo_live_send_reaction",
            buildJsonObject {
                put("p_stream_id", streamId)
                put("p_reaction", reaction.trim().lowercase().ifEmpty { "love" })
            }
        ).decodeAs<Long>()
        Result.success(total)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not send live reaction.")
            )
        )
    }
}
