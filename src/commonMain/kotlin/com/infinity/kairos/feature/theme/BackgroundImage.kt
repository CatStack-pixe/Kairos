package com.infinity.kairos.feature.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.infinity.kairos.data.isValidBackground
import com.infinity.kairos.domain.model.BackgroundSettings
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.logging.KairosLogger
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

internal data class Wallpaper(val image: ImageBitmap, val colors: List<Color>)

internal val LocalPanelColor = compositionLocalOf { Color.Unspecified }
internal val LocalPhotoPanelBackdrop = compositionLocalOf<PhotoPanelBackdrop?> { null }

internal data class PhotoPanelBackdrop(
    val image: ImageBitmap,
    val sourceSize: IntSize,
    val viewportSize: IntSize,
    val viewportOrigin: Offset,
    val tint: Color,
    val colorFilter: ColorFilter?,
    val opacity: Float,
    val blurStrength: Int,
    val zoom: Int,
    val horizontal: Int,
    val vertical: Int,
    val layoutDirection: LayoutDirection,
)

internal data class WallpaperTransform(val scale: Float, val offset: Offset)

internal fun wallpaperTransform(
    imageSize: IntSize,
    viewportSize: IntSize,
    zoom: Int,
    horizontal: Int,
    vertical: Int,
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
): WallpaperTransform {
    if (imageSize.width <= 0 || imageSize.height <= 0 || viewportSize.width <= 0 || viewportSize.height <= 0) {
        return WallpaperTransform(1f, Offset.Zero)
    }
    val coverScale = max(viewportSize.width / imageSize.width.toFloat(), viewportSize.height / imageSize.height.toFloat())
    val scale = coverScale * zoom / 100f
    val physicalHorizontal = if (layoutDirection == LayoutDirection.Rtl) -horizontal else horizontal
    return WallpaperTransform(
        scale = scale,
        offset = Offset(
            (viewportSize.width - imageSize.width * scale) * (physicalHorizontal + 100) / 200f,
            (viewportSize.height - imageSize.height * scale) * (vertical + 100) / 200f,
        ),
    )
}

internal fun photoColorFilter(settings: BackgroundSettings): ColorFilter? {
    if (settings.brightness == 0 && settings.saturation == 100) return null
    val matrix = ColorMatrix().apply {
        setToSaturation(settings.saturation / 100f)
        for (channel in 0..2) this[channel, 4] = settings.brightness * 2.55f
    }
    return ColorFilter.colorMatrix(matrix)
}

@Composable
internal fun Modifier.photoPanel(): Modifier {
    if (LocalPhotoPanelBackdrop.current == null) return this
    return padding(horizontal = 12.dp, vertical = 5.dp)
        .clip(RoundedCornerShape(20.dp))
        .photoBackdrop()
}

@Composable
internal fun Modifier.photoBackdrop(): Modifier {
    val backdrop = LocalPhotoPanelBackdrop.current ?: return this
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { rootPosition = it.positionInRoot() }
        .drawBehind { clipRect { drawPhotoBackdrop(backdrop, rootPosition) } }
}

private fun DrawScope.drawPhotoBackdrop(backdrop: PhotoPanelBackdrop, rootPosition: Offset) {
    if (backdrop.blurStrength > 0) drawPhotoSlice(backdrop, rootPosition)
    drawRect(color = backdrop.tint.copy(alpha = backdrop.opacity))
}

private fun DrawScope.drawPhotoSlice(backdrop: PhotoPanelBackdrop, rootPosition: Offset) {
    val transform = wallpaperTransform(
        imageSize = backdrop.sourceSize,
        viewportSize = backdrop.viewportSize,
        zoom = backdrop.zoom,
        horizontal = backdrop.horizontal,
        vertical = backdrop.vertical,
        layoutDirection = backdrop.layoutDirection,
    )
    if (transform.scale <= 0f) return
    val viewportInRoot = backdrop.viewportOrigin
    val rootOffset = rootPosition - viewportInRoot
    val destinationLeft = transform.offset.x - rootOffset.x
    val destinationTop = transform.offset.y - rootOffset.y
    drawImage(
        image = backdrop.image,
        dstOffset = IntOffset(destinationLeft.roundToInt(), destinationTop.roundToInt()),
        dstSize = IntSize(
            (backdrop.sourceSize.width * transform.scale).roundToInt().coerceAtLeast(1),
            (backdrop.sourceSize.height * transform.scale).roundToInt().coerceAtLeast(1),
        ),
        colorFilter = backdrop.colorFilter,
        filterQuality = FilterQuality.Medium,
    )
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
    val filter = remember(settings.brightness, settings.saturation) { photoColorFilter(settings) }
    val fillImage = if (settings.zoom < 100) softenedImage(image, 16) else null
    val contentScale = remember(settings.zoom) { wallpaperContentScale(settings.zoom) }
    Box(modifier.clipToBounds()) {
        if (fillImage != null) {
            Image(
                bitmap = fillImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(x, y),
                alpha = 0.58f,
                colorFilter = filter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = contentScale,
            alignment = BiasAlignment(x, y),
            colorFilter = filter,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun wallpaperContentScale(zoom: Int): ContentScale = object : ContentScale {
    override fun computeScaleFactor(srcSize: androidx.compose.ui.geometry.Size, dstSize: androidx.compose.ui.geometry.Size): ScaleFactor {
        val coverScale = max(dstSize.width / srcSize.width, dstSize.height / srcSize.height)
        val scale = coverScale * zoom / 100f
        return ScaleFactor(scale, scale)
    }
}

// Older Android releases have no RenderEffect. Filter down in stages before bilinear enlargement.
@Composable
internal fun softenedImage(source: ImageBitmap, strength: Int): ImageBitmap {
    val image by produceState(source, source, strength) {
        delay(60)
        value = withContext(Dispatchers.Default) {
            val paint = Paint().apply { filterQuality = FilterQuality.Low }
            var current = source
            val target = (maxOf(source.width, source.height) / (1 + strength * 2)).coerceAtLeast(1)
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
