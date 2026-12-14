package com.infinity.kairos.feature.calendar

import com.infinity.kairos.calendar.BirthdayCalculator
import com.infinity.kairos.domain.model.Person
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.onDay

internal class CalendarMonth(val month: YearMonth, people: List<Person>) {
    val birthdays = BirthdayCalculator.occurrencesInMonth(month.year, month.month.ordinal + 1, people)
    val weeks: List<List<LocalDate?>>

    init {
        val offset = month.firstDay.dayOfWeek.ordinal
        val days = month.numberOfDays
        val weekCount = (offset + days + 6) / 7
        weeks = List(weekCount) { week ->
            List(7) { column ->
                val day = week * 7 + column - offset + 1
                if (day in 1..days) month.onDay(day) else null
            }
        }
    }
}
