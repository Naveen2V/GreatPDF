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
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

enum class CompressionLevel(
    val title: String,
    val description: String,
    val maxDimension: Int,
    val jpegQuality: Float // 0.0 to 1.0
) {
    HIGH(
        title = "High Compression",
        description = "Smallest file size • Best for Email & WhatsApp",
        maxDimension = 1000,
        jpegQuality = 0.60f
    ),
    MEDIUM(
        title = "Medium Compression",
        description = "Balanced quality and file size (Recommended)",
        maxDimension = 1280,
        jpegQuality = 0.75f
    ),
    LOW(
        title = "Low Compression",
        description = "High visual quality with moderate size reduction",
        maxDimension = 1600,
        jpegQuality = 0.85f
    )
}

data class CompressResult(
    val documentId: Int,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val reductionPercent: Int
)

class CompressPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val documentRepository: DocumentRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        level: CompressionLevel,
        title: String,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<CompressResult> = withContext(ioDispatcher) {
        val scratchDir = File(context.cacheDir, "pdf_compress_scratch").apply { mkdirs() }
        var targetDoc: PDDocument? = null
        var tempFile: File? = null
        try {
            val memorySetting = MemoryUsageSetting.setupMixed(8 * 1024 * 1024).setTempDir(scratchDir)
            targetDoc = PDDocument(memorySetting)

            val pfd: ParcelFileDescriptor = if (sourceUri.scheme == "file") {
                ParcelFileDescriptor.open(File(sourceUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(sourceUri, "r")
                    ?: run {
                        val temp = File(context.cacheDir, "temp_compress_${System.currentTimeMillis()}.pdf")
                        tempFile = temp
                        context.contentResolver.openInputStream(sourceUri)?.use { input ->
                            temp.outputStream().use { output -> input.copyTo(output) }
                        }
                        ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
            }

            val originalSize = pfd.statSize.coerceAtLeast(0)
            var totalPages = 0

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    totalPages = renderer.pageCount
                    if (totalPages == 0) {
                        return@withContext Result.failure(Exception("PDF contains no pages."))
                    }

                    for (i in 0 until totalPages) {
                        onProgress(i + 1, totalPages)
                        val page = renderer.openPage(i)
                        val origW = page.width
                        val origH = page.height

                        // Calculate scale to fit maxDimension
                        val scale = level.maxDimension.toFloat() / maxOf(origW, origH).coerceAtLeast(1)
                        val targetW = (origW * scale).toInt().coerceAtLeast(1)
                        val targetH = (origH * scale).toInt().coerceAtLeast(1)

                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        // A4 or source aspect ratio in PDF points (72 DPI)
                        val pdfPageWidth = (origW * 72f / 150f).coerceAtLeast(200f)
                        val pdfPageHeight = (origH * 72f / 150f).coerceAtLeast(200f)

                        val pdPage = PDPage(PDRectangle(pdfPageWidth, pdfPageHeight))
                        targetDoc.addPage(pdPage)

                        // Embed compressed JPEG
                        val pdImage = JPEGFactory.createFromImage(targetDoc, bitmap, level.jpegQuality)
                        val contentStream = PDPageContentStream(targetDoc, pdPage)
                        contentStream.drawImage(pdImage, 0f, 0f, pdfPageWidth, pdfPageHeight)
                        contentStream.close()

                        bitmap.recycle()
                    }
                }
            }

            val sessionId = UUID.randomUUID().toString()
            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = title.ifBlank { "Compressed_${System.currentTimeMillis()}" }
            val outputFile = File(documentsDir, "$cleanTitle.pdf")

            outputFile.outputStream().use { out ->
                targetDoc.save(out)
            }
            targetDoc.close()
            targetDoc = null

            val compressedSize = outputFile.length()
            val reductionPercent = if (originalSize > 0 && compressedSize < originalSize) {
                (((originalSize - compressedSize).toDouble() / originalSize) * 100).toInt()
            } else {
                0
            }

            // Generate thumbnail from page 0
            val sessionDir = scanCacheManager.getSessionDir(sessionId)
            val thumbPfd = ParcelFileDescriptor.open(outputFile, ParcelFileDescriptor.MODE_READ_ONLY)
            thumbPfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val scale = 600f / maxOf(page.width, page.height).coerceAtLeast(1)
                        val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val thumbnailFile = File(sessionDir, "page_0.jpg")
                        thumbnailFile.outputStream().use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        }
                        bmp.recycle()
                    }
                }
            }

            val thumbnailRelativePath = "scans/$sessionId/page_0.jpg"

            val documentEntity = DocumentEntity(
                title = cleanTitle,
                dateCreated = System.currentTimeMillis(),
                pageCount = totalPages,
                fileUri = Uri.fromFile(outputFile).toString(),
                fileSizeBytes = compressedSize,
                thumbnailCachePath = thumbnailRelativePath
            )

            val insertedId = documentRepository.insertDocument(documentEntity)
            Result.success(
                CompressResult(
                    documentId = insertedId.toInt(),
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = compressedSize,
                    reductionPercent = reductionPercent
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            try { targetDoc?.close() } catch (_: Exception) {}
            try { scratchDir.deleteRecursively() } catch (_: Exception) {}
            tempFile?.delete()
        }
    }
}
