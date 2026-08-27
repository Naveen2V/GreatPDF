package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.greatpdf.app.di.IoDispatcher
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

class ConvertPdfToTextUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<File> = withContext(ioDispatcher) {
        try {
            var extractedText = ""

            // 1. Try PDFBox text extraction
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    val document = PDDocument.load(inputStream)
                    val stripper = PDFTextStripper()
                    extractedText = stripper.getText(document)
                    document.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 2. If text is empty or blank, fallback to on-device ML Kit OCR
            if (extractedText.isBlank()) {
                val pfd = if (sourceUri.scheme == "file") {
                    ParcelFileDescriptor.open(File(sourceUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(sourceUri, "r")
                }

                pfd?.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        val sb = StringBuilder()
                        val pageCount = renderer.pageCount

                        for (i in 0 until pageCount) {
                            onProgress(i + 1, pageCount)
                            val page = renderer.openPage(i)
                            val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()

                            val inputImage = InputImage.fromBitmap(bitmap, 0)
                            val result = Tasks.await(recognizer.process(inputImage))
                            if (result.text.isNotBlank()) {
                                sb.append(result.text.trim()).append("\n\n")
                            }
                            bitmap.recycle()
                        }
                        extractedText = sb.toString().trim()
                    }
                }
            }

            if (extractedText.isBlank()) {
                extractedText = "No readable text detected in this PDF."
            }

            outputFile.parentFile?.mkdirs()
            outputFile.writeText(extractedText)
            Result.success(outputFile)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
