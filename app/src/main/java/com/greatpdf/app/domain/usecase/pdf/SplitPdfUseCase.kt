package com.greatpdf.app.domain.usecase.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.di.IoDispatcher
import com.greatpdf.app.domain.repository.DocumentRepository
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

class SplitPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val documentRepository: DocumentRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    /**
     * Extracts the specified 0-based page indices from the source PDF into a new PDF document.
     */
    suspend fun extractPages(
        sourceUri: Uri,
        pageIndices: List<Int>,
        title: String
    ): Result<Int> = withContext(ioDispatcher) {
        val scratchDir = File(context.cacheDir, "pdf_split_scratch").apply { mkdirs() }
        var srcDoc: PDDocument? = null
        var newDoc: PDDocument? = null
        try {
            if (pageIndices.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Please select at least 1 page to extract."))
            }

            val memorySetting = MemoryUsageSetting.setupMixed(8 * 1024 * 1024).setTempDir(scratchDir)

            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(Exception("Cannot open source PDF: $sourceUri"))

            srcDoc = PDDocument.load(inputStream, memorySetting)
            newDoc = PDDocument(memorySetting)

            val sortedIndices = pageIndices.filter { it in 0 until srcDoc.numberOfPages }
            if (sortedIndices.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Selected pages are out of range."))
            }

            for (index in sortedIndices) {
                newDoc.addPage(srcDoc.getPage(index))
            }

            val sessionId = UUID.randomUUID().toString()
            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = title.ifBlank { "Split_${System.currentTimeMillis()}" }
            val outputFile = File(documentsDir, "$cleanTitle.pdf")

            outputFile.outputStream().use { out ->
                newDoc.save(out)
            }

            // Render first page thumbnail using PdfRenderer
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
                pageCount = newDoc.numberOfPages,
                fileUri = Uri.fromFile(outputFile).toString(),
                fileSizeBytes = outputFile.length(),
                thumbnailCachePath = thumbnailRelativePath
            )

            val insertedId = documentRepository.insertDocument(documentEntity)
            Result.success(insertedId.toInt())
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } catch (oom: OutOfMemoryError) {
            oom.printStackTrace()
            Result.failure(Exception("Not enough memory to split this file."))
        } finally {
            try { srcDoc?.close() } catch (_: Exception) {}
            try { newDoc?.close() } catch (_: Exception) {}
            try { scratchDir.deleteRecursively() } catch (_: Exception) {}
        }
    }
}
