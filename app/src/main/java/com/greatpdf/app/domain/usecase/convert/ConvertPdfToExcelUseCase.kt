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
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

class ConvertPdfToExcelUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend operator fun invoke(
        sourceUri: Uri,
        outputFile: File,
        sheetName: String = "Extracted Data"
    ): Result<File> = withContext(ioDispatcher) {
        try {
            val allRows = mutableListOf<List<String>>()

            // 1. Extract vector text from PDF with positional sorting
            try {
                context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    val pdDocument = PDDocument.load(inputStream)
                    val stripper = PDFTextStripper().apply {
                        sortByPosition = true
                        suppressDuplicateOverlappingText = true
                    }
                    val rawText = stripper.getText(pdDocument)
                    pdDocument.close()

                    if (rawText.isNotBlank()) {
                        for (line in rawText.lines()) {
                            val trimmed = line.trim()
                            if (trimmed.isNotBlank()) {
                                val cols = splitIntoColumns(trimmed)
                                if (cols.isNotEmpty()) {
                                    allRows.add(cols)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 2. Fallback: If no vector text found, use ML Kit OCR on page bitmaps
            if (allRows.isEmpty()) {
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

                            for (block in visionText.textBlocks) {
                                for (line in block.lines) {
                                    val text = line.text.trim()
                                    if (text.isNotBlank()) {
                                        val cols = splitIntoColumns(text)
                                        if (cols.isNotEmpty()) {
                                            allRows.add(cols)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (allRows.isEmpty()) {
                allRows.add(listOf("No data extracted from document"))
            }

            // Attempt to write using standard POI Workbook (Safe on Android without AWT calls)
            var writtenSuccessfully = false
            try {
                val workbook = XSSFWorkbook()
                val sheet = workbook.createSheet(sanitizeSheetName(sheetName))

                val maxColLengths = mutableMapOf<Int, Int>()

                for ((rIndex, rowData) in allRows.withIndex()) {
                    val row = sheet.createRow(rIndex)
                    for ((cIndex, cellValue) in rowData.withIndex()) {
                        val cell = row.createCell(cIndex)
                        val cleanText = cellValue.trim()
                        val num = cleanText.toDoubleOrNull()

                        if (num != null && !cleanText.startsWith("0") && cleanText.length < 12) {
                            cell.setCellValue(num)
                        } else {
                            cell.setCellValue(cleanText)
                        }

                        val currentMax = maxColLengths.getOrDefault(cIndex, 0)
                        if (cleanText.length > currentMax) {
                            maxColLengths[cIndex] = cleanText.length
                        }
                    }
                }

                // Explicitly set column widths safely WITHOUT calling AWT autoSizeColumn
                for ((cIndex, maxLen) in maxColLengths) {
                    val widthUnits = ((maxLen + 3) * 280).coerceIn(2500, 16000)
                    sheet.setColumnWidth(cIndex, widthUnits)
                }

                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { out ->
                    workbook.write(out)
                }
                workbook.close()
                writtenSuccessfully = true
            } catch (e: Throwable) {
                e.printStackTrace()
            }

            // Fallback: If POI failed due to Android platform constraints, generate standard OpenXML XLSX directly
            if (!writtenSuccessfully) {
                createDirectOpenXmlSpreadsheet(outputFile, allRows)
            }

            Result.success(outputFile)
        } catch (e: Throwable) {
            e.printStackTrace()
            Result.failure(Exception(e.message ?: "Failed to convert PDF to Excel", e))
        }
    }

    private fun splitIntoColumns(line: String): List<String> {
        return when {
            line.contains("\t") -> line.split("\t").map { it.trim() }.filter { it.isNotEmpty() }
            line.contains(" | ") -> line.split(" | ").map { it.trim() }.filter { it.isNotEmpty() }
            line.contains(",") && line.count { it == ',' } >= 2 -> line.split(",").map { it.trim() }
            line.contains(Regex("\\s{2,}")) -> line.split(Regex("\\s{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
            else -> listOf(line)
        }
    }

    private fun sanitizeSheetName(name: String): String {
        return name.replace(Regex("[:\\\\/?*\\[\\]]"), " ").take(31).ifBlank { "Sheet1" }
    }

    /**
     * 100% Android Native OpenXML XLSX Writer (Zero External Dependencies, Zero AWT reliance).
     */
    private fun createDirectOpenXmlSpreadsheet(file: File, rows: List<List<String>>) {
        file.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            // 1. [Content_Types].xml
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 2. _rels/.rels
            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 3. xl/_rels/workbook.xml.rels
            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 4. xl/workbook.xml
            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Sheet1" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 5. xl/styles.xml
            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
</styleSheet>""".toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()

            // 6. xl/worksheets/sheet1.xml
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            sb.append("<sheetData>")

            for ((rIdx, rowData) in rows.withIndex()) {
                val rowNum = rIdx + 1
                sb.append("""<row r="$rowNum">""")
                for ((cIdx, cellValue) in rowData.withIndex()) {
                    val colLetter = getColumnLetter(cIdx)
                    val cellRef = "$colLetter$rowNum"
                    val clean = escapeXml(cellValue)
                    val num = cellValue.trim().toDoubleOrNull()

                    if (num != null && !cellValue.trim().startsWith("0") && cellValue.trim().length < 12) {
                        sb.append("""<c r="$cellRef"><v>$num</v></c>""")
                    } else {
                        sb.append("""<c r="$cellRef" t="inlineStr"><is><t>$clean</t></is></c>""")
                    }
                }
                sb.append("</row>")
            }

            sb.append("</sheetData></worksheet>")
            zip.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
    }

    private fun getColumnLetter(index: Int): String {
        var n = index
        var result = ""
        while (n >= 0) {
            result = ('A'.code + (n % 26)).toChar() + result
            n = (n / 26) - 1
        }
        return result
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
