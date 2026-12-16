package com.infinity.kairos.feature.logs

import com.infinity.kairos.domain.model.LivePreviewSettings
import com.infinity.kairos.domain.platform.NotificationDebug
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException

internal enum class DebugCommand(val command: String, val label: String, vararg val aliases: String) {
    STATUS("notify status", "通知状态", "status", "权限"),
    TEST("notify test", "测试通知", "notify", "通知", "发送通知"),
    LIVE("notify live", "灵动岛", "island", "notify island", "live", "灵动岛通知", "测试灵动岛"),
    CANCEL("notify cancel", "撤销测试", "cancel", "取消通知", "取消测试"),
    HELP("help", "帮助", "?"),
    CLEAR("clear", "清空日志", "清空"),
    ;

    suspend fun execute(
        notifications: NotificationDebug,
        livePreview: LivePreviewSettings = LivePreviewSettings(),
    ): String {
        return try {
            val result = when (this) {
                STATUS -> notifications.status()
                TEST -> notifications.postTest()
                LIVE -> notifications.startLiveTest(livePreview)
                CANCEL -> notifications.cancelTests()
                HELP -> return helpText
                CLEAR -> {
                    KairosLogger.clear()
                    return "日志已清空"
                }
            }
            KairosLogger.info("Console", "$command → $result")
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            KairosLogger.error("Console", "$command failed", error)
            "调用失败，请查看错误日志"
        }
    }

    companion object {
        val shortcuts = listOf(STATUS, TEST, LIVE, CANCEL)
        val helpText = entries.joinToString("  ·  ") { "${it.command} ${it.label}" }
        private val spaces = Regex("\\s+")

        fun parse(input: String): DebugCommand? {
            val text = input.trim().lowercase().replace(spaces, " ")
            return entries.firstOrNull { text == it.command || text == it.label || text in it.aliases }
        }
    }
}
