package com.infinity.kairos.calendar

object ReminderTriggerPolicy {
    const val CATCH_UP_DELAY_MILLIS = 1_000L

    fun resolve(
        triggerAtMillis: Long,
        nowMillis: Long,
        isToday: Boolean,
        alreadyDelivered: Boolean = false,
    ): Long? = when {
        alreadyDelivered -> null
        triggerAtMillis > nowMillis -> triggerAtMillis
        isToday -> nowMillis + CATCH_UP_DELAY_MILLIS
        else -> null
    }
}
