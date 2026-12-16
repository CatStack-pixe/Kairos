package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val reminders: ReminderPreferences = ReminderPreferences(),
    val defaultLunarLeapPolicy: LunarLeapPolicy = LunarLeapPolicy.SKIP,
    val livePreview: LivePreviewSettings = LivePreviewSettings(),
)
