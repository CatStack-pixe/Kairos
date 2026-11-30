package com.infinity.kairos

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.infinity.kairos.calendar.ReminderTriggerPolicy
import com.infinity.kairos.domain.model.PlannedReminder
import com.infinity.kairos.domain.model.ReminderSyncResult
import com.infinity.kairos.domain.platform.ReminderScheduler
import com.infinity.kairos.logging.KairosLogger
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.toInstant
import org.json.JSONArray
import org.json.JSONObject
import kotlin.time.Clock

interface AndroidNotificationSurfaceAdapter {
    fun decorate(builder: Notification.Builder)
}

private object AndroidNotificationSurface {
    var adapter: AndroidNotificationSurfaceAdapter = DefaultNotificationSurfaceAdapter
}

class AndroidReminderScheduler(
    private val context: Context,
    private val surfaceAdapter: AndroidNotificationSurfaceAdapter = DefaultNotificationSurfaceAdapter,
) : ReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        AndroidNotificationSurface.adapter = surfaceAdapter
    }

    override fun sync(reminders: List<PlannedReminder>): ReminderSyncResult {
        requestNotificationPermissionIfNeeded()
        preferences.edit().putString(PLANNED_REMINDERS_KEY, encode(reminders)).apply()
        val oldIds = preferences.getStringSet(SCHEDULED_IDS_KEY, emptySet()).orEmpty()
        oldIds.forEach { id ->
            val pendingIntent = pendingIntent(id, createIntent(id, "", ""))
            if (pendingIntent != null) alarmManager.cancel(pendingIntent)
        }

        val currentIds = reminders.mapTo(mutableSetOf(), PlannedReminder::id)
        val deliveredIds = preferences.getStringSet(DELIVERED_IDS_KEY, emptySet())
            .orEmpty()
            .toSet()
            .intersect(currentIds)
        preferences.edit().putStringSet(DELIVERED_IDS_KEY, deliveredIds).apply()

        val scheduledIds = mutableSetOf<String>()
        var notScheduledCount = 0
        val now = Clock.System.now()
        val nowMillis = now.toEpochMilliseconds()
        val today = now.toLocalDateTime(TimeZone.currentSystemDefault()).date
        if (!hasNotificationPermission()) {
            preferences.edit().putStringSet(SCHEDULED_IDS_KEY, emptySet()).apply()
            notScheduledCount = reminders.count { it.date >= today }
            KairosLogger.warn(
                "AndroidReminderScheduler",
                "notification permission missing; reminders not scheduled=$notScheduledCount",
            )
            return ReminderSyncResult(notScheduledCount = notScheduledCount)
        }

        reminders.forEach { reminder ->
            if (reminder.date < today) {
                KairosLogger.trace("AndroidReminderScheduler", "expired reminder skipped")
                return@forEach
            }

            val triggerAt = LocalDateTime(
                reminder.date.year,
                reminder.date.month,
                reminder.date.day,
                reminder.hour,
                reminder.minute,
            ).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
            if (reminder.id in deliveredIds) {
                KairosLogger.trace("AndroidReminderScheduler", "already delivered reminder skipped")
                return@forEach
            }
            val scheduledAt = ReminderTriggerPolicy.resolve(
                triggerAtMillis = triggerAt,
                nowMillis = nowMillis,
                isToday = reminder.date == today,
            ) ?: run {
                KairosLogger.info(
                    "AndroidReminderScheduler",
                    "past reminder skipped",
                )
                return@forEach
            }
            if (triggerAt <= nowMillis) {
                KairosLogger.info(
                    "AndroidReminderScheduler",
                    "today's reminder time has passed; scheduling catch-up",
                )
            }

            val intent = createIntent(reminder.id, reminder.title, reminder.body)
            val pendingIntent = pendingIntent(reminder.id, intent)
            if (pendingIntent == null) {
                notScheduledCount += 1
                KairosLogger.error(
                    "AndroidReminderScheduler",
                    "could not create a pending intent",
                )
                return@forEach
            }
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    scheduledAt,
                    pendingIntent,
                )
                scheduledIds += reminder.id
            } catch (error: SecurityException) {
                notScheduledCount += 1
                KairosLogger.error("AndroidReminderScheduler", "alarm scheduling was denied", error)
            } catch (error: RuntimeException) {
                notScheduledCount += 1
                KairosLogger.error("AndroidReminderScheduler", "alarm scheduling failed", error)
            }
        }
        preferences.edit().putStringSet(SCHEDULED_IDS_KEY, scheduledIds).apply()
        return ReminderSyncResult(
            scheduledCount = scheduledIds.size,
            notScheduledCount = notScheduledCount,
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val asked = preferences.getBoolean(PERMISSION_REQUESTED_KEY, false)
        if (!asked && context is Activity) {
            preferences.edit().putBoolean(PERMISSION_REQUESTED_KEY, true).apply()
            context.requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST_CODE,
            )
        }
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun createIntent(id: String, title: String, body: String): Intent =
        Intent(context, BirthdayAlarmReceiver::class.java)
            .setAction(id)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_BODY, body)

    private fun pendingIntent(id: String, intent: Intent): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        private const val PREFS_NAME = "kairos_reminders"
        private const val SCHEDULED_IDS_KEY = "scheduled_ids"
        private const val DELIVERED_IDS_KEY = "delivered_ids"
        private const val PLANNED_REMINDERS_KEY = "planned_reminders"
        private const val PERMISSION_REQUESTED_KEY = "permission_requested"
        internal const val NOTIFICATION_PERMISSION_REQUEST_CODE = 4120
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_BODY = "body"

        internal fun markReminderDelivered(context: Context, reminderId: String) {
            val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val scheduledIds = preferences.getStringSet(SCHEDULED_IDS_KEY, emptySet())
                .orEmpty()
                .toMutableSet()
                .apply { remove(reminderId) }
            val deliveredIds = preferences.getStringSet(DELIVERED_IDS_KEY, emptySet())
                .orEmpty()
                .toMutableSet()
                .apply { add(reminderId) }
            val persisted = preferences.edit()
                .putStringSet(SCHEDULED_IDS_KEY, scheduledIds)
                .putStringSet(DELIVERED_IDS_KEY, deliveredIds)
                .commit()
            if (!persisted) {
                KairosLogger.error(
                    "BirthdayAlarmReceiver",
                    "could not persist reminder delivery state",
                )
            }
        }

        internal fun loadStoredPlan(context: Context): List<PlannedReminder> {
            val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(PLANNED_REMINDERS_KEY, null)
                ?: return emptyList()
            return runCatching {
                val array = JSONArray(stored)
                List(array.length()) { index ->
                    val item = array.getJSONObject(index)
                    PlannedReminder(
                        id = item.getString("id"),
                        personId = item.getString("personId"),
                        title = item.getString("title"),
                        body = item.getString("body"),
                        date = LocalDate.parse(item.getString("date")),
                        hour = item.getInt("hour"),
                        minute = item.getInt("minute"),
                    )
                }
            }.getOrDefault(emptyList())
        }

        private fun encode(reminders: List<PlannedReminder>): String =
            JSONArray().apply {
                reminders.forEach { reminder ->
                    put(
                        JSONObject()
                            .put("id", reminder.id)
                            .put("personId", reminder.personId)
                            .put("title", reminder.title)
                            .put("body", reminder.body)
                            .put("date", reminder.date.toString())
                            .put("hour", reminder.hour)
                            .put("minute", reminder.minute),
                    )
                }
            }.toString()
    }
}

class ReminderBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AndroidReminderScheduler(context)
                .sync(AndroidReminderScheduler.loadStoredPlan(context))
        }
    }
}

private object DefaultNotificationSurfaceAdapter : AndroidNotificationSurfaceAdapter {
    override fun decorate(builder: Notification.Builder) {
        builder.setCategory(Notification.CATEGORY_EVENT)
    }
}

class BirthdayAlarmReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        KairosLogger.trace("BirthdayAlarmReceiver", "alarm received")
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            KairosLogger.warn(
                "BirthdayAlarmReceiver",
                "notification permission missing; notification suppressed",
            )
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "生日提醒", NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (Build.VERSION.SDK_INT >= 24 && !manager.areNotificationsEnabled()) {
            KairosLogger.warn(
                "BirthdayAlarmReceiver",
                "app notifications are disabled; notification suppressed",
            )
            return
        }
        if (
            Build.VERSION.SDK_INT >= 26 &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE
        ) {
            KairosLogger.warn(
                "BirthdayAlarmReceiver",
                "notification channel is disabled; notification suppressed",
            )
            return
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(intent.getStringExtra(EXTRA_TITLE).orEmpty())
            .setContentText(intent.getStringExtra(EXTRA_BODY).orEmpty())
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
        AndroidNotificationSurface.adapter.decorate(builder)
        val notification = builder.build()
        try {
            manager.notify(intent.action.hashCode(), notification)
        } catch (error: SecurityException) {
            KairosLogger.error(
                "BirthdayAlarmReceiver",
                "notification permission changed before posting",
                error,
            )
            return
        }
        intent.action?.let { reminderId ->
            AndroidReminderScheduler.markReminderDelivered(context, reminderId)
        }
        KairosLogger.info("BirthdayAlarmReceiver", "notification posted")
    }

    private companion object {
        const val CHANNEL_ID = "birthday_reminders"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
    }
}
