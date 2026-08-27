package com.greatpdf.app.presentation.viewer

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.domain.usecase.pdf.ExtractPdfPagesToCacheUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PdfViewerUiState(
    val documentId: Int = 0,
    val title: String = "",
    val fileUri: Uri? = null,
    val isLoading: Boolean = true
)

@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val extractPdfPagesToCacheUseCase: ExtractPdfPagesToCacheUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState = _uiState.asStateFlow()

    fun loadDocument(documentId: Int) {
        viewModelScope.launch {
            val document = documentRepository.getDocumentById(documentId)
            if (document != null) {
                _uiState.value = PdfViewerUiState(
                    documentId = document.id,
                    title = document.title,
                    fileUri = document.fileUri.toUri(),
                    isLoading = false
                )
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    fun extractPagesForEditing(onSessionReady: (sessionId: String) -> Unit, onError: (String) -> Unit) {
        val uri = _uiState.value.fileUri ?: run {
            onError("Document URI not found")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = extractPdfPagesToCacheUseCase(uri)
            _uiState.value = _uiState.value.copy(isLoading = false)
            result.onSuccess { sessionId ->
                onSessionReady(sessionId)
            }.onFailure { e ->
                onError(e.message ?: "Failed to extract pages for editing")
            }
        }
    }

    fun renameDocument(newTitle: String) {
        val docId = _uiState.value.documentId
        if (docId != 0 && newTitle.isNotBlank()) {
            _uiState.value = _uiState.value.copy(title = newTitle)
            viewModelScope.launch {
                documentRepository.updateDocumentTitle(docId, newTitle)
            }
        }
    }
}
