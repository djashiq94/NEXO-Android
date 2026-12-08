package com.nexo.community

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * App-wide diagnostic event recorder.
 *
 * Stores metadata only. Never pass message bodies, passwords, tokens, private
 * profile values, signed URLs, or raw request/response bodies to this object.
 */
internal fun removeExpectedTimeoutIfCurrent(
    pending: MutableMap<String, Runnable>,
    key: String,
    task: Runnable
): Boolean = synchronized(pending) {
    if (pending[key] === task) {
        pending.remove(key)
        true
    } else {
        false
    }
}

internal const val NEXO_DEBUGGABLE_APPLICATION_FLAG = 0x00000002

internal fun isNexoDebuggableBuild(applicationFlags: Int): Boolean =
    applicationFlags and NEXO_DEBUGGABLE_APPLICATION_FLAG != 0

/** Only a real Throwable may create a separate non-fatal Crashlytics issue. */
internal fun shouldReportNexoCrashlyticsNonFatal(error: Throwable?): Boolean =
    error != null

/** Builds a bounded feed diagnostic label without user-entered or server-provided text. */
internal fun buildNexoFeedFailureDetail(scope: String, refresh: Boolean): String {
    val safeScope = when (scope) {
        "all", "latest", "friends", "following", "favorites" -> scope
        else -> "unknown"
    }
    return "scope=$safeScope; refresh=$refresh"
}

/** Builds a minimal post-publish diagnostic label; never include post text or media paths. */
internal fun buildNexoPostPublishFailureDetail(
    mediaCount: Int,
    backgroundSelected: Boolean
): String =
    "media_count=${mediaCount.coerceIn(0, 10)}; background_selected=$backgroundSelected"

/** Keeps provider SDK error details out of logcat and Crashlytics payloads. */
internal fun buildNexoCallSdkFailureDetail(stage: String): String {
    val safeStage = when (stage) {
        "initialization", "room_join" -> stage
        else -> "unknown"
    }
    return "stage=$safeStage; provider_error_details=omitted"
}

/** Produces a fixed, allowlisted call-failure label without exception messages or request data. */
internal fun buildNexoCallLaunchFailureDetail(
    callType: String,
    error: Throwable
): String {
    val safeCallType = when (callType) {
        "audio", "video" -> callType
        else -> "unknown"
    }
    val rawExceptionType = error.javaClass.simpleName
    val safeExceptionType = rawExceptionType
        .takeIf { it.matches(Regex("[A-Za-z][A-Za-z0-9_]{0,79}")) }
        ?: "Exception"
    return "call_type=$safeCallType; exception_type=$safeExceptionType"
}

private val NEXO_CRASHLYTICS_SCREEN_PATTERN =
    Regex("""(?:^|[\s;])screen=([A-Za-z][A-Za-z0-9_]{0,39})(?=$|[\s;])""")

/** Extracts only a static screen label; route arguments and arbitrary values are rejected. */
internal fun resolveNexoCrashlyticsScreen(event: String, detail: String): String? {
    if (event != "screen_visible") return null
    return NEXO_CRASHLYTICS_SCREEN_PATTERN.find(detail)
        ?.groupValues
        ?.getOrNull(1)
        ?.takeUnless { it.equals("unknown", ignoreCase = true) }
}

private val NEXO_SDK_LOG_URL_PATTERN =
    Regex("""(?i)\b(?:https?|wss?)://[^\s"'<>]+""")
private val NEXO_SDK_LOG_JWT_PATTERN =
    Regex("""[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}\.[A-Za-z0-9_-]{12,}""")
private val NEXO_SDK_LOG_SENSITIVE_PATTERN = Regex(
    """(?i)\b(authorization|auth[_-]?token|access[_-]?token|token|password|secret|api[_-]?key|email|phone|user_id|member_id|conversation_id|call_id)\s*[:=]\s*(?:Bearer\s+)?[^\s,;}"']+"""
)
private val NEXO_SDK_LOG_BEARER_PATTERN = Regex("""(?i)\bBearer\s+[A-Za-z0-9._~+/=-]+""")

/** Redacts URLs and identity/credential fields before SDK log lines leave the device. */
internal fun sanitizeNexoSdkLogLine(line: String): String {
    val withoutUrls = NEXO_SDK_LOG_URL_PATTERN.replace(line, "[REDACTED_URL]")
    val withoutJwt = NEXO_SDK_LOG_JWT_PATTERN.replace(withoutUrls, "[REDACTED_JWT]")
    val withoutBearer = NEXO_SDK_LOG_BEARER_PATTERN.replace(withoutJwt, "Bearer [REDACTED]")
    val withoutSensitiveValues = NEXO_SDK_LOG_SENSITIVE_PATTERN.replace(withoutBearer) {
        "${it.groupValues[1]}=[REDACTED]"
    }
    return withoutSensitiveValues.replace(Regex("[\\r\\n]+"), " ").take(500)
}

object NexoDiagnostics {
    private const val TAG = "NEXO_DIAGNOSTICS"
    private const val PREFS = "nexo_diagnostics"
    private const val EVENTS_KEY = "events"
    private const val MAX_EVENTS = 1500
    private val lock = Any()
    private val events = ArrayDeque<String>()
    private val pendingExpected = mutableMapOf<String, Runnable>()
    // Defer Android Looper access until a timeout operation is actually used.
    // This keeps metadata-only diagnostics usable in plain JVM unit tests.
    private val mainHandler by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Handler(Looper.getMainLooper())
    }
    @Volatile private var initialized = false
    @Volatile private var appVersion = "unknown"

    fun initialize(context: Context, versionName: String) {
        appContext = context.applicationContext
        synchronized(lock) {
            if (initialized) return
            appVersion = versionName
            val saved = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(EVENTS_KEY, null)
            saved?.lineSequence()?.filter { it.isNotBlank() }?.forEach { events.addLast(it) }
            while (events.size > MAX_EVENTS) events.removeFirst()
            initialized = true
        }
        record("diagnostics_initialized", "version=$versionName; persistent_event_store=ready")
    }

    private fun sanitize(value: String): String =
        sanitizeNexoDiagnosticDetail(value)

    internal fun sanitizeNexoDiagnosticDetail(value: String): String {
        var safe = value
        // URLs are removed before key/value redaction so query strings and private
        // object paths cannot survive under otherwise innocuous "url=" fields.
        safe = Regex("""(?i)\b(?:https?|wss?)://[^\s"'<>]+""")
            .replace(safe, "[REDACTED_URL]")
        val patterns = listOf(
            Regex("(?i)(authorization|access[_-]?token|auth[_-]?token|token|password|secret|api[_-]?key)\\s*[:=]\\s*[^\\s,;]+"),
            Regex("(?i)(email|phone|mobile|date_of_birth|dob|message_body|content)\\s*[:=]\\s*[^,;]+"),
            Regex("(?i)(url|uri|host|path|storage_path|object_path|signed_url|media_url|room_id|participant_id|profile_id|post_id|group_id|device_id|conversation_id|call_id|user_id|member_id)\\s*[:=]\\s*[^\\s,;]+"),
            Regex("[A-Za-z0-9_-]{20,}\\.[A-Za-z0-9_-]{20,}\\.[A-Za-z0-9_-]{20,}")
        )
        patterns.forEachIndexed { index, regex ->
            safe = regex.replace(safe) { match ->
                if (index == 3) "[REDACTED_TOKEN]" else "${match.groupValues[1]}=[REDACTED]"
            }
        }
        return safe.replace(Regex("[\\r\\n]+"), " ").take(700)
    }

    fun record(event: String, detail: String = "", error: Throwable? = null) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val safeDetail = sanitize(detail)
        val safeError = error?.let {
            " exception=${it.javaClass.simpleName.ifBlank { "Throwable" }}"
        }.orEmpty()
        val line = "[$timestamp] $event" +
            if (safeDetail.isNotBlank() || safeError.isNotBlank()) " | $safeDetail$safeError" else ""

        synchronized(lock) {
            events.addLast(line)
            while (events.size > MAX_EVENTS) events.removeFirst()
            persistLocked()
        }
        // Android's Log implementation is unavailable in plain JVM unit tests;
        // diagnostics must remain best-effort and never replace the original result.
        runCatching { Log.i(TAG, line) }
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            resolveNexoCrashlyticsScreen(event, safeDetail)?.let { screen ->
                // Static labels add useful crash context without recording IDs or route arguments.
                runCatching { crashlytics.setCustomKey("nexo_current_screen", screen) }
            }
            crashlytics.log(line)
            error?.takeIf(::shouldReportNexoCrashlyticsNonFatal)?.let { throwable ->
                // Exception messages can contain request URLs or backend payloads.
                // Keep the original stack for triage but replace the message/cause
                // with the exception class so private values are not uploaded.
                val safeCause = RuntimeException(
                    "Underlying exception type: ${throwable.javaClass.simpleName.ifBlank { "Throwable" }}"
                ).apply {
                    stackTrace = throwable.stackTrace
                }
                crashlytics.recordException(
                    IllegalStateException("NEXO diagnostic [$event]: $safeDetail", safeCause)
                )
            }
        }
    }

    private fun persistLocked() {
        // The preferences store is initialized by MainActivity before app UI starts.
        // Persistence is best-effort; logging must never interrupt product features.
        runCatching {
            appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString(EVENTS_KEY, events.joinToString("\n"))?.apply()
        }
    }

    @Volatile private var appContext: Context? = null

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * Records one explicit, non-fatal Crashlytics verification event.
     *
     * This is deliberately restricted to debuggable builds and does not force
     * a process crash, enable collection, or attach account/user content.
     * Crashlytics uploads non-fatal reports on a subsequent app launch.
     */
    fun queueCrashlyticsVerificationReport(): Boolean {
        val context = appContext
        if (context == null || !isNexoDebuggableBuild(context.applicationInfo.flags)) {
            record("crashlytics_verification_blocked", "reason=debug_build_required")
            return false
        }

        return try {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCustomKey("nexo_report_type", "debug_verification")
            crashlytics.setCustomKey("nexo_build_type", "debug")
            crashlytics.setCustomKey("nexo_app_version", appVersion.take(80))
            crashlytics.log("NEXO Crashlytics debug verification: non-fatal test report.")
            crashlytics.recordException(
                IllegalStateException("NEXO Crashlytics verification test (debug build).")
            )
            // Custom keys are process-wide. Clear them immediately after the
            // test event is queued so later real crashes are not mislabelled.
            crashlytics.setCustomKey("nexo_report_type", "")
            crashlytics.setCustomKey("nexo_build_type", "")
            crashlytics.setCustomKey("nexo_app_version", "")
            record(
                "crashlytics_verification_report_queued",
                "build_type=debug; report_type=non_fatal; user_data_attached=false"
            )
            true
        } catch (error: Exception) {
            // Avoid recursively reporting a Crashlytics SDK failure back to the
            // same SDK. Keep only a safe local diagnostic marker.
            record(
                "crashlytics_verification_sdk_unavailable",
                "exception_type=" + (error.javaClass.simpleName.ifBlank { "Unknown" })
            )
            false
        }
    }

    fun beginAction(screen: String, control: String, detail: String = ""): String {
        val id = UUID.randomUUID().toString().take(8)
        record("action_tapped", "action_id=$id; screen=$screen; control=$control; $detail")
        return id
    }

    fun actionResult(actionId: String, result: String, detail: String = "") {
        record("action_result", "action_id=$actionId; result=$result; $detail")
    }

    fun operationStarted(actionId: String, operation: String, target: String) {
        record("operation_started", "action_id=$actionId; operation=$operation; target=$target")
    }

    fun databaseResult(
        actionId: String,
        table: String,
        operation: String,
        success: Boolean,
        affectedRows: Int? = null,
        durationMs: Long? = null,
        changedColumns: List<String> = emptyList(),
        error: Throwable? = null
    ) {
        record(
            if (success) "database_operation_succeeded" else "database_operation_failed",
            "action_id=$actionId; table=$table; operation=$operation; rows=$affectedRows; " +
                "duration_ms=$durationMs; changed_columns=${changedColumns.joinToString()}",
            error
        )
    }

    fun expect(actionId: String, eventName: String, timeoutMs: Long = 8000L) {
        val key = "$actionId:$eventName"
        lateinit var task: Runnable
        task = Runnable {
            // A Handler callback may already be queued when received() removes
            // it. Only report a timeout if this exact expectation is still pending.
            if (removeExpectedTimeoutIfCurrent(pendingExpected, key, task)) {
                record("expected_event_missing", "action_id=$actionId; expected=$eventName; timeout_ms=$timeoutMs")
            }
        }
        synchronized(pendingExpected) {
            pendingExpected.remove(key)?.let(mainHandler::removeCallbacks)
            pendingExpected[key] = task
        }
        mainHandler.postDelayed(task, timeoutMs.coerceAtLeast(250L))
        record("expected_event_registered", "action_id=$actionId; expected=$eventName; timeout_ms=$timeoutMs")
    }

    fun received(actionId: String, eventName: String, detail: String = "") {
        val key = "$actionId:$eventName"
        val pending = synchronized(pendingExpected) { pendingExpected.remove(key) }
        if (pending != null) mainHandler.removeCallbacks(pending)
        record("expected_event_received", "action_id=$actionId; event=$eventName; was_expected=${pending != null}; $detail")
    }

    fun cancelExpected(actionId: String, eventName: String, detail: String = "") {
        val key = "$actionId:$eventName"
        val pending = synchronized(pendingExpected) { pendingExpected.remove(key) }
        if (pending != null) mainHandler.removeCallbacks(pending)
        if (pending != null) {
            record(
                "expected_event_cancelled",
                "action_id=$actionId; expected=$eventName; $detail"
            )
        }
    }

    /**
     * Best-effort SDK/network log capture retained from the previous call diagnostics.
     * Android may restrict logcat access; failure must never affect app behavior.
     * Only matching SDK/network lines are exported and credential-like values are redacted.
     */
    private fun readFilteredSdkLogcat(): List<String> = runCatching {
        val process = ProcessBuilder(
            "logcat", "-d", "-v", "time", "-t", "2000"
        ).redirectErrorStream(true).start()
        val lines = process.inputStream.bufferedReader().use { it.readLines() }
        process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)

        val relevant = Regex(
            "(?i)(realtimekit|cloudflare|\\\\bdyte\\\\b|nexo_call|websocket|socket|ktor|okhttp|meetinginit)"
        )
        lines.filter { relevant.containsMatchIn(it) }
            .takeLast(120)
            .map(::sanitizeNexoSdkLogLine)
    }.getOrElse {
        record("sdk_logcat_unavailable", "Android did not provide filtered SDK/network logcat access.")
        emptyList()
    }

    fun snapshot(): List<String> = synchronized(lock) { events.toList() }

    fun exportText(extraDatabaseEvents: List<String> = emptyList()): String {
        val snapshot = snapshot()
        return buildString {
            appendLine("NEXO APP-WIDE DIAGNOSTICS")
            appendLine("App version: $appVersion")
            appendLine("Events: ${snapshot.size} (persistent local history)")
            appendLine("Privacy: credentials, personal values and message contents are redacted/not collected.")
            appendLine("Coverage: explicitly instrumented user actions and expected events; not every UI control is instrumented yet.")
            appendLine("Database audit: authenticated writes on 141 existing public tables; service-role/background writes without auth.uid are excluded.")
            appendLine("Missing-event alerts: emitted only for expected events registered by instrumented flows.")
            appendLine()
            snapshot.forEach { appendLine(it) }
            appendLine()
            appendLine("FILTERED REALTIMEKIT / NETWORKING SDK LOGCAT (best effort)")
            val sdkLogs = readFilteredSdkLogcat()
            if (sdkLogs.isEmpty()) appendLine("No matching SDK log lines were available; Android may restrict log access.")
            else sdkLogs.forEach { appendLine(it) }
            appendLine()
            appendLine("SERVER-SIDE DATABASE AUDIT (metadata only; scoped by Supabase RLS)")
            if (extraDatabaseEvents.isEmpty()) appendLine("No database audit rows loaded in this report refresh.")
            else extraDatabaseEvents.forEach { appendLine(it) }
        }
    }

    fun clear() {
        synchronized(lock) {
            events.clear()
            persistLocked()
        }
        synchronized(pendingExpected) {
            pendingExpected.values.forEach(mainHandler::removeCallbacks)
            pendingExpected.clear()
        }
        record("diagnostics_cleared", "Local diagnostic history cleared by user.")
    }
}

/** Compatibility facade retained for existing call diagnostics instrumentation. */
object CallDiagnostics {
    fun record(stage: String, detail: String = "", error: Throwable? = null) =
        NexoDiagnostics.record(stage, detail, error)

    fun snapshot(): List<String> = NexoDiagnostics.snapshot()
    fun exportText(extraDatabaseEvents: List<String> = emptyList()): String = NexoDiagnostics.exportText(extraDatabaseEvents)
    fun clear() = NexoDiagnostics.clear()
}
