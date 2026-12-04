package com.nexo.community

import android.app.Application

/** Initializes the active Supabase account before any UI, service or worker accesses it. */
class NexoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NexoSupabase.initialize(this)
    }
}
