package com.greatpdf.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val GreatPdfShapes = Shapes(
    small = RoundedCornerShape(8.dp),    // Thumbnails
    medium = RoundedCornerShape(12.dp),  // DocumentCards
    large = RoundedCornerShape(16.dp),   // Bottom sheets, dialogs
    extraLarge = RoundedCornerShape(24.dp) // Full-screen sheets
)
