package com.nexo.community

import android.content.Context
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoSearchScope(val key: String, val label: String) {
    ALL("all", "All"),
    PEOPLE("people", "People"),
    POSTS("posts", "Posts"),
    MARKETPLACE("marketplace", "Marketplace"),
    CHANNELS("channels", "Channels");

    companion object {
        fun fromKey(raw: String?): NexoSearchScope {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: ALL
        }
    }
}

@Serializable
data class NexoGlobalSearchResult(
    @SerialName("result_type") val resultType: String,
    @SerialName("result_id") val resultId: String,
    val title: String = "",
    val subtitle: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

internal fun normalizeNexoGlobalSearchQuery(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.length < 2) return null
    return trimmed.take(120)
}

internal fun addNexoRecentSearch(
    existing: List<String>,
    query: String,
    maxEntries: Int = 10
): List<String> {
    val clean = normalizeNexoGlobalSearchQuery(query) ?: return existing
    return (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) })
        .take(maxEntries.coerceAtLeast(1))
}

object GlobalSearchRepository {
    private const val PREFS_NAME = "nexo_global_search_prefs"
    private const val RECENT_KEY_PREFIX = "recent_queries_"
    private val json = Json { ignoreUnknownKeys = true }

    fun loadRecentSearches(context: Context, userId: String?): List<String> {
        val key = RECENT_KEY_PREFIX + (userId?.takeIf { it.isNotBlank() } ?: "anon")
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key, null)
            ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun recordRecentSearch(context: Context, userId: String?, query: String): List<String> {
        val updated = addNexoRecentSearch(loadRecentSearches(context, userId), query)
        persistRecentSearches(context, userId, updated)
        return updated
    }

    fun removeRecentSearch(context: Context, userId: String?, query: String): List<String> {
        val updated = loadRecentSearches(context, userId)
            .filterNot { it.equals(query, ignoreCase = true) }
        persistRecentSearches(context, userId, updated)
        return updated
    }

    fun clearRecentSearches(context: Context, userId: String?) {
        persistRecentSearches(context, userId, emptyList())
    }

    private fun persistRecentSearches(context: Context, userId: String?, queries: List<String>) {
        val key = RECENT_KEY_PREFIX + (userId?.takeIf { it.isNotBlank() } ?: "anon")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, json.encodeToString(queries))
            .apply()
    }

    suspend fun search(
        query: String,
        scope: NexoSearchScope = NexoSearchScope.ALL,
        limit: Int = 25
    ): Result<List<NexoGlobalSearchResult>> {
        val cleanQuery = normalizeNexoGlobalSearchQuery(query)
            ?: return Result.success(emptyList())
        return try {
            val rows = NexoSupabase.client.postgrest.rpc(
                "nexo_global_search",
                buildJsonObject {
                    put("p_query", cleanQuery)
                    put("p_scope", scope.key)
                    put("p_limit", limit.coerceIn(1, 50))
                }
            ).decodeList<NexoGlobalSearchResult>()
            Result.success(rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(
                IllegalStateException(
                    nexoUserMessage(error.message, "Search could not be completed right now.")
                )
            )
        }
    }
}
