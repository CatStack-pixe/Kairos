package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class CalendarKind {
    GREGORIAN,
    LUNAR,
}

@Serializable
enum class LunarLeapPolicy {
    SKIP,
    USE_REGULAR_MONTH,
}

@Serializable
enum class February29Policy {
    FEBRUARY_28,
    MARCH_1,
}

@Serializable
data class Birthday(
    val calendar: CalendarKind,
    val month: Int,
    val day: Int,
    val isLeapMonth: Boolean = false,
    val lunarLeapPolicy: LunarLeapPolicy = LunarLeapPolicy.SKIP,
    val february29Policy: February29Policy = February29Policy.FEBRUARY_28,
) {
    init {
        require(month in 1..12)
        val maxDay = when (calendar) {
            CalendarKind.LUNAR -> 30
            CalendarKind.GREGORIAN -> when (month) {
                2 -> 29
                4, 6, 9, 11 -> 30
                else -> 31
            }
        }
        require(day in 1..maxDay)
        require(calendar == CalendarKind.LUNAR || !isLeapMonth)
    }
}
