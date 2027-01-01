package com.nexo.community

import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoEventsTest {

    @Test
    fun eventsFilterKeysMatchBackendContract() {
        assertEquals(
            listOf("upcoming", "going", "interested", "hosting", "past"),
            NexoEventsFilter.entries.map { it.filterKey }
        )
    }

    @Test
    fun rsvpToggleClearsWhenTappingActiveSelection() {
        assertEquals(
            NexoEventRsvpStatus.GOING,
            nextNexoEventRsvpStatus(currentStatus = null, tappedStatus = NexoEventRsvpStatus.GOING)
        )
        assertEquals(
            NexoEventRsvpStatus.NONE,
            nextNexoEventRsvpStatus(currentStatus = "going", tappedStatus = NexoEventRsvpStatus.GOING)
        )
        assertEquals(
            NexoEventRsvpStatus.INTERESTED,
            nextNexoEventRsvpStatus(currentStatus = "going", tappedStatus = NexoEventRsvpStatus.INTERESTED)
        )
    }

    @Test
    fun parseEventDateTimeInputHandlesLocalAndIsoFormats() {
        val fromLocal = parseNexoEventDateTimeInput("2027-02-14 18:30", ZoneOffset.UTC)
        assertEquals("2027-02-14T18:30:00Z", fromLocal)

        val fromIso = parseNexoEventDateTimeInput("2027-02-14T18:30:00+06:00", ZoneOffset.UTC)
        assertEquals("2027-02-14T12:30:00Z", fromIso)

        assertNull(parseNexoEventDateTimeInput("not-a-date", ZoneOffset.UTC))
        assertNull(parseNexoEventDateTimeInput("", ZoneOffset.UTC))
    }

    @Test
    fun validateEventDraftChecksBoundsAndValidDate() {
        assertNotNull(
            validateNexoEventDraft(
                title = "A",
                description = "",
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = "2027-02-14T18:30:00Z"
            )
        )
        assertNotNull(
            validateNexoEventDraft(
                title = "NEXO Community Meetup",
                description = "d".repeat(3001),
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = "2027-02-14T18:30:00Z"
            )
        )
        assertNotNull(
            validateNexoEventDraft(
                title = "NEXO Community Meetup",
                description = "Evening coffee",
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = null
            )
        )
        assertNull(
            validateNexoEventDraft(
                title = "NEXO Community Meetup",
                description = "Evening coffee",
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = "2027-02-14T18:30:00Z"
            )
        )
    }

    @Test
    fun formatEventDateTimeProducesReadableOutput() {
        val formatted = formatNexoEventDateTime("2027-02-14T18:30:00Z", ZoneId.of("UTC"))
        assertTrue(formatted.contains("Feb 14"))
        assertEquals("Date TBD", formatNexoEventDateTime(null, ZoneId.of("UTC")))
    }

    @Test
    fun applyEventRsvpUpdateUpdatesMatchingEventOnly() {
        val e1 = NexoEventItem(
            eventId = "ev-1",
            creatorUserId = "u1",
            hostName = "Host A",
            title = "Meetup",
            startsAt = "2027-02-14T18:30:00Z",
            goingCount = 1,
            interestedCount = 2,
            viewerRsvp = null
        )
        val e2 = e1.copy(eventId = "ev-2", title = "Workshop")
        val updated = applyNexoEventRsvpUpdate(
            events = listOf(e1, e2),
            eventId = "ev-1",
            result = NexoEventRsvpResult(
                viewerRsvp = "going",
                goingCount = 2,
                interestedCount = 2
            )
        )
        assertEquals("going", updated[0].viewerRsvp)
        assertEquals(2L, updated[0].goingCount)
        assertNull(updated[1].viewerRsvp)
        assertEquals(1L, updated[1].goingCount)
    }

    @Test
    fun tonightPresetNeverReturnsPastTimeAfterSevenPm() {
        val lateEvening = java.time.LocalDateTime.of(2027, 2, 14, 20, 30)
        val preset = computeNexoTonightEventPreset(lateEvening)
        assertTrue(preset.isAfter(lateEvening))

        val afternoon = java.time.LocalDateTime.of(2027, 2, 14, 14, 0)
        val eveningPreset = computeNexoTonightEventPreset(afternoon)
        assertEquals(java.time.LocalDateTime.of(2027, 2, 14, 19, 0), eveningPreset)
    }

    @Test
    fun validateEventDraftRejectsEndTimeBeforeStartTime() {
        assertNotNull(
            validateNexoEventDraft(
                title = "NEXO Meetup",
                description = "",
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = "2027-02-14T18:30:00Z",
                endsAtIso = "2027-02-14T17:30:00Z"
            )
        )
        assertNull(
            validateNexoEventDraft(
                title = "NEXO Meetup",
                description = "",
                locationText = "Dhaka",
                isOnline = false,
                startsAtIso = "2027-02-14T18:30:00Z",
                endsAtIso = "2027-02-14T20:30:00Z"
            )
        )
    }
}
