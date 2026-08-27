package com.greatpdf.app.presentation.signature.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.greatpdf.app.domain.usecase.pdf.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun SignaturePlacementView(
    pdfUri: Uri,
    signatureBitmap: Bitmap,
    onPlacementChanged: (SignaturePlacement) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(1) }
    var renderedPageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingPage by remember { mutableStateOf(true) }

    // Position of signature in normalized fractions (0.0 to 1.0)
    var normX by remember { mutableFloatStateOf(0.5f) }
    var normY by remember { mutableFloatStateOf(0.75f) }
    var normScale by remember { mutableFloatStateOf(0.35f) } // Fraction of page width

    val sigAspectRatio = signatureBitmap.width.toFloat() / signatureBitmap.height.coerceAtLeast(1).toFloat()

    // Render current page bitmap
    LaunchedEffect(pdfUri, currentPageIndex) {
        isLoadingPage = true
        withContext(Dispatchers.IO) {
            try {
                val pfd: ParcelFileDescriptor? = if (pdfUri.scheme == "file") {
                    ParcelFileDescriptor.open(File(pdfUri.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(pdfUri, "r")
                }

                pfd?.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        totalPages = renderer.pageCount
                        val safeIndex = currentPageIndex.coerceIn(0, totalPages - 1)
                        val page = renderer.openPage(safeIndex)

                        val width = page.width
                        val height = page.height
                        val scale = 1200f / maxOf(width, height).coerceAtLeast(1)
                        val bmpW = (width * scale).toInt().coerceAtLeast(1)
                        val bmpH = (height * scale).toInt().coerceAtLeast(1)

                        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        withContext(Dispatchers.Main) {
                            renderedPageBitmap = bitmap
                            isLoadingPage = false
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isLoadingPage = false
                }
            }
        }
    }

    // Report normalized coordinates
    LaunchedEffect(currentPageIndex, normX, normY, normScale) {
        val normWidth = normScale
        val normHeight = if (renderedPageBitmap != null) {
            val pageAspect = renderedPageBitmap!!.width.toFloat() / renderedPageBitmap!!.height.toFloat()
            (normWidth * pageAspect) / sigAspectRatio
        } else {
            normWidth / sigAspectRatio
        }
        onPlacementChanged(
            SignaturePlacement(
                pageIndex = currentPageIndex,
                normalizedX = normX,
                normalizedY = normY,
                normalizedWidth = normWidth,
                normalizedHeight = normHeight
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Page Navigation (if multi-page)
        if (totalPages > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                    enabled = currentPageIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Default.ArrowBack, contentDescription = "Previous Page")
                }
                Text(
                    text = "Page ${currentPageIndex + 1} of $totalPages",
                    style = MaterialTheme.typography.titleSmall
                )
                IconButton(
                    onClick = { if (currentPageIndex < totalPages - 1) currentPageIndex++ },
                    enabled = currentPageIndex < totalPages - 1
                ) {
                    Icon(Icons.AutoMirrored.Default.ArrowForward, contentDescription = "Next Page")
                }
            }
        }

        // PDF Page + Drag Overlay Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (isLoadingPage || renderedPageBitmap == null) {
                CircularProgressIndicator()
            } else {
                val pageBmp = renderedPageBitmap!!

                BoxWithConstraints(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(Color.White)
                        .border(1.dp, Color.LightGray, MaterialTheme.shapes.small),
                    contentAlignment = Alignment.TopStart
                ) {
                    val containerWidth = maxWidth
                    val containerHeight = maxHeight

                    val pageAspect = pageBmp.width.toFloat() / pageBmp.height.toFloat()
                    val containerAspect = containerWidth.value / containerHeight.value

                    val (displayedWidth, displayedHeight) = if (pageAspect > containerAspect) {
                        containerWidth to (containerWidth / pageAspect)
                    } else {
                        (containerHeight * pageAspect) to containerHeight
                    }

                    Box(
                        modifier = Modifier
                            .size(displayedWidth, displayedHeight)
                            .background(Color.White)
                    ) {
                        // PDF Page rendering
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = "PDF Page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Draggable Signature Overlay
                        val sigWidthDp = displayedWidth * normScale
                        val sigHeightDp = sigWidthDp / sigAspectRatio

                        val offsetX = displayedWidth * normX
                        val offsetY = displayedHeight * normY

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        offsetX.toPx().roundToInt(),
                                        offsetY.toPx().roundToInt()
                                    )
                                }
                                .size(sigWidthDp, sigHeightDp)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                                .background(Color.Transparent)
                                .pointerInput(displayedWidth, displayedHeight) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val deltaNormX = dragAmount.x / displayedWidth.toPx()
                                        val deltaNormY = dragAmount.y / displayedHeight.toPx()

                                        normX = (normX + deltaNormX).coerceIn(0f, 1f - normScale)
                                        normY = (normY + deltaNormY).coerceIn(0f, 0.95f)
                                    }
                                }
                        ) {
                            Image(
                                bitmap = signatureBitmap.asImageBitmap(),
                                contentDescription = "Signature",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Signature Size Slider
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Size:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Slider(
                value = normScale,
                onValueChange = { normScale = it },
                valueRange = 0.15f..0.7f,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "Drag the signature box to place it on the document",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
