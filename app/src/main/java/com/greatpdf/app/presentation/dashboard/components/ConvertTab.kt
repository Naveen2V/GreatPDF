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
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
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
import com.greatpdf.app.domain.model.ConversionType

@Composable
fun ConvertTab(
    onSelectConversion: (ConversionType) -> Unit,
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
                    text = "Document Converter",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% Offline, Secure & Free Bidirectional Conversion",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Section 1: Document to PDF
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "DOCUMENT ➔ PDF",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.TXT_TO_PDF,
                icon = Icons.Default.TextFields,
                accentColor = Color(0xFF1976D2),
                badgeText = ".txt ➔ .pdf",
                onClick = { onSelectConversion(ConversionType.TXT_TO_PDF) }
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.DOCX_TO_PDF,
                icon = Icons.Default.Description,
                accentColor = Color(0xFF2E7D32),
                badgeText = ".docx ➔ .pdf",
                onClick = { onSelectConversion(ConversionType.DOCX_TO_PDF) }
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.XLSX_TO_PDF,
                icon = Icons.Default.TableChart,
                accentColor = Color(0xFFE65100),
                badgeText = ".xlsx ➔ .pdf",
                onClick = { onSelectConversion(ConversionType.XLSX_TO_PDF) }
            )
        }

        // Section 2: PDF to Other Formats
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "PDF ➔ OTHER FORMATS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.PDF_TO_TXT,
                icon = Icons.AutoMirrored.Default.TextSnippet,
                accentColor = Color(0xFF00838F),
                badgeText = ".pdf ➔ .txt",
                onClick = { onSelectConversion(ConversionType.PDF_TO_TXT) }
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.PDF_TO_IMAGES,
                icon = Icons.Default.Image,
                accentColor = Color(0xFF6A1B9A),
                badgeText = ".pdf ➔ .png",
                onClick = { onSelectConversion(ConversionType.PDF_TO_IMAGES) }
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.PDF_TO_DOCX,
                icon = Icons.Default.Description,
                accentColor = Color(0xFF1565C0),
                badgeText = ".pdf ➔ .docx",
                onClick = { onSelectConversion(ConversionType.PDF_TO_DOCX) }
            )
        }

        item {
            ConvertTabOptionCard(
                type = ConversionType.PDF_TO_XLSX,
                icon = Icons.Default.TableChart,
                accentColor = Color(0xFF2E7D32),
                badgeText = ".pdf ➔ .xlsx",
                onClick = { onSelectConversion(ConversionType.PDF_TO_XLSX) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConvertTabOptionCard(
    type: ConversionType,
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
                        text = type.title,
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
                    text = type.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
