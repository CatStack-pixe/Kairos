package com.infinity.kairos.calendar

import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.model.PlannedReminder
import com.infinity.kairos.domain.model.ReminderPreferences
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

object ReminderPlanner {
    fun plan(
        people: List<Person>,
        preferences: ReminderPreferences,
        today: LocalDate,
        horizonDays: Int = 365,
    ): List<PlannedReminder> {
        if (!preferences.enabled || preferences.daysBefore.isEmpty() || horizonDays < 0) {
            return emptyList()
        }
        val endDate = today.plus(DatePeriod(days = horizonDays))
        val hour = preferences.localTime.substringBefore(':').toInt()
        val minute = preferences.localTime.substringAfter(':').toInt()

        return buildList {
            people.forEach { person ->
                for (year in BirthdayCalculator.candidateYears(person.birthday, today.year, today.year + 2)) {
                    val birthdayDate = BirthdayCalculator.occurrenceForYear(person.birthday, year)
                        ?: continue
                    preferences.daysBefore.sorted().forEach { daysBefore ->
                        val reminderDate = birthdayDate.minus(DatePeriod(days = daysBefore))
                        if (reminderDate >= today && reminderDate <= endDate) {
                            val dateLabel = "${birthdayDate.month.ordinal + 1} 月 ${birthdayDate.day} 日"
                            val name = person.displayName.takeIf { preferences.showPersonName }
                            val contact = if (preferences.showContactDetails) {
                                listOfNotNull(person.phone, person.email, person.socialHandle)
                                    .joinToString(" · ")
                                    .takeIf(String::isNotBlank)
                            } else {
                                null
                            }
                            val detail = listOfNotNull(name, contact).joinToString(" · ")
                            add(
                                PlannedReminder(
                                    id = "${person.id}:${birthdayDate}:$daysBefore",
                                    personId = person.id,
                                    title = if (daysBefore == 0) "今天有人过生日" else "生日提醒",
                                    body = listOfNotNull(
                                        detail.takeIf(String::isNotBlank),
                                        dateLabel,
                                        if (daysBefore == 0) null else "还有 $daysBefore 天",
                                    ).joinToString(" · "),
                                    date = reminderDate,
                                    hour = hour,
                                    minute = minute,
                                ),
                            )
                        }
                    }
                }
            }
        }.distinctBy(PlannedReminder::id)
            .sortedWith(compareBy<PlannedReminder> { it.date }.thenBy { it.hour }.thenBy { it.minute })
    }
}
