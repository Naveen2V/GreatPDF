package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.net.Uri
import com.greatpdf.app.di.IoDispatcher
import com.greatpdf.app.domain.model.ConversionType
import com.greatpdf.app.domain.usecase.pdf.ExtractPdfPagesToCacheUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class ConversionOutput(
    val type: ConversionType,
    val outputFile: File? = null,
    val imageFiles: List<File> = emptyList(),
    val scanSessionId: String? = null
)

class ConvertDocumentUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val convertTextToPdfUseCase: ConvertTextToPdfUseCase,
    private val convertDocxToPdfUseCase: ConvertDocxToPdfUseCase,
    private val convertExcelToPdfUseCase: ConvertExcelToPdfUseCase,
    private val convertPdfToTextUseCase: ConvertPdfToTextUseCase,
    private val convertPdfToImagesUseCase: ConvertPdfToImagesUseCase,
    private val convertPdfToDocxUseCase: ConvertPdfToDocxUseCase,
    private val convertPdfToExcelUseCase: ConvertPdfToExcelUseCase,
    private val extractPdfPagesToCacheUseCase: ExtractPdfPagesToCacheUseCase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        type: ConversionType,
        sourceUri: Uri,
        customTitle: String? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<ConversionOutput> = withContext(ioDispatcher) {
        try {
            val originalName = com.greatpdf.app.utils.FileUtils.getFileName(context, sourceUri)
            val baseTitle = when {
                !customTitle.isNullOrBlank() -> customTitle.trim()
                !originalName.isNullOrBlank() -> originalName.substringBeforeLast(".")
                else -> "Document"
            }

            val convertedDir = File(context.filesDir, "converted").apply { mkdirs() }

            when (type) {
                ConversionType.TXT_TO_PDF -> {
                    val pdfFile = File(convertedDir, "$baseTitle.pdf")
                    val result = convertTextToPdfUseCase(sourceUri, pdfFile, baseTitle)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)

                    // Extract converted PDF pages into edit scan session
                    val sessionResult = extractPdfPagesToCacheUseCase(Uri.fromFile(pdfFile), onProgress)
                    val sessionId = sessionResult.getOrNull()
                    Result.success(ConversionOutput(type = type, outputFile = pdfFile, scanSessionId = sessionId))
                }

                ConversionType.DOCX_TO_PDF -> {
                    val pdfFile = File(convertedDir, "$baseTitle.pdf")
                    val result = convertDocxToPdfUseCase(sourceUri, pdfFile, baseTitle)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)

                    // Extract converted PDF pages into edit scan session
                    val sessionResult = extractPdfPagesToCacheUseCase(Uri.fromFile(pdfFile), onProgress)
                    val sessionId = sessionResult.getOrNull()
                    Result.success(ConversionOutput(type = type, outputFile = pdfFile, scanSessionId = sessionId))
                }

                ConversionType.XLSX_TO_PDF -> {
                    val pdfFile = File(convertedDir, "$baseTitle.pdf")
                    val result = convertExcelToPdfUseCase(sourceUri, pdfFile, baseTitle)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)

                    // Extract converted PDF pages into edit scan session
                    val sessionResult = extractPdfPagesToCacheUseCase(Uri.fromFile(pdfFile), onProgress)
                    val sessionId = sessionResult.getOrNull()
                    Result.success(ConversionOutput(type = type, outputFile = pdfFile, scanSessionId = sessionId))
                }

                ConversionType.PDF_TO_TXT -> {
                    val txtFile = File(convertedDir, "$baseTitle.txt")
                    val result = convertPdfToTextUseCase(sourceUri, txtFile, onProgress)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)
                    Result.success(ConversionOutput(type = type, outputFile = txtFile))
                }

                ConversionType.PDF_TO_IMAGES -> {
                    val imagesDir = File(convertedDir, "${baseTitle}_images").apply { mkdirs() }
                    val result = convertPdfToImagesUseCase(sourceUri, imagesDir, baseName = baseTitle, onProgress = onProgress)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)
                    Result.success(ConversionOutput(type = type, imageFiles = result.getOrNull() ?: emptyList()))
                }

                ConversionType.PDF_TO_DOCX -> {
                    val docxFile = File(convertedDir, "$baseTitle.docx")
                    val result = convertPdfToDocxUseCase(sourceUri, docxFile, baseTitle)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)
                    Result.success(ConversionOutput(type = type, outputFile = docxFile))
                }

                ConversionType.PDF_TO_XLSX -> {
                    val xlsxFile = File(convertedDir, "$baseTitle.xlsx")
                    val result = convertPdfToExcelUseCase(sourceUri, xlsxFile, baseTitle)
                    if (result.isFailure) return@withContext Result.failure(result.exceptionOrNull()!!)
                    Result.success(ConversionOutput(type = type, outputFile = xlsxFile))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
