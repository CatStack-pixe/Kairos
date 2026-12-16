package com.infinity.kairos.domain.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LivePreviewSettingsTest {
    @Test
    fun oldPreferencesUseTheCompactThirtySecondPreview() {
        val preferences = Json.decodeFromString<AppPreferences>("{}")
        assertEquals(LivePreviewSettings(showCountdown = false, durationSeconds = 30), preferences.livePreview)
    }

    @Test
    fun previewSettingsRoundTripAndRejectOutOfRangeDurations() {
        for (seconds in listOf(5, 63, 120)) {
            val settings = LivePreviewSettings(showCountdown = true, durationSeconds = seconds)
            val preferences = AppPreferences(livePreview = settings)
            assertEquals(preferences, Json.decodeFromString<AppPreferences>(Json.encodeToString(preferences)))
        }
        assertFailsWith<IllegalArgumentException> { LivePreviewSettings(durationSeconds = 4) }
        assertFailsWith<IllegalArgumentException> { LivePreviewSettings(durationSeconds = 121) }
    }
}
