package com.nexo.community

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Serializable
data class NexoAppUpdateManifest(
    @SerialName("package_name") val packageName: String,
    @SerialName("version_code") val versionCode: Int,
    @SerialName("version_name") val versionName: String,
    @SerialName("apk_url") val apkUrl: String,
    @SerialName("apk_sha256") val apkSha256: String,
    @SerialName("apk_size_bytes") val apkSizeBytes: Long,
    @SerialName("release_notes") val releaseNotes: String = "",
    @SerialName("build_number") val buildNumber: Long = 0,
    @SerialName("build_sha") val buildSha: String = "",
    @SerialName("published_at") val publishedAt: String = ""
)

object AppUpdateRepository {
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    private const val PACKAGE_NAME = "com.nexo.community"
    private const val BUCKET_PUBLIC_BASE =
        "https://ruerfdxpbywfyqtgzopi.supabase.co/storage/v1/object/public/nexo-app-updates/"
    private const val MANIFEST_URL = BUCKET_PUBLIC_BASE + "latest.json"
    private const val MAX_APK_SIZE_BYTES = 100L * 1024L * 1024L
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(context: Context): Result<NexoAppUpdateManifest?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(
                    MANIFEST_URL + "?nocache=" + System.currentTimeMillis()
                ).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Accept", "application/json")
                }

                try {
                    val status = connection.responseCode
                    check(status == HttpURLConnection.HTTP_OK) {
                        "Update service returned HTTP $status."
                    }

                    val manifest = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                        json.decodeFromString<NexoAppUpdateManifest>(it.readText())
                    }
                    validateManifest(manifest)

                    val installed = context.packageManager.getPackageInfo(context.packageName, 0)
                    val installedCode =
                        PackageInfoCompat.getLongVersionCode(installed).toInt()

                    if (manifest.versionCode > installedCode) manifest else null
                } finally {
                    connection.disconnect()
                }
            }
        }

    suspend fun downloadAndVerify(
        context: Context,
        manifest: NexoAppUpdateManifest
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            validateManifest(manifest)

            val installed = context.packageManager.getPackageInfo(context.packageName, 0)
            val installedCode =
                PackageInfoCompat.getLongVersionCode(installed).toInt()
            require(manifest.versionCode > installedCode) {
                "This update is not newer than the installed version."
            }

            val updateDirectory = File(context.cacheDir, "updates")
            check(updateDirectory.exists() || updateDirectory.mkdirs()) {
                "Could not prepare update storage."
            }

            val finalFile = File(updateDirectory, "nexo-${manifest.versionCode}.apk")
            val temporaryFile = File(updateDirectory, "nexo-${manifest.versionCode}.apk.part")
            if (temporaryFile.exists()) temporaryFile.delete()

            val connection = (URL(manifest.apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", APK_MIME_TYPE)
            }

            try {
                val status = connection.responseCode
                check(status == HttpURLConnection.HTTP_OK) {
                    "APK download returned HTTP $status."
                }

                val contentLength = connection.getHeaderFieldLong("Content-Length", -1L)
                if (contentLength > 0L) {
                    require(contentLength == manifest.apkSizeBytes) {
                        "Downloaded APK size does not match the update manifest."
                    }
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(temporaryFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            require(received <= MAX_APK_SIZE_BYTES) {
                                "The update file exceeds the permitted size."
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }

                require(received == manifest.apkSizeBytes) {
                    "The downloaded APK is incomplete."
                }

                val actualHash = digest.digest().joinToString("") { byte ->
                    "%02x".format(byte)
                }
                require(actualHash.equals(manifest.apkSha256, ignoreCase = true)) {
                    "The update checksum did not match. The APK was discarded."
                }

                @Suppress("DEPRECATION")
                val archiveInfo = context.packageManager.getPackageArchiveInfo(
                    temporaryFile.absolutePath,
                    0
                ) ?: error("Android could not read the downloaded APK.")

                require(archiveInfo.packageName == PACKAGE_NAME) {
                    "The downloaded package is not the NEXO application."
                }

                val archiveCode =
                    PackageInfoCompat.getLongVersionCode(archiveInfo).toInt()
                require(archiveCode == manifest.versionCode) {
                    "The APK version does not match the published update."
                }

                if (finalFile.exists()) finalFile.delete()
                check(temporaryFile.renameTo(finalFile)) {
                    "Could not save the verified update."
                }
                finalFile
            } catch (exception: Exception) {
                if (temporaryFile.exists()) temporaryFile.delete()
                throw exception
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun validateManifest(manifest: NexoAppUpdateManifest) {
        require(manifest.packageName == PACKAGE_NAME) {
            "The update manifest is for a different application."
        }
        require(manifest.versionCode > 0 && manifest.versionName.isNotBlank()) {
            "The update manifest contains an invalid version."
        }
        require(manifest.apkUrl.startsWith(BUCKET_PUBLIC_BASE + "releases/")) {
            "The update download address is not trusted."
        }
        require(manifest.apkSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) {
            "The update checksum is invalid."
        }
        require(manifest.apkSizeBytes in 1L..MAX_APK_SIZE_BYTES) {
            "The update package size is invalid."
        }
    }
}
