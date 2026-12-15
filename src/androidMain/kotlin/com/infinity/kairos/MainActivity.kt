package com.infinity.kairos

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.infinity.kairos.data.SqlDelightBackupGateway
import com.infinity.kairos.data.SqlDelightKairosRepository
import com.infinity.kairos.data.db.KairosDatabase
import com.infinity.kairos.logging.KairosLogger
import kotlinx.datetime.TimeZone

class MainActivity : ComponentActivity() {
    private var reminderScheduler: AndroidReminderScheduler? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AndroidLogSink.install()
        KairosLogger.info("MainActivity", "onCreate start")
        val appVersion = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "unknown"
        KairosLogger.info(
            "Runtime",
            "device=${Build.MANUFACTURER} ${Build.MODEL}; " +
                "android=${Build.VERSION.RELEASE} api=${Build.VERSION.SDK_INT}; " +
                "app=$appVersion; timezone=${TimeZone.currentSystemDefault().id}",
        )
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
            val scheduler = AndroidReminderScheduler(this)
            reminderScheduler = scheduler
            val notificationDebug = AndroidNotificationDebug(applicationContext)
            val avatarStorage = AndroidAvatarStorage(this)
            val avatarRemoteSource = AndroidAvatarRemoteSource()
            val backupGateway = AndroidBackupFileGateway(
                SqlDelightBackupGateway(repository, avatarStorage),
            )
            KairosLogger.trace("MainActivity", "platform services created")
            setContent {
                KairosApp(
                    repository,
                    scheduler,
                    backupGateway,
                    avatarStorage,
                    avatarRemoteSource,
                    notificationDebug = notificationDebug,
                )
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
        reminderScheduler?.sync(AndroidReminderScheduler.loadStoredPlan(this))
    }

    @Deprecated("Deprecated in Android")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == AndroidReminderScheduler.NOTIFICATION_PERMISSION_REQUEST_CODE) {
            KairosLogger.info("MainActivity", "notification permission result received")
            reminderScheduler?.sync(AndroidReminderScheduler.loadStoredPlan(this))
        }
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
