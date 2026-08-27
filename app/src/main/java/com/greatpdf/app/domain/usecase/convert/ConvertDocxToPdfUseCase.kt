package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.greatpdf.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject

class ConvertDocxToPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        documentTitle: String = "Word Document"
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val pdfDocument = PdfDocument()
            val pageWidth = 595 // A4 width
            val pageHeight = 842 // A4 height
            val marginLeft = 48f
            val marginRight = 48f
            val marginTop = 54f
            val marginBottom = 54f
            val contentWidth = pageWidth - marginLeft - marginRight

            val bodyPaint = Paint().apply {
                color = 0xFF212121.toInt()
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val heading1Paint = Paint().apply {
                color = 0xFF1565C0.toInt()
                textSize = 17f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val heading2Paint = Paint().apply {
                color = 0xFF283593.toInt()
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val tableHeaderPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val tableCellPaint = Paint().apply {
                color = 0xFF333333.toInt()
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val tableBorderPaint = Paint().apply {
                color = 0xFFCCCCCC.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1f
                isAntiAlias = true
            }

            val tableHeaderBgPaint = Paint().apply {
                color = 0xFFECEFF1.toInt()
                style = Paint.Style.FILL
            }

            val pageNumPaint = Paint().apply {
                color = Color.GRAY
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            var pageIndex = 1
            var currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
            var currentPage = pdfDocument.startPage(currentPageInfo)
            var canvas = currentPage.canvas
            var yPosition = marginTop

            fun startNewPage() {
                canvas.drawText("Page $pageIndex", pageWidth - marginRight - 35f, pageHeight - 25f, pageNumPaint)
                pdfDocument.finishPage(currentPage)

                pageIndex++
                currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
                currentPage = pdfDocument.startPage(currentPageInfo)
                canvas = currentPage.canvas
                yPosition = marginTop
            }

            fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
                val words = text.split(" ")
                val lines = mutableListOf<String>()
                var currentLine = StringBuilder()

                for (word in words) {
                    val candidate = if (currentLine.isEmpty()) word else "${currentLine} $word"
                    val measuredWidth = paint.measureText(candidate)
                    if (measuredWidth <= maxWidth) {
                        currentLine.append(if (currentLine.isEmpty()) word else " $word")
                    } else {
                        if (currentLine.isNotEmpty()) {
                            lines.add(currentLine.toString())
                            currentLine = StringBuilder(word)
                        } else {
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

            fun drawParagraph(text: String, paint: Paint, lineSpacing: Float = 16f, spaceAfter: Float = 6f) {
                if (text.isBlank()) {
                    yPosition += lineSpacing * 0.7f
                    if (yPosition > pageHeight - marginBottom) startNewPage()
                    return
                }

                val wrapped = wrapText(text, paint, contentWidth)
                for (line in wrapped) {
                    if (yPosition + lineSpacing > pageHeight - marginBottom) {
                        startNewPage()
                    }
                    canvas.drawText(line, marginLeft, yPosition, paint)
                    yPosition += lineSpacing
                }
                yPosition += spaceAfter
            }

            fun drawTable(tableData: List<List<String>>) {
                if (tableData.isEmpty()) return
                val colCount = tableData.maxOf { it.size }.coerceAtLeast(1)
                val colWidth = contentWidth / colCount.toFloat()
                val cellPadding = 5f
                val rowHeight = 22f

                for ((rIndex, row) in tableData.withIndex()) {
                    if (yPosition + rowHeight > pageHeight - marginBottom) {
                        startNewPage()
                    }

                    val isHeader = rIndex == 0
                    val currentPaint = if (isHeader) tableHeaderPaint else tableCellPaint

                    // Header row background
                    if (isHeader) {
                        canvas.drawRect(
                            RectF(marginLeft, yPosition, marginLeft + contentWidth, yPosition + rowHeight),
                            tableHeaderBgPaint
                        )
                    }

                    for (cIndex in 0 until colCount) {
                        val cellText = row.getOrNull(cIndex) ?: ""
                        val cellLeft = marginLeft + (cIndex * colWidth)
                        val cellRight = cellLeft + colWidth
                        val cellTop = yPosition
                        val cellBottom = yPosition + rowHeight

                        // Cell border
                        canvas.drawRect(RectF(cellLeft, cellTop, cellRight, cellBottom), tableBorderPaint)

                        // Truncate/measure text for cell
                        var textToDraw = cellText.replace("\n", " ").trim()
                        while (textToDraw.length > 3 && currentPaint.measureText(textToDraw) > (colWidth - (cellPadding * 2))) {
                            textToDraw = textToDraw.substring(0, textToDraw.length - 2) + "…"
                        }

                        canvas.drawText(
                            textToDraw,
                            cellLeft + cellPadding,
                            cellTop + rowHeight - 7f,
                            currentPaint
                        )
                    }
                    yPosition += rowHeight
                }
                yPosition += 10f
            }

            // Attempt POI parsing first; fallback to XML parsing if needed
            var parsedViaPoi = false
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    val docx = XWPFDocument(inputStream)
                    
                    for (element in docx.bodyElements) {
                        if (element is XWPFParagraph) {
                            val text = element.text
                            val style = element.style?.lowercase() ?: ""
                            val isHeading1 = style.contains("heading 1") || style.contains("title")
                            val isHeading2 = style.contains("heading 2") || style.contains("heading 3")

                            val paint = when {
                                isHeading1 -> heading1Paint
                                isHeading2 -> heading2Paint
                                else -> bodyPaint
                            }
                            val spacing = if (isHeading1) 22f else if (isHeading2) 18f else 16f
                            drawParagraph(text, paint, lineSpacing = spacing)
                        } else if (element is XWPFTable) {
                            val tableData = element.rows.map { row ->
                                row.tableCells.map { it.text.trim() }
                            }
                            drawTable(tableData)
                        }
                    }
                    parsedViaPoi = true
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // Fallback: direct ZIP XML parsing of word/document.xml
            if (!parsedViaPoi) {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    parseDocxXmlDirectly(input) { type, text, tableRows ->
                        when (type) {
                            DocxElementType.HEADING -> drawParagraph(text, heading1Paint, lineSpacing = 22f)
                            DocxElementType.PARAGRAPH -> drawParagraph(text, bodyPaint, lineSpacing = 16f)
                            DocxElementType.TABLE -> drawTable(tableRows)
                        }
                    }
                }
            }

            // Finish last page
            canvas.drawText("Page $pageIndex", pageWidth - marginRight - 35f, pageHeight - 25f, pageNumPaint)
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

    private enum class DocxElementType { HEADING, PARAGRAPH, TABLE }

    private fun parseDocxXmlDirectly(
        zipInput: InputStream,
        onElementParsed: (DocxElementType, String, List<List<String>>) -> Unit
    ) {
        val zip = ZipInputStream(zipInput)
        var entry = zip.nextEntry
        while (entry != null) {
            if (entry.name == "word/document.xml") {
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(zip, "UTF-8")

                var eventType = parser.eventType
                val currentParaText = StringBuilder()
                var inTable = false
                val currentTable = mutableListOf<MutableList<String>>()
                var currentRow = mutableListOf<String>()
                val currentCell = StringBuilder()

                while (eventType != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            when (tag) {
                                "tbl" -> {
                                    inTable = true
                                    currentTable.clear()
                                }
                                "tr" -> {
                                    currentRow = mutableListOf()
                                }
                                "tc" -> {
                                    currentCell.clear()
                                }
                                "p" -> {
                                    if (!inTable) currentParaText.clear()
                                }
                                "t" -> {
                                    val text = parser.nextText()
                                    if (inTable) {
                                        currentCell.append(text)
                                    } else {
                                        currentParaText.append(text)
                                    }
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            when (tag) {
                                "tc" -> {
                                    currentRow.add(currentCell.toString().trim())
                                }
                                "tr" -> {
                                    if (currentRow.isNotEmpty()) {
                                        currentTable.add(currentRow)
                                    }
                                }
                                "tbl" -> {
                                    inTable = false
                                    if (currentTable.isNotEmpty()) {
                                        onElementParsed(DocxElementType.TABLE, "", currentTable)
                                    }
                                }
                                "p" -> {
                                    if (!inTable && currentParaText.isNotBlank()) {
                                        onElementParsed(DocxElementType.PARAGRAPH, currentParaText.toString().trim(), emptyList())
                                    }
                                }
                            }
                        }
                    }
                    eventType = parser.next()
                }
                break
            }
            entry = zip.nextEntry
        }
    }
}
