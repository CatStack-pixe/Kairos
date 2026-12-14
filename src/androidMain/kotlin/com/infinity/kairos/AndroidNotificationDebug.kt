package com.infinity.kairos

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.infinity.kairos.domain.platform.NotificationDebug

internal class AndroidNotificationDebug(private val context: Context) : NotificationDebug {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override suspend fun status(): String {
        blockedReason()?.let { return it }
        val channel = manager.getNotificationChannel(CHANNEL_ID)
        val channelState = if (channel == null) "首次测试时创建" else "已开启"
        val live = liveUnavailableReason(channel) ?: "允许请求"
        val countdown = manager.activeNotifications.firstOrNull { it.tag == TAG && it.id == LIVE_ID }
        val state = when {
            countdown == null -> "无倒计时"
            Build.VERSION.SDK_INT >= 36 &&
                countdown.notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0 -> "系统已提升倒计时通知"
            else -> "倒计时通知已发布，未检测到系统提升"
        }
        return "通知已开启，测试渠道$channelState。实时通知：$live。$state。"
    }

    override suspend fun postTest(): String = post(live = false)

    override suspend fun startLiveTest(): String = post(live = true)

    override suspend fun cancelTests(): String {
        manager.cancel(TAG, TEST_ID)
        manager.cancel(TAG, LIVE_ID)
        return "已撤销测试通知和倒计时。"
    }

    private fun post(live: Boolean): String {
        blockedReason()?.let { return it }
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "调试通知", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            context,
            TEST_ID,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle(if (live) "Kairos 倒计时测试" else "Kairos 通知测试")
            .setContentText(if (live) "倒计时结束后自动撤销" else "这是一条本地测试通知")
            .setContentIntent(openApp)
            .setAutoCancel(!live)
            .setTimeoutAfter(TEST_DURATION_MILLIS)
        var fallback: String? = null
        if (live) {
            fallback = liveUnavailableReason(manager.getNotificationChannel(CHANNEL_ID))
            builder.setOngoing(true)
                .setWhen(System.currentTimeMillis() + TEST_DURATION_MILLIS)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setRequestPromotedOngoing(fallback == null)
        }
        var notification = builder.build()
        if (live && fallback == null && Build.VERSION.SDK_INT >= 36 && !notification.hasPromotableCharacteristics()) {
            fallback = "系统判定该通知不满足实时展示条件"
            notification = builder.setRequestPromotedOngoing(false).build()
        }
        try {
            manager.notify(TAG, if (live) LIVE_ID else TEST_ID, notification)
        } catch (_: SecurityException) {
            return "系统拒绝发送，请检查 Kairos 的通知权限。"
        }
        return when {
            !live -> "已提交本地测试通知，30 秒后自动撤销。"
            fallback != null -> "$fallback，已改发普通 30 秒倒计时。"
            else -> "已请求 30 秒实时倒计时。是否展示灵动岛由系统和机型决定。"
        }
    }

    private fun blockedReason(): String? = when {
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED -> "请在系统设置中授予 Kairos 通知权限。"
        !manager.areNotificationsEnabled() -> "请在系统设置中开启 Kairos 通知。"
        manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE ->
            "请在系统设置中开启 Kairos 的“调试通知”渠道。"
        else -> null
    }

    private fun liveUnavailableReason(channel: NotificationChannel?): String? = when {
        Build.VERSION.SDK_INT < 36 -> "系统实时通知需要 Android 16 或更高版本"
        !manager.canPostPromotedNotifications() -> "系统未允许 Kairos 使用实时通知"
        channel?.importance == NotificationManager.IMPORTANCE_MIN -> "调试通知渠道重要性过低"
        else -> null
    }

    private companion object {
        const val CHANNEL_ID = "kairos_debug"
        const val TAG = "kairos.debug"
        const val TEST_ID = 1
        const val LIVE_ID = 2
        const val TEST_DURATION_MILLIS = 30_000L
    }
}
