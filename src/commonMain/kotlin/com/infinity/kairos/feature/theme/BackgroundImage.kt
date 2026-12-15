package com.infinity.kairos.feature.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.infinity.kairos.data.isValidBackground
import com.infinity.kairos.domain.model.BackgroundSettings
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

internal data class Wallpaper(val image: ImageBitmap, val colors: List<Color>)

internal val LocalPanelColor = compositionLocalOf { Color.Unspecified }

@Composable
internal fun Modifier.photoPanel(): Modifier {
    val color = LocalPanelColor.current
    if (color == Color.Unspecified) return this
    return padding(horizontal = 12.dp, vertical = 5.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(color)
}

@Composable
internal fun rememberBackgroundImage(path: String?, storage: AvatarStorage): Wallpaper? = key(path) {
    val wallpaper by produceState<Wallpaper?>(null, storage) {
        if (path == null) return@produceState
        try {
            value = withContext(Dispatchers.Default) {
                storage.read(path)?.takeIf(::isValidBackground)?.decodeToImageBitmap()?.let {
                    Wallpaper(it, photoPalette(it))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            KairosLogger.warn("Background", "image unavailable")
        }
    }
    wallpaper
}

@Composable
internal fun BackgroundImage(
    image: ImageBitmap,
    settings: BackgroundSettings,
    modifier: Modifier = Modifier,
) {
    val x = settings.horizontal / 100f
    val y = settings.vertical / 100f
    val filter = remember(settings.brightness, settings.saturation) {
        val matrix = ColorMatrix()
        matrix.setToSaturation(settings.saturation / 100f)
        for (channel in 0..2) matrix[channel, 4] = settings.brightness * 2.55f
        ColorFilter.colorMatrix(matrix)
    }
    val nativeBlur = remember { BlurEffect(1f, 1f).isSupported() }
    val bitmap = if (nativeBlur || settings.blurDp == 0) image else softenedImage(image, settings.blurDp)
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = BiasAlignment(x, y),
        alpha = settings.opacity / 100f,
        colorFilter = filter,
        modifier = modifier
            .clipToBounds()
            .blur(if (nativeBlur) settings.blurDp.dp else 0.dp)
            .graphicsLayer {
                scaleX = settings.zoom / 100f
                scaleY = scaleX
                transformOrigin = TransformOrigin((x + 1f) / 2f, (y + 1f) / 2f)
            },
    )
}

// Older Android releases have no RenderEffect. Filter down in stages before bilinear enlargement.
@Composable
private fun softenedImage(source: ImageBitmap, radius: Int): ImageBitmap {
    val image by produceState(source, source, radius) {
        delay(60)
        value = withContext(Dispatchers.Default) {
            val paint = Paint().apply { filterQuality = FilterQuality.Low }
            var current = source
            val target = (maxOf(source.width, source.height) / (1 + radius * 2)).coerceAtLeast(1)
            while (maxOf(current.width, current.height) > target) {
                ensureActive()
                val edge = maxOf(current.width, current.height)
                val scale = maxOf(edge / 2, target).toFloat() / edge
                val width = (current.width * scale).toInt().coerceAtLeast(1)
                val height = (current.height * scale).toInt().coerceAtLeast(1)
                val next = ImageBitmap(width, height)
                Canvas(next).drawImageRect(current, dstSize = IntSize(width, height), paint = paint)
                current = next
            }
            current
        }
    }
    return image
}
