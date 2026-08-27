package com.greatpdf.app.domain.model

enum class ConversionType(
    val title: String,
    val description: String,
    val sourceExtension: String,
    val targetExtension: String,
    val mimeTypes: Array<String>,
    val producesPdf: Boolean
) {
    TXT_TO_PDF(
        title = "Text to PDF",
        description = "Convert plain text (.txt) files into clean PDF documents",
        sourceExtension = "txt",
        targetExtension = "pdf",
        mimeTypes = arrayOf("text/plain", "text/*", "*/*"),
        producesPdf = true
    ),
    DOCX_TO_PDF(
        title = "Word to PDF",
        description = "Convert Microsoft Word (.docx) files to PDF offline",
        sourceExtension = "docx",
        targetExtension = "pdf",
        mimeTypes = arrayOf(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/msword",
            "*/*"
        ),
        producesPdf = true
    ),
    XLSX_TO_PDF(
        title = "Excel to PDF",
        description = "Convert Excel spreadsheets (.xlsx, .xls) to structured PDF tables",
        sourceExtension = "xlsx",
        targetExtension = "pdf",
        mimeTypes = arrayOf(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel",
            "*/*"
        ),
        producesPdf = true
    ),
    PDF_TO_TXT(
        title = "PDF to Text",
        description = "Extract all textual contents from PDF to a .txt file",
        sourceExtension = "pdf",
        targetExtension = "txt",
        mimeTypes = arrayOf("application/pdf"),
        producesPdf = false
    ),
    PDF_TO_IMAGES(
        title = "PDF to Images",
        description = "Render PDF pages into high-resolution PNG images",
        sourceExtension = "pdf",
        targetExtension = "png",
        mimeTypes = arrayOf("application/pdf"),
        producesPdf = false
    ),
    PDF_TO_DOCX(
        title = "PDF to Word",
        description = "Convert PDF text and structure to editable Word (.docx)",
        sourceExtension = "pdf",
        targetExtension = "docx",
        mimeTypes = arrayOf("application/pdf"),
        producesPdf = false
    ),
    PDF_TO_XLSX(
        title = "PDF to Excel",
        description = "Extract PDF data into an Excel spreadsheet (.xlsx)",
        sourceExtension = "pdf",
        targetExtension = "xlsx",
        mimeTypes = arrayOf("application/pdf"),
        producesPdf = false
    )
}
