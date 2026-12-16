package com.infinity.kairos.data

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.source
import kotlinx.io.buffered
import kotlinx.io.readByteArray

internal const val MAX_BACKGROUND_EDGE = 2048
private const val MAX_SOURCE_BYTES = 32L * 1024 * 1024

internal suspend fun prepareBackground(file: PlatformFile): ByteArray {
    // Some content providers report no file size. Enforce the limit on the stream instead.
    val bytes = file.source().buffered().use { stream ->
        require(!stream.request(MAX_SOURCE_BYTES + 1))
        stream.readByteArray()
    }
    return encodeBackground(bytes)
}

internal expect suspend fun encodeBackground(bytes: ByteArray): ByteArray

internal expect fun canDecodeBackground(bytes: ByteArray): Boolean

internal fun backgroundSampleSize(width: Int, height: Int): Int {
    require(width > 0 && height > 0)
    var sample = 1
    val edge = maxOf(width, height)
    while (edge > MAX_BACKGROUND_EDGE.toLong() * sample) sample *= 2
    return sample
}

// Check dimensions before decoding a JPEG from a backup. A small file can expand to a huge bitmap.
internal fun isValidBackground(bytes: ByteArray): Boolean {
    fun byte(index: Int) = bytes[index].toInt() and 0xff
    fun word(index: Int) = (byte(index) shl 8) or byte(index + 1)

    if (bytes.size !in 4..MAX_BACKGROUND_BYTES || word(0) != 0xffd8 || word(bytes.size - 2) != 0xffd9) return false
    var offset = 2
    while (offset + 4 <= bytes.size && byte(offset) == 0xff) {
        val marker = byte(offset + 1)
        offset += 2
        val length = word(offset)
        if (length < 2 || offset + length > bytes.size) return false
        when (marker) {
            0xc0, 0xc1, 0xc2 -> return length >= 8 &&
                word(offset + 3) in 1..MAX_BACKGROUND_EDGE && word(offset + 5) in 1..MAX_BACKGROUND_EDGE
            0xda, 0xd9 -> return false
        }
        offset += length
    }
    return false
}
