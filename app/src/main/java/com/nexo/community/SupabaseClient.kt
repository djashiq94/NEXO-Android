
package com.nexo.community

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.functions.Functions
import io.ktor.client.engine.okhttp.OkHttp

object NexoSupabase {

    val client = createSupabaseClient(
        supabaseUrl = "https://ruerfdxpbywfyqtgzopi.supabase.co",
        supabaseKey = "sb_publishable_gJ-hFFeg5VaKAU6dFUn_GQ_JuUFbHvK"
    ) {
        // Supabase Realtime requires WebSocket support. The Ktor Android engine
        // does not implement WebSocketCapability; use OkHttp explicitly.
        httpEngine = OkHttp.create()
        install(Auth) {
            host = "login-callback"
            scheme = "com.nexo.community"

            // Persistent authentication
            autoSaveToStorage = true
            autoLoadFromStorage = true
            alwaysAutoRefresh = true
            enableLifecycleCallbacks = true
        }

        install(Postgrest)

        // Profile and cover photo storage
        install(Storage)

        // Live online/offline presence
        install(Realtime)

        // Secure Edge Function calls (provider credentials remain server-side)
        install(Functions)
    }
}
