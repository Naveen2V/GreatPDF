package com.greatpdf.app.presentation.dashboard

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.domain.model.ConversionType
import com.greatpdf.app.domain.model.PdfMetadata
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.domain.usecase.convert.ConversionOutput
import com.greatpdf.app.domain.usecase.convert.ConvertDocumentUseCase
import com.greatpdf.app.domain.usecase.pdf.AddPageNumbersToPdfUseCase
import com.greatpdf.app.domain.usecase.pdf.AddWatermarkToPdfUseCase
import com.greatpdf.app.domain.usecase.pdf.ExtractPdfPagesToCacheUseCase
import com.greatpdf.app.domain.usecase.pdf.UpdatePdfMetadataUseCase
import com.greatpdf.app.presentation.editor.components.PageNumberFormat
import com.greatpdf.app.presentation.editor.components.PageNumberPosition
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class DashboardUiState(
    val documents: List<DocumentEntity> = emptyList(),
    val isLoading: Boolean = true,
    val isImportingPdf: Boolean = false,
    val isProcessingTool: Boolean = false,
    val toolProgressText: String = "",
    val searchQuery: String = "",
    val importError: String? = null,
    val isConverting: Boolean = false,
    val conversionProgress: Float = 0f,
    val activeConversionType: ConversionType? = null,
    val conversionResult: ConversionOutput? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DocumentRepository,
    private val scanCacheManager: ScanCacheManager,
    private val extractPdfPagesToCacheUseCase: ExtractPdfPagesToCacheUseCase,
    private val updatePdfMetadataUseCase: UpdatePdfMetadataUseCase,
    private val convertDocumentUseCase: ConvertDocumentUseCase,
    private val addWatermarkToPdfUseCase: AddWatermarkToPdfUseCase,
    private val addPageNumbersToPdfUseCase: AddPageNumbersToPdfUseCase
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // Deleted document tracking for Undo functionality
    private var recentlyDeletedDocument: DocumentEntity? = null

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            _searchQuery
                .flatMapLatest { query ->
                    if (query.isBlank()) {
                        repository.getAllDocuments()
                    } else {
                        repository.searchDocuments(query)
                    }
                }
                .collect { docs ->
                    _uiState.update { currentState ->
                        currentState.copy(
                            documents = docs,
                            isLoading = false,
                            searchQuery = _searchQuery.value
                        )
                    }
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun deleteDocument(document: DocumentEntity) {
        viewModelScope.launch {
            recentlyDeletedDocument = document
            repository.deleteDocument(document)
        }
    }

    fun undoDelete() {
        recentlyDeletedDocument?.let { doc ->
            viewModelScope.launch {
                repository.insertDocument(doc)
                recentlyDeletedDocument = null
            }
        }
    }

    fun renameDocument(documentId: Int, newTitle: String) {
        viewModelScope.launch {
            val document = repository.getDocumentById(documentId)
            if (document != null && newTitle.isNotBlank()) {
                val metadata = PdfMetadata(title = newTitle.trim())
                val path = Uri.parse(document.fileUri).path
                if (path != null) {
                    val file = File(path)
                    if (file.exists()) {
                        val result = updatePdfMetadataUseCase(file, metadata)
                        result.onSuccess { newFile ->
                            repository.insertDocument(
                                document.copy(
                                    title = newTitle.trim(),
                                    fileUri = Uri.fromFile(newFile).toString(),
                                    fileSizeBytes = newFile.length()
                                )
                            )
                            return@launch
                        }
                    }
                }
                repository.updateDocumentTitle(documentId, newTitle.trim())
            }
        }
    }

    fun updateDocumentMetadata(
        documentId: Int,
        metadata: PdfMetadata,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val document = repository.getDocumentById(documentId)
            if (document == null) {
                onError("Document not found")
                return@launch
            }
            val path = Uri.parse(document.fileUri).path
            if (path == null) {
                onError("Invalid document file path")
                return@launch
            }
            val file = File(path)
            if (!file.exists()) {
                onError("PDF file does not exist on disk")
                return@launch
            }

            val result = updatePdfMetadataUseCase(file, metadata)
            result.onSuccess { newFile ->
                val newTitle = metadata.title.ifBlank { document.title }
                repository.insertDocument(
                    document.copy(
                        title = newTitle,
                        fileUri = Uri.fromFile(newFile).toString(),
                        fileSizeBytes = newFile.length()
                    )
                )
                onComplete()
            }.onFailure { e ->
                onError(e.message ?: "Failed to update PDF metadata")
            }
        }
    }

    suspend fun readDocumentMetadata(documentId: Int): PdfMetadata {
        val document = repository.getDocumentById(documentId) ?: return PdfMetadata()
        val path = Uri.parse(document.fileUri).path ?: return PdfMetadata(title = document.title)
        val file = File(path)
        if (!file.exists()) return PdfMetadata(title = document.title)
        return updatePdfMetadataUseCase.readMetadata(file)
    }

    fun importFilesForEditing(uris: List<Uri>, onSessionReady: (sessionId: String) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingPdf = true, importError = null) }
            val firstUri = uris.first()
            val mimeType = context.contentResolver.getType(firstUri)
            val isPdf = firstUri.toString().endsWith(".pdf", ignoreCase = true) ||
                    (mimeType?.contains("pdf", ignoreCase = true) == true)

            if (isPdf && uris.size == 1) {
                val result = extractPdfPagesToCacheUseCase(firstUri)
                _uiState.update { it.copy(isImportingPdf = false) }
                result.onSuccess { sessionId ->
                    onSessionReady(sessionId)
                }.onFailure { e ->
                    _uiState.update { it.copy(importError = e.message ?: "Failed to import PDF file") }
                }
            } else {
                try {
                    val sessionId = UUID.randomUUID().toString()
                    scanCacheManager.saveScanResults(sessionId, uris)
                    _uiState.update { it.copy(isImportingPdf = false) }
                    onSessionReady(sessionId)
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isImportingPdf = false,
                            importError = e.message ?: "Failed to import images"
                        )
                    }
                }
            }
        }
    }

    fun importPdfForEditing(uri: Uri, onSessionReady: (sessionId: String) -> Unit) {
        importFilesForEditing(listOf(uri), onSessionReady)
    }

    fun applyWatermarkToPdf(
        uri: Uri,
        watermarkText: String,
        isDiagonal: Boolean,
        opacity: Float,
        colorInt: Int,
        onSuccess: (documentId: Int) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingTool = true, toolProgressText = "Applying watermark...", importError = null) }
            val result = addWatermarkToPdfUseCase(
                sourceUri = uri,
                watermarkText = watermarkText,
                isDiagonal = isDiagonal,
                opacity = opacity,
                colorInt = colorInt,
                outputTitle = "Watermarked_${System.currentTimeMillis()}"
            )
            _uiState.update { it.copy(isProcessingTool = false) }
            result.onSuccess { docId ->
                onSuccess(docId)
            }.onFailure { e ->
                _uiState.update { it.copy(importError = e.message ?: "Failed to apply watermark") }
            }
        }
    }

    fun applyPageNumbersToPdf(
        uri: Uri,
        position: PageNumberPosition,
        format: PageNumberFormat,
        onSuccess: (documentId: Int) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingTool = true, toolProgressText = "Adding page numbers...", importError = null) }
            val result = addPageNumbersToPdfUseCase(
                sourceUri = uri,
                position = position,
                format = format,
                outputTitle = "Numbered_${System.currentTimeMillis()}"
            )
            _uiState.update { it.copy(isProcessingTool = false) }
            result.onSuccess { docId ->
                onSuccess(docId)
            }.onFailure { e ->
                _uiState.update { it.copy(importError = e.message ?: "Failed to add page numbers") }
            }
        }
    }

    fun convertDocument(
        type: ConversionType,
        uri: Uri,
        onNavigateToEditor: (String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isConverting = true,
                    conversionProgress = 0f,
                    activeConversionType = type,
                    importError = null
                )
            }

            val result = convertDocumentUseCase(
                type = type,
                sourceUri = uri,
                onProgress = { current, total ->
                    _uiState.update { it.copy(conversionProgress = current.toFloat() / total.coerceAtLeast(1)) }
                }
            )

            _uiState.update { it.copy(isConverting = false) }

            result.onSuccess { output ->
                if (output.scanSessionId != null) {
                    onNavigateToEditor(output.scanSessionId)
                } else {
                    _uiState.update { it.copy(conversionResult = output) }
                }
            }.onFailure { e ->
                _uiState.update { it.copy(importError = "Conversion failed: ${e.message ?: "Unknown error"}") }
            }
        }
    }

    fun dismissConversionResult() {
        _uiState.update { it.copy(conversionResult = null, activeConversionType = null) }
    }
}
