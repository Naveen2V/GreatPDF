package com.greatpdf.app.presentation.navigation

import kotlinx.serialization.Serializable

// Type-safe navigation routes using Kotlin Serialization

@Serializable
data object DashboardRoute

@Serializable
data class EditorRoute(
    val scanSessionId: String // Unique ID for the scan session (maps to cached files)
)

@Serializable
data class PdfViewerRoute(
    val documentId: Int // Room database document ID
)

@Serializable
data object MergeRoute

@Serializable
data class SplitRoute(
    val fileUri: String? = null
)

@Serializable
data class SignatureRoute(
    val documentId: Int? = null,
    val fileUri: String? = null
)

@Serializable
data class CompressRoute(
    val documentId: Int? = null,
    val fileUri: String? = null
)

@Serializable
data object SettingsRoute
