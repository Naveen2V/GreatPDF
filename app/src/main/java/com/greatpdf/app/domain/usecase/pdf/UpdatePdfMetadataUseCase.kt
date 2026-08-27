package com.greatpdf.app.domain.usecase.pdf

import com.greatpdf.app.di.IoDispatcher
import com.greatpdf.app.domain.model.PdfMetadata
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class UpdatePdfMetadataUseCase @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun readMetadata(file: File): PdfMetadata = withContext(ioDispatcher) {
        try {
            val pdDoc = PDDocument.load(file)
            val info = pdDoc.documentInformation
            val meta = PdfMetadata(
                title = info?.title ?: file.nameWithoutExtension,
                author = info?.author ?: "",
                subject = info?.subject ?: "",
                keywords = info?.keywords ?: ""
            )
            pdDoc.close()
            meta
        } catch (e: Exception) {
            e.printStackTrace()
            PdfMetadata(title = file.nameWithoutExtension)
        }
    }

    suspend operator fun invoke(
        file: File,
        metadata: PdfMetadata
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val pdDoc = PDDocument.load(file)
            val info = pdDoc.documentInformation ?: PDDocumentInformation().also {
                pdDoc.documentInformation = it
            }

            if (metadata.title.isNotBlank()) {
                info.title = metadata.title.trim()
            }
            info.author = metadata.author.trim()
            info.subject = metadata.subject.trim()
            info.keywords = metadata.keywords.trim()
            info.creator = "GreatPDF"

            val parentDir = file.parentFile ?: return@withContext Result.failure(Exception("Parent directory not found"))
            val newFileName = if (metadata.title.isNotBlank()) {
                "${metadata.title.trim()}.pdf"
            } else {
                file.name
            }
            val targetFile = File(parentDir, newFileName)
            val tempFile = File(parentDir, "temp_${System.currentTimeMillis()}_${file.name}")

            tempFile.outputStream().use { out ->
                pdDoc.save(out)
            }
            pdDoc.close()

            if (file.exists() && file.absolutePath != targetFile.absolutePath) {
                file.delete()
            }
            if (targetFile.exists() && targetFile.absolutePath != tempFile.absolutePath) {
                targetFile.delete()
            }
            tempFile.renameTo(targetFile)

            Result.success(targetFile)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
