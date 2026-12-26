package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ImageQuality
import com.example.data.model.PdfPageSize
import com.example.data.model.ScanFilter
import com.example.data.model.ScannerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.scannerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "smart_scan_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val IMAGE_QUALITY = stringPreferencesKey("image_quality")
        val DEFAULT_FILTER = stringPreferencesKey("default_filter")
        val PDF_PAGE_SIZE = stringPreferencesKey("pdf_page_size")
        val GRID_VIEW = booleanPreferencesKey("grid_view_enabled")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val PRO_UNLOCKED = booleanPreferencesKey("pro_unlocked_cached")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<ScannerSettings> = context.scannerDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            ScannerSettings(
                imageQuality = ImageQuality.fromName(prefs[Keys.IMAGE_QUALITY]),
                defaultFilter = ScanFilter.fromName(prefs[Keys.DEFAULT_FILTER]),
                pdfPageSize = PdfPageSize.fromName(prefs[Keys.PDF_PAGE_SIZE]),
                gridViewEnabled = prefs[Keys.GRID_VIEW] ?: false,
                sortOrder = com.example.data.model.DocumentSortOrder.fromName(prefs[Keys.SORT_ORDER]),
                isProUnlocked = prefs[Keys.PRO_UNLOCKED] ?: false,
                themeMode = com.example.data.model.AppThemeMode.fromName(prefs[Keys.THEME_MODE])
            )
        }

    suspend fun getCurrentSettings(): ScannerSettings = settingsFlow.first()

    suspend fun setImageQuality(quality: ImageQuality) {
        context.scannerDataStore.edit { it[Keys.IMAGE_QUALITY] = quality.name }
    }

    suspend fun setDefaultFilter(filter: ScanFilter) {
        context.scannerDataStore.edit { it[Keys.DEFAULT_FILTER] = filter.name }
    }

    suspend fun setPdfPageSize(pageSize: PdfPageSize) {
        context.scannerDataStore.edit { it[Keys.PDF_PAGE_SIZE] = pageSize.name }
    }

    suspend fun setGridViewEnabled(enabled: Boolean) {
        context.scannerDataStore.edit { it[Keys.GRID_VIEW] = enabled }
    }

    suspend fun setSortOrder(order: com.example.data.model.DocumentSortOrder) {
        context.scannerDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setProUnlockedCached(unlocked: Boolean) {
        context.scannerDataStore.edit { it[Keys.PRO_UNLOCKED] = unlocked }
    }

    suspend fun setThemeMode(mode: com.example.data.model.AppThemeMode) {
        context.scannerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
