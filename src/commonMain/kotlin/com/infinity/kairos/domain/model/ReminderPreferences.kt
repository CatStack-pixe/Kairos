package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ReminderPreferences(
    val enabled: Boolean = true,
    val daysBefore: Set<Int> = setOf(0, 1, 7),
    val localTime: String = "09:00",
    val showPersonName: Boolean = true,
    val showContactDetails: Boolean = false,
) {
    init {
        require(daysBefore.all { it in 0..365 })
        require(localTime.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$")))
    }
}
