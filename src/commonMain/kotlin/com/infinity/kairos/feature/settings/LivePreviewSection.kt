package com.infinity.kairos.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.LivePreviewSettings
import com.infinity.kairos.domain.platform.NotificationDebug
import com.infinity.kairos.feature.logs.DebugCommand
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun LivePreviewSection(
    settings: LivePreviewSettings,
    onSettingsChanged: (LivePreviewSettings) -> Unit,
    notificationDebug: NotificationDebug,
) {
    val scope = rememberCoroutineScope()
    var seconds by remember(settings.durationSeconds) { mutableStateOf(settings.durationSeconds) }
    var response by remember(settings) { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "用于调试通知。实际宽度由系统决定，不支持实时通知的 Android 设备会显示普通倒计时。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !settings.showCountdown,
                onClick = { onSettingsChanged(settings.copy(showCountdown = false)) },
                label = { Text("紧凑图标") },
            )
            FilterChip(
                selected = settings.showCountdown,
                onClick = { onSettingsChanged(settings.copy(showCountdown = true)) },
                label = { Text("显示倒计时") },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("预览时长", style = MaterialTheme.typography.bodyMedium)
            Text("$seconds 秒", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = seconds.toFloat(),
            onValueChange = { seconds = it.roundToInt() },
            onValueChangeFinished = {
                if (seconds != settings.durationSeconds) {
                    onSettingsChanged(settings.copy(durationSeconds = seconds))
                }
            },
            valueRange = LivePreviewSettings.MIN_SECONDS.toFloat()..LivePreviewSettings.MAX_SECONDS.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = "预览时长"
                stateDescription = "$seconds 秒"
            },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                enabled = !running,
                onClick = {
                    running = true
                    val preview = settings.copy(durationSeconds = seconds)
                    scope.launch {
                        try {
                            response = DebugCommand.LIVE.execute(notificationDebug, preview)
                        } finally {
                            running = false
                        }
                    }
                },
            ) {
                Text("发送预览")
            }
            TextButton(
                enabled = settings != LivePreviewSettings(),
                onClick = { onSettingsChanged(LivePreviewSettings()) },
            ) {
                Text("恢复默认")
            }
        }
        if (response.isNotBlank()) {
            Text(
                response,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
