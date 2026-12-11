package com.readqurantoday.quran.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream

// The server keeps none over 350 KB; a phone screenshot at this size reads clearly well under it
private const val LONG_SIDE = 1280
private const val MOST_BYTES = 340 * 1024

/** A picked picture as a JPEG small enough to send, or null when it cannot be read. Blocking: run off the main thread. */
fun shrinkShot(context: Context, uri: Uri, longSide: Int = LONG_SIDE): ByteArray? = try {
    picture(context, uri, longSide)?.let { bitmap ->
        var quality = 80
        var bytes: ByteArray
        do {
            bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
            quality -= 10
        } while (bytes.size > MOST_BYTES && quality >= 40)
        bitmap.recycle()
        bytes.takeIf { it.size <= MOST_BYTES }
    }
} catch (_: Exception) {
    null
}

/** The picture at [uri], no longer than [longSide] on its long side. */
fun picture(context: Context, uri: Uri, longSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val long = maxOf(bounds.outWidth, bounds.outHeight)
    if (long <= 0) return null
    // Decoded at a power of two near the size wanted, so a huge photo never sits whole in memory
    var sample = 1
    while (long / (sample * 2) >= longSide) sample *= 2
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val ratio = longSide.toFloat() / maxOf(decoded.width, decoded.height)
    if (ratio >= 1f) return decoded
    return decoded.scale((decoded.width * ratio).toInt(), (decoded.height * ratio).toInt()).also {
        if (it !== decoded) decoded.recycle()
    }
}
