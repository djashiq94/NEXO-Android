package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object SystemAnnouncementsRepository {
    suspend fun canPublish(): Boolean {
        return try {
            if (MessagingRepository.currentUserId().isNullOrBlank()) return false
            NexoSupabase.client.postgrest
                .rpc("nexo_notifications_can_publish_system")
                .decodeAs<Boolean>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    suspend fun publish(
        title: String,
        body: String,
        priority: Int = 1
    ): Result<String> {
        return try {
            Result.success(
                run {
                    require(!MessagingRepository.currentUserId().isNullOrBlank()) {
                "Please sign in again."
            }
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 120) {
                "The announcement title must contain 1–120 characters."
            }
            require(cleanBody.isNotEmpty() && cleanBody.length <= 240) {
                "The announcement message must contain 1–240 characters."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_notifications_publish_system",
                parameters = buildJsonObject {
                    put("p_title", cleanTitle)
                    put("p_body", cleanBody)
                    put("p_priority", priority.coerceIn(0, 3))
                }
            ).decodeAs<String>()
                }
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
