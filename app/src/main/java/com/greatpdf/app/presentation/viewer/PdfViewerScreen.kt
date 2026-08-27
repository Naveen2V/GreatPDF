package com.greatpdf.app.presentation.viewer

import android.content.Intent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commit
import com.greatpdf.app.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.pdf.viewer.fragment.PdfViewerFragment
import com.greatpdf.app.presentation.viewer.components.ViewerToolbar
import java.io.File

@Composable
fun PdfViewerScreen(
    documentId: Int,
    onNavigateBack: () -> Unit,
    onNavigateToEditor: (String) -> Unit,
    onNavigateToSign: (Int) -> Unit = {},
    viewModel: PdfViewerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Rename dialog state
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    // Rename Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Document Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            viewModel.renameDocument(renameText.trim())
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

    Scaffold(
        topBar = {
            ViewerToolbar(
                title = uiState.title,
                onNavigateBack = onNavigateBack,
                onTitleClick = {
                    renameText = uiState.title
                    showRenameDialog = true
                },
                onSign = {
                    onNavigateToSign(documentId)
                },
                onEdit = {
                    viewModel.extractPagesForEditing(
                        onSessionReady = { sessionId ->
                            onNavigateToEditor(sessionId)
                        },
                        onError = { error ->
                            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                        }
                    )
                },
                onShare = {
                    uiState.fileUri?.let { uri ->
                        // Determine if it's a file URI and share using FileProvider
                        if (uri.scheme == "file") {
                            val file = File(uri.path!!)
                            val contentUri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
                        } else {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
                        }
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator()
            } else if (uiState.fileUri != null) {
                // Fragment setup
                val viewId = remember { View.generateViewId() }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val themeWrapper = ContextThemeWrapper(ctx, R.style.Theme_GreatPDF)
                        FragmentContainerView(themeWrapper).apply { id = viewId }
                    },
                    update = { view ->
                        // Unwrap ContextThemeWrapper if necessary
                        var currentContext = view.context
                        while (currentContext is android.content.ContextWrapper) {
                            if (currentContext is FragmentActivity) break
                            currentContext = currentContext.baseContext
                        }
                        val fragmentManager = (currentContext as? FragmentActivity)?.supportFragmentManager
                        if (fragmentManager != null) {
                            val contentUri = if (uiState.fileUri?.scheme == "file") {
                                val file = File(uiState.fileUri!!.path!!)
                                FileProvider.getUriForFile(
                                    view.context,
                                    "${view.context.packageName}.fileprovider",
                                    file
                                )
                            } else {
                                uiState.fileUri
                            }
                            
                            var fragment = fragmentManager.findFragmentById(view.id) as? PdfViewerFragment
                            if (fragment == null) {
                                fragment = PdfViewerFragment()
                                fragmentManager.commit {
                                    replace(view.id, fragment)
                                }
                            }
                            fragment.documentUri = contentUri
                        }
                    }
                )
            } else {
                Text("Failed to load document", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
