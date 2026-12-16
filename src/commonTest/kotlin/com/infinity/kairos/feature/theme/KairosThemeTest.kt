package com.infinity.kairos.feature.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.domain.model.ThemePreset
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class KairosThemeTest {
    @Test
    fun photoColorsOverrideManualSeedsOnlyWhileActive() {
        val manual = AppearanceSettings(customPrimaryArgb = 0xFFFF0000, customAccentArgb = 0xFF107744)
        val palette = listOf(Color(0xFF0863B2), Color(0xFF7A318A), Color(0xFF836638))
        for (dark in listOf(false, true)) {
            val themed = kairosColors(manual, dark, palette)
            val original = kairosColors(manual, dark)
            assertTrue(themed.primary.blue > themed.primary.red)
            assertTrue(original.primary.red > original.primary.blue)
            assertNotEquals(original.secondaryContainer, themed.secondaryContainer)
            assertReadable(themed.primary, themed.surface)
            assertReadable(themed.onPrimary, themed.primary)
        }
    }

    @Test
    fun customColorsUpdateSelectedAndBirthdayBackgrounds() {
        for (dark in listOf(false, true)) {
            val settings = AppearanceSettings()
            val original = kairosColors(settings, dark)
            val custom = kairosColors(settings.copy(customPrimaryArgb = 0xFF345678, customAccentArgb = 0xFF884422), dark)
            assertNotEquals(original.primaryContainer, custom.primaryContainer)
            assertNotEquals(original.secondaryContainer, custom.secondaryContainer)
        }
    }

    @Test
    fun textRemainsLegibleAcrossPresetsAndExtremeCustomColors() {
        val settings = ThemePreset.entries.map { AppearanceSettings(preset = it) } +
            listOf(0xFFFFFFFF, 0xFF000000, 0xFFFFFF00, 0xFF0000FF).map {
                AppearanceSettings(customPrimaryArgb = it, customAccentArgb = it)
            }
        for (appearance in settings) {
            for (dark in listOf(false, true)) {
                with(kairosColors(appearance, dark)) {
                    assertReadable(primary, surface)
                    assertReadable(secondary, surface)
                    assertReadable(onPrimary, primary)
                    assertReadable(onSecondary, secondary)
                    assertReadable(onPrimaryContainer, primaryContainer)
                    assertReadable(onSecondaryContainer, secondaryContainer)
                    assertReadable(onTertiaryContainer, tertiaryContainer)
                }
            }
        }
    }

    private fun assertReadable(text: Color, background: Color) {
        val a = text.luminance() + 0.05f
        val b = background.luminance() + 0.05f
        assertTrue(maxOf(a, b) / minOf(a, b) >= 4.5f, "$text on $background")
    }
}
