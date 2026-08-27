package com.greatpdf.app.domain.usecase.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class RotatePageUseCase @Inject constructor() {
    suspend operator fun invoke(imageFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Decode the existing image
            val options = BitmapFactory.Options()
            val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath, options)
                ?: return@withContext Result.failure(Exception("Failed to decode image for rotation"))

            // Create rotation matrix (90 degrees clockwise)
            val matrix = Matrix().apply { postRotate(90f) }
            
            // Create the rotated bitmap
            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            
            // Overwrite the file with the rotated image
            imageFile.outputStream().use { out ->
                rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            
            // Recycle bitmaps
            bitmap.recycle()
            rotatedBitmap.recycle()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
