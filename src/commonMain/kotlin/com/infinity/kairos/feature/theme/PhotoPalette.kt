package com.infinity.kairos.feature.theme

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sqrt

private const val SAMPLE_SIZE = 40

internal fun photoPalette(image: ImageBitmap): List<Color> {
    val sample = ImageBitmap(SAMPLE_SIZE, SAMPLE_SIZE)
    Canvas(sample).drawImageRect(
        image,
        IntOffset.Zero,
        IntSize(image.width, image.height),
        IntOffset.Zero,
        IntSize(SAMPLE_SIZE, SAMPLE_SIZE),
        Paint().apply { filterQuality = FilterQuality.Low },
    )
    val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
    sample.readPixels(pixels)
    return photoPalette(pixels)
}

internal fun photoPalette(pixels: IntArray): List<Color> {
    // Bin nearby RGB values first, but retain the original channels in the mean.
    val bins = mutableMapOf<Int, ColorCluster>()
    for (pixel in pixels) {
        if (pixel ushr 24 < 128) continue
        bins.getOrPut(pixel and 0xE0E0E0) { ColorCluster() }.add(Color(pixel))
    }

    // Join similar colors split across bin boundaries before ranking by population.
    val clusters = mutableListOf<ColorCluster>()
    for (bin in bins.values.sortedByDescending { it.count }) {
        val nearest = clusters.minByOrNull { it.mean.distanceSquared(bin.mean) }
        if (nearest != null && nearest.mean.distanceSquared(bin.mean) < 0.04f) {
            nearest.add(bin.mean, bin.count)
        } else {
            clusters.add(bin)
        }
    }

    val largest = clusters.maxOfOrNull { it.count } ?: 0
    val minimum = minOf(largest, maxOf(2, clusters.sumOf { it.count } / 50))
    val candidates = clusters.filter { it.count >= minimum }.sortedByDescending { it.score }
    val primary = candidates.firstOrNull()?.mean?.softened() ?: Color(0xFF777777)
    val palette = mutableListOf(primary)
    for (cluster in candidates.drop(1)) {
        val candidate = cluster.mean.softened()
        if (palette.all { it.distanceSquared(candidate) >= 0.04f }) palette.add(candidate)
        if (palette.size == 3) return palette
    }

    // Solid and grayscale photos use tonal variants instead of unrelated hues.
    if (palette.size == 1) palette.add(primary.shift(0.14f))
    val darker = primary.shift(-0.14f)
    palette.add(if (darker.distanceSquared(palette[1]) < 0.04f) primary.shift(0.14f) else darker)
    return palette
}

private class ColorCluster {
    private var red = 0f
    private var green = 0f
    private var blue = 0f

    var count = 0
        private set
    var mean = Color.Black
        private set

    val score: Float
        get() {
            val chroma = maxOf(mean.red, mean.green, mean.blue) - minOf(mean.red, mean.green, mean.blue)
            return sqrt(count.toFloat()) * (0.16f + chroma.coerceAtMost(0.64f))
        }

    fun add(color: Color, weight: Int = 1) {
        count += weight
        red += color.red * weight
        green += color.green * weight
        blue += color.blue * weight
        mean = Color(red / count, green / count, blue / count)
    }
}

private fun Color.distanceSquared(other: Color): Float {
    val r = red - other.red
    val g = green - other.green
    val b = blue - other.blue
    return r * r + g * g + b * b
}

private fun Color.softened(): Color {
    val min = minOf(red, green, blue)
    val max = maxOf(red, green, blue)
    val center = (max + min) / 2f
    val target = center.coerceIn(0.32f, 0.68f)
    val scale = 0.5f / (max - min).coerceAtLeast(0.5f)
    return Color(
        target + (red - center) * scale,
        target + (green - center) * scale,
        target + (blue - center) * scale,
    )
}

private fun Color.shift(delta: Float): Color = Color(
    (red + delta).coerceIn(0f, 1f),
    (green + delta).coerceIn(0f, 1f),
    (blue + delta).coerceIn(0f, 1f),
)
