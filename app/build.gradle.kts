plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.greatpdf.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.greatpdf.app"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            // Exclude duplicate META-INF files from PdfBox
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
        }
    }
}

dependencies {
    // Compose BOM — manages all Compose library versions
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    // Core Android
    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.activity.compose)
    implementation(libs.material)

    // Navigation (Type-Safe with @Serializable routes)
    implementation(libs.navigation.compose)

    // Lifecycle
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Room Database (Local document metadata storage)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // ML Kit Document Scanner (on-device, via Google Play Services)
    implementation(libs.mlkit.document.scanner)

    // ML Kit Text Recognition (BUNDLED — 100% offline OCR)
    implementation(libs.mlkit.text.recognition)

    // PdfBox Android (PDF editing, merging, OCR text layer)
    implementation(libs.pdfbox.android)

    // PDF Viewer (Jetpack fragment)
    implementation(libs.pdf.viewer)
    implementation(libs.fragment.ktx)

    // Reorderable (drag & drop for LazyGrid)
    implementation(libs.reorderable)

    // Coil (async image loading with Compose)
    implementation(libs.coil.compose)

    // Coroutines
    implementation(libs.coroutines.android)

    // Kotlin Serialization (for type-safe navigation routes)
    implementation(libs.serialization.json)

    // Splash Screen
    implementation(libs.splashscreen)

    // Java 8+ Desugaring (for java.time on older devices)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Apache POI for reading/writing Word (.docx) and Excel (.xlsx)
    implementation("org.apache.poi:poi:5.2.3")
    implementation("org.apache.poi:poi-ooxml:5.2.3")
}
