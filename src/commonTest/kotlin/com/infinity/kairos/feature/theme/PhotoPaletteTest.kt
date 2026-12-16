package com.infinity.kairos.feature.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhotoPaletteTest {
    @Test
    fun preservesRepresentativeColorsAndSkipsOutliers() {
        val pixels = IntArray(100) {
            when {
                it < 61 -> 0xFF376B94.toInt()
                it < 85 -> 0xFF9C5E50.toInt()
                it < 99 -> 0xFF539D74.toInt()
                else -> Color.Magenta.toArgb()
            }
        }
        val palette = photoPalette(pixels)

        assertEquals(listOf(Color(0xFF376B94), Color(0xFF9C5E50), Color(0xFF539D74)), palette)
    }

    @Test
    fun aColorfulSubjectCanOutrankAPlainBackground() {
        val pixels = IntArray(100) { if (it < 70) Color.White.toArgb() else Color.Blue.toArgb() }
        val primary = photoPalette(pixels).first()

        assertTrue(primary.blue > primary.red && primary.blue > primary.green)
        assertTrue(primary.blue - primary.red < 0.6f)
    }

    @Test
    fun darkSamplesRetainTheirHueWithoutInventingOtherColors() {
        val pixels = IntArray(100) { 0xFF070C21.toInt() }
        pixels[0] = Color.Red.toArgb()
        val palette = photoPalette(pixels)

        assertEquals(3, palette.distinct().size)
        assertTrue(palette.all { it.blue > it.green && it.green > it.red && it.alpha == 1f })
        assertTrue(palette.first().blue > 0.25f)
    }

    @Test
    fun transparentAndGrayscaleSamplesStayNeutral() {
        for (pixels in listOf(
            intArrayOf(),
            intArrayOf(0x00FF0000, 0x0600FF00),
            intArrayOf(Color.Black.toArgb()),
            intArrayOf(Color.White.toArgb(), Color.Gray.toArgb(), Color.Black.toArgb()),
        )) {
            val palette = photoPalette(pixels)
            assertEquals(3, palette.distinct().size)
            assertTrue(palette.all { it.red == it.green && it.green == it.blue && it.alpha == 1f })
        }
    }
}
