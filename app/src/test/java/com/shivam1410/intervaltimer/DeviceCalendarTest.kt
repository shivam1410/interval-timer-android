package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DeviceCalendarTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 24)

    private fun at(day: Int, hour: Int, min: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, min).atZone(india).toInstant().toEpochMilli()

    private fun event(begin: Long, end: Long, allDay: Boolean = false, declined: Boolean = false, calendar: Long = 1) =
        DayEvent(7, calendar, "Standup", "Work", 0, begin, end, allDay, declined)

    private fun shown(e: DayEvent, picked: Set<Long> = setOf(1)) = eventsOn(listOf(e), today, india, picked).isNotEmpty()

    @Test fun onlyTodaysEventsShow() {
        assertTrue(shown(event(at(24, 10), at(24, 11))))
        assertFalse(shown(event(at(23, 10), at(23, 11))))
        assertFalse("ended as today began", shown(event(at(23, 22), at(24, 0))))
        assertFalse("starts as tomorrow does", shown(event(at(25, 0), at(25, 1))))
        assertTrue("no length, at midnight", shown(event(at(24, 0), at(24, 0))))
    }

    @Test fun allDayEventsStayOut() {
        assertFalse(shown(event(at(24, 0), at(25, 0), allDay = true)))
        assertFalse("a trip over several days", shown(event(at(22, 0), at(26, 0), allDay = true)))
    }

    @Test fun declinedAndUnpickedStayOut() {
        assertFalse(shown(event(at(24, 10), at(24, 11), declined = true)))
        assertFalse(shown(event(at(24, 10), at(24, 11), calendar = 2)))
        assertFalse(shown(event(at(24, 10), at(24, 11)), picked = emptySet()))
    }

    @Test fun anEventSitsWhereItStarts() {
        assertEquals(10 * 60 + 30, event(at(24, 10, 30), at(24, 11)).minuteOn(today, india))
        assertEquals("began last night", 0, event(at(23, 22), at(24, 2)).minuteOn(today, india))
    }

    @Test fun behindYouOnceItHasEnded() {
        val e = event(at(24, 10), at(24, 11))
        assertFalse(e.over(at(24, 10, 30)))
        assertTrue(e.over(at(24, 11)))
    }

    @Test fun theTitlePicksThePicture() {
        mapOf(
            "LUNCH with Sam" to "🍛", "Team breakfast" to "🍳", "Dinner" to "🍲", "Snack" to "🍪", "Evening snacks" to "🍪",
            "Flight to Delhi" to "✈️", "Sprint planning" to "🗺️", "Design reviews" to "🔍", "Sketch" to "✏️", "Music class" to "🎵", "Evening walk" to "🚶",
            "Mum's birthday dinner" to "🎂",
        ).forEach { (title, picture) -> assertEquals(title, picture, eventPicture(title)) }
    }

    @Test fun meetingsKeepTheDate() =
        listOf("Zoom call", "Team meeting", "Weekly sync", "Interview: Android", "Priya / Alex 1:1", "One on one", "Text AI Standup", "Scrum", "Daily")
            .forEach { assertEquals(it, null, eventPicture(it)) }

    /** A word inside another word is not that word, and an unknown title keeps the date. */
    @Test fun otherTitlesKeepTheDate() =
        listOf("Quarterly numbers", "Team steak night", "Already done", "Musical chairs", "Start of sprint", "Third-party access", "Recall the files", "Release 11:15", "(No title)", "").forEach { assertEquals(it, null, eventPicture(it)) }

    @Test fun startsWithTheCalendarsShowingOnThePhone() {
        val all = listOf(PhoneCalendar(1, "Work", "a", 0, true), PhoneCalendar(2, "Holidays", "a", 0, false))
        assertEquals(setOf(1L), firstPick(all))
    }
}
