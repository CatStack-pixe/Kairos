package com.infinity.kairos.feature.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PaletteEditorTest {
    @Test
    fun acceptsSixHexDigitsWithOptionalHash() {
        assertEquals(0xFFB95F50L, parsePaletteHex(" #b95F50 "))
        assertEquals(0xFF00000FL, parsePaletteHex("00000f"))
        listOf("#000", "#00000000", "###000", "-00001", "+00001", "FFFFFF0", "red").forEach {
            assertNull(parsePaletteHex(it))
        }
    }

    @Test
    fun roundTripsGraysAndEveryHueSector() {
        listOf(
            Color.Black, Color.Gray, Color.White,
            Color.Red, Color.Green, Color.Blue,
            Color.Yellow, Color.Cyan, Color.Magenta,
            Color(0xFFB95F50), Color(0xFF52786C), Color(0xFF776A8A),
        ).forEach { color ->
            assertEquals(color.toArgb(), PaletteColor.from(color).color.toArgb())
        }
    }
}
