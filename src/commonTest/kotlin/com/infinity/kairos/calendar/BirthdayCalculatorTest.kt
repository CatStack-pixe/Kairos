package com.infinity.kairos.calendar

import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.February29Policy
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.model.ReminderPreferences
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BirthdayCalculatorTest {
    @Test
    fun firstLunarDayShowsOnlyTheMonthName() {
        assertEquals("正月", BirthdayCalculator.lunarDayLabel(LocalDate(2024, 2, 10)))
    }

    @Test
    fun convertsChineseNewYearToGregorianDate() {
        val birthday = Birthday(CalendarKind.LUNAR, month = 1, day = 1)

        assertEquals(LocalDate(2024, 2, 10), BirthdayCalculator.occurrenceForYear(birthday, 2024))
    }

    @Test
    fun leapMonthCanSkipOrUseRegularMonth() {
        val skip = Birthday(
            CalendarKind.LUNAR,
            month = 4,
            day = 8,
            isLeapMonth = true,
            lunarLeapPolicy = LunarLeapPolicy.SKIP,
        )
        val regularMonth = skip.copy(lunarLeapPolicy = LunarLeapPolicy.USE_REGULAR_MONTH)

        assertNull(BirthdayCalculator.occurrenceForYear(skip, 2024))
        assertEquals(
            LocalDate(2024, 5, 15),
            BirthdayCalculator.occurrenceForYear(regularMonth, 2024),
        )
    }

    @Test
    fun lunarDayThirtyClampsToMonthEnd() {
        val birthday = Birthday(CalendarKind.LUNAR, month = 1, day = 30)

        assertEquals(LocalDate(2024, 3, 9), BirthdayCalculator.occurrenceForYear(birthday, 2024))
    }

    @Test
    fun februaryTwentyNinthUsesConfiguredFallback() {
        val februaryPolicy = Birthday(
            CalendarKind.GREGORIAN,
            month = 2,
            day = 29,
        )
        val marchPolicy = februaryPolicy.copy(february29Policy = February29Policy.MARCH_1)

        assertEquals(
            LocalDate(2025, 2, 28),
            BirthdayCalculator.occurrenceForYear(februaryPolicy, 2025),
        )
        assertEquals(
            LocalDate(2025, 3, 1),
            BirthdayCalculator.occurrenceForYear(marchPolicy, 2025),
        )
    }

    @Test
    fun nextOccurrenceAdvancesToFollowingYear() {
        val birthday = Birthday(CalendarKind.GREGORIAN, month = 1, day = 2)

        assertEquals(
            LocalDate(2027, 1, 2),
            BirthdayCalculator.nextOccurrence(birthday, LocalDate(2026, 12, 31)),
        )
    }

    @Test
    fun januaryShowsThePreviousLunarYearsBirthday() {
        val birthday = Birthday(CalendarKind.LUNAR, month = 12, day = 1)
        val person = Person("p-1", "若依", birthday)
        val date = LocalDate(2024, 1, 11)

        assertEquals(date, BirthdayCalculator.nextOccurrence(birthday, LocalDate(2024, 1, 1)))
        assertEquals(mapOf(date to listOf(person)), BirthdayCalculator.occurrencesInMonth(2024, 1, listOf(person)))
    }

    @Test
    fun refreshingOnNewYearsDayKeepsPendingLunarReminders() {
        val person = Person("p-1", "若依", Birthday(CalendarKind.LUNAR, month = 12, day = 1))
        val preferences = ReminderPreferences(daysBefore = setOf(0, 1))
        val before = ReminderPlanner.plan(listOf(person), preferences, LocalDate(2023, 12, 31), horizonDays = 20)
        val after = ReminderPlanner.plan(listOf(person), preferences, LocalDate(2024, 1, 1), horizonDays = 20)

        assertEquals(listOf(LocalDate(2024, 1, 10), LocalDate(2024, 1, 11)), before.map { it.date })
        assertEquals(before, after)
    }

    @Test
    fun conversionRejectsYearsOutsidePublishedRange() {
        val birthday = Birthday(CalendarKind.LUNAR, month = 1, day = 1)

        assertNull(BirthdayCalculator.occurrenceForYear(birthday, 2101))
    }

    @Test
    fun reminderPlannerSchedulesConfiguredLeadTimeAndLocalTime() {
        val person = Person(
            id = "p-1",
            displayName = "若依",
            birthday = Birthday(CalendarKind.GREGORIAN, month = 1, day = 2),
        )
        val reminders = ReminderPlanner.plan(
            people = listOf(person),
            preferences = ReminderPreferences(
                daysBefore = setOf(1),
                localTime = "08:30",
            ),
            today = LocalDate(2027, 1, 1),
            horizonDays = 2,
        )

        assertEquals(1, reminders.size)
        assertEquals(LocalDate(2027, 1, 1), reminders.single().date)
        assertEquals(8, reminders.single().hour)
        assertEquals(30, reminders.single().minute)
        assertEquals("若依 · 1 月 2 日 · 还有 1 天", reminders.single().body)
    }

    @Test
    fun disabledRemindersProduceNoSchedule() {
        val person = Person(
            id = "p-1",
            displayName = "Kairos",
            birthday = Birthday(CalendarKind.GREGORIAN, month = 1, day = 2),
        )

        assertEquals(
            emptyList(),
            ReminderPlanner.plan(
                listOf(person),
                ReminderPreferences(enabled = false),
                LocalDate(2027, 1, 1),
            ),
        )
    }

    @Test
    fun reminderWithPastTimeTodayIsScheduledForCatchUp() {
        assertEquals(
            11_000L,
            ReminderTriggerPolicy.resolve(
                triggerAtMillis = 9_000L,
                nowMillis = 10_000L,
                isToday = true,
            ),
        )
    }

    @Test
    fun expiredReminderIsNotScheduledAsFailure() {
        assertNull(
            ReminderTriggerPolicy.resolve(
                triggerAtMillis = 9_000L,
                nowMillis = 10_000L,
                isToday = false,
            ),
        )
    }

    @Test
    fun deliveredReminderIsNotScheduledAgainDuringCatchUp() {
        assertNull(
            ReminderTriggerPolicy.resolve(
                triggerAtMillis = 9_000L,
                nowMillis = 10_000L,
                isToday = true,
                alreadyDelivered = true,
            ),
        )
    }

    @Test
    fun futureReminderKeepsItsConfiguredTriggerTime() {
        assertEquals(
            11_000L,
            ReminderTriggerPolicy.resolve(
                triggerAtMillis = 11_000L,
                nowMillis = 10_000L,
                isToday = true,
            ),
        )
    }
}
