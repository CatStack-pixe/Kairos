package com.infinity.kairos.data

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.compressImage
import javax.imageio.ImageIO

internal actual suspend fun encodeBackground(bytes: ByteArray): ByteArray =
    FileKit.compressImage(bytes, quality = 90, maxWidth = MAX_BACKGROUND_EDGE, maxHeight = MAX_BACKGROUND_EDGE)

internal actual fun canDecodeBackground(bytes: ByteArray): Boolean = try {
    ImageIO.read(bytes.inputStream()) != null
} catch (_: Exception) {
    false
}
