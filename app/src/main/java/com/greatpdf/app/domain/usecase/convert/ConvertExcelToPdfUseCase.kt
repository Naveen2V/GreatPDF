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
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

class ConvertExcelToPdfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        documentTitle: String = "Excel Document"
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val pdfDocument = PdfDocument()
            // Landscape A4 (842 x 595) is ideal for spreadsheets with multiple columns
            val pageWidth = 842
            val pageHeight = 595
            val marginLeft = 40f
            val marginRight = 40f
            val marginTop = 45f
            val marginBottom = 45f
            val contentWidth = pageWidth - marginLeft - marginRight

            val sheetTitlePaint = Paint().apply {
                color = 0xFF0D5302.toInt()
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val headerBgPaint = Paint().apply {
                color = 0xFF1E7E34.toInt()
                style = Paint.Style.FILL
            }

            val headerTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }

            val altRowBgPaint = Paint().apply {
                color = 0xFFF1F8E9.toInt()
                style = Paint.Style.FILL
            }

            val cellTextPaint = Paint().apply {
                color = 0xFF212121.toInt()
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            val borderPaint = Paint().apply {
                color = 0xFFBDBDBD.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 0.75f
                isAntiAlias = true
            }

            val pageNumPaint = Paint().apply {
                color = Color.GRAY
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                isAntiAlias = true
            }

            var pageIndex = 1
            var currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
            var currentPage = pdfDocument.startPage(currentPageInfo)
            var canvas = currentPage.canvas
            var yPosition = marginTop

            fun startNewPage() {
                canvas.drawText("Page $pageIndex", pageWidth - marginRight - 35f, pageHeight - 20f, pageNumPaint)
                pdfDocument.finishPage(currentPage)

                pageIndex++
                currentPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
                currentPage = pdfDocument.startPage(currentPageInfo)
                canvas = currentPage.canvas
                yPosition = marginTop
            }

            context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                val workbook = WorkbookFactory.create(inputStream)
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

                for (sheetIndex in 0 until workbook.numberOfSheets) {
                    val sheet = workbook.getSheetAt(sheetIndex)
                    val sheetName = sheet.sheetName ?: "Sheet ${sheetIndex + 1}"

                    // Extract rows and calculate max columns
                    val rowsData = mutableListOf<List<String>>()
                    var maxCols = 0

                    for (row in sheet) {
                        val rowCells = mutableListOf<String>()
                        val lastCellNum = row.lastCellNum.toInt().coerceAtLeast(0)
                        for (c in 0 until lastCellNum) {
                            val cell = row.getCell(c)
                            val cellVal = when {
                                cell == null -> ""
                                cell.cellType == CellType.STRING -> cell.stringCellValue ?: ""
                                cell.cellType == CellType.NUMERIC -> {
                                    if (DateUtil.isCellDateFormatted(cell)) {
                                        try { dateFormat.format(cell.dateCellValue) } catch (_: Exception) { "" }
                                    } else {
                                        val num = cell.numericCellValue
                                        if (num % 1.0 == 0.0) num.toLong().toString() else num.toString()
                                    }
                                }
                                cell.cellType == CellType.BOOLEAN -> cell.booleanCellValue.toString()
                                cell.cellType == CellType.FORMULA -> {
                                    try {
                                        val num = cell.numericCellValue
                                        if (num % 1.0 == 0.0) num.toLong().toString() else num.toString()
                                    } catch (_: Exception) {
                                        try { cell.stringCellValue ?: "" } catch (_: Exception) { "" }
                                    }
                                }
                                else -> ""
                            }
                            rowCells.add(cellVal.trim())
                        }
                        if (rowCells.any { it.isNotBlank() }) {
                            rowsData.add(rowCells)
                            if (rowCells.size > maxCols) {
                                maxCols = rowCells.size
                            }
                        }
                    }

                    if (rowsData.isEmpty()) continue

                    // If not on first sheet, start on new page if space is low
                    if (sheetIndex > 0 && yPosition > marginTop + 40f) {
                        startNewPage()
                    }

                    // Sheet Title
                    canvas.drawText("Sheet: $sheetName", marginLeft, yPosition + 12f, sheetTitlePaint)
                    yPosition += 28f

                    val cols = maxCols.coerceIn(1, 15)
                    val colWidth = contentWidth / cols.toFloat()
                    val cellPadding = 4f
                    val rowHeight = 20f

                    for ((rIdx, row) in rowsData.withIndex()) {
                        if (yPosition + rowHeight > pageHeight - marginBottom) {
                            startNewPage()
                        }

                        val isHeader = rIdx == 0
                        val currentPaint = if (isHeader) headerTextPaint else cellTextPaint

                        // Background
                        val rowRect = RectF(marginLeft, yPosition, marginLeft + (cols * colWidth), yPosition + rowHeight)
                        if (isHeader) {
                            canvas.drawRect(rowRect, headerBgPaint)
                        } else if (rIdx % 2 == 1) {
                            canvas.drawRect(rowRect, altRowBgPaint)
                        }

                        for (cIdx in 0 until cols) {
                            val cellLeft = marginLeft + (cIdx * colWidth)
                            val cellRight = cellLeft + colWidth
                            val cellTop = yPosition
                            val cellBottom = yPosition + rowHeight

                            // Border
                            canvas.drawRect(RectF(cellLeft, cellTop, cellRight, cellBottom), borderPaint)

                            val cellText = row.getOrNull(cIdx) ?: ""
                            var textToDraw = cellText.replace("\n", " ").trim()
                            while (textToDraw.length > 3 && currentPaint.measureText(textToDraw) > (colWidth - (cellPadding * 2))) {
                                textToDraw = textToDraw.substring(0, textToDraw.length - 2) + "…"
                            }

                            canvas.drawText(
                                textToDraw,
                                cellLeft + cellPadding,
                                cellTop + rowHeight - 6f,
                                currentPaint
                            )
                        }
                        yPosition += rowHeight
                    }
                    yPosition += 20f
                }
            } ?: return@withContext Result.failure(Exception("Cannot open Excel file"))

            // Finish last page
            canvas.drawText("Page $pageIndex", pageWidth - marginRight - 35f, pageHeight - 20f, pageNumPaint)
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
