package com.infinity.kairos

import com.infinity.kairos.domain.model.PlannedReminder
import com.infinity.kairos.domain.model.ReminderSyncResult
import com.infinity.kairos.domain.platform.ReminderScheduler
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

class IosReminderScheduler : ReminderScheduler {
    private val center = UNUserNotificationCenter.currentNotificationCenter()

    override fun sync(reminders: List<PlannedReminder>): ReminderSyncResult {
        center.removeAllPendingNotificationRequests()
        center.requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
        ) { _, _ -> }

        reminders.take(MAX_PENDING_REQUESTS).forEach { reminder ->
            val content = UNMutableNotificationContent().apply {
                setTitle(reminder.title)
                setBody(reminder.body)
                setSound(UNNotificationSound.defaultSound())
            }
            val components = NSDateComponents().apply {
                year = reminder.date.year.toLong()
                month = reminder.date.monthNumber.toLong()
                day = reminder.date.day.toLong()
                hour = reminder.hour.toLong()
                minute = reminder.minute.toLong()
            }
            val trigger = UNCalendarNotificationTrigger
                .triggerWithDateMatchingComponents(components, repeats = false)
            val request = UNNotificationRequest
                .requestWithIdentifier(reminder.id, content, trigger)
            center.addNotificationRequest(request, withCompletionHandler = {})
        }
        return ReminderSyncResult(
            scheduledCount = reminders.size.coerceAtMost(MAX_PENDING_REQUESTS),
            notScheduledCount = (reminders.size - MAX_PENDING_REQUESTS).coerceAtLeast(0),
        )
    }

    private companion object {
        const val MAX_PENDING_REQUESTS = 60
    }
}
