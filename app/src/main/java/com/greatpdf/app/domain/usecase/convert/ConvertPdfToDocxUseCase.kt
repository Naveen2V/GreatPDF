package com.greatpdf.app.domain.usecase.convert

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.greatpdf.app.di.IoDispatcher
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.apache.poi.xwpf.usermodel.BreakType
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

class ConvertPdfToDocxUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        documentTitle: String = "Document"
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val docx = XWPFDocument()
            var hasExtractedContent = false

            // 1. Try vector text extraction using PDFBox with geometric positional sorting
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    val pdDocument = PDDocument.load(inputStream)
                    val totalPages = pdDocument.numberOfPages

                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                        suppressDuplicateOverlappingText = true
                    }

                    for (pageIdx in 1..totalPages) {
                        stripper.startPage = pageIdx
                        stripper.endPage = pageIdx
                        val pageText = stripper.getText(pdDocument)

                        if (pageText.isNotBlank()) {
                            hasExtractedContent = true
                            if (pageIdx > 1) {
                                // Add Word page break between pages to preserve PDF page structure
                                val pBreak = docx.createParagraph()
                                pBreak.createRun().addBreak(BreakType.PAGE)
                            }
                            renderPageTextToDocx(docx, pageText)
                        }
                    }
                    pdDocument.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 2. Fallback: If no vector text (scanned image PDF), use ML Kit OCR on page bitmaps
            if (!hasExtractedContent) {
                val pfd = if (sourceUri.scheme == "file") {
                    ParcelFileDescriptor.open(File(sourceUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(sourceUri, "r")
                }

                pfd?.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        val pageCount = renderer.pageCount

                        for (i in 0 until pageCount) {
                            val page = renderer.openPage(i)
                            val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()

                            val inputImage = InputImage.fromBitmap(bitmap, 0)
                            val visionText = Tasks.await(recognizer.process(inputImage))
                            bitmap.recycle()

                            if (visionText.text.isNotBlank()) {
                                if (i > 0) {
                                    val pBreak = docx.createParagraph()
                                    pBreak.createRun().addBreak(BreakType.PAGE)
                                }
                                for (block in visionText.textBlocks) {
                                    val blockText = block.text.trim()
                                    if (blockText.isBlank()) continue
                                    renderPageTextToDocx(docx, blockText)
                                }
                            }
                        }
                    }
                }
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                docx.write(out)
            }
            docx.close()

            Result.success(outputFile)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    private fun renderPageTextToDocx(docx: XWPFDocument, pageRawText: String) {
        val lines = pageRawText.lines()
        var lineIndex = 0

        while (lineIndex < lines.size) {
            val line = lines[lineIndex].trimEnd()

            if (line.isBlank()) {
                lineIndex++
                continue
            }

            // 1. Check if this is part of a Table structure (multiple columns across consecutive lines)
            val tableLines = mutableListOf<List<String>>()
            var lookAhead = lineIndex

            while (lookAhead < lines.size) {
                val candidate = lines[lookAhead].trim()
                if (candidate.isBlank()) break

                val columns = splitIntoColumns(candidate)
                if (columns.size >= 2) {
                    tableLines.add(columns)
                    lookAhead++
                } else {
                    break
                }
            }

            if (tableLines.size >= 2) {
                // Render as structured Word Table
                createWordTable(docx, tableLines)
                lineIndex = lookAhead
                continue
            }

            val trimmed = line.trim()

            // 2. Heading Detection (short, uppercase or title-case, no trailing punctuation)
            val isHeading = isLikelyHeading(trimmed)
            if (isHeading) {
                val p = docx.createParagraph().apply {
                    spacingBefore = 180
                    spacingAfter = 80
                    alignment = ParagraphAlignment.LEFT
                }
                val run = p.createRun().apply {
                    setText(trimmed)
                    fontSize = if (trimmed.length < 30) 15 else 13
                    isBold = true
                    fontFamily = "Calibri"
                }
                lineIndex++
                continue
            }

            // 3. Bullet / Numbered List Detection
            val isBullet = isListBullet(trimmed)
            if (isBullet) {
                val p = docx.createParagraph().apply {
                    spacingAfter = 60
                    indentationLeft = 360 // ~0.25 inch indent
                }
                val run = p.createRun().apply {
                    setText(trimmed)
                    fontSize = 11
                    fontFamily = "Calibri"
                }
                lineIndex++
                continue
            }

            // 4. Regular Paragraph
            val p = docx.createParagraph().apply {
                spacingAfter = 100
            }
            val run = p.createRun().apply {
                setText(trimmed)
                fontSize = 11
                fontFamily = "Calibri"
            }
            lineIndex++
        }
    }

    private fun splitIntoColumns(line: String): List<String> {
        return when {
            line.contains("\t") -> line.split("\t").map { it.trim() }.filter { it.isNotEmpty() }
            line.contains(" | ") -> line.split(" | ").map { it.trim() }.filter { it.isNotEmpty() }
            line.contains(Regex("\\s{3,}")) -> line.split(Regex("\\s{3,}")).map { it.trim() }.filter { it.isNotEmpty() }
            else -> listOf(line)
        }
    }

    private fun createWordTable(docx: XWPFDocument, tableData: List<List<String>>) {
        if (tableData.isEmpty()) return
        val maxCols = tableData.maxOf { it.size }.coerceAtLeast(1)
        val table = docx.createTable(tableData.size, maxCols)

        for ((rIndex, rowData) in tableData.withIndex()) {
            val row = table.getRow(rIndex) ?: table.createRow()
            val isHeader = rIndex == 0

            for (cIndex in 0 until maxCols) {
                val cellText = rowData.getOrNull(cIndex) ?: ""
                val cell = row.getCell(cIndex) ?: row.addNewTableCell()
                val paragraph = if (cell.paragraphs.isNotEmpty()) cell.paragraphs[0] else cell.addParagraph()
                paragraph.spacingAfter = 40

                val run = paragraph.createRun().apply {
                    setText(cellText)
                    fontSize = 10
                    fontFamily = "Calibri"
                    if (isHeader) {
                        isBold = true
                    }
                }
            }
        }

        // Add small spacing paragraph after table
        val pAfter = docx.createParagraph()
        pAfter.spacingAfter = 80
    }

    private fun isLikelyHeading(line: String): Boolean {
        if (line.length > 70) return false
        if (line.endsWith(".") || line.endsWith(",") || line.endsWith(";")) return false
        if (line.startsWith("•") || line.startsWith("- ") || line.startsWith("* ")) return false

        // Check if uppercase or title-cased words
        val isAllUpper = line.all { it.isLetter().not() || it.isUpperCase() } && line.any { it.isLetter() }
        val words = line.split(" ")
        val isTitleCase = words.size <= 8 && words.count { it.isNotEmpty() && it[0].isUpperCase() } >= (words.size * 0.6)

        return isAllUpper || isTitleCase
    }

    private fun isListBullet(line: String): Boolean {
        val regex = Regex("^([•\\-*\\u2022]|\\d+[.)]|\\([a-zA-Z\\d]+\\))\\s+.*")
        return regex.matches(line)
    }
}
