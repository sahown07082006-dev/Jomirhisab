package com.rafi.jomi.ui.screens.cards

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Decodes a local card image file into a downsampled [ImageBitmap] off the main thread.
 */
@Composable
fun rememberCardThumbnail(path: String?, maxSizePx: Int = 256): ImageBitmap? {
    var bitmap by remember(path, maxSizePx) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(path, maxSizePx) {
        if (path.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            decodeSampledBitmap(path, maxSizePx)
        }
    }

    return bitmap
}

private fun decodeSampledBitmap(path: String, maxSizePx: Int): ImageBitmap? {
    val file = File(path)
    if (!file.exists()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var inSampleSize = 1
        while (width / inSampleSize > maxSizePx || height / inSampleSize > maxSizePx) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
