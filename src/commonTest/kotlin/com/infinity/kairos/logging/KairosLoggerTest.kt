package com.infinity.kairos.logging

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KairosLoggerTest {
    @Test
    fun formatsTimestampLevelModuleAndMessage() {
        KairosLogger.clear()

        KairosLogger.trace("PersonEditor", "save started")

        val entry = KairosLogger.entries.value.single()
        assertEquals(LogLevel.TRACE, entry.level)
        assertEquals("PersonEditor", entry.module)
        assertTrue(entry.timestamp.isNotBlank())
        assertTrue(entry.formatted.startsWith("[${entry.timestamp}][TRACE][PersonEditor] "))
        assertTrue(entry.formatted.endsWith("save started"))
    }

    @Test
    fun clearRemovesBufferedEntries() {
        KairosLogger.info("Test", "one")
        KairosLogger.error("Test", "two")

        KairosLogger.clear()

        assertTrue(KairosLogger.entries.value.isEmpty())
    }

    @Test
    fun errorIncludesStructuredStackFramesWithoutExceptionMessage() {
        KairosLogger.clear()

        val cause = IllegalStateException("private inner value")
        val error = IllegalArgumentException("private outer value", cause)
        KairosLogger.error("PersonRepository", "save failed", error)

        val entry = KairosLogger.entries.value.single()
        assertEquals(LogLevel.ERROR, entry.level)
        assertTrue(entry.formatted.lineSequence().all { it.startsWith("[${entry.timestamp}][ERROR][PersonRepository] ") })
        assertTrue("exception=IllegalArgumentException" in entry.formatted)
        assertTrue("caused by=IllegalStateException" in entry.formatted)
        assertTrue("private outer value" !in entry.formatted)
        assertTrue("private inner value" !in entry.formatted)
    }
}
