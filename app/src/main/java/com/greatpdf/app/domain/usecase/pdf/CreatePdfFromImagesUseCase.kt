package com.greatpdf.app.domain.usecase.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.net.Uri
import android.graphics.ColorMatrixColorFilter
import com.greatpdf.app.domain.model.ColorFilters
import com.greatpdf.app.domain.model.ImageFilterType
import com.greatpdf.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject

/**
 * Creates a standard PDF from a list of scanned image URIs.
 * Uses native android.graphics.pdf.PdfDocument for speed and low memory usage.
 *
 * MEMORY SAFETY: Loads, draws, and recycles ONE bitmap at a time.
 */
class CreatePdfFromImagesUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        pages: List<Pair<Uri, ImageFilterType>>,
        outputStream: OutputStream,
        password: String? = null,
        metadata: com.greatpdf.app.domain.model.PdfMetadata? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ) = withContext(ioDispatcher) {
        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, pageData ->
                val uri = pageData.first
                val filterType = pageData.second
                onProgress(index + 1, pages.size)

                // Decode at reasonable resolution for PDF (max 1080px on longest side)
                var bitmap = decodeSampledBitmap(uri, MAX_PDF_DIMENSION, MAX_PDF_DIMENSION)
                    ?: return@forEachIndexed

                // Precisely scale down if it's still too large to drastically save PDF size
                val maxDim = Math.max(bitmap.width, bitmap.height)
                if (maxDim > MAX_PDF_DIMENSION) {
                    val scale = MAX_PDF_DIMENSION.toFloat() / maxDim
                    val newWidth = (bitmap.width * scale).toInt()
                    val newHeight = (bitmap.height * scale).toInt()
                    val scaledBitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
                    if (scaledBitmap != bitmap) {
                        bitmap.recycle()
                        bitmap = scaledBitmap
                    }
                }

                val pageInfo = PdfDocument.PageInfo.Builder(
                    bitmap.width, bitmap.height, index + 1
                ).create()

                val page = pdfDocument.startPage(pageInfo)
                val paint = Paint()
                if (filterType != ImageFilterType.ORIGINAL) {
                    paint.colorFilter = ColorMatrixColorFilter(ColorFilters.getAndroidMatrix(filterType))
                }
                page.canvas.drawBitmap(bitmap, 0f, 0f, paint)
                pdfDocument.finishPage(page)

                // CRITICAL: Free memory immediately after each page
                bitmap.recycle()
            }

            val needsPdfBoxProcessing = !password.isNullOrBlank() || metadata != null
            if (needsPdfBoxProcessing) {
                val tempPdf = java.io.File(context.cacheDir, "temp_post_${System.currentTimeMillis()}.pdf")
                tempPdf.outputStream().use { tempOut ->
                    pdfDocument.writeTo(tempOut)
                }
                pdfDocument.close()

                val pdDoc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(tempPdf)
                try {
                    // Set metadata if provided
                    if (metadata != null) {
                        val info = pdDoc.documentInformation ?: com.tom_roush.pdfbox.pdmodel.PDDocumentInformation().also {
                            pdDoc.documentInformation = it
                        }
                        if (metadata.title.isNotBlank()) info.title = metadata.title.trim()
                        if (metadata.author.isNotBlank()) info.author = metadata.author.trim()
                        if (metadata.subject.isNotBlank()) info.subject = metadata.subject.trim()
                        if (metadata.keywords.isNotBlank()) info.keywords = metadata.keywords.trim()
                        info.creator = "GreatPDF"
                    }

                    // Set password protection if provided
                    if (!password.isNullOrBlank()) {
                        val ap = com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission()
                        val spp = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(password, password, ap).apply {
                            encryptionKeyLength = 128
                            permissions = ap
                        }
                        pdDoc.protect(spp)
                    }

                    pdDoc.save(outputStream)
                } finally {
                    pdDoc.close()
                    tempPdf.delete()
                }
            } else {
                pdfDocument.writeTo(outputStream)
                pdfDocument.close()
            }
        } catch (e: Exception) {
            try { pdfDocument.close() } catch (_: Exception) {}
            throw e
        }
    }

    private fun decodeSampledBitmap(uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        // First pass: get dimensions without loading pixels
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }

        // Calculate inSampleSize
        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
        options.inJustDecodeBounds = false

        // Second pass: decode with downsampling
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    companion object {
        private const val MAX_PDF_DIMENSION = 1080
    }
}
