package com.greatpdf.app.presentation.dashboard

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.greatpdf.app.R
import com.greatpdf.app.domain.model.ConversionType
import com.greatpdf.app.domain.model.PdfMetadata
import com.greatpdf.app.presentation.common.EditMetadataDialog
import com.greatpdf.app.presentation.dashboard.components.ConversionResultDialog
import com.greatpdf.app.presentation.dashboard.components.ConvertTab
import com.greatpdf.app.presentation.dashboard.components.DocumentCard
import com.greatpdf.app.presentation.dashboard.components.EmptyStateView
import com.greatpdf.app.presentation.dashboard.components.PdfToolsTab
import com.greatpdf.app.presentation.dashboard.components.SearchBar
import com.greatpdf.app.presentation.editor.components.PageNumberDialog
import com.greatpdf.app.presentation.editor.components.WatermarkDialog
import com.greatpdf.app.presentation.scan.ScanViewModel
import kotlinx.coroutines.launch
import java.io.File

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class DashboardTab {
    HOME,
    CONVERT,
    PDF_TOOLS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToEditor: (String) -> Unit,
    onNavigateToViewer: (Int) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToMerge: () -> Unit,
    onNavigateToSplit: (fileUri: String?) -> Unit,
    onNavigateToSign: (documentId: Int?, fileUri: String?) -> Unit,
    onNavigateToCompress: (documentId: Int?, fileUri: String?) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val scanSessionId by scanViewModel.scanSessionId.collectAsState()

    var currentTab by remember { mutableStateOf(DashboardTab.HOME) }

    // Rename dialog state
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDocId by remember { mutableStateOf(0) }
    var renameText by remember { mutableStateOf("") }

    var pendingConversionType by remember { mutableStateOf<ConversionType?>(null) }

    // Direct PDF Tool state
    var pendingWatermarkUri by remember { mutableStateOf<Uri?>(null) }
    var showWatermarkDialog by remember { mutableStateOf(false) }

    var pendingPageNumberUri by remember { mutableStateOf<Uri?>(null) }
    var showPageNumberDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(scanSessionId) {
        scanSessionId?.let { id ->
            onNavigateToEditor(id)
            scanViewModel.onSessionHandled()
        }
    }

    LaunchedEffect(uiState.importError) {
        uiState.importError?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            scanResult?.pages?.let { pages ->
                val uris = pages.map { it.imageUri }
                scanViewModel.processScanResult(uris)
            }
        }
    }

    // Add Page / Import PDF launcher
    val addPagesPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.importPdfForEditing(it) { sessionId ->
                onNavigateToEditor(sessionId)
            }
        }
    }

    // Conversion Source File Picker Launcher
    val conversionPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val type = pendingConversionType
        if (uri != null && type != null) {
            viewModel.convertDocument(
                type = type,
                uri = uri,
                onNavigateToEditor = { sessionId ->
                    onNavigateToEditor(sessionId)
                }
            )
        }
        pendingConversionType = null
    }

    // Sign Document File Picker Launcher -> Direct to Sign Screen
    val signPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            onNavigateToSign(null, it.toString())
        }
    }

    // Compress Document File Picker Launcher -> Direct to Compress Screen
    val compressPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            onNavigateToCompress(null, it.toString())
        }
    }

    // Split Document File Picker Launcher -> Direct to Split Screen
    val splitPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            onNavigateToSplit(it.toString())
        }
    }

    // Watermark Document File Picker Launcher -> Direct to Watermark Dialog
    val watermarkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingWatermarkUri = uri
            showWatermarkDialog = true
        }
    }

    // Page Number Document File Picker Launcher -> Direct to Page Number Dialog
    val pageNumberPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingPageNumberUri = uri
            showPageNumberDialog = true
        }
    }

    // Import files (+) launcher (supports PDFs and images)
    val importFilesPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importFilesForEditing(uris) { sessionId ->
                onNavigateToEditor(sessionId)
            }
        }
    }

    // Metadata dialog state
    var showMetadataDialog by remember { mutableStateOf(false) }
    var editingMetadata by remember { mutableStateOf(PdfMetadata()) }

    // Direct Watermark Dialog
    if (showWatermarkDialog && pendingWatermarkUri != null) {
        WatermarkDialog(
            onDismiss = {
                showWatermarkDialog = false
                pendingWatermarkUri = null
            },
            onApply = { text, isDiagonal, opacity, color, _ ->
                val uri = pendingWatermarkUri
                showWatermarkDialog = false
                pendingWatermarkUri = null
                if (uri != null) {
                    viewModel.applyWatermarkToPdf(
                        uri = uri,
                        watermarkText = text,
                        isDiagonal = isDiagonal,
                        opacity = opacity,
                        colorInt = color.toArgb(),
                        onSuccess = { docId ->
                            scope.launch {
                                snackbarHostState.showSnackbar("Watermark applied successfully!")
                            }
                            onNavigateToViewer(docId)
                        }
                    )
                }
            }
        )
    }

    // Direct Page Number Dialog
    if (showPageNumberDialog && pendingPageNumberUri != null) {
        PageNumberDialog(
            onDismiss = {
                showPageNumberDialog = false
                pendingPageNumberUri = null
            },
            onApply = { position, format ->
                val uri = pendingPageNumberUri
                showPageNumberDialog = false
                pendingPageNumberUri = null
                if (uri != null) {
                    viewModel.applyPageNumbersToPdf(
                        uri = uri,
                        position = position,
                        format = format,
                        onSuccess = { docId ->
                            scope.launch {
                                snackbarHostState.showSnackbar("Page numbers added successfully!")
                            }
                            onNavigateToViewer(docId)
                        }
                    )
                }
            }
        )
    }

    // Processing Tool Overlay
    if (uiState.isProcessingTool) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Processing Document") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Column {
                        Text(uiState.toolProgressText.ifBlank { "Processing..." })
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Please wait a moment...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )
    }

    // Conversion Loading Dialog
    if (uiState.isConverting) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = {
                Text("Converting Document")
            },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Column {
                        Text(
                            text = uiState.activeConversionType?.title ?: "Processing...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "100% Offline conversion in progress...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        )
    }

    // Conversion Non-PDF Result Dialog (Text, Images, Docx, Xlsx)
    uiState.conversionResult?.let { result ->
        ConversionResultDialog(
            result = result,
            onDismiss = { viewModel.dismissConversionResult() }
        )
    }

    // Rename Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text("Document Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = {
                            showRenameDialog = false
                            scope.launch {
                                editingMetadata = viewModel.readDocumentMetadata(renameDocId)
                                showMetadataDialog = true
                            }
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
                        if (renameText.isNotBlank()) {
                            viewModel.renameDocument(renameDocId, renameText.trim())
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
            initialMetadata = editingMetadata,
            onDismiss = { showMetadataDialog = false },
            onSave = { updatedMeta ->
                showMetadataDialog = false
                viewModel.updateDocumentMetadata(
                    documentId = renameDocId,
                    metadata = updatedMeta,
                    onComplete = {
                        scope.launch {
                            snackbarHostState.showSnackbar("Metadata updated successfully")
                        }
                    },
                    onError = { err ->
                        scope.launch {
                            snackbarHostState.showSnackbar(err)
                        }
                    }
                )
            }
        )
    }

    // Loading overlay when importing PDF pages into editor
    if (uiState.isImportingPdf) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Loading PDF Pages") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Text("Preparing pages for editing...")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { 
                    val screenTitle = when (currentTab) {
                        DashboardTab.HOME -> stringResource(R.string.app_name)
                        DashboardTab.CONVERT -> "Convert"
                        DashboardTab.PDF_TOOLS -> "PDF Tools"
                    }
                    Text(screenTitle, style = MaterialTheme.typography.headlineLarge) 
                },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                // 1. Home Tab
                NavigationBarItem(
                    selected = currentTab == DashboardTab.HOME,
                    onClick = { currentTab = DashboardTab.HOME },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == DashboardTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = "Home"
                        )
                    },
                    label = { Text("Home") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 2. Convert Tab
                NavigationBarItem(
                    selected = currentTab == DashboardTab.CONVERT,
                    onClick = { currentTab = DashboardTab.CONVERT },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == DashboardTab.CONVERT) Icons.Filled.Transform else Icons.Outlined.Transform,
                            contentDescription = "Convert"
                        )
                    },
                    label = { Text("Convert") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 3. PDF Tools Tab
                NavigationBarItem(
                    selected = currentTab == DashboardTab.PDF_TOOLS,
                    onClick = { currentTab = DashboardTab.PDF_TOOLS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == DashboardTab.PDF_TOOLS) Icons.Filled.Build else Icons.Outlined.Build,
                            contentDescription = "PDF Tools"
                        )
                    },
                    label = { Text("PDF Tools") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }
        },
        floatingActionButton = {
            if (currentTab == DashboardTab.HOME) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Import files (+) FAB
                    SmallFloatingActionButton(
                        onClick = {
                            importFilesPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Import Files to Edit")
                    }

                    // Camera Scan FAB
                    FloatingActionButton(
                        onClick = { 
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
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Error: Activity context not found")
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Scan Document")
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (currentTab) {
                DashboardTab.HOME -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        SearchBar(
                            query = searchQuery,
                            onQueryChange = viewModel::onSearchQueryChanged
                        )
                        
                        if (!uiState.isLoading) {
                            if (uiState.documents.isEmpty()) {
                                EmptyStateView()
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp)
                                ) {
                                    items(
                                        items = uiState.documents,
                                        key = { it.id }
                                    ) { document ->
                                        DocumentCard(
                                            document = document,
                                            onClick = { onNavigateToViewer(document.id) },
                                            onShare = {
                                                val uri = Uri.parse(document.fileUri)
                                                val contentUri = if (uri.scheme == "file") {
                                                    val file = File(uri.path!!)
                                                    FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.fileprovider",
                                                        file
                                                    )
                                                } else {
                                                    uri
                                                }
                                                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(android.content.Intent.EXTRA_STREAM, contentUri)
                                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(android.content.Intent.createChooser(shareIntent, "Share PDF"))
                                            },
                                            onDelete = {
                                                viewModel.deleteDocument(document)
                                                scope.launch {
                                                    val result = snackbarHostState.showSnackbar(
                                                        message = "Document deleted",
                                                        actionLabel = "UNDO",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (result == SnackbarResult.ActionPerformed) {
                                                        viewModel.undoDelete()
                                                    }
                                                }
                                            },
                                            onRename = {
                                                renameDocId = document.id
                                                renameText = document.title
                                                showRenameDialog = true
                                            },
                                            onEditMetadata = {
                                                renameDocId = document.id
                                                scope.launch {
                                                    editingMetadata = viewModel.readDocumentMetadata(document.id)
                                                    showMetadataDialog = true
                                                }
                                            },
                                            onSign = {
                                                onNavigateToSign(document.id, null)
                                            },
                                            onCompress = {
                                                onNavigateToCompress(document.id, null)
                                            },
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DashboardTab.CONVERT -> {
                    ConvertTab(
                        onSelectConversion = { selectedType ->
                            pendingConversionType = selectedType
                            try {
                                conversionPickerLauncher.launch(selectedType.mimeTypes)
                            } catch (e: Exception) {
                                conversionPickerLauncher.launch(arrayOf("*/*"))
                            }
                        }
                    )
                }

                DashboardTab.PDF_TOOLS -> {
                    PdfToolsTab(
                        onNavigateToMerge = onNavigateToMerge,
                        onNavigateToSplit = { splitPickerLauncher.launch(arrayOf("application/pdf")) },
                        onAddPages = { addPagesPickerLauncher.launch(arrayOf("application/pdf")) },
                        onNavigateToSign = { signPickerLauncher.launch(arrayOf("application/pdf")) },
                        onNavigateToCompress = { compressPickerLauncher.launch(arrayOf("application/pdf")) },
                        onWatermarkPdf = { watermarkPickerLauncher.launch(arrayOf("application/pdf")) },
                        onPageNumbers = { pageNumberPickerLauncher.launch(arrayOf("application/pdf")) }
                    )
                }
            }
        }
    }
}
