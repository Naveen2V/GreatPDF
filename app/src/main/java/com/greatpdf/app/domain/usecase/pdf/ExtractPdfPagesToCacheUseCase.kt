package com.greatpdf.app.domain.usecase.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.greatpdf.app.data.local.cache.ScanCacheManager
import com.greatpdf.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class ExtractPdfPagesToCacheUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanCacheManager: ScanCacheManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        pdfUri: Uri,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<String> = withContext(ioDispatcher) {
        var tempFile: File? = null
        try {
            val sessionId = scanCacheManager.createScanSession()

            // Open descriptor from content resolver or copy to temp if needed
            val pfd: ParcelFileDescriptor = if (pdfUri.scheme == "file") {
                ParcelFileDescriptor.open(File(pdfUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(pdfUri, "r")
                    ?: run {
                        // Fallback copy to temp
                        val temp = File(context.cacheDir, "temp_import_${System.currentTimeMillis()}.pdf")
                        tempFile = temp
                        context.contentResolver.openInputStream(pdfUri)?.use { input ->
                            temp.outputStream().use { output -> input.copyTo(output) }
                        }
                        ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
            }

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = renderer.pageCount
                    if (pageCount == 0) {
                        return@withContext Result.failure(Exception("PDF has no pages"))
                    }

                    for (i in 0 until pageCount) {
                        onProgress(i + 1, pageCount)
                        val page = renderer.openPage(i)
                        val width = page.width
                        val height = page.height

                        // Max 1600px on longest side for optimal balance of sharpness and memory
                        val scale = 1600f / maxOf(width, height).coerceAtLeast(1)
                        val bmpW = (width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (height * scale).toInt().coerceAtLeast(1)

                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        scanCacheManager.cacheBitmap(sessionId, bitmap, i)
                        bitmap.recycle()
                    }
                }
            }

            Result.success(sessionId)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        } finally {
            tempFile?.delete()
        }
    }
}
