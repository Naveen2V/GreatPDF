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
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject

class MergePdfsUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val documentRepository: DocumentRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        pdfUris: List<Uri>,
        title: String
    ): Result<Int> = withContext(ioDispatcher) {
        val scratchDir = File(context.cacheDir, "pdf_merge_scratch").apply { mkdirs() }
        var targetDoc: PDDocument? = null
        try {
            if (pdfUris.size < 2) {
                return@withContext Result.failure(IllegalArgumentException("Please select at least 2 PDFs to merge."))
            }

            val sessionId = UUID.randomUUID().toString()
            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = title.ifBlank { "Merged_${System.currentTimeMillis()}" }
            val outputFile = File(documentsDir, "$cleanTitle.pdf")

            // Use disk-backed memory settings so large PDFs don't trigger OutOfMemoryError
            val memorySetting = MemoryUsageSetting.setupMixed(8 * 1024 * 1024).setTempDir(scratchDir)

            targetDoc = PDDocument(memorySetting)
            val merger = PDFMergerUtility()

            // Iteratively load, append, and immediately close each source document
            for (uri in pdfUris) {
                var srcStream: InputStream? = null
                var srcDoc: PDDocument? = null
                try {
                    srcStream = context.contentResolver.openInputStream(uri)
                        ?: return@withContext Result.failure(Exception("Cannot open stream for PDF: $uri"))
                    srcDoc = PDDocument.load(srcStream, memorySetting)
                    merger.appendDocument(targetDoc, srcDoc)
                } finally {
                    try { srcDoc?.close() } catch (_: Exception) {}
                    try { srcStream?.close() } catch (_: Exception) {}
                }
            }

            // Save final merged document
            outputFile.outputStream().use { out ->
                targetDoc.save(out)
            }
            targetDoc.close()
            targetDoc = null

            // Calculate page count and render first page thumbnail using PdfRenderer
            var pageCount = 0
            val sessionDir = scanCacheManager.getSessionDir(sessionId)

            val pfd = ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    pageCount = renderer.pageCount
                    if (pageCount > 0) {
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
                pageCount = pageCount,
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
            Result.failure(Exception("Not enough memory to merge these large files. Try merging fewer PDFs at a time."))
        } finally {
            try { targetDoc?.close() } catch (_: Exception) {}
            try { scratchDir.deleteRecursively() } catch (_: Exception) {}
        }
    }
}
