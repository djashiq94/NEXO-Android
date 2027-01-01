package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoPagesFilter(val filterKey: String, val label: String) {
    DISCOVER("discover", "Discover"),
    FOLLOWING("following", "Following"),
    MINE("mine", "Your Pages")
}

val NexoPageCategories: List<String> = listOf(
    "Community",
    "Creator",
    "Local Business",
    "Technology",
    "Education",
    "Arts & Music",
    "Sports & Fitness",
    "Food & Beverage",
    "Nonprofit"
)

private val NexoPageHandlePattern = Regex("^[a-z0-9_.-]{3,40}$")
private val NexoPageHandleAlnumPattern = Regex("[a-z0-9]")
private val NexoPageWebsitePattern = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)

/** Live-typing sanitizer that preserves trailing hyphens so users can type slug handles naturally. */
fun sanitizeNexoPageHandleInput(raw: String): String =
    raw.lowercase(Locale.US)
        .replace(Regex("\\s+"), "-")
        .replace(Regex("[^a-z0-9_.-]"), "")
        .replace(Regex("-{2,}"), "-")
        .take(40)

fun normalizeNexoPageHandle(raw: String): String =
    sanitizeNexoPageHandleInput(raw.trim()).trim('-').take(40)

fun suggestNexoPageHandleFromName(name: String): String =
    normalizeNexoPageHandle(name)

fun validateNexoPageDraft(
    name: String,
    handle: String,
    category: String,
    bio: String,
    websiteUrl: String,
    locationText: String
): String? {
    val cleanName = name.trim()
    val cleanHandle = handle.trim().lowercase(Locale.US)
    val cleanCategory = category.trim()
    val cleanBio = bio.trim()
    val cleanWebsite = websiteUrl.trim()
    val cleanLocation = locationText.trim()
    return when {
        cleanName.length !in 2..80 -> "Page name must be between 2 and 80 characters."
        !NexoPageHandlePattern.matches(cleanHandle) || !NexoPageHandleAlnumPattern.containsMatchIn(cleanHandle) ->
            "Handle must be 3–40 lowercase letters, numbers, dots, underscores, or hyphens (with at least one letter or number)."
        cleanCategory.length !in 2..60 -> "Choose a category between 2 and 60 characters."
        cleanBio.length > 1000 -> "Bio must be 1,000 characters or fewer."
        cleanWebsite.isNotEmpty() && (cleanWebsite.length > 240 || !NexoPageWebsitePattern.matches(cleanWebsite)) ->
            "Website must be a valid http:// or https:// URL (max 240 characters)."
        cleanLocation.length > 120 -> "Location must be 120 characters or fewer."
        else -> null
    }
}

fun validateNexoPagePostContent(raw: String): String? {
    val clean = raw.trim()
    return when {
        clean.isEmpty() -> "Write an update for your Page followers."
        clean.length > 5000 -> "Page posts must be 5,000 characters or fewer."
        else -> null
    }
}

fun applyNexoPageFollowUpdate(
    pages: List<NexoPageItem>,
    pageId: String,
    result: NexoPageFollowResult
): List<NexoPageItem> = pages.map { page ->
    if (page.pageId == pageId) {
        page.copy(
            isFollowing = result.isFollowing,
            followerCount = result.followerCount
        )
    } else {
        page
    }
}

fun applyNexoPagePostLikeUpdate(
    posts: List<NexoPagePost>,
    postId: String,
    result: NexoPagePostLikeResult
): List<NexoPagePost> = posts.map { post ->
    if (post.postId == postId) {
        post.copy(
            viewerLiked = result.liked,
            likeCount = result.likeCount
        )
    } else {
        post
    }
}

@Serializable
data class NexoPageItem(
    @SerialName("page_id") val pageId: String,
    @SerialName("owner_user_id") val ownerUserId: String,
    val name: String = "",
    val handle: String = "",
    val category: String = "Community",
    val bio: String = "",
    @SerialName("website_url") val websiteUrl: String = "",
    @SerialName("location_text") val locationText: String = "",
    @SerialName("follower_count") val followerCount: Long = 0L,
    @SerialName("post_count") val postCount: Long = 0L,
    @SerialName("is_following") val isFollowing: Boolean = false,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoPageFollowResult(
    @SerialName("is_following") val isFollowing: Boolean = false,
    @SerialName("follower_count") val followerCount: Long = 0L
)

@Serializable
data class NexoPagePost(
    @SerialName("post_id") val postId: String,
    @SerialName("page_id") val pageId: String,
    @SerialName("page_name") val pageName: String = "",
    @SerialName("page_handle") val pageHandle: String = "",
    val content: String = "",
    @SerialName("like_count") val likeCount: Long = 0L,
    @SerialName("viewer_liked") val viewerLiked: Boolean = false,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoPagePostLikeResult(
    val liked: Boolean = false,
    @SerialName("like_count") val likeCount: Long = 0L
)

object PagesRepository {

    suspend fun loadPages(
        filter: NexoPagesFilter = NexoPagesFilter.DISCOVER,
        search: String? = null,
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoPageItem>> = try {
        val cleanSearch = search?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_list",
            buildJsonObject {
                put("p_filter", filter.filterKey)
                if (cleanSearch == null) {
                    put("p_search", JsonNull)
                } else {
                    put("p_search", cleanSearch)
                }
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoPageItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Pages could not be loaded.")
            )
        )
    }

    suspend fun createPage(
        name: String,
        handle: String,
        category: String,
        bio: String,
        websiteUrl: String,
        locationText: String
    ): Result<String> = try {
        val normalizedHandle = normalizeNexoPageHandle(handle)
        val validationError = validateNexoPageDraft(
            name = name,
            handle = normalizedHandle,
            category = category,
            bio = bio,
            websiteUrl = websiteUrl,
            locationText = locationText
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val pageId = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_create",
            buildJsonObject {
                put("p_name", name.trim())
                put("p_handle", normalizedHandle)
                put("p_category", category.trim())
                put("p_bio", bio.trim())
                put("p_website_url", websiteUrl.trim())
                put("p_location_text", locationText.trim())
            }
        ).decodeAs<String>()
        Result.success(pageId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase(Locale.US)
        val friendly = when {
            lower.contains("pages_handle_lower_uidx") || lower.contains("23505") || lower.contains("duplicate key") ->
                "That @handle is already taken. Try a different handle."
            lower.contains("maximum 10 active pages") ->
                "You can have up to 10 active Pages per account."
            else -> nexoUserMessage(raw, "Page could not be created.")
        }
        Result.failure(IllegalStateException(friendly))
    }

    suspend fun toggleFollow(pageId: String): Result<NexoPageFollowResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_toggle_follow",
            buildJsonObject { put("p_page_id", pageId) }
        ).decodeList<NexoPageFollowResult>()
        val result = rows.firstOrNull()
            ?: throw IllegalStateException("Could not update follow status.")
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update follow status.")
            )
        )
    }

    suspend fun loadPagePosts(
        pageId: String,
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoPagePost>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_list_posts",
            buildJsonObject {
                put("p_page_id", pageId)
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoPagePost>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Page posts could not be loaded.")
            )
        )
    }

    suspend fun createPagePost(pageId: String, content: String): Result<String> = try {
        val validationError = validateNexoPagePostContent(content)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val postId = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_create_post",
            buildJsonObject {
                put("p_page_id", pageId)
                put("p_content", content.trim())
            }
        ).decodeAs<String>()
        Result.success(postId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Page post could not be published.")
            )
        )
    }

    suspend fun togglePostLike(postId: String): Result<NexoPagePostLikeResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_toggle_post_like",
            buildJsonObject { put("p_post_id", postId) }
        ).decodeList<NexoPagePostLikeResult>()
        val result = rows.firstOrNull()
            ?: throw IllegalStateException("Could not update like.")
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update like.")
            )
        )
    }

    suspend fun deletePagePost(postId: String): Result<Boolean> = try {
        val deleted = NexoSupabase.client.postgrest.rpc(
            "nexo_pages_delete_post",
            buildJsonObject { put("p_post_id", postId) }
        ).decodeAs<Boolean>()
        Result.success(deleted)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Page post could not be deleted.")
            )
        )
    }
}
