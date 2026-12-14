package com.infinity.kairos.feature.logs

import com.infinity.kairos.domain.platform.NotificationDebug
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DebugCommandTest {
    @Test
    fun commandsAcceptChineseAndNormalizedEnglishOnly() {
        assertEquals(DebugCommand.LIVE, DebugCommand.parse("灵动岛通知"))
        assertEquals(DebugCommand.LIVE, DebugCommand.parse("  NOTIFY    Live "))
        assertEquals(DebugCommand.TEST, DebugCommand.parse("测试通知"))
        assertNull(DebugCommand.parse("notify live extra"))
        assertNull(DebugCommand.parse("notify test && clear"))
        assertNull(DebugCommand.parse(""))
        DebugCommand.entries.forEach {
            assertEquals(it, DebugCommand.parse(it.command))
            assertEquals(it, DebugCommand.parse(it.label))
        }
    }

    @Test
    fun eachNotificationCommandCallsOnlyItsOwnPlatformAction() = runBlocking {
        val service = FakeNotifications()
        assertEquals("status", DebugCommand.STATUS.execute(service))
        assertEquals("test", DebugCommand.TEST.execute(service))
        assertEquals("live", DebugCommand.LIVE.execute(service))
        assertEquals("cancel", DebugCommand.CANCEL.execute(service))
        assertTrue(DebugCommand.HELP.execute(service).contains("notify live"))
        DebugCommand.CLEAR.execute(service)
        assertTrue(KairosLogger.entries.value.isEmpty())
        assertEquals(listOf("status", "test", "live", "cancel"), service.calls)
    }

    private class FakeNotifications : NotificationDebug {
        val calls = mutableListOf<String>()

        override suspend fun status() = "status".also(calls::add)
        override suspend fun postTest() = "test".also(calls::add)
        override suspend fun startLiveTest() = "live".also(calls::add)
        override suspend fun cancelTests() = "cancel".also(calls::add)
    }
}
