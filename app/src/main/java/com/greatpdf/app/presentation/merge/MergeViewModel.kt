package com.greatpdf.app.presentation.merge

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.usecase.pdf.MergePdfsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class SelectedPdfItem(
    val uri: Uri,
    val name: String,
    val pageCount: Int,
    val sizeBytes: Long
)

data class MergeUiState(
    val selectedPdfs: List<SelectedPdfItem> = emptyList(),
    val outputTitle: String = "Merged Document",
    val isMerging: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class MergeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mergePdfsUseCase: MergePdfsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(MergeUiState())
    val uiState = _uiState.asStateFlow()

    fun onTitleChange(newTitle: String) {
        _uiState.value = _uiState.value.copy(outputTitle = newTitle)
    }

    fun addPdfs(uris: List<Uri>) {
        viewModelScope.launch(Dispatchers.IO) {
            val newItems = mutableListOf<SelectedPdfItem>()
            for (uri in uris) {
                val (name, size) = queryFileInfo(uri)
                val pageCount = getPdfPageCount(uri)
                newItems.add(
                    SelectedPdfItem(
                        uri = uri,
                        name = name,
                        pageCount = pageCount,
                        sizeBytes = size
                    )
                )
            }
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    selectedPdfs = _uiState.value.selectedPdfs + newItems,
                    error = null
                )
            }
        }
    }

    fun removePdf(index: Int) {
        val current = _uiState.value.selectedPdfs.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _uiState.value = _uiState.value.copy(selectedPdfs = current)
        }
    }

    fun movePdf(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.selectedPdfs.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            _uiState.value = _uiState.value.copy(selectedPdfs = current)
        }
    }

    fun mergePdfs(onSuccess: (documentId: Int) -> Unit) {
        val pdfs = _uiState.value.selectedPdfs
        if (pdfs.size < 2) {
            _uiState.value = _uiState.value.copy(error = "Please add at least 2 PDF files to merge.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isMerging = true, error = null)
            val result = mergePdfsUseCase(
                pdfUris = pdfs.map { it.uri },
                title = _uiState.value.outputTitle
            )
            _uiState.value = _uiState.value.copy(isMerging = false)
            result.onSuccess { docId ->
                onSuccess(docId)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message ?: "Failed to merge PDFs")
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
