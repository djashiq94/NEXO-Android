package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class NexoEventsFilter(val filterKey: String, val label: String) {
    UPCOMING("upcoming", "Upcoming"),
    GOING("going", "Going"),
    INTERESTED("interested", "Interested"),
    HOSTING("hosting", "Hosting"),
    PAST("past", "Past")
}

enum class NexoEventRsvpStatus(val statusKey: String, val label: String) {
    GOING("going", "Going"),
    INTERESTED("interested", "Interested"),
    NOT_GOING("not_going", "Can't go"),
    NONE("none", "Clear RSVP");

    companion object {
        fun fromKey(raw: String?): NexoEventRsvpStatus? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.statusKey == normalized }
        }
    }
}

enum class NexoEventVisibility(val visibilityKey: String, val label: String) {
    PUBLIC("public", "Public"),
    FRIENDS("friends", "Friends")
}

private val NexoLocalEventDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

private val NexoDisplayEventDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.US)

private val NexoDisplayEventMonthFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM", Locale.US)

private val NexoDisplayEventDayFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d", Locale.US)

fun nextNexoEventRsvpStatus(
    currentStatus: String?,
    tappedStatus: NexoEventRsvpStatus
): NexoEventRsvpStatus {
    val active = NexoEventRsvpStatus.fromKey(currentStatus)
    return if (active == tappedStatus) NexoEventRsvpStatus.NONE else tappedStatus
}

fun parseNexoEventDateTimeInput(
    raw: String,
    zoneId: ZoneId = ZoneId.systemDefault()
): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return try {
        Instant.parse(trimmed).toString()
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(trimmed).toInstant().toString()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(trimmed, NexoLocalEventDateTimeFormatter)
                    .atZone(zoneId)
                    .toInstant()
                    .toString()
            } catch (_: Exception) {
                null
            }
        }
    }
}

fun computeNexoTonightEventPreset(
    now: LocalDateTime = LocalDateTime.now()
): LocalDateTime {
    val tonightSevenPm = now.withHour(19).withMinute(0).withSecond(0).withNano(0)
    val oneHourFromNow = now.plusHours(1).withSecond(0).withNano(0)
    return if (oneHourFromNow.isAfter(tonightSevenPm)) oneHourFromNow else tonightSevenPm
}

fun validateNexoEventDraft(
    title: String,
    description: String,
    locationText: String,
    isOnline: Boolean,
    startsAtIso: String?,
    endsAtIso: String? = null
): String? {
    val cleanTitle = title.trim()
    val cleanDesc = description.trim()
    val cleanLoc = locationText.trim()
    val normalizedStart = startsAtIso?.let(::parseNexoEventDateTimeInput)
    val normalizedEnd = endsAtIso?.takeIf { it.isNotBlank() }?.let(::parseNexoEventDateTimeInput)
    return when {
        cleanTitle.length !in 2..120 -> "Event title must be between 2 and 120 characters."
        cleanDesc.length > 3000 -> "Description must be 3,000 characters or fewer."
        cleanLoc.length > 160 -> "Location must be 160 characters or fewer."
        normalizedStart == null -> "Enter a valid start date and time (YYYY-MM-DD HH:mm)."
        !endsAtIso.isNullOrBlank() && normalizedEnd == null ->
            "Enter a valid end date and time (YYYY-MM-DD HH:mm)."
        normalizedEnd != null && Instant.parse(normalizedEnd).isBefore(Instant.parse(normalizedStart)) ->
            "Event end time cannot be before start time."
        else -> null
    }
}

fun formatNexoEventDateTime(
    iso: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    if (iso.isNullOrBlank()) return "Date TBD"
    val instant = parseNexoEventInstant(iso) ?: return iso.take(16).replace('T', ' ')
    return NexoDisplayEventDateTimeFormatter.format(instant.atZone(zoneId))
}

fun formatNexoLocalTimestamp(
    iso: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): String? {
    if (iso.isNullOrBlank()) return null
    val instant = parseNexoEventInstant(iso) ?: return iso.take(16).replace('T', ' ')
    return NexoDisplayEventDateTimeFormatter.format(instant.atZone(zoneId))
}

fun extractNexoEventMonthDay(
    iso: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): Pair<String, String> {
    val instant = iso?.let(::parseNexoEventInstant) ?: return "TBD" to "--"
    val zoned = instant.atZone(zoneId)
    return NexoDisplayEventMonthFormatter.format(zoned).uppercase(Locale.US) to
        NexoDisplayEventDayFormatter.format(zoned)
}

private fun parseNexoEventInstant(iso: String): Instant? = try {
    Instant.parse(iso.trim())
} catch (_: Exception) {
    try {
        OffsetDateTime.parse(iso.trim()).toInstant()
    } catch (_: Exception) {
        null
    }
}

fun applyNexoEventRsvpUpdate(
    events: List<NexoEventItem>,
    eventId: String,
    result: NexoEventRsvpResult
): List<NexoEventItem> = events.map { event ->
    if (event.eventId == eventId) {
        event.copy(
            viewerRsvp = result.viewerRsvp,
            goingCount = result.goingCount,
            interestedCount = result.interestedCount
        )
    } else {
        event
    }
}

@Serializable
data class NexoEventItem(
    @SerialName("event_id") val eventId: String,
    @SerialName("creator_user_id") val creatorUserId: String,
    @SerialName("host_name") val hostName: String = "NEXO member",
    @SerialName("group_id") val groupId: String? = null,
    val title: String = "",
    val description: String = "",
    @SerialName("location_text") val locationText: String = "",
    @SerialName("is_online") val isOnline: Boolean = false,
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String? = null,
    val visibility: String = "friends",
    val status: String = "active",
    @SerialName("going_count") val goingCount: Long = 0L,
    @SerialName("interested_count") val interestedCount: Long = 0L,
    @SerialName("viewer_rsvp") val viewerRsvp: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoEventRsvpResult(
    @SerialName("viewer_rsvp") val viewerRsvp: String? = null,
    @SerialName("going_count") val goingCount: Long = 0L,
    @SerialName("interested_count") val interestedCount: Long = 0L
)

object EventsRepository {

    suspend fun loadEvents(
        filter: NexoEventsFilter = NexoEventsFilter.UPCOMING,
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoEventItem>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_events_list",
            buildJsonObject {
                put("p_filter", filter.filterKey)
                put("p_limit", limit.coerceIn(1, 50))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoEventItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Events could not be loaded.")
            )
        )
    }

    suspend fun createEvent(
        title: String,
        description: String,
        locationText: String,
        isOnline: Boolean,
        startsAtIso: String,
        endsAtIso: String? = null,
        visibility: NexoEventVisibility = NexoEventVisibility.FRIENDS,
        groupId: String? = null
    ): Result<String> = try {
        val validationError = validateNexoEventDraft(
            title = title,
            description = description,
            locationText = locationText,
            isOnline = isOnline,
            startsAtIso = startsAtIso,
            endsAtIso = endsAtIso
        )
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val normalizedStart = parseNexoEventDateTimeInput(startsAtIso)
            ?: return Result.failure(IllegalArgumentException("Enter a valid start date and time."))
        val normalizedEnd = endsAtIso?.takeIf { it.isNotBlank() }?.let(::parseNexoEventDateTimeInput)
        val eventId = NexoSupabase.client.postgrest.rpc(
            "nexo_events_create",
            buildJsonObject {
                put("p_title", title.trim())
                put("p_description", description.trim())
                put("p_location_text", locationText.trim())
                put("p_is_online", isOnline)
                put("p_starts_at", normalizedStart)
                if (normalizedEnd == null) {
                    put("p_ends_at", JsonNull)
                } else {
                    put("p_ends_at", normalizedEnd)
                }
                put("p_visibility", visibility.visibilityKey)
                if (groupId.isNullOrBlank()) {
                    put("p_group_id", JsonNull)
                } else {
                    put("p_group_id", groupId)
                }
            }
        ).decodeAs<String>()
        Result.success(eventId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Event could not be created.")
            )
        )
    }

    suspend fun setRsvp(
        eventId: String,
        status: NexoEventRsvpStatus
    ): Result<NexoEventRsvpResult> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_events_set_rsvp",
            buildJsonObject {
                put("p_event_id", eventId)
                put("p_status", status.statusKey)
            }
        ).decodeList<NexoEventRsvpResult>()
        val result = rows.firstOrNull()
            ?: throw IllegalStateException("RSVP could not be updated.")
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "RSVP could not be updated.")
            )
        )
    }

    suspend fun cancelEvent(eventId: String): Result<Boolean> = try {
        val cancelledOk = NexoSupabase.client.postgrest.rpc(
            "nexo_events_cancel",
            buildJsonObject { put("p_event_id", eventId) }
        ).decodeAs<Boolean>()
        Result.success(cancelledOk)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Event could not be cancelled.")
            )
        )
    }
}
