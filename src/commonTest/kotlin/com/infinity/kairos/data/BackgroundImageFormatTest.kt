package com.infinity.kairos.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BackgroundImageFormatTest {
    @Test
    fun sampleBeforeDecodingLargeLandscapeAndPortraitPhotos() {
        assertEquals(1, backgroundSampleSize(2048, 1024))
        assertEquals(2, backgroundSampleSize(1536, 2049))
        assertEquals(4, backgroundSampleSize(8000, 6000))
        assertEquals(8, backgroundSampleSize(9000, 12000))
        assertFailsWith<IllegalArgumentException> { backgroundSampleSize(-1, -1) }
    }
}
