package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageHelper {

    fun savePickedImage(
        context: Context,
        sourceUri: Uri,
        subfolder: String,
        maxDimensionPx: Int = 640
    ): String? {
        return runCatching {
            val targetDir = File(context.filesDir, subfolder).apply { mkdirs() }
            val destFile = File(targetDir, "img_${UUID.randomUUID()}.jpg")

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOptions)
            }

            val rawMax = maxOf(boundsOptions.outWidth, boundsOptions.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (rawMax / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return null

            val scaled = scaleBitmapDown(decoded, maxDimensionPx)
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled.recycle()
            destFile.absolutePath
        }.getOrNull()
    }

    fun decodeLogoBitmap(path: String?, maxDimensionPx: Int = 180): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val scaled = scaleBitmapDown(decoded, maxDimensionPx)
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled
        }.getOrNull()
    }

    fun deleteImageFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val maxSide = maxOf(w, h)
        if (maxSide <= maxDimensionPx || maxSide <= 0) return bitmap
        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
