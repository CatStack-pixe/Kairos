package com.infinity.kairos.feature.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.domain.model.ThemeMode
import com.infinity.kairos.domain.model.ThemePreset

@Composable
fun KairosTheme(
    settings: AppearanceSettings,
    content: @Composable () -> Unit,
) {
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val (primary, secondary, accent) = palette(settings.preset)
    val base = if (dark) {
        darkColorScheme(
            primary = primary,
            secondary = secondary,
            tertiary = accent,
            background = Color(0xFF171918),
            surface = Color(0xFF202321),
            surfaceVariant = Color(0xFF2C302E),
        )
    } else {
        lightColorScheme(
            primary = primary,
            secondary = secondary,
            tertiary = accent,
            background = Color(0xFFF8F7F3),
            surface = Color(0xFFFFFEFC),
            surfaceVariant = Color(0xFFEDECE6),
        )
    }
    val colors = base.copy(
        primary = settings.customPrimaryArgb?.let(::Color) ?: base.primary,
        secondary = settings.customAccentArgb?.let(::Color) ?: base.secondary,
    )

    MaterialTheme(colorScheme = colors, content = content)
}

private fun palette(preset: ThemePreset): Triple<Color, Color, Color> = when (preset) {
    ThemePreset.CORAL_MINT -> Triple(Color(0xFFB95F50), Color(0xFF52786C), Color(0xFFC09455))
    ThemePreset.LAVENDER_SAGE -> Triple(Color(0xFF776A8A), Color(0xFF637B68), Color(0xFFB17C67))
    ThemePreset.SKY_APRICOT -> Triple(Color(0xFF557C99), Color(0xFF748169), Color(0xFFBC795F))
}
