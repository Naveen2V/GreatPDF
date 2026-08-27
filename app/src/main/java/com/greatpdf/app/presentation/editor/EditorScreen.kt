package com.greatpdf.app.presentation.editor

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewModule
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.greatpdf.app.domain.model.ImageFilterType
import com.greatpdf.app.presentation.editor.components.AnnotationStudioDialog
import com.greatpdf.app.presentation.editor.components.EditToolsBottomSheet
import com.greatpdf.app.presentation.editor.components.ExtractTextBottomSheet
import com.greatpdf.app.presentation.editor.components.FilterBottomSheet
import com.greatpdf.app.presentation.editor.components.PageActionBar
import com.greatpdf.app.presentation.editor.components.PageNumberDialog
import com.greatpdf.app.presentation.editor.components.PageThumbnail
import com.greatpdf.app.presentation.editor.components.PasswordProtectDialog
import com.greatpdf.app.presentation.editor.components.WatermarkDialog
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import com.greatpdf.app.presentation.common.EditMetadataDialog
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings

internal fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    scanSessionId: String,
    onNavigateBack: () -> Unit,
    onSaveComplete: () -> Unit,
    viewModel: EditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showFilterSheet by remember { mutableStateOf(false) }
    var showAnnotationStudio by remember { mutableStateOf(false) }
    var isBookView by remember { mutableStateOf(false) }

    // Title rename & save dialog state
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var customTitleText by remember { mutableStateOf("") }

    // Intercept back button to show compulsory Save or Discard dialog
    BackHandler(enabled = true) {
        showExitConfirmDialog = true
    }

    // PDF Tools Dialogs state
    var showToolsSheet by remember { mutableStateOf(false) }
    var showPageNumberDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showExtractTextSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            scanResult?.pages?.let { pages ->
                val uris = pages.map { it.imageUri }
                viewModel.addPagesToSession(uris)
            }
        }
    }

    LaunchedEffect(scanSessionId) {
        viewModel.loadSession(scanSessionId)
    }

    // Compulsory Save or Discard Dialog on Back
    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text("Save Document?") },
            text = {
                Text(
                    text = "Do you want to save this PDF before leaving or discard changes?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        viewModel.saveDocument(uiState.documentTitle) {
                            onSaveComplete()
                        }
                    }
                ) {
                    Text("Save PDF")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showExitConfirmDialog = false }) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            showExitConfirmDialog = false
                            viewModel.discardDraft {
                                onNavigateBack()
                            }
                        }
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }

    // Metadata dialog state
    var showMetadataDialog by remember { mutableStateOf(false) }

    // Direct Title Edit Dialog (when clicking title in top bar)
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Scan") },
            text = {
                Column {
                    OutlinedTextField(
                        value = customTitleText,
                        onValueChange = { customTitleText = it },
                        label = { Text("Document Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = {
                            showRenameDialog = false
                            showMetadataDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Full Metadata (Author, Subject, Tags)")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (customTitleText.isNotBlank()) {
                            viewModel.updateTitle(customTitleText.trim())
                        }
                        showRenameDialog = false
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Edit Metadata Dialog
    if (showMetadataDialog) {
        EditMetadataDialog(
            initialMetadata = uiState.metadata.copy(title = uiState.documentTitle),
            onDismiss = { showMetadataDialog = false },
            onSave = { updatedMeta ->
                showMetadataDialog = false
                viewModel.updateMetadata(updatedMeta)
                scope.launch {
                    snackbarHostState.showSnackbar("Metadata updated")
                }
            }
        )
    }

    // Save Dialog with Skip Option (when clicking Checkmark save)
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Document") },
            text = {
                Column {
                    Text(
                        text = "Enter a name for your PDF or skip to save with the default name.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customTitleText,
                        onValueChange = { customTitleText = it },
                        label = { Text("Document Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!uiState.documentPassword.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PDF Password Protection Enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val titleToSave = customTitleText.trim().ifBlank { uiState.documentTitle }
                        viewModel.updateTitle(titleToSave)
                        showSaveDialog = false
                        viewModel.saveDocument(titleToSave) {
                            onSaveComplete()
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showSaveDialog = false }) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            showSaveDialog = false
                            viewModel.saveDocument(uiState.documentTitle) {
                                onSaveComplete()
                            }
                        }
                    ) { Text("Skip") }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val onSurface = MaterialTheme.colorScheme.onBackground
                    Column(
                        modifier = Modifier
                            .clickable {
                                customTitleText = uiState.documentTitle
                                showRenameDialog = true
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = uiState.documentTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Rename",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            if (!uiState.documentPassword.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Protected",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (uiState.selectedPageIndices.isNotEmpty()) {
                            Text(
                                text = "${uiState.selectedCount} of ${uiState.pages.size} selected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Spacer(modifier = Modifier.height(2.dp))
                            Canvas(modifier = Modifier.fillMaxWidth(0.85f).height(2.dp)) {
                                val path = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width, 0f)
                                }
                                drawPath(
                                    path = path,
                                    color = onSurface.copy(alpha = 0.5f),
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                                    )
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showExitConfirmDialog = true }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
                actions = {
                    // Undo Button
                    IconButton(
                        onClick = viewModel::undo,
                        enabled = uiState.canUndo
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.Undo,
                            contentDescription = "Undo",
                            tint = if (uiState.canUndo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }

                    // Redo Button
                    IconButton(
                        onClick = viewModel::redo,
                        enabled = uiState.canRedo
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Default.Redo,
                            contentDescription = "Redo",
                            tint = if (uiState.canRedo) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    }

                    // Select All / Deselect All Button
                    if (uiState.pages.isNotEmpty()) {
                        IconButton(onClick = viewModel::toggleSelectAll) {
                            Icon(
                                imageVector = if (uiState.isAllSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = if (uiState.isAllSelected) "Deselect All" else "Select All",
                                tint = if (uiState.selectedPageIndices.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // View Mode Switcher
                    IconButton(onClick = { isBookView = !isBookView }) {
                        Icon(
                            if (isBookView) Icons.Default.ViewModule else Icons.Default.ViewCarousel, 
                            contentDescription = "Toggle View Mode"
                        )
                    }

                    // Save PDF Button
                    IconButton(
                        onClick = {
                            customTitleText = uiState.documentTitle
                            showSaveDialog = true
                        },
                        enabled = !uiState.isSaving && uiState.pages.isNotEmpty()
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                progress = { uiState.saveProgress },
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Check, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            PageActionBar(
                onAddPage = { 
                    val activity = context.findActivity()
                    if (activity != null) {
                        val options = GmsDocumentScannerOptions.Builder()
                            .setGalleryImportAllowed(true)
                            .setPageLimit(50)
                            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                            .build()
                        val scanner = GmsDocumentScanning.getClient(options)
                        scanner.getStartScanIntent(activity)
                            .addOnSuccessListener { intentSender ->
                                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                            }
                            .addOnFailureListener { e ->
                                scope.launch {
                                    snackbarHostState.showSnackbar("Failed to launch scanner: ${e.message}")
                                }
                            }
                    }
                },
                onRotate = {
                    val count = if (uiState.selectedPageIndices.isNotEmpty()) uiState.selectedCount else uiState.pages.size
                    viewModel.rotateSelectedPages()
                    scope.launch {
                        snackbarHostState.showSnackbar(if (uiState.selectedPageIndices.isNotEmpty()) "Rotated $count selected page(s) 90°" else "All pages rotated 90°")
                    }
                },
                onAnnotate = { showAnnotationStudio = true },
                onFilter = { showFilterSheet = true },
                onDelete = {
                    val count = uiState.selectedCount
                    viewModel.deleteSelectedPages()
                    scope.launch {
                        snackbarHostState.showSnackbar("Deleted $count page(s)")
                    }
                },
                onOpenTools = { showToolsSheet = true },
                isPageSelected = uiState.selectedPageIndices.isNotEmpty(),
                selectedCount = uiState.selectedCount
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isBookView) {
                val pagerState = rememberPagerState(pageCount = { uiState.pages.size })
                
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { index ->
                    val page = uiState.pages[index]
                    PageThumbnail(
                        page = page,
                        pageNumber = index + 1,
                        isSelected = uiState.selectedPageIndices.contains(index),
                        isFullScreen = true,
                        onClick = { viewModel.toggleSelectPage(index) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                val lazyGridState = rememberLazyGridState()
                val reorderableLazyGridState = rememberReorderableLazyGridState(lazyGridState) { from, to ->
                    viewModel.movePage(from.index, to.index)
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = lazyGridState,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(uiState.pages, key = { _, page -> page.id }) { index, page ->
                        ReorderableItem(reorderableLazyGridState, key = page.id) { isDragging ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .longPressDraggableHandle()
                            ) {
                                PageThumbnail(
                                    page = page,
                                    pageNumber = index + 1,
                                    isSelected = uiState.selectedPageIndices.contains(index),
                                    onClick = { viewModel.toggleSelectPage(index) },
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        
        // Filter BottomSheet
        if (showFilterSheet && uiState.selectedPageIndices.isNotEmpty()) {
            val initialFilter = uiState.selectedPageIndex?.let { uiState.pages.getOrNull(it)?.filterType } ?: ImageFilterType.ORIGINAL
            FilterBottomSheet(
                currentFilter = initialFilter,
                onFilterSelected = { filterType ->
                    viewModel.applyFilterToSelectedPages(filterType)
                },
                onDismissRequest = { showFilterSheet = false }
            )
        }

        // Annotation Studio Dialog
        if (showAnnotationStudio && uiState.selectedPageIndex != null) {
            val selIdx = uiState.selectedPageIndex!!
            AnnotationStudioDialog(
                pageUri = uiState.pages[selIdx].fileUri,
                onDismiss = { showAnnotationStudio = false },
                onSaveAnnotation = { annotatedBitmap ->
                    viewModel.applyAnnotationToPage(selIdx, annotatedBitmap)
                    showAnnotationStudio = false
                }
            )
        }

        // PDF Edit Tools BottomSheet
        if (showToolsSheet) {
            EditToolsBottomSheet(
                onDismissRequest = { showToolsSheet = false },
                onAddPageNumbers = { showPageNumberDialog = true },
                onAddWatermark = { showWatermarkDialog = true },
                onRotatePages = {
                    val count = if (uiState.selectedPageIndices.isNotEmpty()) uiState.selectedCount else uiState.pages.size
                    viewModel.rotateSelectedPages()
                    scope.launch {
                        snackbarHostState.showSnackbar(if (uiState.selectedPageIndices.isNotEmpty()) "Rotated $count selected page(s) 90°" else "All pages rotated 90°")
                    }
                },
                onProtectPdf = { showPasswordDialog = true },
                onExtractText = {
                    showExtractTextSheet = true
                    viewModel.extractTextFromPages(context)
                },
                onEditMetadata = {
                    showMetadataDialog = true
                },
                selectedPageCount = uiState.selectedCount
            )
        }

        // Page Numbers Dialog
        if (showPageNumberDialog) {
            PageNumberDialog(
                onDismiss = { showPageNumberDialog = false },
                onApply = { position, format ->
                    viewModel.applyPageNumbers(position, format)
                    scope.launch {
                        snackbarHostState.showSnackbar("Page numbers added to all pages")
                    }
                }
            )
        }

        // Watermark Dialog
        if (showWatermarkDialog) {
            WatermarkDialog(
                onDismiss = { showWatermarkDialog = false },
                selectedPageCount = uiState.selectedCount,
                totalPageCount = uiState.pages.size,
                onApply = { text, isDiagonal, opacity, color, selectedOnly ->
                    viewModel.applyWatermark(
                        text = text,
                        isDiagonal = isDiagonal,
                        opacity = opacity,
                        color = color,
                        targetIndices = if (selectedOnly && uiState.selectedPageIndices.isNotEmpty()) uiState.selectedPageIndices else null
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar(if (selectedOnly && uiState.selectedPageIndices.isNotEmpty()) "Watermark applied to ${uiState.selectedCount} selected page(s)" else "Watermark applied to all pages")
                    }
                }
            )
        }

        // Password Protect Dialog
        if (showPasswordDialog) {
            PasswordProtectDialog(
                currentPassword = uiState.documentPassword,
                onDismiss = { showPasswordDialog = false },
                onSetPassword = { pass ->
                    viewModel.setPassword(pass)
                    scope.launch {
                        if (!pass.isNullOrBlank()) {
                            snackbarHostState.showSnackbar("Password protection enabled")
                        } else {
                            snackbarHostState.showSnackbar("Password protection removed")
                        }
                    }
                }
            )
        }

        // Extract Text OCR BottomSheet
        if (showExtractTextSheet) {
            ExtractTextBottomSheet(
                extractedText = uiState.extractedText,
                isLoading = uiState.isExtractingText,
                onDismissRequest = {
                    showExtractTextSheet = false
                    viewModel.clearExtractedText()
                }
            )
        }
    }
}
