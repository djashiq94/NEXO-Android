package com.nexo.community

import android.app.Application

/** Initializes production Supabase and the optional isolated Appwrite evaluation client. */
class NexoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NexoSupabase.initialize(this)
        NexoAppwrite.initialize(this)
    }
}
