package com.greatpdf.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.greatpdf.app.presentation.compress.CompressScreen
import com.greatpdf.app.presentation.dashboard.DashboardScreen
import com.greatpdf.app.presentation.editor.EditorScreen
import com.greatpdf.app.presentation.merge.MergeScreen
import com.greatpdf.app.presentation.settings.SettingsScreen
import com.greatpdf.app.presentation.signature.SignatureScreen
import com.greatpdf.app.presentation.split.SplitScreen
import com.greatpdf.app.presentation.viewer.PdfViewerScreen

@Composable
fun GreatPdfNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = DashboardRoute
    ) {
        composable<DashboardRoute> {
            DashboardScreen(
                onNavigateToEditor = { scanSessionId ->
                    navController.navigate(EditorRoute(scanSessionId))
                },
                onNavigateToViewer = { documentId ->
                    navController.navigate(PdfViewerRoute(documentId))
                },
                onNavigateToSettings = {
                    navController.navigate(SettingsRoute)
                },
                onNavigateToMerge = {
                    navController.navigate(MergeRoute)
                },
                onNavigateToSplit = { fileUri ->
                    navController.navigate(SplitRoute(fileUri = fileUri))
                },
                onNavigateToSign = { documentId, fileUri ->
                    navController.navigate(SignatureRoute(documentId = documentId, fileUri = fileUri))
                },
                onNavigateToCompress = { documentId, fileUri ->
                    navController.navigate(CompressRoute(documentId = documentId, fileUri = fileUri))
                }
            )
        }

        composable<EditorRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<EditorRoute>()
            EditorScreen(
                scanSessionId = route.scanSessionId,
                onNavigateBack = { navController.popBackStack() },
                onSaveComplete = {
                    navController.popBackStack(DashboardRoute, inclusive = false)
                }
            )
        }

        composable<PdfViewerRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<PdfViewerRoute>()
            PdfViewerScreen(
                documentId = route.documentId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEditor = { scanSessionId ->
                    navController.navigate(EditorRoute(scanSessionId))
                },
                onNavigateToSign = { docId ->
                    navController.navigate(SignatureRoute(documentId = docId))
                }
            )
        }

        composable<MergeRoute> {
            MergeScreen(
                onNavigateBack = { navController.popBackStack() },
                onMergeSuccess = { documentId ->
                    navController.navigate(PdfViewerRoute(documentId)) {
                        popUpTo(DashboardRoute) { inclusive = false }
                    }
                }
            )
        }

        composable<SplitRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SplitRoute>()
            SplitScreen(
                fileUriStr = route.fileUri,
                onNavigateBack = { navController.popBackStack() },
                onSplitSuccess = { documentId ->
                    navController.navigate(PdfViewerRoute(documentId)) {
                        popUpTo(DashboardRoute) { inclusive = false }
                    }
                }
            )
        }

        composable<SignatureRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SignatureRoute>()
            SignatureScreen(
                documentId = route.documentId,
                fileUriStr = route.fileUri,
                onNavigateBack = { navController.popBackStack() },
                onSignSuccess = { documentId ->
                    navController.navigate(PdfViewerRoute(documentId)) {
                        popUpTo(DashboardRoute) { inclusive = false }
                    }
                }
            )
        }

        composable<CompressRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<CompressRoute>()
            CompressScreen(
                documentId = route.documentId,
                fileUriStr = route.fileUri,
                onNavigateBack = { navController.popBackStack() },
                onCompressSuccess = { documentId ->
                    navController.navigate(PdfViewerRoute(documentId)) {
                        popUpTo(DashboardRoute) { inclusive = false }
                    }
                }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
