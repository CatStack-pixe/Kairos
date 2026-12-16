package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class ThemePreset {
    CORAL_MINT,
    LAVENDER_SAGE,
    SKY_APRICOT,
}

@Serializable
data class AppearanceSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val preset: ThemePreset = ThemePreset.CORAL_MINT,
    val customPrimaryArgb: Long? = null,
    val customAccentArgb: Long? = null,
    val backgroundPath: String? = null,
    val background: BackgroundSettings = BackgroundSettings(),
)
