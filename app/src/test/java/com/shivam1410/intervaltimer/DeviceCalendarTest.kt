package com.shivam1410.intervaltimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class DeviceCalendarTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val newYork = ZoneId.of("America/New_York")
    private val today = LocalDate.of(2026, 12, 24)

    private fun at(day: Int, hour: Int, min: Int = 0, zone: ZoneId = india) =
        LocalDateTime.of(2026, 12, day, hour, min).atZone(zone).toInstant().toEpochMilli()

    private fun event(begin: Long, end: Long, allDay: Boolean = false, declined: Boolean = false, calendar: Long = 1) =
        DayEvent(7, calendar, "Standup", "Work", begin, end, allDay, declined)

    private fun shown(e: DayEvent, zone: ZoneId = india, picked: Set<Long> = setOf(1)) = eventsOn(listOf(e), today, zone, picked).isNotEmpty()

    @Test fun onlyTodaysEventsShow() {
        assertTrue(shown(event(at(24, 10), at(24, 11))))
        assertFalse(shown(event(at(23, 10), at(23, 11))))
        assertFalse("ended as today began", shown(event(at(23, 22), at(24, 0))))
        assertFalse("starts as tomorrow does", shown(event(at(25, 0), at(25, 1))))
        assertTrue("no length, at midnight", shown(event(at(24, 0), at(24, 0))))
    }

    /** All-day events are stored as UTC days: read as local time, yesterday's would hang on into today in India. */
    @Test fun allDayEventsKeepToTheirOwnDay() {
        fun allDay(day: Int, days: Int = 1) = event(at(day, 0, zone = ZoneOffset.UTC), at(day + days, 0, zone = ZoneOffset.UTC), allDay = true)
        listOf(india, newYork).forEach { zone ->
            assertTrue(shown(allDay(24), zone))
            assertFalse(shown(allDay(23), zone))
            assertFalse(shown(allDay(25), zone))
            assertTrue("a trip over several days", shown(allDay(22, days = 4), zone))
        }
    }

    @Test fun declinedAndUnpickedStayOut() {
        assertFalse(shown(event(at(24, 10), at(24, 11), declined = true)))
        assertFalse(shown(event(at(24, 10), at(24, 11), calendar = 2)))
        assertFalse(shown(event(at(24, 10), at(24, 11)), picked = emptySet()))
    }

    @Test fun allDayComesBeforeEveryHour() {
        assertEquals(ALL_DAY, event(at(24, 0), at(25, 0), allDay = true).minuteOn(today, india))
        assertEquals(10 * 60 + 30, event(at(24, 10, 30), at(24, 11)).minuteOn(today, india))
        assertEquals("began last night", 0, event(at(23, 22), at(24, 2)).minuteOn(today, india))
        assertTrue(ALL_DAY < 0)
    }

    @Test fun behindYouOnceItHasEnded() {
        val e = event(at(24, 10), at(24, 11))
        assertFalse(e.over(at(24, 10, 30)))
        assertTrue(e.over(at(24, 11)))
        assertFalse("all-day is never over today", event(0, 1, allDay = true).over(at(24, 11)))
    }

    @Test fun startsWithTheCalendarsShowingOnThePhone() {
        val all = listOf(PhoneCalendar(1, "Work", "a", 0, true), PhoneCalendar(2, "Holidays", "a", 0, false))
        assertEquals(setOf(1L), firstPick(all))
    }
}
