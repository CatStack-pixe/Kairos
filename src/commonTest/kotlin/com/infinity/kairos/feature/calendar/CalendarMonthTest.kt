package com.infinity.kairos.feature.calendar

import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Person
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.onDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CalendarMonthTest {
    @Test
    fun gridsSpanCompleteMondayBasedWeeks() {
        val months = mapOf(
            YearMonth(2027, 2) to 4,
            YearMonth(2026, 12) to 5,
            YearMonth(2026, 11) to 6,
            YearMonth(2024, 2) to 5,
        )
        for ((month, count) in months) {
            val weeks = CalendarMonth(month, emptyList()).weeks
            assertEquals(count, weeks.size)
            assertTrue(weeks.all { it.size == 7 })
            val days = weeks.flatten()
            assertEquals(month.firstDay.dayOfWeek.ordinal, days.indexOf(month.firstDay))
            assertEquals((1..month.numberOfDays).map { month.onDay(it) }, days.filterNotNull())
        }
    }

    @Test
    fun outgoingAndIncomingMonthsKeepTheirOwnBirthdayMarkers() {
        val person = Person(
            id = "p-1",
            displayName = "若依",
            birthday = Birthday(CalendarKind.GREGORIAN, month = 12, day = 31),
        )
        val december = CalendarMonth(YearMonth(2026, 12), listOf(person))
        val january = CalendarMonth(YearMonth(2027, 1), listOf(person))

        assertEquals(listOf(person), december.birthdays[LocalDate(2026, 12, 31)])
        assertTrue(january.birthdays.isEmpty())
    }
}
