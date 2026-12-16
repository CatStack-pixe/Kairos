package com.infinity.kairos.feature.logs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.LivePreviewSettings
import com.infinity.kairos.domain.platform.NotificationDebug
import com.infinity.kairos.feature.theme.photoPanel
import com.infinity.kairos.logging.KairosLogger
import com.infinity.kairos.logging.LogLevel
import kotlinx.coroutines.launch

@Composable
private fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.TRACE -> MaterialTheme.colorScheme.onSurfaceVariant
    LogLevel.DEBUG -> MaterialTheme.colorScheme.secondary
    LogLevel.INFO -> MaterialTheme.colorScheme.primary
    LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
    LogLevel.ERROR -> MaterialTheme.colorScheme.error
}

@Composable
@Suppress("DEPRECATION")
fun LogsScreen(
    notificationDebug: NotificationDebug,
    livePreview: LivePreviewSettings,
    modifier: Modifier = Modifier,
) {
    val entries by KairosLogger.entries.collectAsState()
    val clipboard = LocalClipboardManager.current
    var selectedLevel by rememberSaveable { mutableStateOf<String?>(null) }
    var response by rememberSaveable { mutableStateOf("") }
    val visibleEntries = remember(entries, selectedLevel) {
        entries.filter { selectedLevel == null || it.level.name == selectedLevel }
    }

    Column(
        modifier = modifier.fillMaxSize().imePadding().photoPanel().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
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
                onClick = {
                    KairosLogger.clear()
                    response = ""
                },
            ) {
                Text("清空")
            }
            Text(
                "${visibleEntries.size} 条",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = { response = DebugCommand.helpText }) {
                Icon(Icons.Default.HelpOutline, contentDescription = "命令帮助")
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = selectedLevel == null,
                onClick = { selectedLevel = null },
                label = { Text("全部") },
            )
            LogLevel.entries.forEach { level ->
                FilterChip(
                    selected = selectedLevel == level.name,
                    onClick = {
                        selectedLevel = if (selectedLevel == level.name) null else level.name
                    },
                    label = { Text(level.name, color = logLevelColor(level)) },
                )
            }
        }

        if (visibleEntries.isEmpty()) {
            Text(
                "暂无日志",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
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
        CommandBar(notificationDebug, livePreview, response, onResponse = { response = it })
    }
}

@Composable
private fun CommandBar(
    notificationDebug: NotificationDebug,
    livePreview: LivePreviewSettings,
    response: String,
    onResponse: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var input by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }

    fun submit(command: DebugCommand?) {
        if (running) return
        focus.clearFocus()
        if (command == null) {
            onResponse("未识别的命令，输入 help 查看可用命令")
            return
        }
        input = ""
        running = true
        onResponse("正在执行 ${command.command}…")
        scope.launch {
            try {
                onResponse(command.execute(notificationDebug, livePreview))
            } finally {
                running = false
            }
        }
    }

    if (response.isNotEmpty()) {
        Text(
            text = response,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 96.dp)
                .verticalScroll(rememberScrollState())
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DebugCommand.shortcuts.forEach { command ->
            TextButton(
                onClick = { submit(command) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 2.dp),
                enabled = !running,
            ) {
                Text(command.label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    OutlinedTextField(
        value = input,
        onValueChange = { if (it.length <= 80) input = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("输入命令或 help", style = MaterialTheme.typography.bodyMedium) },
        singleLine = true,
        enabled = !running,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { submit(DebugCommand.parse(input)) }),
        trailingIcon = {
            IconButton(
                enabled = !running && input.isNotBlank(),
                onClick = { submit(DebugCommand.parse(input)) },
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "执行命令")
            }
        },
    )
}
