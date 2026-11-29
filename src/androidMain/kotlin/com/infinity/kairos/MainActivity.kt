package com.infinity.kairos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.infinity.kairos.data.SqlDelightKairosRepository
import com.infinity.kairos.data.SqlDelightBackupGateway
import com.infinity.kairos.data.db.KairosDatabase
import com.infinity.kairos.logging.KairosLogger

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidLogSink.install()
        KairosLogger.info("MainActivity", "onCreate start")
        try {
            KairosLogger.trace("MainActivity", "opening local database")
            val driver = AndroidSqliteDriver(
                schema = KairosDatabase.Schema,
                context = applicationContext,
                name = "kairos.db",
            )
            KairosLogger.info("MainActivity", "local database opened")
            val repository = SqlDelightKairosRepository(driver)
            KairosLogger.trace("MainActivity", "repository created")
            val reminderScheduler = AndroidReminderScheduler(this)
            val avatarStorage = AndroidAvatarStorage(this)
            val backupGateway = AndroidBackupFileGateway(
                SqlDelightBackupGateway(repository, avatarStorage),
            )
            KairosLogger.trace("MainActivity", "platform services created")
            setContent {
                KairosApp(repository, reminderScheduler, backupGateway, avatarStorage)
            }
            KairosLogger.info("MainActivity", "onCreate completed")
        } catch (error: Throwable) {
            KairosLogger.error("MainActivity", "onCreate failed", error)
            throw error
        }
    }

    override fun onStart() {
        super.onStart()
        KairosLogger.trace("MainActivity", "onStart")
    }

    override fun onResume() {
        super.onResume()
        KairosLogger.trace("MainActivity", "onResume")
    }

    override fun onPause() {
        KairosLogger.trace("MainActivity", "onPause")
        super.onPause()
    }

    override fun onStop() {
        KairosLogger.trace("MainActivity", "onStop")
        super.onStop()
    }

    override fun onDestroy() {
        KairosLogger.trace("MainActivity", "onDestroy")
        super.onDestroy()
    }
}
