package com.greatpdf.app.presentation.split

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.usecase.pdf.SplitPdfUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class SplitUiState(
    val sourcePdfUri: Uri? = null,
    val sourcePdfName: String = "",
    val pageCount: Int = 0,
    val selectedPages: Set<Int> = emptySet(), // 0-based
    val outputTitle: String = "Split Document",
    val isSplitting: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SplitViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val splitPdfUseCase: SplitPdfUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplitUiState())
    val uiState = _uiState.asStateFlow()

    fun onTitleChange(newTitle: String) {
        _uiState.value = _uiState.value.copy(outputTitle = newTitle)
    }

    fun setSourcePdf(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val (name, _) = queryFileInfo(uri)
            val pages = getPdfPageCount(uri)
            val baseName = name.removeSuffix(".pdf")
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    sourcePdfUri = uri,
                    sourcePdfName = name,
                    pageCount = pages,
                    selectedPages = (0 until pages).toSet(), // select all by default
                    outputTitle = "${baseName}_extracted",
                    error = null
                )
            }
        }
    }

    fun togglePage(pageIndex: Int) {
        val current = _uiState.value.selectedPages.toMutableSet()
        if (current.contains(pageIndex)) {
            current.remove(pageIndex)
        } else {
            current.add(pageIndex)
        }
        _uiState.value = _uiState.value.copy(selectedPages = current)
    }

    fun selectAll() {
        val total = _uiState.value.pageCount
        _uiState.value = _uiState.value.copy(selectedPages = (0 until total).toSet())
    }

    fun deselectAll() {
        _uiState.value = _uiState.value.copy(selectedPages = emptySet())
    }

    fun applyRange(rangeStr: String) {
        val total = _uiState.value.pageCount
        val parsed = parsePageRange(rangeStr, total)
        _uiState.value = _uiState.value.copy(selectedPages = parsed)
    }

    fun splitPdf(onSuccess: (documentId: Int) -> Unit) {
        val uri = _uiState.value.sourcePdfUri
        if (uri == null) {
            _uiState.value = _uiState.value.copy(error = "Please select a PDF file first.")
            return
        }
        val pages = _uiState.value.selectedPages.sorted()
        if (pages.isEmpty()) {
            _uiState.value = _uiState.value.copy(error = "Please select at least 1 page to extract.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSplitting = true, error = null)
            val result = splitPdfUseCase.extractPages(
                sourceUri = uri,
                pageIndices = pages,
                title = _uiState.value.outputTitle
            )
            _uiState.value = _uiState.value.copy(isSplitting = false)
            result.onSuccess { docId ->
                onSuccess(docId)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message ?: "Failed to split PDF")
            }
        }
    }

    private fun parsePageRange(rangeStr: String, totalPages: Int): Set<Int> {
        val result = mutableSetOf<Int>()
        val parts = rangeStr.split(",")
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.contains("-")) {
                val bounds = trimmed.split("-")
                val start = bounds.getOrNull(0)?.trim()?.toIntOrNull()
                val end = bounds.getOrNull(1)?.trim()?.toIntOrNull()
                if (start != null && end != null) {
                    val s = minOf(start, end).coerceAtLeast(1)
                    val e = maxOf(start, end).coerceAtMost(totalPages)
                    for (p in s..e) {
                        result.add(p - 1) // convert 1-based to 0-based
                    }
                }
            } else {
                val page = trimmed.toIntOrNull()
                if (page != null && page in 1..totalPages) {
                    result.add(page - 1)
                }
            }
        }
        return result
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
