package com.infinity.kairos

import com.infinity.kairos.domain.model.LivePreviewSettings
import com.infinity.kairos.domain.platform.NotificationDebug
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSettingEnabled
import platform.UserNotifications.UNNotificationSettings
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

internal class IosNotificationDebug : NotificationDebug {
    private val center = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun status(): String {
        val settings = readSettings()
        val permission = when (settings?.authorizationStatus) {
            UNAuthorizationStatusAuthorized -> "已授权"
            UNAuthorizationStatusEphemeral -> "临时授权"
            UNAuthorizationStatusProvisional -> "静默授权"
            UNAuthorizationStatusDenied -> "已关闭"
            UNAuthorizationStatusNotDetermined -> "尚未授权"
            else -> "未知"
        }
        return "iOS 通知权限$permission，当前版本未接入实时活动。"
    }

    override suspend fun postTest(): String {
        val settings = readSettings() ?: return "无法读取 iOS 通知权限。"
        when (settings.authorizationStatus) {
            UNAuthorizationStatusDenied -> return "通知已关闭，请在系统设置中允许 Kairos 发送通知。"
            UNAuthorizationStatusNotDetermined -> return "请先在系统授权提示中允许通知。"
            UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral -> Unit
            else -> return "无法确认 iOS 通知权限。"
        }
        val content = UNMutableNotificationContent().apply {
            setTitle("Kairos 通知测试")
            setBody("这是一条调试通知，不影响生日提醒。")
            setSound(UNNotificationSound.defaultSound())
        }
        val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(5.0, repeats = false)
        val request = UNNotificationRequest.requestWithIdentifier(TEST_ID, content, trigger)
        return suspendCancellableCoroutine { continuation ->
            center.addNotificationRequest(request) { error ->
                if (!continuation.isActive) return@addNotificationRequest
                val result = when {
                    error != null -> "测试通知提交失败，系统错误码 ${error.code}。"
                    settings.alertSetting != UNNotificationSettingEnabled ->
                        "已安排 5 秒后发送，系统未开启横幅，请切到后台并查看通知中心。"
                    else -> "已安排 5 秒后发送，请切到后台查看测试通知。"
                }
                continuation.resume(result)
            }
        }
    }

    override suspend fun startLiveTest(settings: LivePreviewSettings): String =
        "当前 iOS 宿主未接入实时活动，无法测试灵动岛。可改用普通通知测试。"

    override suspend fun cancelTests(): String {
        val identifiers = listOf(TEST_ID)
        center.removePendingNotificationRequestsWithIdentifiers(identifiers)
        center.removeDeliveredNotificationsWithIdentifiers(identifiers)
        return "已请求移除待发送和已送达的测试通知。"
    }

    private suspend fun readSettings(): UNNotificationSettings? =
        suspendCancellableCoroutine { continuation ->
            center.getNotificationSettingsWithCompletionHandler { settings ->
                if (continuation.isActive) continuation.resume(settings)
            }
        }

    private companion object {
        const val TEST_ID = "kairos.debug.notification"
    }
}
