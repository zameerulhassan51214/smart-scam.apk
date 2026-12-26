package com.example.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import com.example.data.model.CropRectNormalized
import com.example.data.model.ImageQuality
import com.example.data.model.ScanFilter
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageProcessor {

    private const val ORIGINAL_MAX_LONGEST_SIDE = 3200
    private const val ORIGINAL_JPEG_QUALITY = 94

    fun copyAndNormalizeOriginal(
        context: Context,
        sourceUri: Uri,
        destFile: File
    ): Pair<Int, Int> {
        destFile.parentFile?.mkdirs()
        val exifOrientation = readExifOrientation(context, sourceUri)
        val bitmap = decodeSampledBitmapFromUri(context, sourceUri, ORIGINAL_MAX_LONGEST_SIDE)
            ?: throw IllegalStateException("Unable to decode image from $sourceUri")
        val oriented = applyExifOrientation(bitmap, exifOrientation)
        val finalBitmap = scaleDownIfNeeded(oriented, ORIGINAL_MAX_LONGEST_SIDE)
        if (finalBitmap !== oriented) oriented.recycle()
        if (oriented !== bitmap && !bitmap.isRecycled) bitmap.recycle()

        return try {
            saveJpeg(finalBitmap, destFile, ORIGINAL_JPEG_QUALITY)
            finalBitmap.width to finalBitmap.height
        } finally {
            finalBitmap.recycle()
        }
    }

    fun saveBitmapAsOriginal(bitmap: Bitmap, destFile: File): Pair<Int, Int> {
        destFile.parentFile?.mkdirs()
        val scaled = scaleDownIfNeeded(bitmap, ORIGINAL_MAX_LONGEST_SIDE)
        return try {
            saveJpeg(scaled, destFile, ORIGINAL_JPEG_QUALITY)
            scaled.width to scaled.height
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    fun renderProcessedImage(
        originalFile: File,
        destFile: File,
        filter: ScanFilter,
        rotationDegrees: Int,
        cropRect: CropRectNormalized,
        quality: ImageQuality
    ): Pair<Int, Int> {
        destFile.parentFile?.mkdirs()
        val decoded = decodeSampledBitmapFromFile(originalFile, quality.maxLongestSidePx)
            ?: throw IllegalStateException("Missing original image file: ${originalFile.absolutePath}")

        val rotated = rotateBitmap(decoded, rotationDegrees)
        if (rotated !== decoded) decoded.recycle()

        val cropped = cropBitmap(rotated, cropRect)
        if (cropped !== rotated) rotated.recycle()

        val scaled = scaleDownIfNeeded(cropped, quality.maxLongestSidePx)
        if (scaled !== cropped) cropped.recycle()

        val filtered = applyFilter(scaled, filter)
        if (filtered !== scaled) scaled.recycle()

        return try {
            saveJpeg(filtered, destFile, quality.jpegQuality)
            filtered.width to filtered.height
        } finally {
            filtered.recycle()
        }
    }

    fun renderFilterPreview(
        originalFile: File,
        filter: ScanFilter,
        rotationDegrees: Int,
        cropRect: CropRectNormalized,
        maxSidePx: Int = 220
    ): Bitmap? {
        val decoded = decodeSampledBitmapFromFile(originalFile, maxSidePx * 2) ?: return null
        val rotated = rotateBitmap(decoded, rotationDegrees)
        if (rotated !== decoded) decoded.recycle()

        val cropped = cropBitmap(rotated, cropRect)
        if (cropped !== rotated) rotated.recycle()

        val thumb = scaleDownIfNeeded(cropped, maxSidePx)
        if (thumb !== cropped) cropped.recycle()

        val filtered = applyFilter(thumb, filter)
        if (filtered !== thumb) thumb.recycle()
        return filtered
    }

    fun decodeDisplayBitmap(
        file: File,
        rotationDegrees: Int = 0,
        maxSidePx: Int = 1400
    ): Bitmap? {
        val decoded = decodeSampledBitmapFromFile(file, maxSidePx) ?: return null
        val rotated = rotateBitmap(decoded, rotationDegrees)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        return when (filter) {
            ScanFilter.ORIGINAL -> source
            ScanFilter.GRAYSCALE -> applyGrayscale(source)
            ScanFilter.COLOR -> applyColorEnhanced(source)
            ScanFilter.AUTOMATIC -> applyAutomaticDocumentEnhance(source)
            ScanFilter.BLACK_AND_WHITE -> applyAdaptiveBlackAndWhite(source)
        }
    }

    private fun applyGrayscale(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val satMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.25f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 12f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(contrastMatrix)
        paint.colorFilter = ColorMatrixColorFilter(satMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun applyColorEnhanced(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val satMatrix = ColorMatrix().apply { setSaturation(1.26f) }
        val contrast = 1.18f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 14f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(contrastMatrix)
        paint.colorFilter = ColorMatrixColorFilter(satMatrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    /**
     * Brightens uneven paper backgrounds while preserving ink clarity and subtle color accents.
     */
    private fun applyAutomaticDocumentEnhance(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val total = width * height
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        // Compute fast luminance histogram (downsampled for large images)
        val hist = IntArray(256)
        val step = if (total > 500_000) 4 else 1
        var sampled = 0
        var i = 0
        while (i < total) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
            hist[lum]++
            sampled++
            i += step
        }

        // Find 2nd and 90th percentile for clean white-paper stretching
        var acc = 0
        var low = 0
        val lowTarget = (sampled * 0.02f).roundToInt()
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= lowTarget) {
                low = v
                break
            }
        }
        acc = 0
        var high = 255
        val highTarget = (sampled * 0.88f).roundToInt()
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= highTarget) {
                high = v
                break
            }
        }

        val effectiveLow = low.coerceAtMost(95)
        val effectiveHigh = max(high, effectiveLow + 85).coerceAtMost(255)
        val scale = 255f / (effectiveHigh - effectiveLow).toFloat()

        // Lookup table with gentle S-curve boost
        val lut = IntArray(256) { v ->
            val norm = ((v - effectiveLow) * scale).coerceIn(0f, 255f) / 255f
            val lifted = if (norm > 0.72f) {
                0.72f + (norm - 0.72f) * 1.15f
            } else {
                norm * norm * 0.35f + norm * 0.65f
            }
            (lifted * 255f).roundToInt().coerceIn(0, 255)
        }

        for (idx in 0 until total) {
            val c = pixels[idx]
            val a = (c ushr 24) and 0xFF
            val r = lut[(c shr 16) and 0xFF]
            val g = lut[(c shr 8) and 0xFF]
            val b = lut[c and 0xFF]
            pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Integral-image adaptive thresholding (Bradley-Roth) so uneven desk shadows stay white.
     */
    private fun applyAdaptiveBlackAndWhite(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val total = width * height
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val gray = IntArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            gray[i] = (r * 77 + g * 150 + b * 29) shr 8
        }

        val integral = LongArray(total)
        for (y in 0 until height) {
            var rowSum = 0L
            val rowOffset = y * width
            for (x in 0 until width) {
                rowSum += gray[rowOffset + x]
                val above = if (y > 0) integral[rowOffset - width + x] else 0L
                integral[rowOffset + x] = above + rowSum
            }
        }

        val windowHalf = (max(width, height) / 28).coerceIn(10, 48)
        val sensitivity = 0.88f

        for (y in 0 until height) {
            val y1 = (y - windowHalf).coerceAtLeast(0)
            val y2 = (y + windowHalf).coerceAtMost(height - 1)
            val rowOffset = y * width
            for (x in 0 until width) {
                val x1 = (x - windowHalf).coerceAtLeast(0)
                val x2 = (x + windowHalf).coerceAtMost(width - 1)
                val count = (x2 - x1 + 1) * (y2 - y1 + 1)

                val sum = integral[y2 * width + x2] -
                    (if (y1 > 0) integral[(y1 - 1) * width + x2] else 0L) -
                    (if (x1 > 0) integral[y2 * width + (x1 - 1)] else 0L) +
                    (if (y1 > 0 && x1 > 0) integral[(y1 - 1) * width + (x1 - 1)] else 0L)

                val gVal = gray[rowOffset + x]
                val localMean = sum.toFloat() / count.toFloat()
                // Keep paper white, crisp ink black
                val out = if (gVal < localMean * sensitivity && gVal < 210) 0 else 255
                pixels[rowOffset + x] = (0xFF shl 24) or (out shl 16) or (out shl 8) or out
            }
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    private fun rotateBitmap(source: Bitmap, rotationDegrees: Int): Bitmap {
        val norm = ((rotationDegrees % 360) + 360) % 360
        if (norm == 0) return source
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun cropBitmap(source: Bitmap, cropRect: CropRectNormalized): Bitmap {
        val valid = cropRect.coerceValid()
        if (valid.isFull) return source
        val x = (valid.left * source.width).roundToInt().coerceIn(0, source.width - 1)
        val y = (valid.top * source.height).roundToInt().coerceIn(0, source.height - 1)
        val w = ((valid.right - valid.left) * source.width).roundToInt().coerceIn(1, source.width - x)
        val h = ((valid.bottom - valid.top) * source.height).roundToInt().coerceIn(1, source.height - y)
        return Bitmap.createBitmap(source, x, y, w, h)
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxLongestSide: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxLongestSide) return source
        val ratio = maxLongestSide.toFloat() / longest.toFloat()
        val newW = max(1, (source.width * ratio).roundToInt())
        val newH = max(1, (source.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun saveJpeg(bitmap: Bitmap, destFile: File, quality: Int) {
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 100), out)
        }
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxSidePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        }
    }

    private fun decodeSampledBitmapFromFile(file: File, maxSidePx: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    }

    private fun computeInSampleSize(width: Int, height: Int, reqMaxSide: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        if (longest > reqMaxSide) {
            val halfLongest = longest / 2
            while (halfLongest / inSampleSize >= reqMaxSide) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
