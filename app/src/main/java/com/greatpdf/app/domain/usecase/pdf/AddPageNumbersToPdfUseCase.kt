package com.greatpdf.app.domain.usecase.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.di.IoDispatcher
import com.greatpdf.app.domain.repository.DocumentRepository
import com.greatpdf.app.presentation.editor.components.PageNumberFormat
import com.greatpdf.app.presentation.editor.components.PageNumberPosition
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

class AddPageNumbersToPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    private val documentRepository: DocumentRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        position: PageNumberPosition = PageNumberPosition.BOTTOM_CENTER,
        format: PageNumberFormat = PageNumberFormat.PAGE_X_OF_Y,
        outputTitle: String = "Numbered Document"
    ): Result<Int> = withContext(ioDispatcher) {
        var tempFile: File? = null
        var targetDoc: PDDocument? = null
        try {
            targetDoc = PDDocument()

            val pfd: ParcelFileDescriptor = if (sourceUri.scheme == "file") {
                ParcelFileDescriptor.open(File(sourceUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(sourceUri, "r")
                    ?: run {
                        val temp = File(context.cacheDir, "temp_pn_${System.currentTimeMillis()}.pdf")
                        tempFile = temp
                        context.contentResolver.openInputStream(sourceUri)?.use { input ->
                            temp.outputStream().use { output -> input.copyTo(output) }
                        }
                        ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
            }

            var totalPages = 0

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    totalPages = renderer.pageCount
                    if (totalPages == 0) return@withContext Result.failure(Exception("PDF contains no pages"))

                    for (i in 0 until totalPages) {
                        val page = renderer.openPage(i)
                        val origW = page.width
                        val origH = page.height

                        // Render page to bitmap
                        val scale = 1600f / maxOf(origW, origH).coerceAtLeast(1)
                        val bmpW = (origW * scale).toInt().coerceAtLeast(1)
                        val bmpH = (origH * scale).toInt().coerceAtLeast(1)

                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        // Calculate label text
                        val labelText = when (format) {
                            PageNumberFormat.PAGE_X_OF_Y -> "Page ${i + 1} of $totalPages"
                            PageNumberFormat.X_OF_Y -> "${i + 1} / $totalPages"
                            PageNumberFormat.NUMBER_ONLY -> "${i + 1}"
                        }

                        val canvas = Canvas(bitmap)
                        val paint = Paint().apply {
                            color = Color.DKGRAY
                            textSize = 28f
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            isAntiAlias = true
                        }

                        val textWidth = paint.measureText(labelText)
                        val textHeight = 28f
                        val padX = 50f
                        val padY = 50f

                        val (x, y) = when (position) {
                            PageNumberPosition.BOTTOM_CENTER -> (bmpW - textWidth) / 2f to (bmpH - padY)
                            PageNumberPosition.BOTTOM_RIGHT -> (bmpW - textWidth - padX) to (bmpH - padY)
                            PageNumberPosition.BOTTOM_LEFT -> padX to (bmpH - padY)
                            PageNumberPosition.TOP_RIGHT -> (bmpW - textWidth - padX) to (padY + textHeight)
                            PageNumberPosition.TOP_CENTER -> (bmpW - textWidth) / 2f to (padY + textHeight)
                        }

                        canvas.drawText(labelText, x, y, paint)

                        // Add to PDDocument
                        val pdfPageWidth = (origW * 72f / 150f).coerceAtLeast(200f)
                        val pdfPageHeight = (origH * 72f / 150f).coerceAtLeast(200f)
                        val pdPage = PDPage(PDRectangle(pdfPageWidth, pdfPageHeight))
                        targetDoc.addPage(pdPage)

                        val pdImage = JPEGFactory.createFromImage(targetDoc, bitmap, 0.90f)
                        val contentStream = PDPageContentStream(targetDoc, pdPage)
                        contentStream.drawImage(pdImage, 0f, 0f, pdfPageWidth, pdfPageHeight)
                        contentStream.close()

                        bitmap.recycle()
                    }
                }
            }

            val sessionId = UUID.randomUUID().toString()
            val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanTitle = outputTitle.ifBlank { "Numbered_${System.currentTimeMillis()}" }
            val outputFile = File(documentsDir, "$cleanTitle.pdf")

            outputFile.outputStream().use { out ->
                targetDoc.save(out)
            }
            targetDoc.close()
            targetDoc = null

            // Generate thumbnail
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
                        bmp.eraseColor(Color.WHITE)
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
                fileSizeBytes = outputFile.length(),
                thumbnailCachePath = thumbnailRelativePath
            )

            val insertedId = documentRepository.insertDocument(documentEntity)
            Result.success(insertedId.toInt())
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            try { targetDoc?.close() } catch (_: Exception) {}
            tempFile?.delete()
        }
    }
}
