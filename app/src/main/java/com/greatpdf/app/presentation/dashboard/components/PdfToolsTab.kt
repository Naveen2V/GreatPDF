package com.greatpdf.app.presentation.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun PdfToolsTab(
    onNavigateToMerge: () -> Unit,
    onNavigateToSplit: () -> Unit,
    onAddPages: () -> Unit,
    onNavigateToSign: () -> Unit,
    onNavigateToCompress: () -> Unit,
    onWatermarkPdf: () -> Unit,
    onPageNumbers: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = "PDF Tools",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "All-in-One Offline PDF Manipulation Utilities",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // SECTION 1: Organize & Edit
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "ORGANIZE & EDIT",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            ToolOptionCard(
                title = "Merge PDF",
                description = "Combine multiple PDF documents into a single organized file",
                icon = Icons.AutoMirrored.Filled.CallMerge,
                accentColor = Color(0xFF1976D2),
                badgeText = "Combine",
                onClick = onNavigateToMerge
            )
        }

        item {
            ToolOptionCard(
                title = "Split PDF",
                description = "Extract selected page ranges or separate into individual PDF pages",
                icon = Icons.AutoMirrored.Filled.CallSplit,
                accentColor = Color(0xFF7B1FA2),
                badgeText = "Extract",
                onClick = onNavigateToSplit
            )
        }

        item {
            ToolOptionCard(
                title = "Edit PDF / Add Pages",
                description = "Reorder, rotate, delete, filter, and modify PDF pages in full editor",
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                accentColor = Color(0xFF00796B),
                badgeText = "Editor",
                onClick = onAddPages
            )
        }

        // SECTION 2: Security & Optimization
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "SECURITY & OPTIMIZATION",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            ToolOptionCard(
                title = "Sign Document",
                description = "Draw, import, or place digital signatures directly onto PDF pages",
                icon = Icons.Default.Draw,
                accentColor = Color(0xFFE65100),
                badgeText = "Signature",
                onClick = onNavigateToSign
            )
        }

        item {
            ToolOptionCard(
                title = "Compress PDF",
                description = "Reduce PDF file size with Low, Medium, or High compression presets",
                icon = Icons.Default.Compress,
                accentColor = Color(0xFF2E7D32),
                badgeText = "Optimize",
                onClick = onNavigateToCompress
            )
        }

        item {
            ToolOptionCard(
                title = "Watermark PDF",
                description = "Stamp custom text or image watermarks with angle and opacity control",
                icon = Icons.Default.WaterDrop,
                accentColor = Color(0xFF0288D1),
                badgeText = "Watermark",
                onClick = onWatermarkPdf
            )
        }

        item {
            ToolOptionCard(
                title = "Page Numbers",
                description = "Add automated page numbers (e.g. Page X of Y) in headers or footers",
                icon = Icons.Default.FormatListNumbered,
                accentColor = Color(0xFF5D4037),
                badgeText = "Numbering",
                onClick = onPageNumbers
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToolOptionCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        contentColor = accentColor
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
