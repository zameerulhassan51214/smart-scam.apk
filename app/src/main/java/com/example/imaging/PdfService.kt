package com.example.imaging

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.PageEntity
import com.example.data.model.PdfPageSize
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PdfService {

    private const val PDF_IMPORT_TARGET_SIDE = 2000
    private const val PDF_EXPORT_MAX_SIDE = 2400

    /**
     * Renders every page of an imported PDF file offline into crisp white-backed Bitmaps.
     */
    fun renderPdfPages(
        context: Context,
        pdfUri: Uri,
        onPageRendered: (pageIndex: Int, bitmap: Bitmap) -> Unit
    ): Int {
        val descriptor = context.contentResolver.openFileDescriptor(pdfUri, "r")
            ?: throw IllegalStateException("Unable to open PDF file.")

        return descriptor.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                if (count == 0) throw IllegalStateException("The selected PDF has no pages.")
                for (index in 0 until count) {
                    renderer.openPage(index).use { page ->
                        val longest = max(page.width, page.height).coerceAtLeast(1)
                        val scale = (PDF_IMPORT_TARGET_SIDE.toFloat() / longest.toFloat()).coerceIn(1.0f, 3.5f)
                        val targetW = max(1, (page.width * scale).roundToInt())
                        val targetH = max(1, (page.height * scale).roundToInt())
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        try {
                            onPageRendered(index, bitmap)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
                count
            }
        }
    }

    /**
     * Generates a multi-page PDF document with aspect-fit centering and zero stretching.
     */
    fun exportToPdf(
        outputFile: File,
        pages: List<PageEntity>,
        pageSize: PdfPageSize,
        includeFooterBranding: Boolean = true
    ): File {
        require(pages.isNotEmpty()) { "Cannot export an empty document." }
        outputFile.parentFile?.mkdirs()

        val pdfDocument = PdfDocument()
        try {
            val footerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(120, 134, 140)
                textSize = 8.5f
                textAlign = android.graphics.Paint.Align.CENTER
            }

            pages.forEachIndexed { index, pageEntity ->
                val imgFile = File(pageEntity.processedImagePath)
                if (!imgFile.exists()) return@forEachIndexed

                val bitmap = decodeForExport(imgFile) ?: return@forEachIndexed
                try {
                    val imgW = bitmap.width.toFloat()
                    val imgH = bitmap.height.toFloat()
                    val isLandscape = imgW > imgH

                    val (pdfW, pdfH) = when (pageSize) {
                        PdfPageSize.FIT_TO_IMAGE -> {
                            // Keep native image aspect ratio at clean PDF point scale (~595pt base width/height)
                            val base = 595f
                            if (isLandscape) {
                                val ratio = imgW / imgH
                                (base * ratio).roundToInt() to base.roundToInt()
                            } else {
                                val ratio = imgH / imgW
                                base.roundToInt() to (base * ratio).roundToInt()
                            }
                        }
                        PdfPageSize.A4, PdfPageSize.LETTER -> {
                            val shortSide = pageSize.widthPt ?: 595
                            val longSide = pageSize.heightPt ?: 842
                            if (isLandscape) longSide to shortSide else shortSide to longSide
                        }
                    }

                    val pageInfo = PdfDocument.PageInfo.Builder(pdfW, pdfH, index + 1).create()
                    val pdfPage = pdfDocument.startPage(pageInfo)
                    val canvas = pdfPage.canvas
                    canvas.drawColor(Color.WHITE)

                    val footerReservedHeight = if (includeFooterBranding) 22f else 0f
                    val destRect = computeAspectFitRect(
                        srcWidth = imgW,
                        srcHeight = imgH,
                        dstWidth = pdfW.toFloat(),
                        dstHeight = (pdfH - footerReservedHeight).coerceAtLeast(1f)
                    )
                    canvas.drawBitmap(bitmap, null, destRect, null)

                    if (includeFooterBranding) {
                        canvas.drawText(
                            "Scanned with Smart Scan",
                            pdfW / 2f,
                            pdfH - 8f,
                            footerPaint
                        )
                    }

                    pdfDocument.finishPage(pdfPage)
                } finally {
                    bitmap.recycle()
                }
            }

            FileOutputStream(outputFile).use { stream ->
                pdfDocument.writeTo(stream)
            }
        } finally {
            pdfDocument.close()
        }
        return outputFile
    }

    /**
     * Computes an aspect-preserving destination rect centered inside the PDF page (zero stretching).
     */
    private fun computeAspectFitRect(
        srcWidth: Float,
        srcHeight: Float,
        dstWidth: Float,
        dstHeight: Float
    ): RectF {
        val scale = min(dstWidth / srcWidth, dstHeight / srcHeight)
        val drawnW = srcWidth * scale
        val drawnH = srcHeight * scale
        val left = (dstWidth - drawnW) / 2f
        val top = (dstHeight - drawnH) / 2f
        return RectF(left, top, left + drawnW, top + drawnH)
    }

    private fun decodeForExport(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest / sample > PDF_EXPORT_MAX_SIDE) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun getExportDir(context: Context): File {
        return File(context.cacheDir, "exports").apply { mkdirs() }
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name.trim()
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_', '.')
        return cleaned.ifEmpty { "SmartScan" }
    }

    fun buildSharePdfIntent(context: Context, pdfFile: File, title: String): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildShareJpegsIntent(context: Context, jpegFiles: List<File>, title: String): Intent {
        val uris = ArrayList<Uri>(
            jpegFiles.map { file ->
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        )
        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/jpeg"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
