# GreatPDF — Android PDF Scanner & Editor
## AG IDE Master Instructions & Implementation Plan (v1.0)

> **Goal:** Build a production-grade, 100% offline, zero-cost native Android PDF scanner and editor that rivals Adobe Scan in features and UX.
>
> **This document is the single source of truth for all AI agents working on this project.**

---

## Table of Contents

1. [Project Constraints](#1-project-constraints)
2. [Verified Dependency Manifest](#2-verified-dependency-manifest)
3. [Project Structure](#3-project-structure)
4. [Architecture Rules](#4-architecture-rules)
5. [Bottleneck Prevention Rules](#5-bottleneck-prevention-rules)
6. [Feature Specifications](#6-feature-specifications)
7. [UI Structure & Screen Map](#7-ui-structure--screen-map)
8. [Room Database Schema](#8-room-database-schema)
9. [Build Configuration Reference](#9-build-configuration-reference)
10. [UI Design Resources](#10-ui-design-resources)
11. [Testing & Verification](#11-testing--verification)

---

## 1. Project Constraints

| Constraint | Rule |
|---|---|
| **Offline-Only** | The app MUST work 100% without internet. **DO NOT** implement Retrofit, OkHttp, or any network/cloud API calls. |
| **Zero Cost** | Use ONLY free, open-source (Apache 2.0 / MIT) libraries. **DO NOT** use iText (AGPL), PSPDFKit, Apryse, or any library requiring a commercial license. |
| **No XML Layouts** | All UI MUST be Jetpack Compose. Do not generate any XML layout files. |
| **No Deprecated Libraries** | Do not use `barteksc/AndroidPdfViewer`, Firebase ML Kit (deprecated), or any unmaintained library. |
| **Minimum SDK** | API 26 (Android 8.0) — Covers 97%+ of active devices. |
| **Target SDK** | API 35 (Android 15) |
| **Language** | Kotlin only. No Java files. |

---

## 2. Verified Dependency Manifest

> **All versions verified as of August 2026. Use these exact artifacts.**

### Build Tools

| Tool | Version | Notes |
|---|---|---|
| Android Gradle Plugin (AGP) | `9.3.1` | AGP 9.x has built-in Kotlin support |
| Gradle | `9.7.1` | Required by AGP 9.3.1 |
| Kotlin | `2.3.0` | Built into AGP 9.x — do NOT apply `org.jetbrains.kotlin.android` plugin separately |
| KSP (Kotlin Symbol Processing) | Aligned with Kotlin `2.3.x` | Required for Room & Hilt. Do NOT use KAPT. |
| JDK | `17` minimum | Required by AGP 9.x |

### App Dependencies

| Category | Artifact | Version | Purpose |
|---|---|---|---|
| **UI Framework** | `androidx.compose:compose-bom` | `2026.08.00` | BOM manages all Compose versions (Compose 1.12) |
| **Material Design** | `androidx.compose.material3:material3` | (via BOM) | Material 3 design system |
| **Navigation** | `androidx.navigation:navigation-compose` | `2.9.8` | Type-safe Compose navigation with `@Serializable` routes |
| **Serialization** | `org.jetbrains.kotlin.plugin.serialization` | `2.3.0` | Required for type-safe navigation |
| **Document Scanner** | `com.google.android.gms:play-services-mlkit-document-scanner` | `16.0.0` | On-device scanning via Google Play Services. No camera permission needed. |
| **OCR (Bundled)** | `com.google.mlkit:text-recognition` | `16.0.1` | Bundled model — works 100% offline. ~4MB per architecture added to APK. |
| **PDF Editing** | `com.tom-roush:pdfbox-android` | `2.0.27.0` | Apache 2.0 licensed. Merging, splitting, text layers, metadata editing. |
| **PDF Viewing** | `androidx.pdf:pdf-viewer-fragment` | `1.0.0-alpha19` | Jetpack PDF Viewer with annotation support, search, and selection. |
| **Local Database** | `androidx.room:room-runtime` | `2.8.4` | Local document metadata storage with Flow-based reactive queries. |
| **Room Compiler** | `androidx.room:room-compiler` (KSP) | `2.8.4` | Annotation processing via KSP. |
| **Room KTX** | `androidx.room:room-ktx` | `2.8.4` | Coroutine extensions for Room. |
| **Dependency Injection** | `com.google.dagger:hilt-android` | `2.60.1` | Google-recommended DI framework. |
| **Hilt Compiler** | `com.google.dagger:hilt-compiler` (KSP) | `2.60.1` | Annotation processing via KSP. |
| **Hilt Navigation** | `androidx.hilt:hilt-navigation-compose` | `1.2.0` | `hiltViewModel()` in Compose. |
| **Coroutines** | `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.9.0` | Background threading. |
| **Lifecycle** | `androidx.lifecycle:lifecycle-runtime-compose` | `2.8.7` | `collectAsStateWithLifecycle()` for lifecycle-aware state. |
| **Drag & Drop** | `sh.calvin.reorderable:reorderable` | `2.4.3` | Calvin-LL/Reorderable — drag-and-drop for LazyGrid/LazyColumn. |
| **Coil** | `io.coil-kt:coil-compose` | `2.7.0` | Efficient async image loading with caching & downsampling. |
| **Splash Screen** | `androidx.core:core-splashscreen` | `1.0.1` | Android 12+ splash screen API. |

### Libraries NOT to Use

| Library | Reason |
|---|---|
| `barteksc/AndroidPdfViewer` | Unmaintained, incompatible with modern AGP/NDK. |
| `com.itextpdf:itext7-core` | AGPL license — requires open-sourcing your app or buying a commercial license. |
| `com.google.android.gms:play-services-mlkit-text-recognition` | This is the *unbundled* OCR — requires internet to download models on first use. Use the *bundled* `com.google.mlkit:text-recognition` instead. |
| `Retrofit` / `OkHttp` | App is offline-only. No network layer needed. |
| Any Firebase library | Requires Google Cloud account & internet. |

---

## 3. Project Structure

> [!IMPORTANT]
> This structure follows Clean Architecture principles. It **CAN be modified/scaled**, but the layer separation (`data` → `domain` → `presentation`) **MUST be preserved**.

```
com.greatpdf.app
│
├── GreatPdfApplication.kt              # @HiltAndroidApp Application class
│
├── di/                                  # ── Dependency Injection ──
│   ├── AppModule.kt                     # Provides Room DB, Dispatchers, PDFBoxResourceLoader
│   └── RepositoryModule.kt             # Binds repository interfaces to implementations
│
├── data/                                # ── Data Layer (Local Only) ──
│   ├── local/
│   │   ├── db/
│   │   │   ├── GreatPdfDatabase.kt      # Room database class
│   │   │   ├── DocumentDao.kt           # Data Access Object
│   │   │   └── entity/
│   │   │       └── DocumentEntity.kt    # Room entity (documents_table)
│   │   └── cache/
│   │       └── ScanCacheManager.kt      # Manages Context.cacheDir for temp scan images
│   └── repository/
│       └── DocumentRepositoryImpl.kt    # Implements domain repository interface
│
├── domain/                              # ── Domain Layer (Pure Kotlin) ──
│   ├── model/
│   │   ├── ScannedPage.kt               # Data class: pageIndex, imageUri, ocrText, boundingBoxes
│   │   ├── PdfDocument.kt               # Data class: id, title, pageCount, fileUri, createdAt
│   │   └── ExportFormat.kt              # Sealed class: PDF, JPEG, SearchablePDF
│   ├── repository/
│   │   └── DocumentRepository.kt        # Interface — implemented in data layer
│   └── usecase/
│       ├── scan/
│       │   └── ProcessScanResultUseCase.kt       # Extracts URIs from GmsDocumentScanningResult
│       ├── pdf/
│       │   ├── CreatePdfFromImagesUseCase.kt     # Uses android.graphics.pdf.PdfDocument
│       │   ├── CreateSearchablePdfUseCase.kt     # Uses PdfBox + ML Kit OCR for invisible text layer
│       │   ├── MergePdfsUseCase.kt               # Uses PdfBox to merge multiple PDFs
│       │   ├── SplitPdfUseCase.kt                # Uses PdfBox to extract page ranges
│       │   ├── CompressPdfUseCase.kt             # Downsamples images, reduces quality
│       │   └── AddPasswordToPdfUseCase.kt        # Uses PdfBox encryption
│       ├── ocr/
│       │   └── ExtractTextFromImageUseCase.kt    # ML Kit bundled text recognition
│       ├── image/
│       │   ├── ApplyFilterUseCase.kt             # Grayscale, B&W, brightness, contrast
│       │   └── RotatePageUseCase.kt              # Bitmap rotation
│       └── export/
│           └── ExportDocumentUseCase.kt          # SAF export via CreateDocument contract
│
├── presentation/                        # ── UI Layer (Jetpack Compose) ──
│   ├── theme/
│   │   ├── Color.kt                     # App color palette
│   │   ├── Type.kt                      # Typography (Google Fonts: Inter or Outfit)
│   │   ├── Shape.kt                     # Corner radii, card shapes
│   │   └── Theme.kt                     # GreatPdfTheme with dynamic colors
│   │
│   ├── navigation/
│   │   ├── GreatPdfNavHost.kt           # NavHost with type-safe @Serializable routes
│   │   └── Routes.kt                    # All nav destinations as sealed objects/data classes
│   │
│   ├── dashboard/                       # ── Screen 1: Home Dashboard ──
│   │   ├── DashboardScreen.kt           # LazyColumn of saved PDFs + FAB to scan
│   │   ├── DashboardViewModel.kt        # StateFlow<DashboardUiState>
│   │   └── components/
│   │       ├── DocumentCard.kt          # Document item (thumbnail, title, date, size)
│   │       ├── SearchBar.kt             # Search documents by title
│   │       └── EmptyStateView.kt        # Shown when no documents exist
│   │
│   ├── scan/                            # ── Screen 2: Scan Trigger ──
│   │   ├── ScanScreen.kt               # Launches ML Kit Document Scanner intent
│   │   └── ScanViewModel.kt            # Handles GmsDocumentScanningResult
│   │
│   ├── editor/                          # ── Screen 3: Page Editor ──
│   │   ├── EditorScreen.kt             # Reorderable grid of scanned pages
│   │   ├── EditorViewModel.kt          # Page list state, reorder, filter application
│   │   └── components/
│   │       ├── PageThumbnail.kt         # Downsampled preview with drag handle
│   │       ├── PageActionBar.kt         # Rotate, delete, add page, apply filter
│   │       └── FilterBottomSheet.kt     # Filter selection (Original, Grayscale, B&W, Whiteboard)
│   │
│   ├── viewer/                          # ── Screen 4: PDF Viewer ──
│   │   ├── PdfViewerScreen.kt          # Uses Jetpack PdfViewerFragment
│   │   ├── PdfViewerViewModel.kt       # Loads PDF from SAF URI
│   │   └── components/
│   │       └── ViewerToolbar.kt         # Share, annotate, OCR text copy
│   │
│   ├── merge/                           # ── Screen 5: Merge PDFs ──
│   │   ├── MergeScreen.kt              # Select multiple PDFs to merge
│   │   └── MergeViewModel.kt
│   │
│   ├── signature/                       # ── Screen 6: E-Signature ──
│   │   ├── SignatureScreen.kt           # Canvas for drawing signature
│   │   ├── SignatureViewModel.kt
│   │   └── components/
│   │       └── SignatureCanvas.kt       # Compose Canvas with touch path tracking
│   │
│   └── settings/                        # ── Screen 7: Settings ──
│       ├── SettingsScreen.kt            # Default export format, theme, clear cache
│       └── SettingsViewModel.kt
│
└── utils/                               # ── Utilities ──
    ├── BitmapUtils.kt                   # inSampleSize calculation, safe decoding, recycling
    ├── PdfCoordinateMapper.kt           # Maps ML Kit bounding boxes → PDF coordinates
    ├── FileUtils.kt                     # SAF helpers, MIME type detection, cache cleanup
    └── Constants.kt                     # App-wide constants
```

---

## 4. Architecture Rules

### 4.1 MVVM + Unidirectional Data Flow (UDF)

```mermaid
graph TB
    UI["UI Layer (Compose)"] -->|"User Events"| VM["ViewModel"]
    VM -->|"StateFlow<UiState>"| UI
    VM -->|"suspend fun calls"| UC["Domain (UseCases)"]
    UC -->|"interface calls"| DATA["Data (Repository + Room)"]
```

**Data flows DOWN (State). Events flow UP (User actions). Never the reverse.**

### 4.2 State Management Rules

- **Every screen** has a dedicated `ViewModel`.
- **Every ViewModel** exposes a single `StateFlow<ScreenUiState>` — a sealed interface or data class representing ALL possible UI states (`Loading`, `Success`, `Error`, `Empty`).
- **UI events** flow upward via lambda callbacks or a sealed `Event` class.
- **Compose** observes state using `collectAsStateWithLifecycle()` — **never** `collectAsState()`.
- **Never** put business logic, database calls, or heavy computation in `@Composable` functions.

### 4.3 Dependency Injection (Hilt)

- `@HiltAndroidApp` on the Application class.
- `@AndroidEntryPoint` on the single Activity.
- `@HiltViewModel` on all ViewModels.
- Provide Room Database, DAO, `CoroutineDispatcher`, and `PDFBoxResourceLoader.init()` from `AppModule`.
- Bind repository interfaces to implementations in `RepositoryModule`.

---

## 5. Bottleneck Prevention Rules

> [!CAUTION]
> These are the top 6 reasons AI-generated Android apps crash in production. Every rule here is non-negotiable.

### 🚨 Bottleneck A: Out-of-Memory (OOM) Crashes

**Problem:** High-res camera images (4000×3000px, ~36MB in memory) will crash low-RAM devices when loaded simultaneously.

**Rules:**
1. **NEVER** hold an array/list of full-resolution `Bitmap` objects in a ViewModel or Activity.
2. **Thumbnails:** Use `BitmapFactory.Options` with calculated `inSampleSize` to downsample to ≤ 512px width for grids.
3. **PDF Generation:** Load, draw, and recycle **one** `Bitmap` at a time. Stream images into the PDF page sequentially.
4. **Use Coil** for all Compose image loading — it handles memory caching, downsampling, and bitmap recycling automatically.

```kotlin
// CORRECT: Calculate inSampleSize for thumbnails
fun decodeSampledBitmap(uri: Uri, reqWidth: Int, reqHeight: Int, context: Context): Bitmap {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
    options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
    options.inJustDecodeBounds = false
    return context.contentResolver.openInputStream(uri)!!.use {
        BitmapFactory.decodeStream(it, null, options)!!
    }
}

fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val (height, width) = options.outHeight to options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}
```

---

### 🚨 Bottleneck B: UI Thread Freezing

**Problem:** OCR, PDF generation, and image filtering are CPU-heavy. Running them on Main freezes the UI.

**Rules:**
1. **ALL** image processing, ML Kit OCR, PdfBox operations, and file I/O MUST execute inside `viewModelScope.launch(Dispatchers.IO)`.
2. The Main thread is **strictly** for Compose UI rendering.
3. Use `withContext(Dispatchers.Main)` only to post final state updates after background work completes.
4. Show loading indicators (shimmer, circular progress) during all background operations.

---

### 🚨 Bottleneck C: Storage SecurityException (Android 13+)

**Problem:** Android 13+ blocks `Environment.getExternalStorageDirectory()`. Using it crashes with `SecurityException`.

**Rules:**
1. **Exporting PDFs:** Use `ActivityResultContracts.CreateDocument("application/pdf")` via the Storage Access Framework (SAF).
2. **Importing PDFs:** Use `ActivityResultContracts.OpenDocument(arrayOf("application/pdf"))`.
3. **Importing Images:** Use `ActivityResultContracts.OpenMultipleDocuments(arrayOf("image/*"))` or `PickVisualMedia`.
4. **Temporary Files:** Save intermediate scanned JPEGs to `context.cacheDir`. Clean up after PDF generation.
5. **NEVER** use `Environment.getExternalStorageDirectory()`, `Environment.getExternalStoragePublicDirectory()`, or hardcoded `/sdcard/` paths.

---

### 🚨 Bottleneck D: PdfBox Initialization

**Problem:** PdfBox-Android requires explicit resource loader initialization. Without it, the library silently fails on font loading.

**Rule:** Call `PDFBoxResourceLoader.init(applicationContext)` in your Hilt `AppModule` or `Application.onCreate()` before any PdfBox operation.

```kotlin
@HiltAndroidApp
class GreatPdfApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}
```

---

### 🚨 Bottleneck E: PDF Coordinate System Mismatch

**Problem:** ML Kit OCR returns bounding boxes with **top-left origin** (y=0 at top). PDF coordinates use **bottom-left origin** (y=0 at bottom). Failing to convert produces garbled text placement.

**Rule:** Always transform coordinates:

```kotlin
// Convert ML Kit bounding box to PDF coordinates
fun mapToPdfCoordinates(
    mlKitRect: Rect,
    imageWidth: Int,
    imageHeight: Int,
    pdfPageWidth: Float,
    pdfPageHeight: Float
): Pair<Float, Float> {
    val scaleX = pdfPageWidth / imageWidth
    val scaleY = pdfPageHeight / imageHeight
    val pdfX = mlKitRect.left * scaleX
    val pdfY = pdfPageHeight - (mlKitRect.bottom * scaleY)  // FLIP Y-axis
    return Pair(pdfX, pdfY)
}
```

---

### 🚨 Bottleneck F: Room Database Misuse

**Problem:** Storing actual PDF binary data in Room causes `CursorWindowAllocationException` (2MB row limit).

**Rule:** Room stores **metadata ONLY** — title, date, page count, file URI string, file size. The actual PDF files live on the filesystem (accessed via SAF URIs).

---

## 6. Feature Specifications

### Feature 1: Seamless Batch Scanning

**Library:** `com.google.android.gms:play-services-mlkit-document-scanner:16.0.0`

**Behavior:**
- Launches Google's built-in scanner UI — auto-capture, edge detection, perspective correction, and filters (B&W, Grayscale, Whiteboard).
- Multi-page continuous scanning — camera stays open between pages.
- No camera permission required (handled by Google Play Services).
- Returns `GmsDocumentScanningResult` with a list of page `Uri`s.

**Configuration:**
```kotlin
val scannerOptions = GmsDocumentScannerOptions.Builder()
    .setGalleryImportAllowed(true)          // Allow importing from gallery
    .setResultFormats(
        GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
        GmsDocumentScannerOptions.RESULT_FORMAT_PDF
    )
    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
    // DO NOT call .setPageLimit() — allows unlimited multi-page scanning
    .build()

val scanner = GmsDocumentScanning.getClient(scannerOptions)
```

**Post-Scan Flow:**
1. Copy returned JPEG URIs to `context.cacheDir/scans/` for manipulation.
2. Navigate to `EditorScreen` with the cached page list.

> [!NOTE]
> ML Kit Scanner handles the camera UI entirely. You **cannot** customize the scanner layout, but you get hardware-accelerated scanning for free with zero engineering effort.

---

### Feature 2: Image-to-PDF Assembly (Simple, No OCR)

**Library:** `android.graphics.pdf.PdfDocument` (native Android SDK)

**When to Use:** Creating a PDF from scanned images WITHOUT an OCR text layer.

**Memory Rule:** Load one image → draw on PDF page → recycle bitmap → next image.

```kotlin
suspend fun createPdfFromImages(
    imageUris: List<Uri>,
    outputStream: OutputStream,
    context: Context
) = withContext(Dispatchers.IO) {
    val pdfDocument = PdfDocument()
    imageUris.forEachIndexed { index, uri ->
        val bitmap = decodeSampledBitmap(uri, MAX_PDF_WIDTH, MAX_PDF_HEIGHT, context)
        val pageInfo = PdfDocument.PageInfo.Builder(
            bitmap.width, bitmap.height, index + 1
        ).create()
        val page = pdfDocument.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        pdfDocument.finishPage(page)
        bitmap.recycle()  // CRITICAL: Free memory immediately
    }
    pdfDocument.writeTo(outputStream)
    pdfDocument.close()
}
```

---

### Feature 3: Searchable PDF with OCR

**Libraries:** ML Kit Text Recognition (bundled) + PdfBox-Android

**Process:**
1. Pass each cached JPEG to `TextRecognizer.process()`.
2. Extract `Text.TextBlock` → `Text.Line` → `Text.Element` with bounding `Rect`.
3. Create PDF pages with PdfBox, draw the image as the visible layer.
4. Overlay extracted text using `RenderingMode.NEITHER` (invisible text) at correct PDF coordinates.

**Critical Implementation:**
```kotlin
// Set invisible text rendering mode
contentStream.setRenderingMode(RenderingMode.NEITHER)

// For each OCR word:
for (word in ocrResults) {
    val (pdfX, pdfY) = mapToPdfCoordinates(
        word.boundingBox, imageWidth, imageHeight, pdfPageWidth, pdfPageHeight
    )
    contentStream.beginText()
    contentStream.setFont(PDType1Font.HELVETICA, calculatedFontSize)
    contentStream.newLineAtOffset(pdfX, pdfY)
    contentStream.showText(word.text)
    contentStream.endText()
}
```

> [!WARNING]
> **Coordinate mapping (Bottleneck E) is the #1 failure point.** ML Kit uses top-left origin; PDF uses bottom-left. Always flip the Y-axis.

---

### Feature 4: PDF Merging

**Library:** PdfBox-Android

```kotlin
suspend fun mergePdfs(inputStreams: List<InputStream>, outputStream: OutputStream) =
    withContext(Dispatchers.IO) {
        val merger = PDFMergerUtility()
        inputStreams.forEach { merger.addSource(it) }
        merger.destinationStream = outputStream
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())  // Prevents OOM
    }
```

---

### Feature 5: PDF Splitting

**Library:** PdfBox-Android

Extract page ranges into new `PDDocument` objects. Use `Splitter` class or manual page extraction.

---

### Feature 6: PDF Compression

**Approach:** Re-encode embedded images at lower quality/resolution, then reassemble.

1. Load each PDF page as a bitmap via `PdfRenderer`.
2. Re-compress as JPEG at 60-75% quality.
3. Reassemble into a new, smaller PDF.

---

### Feature 7: Page Management (Reorder, Rotate, Delete)

**Library:** `sh.calvin.reorderable:reorderable:2.4.3`

**UI:** `LazyVerticalGrid` with drag-and-drop handles.

**Rules:**
- Each grid item MUST have a unique, stable `key` (e.g., page UUID).
- Thumbnails must be downsampled (max 256px width for grid).
- Rotation: Apply matrix transformation and update the cached image.
- Delete: Remove from list and delete cached file.

---

### Feature 8: E-Signature

**Approach:** Compose `Canvas` with `Modifier.pointerInput` to track finger/stylus paths.

**Process:**
1. User draws on a Canvas composable.
2. Capture the drawing as a `Bitmap`.
3. Overlay the signature bitmap on the selected PDF page using PdfBox.
4. Save the modified PDF.

---

### Feature 9: Image Filters

| Filter | Technique |
|---|---|
| Original | No processing |
| Auto-Enhance | `ColorMatrix` with increased contrast + saturation |
| Grayscale | `ColorMatrix.setSaturation(0f)` |
| Black & White | Grayscale + threshold binarization |
| Whiteboard | Adaptive thresholding to remove shadows and boost text |

**Rule:** Apply filters on `Dispatchers.IO` and preview with downsampled thumbnails.

---

### Feature 10: PDF Password Protection

**Library:** PdfBox-Android

```kotlin
val protection = StandardProtectionPolicy(
    "ownerPassword",
    "userPassword",
    AccessPermission()
)
document.protect(protection)
```

---

### Feature 11: Export & Sharing

**Formats:** PDF, Searchable PDF, JPEG (individual pages), Long Image (stitched vertically).

**Mechanism:**
1. Generate the file to `context.cacheDir`.
2. **Sharing:** Use `FileProvider` + `Intent.ACTION_SEND`.
3. **Saving:** Use `ActivityResultContracts.CreateDocument("application/pdf")`.

---

## 7. UI Structure & Screen Map

```mermaid
graph TD
    A["Splash Screen"] --> B["Dashboard Screen"]
    B -->|"FAB: New Scan"| C["ML Kit Scanner"]
    B -->|"Tap Document"| D["PDF Viewer Screen"]
    B -->|"Menu: Import"| E["File Picker (SAF)"]
    B -->|"Menu: Merge"| F["Merge Screen"]
    C -->|"Returns Results"| G["Editor Screen"]
    E -->|"Returns Files"| G
    G -->|"Save"| B
    G -->|"Add Signature"| H["Signature Screen"]
    G -->|"Apply Filter"| I["Filter Bottom Sheet"]
    D -->|"Share"| J["Share Intent"]
    D -->|"OCR Text"| K["Copy Text Dialog"]
    F -->|"Merged"| B
    B -->|"Settings Icon"| L["Settings Screen"]
```

### Screen Details

#### Dashboard Screen (Home)
- **Layout:** `Scaffold` with `TopAppBar` (search icon, settings icon) + `LazyColumn` of `DocumentCard`s + `ExtendedFloatingActionButton` ("Scan").
- **Empty State:** Illustration + "Tap + to scan your first document" text.
- **Document Card:** Thumbnail (first page), title, date, page count, file size. Swipe-to-delete with undo snackbar.
- **Multi-select Mode:** Long press activates checkboxes for batch delete/merge/export.

#### Editor Screen (Post-Scan)
- **Layout:** `Scaffold` with top bar (title field, save button) + `LazyVerticalGrid` (2 columns) of `PageThumbnail`s + bottom action bar.
- **Bottom Bar:** Add Page, Rotate, Delete, Filter, Reorder toggle.
- **Drag & Drop:** Enabled via `sh.calvin.reorderable` when reorder mode is active.

#### PDF Viewer Screen
- **Layout:** Full-screen `PdfViewerFragment` (from `androidx.pdf:pdf-viewer-fragment`) embedded in Compose via `AndroidView` / `AndroidFragment`.
- **Toolbar:** Back, Share, OCR Text, Annotate toggle.

#### Merge Screen
- **Layout:** Select PDFs from document history (checkboxes) + drag-to-reorder merge sequence + "Merge" button.

#### Signature Screen
- **Layout:** Full-screen `Canvas` composable + color picker + stroke width slider + "Clear" / "Done" buttons.

#### Settings Screen
- **Options:** Default export format, theme (Light/Dark/System), clear cache, about/version.

---

## 8. Room Database Schema

### Entity

```kotlin
@Entity(tableName = "documents_table")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "date_created")
    val dateCreated: Long,              // Unix timestamp (millis) for sorting

    @ColumnInfo(name = "page_count")
    val pageCount: Int,

    @ColumnInfo(name = "file_uri")
    val fileUri: String,                // SAF Uri.toString() — NOT a raw file path

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,

    @ColumnInfo(name = "thumbnail_cache_path")
    val thumbnailCachePath: String?,    // Relative path in cacheDir for first-page thumbnail

    @ColumnInfo(name = "is_searchable")
    val isSearchable: Boolean = false   // Whether OCR text layer was applied
)
```

### DAO

```kotlin
@Dao
interface DocumentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Query("SELECT * FROM documents_table ORDER BY date_created DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents_table WHERE id = :documentId LIMIT 1")
    suspend fun getDocumentById(documentId: Int): DocumentEntity?

    @Query("SELECT * FROM documents_table WHERE title LIKE '%' || :query || '%' ORDER BY date_created DESC")
    fun searchDocuments(query: String): Flow<List<DocumentEntity>>

    @Delete
    suspend fun deleteDocument(document: DocumentEntity)

    @Query("DELETE FROM documents_table")
    suspend fun deleteAllDocuments()

    @Query("SELECT COUNT(*) FROM documents_table")
    suspend fun getDocumentCount(): Int
}
```

### Database Class

```kotlin
@Database(
    entities = [DocumentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GreatPdfDatabase : RoomDatabase() {
    abstract val documentDao: DocumentDao
}
```

### Hilt Provider

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GreatPdfDatabase {
        return Room.databaseBuilder(
            context,
            GreatPdfDatabase::class.java,
            "greatpdf_database"
        ).build()
    }

    @Provides
    fun provideDocumentDao(database: GreatPdfDatabase): DocumentDao {
        return database.documentDao
    }
}
```

---

## 9. Build Configuration Reference

### `build.gradle.kts` (Project-level)

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
```

### `build.gradle.kts` (App-level)

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.greatpdf.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.greatpdf.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2026.08.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Navigation (Type-Safe)
    implementation("androidx.navigation:navigation-compose:2.9.8")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Hilt DI
    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-compiler:2.60.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Room Database
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    // ML Kit Document Scanner (on-device, via Play Services)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")

    // ML Kit Text Recognition (BUNDLED — 100% offline OCR)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // PdfBox Android (PDF editing, merging, OCR text layer)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // Jetpack PDF Viewer (viewing, search, annotations)
    implementation("androidx.pdf:pdf-viewer-fragment:1.0.0-alpha19")

    // Reorderable (drag & drop for LazyGrid)
    implementation("sh.calvin.reorderable:reorderable:2.4.3")

    // Coil (async image loading)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Splash Screen
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Kotlin Serialization (for type-safe navigation routes)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Java 8+ Desugaring
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
}
```

---

## 10. UI Design Resources

Use these **free** resources to find and replicate Adobe Scan-quality UI designs:

| Resource | URL | Use For |
|---|---|---|
| **Mobbin** | [mobbin.com](https://mobbin.com) | Search "Adobe Scan", "Microsoft Lens", "CamScanner" for real-world app flows. Screenshot and feed to AI for Compose replication. |
| **v0 by Vercel** | [v0.dev](https://v0.dev) | Generate UI layouts from text prompts. Screenshot output and tell the agent: "Build this exact layout in Kotlin Jetpack Compose." |
| **Pageflows** | [pageflows.com](https://pageflows.com) | Video teardowns of scanner app user journeys. |
| **Dribbble** | [dribbble.com](https://dribbble.com) | Search "document scanner app" or "PDF editor UI" for visual inspiration. |
| **Google Fonts** | [fonts.google.com](https://fonts.google.com) | Use **Inter** or **Outfit** for clean, modern typography. Import via Compose `GoogleFont` API. |

### Design Principles for GreatPDF

1. **Dark Mode First** — Premium apps default to dark. Support Light/Dark/System.
2. **Material 3 Dynamic Colors** — Use `dynamicDarkColorScheme()` / `dynamicLightColorScheme()` on Android 12+, with a curated fallback palette.
3. **Micro-animations** — Page card entrance animations, FAB morphing, smooth transitions.
4. **Glassmorphism** — Subtle frosted glass effects on bottom sheets and dialogs.
5. **No generic colors** — Use a curated palette, not raw `Color.Red` / `Color.Blue`.

---

## 11. Testing & Verification

### Build Verification
- [ ] Project compiles without errors on AGP 9.3.1
- [ ] No deprecated API warnings from any listed dependency

### Feature Verification
- [ ] ML Kit Scanner launches and returns multi-page results
- [ ] Scanned images appear in EditorScreen grid
- [ ] Drag-and-drop reorder works in the grid
- [ ] PDF generated from images opens correctly
- [ ] OCR extracts text and produces searchable PDF
- [ ] PDF merge combines 2+ PDFs without corruption
- [ ] Export via SAF saves to user-chosen location
- [ ] Share intent opens system share sheet
- [ ] Password protection encrypts PDF correctly
- [ ] Signature overlay renders on correct page position
- [ ] App does not crash on devices with ≤ 3GB RAM when processing 20+ pages
- [ ] No `SecurityException` on Android 13+ file operations
- [ ] Room database persists and loads document history correctly
- [ ] Search filters documents by title

### Performance Targets
| Operation | Target |
|---|---|
| Dashboard cold launch | < 2 seconds |
| PDF generation (10 pages) | < 5 seconds |
| OCR per page | < 3 seconds |
| Peak memory during PDF generation | < 200MB |

---

## Resolved Decisions

| Decision | Answer |
|---|---|
| **Package Name** | `com.greatpdf.app` ✅ |
| **Theme** | **Dark mode by default**. Support Light/Dark/System toggle in Settings, but default to dark. |
| **MVP Scope** | **Core set first:** Scan → Edit (reorder/rotate/delete) → Save PDF → View PDF. Additional features (OCR, merge, signature, compression, password) added incrementally. |
| **UI Reference** | [Adobe Scan Designs on Behance](https://www.behance.net/gallery/75701065/Adobe-Scan-Designs) — detailed spec below. |

## UI Design Specification (From Adobe Scan Behance Reference)

> Based on the official Adobe Scan design case study by Hector Benitez. The GreatPDF app will adapt this design language to Material 3 / Jetpack Compose.

### Color System (Dark Mode Primary)

| Token | Value | Usage |
|---|---|---|
| `background` | `#121212` | App background |
| `surface` | `#1E1E1E` | Cards, bottom sheets, dialogs |
| `surfaceVariant` | `#2A2A2A` | Elevated surfaces, search bars |
| `primary` | `#2196F3` (Adobe Blue) | FAB, active states, Save button, crop handles, accent highlights |
| `primaryContainer` | `#1565C0` | Pressed/active state of primary |
| `onBackground` | `#FFFFFF` | Primary text on dark background |
| `onSurface` | `#E0E0E0` | Secondary text |
| `onSurfaceVariant` | `#9E9E9E` | Timestamps, metadata, hints |
| `outline` | `#424242` | Borders, dividers |
| `error` | `#CF6679` | Destructive actions (delete) |
| `scrim` | `#000000` / 60% alpha | Camera capture overlay |

### Typography (Inter / Google Fonts)

| Style | Weight | Size | Usage |
|---|---|---|---|
| `headlineLarge` | Bold | 28sp | Screen titles ("All Scans") |
| `titleMedium` | SemiBold | 16sp | Document card titles |
| `bodyMedium` | Regular | 14sp | Metadata (date, page count) |
| `labelSmall` | Regular | 12sp | File size, timestamps |

### Screen-by-Screen Layout (Adobe Scan Pattern → GreatPDF Adaptation)

#### Dashboard (Home Screen)
```
┌─────────────────────────────┐
│  GreatPDF          🔍  ⚙️  │  ← TopAppBar (title left, icons right)
├─────────────────────────────┤
│  RECENT  │  ALL SCANS       │  ← Tab row (underline indicator)
├─────────────────────────────┤
│  ┌─────────────────────┐    │
│  │ 📄 Thumbnail │ Title │    │  ← DocumentCard (horizontal layout)
│  │              │ Date  │    │    Leading: PDF first-page thumbnail
│  │              │ Pages │    │    Trailing: overflow menu (⋮)
│  └─────────────────────┘    │
│  ┌─────────────────────┐    │
│  │ 📄 Thumbnail │ Title │    │
│  │              │ Date  │    │
│  └─────────────────────┘    │
│                             │
│                        🔵   │  ← FAB (bottom-right, blue, scan icon)
└─────────────────────────────┘
```
- **Multi-select:** Long press enters selection mode with checkboxes + top action bar ("N Selected" + Share/Delete).
- **Swipe actions:** Swipe-to-delete with undo snackbar.
- **Empty state:** Centered illustration + "Scan your first document" + prominent FAB.

#### Editor Screen (Post-Scan)
```
┌─────────────────────────────┐
│  ✕  │  Untitled Scan  │ ✓   │  ← TopBar: Cancel, editable title, Save
├─────────────────────────────┤
│                             │
│  ┌─────┐  ┌─────┐          │
│  │ Pg1 │  │ Pg2 │          │  ← LazyVerticalGrid (2 columns)
│  │     │  │     │          │    Drag handles on each thumbnail
│  └─────┘  └─────┘          │
│  ┌─────┐  ┌─────┐          │
│  │ Pg3 │  │ Pg4 │          │
│  └─────┘  └─────┘          │
│                             │
├─────────────────────────────┤
│  ➕  🔄  🎨  🗑️  📐        │  ← Bottom action bar:
│  Add  Rotate Filter Del Crop│    Add Page, Rotate, Filter, Delete, Crop
└─────────────────────────────┘
```
- **Filter selection:** Modal bottom sheet slides up with filter previews (Original, Grayscale, B&W, Whiteboard).
- **Save action:** Generates PDF → saves to Room → navigates back to Dashboard.

#### PDF Viewer Screen
```
┌─────────────────────────────┐
│  ←  │  Document Title  │ ⋮  │  ← TopBar: Back, title, overflow menu
├─────────────────────────────┤
│                             │
│      ┌───────────────┐      │
│      │               │      │  ← PdfViewerFragment (full page)
│      │  PDF Page      │      │    Horizontal paging between pages
│      │  Content       │      │    Pinch-to-zoom
│      │               │      │
│      └───────────────┘      │
│                             │
├─────────────────────────────┤
│  📤  ✏️  📋               │  ← Bottom icons: Share, Annotate, Copy Text
└─────────────────────────────┘
```

### Component Design Tokens

| Component | Shape | Elevation | Notes |
|---|---|---|---|
| DocumentCard | `RoundedCornerShape(12.dp)` | 2.dp | Subtle shadow on dark surface |
| FAB | `CircleShape` | 6.dp | Adobe Blue background, white icon |
| Bottom Sheet | `RoundedCornerShape(topStart=16.dp, topEnd=16.dp)` | 8.dp | Drag handle indicator at top |
| Action Bar | Flat | 0.dp | Background matches surface color |
| Thumbnail | `RoundedCornerShape(8.dp)` | 1.dp | Clipped image with 1dp border |

---

> **Agent Directive Summary:**
>
> This app is strictly offline. Under no circumstances implement network calls.
> All image/PDF processing MUST execute on `Dispatchers.IO`.
> Use SAF for all file exports (Android 13+ compatible).
> Initialize `PDFBoxResourceLoader.init(context)` before any PdfBox operation.
> Transform OCR bounding box coordinates from top-left to bottom-left origin before PDF embedding.
> Never store binary PDF data in Room — metadata only.
>
> **Execution Order:** Scaffold Hilt DI → Room Database → Navigation → Dashboard → Scanner Integration → Editor → PDF Generation → OCR → Merge → Export → Signature → Settings.
