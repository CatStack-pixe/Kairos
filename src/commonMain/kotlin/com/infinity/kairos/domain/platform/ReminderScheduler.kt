package com.infinity.kairos.domain.platform

import com.infinity.kairos.domain.model.PlannedReminder

interface ReminderScheduler {
    fun sync(reminders: List<PlannedReminder>)
}
