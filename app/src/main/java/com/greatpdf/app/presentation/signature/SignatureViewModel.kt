package com.greatpdf.app.presentation.signature

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.domain.usecase.pdf.SignPdfUseCase
import com.greatpdf.app.domain.usecase.pdf.SignaturePlacement
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class SignatureStep {
    SELECT_FILE,
    CREATE_SIGNATURE,
    PLACE_SIGNATURE
}

enum class SignatureCreationMode {
    DRAW,
    TYPE
}

data class SignatureUiState(
    val step: SignatureStep = SignatureStep.SELECT_FILE,
    val creationMode: SignatureCreationMode = SignatureCreationMode.DRAW,
    val sourcePdfUri: Uri? = null,
    val sourcePdfTitle: String = "Document",
    val signatureBitmap: Bitmap? = null,
    val placement: SignaturePlacement = SignaturePlacement(0, 0.5f, 0.75f, 0.35f, 0.15f),
    val isSigning: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SignatureViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentRepository: DocumentRepository,
    private val signPdfUseCase: SignPdfUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SignatureUiState())
    val uiState = _uiState.asStateFlow()

    fun initFromArgs(documentId: Int?, fileUriStr: String?) {
        viewModelScope.launch {
            if (documentId != null && documentId != 0) {
                val doc = documentRepository.getDocumentById(documentId)
                if (doc != null) {
                    _uiState.value = _uiState.value.copy(
                        sourcePdfUri = Uri.parse(doc.fileUri),
                        sourcePdfTitle = doc.title,
                        step = SignatureStep.CREATE_SIGNATURE
                    )
                    return@launch
                }
            }
            if (fileUriStr != null) {
                val uri = Uri.parse(fileUriStr)
                val name = queryFileName(uri)
                _uiState.value = _uiState.value.copy(
                    sourcePdfUri = uri,
                    sourcePdfTitle = name.removeSuffix(".pdf"),
                    step = SignatureStep.CREATE_SIGNATURE
                )
            }
        }
    }

    fun setSourcePdf(uri: Uri) {
        viewModelScope.launch {
            val name = queryFileName(uri)
            _uiState.value = _uiState.value.copy(
                sourcePdfUri = uri,
                sourcePdfTitle = name.removeSuffix(".pdf"),
                step = SignatureStep.CREATE_SIGNATURE
            )
        }
    }

    fun setCreationMode(mode: SignatureCreationMode) {
        _uiState.value = _uiState.value.copy(creationMode = mode)
    }

    fun setSignatureBitmap(bitmap: Bitmap) {
        _uiState.value = _uiState.value.copy(
            signatureBitmap = bitmap,
            step = SignatureStep.PLACE_SIGNATURE
        )
    }

    fun setPlacement(placement: SignaturePlacement) {
        _uiState.value = _uiState.value.copy(placement = placement)
    }

    fun backToCreateSignature() {
        _uiState.value = _uiState.value.copy(step = SignatureStep.CREATE_SIGNATURE)
    }

    fun signDocument(onSuccess: (documentId: Int) -> Unit) {
        val uri = _uiState.value.sourcePdfUri ?: return
        val signature = _uiState.value.signatureBitmap ?: return
        val placement = _uiState.value.placement
        val title = "${_uiState.value.sourcePdfTitle}_signed"

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSigning = true, error = null)
            val result = signPdfUseCase(
                sourceUri = uri,
                signatureBitmap = signature,
                placement = placement,
                title = title
            )
            _uiState.value = _uiState.value.copy(isSigning = false)
            result.onSuccess { docId ->
                onSuccess(docId)
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(error = e.message ?: "Failed to sign PDF")
            }
        }
    }

    private suspend fun queryFileName(uri: Uri): String = withContext(Dispatchers.IO) {
        var name = "Document.pdf"
        try {
            if (uri.scheme == "file") {
                name = File(uri.path ?: "").name
            } else {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx != -1) {
                        name = cursor.getString(nameIdx) ?: name
                    }
                }
            }
        } catch (_: Exception) {}
        name
    }
}
