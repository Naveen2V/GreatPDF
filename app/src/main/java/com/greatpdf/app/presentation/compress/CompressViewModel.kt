package com.greatpdf.app.presentation.compress

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.domain.usecase.pdf.CompressPdfUseCase
import com.greatpdf.app.domain.usecase.pdf.CompressResult
import com.greatpdf.app.domain.usecase.pdf.CompressionLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class CompressUiState(
    val sourcePdfUri: Uri? = null,
    val sourcePdfName: String = "",
    val originalSizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val selectedLevel: CompressionLevel = CompressionLevel.MEDIUM,
    val outputTitle: String = "Compressed Document",
    val isCompressing: Boolean = false,
    val progress: Float = 0f,
    val result: CompressResult? = null,
    val error: String? = null
)

@HiltViewModel
class CompressViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentRepository: DocumentRepository,
    private val compressPdfUseCase: CompressPdfUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(CompressUiState())
    val uiState = _uiState.asStateFlow()

    fun initFromArgs(documentId: Int?, fileUriStr: String?) {
        viewModelScope.launch {
            if (documentId != null && documentId != 0) {
                val doc = documentRepository.getDocumentById(documentId)
                if (doc != null) {
                    val uri = Uri.parse(doc.fileUri)
                    setSourcePdf(uri, doc.title, doc.fileSizeBytes, doc.pageCount)
                    return@launch
                }
            }
            if (fileUriStr != null) {
                val uri = Uri.parse(fileUriStr)
                setSourcePdf(uri)
            }
        }
    }

    fun setSourcePdf(
        uri: Uri,
        nameOverride: String? = null,
        sizeOverride: Long? = null,
        pagesOverride: Int? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val (name, size) = queryFileInfo(uri)
            val pages = pagesOverride ?: getPdfPageCount(uri)
            val finalName = nameOverride ?: name
            val baseName = finalName.removeSuffix(".pdf")

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    sourcePdfUri = uri,
                    sourcePdfName = finalName,
                    originalSizeBytes = sizeOverride ?: size,
                    pageCount = pages,
                    outputTitle = "${baseName}_compressed",
                    result = null,
                    error = null
                )
            }
        }
    }

    fun setCompressionLevel(level: CompressionLevel) {
        _uiState.value = _uiState.value.copy(selectedLevel = level)
    }

    fun onTitleChange(newTitle: String) {
        _uiState.value = _uiState.value.copy(outputTitle = newTitle)
    }

    fun compressPdf(onSuccess: (documentId: Int) -> Unit) {
        val uri = _uiState.value.sourcePdfUri ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isCompressing = true,
                progress = 0f,
                error = null,
                result = null
            )

            val res = compressPdfUseCase(
                sourceUri = uri,
                level = _uiState.value.selectedLevel,
                title = _uiState.value.outputTitle,
                onProgress = { current, total ->
                    _uiState.value = _uiState.value.copy(progress = current.toFloat() / total)
                }
            )

            _uiState.value = _uiState.value.copy(isCompressing = false)
            res.onSuccess { compressResult ->
                _uiState.value = _uiState.value.copy(result = compressResult)
                onSuccess(compressResult.documentId)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message ?: "Compression failed")
            }
        }
    }

    private fun queryFileInfo(uri: Uri): Pair<String, Long> {
        var name = "Document.pdf"
        var size = 0L
        try {
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                name = f.name
                size = f.length()
            } else {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx != -1) name = cursor.getString(nameIdx) ?: name
                        if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
                    }
                }
            }
        } catch (_: Exception) {}
        return name to size
    }

    private fun getPdfPageCount(uri: Uri): Int {
        return try {
            val pfd: ParcelFileDescriptor? = if (uri.scheme == "file") {
                ParcelFileDescriptor.open(File(uri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(uri, "r")
            }
            pfd?.use { descriptor ->
                PdfRenderer(descriptor).use { it.pageCount }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
