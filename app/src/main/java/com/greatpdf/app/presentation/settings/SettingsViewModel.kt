package com.greatpdf.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.data.local.cache.ScanCacheManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val cacheSizeStr: String = "Calculating..."
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val scanCacheManager: ScanCacheManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        calculateCacheSize()
    }

    private fun calculateCacheSize() {
        viewModelScope.launch {
            val bytes = scanCacheManager.getCacheSizeBytes()
            val kb = bytes / 1024
            val mb = kb / 1024
            val sizeStr = if (mb > 0) "$mb MB" else "$kb KB"
            _uiState.value = _uiState.value.copy(cacheSizeStr = sizeStr)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            scanCacheManager.clearAllCache()
            calculateCacheSize()
        }
    }
}
