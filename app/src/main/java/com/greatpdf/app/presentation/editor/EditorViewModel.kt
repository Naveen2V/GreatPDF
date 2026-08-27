package com.greatpdf.app.presentation.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.net.Uri
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.domain.model.ImageFilterType
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.domain.usecase.export.ExportDocumentUseCase
import com.greatpdf.app.domain.usecase.image.RotatePageUseCase
import com.greatpdf.app.domain.usecase.pdf.CreatePdfFromImagesUseCase
import com.greatpdf.app.presentation.editor.components.PageNumberFormat
import com.greatpdf.app.presentation.editor.components.PageNumberPosition
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import com.greatpdf.app.domain.model.PdfMetadata
import dagger.hilt.android.qualifiers.ApplicationContext

data class EditorPage(
    val id: String,
    val fileUri: Uri,
    val filterType: ImageFilterType = ImageFilterType.ORIGINAL,
    val rotationTimestamp: Long = 0L
)

data class EditorUiState(
    val pages: List<EditorPage> = emptyList(),
    val selectedPageIndices: Set<Int> = emptySet(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val saveProgress: Float = 0f,
    val autoSaved: Boolean = false,
    val documentTitle: String = "GreatPDF",
    val documentPassword: String? = null,
    val metadata: PdfMetadata = PdfMetadata(),
    val isExtractingText: Boolean = false,
    val extractedText: String? = null
) {
    val selectedPageIndex: Int?
        get() = selectedPageIndices.firstOrNull()

    val isAllSelected: Boolean
        get() = pages.isNotEmpty() && selectedPageIndices.size == pages.size

    val selectedCount: Int
        get() = selectedPageIndices.size
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val createPdfFromImagesUseCase: CreatePdfFromImagesUseCase,
    private val rotatePageUseCase: RotatePageUseCase,
    private val exportDocumentUseCase: ExportDocumentUseCase,
    private val documentRepository: DocumentRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState = _uiState.asStateFlow()

    private val undoStack = mutableListOf<List<EditorPage>>()
    private val redoStack = mutableListOf<List<EditorPage>>()

    private var currentSessionId: String? = null
    /** Tracks the Room ID of the auto-saved document so we can update it on explicit save. */
    private var autoSavedDocumentId: Int? = null

    private fun pushUndoSnapshot() {
        undoStack.add(_uiState.value.pages)
        redoStack.clear()
        updateUndoRedoState()
    }

    private fun updateUndoRedoState() {
        _uiState.value = _uiState.value.copy(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(_uiState.value.pages)
            val previousPages = undoStack.removeAt(undoStack.lastIndex)
            val validIndices = _uiState.value.selectedPageIndices.filter { it in previousPages.indices }.toSet()
            _uiState.value = _uiState.value.copy(
                pages = previousPages,
                selectedPageIndices = validIndices,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(_uiState.value.pages)
            val nextPages = redoStack.removeAt(redoStack.lastIndex)
            val validIndices = _uiState.value.selectedPageIndices.filter { it in nextPages.indices }.toSet()
            _uiState.value = _uiState.value.copy(
                pages = nextPages,
                selectedPageIndices = validIndices,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun loadSession(sessionId: String) {
        currentSessionId = sessionId
        val dateFormat = SimpleDateFormat("dd MMM yyyy hh:mm a", Locale.getDefault())
        val defaultTitle = "GreatPDF ${dateFormat.format(Date())}"
        
        val files = scanCacheManager.getSessionPages(sessionId)
        val pages = files.mapIndexed { index, file ->
            EditorPage(
                id = file.name,
                fileUri = Uri.fromFile(file)
            )
        }
        undoStack.clear()
        redoStack.clear()
        _uiState.value = _uiState.value.copy(
            pages = pages,
            selectedPageIndices = emptySet(),
            canUndo = false,
            canRedo = false,
            documentTitle = defaultTitle,
            metadata = _uiState.value.metadata.copy(title = defaultTitle)
        )

        // Auto-save immediately so the user never loses their scan
        if (pages.isNotEmpty() && autoSavedDocumentId == null) {
            autoSave(sessionId, pages, defaultTitle)
        }
    }

    fun updateTitle(newTitle: String) {
        if (newTitle.isNotBlank()) {
            _uiState.value = _uiState.value.copy(
                documentTitle = newTitle.trim(),
                metadata = _uiState.value.metadata.copy(title = newTitle.trim())
            )
        }
    }

    fun updateMetadata(newMetadata: PdfMetadata) {
        val title = if (newMetadata.title.isNotBlank()) newMetadata.title.trim() else _uiState.value.documentTitle
        _uiState.value = _uiState.value.copy(
            metadata = newMetadata.copy(title = title),
            documentTitle = title
        )
    }

    fun setPassword(password: String?) {
        _uiState.value = _uiState.value.copy(documentPassword = password)
    }

    /**
     * Automatically saves the PDF in the background with a default title.
     * This ensures the document is persisted even if the user presses back or kills the app.
     */
    private fun autoSave(sessionId: String, pages: List<EditorPage>, title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
                val pdfFile = File(documentsDir, "$title.pdf")

                pdfFile.outputStream().use { outputStream ->
                    createPdfFromImagesUseCase.invoke(
                        pages = pages.map { Pair(it.fileUri, it.filterType) },
                        outputStream = outputStream,
                        password = _uiState.value.documentPassword,
                        metadata = _uiState.value.metadata.copy(title = title)
                    )
                }

                val documentEntity = DocumentEntity(
                    title = title,
                    dateCreated = System.currentTimeMillis(),
                    pageCount = pages.size,
                    fileUri = Uri.fromFile(pdfFile).toString(),
                    fileSizeBytes = pdfFile.length(),
                    thumbnailCachePath = "scans/" + scanCacheManager.getSessionDir(sessionId).name + "/" + pages.first().id
                )
                val insertedId = documentRepository.insertDocument(documentEntity)
                autoSavedDocumentId = insertedId.toInt()
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(autoSaved = true)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun selectPage(index: Int) {
        toggleSelectPage(index)
    }

    fun toggleSelectPage(index: Int) {
        val currentSet = _uiState.value.selectedPageIndices.toMutableSet()
        if (currentSet.contains(index)) {
            currentSet.remove(index)
        } else {
            currentSet.add(index)
        }
        _uiState.value = _uiState.value.copy(selectedPageIndices = currentSet)
    }

    fun selectAllPages() {
        _uiState.value = _uiState.value.copy(
            selectedPageIndices = _uiState.value.pages.indices.toSet()
        )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedPageIndices = emptySet())
    }

    fun toggleSelectAll() {
        if (_uiState.value.isAllSelected) {
            clearSelection()
        } else {
            selectAllPages()
        }
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        val currentPages = _uiState.value.pages.toMutableList()
        if (fromIndex in currentPages.indices && toIndex in currentPages.indices && fromIndex != toIndex) {
            pushUndoSnapshot()
            val movedItem = currentPages.removeAt(fromIndex)
            currentPages.add(toIndex, movedItem)

            // Adjust selected page indices
            val currentSelected = _uiState.value.selectedPageIndices
            val newSelected = currentSelected.map { idx ->
                when {
                    idx == fromIndex -> toIndex
                    fromIndex < idx && toIndex >= idx -> idx - 1
                    fromIndex > idx && toIndex <= idx -> idx + 1
                    else -> idx
                }
            }.toSet()

            _uiState.value = _uiState.value.copy(
                pages = currentPages,
                selectedPageIndices = newSelected
            )
        }
    }

    fun deleteSelectedPages() {
        val selectedIndices = _uiState.value.selectedPageIndices
        if (selectedIndices.isEmpty()) return

        pushUndoSnapshot()
        val currentPages = _uiState.value.pages.toMutableList()
        
        // Remove pages in descending index order so subsequent removals remain valid
        val sortedIndices = selectedIndices.sortedDescending()
        for (idx in sortedIndices) {
            if (idx in currentPages.indices) {
                currentPages.removeAt(idx)
            }
        }

        _uiState.value = _uiState.value.copy(
            pages = currentPages,
            selectedPageIndices = emptySet()
        )
    }

    fun addPagesToSession(uris: List<Uri>) {
        val sessionId = currentSessionId ?: return
        viewModelScope.launch {
            pushUndoSnapshot()
            val cachedFiles = scanCacheManager.saveScanResults(sessionId, uris)
            val newPages = cachedFiles.map { file ->
                EditorPage(
                    id = file.name,
                    fileUri = Uri.fromFile(file)
                )
            }
            _uiState.value = _uiState.value.copy(
                pages = _uiState.value.pages + newPages
            )
        }
    }

    /**
     * Rotates currently selected pages (or all pages if no specific selection is active).
     */
    fun rotateSelectedPages() {
        val targetIndices = if (_uiState.value.selectedPageIndices.isNotEmpty()) {
            _uiState.value.selectedPageIndices
        } else {
            _uiState.value.pages.indices.toSet()
        }

        if (targetIndices.isEmpty()) return

        pushUndoSnapshot()
        val sessionId = currentSessionId ?: return
        val sessionDir = scanCacheManager.getSessionDir(sessionId)

        viewModelScope.launch(Dispatchers.IO) {
            val updatedPages = _uiState.value.pages.mapIndexed { index, page ->
                if (index in targetIndices) {
                    val path = page.fileUri.path ?: return@mapIndexed page
                    val originalFile = File(path)
                    if (originalFile.exists()) {
                        val bmp = BitmapFactory.decodeFile(path)
                        if (bmp != null) {
                            val matrix = Matrix().apply { postRotate(90f) }
                            val rotatedBmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                            bmp.recycle()
                            
                            // Write to a new versioned file to support non-destructive undo
                            val newFileName = "page_${index}_rot_${System.currentTimeMillis()}.jpg"
                            val newFile = File(sessionDir, newFileName)
                            newFile.outputStream().use { out ->
                                rotatedBmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                            }
                            rotatedBmp.recycle()

                            return@mapIndexed page.copy(
                                id = newFileName,
                                fileUri = Uri.fromFile(newFile),
                                rotationTimestamp = System.currentTimeMillis()
                            )
                        }
                    }
                }
                page
            }
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(pages = updatedPages)
            }
        }
    }

    fun rotateAllPages() {
        selectAllPages()
        rotateSelectedPages()
    }

    fun applyPageNumbers(position: PageNumberPosition, format: PageNumberFormat) {
        val sessionId = currentSessionId ?: return
        val sessionDir = scanCacheManager.getSessionDir(sessionId)
        pushUndoSnapshot()

        viewModelScope.launch(Dispatchers.IO) {
            val total = _uiState.value.pages.size
            val updatedPages = _uiState.value.pages.mapIndexed { index, page ->
                val path = page.fileUri.path ?: return@mapIndexed page
                val file = File(path)
                if (!file.exists()) return@mapIndexed page

                val bmp = BitmapFactory.decodeFile(path) ?: return@mapIndexed page
                val mutableBmp = bmp.copy(Bitmap.Config.ARGB_8888, true)
                bmp.recycle()

                val canvas = Canvas(mutableBmp)
                val paint = AndroidPaint().apply {
                    this.color = 0xFF212121.toInt()
                    this.textSize = (mutableBmp.width / 35f).coerceIn(28f, 52f)
                    this.isAntiAlias = true
                }

                val text = when (format) {
                    PageNumberFormat.PAGE_X_OF_Y -> "Page ${index + 1} of $total"
                    PageNumberFormat.X_OF_Y -> "${index + 1} / $total"
                    PageNumberFormat.NUMBER_ONLY -> "${index + 1}"
                }

                val textWidth = paint.measureText(text)
                val fontMetrics = paint.fontMetrics
                val textHeight = fontMetrics.bottom - fontMetrics.top

                val padX = mutableBmp.width * 0.05f
                val padY = mutableBmp.height * 0.04f

                val (x, y) = when (position) {
                    PageNumberPosition.BOTTOM_CENTER -> (mutableBmp.width - textWidth) / 2f to (mutableBmp.height - padY)
                    PageNumberPosition.BOTTOM_RIGHT -> (mutableBmp.width - textWidth - padX) to (mutableBmp.height - padY)
                    PageNumberPosition.BOTTOM_LEFT -> padX to (mutableBmp.height - padY)
                    PageNumberPosition.TOP_RIGHT -> (mutableBmp.width - textWidth - padX) to (padY + textHeight)
                    PageNumberPosition.TOP_CENTER -> (mutableBmp.width - textWidth) / 2f to (padY + textHeight)
                }

                canvas.drawText(text, x, y, paint)

                val newFileName = "page_${index}_num_${System.currentTimeMillis()}.jpg"
                val newFile = File(sessionDir, newFileName)
                newFile.outputStream().use { out ->
                    mutableBmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                mutableBmp.recycle()

                page.copy(
                    id = newFileName,
                    fileUri = Uri.fromFile(newFile),
                    rotationTimestamp = System.currentTimeMillis()
                )
            }

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(pages = updatedPages)
            }
        }
    }

    /**
     * Applies watermark to target indices (selected pages, or all pages if no specific selection is provided).
     */
    fun applyWatermark(
        text: String,
        isDiagonal: Boolean,
        opacity: Float,
        color: androidx.compose.ui.graphics.Color,
        targetIndices: Set<Int>? = null
    ) {
        val indicesToWatermark = targetIndices ?: if (_uiState.value.selectedPageIndices.isNotEmpty()) {
            _uiState.value.selectedPageIndices
        } else {
            _uiState.value.pages.indices.toSet()
        }

        if (indicesToWatermark.isEmpty()) return

        val sessionId = currentSessionId ?: return
        val sessionDir = scanCacheManager.getSessionDir(sessionId)
        pushUndoSnapshot()

        viewModelScope.launch(Dispatchers.IO) {
            val argb = color.copy(alpha = opacity).toArgb()
            val updatedPages = _uiState.value.pages.mapIndexed { index, page ->
                if (index !in indicesToWatermark) {
                    return@mapIndexed page
                }

                val path = page.fileUri.path ?: return@mapIndexed page
                val file = File(path)
                if (!file.exists()) return@mapIndexed page

                val bmp = BitmapFactory.decodeFile(path) ?: return@mapIndexed page
                val mutableBmp = bmp.copy(Bitmap.Config.ARGB_8888, true)
                bmp.recycle()

                val canvas = Canvas(mutableBmp)
                val paint = AndroidPaint().apply {
                    this.color = argb
                    this.textSize = (mutableBmp.width / 9f).coerceIn(48f, 130f)
                    this.isAntiAlias = true
                    this.style = AndroidPaint.Style.FILL
                }

                val textWidth = paint.measureText(text)
                val fontMetrics = paint.fontMetrics
                val textHeight = fontMetrics.bottom - fontMetrics.top

                val cx = mutableBmp.width / 2f
                val cy = mutableBmp.height / 2f

                canvas.save()
                if (isDiagonal) {
                    canvas.rotate(-45f, cx, cy)
                }
                canvas.drawText(text, cx - (textWidth / 2f), cy + (textHeight / 4f), paint)
                canvas.restore()

                val newFileName = "page_${index}_wm_${System.currentTimeMillis()}.jpg"
                val newFile = File(sessionDir, newFileName)
                newFile.outputStream().use { out ->
                    mutableBmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                mutableBmp.recycle()

                page.copy(
                    id = newFileName,
                    fileUri = Uri.fromFile(newFile),
                    rotationTimestamp = System.currentTimeMillis()
                )
            }

            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(pages = updatedPages)
            }
        }
    }

    fun extractTextFromPages(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(isExtractingText = true, extractedText = null)
            }

            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val stringBuilder = StringBuilder()
            val pages = _uiState.value.pages

            for ((index, page) in pages.withIndex()) {
                try {
                    val image = InputImage.fromFilePath(context, page.fileUri)
                    val result = Tasks.await(recognizer.process(image))
                    if (result.text.isNotBlank()) {
                        if (pages.size > 1) {
                            stringBuilder.append("--- Page ${index + 1} ---\n")
                        }
                        stringBuilder.append(result.text.trim()).append("\n\n")
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            val finalText = stringBuilder.toString().trim()
            withContext(Dispatchers.Main) {
                _uiState.value = _uiState.value.copy(
                    isExtractingText = false,
                    extractedText = finalText.ifBlank { "No readable text detected on the pages." }
                )
            }
        }
    }

    fun clearExtractedText() {
        _uiState.value = _uiState.value.copy(extractedText = null, isExtractingText = false)
    }

    fun applyFilterToSelectedPages(filterType: ImageFilterType) {
        val targetIndices = if (_uiState.value.selectedPageIndices.isNotEmpty()) {
            _uiState.value.selectedPageIndices
        } else if (_uiState.value.selectedPageIndex != null) {
            setOf(_uiState.value.selectedPageIndex!!)
        } else {
            _uiState.value.pages.indices.toSet()
        }

        if (targetIndices.isEmpty()) return

        pushUndoSnapshot()
        val currentPages = _uiState.value.pages.toMutableList()
        for (idx in targetIndices) {
            if (idx in currentPages.indices) {
                currentPages[idx] = currentPages[idx].copy(filterType = filterType)
            }
        }
        _uiState.value = _uiState.value.copy(pages = currentPages)
    }

    fun applyAnnotationToPage(pageIndex: Int, annotatedBitmap: Bitmap) {
        val sessionId = currentSessionId ?: return
        val sessionDir = scanCacheManager.getSessionDir(sessionId)
        val currentPages = _uiState.value.pages.toMutableList()
        if (pageIndex in currentPages.indices) {
            pushUndoSnapshot()
            val newFileName = "page_${pageIndex}_ann_${System.currentTimeMillis()}.jpg"
            val newFile = File(sessionDir, newFileName)
            newFile.outputStream().use { out ->
                annotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            currentPages[pageIndex] = currentPages[pageIndex].copy(
                id = newFileName,
                fileUri = Uri.fromFile(newFile),
                rotationTimestamp = System.currentTimeMillis()
            )
            _uiState.value = _uiState.value.copy(pages = currentPages)
        }
    }

    fun saveDocument(title: String, onComplete: () -> Unit) {
        val sessionId = currentSessionId ?: return
        val pages = _uiState.value.pages
        if (pages.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, saveProgress = 0f)

            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val pdfFile = File(documentsDir, "$title.pdf")
            
            pdfFile.outputStream().use { outputStream ->
                createPdfFromImagesUseCase.invoke(
                    pages = pages.map { Pair(it.fileUri, it.filterType) },
                    outputStream = outputStream,
                    password = _uiState.value.documentPassword,
                    metadata = _uiState.value.metadata.copy(title = title),
                    onProgress = { current, total ->
                        _uiState.value = _uiState.value.copy(saveProgress = current.toFloat() / total)
                    }
                )
            }

            // If we had an auto-saved document, delete it first (we're replacing it with the explicit save)
            val existingId = autoSavedDocumentId
            if (existingId != null) {
                val existingDoc = documentRepository.getDocumentById(existingId)
                if (existingDoc != null) {
                    try {
                        val oldFile = File(Uri.parse(existingDoc.fileUri).path!!)
                        if (oldFile.exists() && oldFile.absolutePath != pdfFile.absolutePath) {
                            oldFile.delete()
                        }
                    } catch (_: Exception) {}
                    documentRepository.deleteDocument(existingDoc)
                }
            }

            // Save new metadata to Room
            val documentEntity = DocumentEntity(
                title = title,
                dateCreated = System.currentTimeMillis(),
                pageCount = pages.size,
                fileUri = Uri.fromFile(pdfFile).toString(),
                fileSizeBytes = pdfFile.length(),
                thumbnailCachePath = "scans/" + scanCacheManager.getSessionDir(sessionId).name + "/" + pages.first().id
            )
            documentRepository.insertDocument(documentEntity)
            autoSavedDocumentId = null

            _uiState.value = _uiState.value.copy(isSaving = false)
            onComplete()
        }
    }

    fun discardDraft(onDiscarded: () -> Unit) {
        viewModelScope.launch {
            val existingId = autoSavedDocumentId
            if (existingId != null) {
                val existingDoc = documentRepository.getDocumentById(existingId)
                if (existingDoc != null) {
                    try {
                        val oldFile = File(Uri.parse(existingDoc.fileUri).path!!)
                        oldFile.delete()
                    } catch (_: Exception) {}
                    documentRepository.deleteDocument(existingDoc)
                }
                autoSavedDocumentId = null
            }
            currentSessionId?.let { sid ->
                scanCacheManager.clearSession(sid)
            }
            onDiscarded()
        }
    }
}
