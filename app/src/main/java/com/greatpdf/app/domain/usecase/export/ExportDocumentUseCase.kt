package com.greatpdf.app.domain.usecase.export

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class ExportDocumentUseCase @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(sourcePdfUri: Uri, destinationSafUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val inputStream = if (sourcePdfUri.scheme == "file") {
                File(sourcePdfUri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(sourcePdfUri)
            }
            
            val outputStream = context.contentResolver.openOutputStream(destinationSafUri)
            
            if (inputStream != null && outputStream != null) {
                inputStream.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
