package com.greatpdf.app.presentation.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.usecase.scan.ProcessScanResultUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import android.net.Uri
import javax.inject.Inject

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val processScanResultUseCase: ProcessScanResultUseCase
) : ViewModel() {

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing = _isProcessing.asStateFlow()

    private val _scanSessionId = MutableStateFlow<String?>(null)
    val scanSessionId = _scanSessionId.asStateFlow()

    fun processScanResult(imageUris: List<Uri>) {
        viewModelScope.launch {
            _isProcessing.value = true
            val sessionId = processScanResultUseCase(imageUris)
            _scanSessionId.value = sessionId
            _isProcessing.value = false
        }
    }

    fun onSessionHandled() {
        _scanSessionId.value = null
    }
}
