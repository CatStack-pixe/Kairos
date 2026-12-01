package com.infinity.kairos

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.infinity.kairos.calendar.ReminderPlanner
import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.model.ReminderSyncResult
import com.infinity.kairos.domain.platform.BackupFileGateway
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import com.infinity.kairos.domain.platform.ReminderScheduler
import com.infinity.kairos.domain.repository.KairosRepository
import com.infinity.kairos.feature.calendar.CalendarScreen
import com.infinity.kairos.feature.circles.CirclesScreen
import com.infinity.kairos.feature.logs.LogsScreen
import com.infinity.kairos.feature.people.PersonEditorDialog
import com.infinity.kairos.feature.people.QqAvatarRefreshCoordinator
import com.infinity.kairos.feature.people.QqAvatarRefreshPolicy
import com.infinity.kairos.feature.settings.SettingsScreen
import com.infinity.kairos.feature.theme.KairosTheme
import com.infinity.kairos.feature.upcoming.UpcomingScreen
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.random.Random

private enum class Destination(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    CALENDAR("日历", Icons.Default.CalendarMonth),
    UPCOMING("即将到来", Icons.Default.Event),
    CIRCLES("圈子", Icons.Default.Groups),
    SETTINGS("设置", Icons.Default.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KairosApp(
    repository: KairosRepository,
    reminderScheduler: ReminderScheduler,
    backupFileGateway: BackupFileGateway,
    avatarStorage: AvatarStorage,
    avatarRemoteSource: AvatarRemoteSource,
) {
    val people by repository.observePeople().collectAsState(initial = emptyList())
    val circles by repository.observeCircles().collectAsState(initial = emptyList())
    val preferences by repository.observePreferences()
        .collectAsState(initial = AppPreferences())
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val scope = rememberCoroutineScope()
    val qqAvatarRefreshCoordinator = remember(repository, avatarStorage, avatarRemoteSource) {
        QqAvatarRefreshCoordinator(repository, avatarStorage, avatarRemoteSource)
    }
    val linkedQqAvatars = remember(people) {
        people.mapNotNull { person ->
            person.qqAvatarNumber?.let { qqNumber -> person.id to qqNumber }
        }
    }
    var destination by remember { mutableStateOf(Destination.CALENDAR) }
    var selectedCircleId by remember { mutableStateOf<String?>(null) }
    var editorPerson by remember { mutableStateOf<Person?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var reminderSyncResult by remember { mutableStateOf(ReminderSyncResult()) }
    val plannedReminders = remember(people, preferences.reminders, today) {
        ReminderPlanner.plan(people, preferences.reminders, today)
    }
    LaunchedEffect(plannedReminders) {
        KairosLogger.trace("ReminderSync", "sync started for ${plannedReminders.size} reminders")
        try {
            reminderSyncResult = reminderScheduler.sync(plannedReminders)
            KairosLogger.info(
                "ReminderSync",
                "sync completed; scheduled=${reminderSyncResult.scheduledCount}, " +
                    "failed=${reminderSyncResult.notScheduledCount}",
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            reminderSyncResult = ReminderSyncResult(notScheduledCount = plannedReminders.size)
            KairosLogger.error("ReminderSync", "sync failed", error)
        }
    }
    LaunchedEffect(Unit) {
        KairosLogger.info("KairosApp", "application UI started")
    }
    LaunchedEffect(qqAvatarRefreshCoordinator, linkedQqAvatars, isEditorOpen) {
        if (linkedQqAvatars.isEmpty() || isEditorOpen) return@LaunchedEffect
        while (true) {
            try {
                qqAvatarRefreshCoordinator.refreshDue()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                KairosLogger.error("QqAvatarRefresh", "refresh cycle failed", error)
            }
            delay(QqAvatarRefreshPolicy.REFRESH_INTERVAL_MILLIS)
        }
    }
    LaunchedEffect(people.size, circles.size) {
        KairosLogger.trace(
            "KairosApp",
            "repository data observed; people=${people.size}, circles=${circles.size}",
        )
    }
    LaunchedEffect(showLogs, destination) {
        KairosLogger.trace(
            "Navigation",
            "screen=${if (showLogs) "LOGS" else destination.name}",
        )
    }

    KairosTheme(settings = preferences.appearance) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (showLogs) "运行日志" else "Kairos") },
                    navigationIcon = {
                        if (showLogs) {
                            IconButton(
                                onClick = {
                                    KairosLogger.trace("Navigation", "logs closed")
                                    showLogs = false
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回设置")
                            }
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = !showLogs && destination == item,
                            onClick = {
                                showLogs = false
                                destination = item
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (destination == Destination.CALENDAR || destination == Destination.UPCOMING) {
                    FloatingActionButton(
                        onClick = {
                            KairosLogger.trace("PersonEditor", "add action selected")
                            showLogs = false
                            editorPerson = null
                            isEditorOpen = true
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "添加生日")
                    }
                }
            },
        ) { padding ->
            val contentModifier = Modifier.padding(padding)
            if (showLogs) {
                LogsScreen(modifier = contentModifier)
            } else when (destination) {
                Destination.CALENDAR -> CalendarScreen(
                    people = people,
                    avatarStorage = avatarStorage,
                    initialDate = today,
                    circleId = selectedCircleId,
                    onEditPerson = {
                        KairosLogger.trace("PersonEditor", "edit action selected from calendar")
                        editorPerson = it
                        isEditorOpen = true
                    },
                    modifier = contentModifier,
                )
                Destination.UPCOMING -> UpcomingScreen(
                    people = people,
                    avatarStorage = avatarStorage,
                    circles = circles,
                    selectedCircleId = selectedCircleId,
                    onCircleSelected = { selectedCircleId = it },
                    onEditPerson = {
                        KairosLogger.trace("PersonEditor", "edit action selected from upcoming list")
                        editorPerson = it
                        isEditorOpen = true
                    },
                    modifier = contentModifier,
                )
                Destination.CIRCLES -> CirclesScreen(
                    people = people,
                    circles = circles,
                    selectedCircleId = selectedCircleId,
                    onCircleSelected = {
                        KairosLogger.trace("Navigation", "circle filter selected")
                        selectedCircleId = it
                        destination = Destination.UPCOMING
                    },
                    onSaveCircle = { circle -> scope.launch { repository.saveCircle(circle) } },
                    modifier = contentModifier,
                )
                Destination.SETTINGS -> SettingsScreen(
                    preferences = preferences,
                    backupFileGateway = backupFileGateway,
                    reminderSyncResult = reminderSyncResult,
                    onOpenLogs = {
                        KairosLogger.trace("Navigation", "logs opened from settings")
                        showLogs = true
                    },
                    onPreferencesChanged = { updated ->
                        scope.launch { repository.savePreferences(updated) }
                    },
                    modifier = contentModifier,
                )
            }
        }

        if (isEditorOpen) {
            PersonEditorDialog(
                initialPerson = editorPerson,
                circles = circles,
                defaultLunarLeapPolicy = preferences.defaultLunarLeapPolicy,
                avatarStorage = avatarStorage,
                avatarRemoteSource = avatarRemoteSource,
                onDismiss = {
                    KairosLogger.trace("PersonEditor", "editor dismissed")
                    isEditorOpen = false
                },
                onSave = { person ->
                    KairosLogger.trace("PersonEditor", "save requested")
                    val original = editorPerson
                    repository.savePerson(
                        person,
                        preserveAvatar = original != null &&
                            person.avatarPath == original.avatarPath &&
                            person.qqAvatarNumber == original.qqAvatarNumber &&
                            person.avatarLastFetchedAtEpochMillis == original.avatarLastFetchedAtEpochMillis,
                    )
                    KairosLogger.info("PersonEditor", "save completed")
                },
                onDelete = { person ->
                    KairosLogger.trace("PersonEditor", "delete requested")
                    repository.deletePerson(person.id)
                    KairosLogger.info("PersonEditor", "delete completed")
                },
            )
        }
    }
}

internal fun newPersonId(): String = Random.nextLong().toULong().toString(16)
