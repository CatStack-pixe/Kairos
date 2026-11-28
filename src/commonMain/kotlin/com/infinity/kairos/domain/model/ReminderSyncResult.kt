package com.infinity.kairos.domain.model

data class ReminderSyncResult(
    val scheduledCount: Int = 0,
    val notScheduledCount: Int = 0,
)
