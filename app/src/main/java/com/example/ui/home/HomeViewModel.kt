package com.example.ui.home

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.DocumentSortOrder
import com.example.data.model.ExportFormat
import com.example.data.model.ScannerSettings
import com.example.data.repository.DocumentRepository
import com.example.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class HomeUiState(
    val documents: List<DocumentEntity> = emptyList(),
    val totalDocumentCount: Int = 0,
    val totalPageCount: Int = 0,
    val searchQuery: String = "",
    val settings: ScannerSettings = ScannerSettings(),
    val isBusy: Boolean = false,
    val busyMessage: String? = null
)

sealed interface HomeEvent {
    data class OpenDocument(val documentId: Long) : HomeEvent
    data class ShareFiles(
        val format: ExportFormat,
        val files: List<File>,
        val title: String
    ) : HomeEvent
    data class ShowMessage(val message: String, val isError: Boolean = false) : HomeEvent
}

class HomeViewModel(
    private val repository: DocumentRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _busyState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    val busyState: StateFlow<Pair<Boolean, String?>> = _busyState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")

    val uiState: StateFlow<HomeUiState> = combine(
        repository.allDocuments,
        settingsRepository.settingsFlow,
        _busyState,
        _searchQuery
    ) { docs, settings, busy, query ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            docs
        } else {
            docs.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
        val sorted = when (settings.sortOrder) {
            DocumentSortOrder.NEWEST -> filtered.sortedByDescending { it.updatedAt }
            DocumentSortOrder.OLDEST -> filtered.sortedBy { it.updatedAt }
            DocumentSortOrder.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            DocumentSortOrder.MOST_PAGES -> filtered.sortedByDescending { it.pageCount }
        }
        HomeUiState(
            documents = sorted,
            totalDocumentCount = docs.size,
            totalPageCount = docs.sumOf { it.pageCount },
            searchQuery = query,
            settings = settings,
            isBusy = busy.first,
            busyMessage = busy.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(order: DocumentSortOrder) {
        viewModelScope.launch {
            settingsRepository.setSortOrder(order)
        }
    }

    fun toggleGridView() {
        viewModelScope.launch {
            val current = uiState.value.settings.gridViewEnabled
            settingsRepository.setGridViewEnabled(!current)
        }
    }

    fun toggleThemeMode(currentlyDark: Boolean) {
        viewModelScope.launch {
            val target = if (currentlyDark) AppThemeMode.LIGHT else AppThemeMode.DARK
            settingsRepository.setThemeMode(target)
        }
    }

    fun importScannedOrPickedImages(uris: List<Uri>, sourceLabel: String = "Saving pages...") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _busyState.value = true to sourceLabel
            try {
                val docId = repository.createDocumentFromImageUris(uris)
                _events.emit(HomeEvent.OpenDocument(docId))
            } catch (e: Exception) {
                _events.emit(
                    HomeEvent.ShowMessage(
                        e.message ?: "Could not import selected images.",
                        isError = true
                    )
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun importPdf(context: Context, uri: Uri) {
        viewModelScope.launch {
            _busyState.value = true to "Importing PDF pages..."
            try {
                val displayName = queryDisplayName(context, uri)
                val docId = repository.createDocumentFromPdfUri(uri, displayName)
                _events.emit(HomeEvent.OpenDocument(docId))
            } catch (e: Exception) {
                _events.emit(
                    HomeEvent.ShowMessage(
                        e.message ?: "Could not import the selected PDF.",
                        isError = true
                    )
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun renameDocument(documentId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameDocument(documentId, newName)
            _events.emit(HomeEvent.ShowMessage("Document renamed"))
        }
    }

    fun deleteDocument(documentId: Long) {
        viewModelScope.launch {
            repository.deleteDocument(documentId)
            _events.emit(HomeEvent.ShowMessage("Document deleted"))
        }
    }

    fun quickExportDocument(documentId: Long, format: ExportFormat) {
        viewModelScope.launch {
            _busyState.value = true to "Preparing ${format.extension.uppercase()}..."
            try {
                val settings = uiState.value.settings
                when (format) {
                    ExportFormat.PDF -> {
                        val (file, title) = repository.exportDocumentToPdfFile(
                            documentId = documentId,
                            pageSize = settings.pdfPageSize
                        )
                        _events.emit(HomeEvent.ShareFiles(ExportFormat.PDF, listOf(file), title))
                    }
                    ExportFormat.JPEG -> {
                        val (files, title) = repository.exportDocumentToJpegFiles(documentId)
                        _events.emit(HomeEvent.ShareFiles(ExportFormat.JPEG, files, title))
                    }
                }
            } catch (e: Exception) {
                _events.emit(
                    HomeEvent.ShowMessage(
                        e.message ?: "Export failed.",
                        isError = true
                    )
                )
            } finally {
                _busyState.value = false to null
            }
        }
    }

    fun reportError(message: String) {
        viewModelScope.launch {
            _events.emit(HomeEvent.ShowMessage(message, isError = true))
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    class Factory(
        private val repository: DocumentRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, settingsRepository) as T
        }
    }
}
