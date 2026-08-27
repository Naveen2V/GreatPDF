package com.greatpdf.app.presentation.dashboard.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Transform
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.greatpdf.app.domain.model.ConversionType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversionHubBottomSheet(
    onDismissRequest: () -> Unit,
    onSelectConversion: (ConversionType) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Transform,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Document Converter",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "100% Offline, Secure & Free",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // SECTION 1: Document to PDF
            Text(
                text = "DOCUMENT ➔ PDF",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            ConversionOptionCard(
                type = ConversionType.TXT_TO_PDF,
                icon = Icons.Default.TextFields,
                accentColor = Color(0xFF1976D2),
                badgeText = ".txt ➔ .pdf",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.TXT_TO_PDF)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            ConversionOptionCard(
                type = ConversionType.DOCX_TO_PDF,
                icon = Icons.Default.Description,
                accentColor = Color(0xFF2E7D32),
                badgeText = ".docx ➔ .pdf",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.DOCX_TO_PDF)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            ConversionOptionCard(
                type = ConversionType.XLSX_TO_PDF,
                icon = Icons.Default.TableChart,
                accentColor = Color(0xFFE65100),
                badgeText = ".xlsx ➔ .pdf",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.XLSX_TO_PDF)
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // SECTION 2: PDF to Other Formats
            Text(
                text = "PDF ➔ OTHER FORMATS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            ConversionOptionCard(
                type = ConversionType.PDF_TO_TXT,
                icon = Icons.AutoMirrored.Default.TextSnippet,
                accentColor = Color(0xFF00838F),
                badgeText = ".pdf ➔ .txt",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.PDF_TO_TXT)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            ConversionOptionCard(
                type = ConversionType.PDF_TO_IMAGES,
                icon = Icons.Default.Image,
                accentColor = Color(0xFF6A1B9A),
                badgeText = ".pdf ➔ .png",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.PDF_TO_IMAGES)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            ConversionOptionCard(
                type = ConversionType.PDF_TO_DOCX,
                icon = Icons.Default.Description,
                accentColor = Color(0xFF1565C0),
                badgeText = ".pdf ➔ .docx",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.PDF_TO_DOCX)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            ConversionOptionCard(
                type = ConversionType.PDF_TO_XLSX,
                icon = Icons.Default.TableChart,
                accentColor = Color(0xFF2E7D32),
                badgeText = ".pdf ➔ .xlsx",
                onClick = {
                    onDismissRequest()
                    onSelectConversion(ConversionType.PDF_TO_XLSX)
                }
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ConversionOptionCard(
    type: ConversionType,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp)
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
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.15f))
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
