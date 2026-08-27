package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.greatpdf.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import javax.inject.Inject

class ConvertTextToPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        documentTitle: String = "Text Document"
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val pdfDocument = PdfDocument()
            val pageWidth = 595 // A4 standard width (points)
            val pageHeight = 842 // A4 standard height (points)
            val marginLeft = 50f
            val marginRight = 50f
            val marginTop = 60f
            val marginBottom = 60f
            val contentWidth = pageWidth - marginLeft - marginRight

            val paint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val titlePaint = Paint().apply {
                color = 0xFF1A73E8.toInt()
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val pageNumPaint = Paint().apply {
                color = Color.GRAY
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val lineHeight = 18f
            var pageIndex = 1
            var currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
            var currentPage = pdfDocument.startPage(currentPageInfo)
            var canvas = currentPage.canvas

            var yPosition = marginTop

            fun startNewPage() {
                // Draw page number on footer of current page
                canvas.drawText("Page $pageIndex", pageWidth - marginRight - 40f, pageHeight - 30f, pageNumPaint)
                pdfDocument.finishPage(currentPage)
                
                pageIndex++
                currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
                currentPage = pdfDocument.startPage(currentPageInfo)
                canvas = currentPage.canvas
                yPosition = marginTop
            }

            fun wrapText(text: String): List<String> {
                val words = text.split(" ")
                val lines = mutableListOf<String>()
                var currentLine = StringBuilder()

                for (word in words) {
                    val candidate = if (currentLine.isEmpty()) word else "${currentLine} $word"
                    val measuredWidth = paint.measureText(candidate)
                    if (measuredWidth <= contentWidth) {
                        currentLine.append(if (currentLine.isEmpty()) word else " $word")
                    } else {
                        if (currentLine.isNotEmpty()) {
                            lines.add(currentLine.toString())
                            currentLine = StringBuilder(word)
                        } else {
                            // Single word is wider than contentWidth, break it by characters
                            lines.add(candidate)
                            currentLine = StringBuilder()
                        }
                    }
                }
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine.toString())
                }
                return lines.ifEmpty { listOf("") }
            }

            context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    var rawLine: String?
                    while (reader.readLine().also { rawLine = it } != null) {
                        val line = rawLine ?: ""
                        if (line.isBlank()) {
                            yPosition += lineHeight * 0.75f
                            if (yPosition > pageHeight - marginBottom) {
                                startNewPage()
                            }
                            continue
                        }

                        val wrappedLines = wrapText(line)
                        for (wrapped in wrappedLines) {
                            if (yPosition > pageHeight - marginBottom) {
                                startNewPage()
                            }
                            canvas.drawText(wrapped, marginLeft, yPosition, paint)
                            yPosition += lineHeight
                        }
                    }
                }
            } ?: return@withContext Result.failure(Exception("Cannot open source text file"))

            // Finish last page
            canvas.drawText("Page $pageIndex", pageWidth - marginRight - 40f, pageHeight - 30f, pageNumPaint)
            pdfDocument.finishPage(currentPage)

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()

            Result.success(outputFile)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }
}
