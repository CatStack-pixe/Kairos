package com.infinity.kairos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.infinity.kairos.data.SqlDelightKairosRepository
import com.infinity.kairos.data.SqlDelightBackupGateway
import com.infinity.kairos.data.db.KairosDatabase

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val driver = AndroidSqliteDriver(
            schema = KairosDatabase.Schema,
            context = applicationContext,
            name = "kairos.db",
        )
        val repository = SqlDelightKairosRepository(driver)
        val reminderScheduler = AndroidReminderScheduler(this)
        val avatarStorage = AndroidAvatarStorage(this)
        val backupGateway = AndroidBackupFileGateway(
            SqlDelightBackupGateway(repository, avatarStorage),
        )
        setContent {
            KairosApp(repository, reminderScheduler, backupGateway, avatarStorage)
        }
    }
}
