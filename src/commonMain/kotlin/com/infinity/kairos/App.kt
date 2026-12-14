package com.infinity.kairos

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.infinity.kairos.calendar.BirthdayCalculator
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
import com.infinity.kairos.feature.theme.KairosMotion
import com.infinity.kairos.feature.theme.KairosTheme
import com.infinity.kairos.feature.theme.KairosTitle
import com.infinity.kairos.feature.upcoming.UpcomingScreen
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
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
    val people by remember(repository) { repository.observePeople() }.collectAsState(initial = emptyList())
    val circles by remember(repository) { repository.observeCircles() }.collectAsState(initial = emptyList())
    val preferences by remember(repository) { repository.observePreferences() }.collectAsState(initial = AppPreferences())
    var today by remember { mutableStateOf(Clock.System.todayIn(TimeZone.currentSystemDefault())) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val screenStates = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        }
    }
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
    val showAdd = !showLogs && (destination == Destination.CALENDAR || destination == Destination.UPCOMING)
    val birthdaysToday = remember(people, today, selectedCircleId) {
        people.count { person ->
            (selectedCircleId == null || selectedCircleId in person.circleIds) &&
                BirthdayCalculator.occurrenceForYear(person.birthday, today.year) == today
        }
    }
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
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        KairosTitle(
                            showLogs = showLogs,
                            today = today,
                            birthdaysToday = if (showAdd) birthdaysToday else 0,
                        )
                    },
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
                        val selected = !showLogs && destination == item
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 1f,
                            animationSpec = tween(KairosMotion.FAST_MILLIS),
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                showLogs = false
                                destination = item
                            },
                            icon = {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                                )
                            },
                            label = { Text(item.label) },
                        )
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = showAdd,
                    enter = fadeIn(tween(KairosMotion.FAST_MILLIS)) +
                        scaleIn(tween(KairosMotion.STANDARD_MILLIS), initialScale = 0.85f),
                    exit = fadeOut(tween(KairosMotion.FAST_MILLIS)) +
                        scaleOut(tween(KairosMotion.FAST_MILLIS), targetScale = 0.85f),
                ) {
                    FloatingActionButton(
                        onClick = {
                            if (!showAdd) return@FloatingActionButton
                            KairosLogger.trace("PersonEditor", "add action selected")
                            editorPerson = null
                            isEditorOpen = true
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "添加生日")
                    }
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = destination.takeUnless { showLogs },
                modifier = Modifier.padding(padding),
                transitionSpec = {
                    fadeIn(tween(KairosMotion.STANDARD_MILLIS)) togetherWith fadeOut(tween(KairosMotion.FAST_MILLIS))
                },
                label = "Destination",
            ) { page ->
                screenStates.SaveableStateProvider(page?.name ?: "LOGS") {
                    when (page) {
                        null -> LogsScreen()
                        Destination.CALENDAR -> CalendarScreen(
                            people = people,
                            avatarStorage = avatarStorage,
                            today = today,
                            selectedDate = selectedDate ?: today,
                            onDateSelected = { date -> selectedDate = if (date == today) null else date },
                            circleId = selectedCircleId,
                            onEditPerson = {
                                KairosLogger.trace("PersonEditor", "edit action selected from calendar")
                                editorPerson = it
                                isEditorOpen = true
                            },
                        )
                        Destination.UPCOMING -> UpcomingScreen(
                            today = today,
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
                        )
                    }
                }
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
                    repository.savePerson(person, original = editorPerson)
                    KairosLogger.info("PersonEditor", "save completed")
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar("生日已保存")
                    }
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
