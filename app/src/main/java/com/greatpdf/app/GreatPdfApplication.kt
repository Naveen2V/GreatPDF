package com.greatpdf.app

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class GreatPdfApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // CRITICAL: Initialize PdfBox resource loader before any PdfBox operations
        PDFBoxResourceLoader.init(this)
    }
}
