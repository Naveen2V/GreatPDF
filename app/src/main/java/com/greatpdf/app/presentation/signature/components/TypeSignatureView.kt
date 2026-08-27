package com.greatpdf.app.presentation.signature.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface as AndroidTypeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TypeSignatureView(
    onSignatureCreated: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    var nameText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(Color(0xFF0D47A1)) }
    var selectedStyleIndex by remember { mutableIntStateOf(0) }

    val colors = listOf(
        Color(0xFF0D47A1) to "Blue",
        Color(0xFF1B1B1B) to "Black",
        Color(0xFFB71C1C) to "Red"
    )

    val fontStyles = listOf(
        "Cursive" to (FontFamily.Cursive to AndroidTypeface.create("cursive", AndroidTypeface.ITALIC)),
        "Casual" to (FontFamily.Cursive to AndroidTypeface.create("casual", AndroidTypeface.NORMAL)),
        "Serif Italic" to (FontFamily.Serif to AndroidTypeface.create(AndroidTypeface.SERIF, AndroidTypeface.BOLD_ITALIC)),
        "Sans Italic" to (FontFamily.SansSerif to AndroidTypeface.create(AndroidTypeface.SANS_SERIF, AndroidTypeface.ITALIC))
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OutlinedTextField(
            value = nameText,
            onValueChange = { nameText = it },
            label = { Text("Type your full name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Signature Preview Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(Color.White)
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (nameText.isNotBlank()) {
                val currentFont = fontStyles[selectedStyleIndex].second.first
                Text(
                    text = nameText,
                    color = selectedColor,
                    fontSize = 32.sp,
                    fontFamily = currentFont,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "Signature Preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.LightGray
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Style & Color selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Colors
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.forEach { (color, _) ->
                    val isSelected = selectedColor == color
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                shape = CircleShape
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }

            // Font styles
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fontStyles.forEachIndexed { index, (label, _) ->
                    val isSelected = selectedStyleIndex == index
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { selectedStyleIndex = index }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val textToDraw = nameText.trim()
                if (textToDraw.isEmpty()) return@Button

                val typeface = fontStyles[selectedStyleIndex].second.second
                val paint = AndroidPaint().apply {
                    this.color = selectedColor.toArgb()
                    this.textSize = 64f
                    this.isAntiAlias = true
                    this.typeface = typeface
                }

                val textWidth = paint.measureText(textToDraw)
                val fontMetrics = paint.fontMetrics
                val textHeight = fontMetrics.bottom - fontMetrics.top

                val padding = 32
                val width = (textWidth + padding * 2).toInt().coerceAtLeast(200)
                val height = (textHeight + padding * 2).toInt().coerceAtLeast(100)

                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)

                val x = padding.toFloat()
                val y = padding - fontMetrics.top

                canvas.drawText(textToDraw, x, y, paint)
                onSignatureCreated(bitmap)
            },
            enabled = nameText.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Use this Signature")
        }
    }
}
