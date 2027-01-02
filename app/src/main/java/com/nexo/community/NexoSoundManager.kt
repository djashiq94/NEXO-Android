package com.nexo.community

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class NexoSoundCategory(
    val columnName: String,
    val title: String,
    val subtitle: String,
    val defaultSoundId: String,
    val channelPrefix: String
) {
    NOTIFICATION(
        columnName = "notification_sound",
        title = "Notifications",
        subtitle = "Likes, comments, friend requests & activity",
        defaultSoundId = "nexo_notif_sparkle",
        channelPrefix = "nexo_notif_snd_"
    ),
    MESSAGE(
        columnName = "message_sound",
        title = "Incoming messages",
        subtitle = "New Messenger chat & group alerts",
        defaultSoundId = "nexo_msg_messenger",
        channelPrefix = "nexo_msg_snd_"
    ),
    CALL(
        columnName = "call_sound",
        title = "Incoming calls",
        subtitle = "Messenger audio & video call ringtone",
        defaultSoundId = "nexo_call_wave",
        channelPrefix = "nexo_call_snd_"
    )
}

data class NexoSoundOption(
    val id: String,
    val category: NexoSoundCategory,
    val title: String,
    val description: String,
    val rawResName: String?,
    val isSystemDefault: Boolean = false,
    val isSilent: Boolean = false
)

enum class NexoCallAudioMode {
    CONNECTING,
    RINGBACK,
    INCOMING_CALL,
    BUSY
}

object NexoSoundCatalog {
    const val SYSTEM_DEFAULT_ID = "system_default"
    const val SILENT_ID = "silent"

    val notificationOptions: List<NexoSoundOption> = listOf(
        NexoSoundOption(
            id = "nexo_notif_sparkle",
            category = NexoSoundCategory.NOTIFICATION,
            title = "NEXO Sparkle",
            description = "Crisp signature chime (Default)",
            rawResName = "nexo_notif_sparkle"
        ),
        NexoSoundOption(
            id = "nexo_notif_crystal",
            category = NexoSoundCategory.NOTIFICATION,
            title = "Crystal Drop",
            description = "Bright glassy ping",
            rawResName = "nexo_notif_crystal"
        ),
        NexoSoundOption(
            id = "nexo_notif_aurora",
            category = NexoSoundCategory.NOTIFICATION,
            title = "Aurora Arpeggio",
            description = "Warm rising three-note chime",
            rawResName = "nexo_notif_aurora"
        ),
        NexoSoundOption(
            id = "nexo_notif_bloom",
            category = NexoSoundCategory.NOTIFICATION,
            title = "Social Bloom",
            description = "Gentle two-tone alert",
            rawResName = "nexo_notif_bloom"
        ),
        NexoSoundOption(
            id = "nexo_notif_bamboo",
            category = NexoSoundCategory.NOTIFICATION,
            title = "Bamboo Pop",
            description = "Soft minimal wood tap",
            rawResName = "nexo_notif_bamboo"
        ),
        NexoSoundOption(
            id = SYSTEM_DEFAULT_ID,
            category = NexoSoundCategory.NOTIFICATION,
            title = "Phone Default",
            description = "Use your device notification sound",
            rawResName = null,
            isSystemDefault = true
        ),
        NexoSoundOption(
            id = SILENT_ID,
            category = NexoSoundCategory.NOTIFICATION,
            title = "Silent",
            description = "Visual notifications only",
            rawResName = null,
            isSilent = true
        )
    )

    val messageOptions: List<NexoSoundOption> = listOf(
        NexoSoundOption(
            id = "nexo_msg_messenger",
            category = NexoSoundCategory.MESSAGE,
            title = "Messenger Ping",
            description = "Classic snappy chat chime (Default)",
            rawResName = "nexo_msg_messenger"
        ),
        NexoSoundOption(
            id = "nexo_msg_bubble",
            category = NexoSoundCategory.MESSAGE,
            title = "Chat Bubble",
            description = "Playful upward pop",
            rawResName = "nexo_msg_bubble"
        ),
        NexoSoundOption(
            id = "nexo_msg_spark",
            category = NexoSoundCategory.MESSAGE,
            title = "Quick Spark",
            description = "Bright instant two-tap tone",
            rawResName = "nexo_msg_spark"
        ),
        NexoSoundOption(
            id = "nexo_msg_amber",
            category = NexoSoundCategory.MESSAGE,
            title = "Amber Bell",
            description = "Warm soft bell tap",
            rawResName = "nexo_msg_amber"
        ),
        NexoSoundOption(
            id = "nexo_msg_note",
            category = NexoSoundCategory.MESSAGE,
            title = "Soft Note",
            description = "Subtle understated ping",
            rawResName = "nexo_msg_note"
        ),
        NexoSoundOption(
            id = SYSTEM_DEFAULT_ID,
            category = NexoSoundCategory.MESSAGE,
            title = "Phone Default",
            description = "Use your device message sound",
            rawResName = null,
            isSystemDefault = true
        ),
        NexoSoundOption(
            id = SILENT_ID,
            category = NexoSoundCategory.MESSAGE,
            title = "Silent",
            description = "Mute incoming message chime",
            rawResName = null,
            isSilent = true
        )
    )

    val callOptions: List<NexoSoundOption> = listOf(
        NexoSoundOption(
            id = "nexo_call_wave",
            category = NexoSoundCategory.CALL,
            title = "Messenger Wave",
            description = "Signature harmonic ringtone (Default)",
            rawResName = "nexo_call_wave"
        ),
        NexoSoundOption(
            id = "nexo_call_sunrise",
            category = NexoSoundCategory.CALL,
            title = "Morning Sunrise",
            description = "Bright melodic shimmer",
            rawResName = "nexo_call_sunrise"
        ),
        NexoSoundOption(
            id = "nexo_call_midnight",
            category = NexoSoundCategory.CALL,
            title = "Midnight Pulse",
            description = "Modern balanced studio tone",
            rawResName = "nexo_call_midnight"
        ),
        NexoSoundOption(
            id = "nexo_call_classic",
            category = NexoSoundCategory.CALL,
            title = "Classic Ring",
            description = "Traditional crisp double ring",
            rawResName = "nexo_call_classic"
        ),
        NexoSoundOption(
            id = "nexo_call_golden",
            category = NexoSoundCategory.CALL,
            title = "Golden Chime",
            description = "Warm rhythmic studio bells",
            rawResName = "nexo_call_golden"
        ),
        NexoSoundOption(
            id = SYSTEM_DEFAULT_ID,
            category = NexoSoundCategory.CALL,
            title = "Phone Ringtone",
            description = "Use your device default ringtone",
            rawResName = null,
            isSystemDefault = true
        ),
        NexoSoundOption(
            id = SILENT_ID,
            category = NexoSoundCategory.CALL,
            title = "Silent",
            description = "Vibrate & screen alert only",
            rawResName = null,
            isSilent = true
        )
    )

    fun optionsFor(category: NexoSoundCategory): List<NexoSoundOption> = when (category) {
        NexoSoundCategory.NOTIFICATION -> notificationOptions
        NexoSoundCategory.MESSAGE -> messageOptions
        NexoSoundCategory.CALL -> callOptions
    }

    fun normalizeSoundId(category: NexoSoundCategory, rawId: String?): String {
        val candidate = rawId?.trim().orEmpty()
        return if (optionsFor(category).any { it.id == candidate }) {
            candidate
        } else {
            category.defaultSoundId
        }
    }

    fun isValidSoundForColumn(columnName: String, soundId: String): Boolean {
        val category = NexoSoundCategory.entries.firstOrNull { it.columnName == columnName }
            ?: return false
        return optionsFor(category).any { it.id == soundId.trim() }
    }

    fun optionFor(category: NexoSoundCategory, soundId: String?): NexoSoundOption {
        val normalized = normalizeSoundId(category, soundId)
        return optionsFor(category).first { it.id == normalized }
    }

    fun labelFor(category: NexoSoundCategory, soundId: String?): String =
        optionFor(category, soundId).title

    fun channelIdFor(category: NexoSoundCategory, soundId: String?): String {
        val normalized = normalizeSoundId(category, soundId)
        return "${category.channelPrefix}$normalized"
    }

    fun previewKey(category: NexoSoundCategory, soundId: String): String =
        "${category.name}:$soundId"

    fun rawResId(soundId: String?): Int? = when (soundId?.trim()) {
        "nexo_notif_sparkle" -> R.raw.nexo_notif_sparkle
        "nexo_notif_crystal" -> R.raw.nexo_notif_crystal
        "nexo_notif_aurora" -> R.raw.nexo_notif_aurora
        "nexo_notif_bloom" -> R.raw.nexo_notif_bloom
        "nexo_notif_bamboo" -> R.raw.nexo_notif_bamboo
        "nexo_msg_messenger" -> R.raw.nexo_msg_messenger
        "nexo_msg_bubble" -> R.raw.nexo_msg_bubble
        "nexo_msg_spark" -> R.raw.nexo_msg_spark
        "nexo_msg_amber" -> R.raw.nexo_msg_amber
        "nexo_msg_note" -> R.raw.nexo_msg_note
        "nexo_call_wave" -> R.raw.nexo_call_wave
        "nexo_call_sunrise" -> R.raw.nexo_call_sunrise
        "nexo_call_midnight" -> R.raw.nexo_call_midnight
        "nexo_call_classic" -> R.raw.nexo_call_classic
        "nexo_call_golden" -> R.raw.nexo_call_golden
        "nexo_tone_connecting" -> R.raw.nexo_tone_connecting
        "nexo_tone_ringback" -> R.raw.nexo_tone_ringback
        "nexo_tone_busy" -> R.raw.nexo_tone_busy
        "nexo_tone_connected" -> R.raw.nexo_tone_connected
        "nexo_tone_ended" -> R.raw.nexo_tone_ended
        else -> null
    }

    fun resolveSoundUri(context: Context, category: NexoSoundCategory, soundId: String?): Uri? {
        val option = optionFor(category, soundId)
        if (option.isSilent) return null
        if (option.isSystemDefault) {
            return when (category) {
                NexoSoundCategory.CALL -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                NexoSoundCategory.NOTIFICATION,
                NexoSoundCategory.MESSAGE -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
        }
        val resId = rawResId(option.id) ?: return null
        return Uri.parse("android.resource://${context.packageName}/$resId")
    }
}

@Serializable
private data class NexoPushSoundPreferenceRow(
    @SerialName("notification_sound") val notificationSound: String = "nexo_notif_sparkle",
    @SerialName("message_sound") val messageSound: String = "nexo_msg_messenger",
    @SerialName("call_sound") val callSound: String = "nexo_call_wave"
)

data class NexoStoredSoundSelections(
    val notificationSound: String = NexoSoundCategory.NOTIFICATION.defaultSoundId,
    val messageSound: String = NexoSoundCategory.MESSAGE.defaultSoundId,
    val callSound: String = NexoSoundCategory.CALL.defaultSoundId
)

object NexoSoundPreferencesStore {
    private const val PREFS_NAME = "nexo_sound_prefs_v1"
    private const val KEY_LAST_USER_ID = "last_user_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun resolveUserId(context: Context, explicitUserId: String? = null): String? {
        val direct = explicitUserId?.trim().takeIf { !it.isNullOrBlank() }
        if (direct != null) return direct
        val active = runCatching { MessagingRepository.currentUserId() }.getOrNull()
            ?.trim()
            .takeIf { !it.isNullOrBlank() }
        if (active != null) return active
        return prefs(context).getString(KEY_LAST_USER_ID, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getSelectedSound(
        context: Context,
        category: NexoSoundCategory,
        userId: String? = null
    ): String {
        val sp = prefs(context)
        val uid = resolveUserId(context, userId)
        val raw = if (uid != null) {
            sp.getString("${category.columnName}_$uid", null)
                ?: sp.getString("${category.columnName}_last", null)
        } else {
            sp.getString("${category.columnName}_last", null)
        }
        return NexoSoundCatalog.normalizeSoundId(category, raw)
    }

    fun getAllSelections(context: Context, userId: String? = null): NexoStoredSoundSelections {
        return NexoStoredSoundSelections(
            notificationSound = getSelectedSound(context, NexoSoundCategory.NOTIFICATION, userId),
            messageSound = getSelectedSound(context, NexoSoundCategory.MESSAGE, userId),
            callSound = getSelectedSound(context, NexoSoundCategory.CALL, userId)
        )
    }

    fun saveSelection(
        context: Context,
        category: NexoSoundCategory,
        soundId: String,
        userId: String? = null
    ) {
        val normalized = NexoSoundCatalog.normalizeSoundId(category, soundId)
        val uid = resolveUserId(context, userId)
        prefs(context).edit().apply {
            if (uid != null) {
                putString(KEY_LAST_USER_ID, uid)
                putString("${category.columnName}_$uid", normalized)
            }
            putString("${category.columnName}_last", normalized)
            apply()
        }
    }

    fun syncFromPreferences(
        context: Context,
        preferences: NexoNotificationPreferences,
        userId: String? = null
    ) {
        val uid = resolveUserId(context, userId)
        val notif = NexoSoundCatalog.normalizeSoundId(NexoSoundCategory.NOTIFICATION, preferences.notificationSound)
        val msg = NexoSoundCatalog.normalizeSoundId(NexoSoundCategory.MESSAGE, preferences.messageSound)
        val call = NexoSoundCatalog.normalizeSoundId(NexoSoundCategory.CALL, preferences.callSound)
        prefs(context).edit().apply {
            if (uid != null) {
                putString(KEY_LAST_USER_ID, uid)
                putString("${NexoSoundCategory.NOTIFICATION.columnName}_$uid", notif)
                putString("${NexoSoundCategory.MESSAGE.columnName}_$uid", msg)
                putString("${NexoSoundCategory.CALL.columnName}_$uid", call)
            }
            putString("${NexoSoundCategory.NOTIFICATION.columnName}_last", notif)
            putString("${NexoSoundCategory.MESSAGE.columnName}_last", msg)
            putString("${NexoSoundCategory.CALL.columnName}_last", call)
            apply()
        }
    }

    suspend fun refreshFromBackendIfSignedIn(context: Context): NexoStoredSoundSelections {
        val uid = runCatching { MessagingRepository.currentUserId() }.getOrNull()
        if (!uid.isNullOrBlank()) {
            runCatching {
                NexoSupabase.client.postgrest
                    .rpc("nexo_notifications_get_preferences")
                    .decodeAs<NexoNotificationPreferences>()
            }.onSuccess { prefs ->
                syncFromPreferences(context, prefs, uid)
                NexoPushManager.syncNotificationChannels(context, prefs)
            }
        }
        return getAllSelections(context, uid)
    }

    suspend fun fetchSoundRowSafe(context: Context): NexoStoredSoundSelections {
        val uid = runCatching { MessagingRepository.currentUserId() }.getOrNull()
        if (!uid.isNullOrBlank()) {
            runCatching {
                NexoSupabase.client.postgrest
                    .rpc("nexo_notifications_get_preferences")
                    .decodeAs<NexoPushSoundPreferenceRow>()
            }.onSuccess { row ->
                saveSelection(context, NexoSoundCategory.NOTIFICATION, row.notificationSound, uid)
                saveSelection(context, NexoSoundCategory.MESSAGE, row.messageSound, uid)
                saveSelection(context, NexoSoundCategory.CALL, row.callSound, uid)
            }
        }
        return getAllSelections(context, uid)
    }
}

object NexoSoundEngine {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var previewPlayer: MediaPlayer? = null
    private var previewRingtone: Ringtone? = null
    private var effectPlayer: MediaPlayer? = null
    private var effectRingtone: Ringtone? = null

    private var callPlayer: MediaPlayer? = null
    private var callRingtone: Ringtone? = null
    private var callRepeatRunnable: Runnable? = null
    private var activeCallMode: NexoCallAudioMode? = null
    private var activeCallToken: Long = 0L

    private var lastNotificationPlayMs = 0L
    private var lastMessagePlayMs = 0L

    private val _playingPreviewKey = MutableStateFlow<String?>(null)
    val playingPreviewKey: StateFlow<String?> = _playingPreviewKey.asStateFlow()

    fun togglePreview(
        context: Context,
        category: NexoSoundCategory,
        soundId: String
    ) {
        val appContext = context.applicationContext
        val option = NexoSoundCatalog.optionFor(category, soundId)
        val key = NexoSoundCatalog.previewKey(category, option.id)

        if (_playingPreviewKey.value == key) {
            stopPreview()
            return
        }
        stopPreview()
        if (option.isSilent) {
            return
        }

        _playingPreviewKey.value = key
        val uri = NexoSoundCatalog.resolveSoundUri(appContext, category, option.id)
        if (uri == null) {
            _playingPreviewKey.value = null
            return
        }

        if (option.isSystemDefault) {
            val played = playRingtonePreview(appContext, uri, category, key)
            if (!played) _playingPreviewKey.value = null
            return
        }

        val resId = NexoSoundCatalog.rawResId(option.id) ?: run {
            _playingPreviewKey.value = null
            return
        }
        val usage = when (category) {
            NexoSoundCategory.CALL -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
            NexoSoundCategory.NOTIFICATION,
            NexoSoundCategory.MESSAGE -> AudioAttributes.USAGE_MEDIA
        }
        startRawPlayer(
            context = appContext,
            resId = resId,
            usage = usage,
            assign = { player ->
                synchronized(lock) {
                    releasePreviewPlayersLocked()
                    previewPlayer = player
                }
            },
            onFinished = {
                if (_playingPreviewKey.value == key) {
                    _playingPreviewKey.value = null
                }
            }
        )
    }

    fun stopPreview() {
        synchronized(lock) {
            releasePreviewPlayersLocked()
        }
        _playingPreviewKey.value = null
    }

    fun playNotificationSound(context: Context) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (activeCallMode != null) return
            if (now - lastNotificationPlayMs < 850L) return
            lastNotificationPlayMs = now
        }
        val soundId = NexoSoundPreferencesStore.getSelectedSound(appContext, NexoSoundCategory.NOTIFICATION)
        playOneShotChoice(appContext, NexoSoundCategory.NOTIFICATION, soundId)
    }

    fun playMessageSound(context: Context) {
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        synchronized(lock) {
            if (activeCallMode != null) return
            if (now - lastMessagePlayMs < 750L) return
            lastMessagePlayMs = now
        }
        val soundId = NexoSoundPreferencesStore.getSelectedSound(appContext, NexoSoundCategory.MESSAGE)
        playOneShotChoice(appContext, NexoSoundCategory.MESSAGE, soundId)
    }

    fun startIncomingCallRingtone(context: Context) {
        val appContext = context.applicationContext
        val soundId = NexoSoundPreferencesStore.getSelectedSound(appContext, NexoSoundCategory.CALL)
        val option = NexoSoundCatalog.optionFor(NexoSoundCategory.CALL, soundId)
        stopPreview()
        synchronized(lock) {
            if (activeCallMode == NexoCallAudioMode.INCOMING_CALL) return
            stopCallLoopsLocked()
            if (option.isSilent) return
            activeCallMode = NexoCallAudioMode.INCOMING_CALL
            val token = ++activeCallToken
            scheduleIncomingCallCycleLocked(appContext, option, token)
        }
    }

    fun startOutgoingConnectingTone(context: Context) {
        val appContext = context.applicationContext
        stopPreview()
        synchronized(lock) {
            if (activeCallMode == NexoCallAudioMode.CONNECTING) return
            stopCallLoopsLocked()
            activeCallMode = NexoCallAudioMode.CONNECTING
            val token = ++activeCallToken
            scheduleToneLoopLocked(
                context = appContext,
                resId = R.raw.nexo_tone_connecting,
                usage = AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
                gapMs = 800L,
                maxCycles = 40,
                token = token
            )
        }
    }

    fun startOutgoingRingbackTone(context: Context) {
        val appContext = context.applicationContext
        stopPreview()
        synchronized(lock) {
            if (activeCallMode == NexoCallAudioMode.RINGBACK) return
            stopCallLoopsLocked()
            activeCallMode = NexoCallAudioMode.RINGBACK
            val token = ++activeCallToken
            scheduleToneLoopLocked(
                context = appContext,
                resId = R.raw.nexo_tone_ringback,
                usage = AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
                gapMs = 1450L,
                maxCycles = 30,
                token = token
            )
        }
    }

    fun playBusyTone(context: Context) {
        val appContext = context.applicationContext
        stopPreview()
        synchronized(lock) {
            stopCallLoopsLocked()
            activeCallMode = NexoCallAudioMode.BUSY
            val token = ++activeCallToken
            scheduleToneLoopLocked(
                context = appContext,
                resId = R.raw.nexo_tone_busy,
                usage = AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
                gapMs = 550L,
                maxCycles = 2,
                token = token
            )
        }
    }

    fun playCallConnectedChime(context: Context) {
        val appContext = context.applicationContext
        stopCallLoops()
        playOneShotRaw(
            context = appContext,
            resId = R.raw.nexo_tone_connected,
            usage = AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
        )
    }

    fun playCallEndedChime(context: Context) {
        val appContext = context.applicationContext
        stopCallLoops()
        playOneShotRaw(
            context = appContext,
            resId = R.raw.nexo_tone_ended,
            usage = AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
        )
    }

    fun stopCallLoops() {
        synchronized(lock) {
            stopCallLoopsLocked()
        }
    }

    private fun playOneShotChoice(
        context: Context,
        category: NexoSoundCategory,
        soundId: String
    ) {
        val option = NexoSoundCatalog.optionFor(category, soundId)
        if (option.isSilent) return
        if (!isRingerAudible(context)) return

        if (option.isSystemDefault) {
            val uri = NexoSoundCatalog.resolveSoundUri(context, category, option.id) ?: return
            runCatching {
                val ringtone = RingtoneManager.getRingtone(context, uri)
                if (ringtone != null) {
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    synchronized(lock) {
                        runCatching { effectRingtone?.stop() }
                        effectRingtone = ringtone
                    }
                    ringtone.play()
                }
            }
            return
        }

        val resId = NexoSoundCatalog.rawResId(option.id) ?: return
        val usage = if (category == NexoSoundCategory.MESSAGE) {
            AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT
        } else {
            AudioAttributes.USAGE_NOTIFICATION
        }
        playOneShotRaw(context, resId, usage)
    }

    private fun playOneShotRaw(context: Context, resId: Int, usage: Int) {
        startRawPlayer(
            context = context,
            resId = resId,
            usage = usage,
            assign = { player ->
                synchronized(lock) {
                    runCatching {
                        effectPlayer?.stop()
                        effectPlayer?.release()
                    }
                    effectPlayer = player
                }
            },
            onFinished = {
                synchronized(lock) {
                    effectPlayer = null
                }
            }
        )
    }

    private fun playRingtonePreview(
        context: Context,
        uri: Uri,
        category: NexoSoundCategory,
        key: String
    ): Boolean {
        return runCatching {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(
                    if (category == NexoSoundCategory.CALL) {
                        AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                    } else {
                        AudioAttributes.USAGE_MEDIA
                    }
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            synchronized(lock) {
                releasePreviewPlayersLocked()
                previewRingtone = ringtone
            }
            ringtone.play()
            mainHandler.postDelayed({
                synchronized(lock) {
                    if (previewRingtone === ringtone) {
                        runCatching { ringtone.stop() }
                        previewRingtone = null
                        if (_playingPreviewKey.value == key) {
                            _playingPreviewKey.value = null
                        }
                    }
                }
            }, 3200L)
            true
        }.getOrDefault(false)
    }

    private fun scheduleIncomingCallCycleLocked(
        context: Context,
        option: NexoSoundOption,
        token: Long
    ) {
        if (token != activeCallToken || activeCallMode != NexoCallAudioMode.INCOMING_CALL) return
        if (!isRingerAudible(context)) {
            val retry = Runnable {
                synchronized(lock) { scheduleIncomingCallCycleLocked(context, option, token) }
            }
            callRepeatRunnable = retry
            mainHandler.postDelayed(retry, 1500L)
            return
        }

        if (option.isSystemDefault) {
            val uri = NexoSoundCatalog.resolveSoundUri(context, NexoSoundCategory.CALL, option.id)
            if (uri != null) {
                runCatching {
                    val ringtone = RingtoneManager.getRingtone(context, uri)
                    if (ringtone != null) {
                        ringtone.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        callRingtone = ringtone
                        ringtone.play()
                    }
                }
            }
            val next = Runnable {
                synchronized(lock) {
                    if (token == activeCallToken && activeCallMode == NexoCallAudioMode.INCOMING_CALL) {
                        runCatching { callRingtone?.stop() }
                        scheduleIncomingCallCycleLocked(context, option, token)
                    }
                }
            }
            callRepeatRunnable = next
            mainHandler.postDelayed(next, 2800L)
            return
        }

        val resId = NexoSoundCatalog.rawResId(option.id) ?: return
        startRawPlayer(
            context = context,
            resId = resId,
            usage = AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
            assign = { player ->
                synchronized(lock) {
                    if (token != activeCallToken) {
                        runCatching { player.stop(); player.release() }
                        return@synchronized
                    }
                    runCatching {
                        callPlayer?.stop()
                        callPlayer?.release()
                    }
                    callPlayer = player
                }
            },
            onFinished = {
                val next = Runnable {
                    synchronized(lock) {
                        if (token == activeCallToken && activeCallMode == NexoCallAudioMode.INCOMING_CALL) {
                            scheduleIncomingCallCycleLocked(context, option, token)
                        }
                    }
                }
                synchronized(lock) {
                    if (token == activeCallToken && activeCallMode == NexoCallAudioMode.INCOMING_CALL) {
                        callRepeatRunnable = next
                        mainHandler.postDelayed(next, 750L)
                    }
                }
            }
        )
    }

    private fun scheduleToneLoopLocked(
        context: Context,
        resId: Int,
        usage: Int,
        gapMs: Long,
        maxCycles: Int,
        token: Long,
        cycle: Int = 1
    ) {
        if (token != activeCallToken || cycle > maxCycles) {
            if (token == activeCallToken) activeCallMode = null
            return
        }
        startRawPlayer(
            context = context,
            resId = resId,
            usage = usage,
            assign = { player ->
                synchronized(lock) {
                    if (token != activeCallToken) {
                        runCatching { player.stop(); player.release() }
                        return@synchronized
                    }
                    runCatching {
                        callPlayer?.stop()
                        callPlayer?.release()
                    }
                    callPlayer = player
                }
            },
            onFinished = {
                synchronized(lock) {
                    if (token != activeCallToken) return@synchronized
                    if (cycle >= maxCycles) {
                        activeCallMode = null
                        return@synchronized
                    }
                    val next = Runnable {
                        synchronized(lock) {
                            scheduleToneLoopLocked(
                                context = context,
                                resId = resId,
                                usage = usage,
                                gapMs = gapMs,
                                maxCycles = maxCycles,
                                token = token,
                                cycle = cycle + 1
                            )
                        }
                    }
                    callRepeatRunnable = next
                    mainHandler.postDelayed(next, gapMs)
                }
            }
        )
    }

    private fun startRawPlayer(
        context: Context,
        resId: Int,
        usage: Int,
        assign: (MediaPlayer) -> Unit,
        onFinished: () -> Unit
    ) {
        runCatching {
            val afd = context.resources.openRawResourceFd(resId) ?: run {
                onFinished()
                return
            }
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player.setOnPreparedListener { mp ->
                assign(mp)
                runCatching { mp.start() }.onFailure {
                    runCatching { mp.release() }
                    onFinished()
                }
            }
            player.setOnCompletionListener { mp ->
                runCatching { mp.release() }
                onFinished()
            }
            player.setOnErrorListener { mp, _, _ ->
                runCatching { mp.release() }
                onFinished()
                true
            }
            player.prepareAsync()
        }.onFailure {
            onFinished()
        }
    }

    private fun isRingerAudible(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun releasePreviewPlayersLocked() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        runCatching { previewRingtone?.stop() }
        previewRingtone = null
    }

    private fun stopCallLoopsLocked() {
        activeCallToken++
        activeCallMode = null
        callRepeatRunnable?.let { mainHandler.removeCallbacks(it) }
        callRepeatRunnable = null
        runCatching {
            callPlayer?.stop()
            callPlayer?.release()
        }
        callPlayer = null
        runCatching { callRingtone?.stop() }
        callRingtone = null
    }
}
