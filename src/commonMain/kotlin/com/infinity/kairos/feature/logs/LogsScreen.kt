package com.infinity.kairos.feature.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.infinity.kairos.logging.KairosLogger
import com.infinity.kairos.logging.LogLevel

@Composable
private fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.TRACE -> MaterialTheme.colorScheme.onSurfaceVariant
    LogLevel.DEBUG -> MaterialTheme.colorScheme.secondary
    LogLevel.INFO -> MaterialTheme.colorScheme.primary
    LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
    LogLevel.ERROR -> MaterialTheme.colorScheme.error
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
@Suppress("DEPRECATION")
fun LogsScreen(modifier: Modifier = Modifier) {
    val entries by KairosLogger.entries.collectAsState()
    val clipboard = LocalClipboardManager.current
    var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
    val visibleEntries = remember(entries, selectedLevel) {
        entries.filter { selectedLevel == null || it.level == selectedLevel }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                enabled = visibleEntries.isNotEmpty(),
                onClick = {
                    clipboard.setText(
                        AnnotatedString(visibleEntries.joinToString("\n") { it.formatted }),
                    )
                    KairosLogger.info("Logs", "copied ${visibleEntries.size} visible entries")
                },
            ) {
                Text("复制日志")
            }
            TextButton(
                enabled = entries.isNotEmpty(),
                onClick = { KairosLogger.clear() },
            ) {
                Text("清空")
            }
            Text(
                "${visibleEntries.size} 条",
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = selectedLevel == null,
                onClick = { selectedLevel = null },
                label = { Text("全部") },
            )
            LogLevel.entries.forEach { level ->
                FilterChip(
                    selected = selectedLevel == level,
                    onClick = {
                        selectedLevel = if (selectedLevel == level) null else level
                    },
                    label = { Text(level.name, color = logLevelColor(level)) },
                )
            }
        }

        if (visibleEntries.isEmpty()) {
            Text(
                "暂无日志",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(visibleEntries.asReversed()) { entry ->
                    SelectionContainer {
                        Text(
                            text = entry.formatted,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = logLevelColor(entry.level),
                        )
                    }
                }
            }
        }
    }
}
