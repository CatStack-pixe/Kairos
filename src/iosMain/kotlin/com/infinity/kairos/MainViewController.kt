package com.infinity.kairos

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.infinity.kairos.data.SqlDelightKairosRepository
import com.infinity.kairos.data.db.KairosDatabase
import com.infinity.kairos.data.SqlDelightBackupGateway

fun MainViewController() = run {
    val driver = NativeSqliteDriver(KairosDatabase.Schema, "kairos.db")
    val repository = SqlDelightKairosRepository(driver)
    val reminderScheduler = IosReminderScheduler()
    val avatarStorage = IosAvatarStorage()
    val backupGateway = IosBackupFileGateway(
        SqlDelightBackupGateway(repository, avatarStorage),
    )
    ComposeUIViewController {
        KairosApp(repository, reminderScheduler, backupGateway, avatarStorage)
    }
}
