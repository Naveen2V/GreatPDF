package com.greatpdf.app.presentation.editor.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

import androidx.compose.material.icons.filled.Info

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditToolsBottomSheet(
    onDismissRequest: () -> Unit,
    onAddPageNumbers: () -> Unit,
    onAddWatermark: () -> Unit,
    onRotatePages: () -> Unit,
    onProtectPdf: () -> Unit,
    onExtractText: () -> Unit,
    onEditMetadata: () -> Unit = {},
    selectedPageCount: Int = 0
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "PDF Tools",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            ToolOptionRow(
                icon = Icons.Default.Info,
                title = "Edit Metadata",
                description = "Set document title, author, subject, and search tags",
                onClick = {
                    onDismissRequest()
                    onEditMetadata()
                }
            )

            ToolOptionRow(
                icon = Icons.Default.FormatListNumbered,
                title = "Page Numbers",
                description = "Add automatic page numbering to all pages",
                onClick = {
                    onDismissRequest()
                    onAddPageNumbers()
                }
            )

            ToolOptionRow(
                icon = Icons.Default.WaterDrop,
                title = "Watermark",
                description = if (selectedPageCount > 0) "Stamp watermark on $selectedPageCount selected page(s) or all" else "Stamp custom text watermark (CONFIDENTIAL, DRAFT)",
                onClick = {
                    onDismissRequest()
                    onAddWatermark()
                }
            )

            ToolOptionRow(
                icon = Icons.Default.Rotate90DegreesCw,
                title = if (selectedPageCount > 0) "Rotate Selected Pages ($selectedPageCount)" else "Rotate All Pages",
                description = if (selectedPageCount > 0) "Rotate $selectedPageCount selected page(s) by 90° clockwise" else "Rotate all pages in document by 90° clockwise",
                onClick = {
                    onDismissRequest()
                    onRotatePages()
                }
            )

            ToolOptionRow(
                icon = Icons.Default.Lock,
                title = "Protect PDF",
                description = "Set password to encrypt & secure your document",
                onClick = {
                    onDismissRequest()
                    onProtectPdf()
                }
            )

            ToolOptionRow(
                icon = Icons.AutoMirrored.Default.TextSnippet,
                title = "Extract Text (OCR)",
                description = "Recognize and copy all text from scanned pages",
                onClick = {
                    onDismissRequest()
                    onExtractText()
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToolOptionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        color = androidx.compose.ui.graphics.Color.Transparent
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
