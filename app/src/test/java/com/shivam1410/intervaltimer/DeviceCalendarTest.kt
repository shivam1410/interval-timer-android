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
        DayEvent(7, calendar, "Standup", "Work", begin, end, allDay, declined)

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

    @Test fun startsWithTheCalendarsShowingOnThePhone() {
        val all = listOf(PhoneCalendar(1, "Work", "a", 0, true), PhoneCalendar(2, "Holidays", "a", 0, false))
        assertEquals(setOf(1L), firstPick(all))
    }
}
