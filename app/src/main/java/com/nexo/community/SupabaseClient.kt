package com.nexo.community

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest

object NexoSupabase {

    val client = createSupabaseClient(
        supabaseUrl = "https://ruerfdxpbywfyqtgzopi.supabase.co",
        supabaseKey = "sb_publishable_gJ-hFFeg5VaKAU6dFUn_GQ_JuUFbHvK"
    ) {
        install(Auth) {
            host = "login-callback"
            scheme = "com.nexo.community"
        }

        install(Postgrest)
    }
}
