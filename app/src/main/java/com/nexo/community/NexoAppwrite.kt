package com.nexo.community

import android.content.Context
import io.appwrite.Client
import io.appwrite.services.Account

/**
 * Appwrite evaluation client.
 *
 * Supabase remains the active production backend. This client is initialized only
 * when an evaluation endpoint and project ID are supplied through Gradle properties
 * or environment variables. It must not be used for production data until the
 * migration's authentication, account-slot, permission, and parity gates pass.
 */
object NexoAppwrite {
    @Volatile
    private var activeClient: Client? = null

    @Volatile
    private var activeAccount: Account? = null

    @Volatile
    private var activeSettings: NexoAppwriteSettings? = null

    val isConfigured: Boolean
        get() = activeSettings?.isConfigured == true && activeClient != null

    val client: Client
        get() = checkNotNull(activeClient) {
            "NEXO Appwrite is not configured. Set NEXO_APPWRITE_PROJECT_ID first."
        }

    val account: Account
        get() = checkNotNull(activeAccount) {
            "NEXO Appwrite is not configured. Set NEXO_APPWRITE_PROJECT_ID first."
        }

    @Synchronized
    fun initialize(context: Context) {
        val settings = NexoAppwriteSettings.from(
            endpoint = BuildConfig.NEXO_APPWRITE_ENDPOINT,
            projectId = BuildConfig.NEXO_APPWRITE_PROJECT_ID
        )
        activeSettings = settings

        if (!settings.isConfigured) {
            activeAccount = null
            activeClient = null
            return
        }

        // Appwrite SDK 32.0.0 persists auth/device cookies in SharedPreferences. Intercept
        // its cookie preference file so cookie values are AES-GCM encrypted at rest.
        val client = Client(NexoAppwriteCookieContext(context.applicationContext))
            .setEndpoint(settings.endpoint)
            .setProject(settings.projectId)

        activeClient = client
        activeAccount = Account(client)
    }
}

internal data class NexoAppwriteSettings(
    val endpoint: String,
    val projectId: String
) {
    val isConfigured: Boolean
        get() = endpoint.isNotBlank() && projectId.isNotBlank()

    companion object {
        const val DEFAULT_ENDPOINT = "https://sgp.cloud.appwrite.io/v1"

        fun from(endpoint: String?, projectId: String?): NexoAppwriteSettings =
            NexoAppwriteSettings(
                endpoint = endpoint?.trim()?.takeIf(String::isNotEmpty) ?: DEFAULT_ENDPOINT,
                projectId = projectId?.trim().orEmpty()
            )
    }
}
