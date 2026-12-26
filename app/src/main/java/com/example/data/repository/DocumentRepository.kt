package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.DocumentDao
import com.example.data.local.DocumentEntity
import com.example.data.local.PageEntity
import com.example.data.model.CropRectNormalized
import com.example.data.model.ImageQuality
import com.example.data.model.PdfPageSize
import com.example.data.model.ScanFilter
import com.example.data.settings.SettingsRepository
import com.example.imaging.ImageProcessor
import com.example.imaging.PdfService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class DocumentRepository(
    private val context: Context,
    private val dao: DocumentDao,
    private val settingsRepository: SettingsRepository
) {

    private val scansRootDir: File
        get() = File(context.filesDir, "scans").apply { mkdirs() }

    val allDocuments: Flow<List<DocumentEntity>> = dao.observeAllDocuments()

    fun observeDocument(documentId: Long): Flow<DocumentEntity?> = dao.observeDocument(documentId)

    fun observePages(documentId: Long): Flow<List<PageEntity>> = dao.observePages(documentId)

    suspend fun getPagesSync(documentId: Long): List<PageEntity> = withContext(Dispatchers.IO) {
        dao.getPagesSync(documentId)
    }

    suspend fun createDocumentFromImageUris(
        imageUris: List<Uri>,
        customName: String? = null
    ): Long = withContext(Dispatchers.IO) {
        require(imageUris.isNotEmpty()) { "No images selected" }
        val settings = settingsRepository.getCurrentSettings()
        val effectiveQuality = if (settings.isProUnlocked || !settings.imageQuality.requiresPro) {
            settings.imageQuality
        } else {
            ImageQuality.MEDIUM
        }
        val effectiveFilter = if (settings.isProUnlocked || !settings.defaultFilter.requiresPro) {
            settings.defaultFilter
        } else {
            ScanFilter.AUTOMATIC
        }
        val now = System.currentTimeMillis()
        val docName = customName ?: generateDefaultDocName(now)
        val docId = dao.insertDocument(
            DocumentEntity(name = docName, createdAt = now, updatedAt = now)
        )
        val docDir = getDocumentDir(docId)
        val newPages = mutableListOf<PageEntity>()

        imageUris.forEachIndexed { idx, uri ->
            val token = "${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
            val origFile = File(docDir, "orig_$token.jpg")
            val procFile = File(docDir, "proc_$token.jpg")

            ImageProcessor.copyAndNormalizeOriginal(context, uri, origFile)
            val (w, h) = ImageProcessor.renderProcessedImage(
                originalFile = origFile,
                destFile = procFile,
                filter = effectiveFilter,
                rotationDegrees = 0,
                cropRect = CropRectNormalized(),
                quality = effectiveQuality
            )
            newPages.add(
                PageEntity(
                    documentId = docId,
                    orderIndex = idx,
                    originalImagePath = origFile.absolutePath,
                    processedImagePath = procFile.absolutePath,
                    filter = effectiveFilter.name,
                    rotationDegrees = 0,
                    width = w,
                    height = h,
                    createdAt = now
                )
            )
        }
        dao.insertPages(newPages)
        syncDocumentSummary(docId)
        docId
    }

    suspend fun addImageUrisToDocument(
        documentId: Long,
        imageUris: List<Uri>
    ): Int = withContext(Dispatchers.IO) {
        if (imageUris.isEmpty()) return@withContext 0
        val settings = settingsRepository.getCurrentSettings()
        val effectiveQuality = resolveQuality(settings.imageQuality, settings.isProUnlocked)
        val effectiveFilter = resolveFilter(settings.defaultFilter, settings.isProUnlocked)
        val existing = dao.getPagesSync(documentId)
        val startIndex = existing.size
        val docDir = getDocumentDir(documentId)
        val now = System.currentTimeMillis()
        val newPages = mutableListOf<PageEntity>()

        imageUris.forEachIndexed { idx, uri ->
            val token = "${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
            val origFile = File(docDir, "orig_$token.jpg")
            val procFile = File(docDir, "proc_$token.jpg")

            ImageProcessor.copyAndNormalizeOriginal(context, uri, origFile)
            val (w, h) = ImageProcessor.renderProcessedImage(
                originalFile = origFile,
                destFile = procFile,
                filter = effectiveFilter,
                rotationDegrees = 0,
                cropRect = CropRectNormalized(),
                quality = effectiveQuality
            )
            newPages.add(
                PageEntity(
                    documentId = documentId,
                    orderIndex = startIndex + idx,
                    originalImagePath = origFile.absolutePath,
                    processedImagePath = procFile.absolutePath,
                    filter = effectiveFilter.name,
                    rotationDegrees = 0,
                    width = w,
                    height = h,
                    createdAt = now
                )
            )
        }
        dao.insertPages(newPages)
        syncDocumentSummary(documentId)
        newPages.size
    }

    suspend fun createDocumentFromPdfUri(
        pdfUri: Uri,
        displayName: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getCurrentSettings()
        val now = System.currentTimeMillis()
        val cleanName = displayName?.removeSuffix(".pdf")?.removeSuffix(".PDF")?.trim()
            ?.takeIf { it.isNotEmpty() } ?: generateDefaultDocName(now, prefix = "PDF Import")
        val docId = dao.insertDocument(
            DocumentEntity(name = cleanName, createdAt = now, updatedAt = now)
        )
        try {
            val effectiveFilter = resolveFilter(settings.defaultFilter, settings.isProUnlocked)
            val effectiveQuality = resolveQuality(settings.imageQuality, settings.isProUnlocked)
            val count = addPdfUriInternal(docId, pdfUri, startIndex = 0, effectiveFilter, effectiveQuality)
            if (count == 0) {
                dao.deleteDocumentById(docId)
                getDocumentDir(docId).deleteRecursively()
                throw IllegalStateException("PDF contains no pages")
            }
            syncDocumentSummary(docId)
            docId
        } catch (e: Exception) {
            dao.deleteDocumentById(docId)
            getDocumentDir(docId).deleteRecursively()
            throw e
        }
    }

    suspend fun addPdfUriToDocument(documentId: Long, pdfUri: Uri): Int = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getCurrentSettings()
        val effectiveFilter = resolveFilter(settings.defaultFilter, settings.isProUnlocked)
        val effectiveQuality = resolveQuality(settings.imageQuality, settings.isProUnlocked)
        val startIndex = dao.getPagesSync(documentId).size
        val count = addPdfUriInternal(documentId, pdfUri, startIndex, effectiveFilter, effectiveQuality)
        syncDocumentSummary(documentId)
        count
    }

    private suspend fun addPdfUriInternal(
        documentId: Long,
        pdfUri: Uri,
        startIndex: Int,
        defaultFilter: ScanFilter,
        quality: ImageQuality
    ): Int {
        val docDir = getDocumentDir(documentId)
        val now = System.currentTimeMillis()
        val pagesToInsert = mutableListOf<PageEntity>()

        val renderedCount = PdfService.renderPdfPages(context, pdfUri) { pageIndex, bitmap ->
            val token = "${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
            val origFile = File(docDir, "orig_$token.jpg")
            val procFile = File(docDir, "proc_$token.jpg")

            ImageProcessor.saveBitmapAsOriginal(bitmap, origFile)
            // Keep imported PDF pages crisp in Original by default unless user explicitly changes filter later
            val (w, h) = ImageProcessor.renderProcessedImage(
                originalFile = origFile,
                destFile = procFile,
                filter = defaultFilter,
                rotationDegrees = 0,
                cropRect = CropRectNormalized(),
                quality = quality
            )
            pagesToInsert.add(
                PageEntity(
                    documentId = documentId,
                    orderIndex = startIndex + pageIndex,
                    originalImagePath = origFile.absolutePath,
                    processedImagePath = procFile.absolutePath,
                    filter = defaultFilter.name,
                    rotationDegrees = 0,
                    width = w,
                    height = h,
                    createdAt = now
                )
            )
        }
        if (pagesToInsert.isNotEmpty()) {
            dao.insertPages(pagesToInsert)
        }
        return renderedCount
    }

    suspend fun replacePageWithUri(
        pageId: Long,
        newImageUri: Uri
    ) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        val settings = settingsRepository.getCurrentSettings()
        val effectiveQuality = resolveQuality(settings.imageQuality, settings.isProUnlocked)
        val effectiveFilter = resolveFilter(settings.defaultFilter, settings.isProUnlocked)
        val docDir = getDocumentDir(page.documentId)
        val token = "${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
        val newOrig = File(docDir, "orig_$token.jpg")
        val newProc = File(docDir, "proc_$token.jpg")

        ImageProcessor.copyAndNormalizeOriginal(context, newImageUri, newOrig)
        val (w, h) = ImageProcessor.renderProcessedImage(
            originalFile = newOrig,
            destFile = newProc,
            filter = effectiveFilter,
            rotationDegrees = 0,
            cropRect = CropRectNormalized(),
            quality = effectiveQuality
        )

        val oldOrig = File(page.originalImagePath)
        val oldProc = File(page.processedImagePath)

        dao.updatePage(
            page.copy(
                originalImagePath = newOrig.absolutePath,
                processedImagePath = newProc.absolutePath,
                filter = effectiveFilter.name,
                rotationDegrees = 0,
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f,
                width = w,
                height = h
            )
        )
        oldOrig.delete()
        oldProc.delete()
        syncDocumentSummary(page.documentId)
    }

    suspend fun rotatePage(pageId: Long, deltaDegrees: Int) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        val newRotation = ((page.rotationDegrees + deltaDegrees) % 360 + 360) % 360
        // Reset crop rect when rotating 90 deg increments so normalized rect never misaligns visually
        val resetCrop = CropRectNormalized()
        reprocessPage(page, page.scanFilter, newRotation, resetCrop)
    }

    suspend fun applyFilterToPage(pageId: Long, filter: ScanFilter) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        reprocessPage(page, filter, page.rotationDegrees, page.cropRect)
    }

    suspend fun applyFilterToAllPages(documentId: Long, filter: ScanFilter) = withContext(Dispatchers.IO) {
        val pages = dao.getPagesSync(documentId)
        val settings = settingsRepository.getCurrentSettings()
        val effectiveQuality = resolveQuality(settings.imageQuality, settings.isProUnlocked)
        val effectiveFilter = resolveFilter(filter, settings.isProUnlocked)
        pages.forEach { page ->
            reprocessPage(page, effectiveFilter, page.rotationDegrees, page.cropRect, effectiveQuality)
        }
    }

    suspend fun cropPage(pageId: Long, cropRect: CropRectNormalized) = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext
        reprocessPage(page, page.scanFilter, page.rotationDegrees, cropRect.coerceValid())
    }

    private suspend fun reprocessPage(
        page: PageEntity,
        filter: ScanFilter,
        rotationDegrees: Int,
        cropRect: CropRectNormalized,
        overrideQuality: ImageQuality? = null
    ) {
        val settings = settingsRepository.getCurrentSettings()
        val quality = overrideQuality ?: resolveQuality(settings.imageQuality, settings.isProUnlocked)
        val effectiveFilter = resolveFilter(filter, settings.isProUnlocked)
        val docDir = getDocumentDir(page.documentId)
        val token = "${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
        val newProc = File(docDir, "proc_$token.jpg")
        val origFile = File(page.originalImagePath)
        val (w, h) = ImageProcessor.renderProcessedImage(
            originalFile = origFile,
            destFile = newProc,
            filter = effectiveFilter,
            rotationDegrees = rotationDegrees,
            cropRect = cropRect,
            quality = quality
        )
        val oldProc = File(page.processedImagePath)
        dao.updatePage(
            page.copy(
                processedImagePath = newProc.absolutePath,
                filter = effectiveFilter.name,
                rotationDegrees = rotationDegrees,
                cropLeft = cropRect.left,
                cropTop = cropRect.top,
                cropRight = cropRect.right,
                cropBottom = cropRect.bottom,
                width = w,
                height = h
            )
        )
        if (oldProc.absolutePath != newProc.absolutePath) {
            oldProc.delete()
        }
        syncDocumentSummary(page.documentId)
    }

    suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>) = withContext(Dispatchers.IO) {
        val currentPages = dao.getPagesSync(documentId).associateBy { it.id }
        val updated = orderedPageIds.mapIndexedNotNull { index, id ->
            currentPages[id]?.copy(orderIndex = index)
        }
        if (updated.isNotEmpty()) {
            dao.updatePages(updated)
            syncDocumentSummary(documentId)
        }
    }

    suspend fun deletePage(pageId: Long): Boolean = withContext(Dispatchers.IO) {
        val page = dao.getPageById(pageId) ?: return@withContext false
        val docId = page.documentId
        val remainingBefore = dao.getPagesSync(docId)
        if (remainingBefore.size <= 1) {
            deleteDocument(docId)
            return@withContext true // Entire document deleted
        }
        dao.deletePageById(pageId)
        File(page.originalImagePath).delete()
        File(page.processedImagePath).delete()

        val remaining = dao.getPagesSync(docId).mapIndexed { index, p ->
            p.copy(orderIndex = index)
        }
        dao.updatePages(remaining)
        syncDocumentSummary(docId)
        false
    }

    suspend fun renameDocument(documentId: Long, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().ifEmpty { return@withContext }
        dao.renameDocument(documentId, clean, System.currentTimeMillis())
    }

    suspend fun deleteDocument(documentId: Long) = withContext(Dispatchers.IO) {
        dao.deleteDocumentById(documentId)
        getDocumentDir(documentId).deleteRecursively()
    }

    suspend fun exportDocumentToPdfFile(
        documentId: Long,
        pageSize: PdfPageSize,
        onlyPageId: Long? = null
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        val doc = dao.getDocumentById(documentId)
            ?: throw IllegalStateException("Document not found")
        val settings = settingsRepository.getCurrentSettings()
        val allPages = dao.getPagesSync(documentId)
        val pages = if (onlyPageId != null) allPages.filter { it.id == onlyPageId } else allPages
        val exportDir = PdfService.getExportDir(context)
        val fileName = "${PdfService.sanitizeFileName(doc.name)}.pdf"
        val outFile = File(exportDir, fileName)
        PdfService.exportToPdf(
            outputFile = outFile,
            pages = pages,
            pageSize = pageSize,
            includeFooterBranding = !settings.isProUnlocked
        )
        outFile to doc.name
    }

    suspend fun exportDocumentToJpegFiles(
        documentId: Long,
        onlyPageId: Long? = null
    ): Pair<List<File>, String> = withContext(Dispatchers.IO) {
        val doc = dao.getDocumentById(documentId)
            ?: throw IllegalStateException("Document not found")
        val allPages = dao.getPagesSync(documentId)
        val pages = if (onlyPageId != null) allPages.filter { it.id == onlyPageId } else allPages
        val exportDir = PdfService.getExportDir(context)
        val baseName = PdfService.sanitizeFileName(doc.name)
        val exported = pages.mapIndexedNotNull { idx, page ->
            val src = File(page.processedImagePath)
            if (!src.exists()) return@mapIndexedNotNull null
            val destName = if (pages.size == 1) "$baseName.jpg" else "${baseName}_page_${idx + 1}.jpg"
            val dest = File(exportDir, destName)
            src.copyTo(dest, overwrite = true)
            dest
        }
        if (exported.isEmpty()) throw IllegalStateException("No pages available to export")
        exported to doc.name
    }

    suspend fun calculateStorageBytes(): Long = withContext(Dispatchers.IO) {
        scansRootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearExportCache() = withContext(Dispatchers.IO) {
        PdfService.getExportDir(context).deleteRecursively()
        PdfService.getExportDir(context).mkdirs()
    }

    private suspend fun syncDocumentSummary(documentId: Long) {
        val pages = dao.getPagesSync(documentId)
        dao.updateDocumentSummary(
            documentId = documentId,
            pageCount = pages.size,
            thumbnailPath = pages.firstOrNull()?.processedImagePath,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun getDocumentDir(documentId: Long): File {
        return File(scansRootDir, "doc_$documentId").apply { mkdirs() }
    }

    private fun resolveQuality(quality: ImageQuality, isPro: Boolean): ImageQuality =
        if (isPro || !quality.requiresPro) quality else ImageQuality.MEDIUM

    private fun resolveFilter(filter: ScanFilter, isPro: Boolean): ScanFilter =
        if (isPro || !filter.requiresPro) filter else ScanFilter.AUTOMATIC

    private fun generateDefaultDocName(timestamp: Long, prefix: String = "Scan"): String {
        val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
        return "$prefix ${formatter.format(Date(timestamp))}"
    }
}
