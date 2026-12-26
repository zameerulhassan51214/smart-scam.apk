package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppThemeMode
import com.example.data.model.ImageQuality
import com.example.data.model.PdfPageSize
import com.example.data.model.ScanFilter
import com.example.data.model.ScannerSettings
import com.example.data.repository.DocumentRepository
import com.example.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: ScannerSettings = ScannerSettings(),
    val storageBytes: Long = 0L
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val documentRepository: DocumentRepository
) : ViewModel() {

    private val _storageBytes = MutableStateFlow(0L)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        _storageBytes
    ) { settings, bytes ->
        SettingsUiState(settings = settings, storageBytes = bytes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = documentRepository.calculateStorageBytes()
        }
    }

    fun setImageQuality(quality: ImageQuality) {
        viewModelScope.launch {
            settingsRepository.setImageQuality(quality)
        }
    }

    fun setDefaultFilter(filter: ScanFilter) {
        viewModelScope.launch {
            settingsRepository.setDefaultFilter(filter)
        }
    }

    fun setPdfPageSize(pageSize: PdfPageSize) {
        viewModelScope.launch {
            settingsRepository.setPdfPageSize(pageSize)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun clearExportCache() {
        viewModelScope.launch {
            documentRepository.clearExportCache()
            _messages.emit("Export cache cleared")
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val documentRepository: DocumentRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository, documentRepository) as T
        }
    }
}
