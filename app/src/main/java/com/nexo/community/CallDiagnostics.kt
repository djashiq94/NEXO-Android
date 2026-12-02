package com.nexo.community

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small, in-process diagnostic trail for RealtimeKit calls.
 *
 * It deliberately excludes participant tokens, meeting IDs, conversation IDs,
 * user IDs, and other credentials. The trail is visible from Settings so a
 * tester can copy it even when the provider UI reports only a generic error.
 */
object CallDiagnostics {
    private const val TAG = "NEXO_CALL"
    private const val MAX_EVENTS = 100
    private val lock = Any()
    private val events = ArrayDeque<String>()

    fun record(stage: String, detail: String = "", error: Throwable? = null) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
            .format(Date())
        val safeDetail = detail
            .replace(Regex("(?i)(token|authorization|password|secret)\\s*[:=]\\s*[^,; ]+") { match -> "${match.groupValues[1]}=[redacted]" })
            .take(700)
        val errorDetail = error?.let {
            " | exception=${it.javaClass.name}: ${it.message.orEmpty().take(500)}"
        }.orEmpty()
        val line = "[$timestamp] $stage" +
            if (safeDetail.isNotBlank() || errorDetail.isNotBlank()) {
                " | $safeDetail$errorDetail"
            } else ""

        synchronized(lock) {
            events.addLast(line)
            while (events.size > MAX_EVENTS) events.removeFirst()
        }

        Log.i(TAG, line)
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.log(line)
            crashlytics.setCustomKey("nexo_call_last_stage", stage.take(100))
            crashlytics.setCustomKey("nexo_call_last_detail", safeDetail.take(900))
            crashlytics.setCustomKey("nexo_call_last_timestamp", timestamp)
            if (error != null) {
                crashlytics.recordException(
                    IllegalStateException("NEXO call diagnostic [$stage]: ${error.javaClass.name}: ${error.message}", error)
                )
            }
        }
    }

    fun snapshot(): List<String> = synchronized(lock) { events.toList() }

    fun exportText(): String {
        val snapshot = snapshot()
        return buildString {
            appendLine("NEXO RealtimeKit diagnostics")
            appendLine("App version: 0.2.0")
            appendLine("Events: ${snapshot.size}")
            appendLine()
            if (snapshot.isEmpty()) {
                appendLine("No call diagnostic events recorded in this app session.")
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }
    }

    fun clear() {
        synchronized(lock) { events.clear() }
        record("diagnostics_cleared", "Local diagnostic list cleared by user.")
    }
}
