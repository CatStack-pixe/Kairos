package com.infinity.kairos.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

internal actual suspend fun encodeBackground(bytes: ByteArray): ByteArray {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    options.inSampleSize = backgroundSampleSize(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    val transform = orientationMatrix(bytes)
    val source = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
    try {
        val bitmap = Bitmap.createBitmap(source, 0, 0, source.width, source.height, transform, true)
        try {
            val output = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
            return output.toByteArray()
        } finally {
            if (bitmap !== source) bitmap.recycle()
        }
    } finally {
        source.recycle()
    }
}

internal actual fun canDecodeBackground(bytes: ByteArray): Boolean {
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
    bitmap.recycle()
    return true
}

private fun orientationMatrix(bytes: ByteArray): Matrix {
    val orientation = runCatching {
        ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    return Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                setRotate(90f)
                postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                setRotate(-90f)
                postScale(-1f, 1f)
            }
        }
    }
}
