package com.infinity.kairos.feature.theme

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.infinity.kairos.domain.model.BackgroundSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BackgroundImageTransformTest {
    @Test
    fun zoomBelowCoverScaleRevealsMoreOfThePhoto() {
        val image = IntSize(2400, 1600)
        val viewport = IntSize(1000, 1000)

        val cover = wallpaperTransform(image, viewport, 100, 0, 0)
        val zoomedOut = wallpaperTransform(image, viewport, 50, 0, 0)

        assertEquals(0.625f, cover.scale)
        assertEquals(-250f, cover.offset.x)
        assertEquals(0f, cover.offset.y)
        assertEquals(0.3125f, zoomedOut.scale)
        assertEquals(125f, zoomedOut.offset.x)
        assertEquals(250f, zoomedOut.offset.y)
    }

    @Test
    fun alignmentMovesThePhotoAcrossItsAvailableRange() {
        val image = IntSize(2400, 1600)
        val viewport = IntSize(1000, 1000)

        val left = wallpaperTransform(image, viewport, 100, -100, 0)
        val right = wallpaperTransform(image, viewport, 100, 100, 0)

        assertEquals(0f, left.offset.x, 0.001f)
        assertEquals(-500f, right.offset.x)
    }

    @Test
    fun horizontalPositionFollowsLayoutDirection() {
        val image = IntSize(2400, 1600)
        val viewport = IntSize(1000, 1000)

        val ltr = wallpaperTransform(image, viewport, 100, 100, 0, LayoutDirection.Ltr)
        val rtl = wallpaperTransform(image, viewport, 100, 100, 0, LayoutDirection.Rtl)

        assertEquals(-500f, ltr.offset.x)
        assertEquals(0f, rtl.offset.x, 0.001f)
    }

    @Test
    fun backgroundSettingsAllowTransparentPanelsAndZoomingOut() {
        BackgroundSettings(panelOpacity = 0, zoom = 50)
        BackgroundSettings(panelOpacity = 100, zoom = 300)

        assertFailsWith<IllegalArgumentException> { BackgroundSettings(zoom = 49) }
        assertFailsWith<IllegalArgumentException> { BackgroundSettings(panelOpacity = 101) }
    }
}
