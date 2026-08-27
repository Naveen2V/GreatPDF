package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.greatpdf.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

class ConvertPdfToImagesUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputDir: File,
        baseName: String = "page",
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<List<File>> = withContext(ioDispatcher) {
        try {
            outputDir.mkdirs()
            val imageFiles = mutableListOf<File>()

            val pfd = if (sourceUri.scheme == "file") {
                ParcelFileDescriptor.open(File(sourceUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(sourceUri, "r")
            } ?: return@withContext Result.failure(Exception("Cannot open PDF file"))

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = renderer.pageCount
                    if (pageCount == 0) {
                        return@withContext Result.failure(Exception("PDF contains no pages"))
                    }

                    for (i in 0 until pageCount) {
                        onProgress(i + 1, pageCount)
                        val page = renderer.openPage(i)
                        
                        // Render at 2x resolution for high crispness
                        val scale = 2.0f
                        val bmpW = (page.width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (page.height * scale).toInt().coerceAtLeast(1)

                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val imageFile = File(outputDir, "${baseName}_${i + 1}.png")
                        FileOutputStream(imageFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        bitmap.recycle()
                        imageFiles.add(imageFile)
                    }
                }
            }

            Result.success(imageFiles)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
