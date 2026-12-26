package com.example.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.local.PageEntity
import com.example.data.model.CropRectNormalized
import com.example.data.model.ExportFormat
import com.example.data.model.PdfPageSize
import com.example.data.model.ScanFilter
import com.example.data.model.ScannerSettings
import com.example.data.repository.DocumentRepository
import com.example.data.settings.SettingsRepository
import com.example.imaging.ImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DocumentEditorUiState(
    val document: DocumentEntity? = null,
    val pages: List<PageEntity> = emptyList(),
    val settings: ScannerSettings = ScannerSettings(),
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val filterPreviews: Map<ScanFilter, Bitmap> = emptyMap(),
    val isLoadingPreviews: Boolean = false
)

sealed interface EditorEvent {
    data object DocumentDeleted : EditorEvent
    data class ShareFiles(
        val format: ExportFormat,
        val files: List<File>,
        val title: String
    ) : EditorEvent
    data class RequestSaveFile(
        val sourceFile: File,
        val suggestedName: String,
        val mimeType: String
    ) : EditorEvent
    data class ShowMessage(val message: String, val isError: Boolean = false) : EditorEvent
    data class ScrollToPage(val index: Int) : EditorEvent
}

class DocumentEditorViewModel(
    private val documentId: Long,
    private val repository: DocumentRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _busyState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    private val _filterPreviews = MutableStateFlow<Map<ScanFilter, Bitmap>>(emptyMap())
    private val _isLoadingPreviews = MutableStateFlow(false)

    val uiState: StateFlow<DocumentEditorUiState> = combine(
        repository.observeDocument(documentId),
        repository.observePages(documentId),
        settingsRepository.settingsFlow,
        _busyState,
        combine(_filterPreviews, _isLoadingPreviews) { p, loading -> p to loading }
    ) { doc, pages, settings, busy, previewPair ->
        DocumentEditorUiState(
            document = doc,
            pages = pages,
            settings = settings,
            isBusy = busy.first,
            busyMessage = busy.second,
            filterPreviews = previewPair.first,
            isLoadingPreviews = previewPair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DocumentEditorUiState()
    )

    private val _events = MutableSharedFlow<EditorEvent>()
    val events = _events.asSharedFlow()

    private var pendingSaveSourceFile: File? = null

    fun renameDocument(newName: String) {
        viewModelScope.launch {
            repository.renameDocument(documentId, newName)
            _events.emit(EditorEvent.ShowMessage("Renamed document"))
        }
    }

    fun deleteDocument() {
        viewModelScope.launch {
            repository.deleteDocument(documentId)
            _events.emit(EditorEvent.DocumentDeleted)
        }
    }

    fun addImages(uris: List<Uri>, sourceLabel: String = "Adding pages...") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val previousCount = uiState.value.pages.size
            _busyState.value = true to sourceLabel
            try {
                val added = repository.addImageUrisToDocument(documentId, uris)
                if (added > 0) {
                    _events.emit(EditorEvent.ScrollToPage(previousCount))
                    _events.emit(
                        EditorEvent.ShowMessage(
                            if (added == 1) "Added 1 page" else "Added $added pages"
                        )
                    )
                }
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to add pages", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun addPdf(uri: Uri) {
        viewModelScope.launch {
            val previousCount = uiState.value.pages.size
            _busyState.value = true to "Importing PDF pages..."
            try {
                val added = repository.addPdfUriToDocument(documentId, uri)
                if (added > 0) {
                    _events.emit(EditorEvent.ScrollToPage(previousCount))
                    _events.emit(
                        EditorEvent.ShowMessage(
                            if (added == 1) "Imported 1 PDF page" else "Imported $added PDF pages"
                        )
                    )
                }
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to import PDF", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun retakePage(pageId: Long, newUri: Uri) {
        viewModelScope.launch {
            _busyState.value = true to "Replacing page..."
            try {
                repository.replacePageWithUri(pageId, newUri)
                _events.emit(EditorEvent.ShowMessage("Page updated"))
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to replace page", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun rotatePage(pageId: Long, deltaDegrees: Int) {
        viewModelScope.launch {
            _busyState.value = true to "Rotating page..."
            try {
                repository.rotatePage(pageId, deltaDegrees)
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to rotate page", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun loadFilterPreviews(page: PageEntity) {
        viewModelScope.launch {
            _isLoadingPreviews.value = true
            _filterPreviews.value = emptyMap()
            val previews = withContext(Dispatchers.Default) {
                val orig = File(page.originalImagePath)
                buildMap {
                    ScanFilter.entries.forEach { filter ->
                        ImageProcessor.renderFilterPreview(
                            originalFile = orig,
                            filter = filter,
                            rotationDegrees = page.rotationDegrees,
                            cropRect = page.cropRect,
                            maxSidePx = 220
                        )?.let { bmp -> put(filter, bmp) }
                    }
                }
            }
            _filterPreviews.value = previews
            _isLoadingPreviews.value = false
        }
    }

    fun clearFilterPreviews() {
        _filterPreviews.value = emptyMap()
        _isLoadingPreviews.value = false
    }

    fun applyFilter(pageId: Long, filter: ScanFilter) {
        viewModelScope.launch {
            _busyState.value = true to "Applying ${filter.displayName}..."
            try {
                repository.applyFilterToPage(pageId, filter)
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to apply filter", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun applyFilterToAll(filter: ScanFilter) {
        viewModelScope.launch {
            _busyState.value = true to "Applying ${filter.displayName} to all pages..."
            try {
                repository.applyFilterToAllPages(documentId, filter)
                _events.emit(EditorEvent.ShowMessage("${filter.displayName} applied to all pages"))
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to apply filter", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun applyCrop(pageId: Long, cropRect: CropRectNormalized) {
        viewModelScope.launch {
            _busyState.value = true to "Cropping page..."
            try {
                repository.cropPage(pageId, cropRect)
                _events.emit(EditorEvent.ShowMessage("Crop applied"))
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to crop page", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun reorderPages(orderedPageIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderPages(documentId, orderedPageIds)
            _events.emit(EditorEvent.ShowMessage("Pages reordered"))
        }
    }

    fun deletePage(pageId: Long) {
        viewModelScope.launch {
            val docDeleted = repository.deletePage(pageId)
            if (docDeleted) {
                _events.emit(EditorEvent.DocumentDeleted)
            } else {
                _events.emit(EditorEvent.ShowMessage("Page deleted"))
            }
        }
    }

    fun exportAndShare(
        format: ExportFormat,
        pageSize: PdfPageSize,
        onlyPageId: Long?
    ) {
        viewModelScope.launch {
            _busyState.value = true to "Generating ${format.extension.uppercase()}..."
            try {
                when (format) {
                    ExportFormat.PDF -> {
                        val (file, title) = repository.exportDocumentToPdfFile(
                            documentId = documentId,
                            pageSize = pageSize,
                            onlyPageId = onlyPageId
                        )
                        _events.emit(EditorEvent.ShareFiles(ExportFormat.PDF, listOf(file), title))
                    }
                    ExportFormat.JPEG -> {
                        val (files, title) = repository.exportDocumentToJpegFiles(
                            documentId = documentId,
                            onlyPageId = onlyPageId
                        )
                        _events.emit(EditorEvent.ShareFiles(ExportFormat.JPEG, files, title))
                    }
                }
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Export failed", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun prepareSaveToDevice(
        format: ExportFormat,
        pageSize: PdfPageSize,
        onlyPageId: Long?
    ) {
        viewModelScope.launch {
            _busyState.value = true to "Preparing file..."
            try {
                when (format) {
                    ExportFormat.PDF -> {
                        val (file, _) = repository.exportDocumentToPdfFile(
                            documentId = documentId,
                            pageSize = pageSize,
                            onlyPageId = onlyPageId
                        )
                        pendingSaveSourceFile = file
                        _events.emit(
                            EditorEvent.RequestSaveFile(file, file.name, "application/pdf")
                        )
                    }
                    ExportFormat.JPEG -> {
                        val (files, _) = repository.exportDocumentToJpegFiles(
                            documentId = documentId,
                            onlyPageId = onlyPageId
                        )
                        val file = files.first()
                        pendingSaveSourceFile = file
                        _events.emit(
                            EditorEvent.RequestSaveFile(file, file.name, "image/jpeg")
                        )
                    }
                }
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to prepare file", isError = true)
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun writePendingSaveToUri(context: Context, destinationUri: Uri) {
        val source = pendingSaveSourceFile ?: return
        viewModelScope.launch {
            _busyState.value = true to "Saving to device..."
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("Cannot write to selected location")
                }
                _events.emit(EditorEvent.ShowMessage("Saved successfully"))
            } catch (e: Exception) {
                _events.emit(
                    EditorEvent.ShowMessage(e.message ?: "Failed to save file", isError = true)
                )
            } finally {
                pendingSaveSourceFile = null
                _busyState.value = false to null
            }
        }
    }

    fun reportError(message: String) {
        viewModelScope.launch {
            _events.emit(EditorEvent.ShowMessage(message, isError = true))
        }
    }

    class Factory(
        private val documentId: Long,
        private val repository: DocumentRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DocumentEditorViewModel(documentId, repository, settingsRepository) as T
        }
    }
}
