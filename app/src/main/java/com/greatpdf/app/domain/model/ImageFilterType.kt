package com.greatpdf.app.domain.model

import androidx.compose.ui.graphics.ColorMatrix

enum class ImageFilterType {
    ORIGINAL,
    AUTO_ENHANCE,
    GRAYSCALE,
    BLACK_AND_WHITE
}

object ColorFilters {
    fun getMatrix(type: ImageFilterType): ColorMatrix {
        return when (type) {
            ImageFilterType.ORIGINAL -> ColorMatrix()
            ImageFilterType.AUTO_ENHANCE -> ColorMatrix().apply {
                // Increase contrast and slightly boost saturation
                setToScale(1.2f, 1.2f, 1.2f, 1f)
            }
            ImageFilterType.GRAYSCALE -> ColorMatrix().apply {
                setToSaturation(0f)
            }
            ImageFilterType.BLACK_AND_WHITE -> ColorMatrix().apply {
                val r = 0.299f * 4f // High contrast
                val g = 0.587f * 4f
                val b = 0.114f * 4f
                val translate = -128f * 4f + 128f
                val array = floatArrayOf(
                    r, g, b, 0f, translate,
                    r, g, b, 0f, translate,
                    r, g, b, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
                this.values.indices.forEach { i -> this.values[i] = array[i] }
            }
        }
    }
    
    // For native Android Graphics Bitmap manipulation
    fun getAndroidMatrix(type: ImageFilterType): android.graphics.ColorMatrix {
        return when (type) {
            ImageFilterType.ORIGINAL -> android.graphics.ColorMatrix()
            ImageFilterType.AUTO_ENHANCE -> android.graphics.ColorMatrix().apply {
                setScale(1.2f, 1.2f, 1.2f, 1f)
            }
            ImageFilterType.GRAYSCALE -> android.graphics.ColorMatrix().apply {
                setSaturation(0f)
            }
            ImageFilterType.BLACK_AND_WHITE -> android.graphics.ColorMatrix().apply {
                setSaturation(0f)
                val contrast = 4f
                val translate = -128f * contrast + 128f
                val contrastMatrix = android.graphics.ColorMatrix(floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                ))
                postConcat(contrastMatrix)
            }
        }
    }
}
