package com.greatpdf.app.presentation.editor.components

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun WatermarkDialog(
    onDismiss: () -> Unit,
    selectedPageCount: Int = 0,
    totalPageCount: Int = 0,
    onApply: (text: String, isDiagonal: Boolean, opacity: Float, color: Color, selectedOnly: Boolean) -> Unit
) {
    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var isDiagonal by remember { mutableStateOf(true) }
    var opacity by remember { mutableFloatStateOf(0.3f) }
    var selectedColor by remember { mutableStateOf(Color(0xFF888888)) }
    var targetSelectedOnly by remember { mutableStateOf(selectedPageCount > 0) }

    val presetTexts = listOf("CONFIDENTIAL", "DRAFT", "DO NOT COPY", "SAMPLE")
    val colors = listOf(
        Color(0xFF888888) to "Gray",
        Color(0xFFE53935) to "Red",
        Color(0xFF1E88E5) to "Blue",
        Color(0xFF43A047) to "Green"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Watermark") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (selectedPageCount > 0 && selectedPageCount < totalPageCount) {
                    Text(
                        text = "Apply Target:",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = targetSelectedOnly,
                            onClick = { targetSelectedOnly = true },
                            label = { Text("Selected ($selectedPageCount)") }
                        )
                        FilterChip(
                            selected = !targetSelectedOnly,
                            onClick = { targetSelectedOnly = false },
                            label = { Text("All Pages ($totalPageCount)") }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetTexts.take(3).forEach { preset ->
                        FilterChip(
                            selected = watermarkText == preset,
                            onClick = { watermarkText = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Orientation:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isDiagonal,
                        onClick = { isDiagonal = true },
                        label = { Text("Diagonal (45°)") }
                    )
                    FilterChip(
                        selected = !isDiagonal,
                        onClick = { isDiagonal = false },
                        label = { Text("Horizontal") }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Opacity: ${(opacity * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.1f..0.7f,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Color:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.forEach { (color, _) ->
                        val isSelected = selectedColor == color
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = color }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (watermarkText.isNotBlank()) {
                        onApply(watermarkText.trim(), isDiagonal, opacity, selectedColor, targetSelectedOnly)
                    }
                    onDismiss()
                }
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
