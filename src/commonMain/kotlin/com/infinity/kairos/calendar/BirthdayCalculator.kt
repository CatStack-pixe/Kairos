package com.infinity.kairos.calendar

import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.February29Policy
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.Person
import com.tyme.lunar.LunarDay
import com.tyme.lunar.LunarMonth
import com.tyme.solar.SolarDay
import kotlinx.datetime.LocalDate

object BirthdayCalculator {
    const val MIN_SUPPORTED_YEAR = 1901
    const val MAX_SUPPORTED_YEAR = 2100

    fun occurrenceForYear(birthday: Birthday, year: Int): LocalDate? {
        if (year !in MIN_SUPPORTED_YEAR..MAX_SUPPORTED_YEAR) return null

        return when (birthday.calendar) {
            CalendarKind.GREGORIAN -> gregorianDate(birthday, year)
            CalendarKind.LUNAR -> lunarDate(birthday, year)
        }
    }

    fun nextOccurrence(birthday: Birthday, from: LocalDate): LocalDate? {
        if (from.year !in MIN_SUPPORTED_YEAR..MAX_SUPPORTED_YEAR) return null

        for (year in from.year..MAX_SUPPORTED_YEAR) {
            val occurrence = occurrenceForYear(birthday, year)
            if (occurrence != null && occurrence >= from) return occurrence
        }
        return null
    }

    fun lunarDayLabel(date: LocalDate): String? {
        if (date.year !in MIN_SUPPORTED_YEAR..MAX_SUPPORTED_YEAR) return null
        return runCatching {
            val lunar = SolarDay.fromYmd(date.year, date.month.ordinal + 1, date.day).getLunarDay()
            if (lunar.day == 1) lunar.lunarMonth.toString() else lunar.getName()
        }.getOrNull()
    }

    fun occurrencesInMonth(
        year: Int,
        month: Int,
        people: List<Person>,
    ): Map<LocalDate, List<Person>> {
        if (year !in MIN_SUPPORTED_YEAR..MAX_SUPPORTED_YEAR || month !in 1..12) return emptyMap()

        return people.mapNotNull { person ->
            occurrenceForYear(person.birthday, year)
                ?.takeIf { it.month.ordinal + 1 == month }
                ?.let { it to person }
        }.groupBy({ it.first }, { it.second })
    }

    private fun gregorianDate(birthday: Birthday, year: Int): LocalDate? {
        if (birthday.month == 2 && birthday.day == 29) {
            return if (isLeapYear(year)) {
                LocalDate(year, 2, 29)
            } else {
                when (birthday.february29Policy) {
                    February29Policy.FEBRUARY_28 -> LocalDate(year, 2, 28)
                    February29Policy.MARCH_1 -> LocalDate(year, 3, 1)
                }
            }
        }

        return runCatching { LocalDate(year, birthday.month, birthday.day) }.getOrNull()
    }

    private fun lunarDate(birthday: Birthday, year: Int): LocalDate? {
        val month = if (birthday.isLeapMonth) -birthday.month else birthday.month
        return try {
            toSolarDate(year, month, birthday.day)
        } catch (_: IllegalArgumentException) {
            if (!birthday.isLeapMonth || birthday.lunarLeapPolicy == LunarLeapPolicy.SKIP) {
                return null
            }
            runCatching { toSolarDate(year, birthday.month, birthday.day) }.getOrNull()
        }
    }

    private fun toSolarDate(year: Int, month: Int, day: Int): LocalDate {
        val lunarMonth = LunarMonth.fromYm(year, month)
        val normalizedDay = day.coerceAtMost(lunarMonth.dayCount)
        val solarDay: SolarDay = LunarDay.fromYmd(year, month, normalizedDay).getSolarDay()
        return LocalDate(solarDay.year, solarDay.month, solarDay.day)
    }

    private fun isLeapYear(year: Int): Boolean =
        year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
}
