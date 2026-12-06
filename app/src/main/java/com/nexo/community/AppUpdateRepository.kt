package com.nexo.community

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
data class NexoAppUpdateVariant(
    val abi: String,
    @SerialName("apk_url") val apkUrl: String,
    @SerialName("apk_sha256") val apkSha256: String,
    @SerialName("apk_size_bytes") val apkSizeBytes: Long
)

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
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("apk_variants") val apkVariants: List<NexoAppUpdateVariant> = emptyList()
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
            val coroutineContext = currentCoroutineContext()
            try {
                coroutineContext.ensureActive()
                val connection = (URL(
                    MANIFEST_URL + "?nocache=" + System.currentTimeMillis()
                ).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Accept", "application/json")
                }

                val publishedManifest = try {
                    val status = connection.responseCode
                    check(status == HttpURLConnection.HTTP_OK) {
                        "Update service returned HTTP $status."
                    }
                    coroutineContext.ensureActive()
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use {
                        json.decodeFromString<NexoAppUpdateManifest>(it.readText())
                    }
                } finally {
                    connection.disconnect()
                }

                coroutineContext.ensureActive()
                val manifest = selectCompatibleVariant(publishedManifest)
                validateManifest(manifest)

                val installed = context.packageManager.getPackageInfo(context.packageName, 0)
                val installedCode = PackageInfoCompat.getLongVersionCode(installed).toInt()
                coroutineContext.ensureActive()

                Result.success(if (manifest.versionCode > installedCode) manifest else null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    @Suppress("DEPRECATION")
    suspend fun downloadAndVerify(
        context: Context,
        manifest: NexoAppUpdateManifest
    ): Result<File> = withContext(Dispatchers.IO) {
        val coroutineContext = currentCoroutineContext()
        var temporaryFile: File? = null
        try {
            coroutineContext.ensureActive()
            validateManifest(manifest)

            val installed = context.packageManager.getPackageInfo(context.packageName, 0)
            val installedCode = PackageInfoCompat.getLongVersionCode(installed).toInt()
            require(manifest.versionCode > installedCode) {
                "This update is not newer than the installed version."
            }

            val updateDirectory = File(context.cacheDir, "updates")
            check(updateDirectory.exists() || updateDirectory.mkdirs()) {
                "Could not prepare update storage."
            }

            val finalFile = File(updateDirectory, "nexo-${manifest.versionCode}.apk")
            val partFile = File(updateDirectory, "nexo-${manifest.versionCode}.apk.part")
            temporaryFile = partFile
            if (partFile.exists()) partFile.delete()

            coroutineContext.ensureActive()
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
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val count = input.read(buffer)
                            coroutineContext.ensureActive()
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

                val signatureFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    PackageManager.GET_SIGNING_CERTIFICATES
                } else {
                    @Suppress("DEPRECATION")
                    PackageManager.GET_SIGNATURES
                }
                @Suppress("DEPRECATION")
                val archiveInfo = context.packageManager.getPackageArchiveInfo(
                    partFile.absolutePath,
                    signatureFlags
                ) ?: error("Android could not read the downloaded APK.")

                require(archiveInfo.packageName == PACKAGE_NAME) {
                    "The downloaded package is not the NEXO application."
                }
                requireMatchingSigningCertificate(context, archiveInfo)

                val archiveCode = PackageInfoCompat.getLongVersionCode(archiveInfo).toInt()
                require(archiveCode == manifest.versionCode) {
                    "The APK version does not match the published update."
                }

                coroutineContext.ensureActive()
                if (finalFile.exists()) finalFile.delete()
                check(partFile.renameTo(finalFile)) {
                    "Could not save the verified update."
                }
                temporaryFile = null
                Result.success(finalFile)
            } finally {
                connection.disconnect()
            }
        } catch (cancelled: CancellationException) {
            temporaryFile?.delete()
            throw cancelled
        } catch (error: Exception) {
            temporaryFile?.delete()
            Result.failure(error)
        }
    }

    @Suppress("DEPRECATION")
    private fun requireMatchingSigningCertificate(
        context: Context,
        candidateArchive: PackageInfo
    ) {
        val signatureFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        @Suppress("DEPRECATION")
        val installedInfo = context.packageManager.getPackageInfo(PACKAGE_NAME, signatureFlags)

        fun certificates(packageInfo: PackageInfo): Set<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.signingInfo?.apkContentsSigners
                    ?.map { it.toCharsString() }
                    ?.toSet()
                    .orEmpty()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.signatures?.map { it.toCharsString() }?.toSet().orEmpty()
            }
        }

        val installedCertificates = certificates(installedInfo)
        val candidateCertificates = certificates(candidateArchive)
        require(
            installedCertificates.isNotEmpty() &&
                installedCertificates == candidateCertificates
        ) {
            "The update is signed with a different NEXO certificate and cannot update this installation. The APK was discarded."
        }
    }

    private val supportedApkAbis = setOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

    private fun selectCompatibleVariant(
        manifest: NexoAppUpdateManifest
    ): NexoAppUpdateManifest {
        if (manifest.apkVariants.isEmpty()) return manifest

        require(manifest.apkVariants.map { it.abi }.distinct().size == manifest.apkVariants.size) {
            "The update manifest contains duplicate device architectures."
        }
        require(manifest.apkVariants.all { it.abi in supportedApkAbis }) {
            "The update manifest contains an unsupported APK architecture."
        }

        val selected = Build.SUPPORTED_ABIS.firstNotNullOfOrNull { deviceAbi ->
            manifest.apkVariants.firstOrNull { it.abi == deviceAbi }
        } ?: error(
            "No compatible NEXO update is available for this device. Supported device ABIs: " +
                Build.SUPPORTED_ABIS.joinToString()
        )

        return manifest.copy(
            apkUrl = selected.apkUrl,
            apkSha256 = selected.apkSha256,
            apkSizeBytes = selected.apkSizeBytes
        )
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
        if (manifest.apkVariants.isNotEmpty()) {
            require(manifest.apkVariants.all { variant ->
                variant.abi in supportedApkAbis &&
                    variant.apkUrl.startsWith(BUCKET_PUBLIC_BASE + "releases/") &&
                    variant.apkSha256.matches(Regex("^[a-fA-F0-9]{64}$")) &&
                    variant.apkSizeBytes in 1L..MAX_APK_SIZE_BYTES
            }) {
                "One or more device-specific APK entries are invalid."
            }
        }
    }
}
