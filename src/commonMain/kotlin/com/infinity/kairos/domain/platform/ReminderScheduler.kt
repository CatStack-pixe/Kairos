package com.infinity.kairos.domain.platform

import com.infinity.kairos.domain.model.PlannedReminder
import com.infinity.kairos.domain.model.ReminderSyncResult

interface ReminderScheduler {
    fun sync(reminders: List<PlannedReminder>): ReminderSyncResult
}
