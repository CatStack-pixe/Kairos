package com.infinity.kairos

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.infinity.kairos.data.SqlDelightKairosRepository
import com.infinity.kairos.data.SqlDelightBackupGateway
import com.infinity.kairos.data.db.KairosDatabase
import com.infinity.kairos.logging.KairosLogger
import kotlinx.datetime.TimeZone
import platform.Foundation.NSBundle
import platform.UIKit.UIDevice

fun MainViewController() = run {
    val device = UIDevice.currentDevice
    val appVersion = NSBundle.mainBundle
        .objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "unknown"
    val revision = NSBundle.mainBundle.objectForInfoDictionaryKey("KairosGitHash") as? String
    val displayVersion = revision?.let { "$appVersion+$it" } ?: appVersion
    KairosLogger.info(
        "Runtime",
        "deviceModel=${device.model}; os=${device.systemName} ${device.systemVersion}; " +
            "app=$displayVersion; timezone=${TimeZone.currentSystemDefault().id}",
    )
    val driver = NativeSqliteDriver(KairosDatabase.Schema, "kairos.db")
    val repository = SqlDelightKairosRepository(driver)
    val reminderScheduler = IosReminderScheduler()
    val notificationDebug = IosNotificationDebug()
    val avatarStorage = IosAvatarStorage()
    val avatarRemoteSource = IosAvatarRemoteSource()
    val backupGateway = IosBackupFileGateway(
        SqlDelightBackupGateway(repository, avatarStorage),
    )
    ComposeUIViewController {
        KairosApp(
            repository,
            reminderScheduler,
            backupGateway,
            avatarStorage,
            avatarRemoteSource,
            notificationDebug = notificationDebug,
        )
    }
}
