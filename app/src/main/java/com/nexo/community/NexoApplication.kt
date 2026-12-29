package com.nexo.community

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Initializes production Supabase and the optional isolated Appwrite evaluation client. */
class NexoApplication : Application() {
    /** Process-lifetime scope for work initiated by Firebase services. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NexoSupabase.initialize(this)
        NexoAppwrite.initialize(this)
    }
}
