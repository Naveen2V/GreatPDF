package com.greatpdf.app.domain.usecase.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.di.IoDispatcher
import com.greatpdf.app.domain.repository.DocumentRepository
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class SignaturePlacement(
    val pageIndex: Int, // 0-based
    val normalizedX: Float, // 0.0 .. 1.0 from left
    val normalizedY: Float, // 0.0 .. 1.0 from top
    val normalizedWidth: Float, // 0.0 .. 1.0 width fraction
    val normalizedHeight: Float // 0.0 .. 1.0 height fraction
)

class SignPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val documentRepository: DocumentRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement,
        title: String
    ): Result<Int> = withContext(ioDispatcher) {
        val scratchDir = File(context.cacheDir, "pdf_sign_scratch").apply { mkdirs() }
        var doc: PDDocument? = null
        try {
            val memorySetting = MemoryUsageSetting.setupMixed(8 * 1024 * 1024).setTempDir(scratchDir)
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(Exception("Cannot open PDF file: $sourceUri"))

            doc = PDDocument.load(inputStream, memorySetting)
            val totalPages = doc.numberOfPages
            if (placement.pageIndex !in 0 until totalPages) {
                return@withContext Result.failure(IllegalArgumentException("Target page index out of range."))
            }

            val targetPage = doc.getPage(placement.pageIndex)
            val box = targetPage.cropBox ?: targetPage.mediaBox
            val pageWidth = box.width
            val pageHeight = box.height

            // Calculate PDF coordinates (PDF origin is bottom-left)
            val pdfX = box.lowerLeftX + (placement.normalizedX * pageWidth)
            val pdfWidth = (placement.normalizedWidth * pageWidth).coerceAtLeast(10f)
            val pdfHeight = (placement.normalizedHeight * pageHeight).coerceAtLeast(10f)
            val pdfY = box.lowerLeftY + pageHeight - (placement.normalizedY * pageHeight) - pdfHeight

            // Embed transparent signature image
            val pdImage = LosslessFactory.createFromImage(doc, signatureBitmap)
            val contentStream = PDPageContentStream(
                doc,
                targetPage,
                PDPageContentStream.AppendMode.APPEND,
                true,
                true
            )
            contentStream.drawImage(pdImage, pdfX, pdfY, pdfWidth, pdfHeight)
            contentStream.close()

            // Save output file
            val sessionId = UUID.randomUUID().toString()
            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = title.ifBlank { "Signed_${System.currentTimeMillis()}" }
            val outputFile = File(documentsDir, "$cleanTitle.pdf")

            outputFile.outputStream().use { out ->
                doc.save(out)
            }

            // Render first page thumbnail
            val sessionDir = scanCacheManager.getSessionDir(sessionId)
            val pfd = ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val width = page.width
                        val height = page.height
                        val scale = 600f / maxOf(width, height).coerceAtLeast(1)
                        val bmpW = (width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val thumbnailFile = File(sessionDir, "page_0.jpg")
                        thumbnailFile.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        }
                        bitmap.recycle()
                    }
                }
            }

            val thumbnailRelativePath = "scans/$sessionId/page_0.jpg"

            val documentEntity = DocumentEntity(
                title = cleanTitle,
                dateCreated = System.currentTimeMillis(),
                pageCount = doc.numberOfPages,
                fileUri = Uri.fromFile(outputFile).toString(),
                fileSizeBytes = outputFile.length(),
                thumbnailCachePath = thumbnailRelativePath
            )

            val insertedId = documentRepository.insertDocument(documentEntity)
            Result.success(insertedId.toInt())
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            try { doc?.close() } catch (_: Exception) {}
            try { scratchDir.deleteRecursively() } catch (_: Exception) {}
        }
    }
}
