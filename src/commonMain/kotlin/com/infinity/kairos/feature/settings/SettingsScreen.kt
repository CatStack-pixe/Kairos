package com.infinity.kairos.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.ReminderSyncResult
import com.infinity.kairos.domain.model.ThemePreset
import com.infinity.kairos.domain.platform.BackupFileGateway
import com.infinity.kairos.domain.platform.NotificationDebug
import com.infinity.kairos.feature.theme.AnimatedFormSection
import com.infinity.kairos.feature.theme.presetColors
import kotlinx.coroutines.launch

private val reminderOffsets = listOf(0, 1, 3, 7, 14, 30)
private val reminderTimePattern = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun SettingsScreen(
    preferences: AppPreferences,
    backupFileGateway: BackupFileGateway,
    reminderSyncResult: ReminderSyncResult,
    backgroundImage: ImageBitmap?,
    photoColors: List<Color>?,
    onReplaceBackground: suspend (ByteArray?) -> Unit,
    notificationDebug: NotificationDebug,
    onPreferencesChanged: (AppPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = preferences.appearance
    val reminders = preferences.reminders
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var backupStatus by remember { mutableStateOf("") }
    var confirmReplace by remember { mutableStateOf(false) }
    val followsPhoto = backgroundImage != null && appearance.background.enabled && appearance.background.matchColors
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsPanel {
            DisplayModePicker(appearance.mode) { mode ->
                onPreferencesChanged(preferences.copy(appearance = appearance.copy(mode = mode)))
            }
            BackgroundSection(
                appearance = appearance,
                image = backgroundImage,
                photoColors = photoColors,
                onReplace = onReplaceBackground,
                onChange = { onPreferencesChanged(preferences.copy(appearance = appearance.copy(background = it))) },
            )
            AnimatedFormSection(visible = !followsPhoto) {
                Column(Modifier.padding(bottom = 14.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = appearance.preset == preset,
                                onClick = {
                                    onPreferencesChanged(preferences.copy(
                                        appearance = appearance.copy(
                                            preset = preset,
                                            customPrimaryArgb = null,
                                            customAccentArgb = null,
                                        ),
                                    ))
                                },
                                label = {
                                    Text(
                                        when (preset) {
                                            ThemePreset.CORAL_MINT -> "珊瑚薄荷"
                                            ThemePreset.LAVENDER_SAGE -> "雾紫鼠尾草"
                                            ThemePreset.SKY_APRICOT -> "晴空杏色"
                                        },
                                    )
                                },
                                leadingIcon = {
                                    val colors = presetColors(preset)
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        colors.forEach { color ->
                                            androidx.compose.foundation.layout.Box(
                                                Modifier.size(10.dp).clip(CircleShape).background(color),
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                    PaletteEditor(
                        appearance = appearance,
                        onApply = { updated ->
                            onPreferencesChanged(preferences.copy(appearance = updated))
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
        SettingsPanel {
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "生日提醒",
                summary = when {
                    !reminders.enabled -> "已关闭"
                    reminderSyncResult.notScheduledCount > 0 -> "有提醒未排入"
                    else -> reminders.localTime
                },
            ) {
                SettingSwitch(
                    title = "启用本地提醒",
                    checked = reminders.enabled,
                    onCheckedChange = {
                        if (!it) focusManager.clearFocus()
                        onPreferencesChanged(preferences.copy(
                            reminders = reminders.copy(enabled = it),
                        ))
                    },
                )
                var reminderTime by remember(reminders.localTime) {
                    mutableStateOf(reminders.localTime)
                }
                AnimatedFormSection(visible = reminders.enabled) {
                    if (reminderSyncResult.notScheduledCount > 0) {
                        Text(
                            "${reminderSyncResult.notScheduledCount} 条提醒未能加入系统通知队列",
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        "提醒时间",
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = reminderTime,
                        enabled = reminders.enabled,
                        onValueChange = { value ->
                            reminderTime = value.take(5)
                            if (value.matches(reminderTimePattern)) {
                                onPreferencesChanged(preferences.copy(
                                    reminders = reminders.copy(localTime = value),
                                ))
                            }
                        },
                        label = { Text("24 小时制（HH:mm）") },
                        isError = !reminderTime.matches(reminderTimePattern),
                        singleLine = true,
                        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    )
                    Text(
                        "提前提醒",
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        reminderOffsets.forEach { offset ->
                            FilterChip(
                                selected = offset in reminders.daysBefore,
                                enabled = reminders.enabled,
                                onClick = {
                                    val updated = if (offset in reminders.daysBefore) {
                                        reminders.daysBefore - offset
                                    } else {
                                        reminders.daysBefore + offset
                                    }
                                    onPreferencesChanged(preferences.copy(
                                        reminders = reminders.copy(daysBefore = updated),
                                    ))
                                },
                                label = { Text(if (offset == 0) "当天" else "提前 ${offset} 天") },
                            )
                        }
                    }
                    SettingSwitch(
                        title = "通知显示姓名",
                        checked = reminders.showPersonName,
                        enabled = reminders.enabled,
                        onCheckedChange = {
                            onPreferencesChanged(preferences.copy(
                                reminders = reminders.copy(showPersonName = it),
                            ))
                        },
                    )
                    SettingSwitch(
                        title = "通知显示联系方式",
                        checked = reminders.showContactDetails,
                        enabled = reminders.enabled,
                        onCheckedChange = {
                            onPreferencesChanged(preferences.copy(
                                reminders = reminders.copy(showContactDetails = it),
                            ))
                        },
                    )
                }
            }
            SettingsDivider()
            val preview = preferences.livePreview
            SettingsRow(
                icon = Icons.Outlined.Timelapse,
                title = "灵动岛预览",
                summary = "${if (preview.showCountdown) "倒计时" else "紧凑"} · ${preview.durationSeconds} 秒",
            ) {
                LivePreviewSection(
                    settings = preferences.livePreview,
                    onSettingsChanged = { onPreferencesChanged(preferences.copy(livePreview = it)) },
                    notificationDebug = notificationDebug,
                )
            }
            SettingsDivider()
            SettingsRow(
                icon = Icons.Outlined.CalendarMonth,
                title = "农历规则",
                summary = if (preferences.defaultLunarLeapPolicy == LunarLeapPolicy.SKIP) "当年跳过" else "按普通月",
            ) {
                Text(
                    "没有对应闰月时",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LunarLeapPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = preferences.defaultLunarLeapPolicy == policy,
                            onClick = {
                                onPreferencesChanged(preferences.copy(defaultLunarLeapPolicy = policy))
                            },
                            label = {
                                Text(if (policy == LunarLeapPolicy.SKIP) "当年跳过" else "按普通月")
                            },
                        )
                    }
                }
            }
            SettingsDivider()
            SettingsRow(icon = Icons.Outlined.Backup, title = "数据备份", summary = "导入与导出") {
                Text(
                    "备份包含联系人、头像和背景图片，请妥善保管。",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                runCatching { backupFileGateway.exportBackup() }
                                    .onSuccess { exported ->
                                        backupStatus = if (exported) "备份文件已保存" else ""
                                    }
                                    .onFailure { backupStatus = "备份失败，请重试" }
                            }
                        },
                    ) {
                        Text("导出备份")
                    }
                    TextButton(
                        onClick = {
                            scope.launch {
                                runCatching { backupFileGateway.importBackup(false) }
                                    .onSuccess { imported ->
                                        backupStatus = if (imported) "合并完成" else ""
                                    }
                                    .onFailure { backupStatus = "导入失败，请检查备份文件" }
                            }
                        },
                    ) {
                        Text("合并导入")
                    }
                    TextButton(onClick = { confirmReplace = true }) {
                        Text("替换本机数据", color = MaterialTheme.colorScheme.error)
                    }
                }
                if (backupStatus.isNotBlank()) {
                    Text(
                        backupStatus,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("替换本机数据？") },
            text = { Text("现有生日、圈子、背景图片和设置将被备份内容替换。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReplace = false
                        scope.launch {
                            runCatching { backupFileGateway.importBackup(true) }
                                .onSuccess { imported ->
                                    backupStatus = if (imported) "恢复完成" else ""
                                }
                                .onFailure { backupStatus = "恢复失败，请检查备份文件" }
                        }
                    },
                ) {
                    Text("替换", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 46.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun SettingSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
