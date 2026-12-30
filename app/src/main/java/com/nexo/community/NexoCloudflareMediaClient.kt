package com.nexo.community

import io.github.jan.supabase.SupabaseClient

import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class NexoCloudflareMediaUpload(val storagePath: String, val fileSizeBytes: Long)

object NexoCloudflareMediaClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl: String get() = BuildConfig.NEXO_MESSENGER_MEDIA_WORKER_URL.trim().trimEnd('/')

    fun isConfigured(): Boolean = baseUrl.startsWith("https://")

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private suspend fun accessToken(client: SupabaseClient = NexoSupabase.client): String =
        client.auth.currentAccessTokenOrNull()
            ?: throw IllegalStateException("Please sign in again.")

    private fun responseObject(connection: HttpURLConnection): kotlinx.serialization.json.JsonObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val body = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
        if (status !in 200..299) {
            val message = body?.get("error")?.jsonPrimitive?.contentOrNull
            throw IllegalStateException(message ?: "Cloudflare media request failed (HTTP $status).")
        }
        return body ?: throw IllegalStateException("Cloudflare media service returned an invalid response.")
    }

    suspend fun upload(
        conversationId: String,
        fileName: String,
        mimeType: String,
        file: File,
        client: SupabaseClient = NexoSupabase.client
    ): NexoCloudflareMediaUpload {
        val token = accessToken(client)
        return withContext(Dispatchers.IO) {
            val url = URL("$baseUrl/v1/upload?conversation_id=${encode(conversationId)}&file_name=${encode(fileName)}")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 120_000
                doOutput = true
                setFixedLengthStreamingMode(file.length())
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", mimeType)
            }
            try {
                connection.outputStream.use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                }
                val response = responseObject(connection)
                val path = response["storage_path"]?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalStateException("Cloudflare media service did not return an object path.")
                val size = response["file_size_bytes"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: file.length()
                NexoCloudflareMediaUpload(path, size)
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun signedUrl(
        conversationId: String,
        storagePath: String,
        client: SupabaseClient = NexoSupabase.client
    ): String {
        val token = accessToken(client)
        return withContext(Dispatchers.IO) {
            val url = URL("$baseUrl/v1/sign?conversation_id=${encode(conversationId)}&storage_path=${encode(storagePath)}")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                responseObject(connection)["signed_url"]?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalStateException("Cloudflare media service did not return a viewing link.")
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun downloadSignedUrlToFile(
        signedUrl: String,
        destination: File,
        maxBytes: Long = 50L * 1024L * 1024L
    ): File {
        require(signedUrl.startsWith("https://")) { "Invalid media download URL." }
        return withContext(Dispatchers.IO) {
            val connection = (URL(signedUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 120_000
                instanceFollowRedirects = true
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) {
                    throw IllegalStateException("Cloudflare media download failed (HTTP $status).")
                }
                val declaredLength = connection.contentLengthLong
                if (declaredLength > maxBytes) {
                    throw IllegalStateException("Attachment is too large to forward.")
                }
                destination.parentFile?.mkdirs()
                var total = 0L
                connection.inputStream.use { input ->
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > maxBytes) {
                                throw IllegalStateException("Attachment is too large to forward.")
                            }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                destination
            } catch (error: Exception) {
                runCatching { destination.delete() }
                throw error
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun delete(
        conversationId: String,
        storagePath: String,
        client: SupabaseClient = NexoSupabase.client
    ) {
        val token = accessToken(client)
        withContext(Dispatchers.IO) {
            val url = URL("$baseUrl/v1/delete?conversation_id=${encode(conversationId)}&storage_path=${encode(storagePath)}")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                responseObject(connection)
            } finally {
                connection.disconnect()
            }
        }
    }
}
