<div align="center">

  <img src="GreatPDFapplogo.png" alt="GreatPDF Logo" width="140" height="140" />

  # 📄 GreatPDF — Next-Gen Android PDF Suite

  **A 100% Offline, Privacy-First, Zero-Cost Native Android PDF Scanner, Editor & Converter.**  
  *Engineered with Jetpack Compose, ML Kit on-device intelligence, and Clean Architecture.*

  <p align="center">
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" /></a>
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.12-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" /></a>
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/ML%20Kit-Bundled%20OCR-34A853?style=for-the-badge&logo=google&logoColor=white" alt="ML Kit" /></a>
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/PdfBox-Android-FF6F00?style=for-the-badge&logo=apache&logoColor=white" alt="PdfBox" /></a>
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/Room%20DB-2.6.1-EA4335?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room" /></a>
    <a href="#-tools--technologies-used"><img src="https://img.shields.io/badge/Hilt-2.53.1-00897B?style=for-the-badge&logo=dagger&logoColor=white" alt="Hilt" /></a>
  </p>

  <p align="center">
    <img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square" alt="License" />
    <img src="https://img.shields.io/badge/Android-Min%20SDK%2031%20|%20Target%20SDK%2035-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android Support" />
    <img src="https://img.shields.io/badge/Architecture-Clean%20%2B%20MVI%2FUDF-FF4081?style=flat-square" alt="Architecture" />
    <img src="https://img.shields.io/badge/Network-100%25%20Offline-black?style=flat-square&logo=airplayvideo&logoColor=white" alt="100% Offline" />
  </p>

</div>

---

## 📑 Table of Contents
1. [🛠️ Tools & Technologies Used](#-tools--technologies-used)
   - [Core Stack & UI](#-core-stack--ui-framework)
   - [Document Processing & Intelligence](#-document-processing--intelligence-engines)
   - [Architecture & Reactive State](#-architecture--reactive-state)
   - [Storage & Image Pipelines](#-storage--media-pipelines)
2. [⚡ Challenges & Issues Met (And How They Were Solved)](#-challenges--issues-met-and-how-they-were-solved)
   - [1. Out-of-Memory (OOM) Crashes on High-Resolution Scans](#1-out-of-memory-oom-crashes-on-high-resolution-scans)
   - [2. PDF Coordinate Inversion (ML Kit vs. PDF Box)](#2-pdf-coordinate-inversion-ml-kit-vs-pdf-box)
   - [3. Scoped Storage & Security Exceptions in Android 13+](#3-scoped-storage--security-exceptions-in-android-13)
   - [4. PdfBox Silent Failure & Resource Initialization](#4-pdfbox-silent-failure--resource-initialization)
   - [5. Room Database 2MB CursorWindow Allocation Limit](#5-room-database-2mb-cursorwindow-allocation-limit)
   - [6. UI Thread Freezes during Heavy Computation](#6-ui-thread-freezes-during-heavy-computation)
   - [7. Apache POI & META-INF Packaging Conflicts](#7-apache-poi--meta-inf-packaging-conflicts)
3. [🚀 Key Features & Real-World Uses](#-key-features--real-world-uses)
   - [Core Capabilities](#-core-capabilities)
   - [Practical Use Cases](#-practical-use-cases)
4. [🏗️ Architecture & Engineering](#️-architecture--engineering)
5. [📦 Getting Started & Build Instructions](#-getting-started--build-instructions)

---

# 🛠️ Tools & Technologies Used

GreatPDF is engineered exclusively with free, open-source (Apache 2.0 / MIT), production-tested native Android tools.

```
GreatPDF Technology Ecosystem
├── UI & UX ───────────► Jetpack Compose (BOM 2024.12) • Material 3 • Calvin Reorderable
├── PDF Processing ────► PdfBox-Android • AndroidX PDF Viewer Fragment • Apache POI (Docx/Xlsx)
├── Vision & OCR ──────► Google ML Kit Document Scanner • Bundled ML Kit Text Recognition
├── Architecture ──────► Clean Architecture • Kotlin Coroutines & Flow • Dagger-Hilt • KSP
└── Local Persistence ──► Room Database • Encrypted/SAF Storage • Coil Image Downsampling
```

### 🎨 Core Stack & UI Framework

| Technology | Version | Purpose & Technical Value |
|---|---|---|
| **Kotlin** | `2.1.0` | Modern, null-safe, concise programming language powering the entire codebase. |
| **Jetpack Compose** | `BOM 2024.12` | 100% declarative UI toolkit eliminating legacy XML layouts for maximum rendering speed and dynamic theming. |
| **Material Design 3** | `1.3.1` | Next-gen design system with dynamic color harmonization, fluid animations, and accessible typography. |
| **Navigation Compose** | `2.8.5` | Type-safe in-app routing utilizing KotlinX `@Serializable` route contracts. |
| **Reorderable** | `2.4.3` | Smooth drag-and-drop page reordering in LazyGrids and LazyColumns. |
| **Core SplashScreen** | `1.0.1` | Native Android 12+ splash screen integration with smooth entrance transitions. |

---

### 🧠 Document Processing & Intelligence Engines

| Engine | Version | Purpose & Technical Value |
|---|---|---|
| **Google ML Kit Document Scanner** | `16.0.0-beta1` | Hardware-accelerated document scanning with auto-edge detection, perspective correction, shadow removal, and contrast enhancement. |
| **Google ML Kit Text Recognition** | `16.0.1 (Bundled)` | Fully **offline on-device OCR** that requires zero network calls or cloud credits, preserving user privacy. |
| **PdfBox-Android** | `2.0.27.0` | Pure Apache 2.0 PDF manipulation engine used for page merging, splitting, watermarking, password encryption, and invisible searchable text overlay. |
| **AndroidX PDF Viewer** | `1.0.0-alpha04` | Native Jetpack PDF viewing fragment supporting smooth pinching, zooming, search, and text selection. |
| **Apache POI** | `5.2.3` | Robust document converter engine enabling bidirectional translation between PDF, Word (`.docx`), and Excel (`.xlsx`). |

---

### 🏛️ Architecture & Reactive State

| Tool | Version | Purpose & Technical Value |
|---|---|---|
| **Dagger Hilt** | `2.53.1` | Compile-time dependency injection across ViewModels, UseCases, Repositories, and Database clients. |
| **Room Database** | `2.6.1` | High-performance SQLite abstraction for local document metadata, reactive queries, and indexing. |
| **KSP (Kotlin Symbol Processing)**| `2.1.0-1.0.29` | High-speed annotation processor for Hilt and Room without KAPT overhead. |
| **Kotlin Coroutines & Flow** | `1.9.0` | Structured concurrency and asynchronous reactive data streams for zero UI blocking. |
| **Lifecycle Runtime Compose** | `2.8.7` | `collectAsStateWithLifecycle()` for safe, lifecycle-aware UI state consumption. |
| **KotlinX Serialization** | `1.7.3` | Reflection-free, high-speed JSON serialization for navigation routes and metadata. |

---

### 🗄️ Storage & Media Pipelines

| Tool | Version | Purpose & Technical Value |
|---|---|---|
| **Storage Access Framework (SAF)** | Native Android | Modern scoped storage management with `CreateDocument` and `OpenDocument` contracts. |
| **Coil Compose** | `2.7.0` | Asynchronous image loading with intelligent memory caching, auto-downsampling, and hardware bitmap support. |
| **Java 8+ Desugaring** | `2.1.4` | Enables modern `java.time` APIs and backward compatibility across older Android versions. |

---

# ⚡ Challenges & Issues Met (And How They Were Solved)

Building a high-throughput, offline PDF engine that operates directly on mobile hardware surfaced several complex technical bottlenecks. Here is how each hurdle was engineered and resolved:

```mermaid
graph TD
    subgraph Bottlenecks Encountered
        B1["1. High-Res OOM Crashes"]
        B2["2. Inverted PDF Coordinates"]
        B3["3. Android 13+ SecurityExceptions"]
        B4["4. PdfBox Font Loader Failures"]
        B5["5. 2MB CursorWindow Limit"]
        B6["6. Heavy CPU Freezes UI"]
    end

    subgraph Engineered Solutions
        S1["Sequential Processing & inSampleSize Downsampling"]
        S2["Y-Axis Inversion & Resolution Scaling Matrix"]
        S3["SAF Storage Contracts (CreateDocument/OpenDocument)"]
        S4["Early PDFBoxResourceLoader.init(AppModule)"]
        S5["Store Metadata in Room + Blobs on FileSystem"]
        S6["Strict Dispatchers.IO Thread Offloading"]
    end

    B1 --> S1
    B2 --> S2
    B3 --> S3
    B4 --> S4
    B5 --> S5
    B6 --> S6
```

---

### 1. Out-of-Memory (OOM) Crashes on High-Resolution Scans

> [!WARNING]
> **The Problem:** Modern smartphone cameras capture images at 4000×3000px (~36MB uncompressed in RAM per page). Attempting to hold a 15-page document simultaneously in memory easily exceeded the JVM heap limit, causing fatal `OutOfMemoryError` crashes.

* **Solution:**
  1. **Strict Sequential Streaming:** Images are processed, encoded into PDF pages, and immediately flushed/recycled one by one. Full-resolution bitmap lists are never retained in memory.
  2. **Intelligent Downsampling:** Implemented a custom `inSampleSize` calculator inside [`BitmapUtils`](file:///c:/Users/manoj/IdeaProjects/GreatPDF/app/src/main/java/com/greatpdf/app/utils/BitmapUtils.kt) that decodes boundaries first before loading exact thumbnail dimensions (≤ 512px) for UI grids.
  3. **Coil Pipeline:** Delegated grid image caching and lifecycle-aware cleanup directly to Coil.

---

### 2. PDF Coordinate Inversion (ML Kit vs. PDF Box)

> [!IMPORTANT]
> **The Problem:** When creating searchable PDFs with invisible text layers, text recognized by Google ML Kit appeared inverted or offset. ML Kit uses a **top-left origin** $(y=0 \text{ at top})$, while PDF standard coordinate space uses a **bottom-left origin** $(y=0 \text{ at bottom})$.

* **Solution:**
  Engineered [`PdfCoordinateMapper`](file:///c:/Users/manoj/IdeaProjects/GreatPDF/app/src/main/java/com/greatpdf/app/utils/PdfCoordinateMapper.kt) to perform exact coordinate transformation and aspect-ratio scaling:

$$\text{Scale}_X = \frac{\text{PDF Width}}{\text{Image Width}}, \quad \text{Scale}_Y = \frac{\text{PDF Height}}{\text{Image Height}}$$

$$\text{PDF}_X = \text{MLKit}_{\text{Left}} \times \text{Scale}_X, \quad \text{PDF}_Y = \text{PDF Height} - (\text{MLKit}_{\text{Bottom}} \times \text{Scale}_Y)$$

---

### 3. Scoped Storage & Security Exceptions in Android 13+

> [!CAUTION]
> **The Problem:** Legacy file paths like `Environment.getExternalStorageDirectory()` and direct `/sdcard/` access trigger immediate `SecurityException` crashes on Android 13+ (API 33+) due to Scoped Storage enforcement.

* **Solution:**
  1. Complete transition to the **Storage Access Framework (SAF)** using `ActivityResultContracts.CreateDocument` and `OpenDocument`.
  2. Intermediate cache artifacts (thumbnails, scanned frames) are isolated to `context.cacheDir` and purged automatically after document export.
  3. Persistent documents are addressed via immutable content `Uri` schemes.

---

### 4. PdfBox Silent Failure & Resource Initialization

> [!NOTE]
> **The Problem:** When performing font operations, text layering, or merging, `PdfBox-Android` would silently fail or crash due to missing glyph maps if its asset resource loader was not initialized beforehand.

* **Solution:**
  Injected initialization into the Hilt dependency lifecycle and `Application.onCreate()` via `PDFBoxResourceLoader.init(applicationContext)` before any PDF operations are executed.

---

### 5. Room Database 2MB CursorWindow Allocation Limit

> [!WARNING]
> **The Problem:** Storing raw PDF binary data (BLOBs) directly in Room SQLite rows triggers `CursorWindowAllocationException` as soon as files exceed Android's 2MB per-row cursor ceiling.

* **Solution:**
  - Room strictly persists **document metadata** (ID, Title, Page Count, File URI, Creation Timestamp, File Size).
  - The actual PDF payloads remain safely on the local file system / SAF sandbox, preventing cursor overflows.

---

### 6. UI Thread Freezes during Heavy Computation

> [!TIP]
> **The Problem:** Performing OCR extraction, image filtering, DOCX/XLSX conversions, and PDF compaction on the Main Thread caused UI stutter and ANR (Application Not Responding) dialogs.

* **Solution:**
  - All computational pipelines run inside `viewModelScope.launch(Dispatchers.IO)`.
  - Unidirectional Data Flow (UDF) pushes intermediate progress updates (`Loading`, `Processing(progress = 0.65f)`, `Success`) to the Compose UI via reactive `StateFlow`.

---

### 7. Apache POI & META-INF Packaging Conflicts

> [!IMPORTANT]
> **The Problem:** Integrating Apache POI and PdfBox caused Gradle build failures due to duplicate `META-INF/DEPENDENCIES`, `NOTICE`, and `LICENSE` files colliding during APK packaging.

* **Solution:**
  Configured custom packaging exclusion rules in [`app/build.gradle.kts`](file:///c:/Users/manoj/IdeaProjects/GreatPDF/app/build.gradle.kts):
  ```kotlin
  packaging {
      resources {
          excludes += "/META-INF/{AL2.0,LGPL2.1}"
          excludes += "/META-INF/DEPENDENCIES"
          excludes += "/META-INF/LICENSE"
          excludes += "/META-INF/NOTICE"
      }
  }
  ```

---

# 🚀 Key Features & Real-World Uses

GreatPDF provides an end-to-end mobile document management suite tailored for privacy-conscious professionals, students, and everyday users.

```
┌────────────────────────────────────────────────────────────────────────┐
│                        GREATPDF FEATURE MATRIX                         │
├───────────────────┬────────────────────┬───────────────────────────────┤
│ 📷 Scan & OCR     │ 🔄 Convert & Edit  │ ✍️ Security & Polish          │
│ • Auto Edge Detect│ • PDF ↔ DOCX       │ • Touch E-Signature           │
│ • Shadow Removal  │ • PDF ↔ Excel      │ • Custom Watermarks           │
│ • Offline OCR     │ • Merge & Split    │ • Page Numbering              │
│ • Searchable PDF  │ • Compress PDF     │ • Metadata & Password Control │
└───────────────────┴────────────────────┴───────────────────────────────┘
```

### 🌟 Core Capabilities

- **📸 Intelligent Document Scanning:** Google Play Services ML Kit scanner auto-crops, corrects angles, removes shadows, and sharpens documents in real-time.
- **🔍 100% Offline OCR (Searchable PDFs):** Generates invisible, selectable text layers atop scanned pages. Search and copy text within scanned documents without an internet connection.
- **🔄 Multi-Format Document Converter:**
  - **PDF to Word (`.docx`)** & **Word to PDF**
  - **PDF to Excel (`.xlsx`)** & **Excel to PDF**
  - **Images to PDF** & **PDF to Image Gallery**
  - **Text to PDF** & **PDF to Plain Text**
- **📑 Page Management & Reordering:** Intuitive drag-and-drop grid to rotate, delete, insert, or reorder pages on the fly.
- **🎨 Visual Filters:** Enhance document readability with *Original*, *Grayscale*, *High-Contrast B&W*, and *Whiteboard* modes.
- **🔀 Merge & Split Tools:** Combine multiple PDF documents into a single binder or extract specific page ranges into new files.
- **🗜️ Smart PDF Compression:** Reduce heavy document file sizes for seamless email attachment and cloud sharing without noticeable quality loss.
- **✍️ Digital Signatures & Annotations:** Draw or type signatures on an interactive canvas and stamp them onto any PDF page with customizable scale and placement.
- **🛡️ Watermarking & Page Numbering:** Protect documents with customizable diagonal/horizontal text watermarks and formatted headers/footers.

---

### 💼 Practical Use Cases

| Persona / Scenario | Problem | How GreatPDF Solves It |
|---|---|---|
| **🎓 Students & Researchers** | Handouts, book excerpts, and lecture notes are trapped in physical print or non-searchable photos. | Instantly scans notes into **Searchable PDFs** with offline OCR for fast keyword lookup during exam prep. |
| **🏢 Business & Legal** | Need to sign contracts, NDA agreements, and invoices on the go while keeping data confidential. | Generates and stamps **Digital E-Signatures** 100% on-device with zero cloud uploads or third-party telemetry. |
| **📊 Accounting & Finance** | Financial summaries and tables locked inside PDF statements need tabular editing. | Converts PDF tables directly into **Editable Excel (`.xlsx`)** spreadsheets. |
| **✈️ Travelers & Remote Workers**| Unstable internet access in transit, combined with strict file upload limits for visa/official portals. | **100% Offline functionality** + **Smart PDF Compression** to meet upload size restrictions anytime, anywhere. |

---

# 🏗️ Architecture & Engineering

GreatPDF adheres to Google-recommended **Clean Architecture** and **Unidirectional Data Flow (UDF)** principles:

```
┌─────────────────────────────────────────────────────────────┐
│                 PRESENTATION LAYER (Compose)                │
│   DashboardScreen • EditorScreen • ViewerScreen • SignScreen│
└──────────────────────────────┬──────────────────────────────┘
                               │ User Events (Intents)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 VIEWMODEL / STATE LAYER                     │
│    DashboardViewModel • EditorViewModel • ViewerViewModel   │
│             Exposes: StateFlow<UiState>                     │
└──────────────────────────────┬──────────────────────────────┘
                               │ Invokes UseCases
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                  DOMAIN LAYER (Pure Kotlin)                 │
│  CreatePdfUseCase • MergePdfsUseCase • ExtractTextUseCase   │
│  Repository Interfaces • Business Models (ScannedPage)     │
└──────────────────────────────┬──────────────────────────────┘
                               │ Implements Data Access
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                 DATA LAYER (Local Storage)                  │
│    DocumentRepositoryImpl • Room Database • CacheManager    │
│    PdfBoxEngine • ML Kit Vision • Apache POI Importer       │
└─────────────────────────────────────────────────────────────┘
```

---

# 📦 Getting Started & Build Instructions

### Prerequisites
- **Android Studio:** Ladybug (2024.2.1+) or newer
- **JDK:** Version 17+
- **Android SDK:** Min SDK 31 (Android 12) / Target SDK 35 (Android 15)

### Clone & Build
```bash
# Clone the repository
git clone https://github.com/Naveen2V/GreatPDF.git

# Navigate into the project directory
cd GreatPDF

# Build Debug APK
./gradlew assembleDebug

# Run Unit & Instrumentation Tests
./gradlew test
```

---

<div align="center">
  <sub>Built with ❤️ and modern Android engineering standards. 100% Free & Open Source.</sub>
</div>
