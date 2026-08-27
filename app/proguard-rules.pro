# ProGuard rules for GreatPDF - Production Google Play Store Release

# Apache POI (Word .docx & Excel .xlsx engine)
-keep class org.apache.poi.** { *; }
-keep class org.apache.xmlbeans.** { *; }
-keep class org.openxmlformats.** { *; }
-keep class schemaorg_apache_xmlbeans.** { *; }
-dontwarn org.apache.poi.**
-dontwarn org.apache.xmlbeans.**
-dontwarn org.openxmlformats.**
-dontwarn schemaorg_apache_xmlbeans.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.osgi.**
-dontwarn org.osgi.framework.**
-dontwarn java.awt.**
-dontwarn javax.xml.stream.**
-dontwarn javax.xml.namespace.**
-dontwarn javax.imageio.**
-dontwarn org.apache.commons.codec.**
-dontwarn org.apache.commons.collections4.**
-dontwarn org.apache.commons.compress.**
-dontwarn org.apache.commons.io.**
-dontwarn org.apache.commons.math3.**
-dontwarn com.google.errorprone.annotations.**

# PdfBox-Android
-keep class com.tom_roush.pdfbox.** { *; }
-keep class org.apache.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.apache.fontbox.**

# ML Kit Document Scanner & Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.greatpdf.app.data.local.db.** { *; }

# Hilt & Dependency Injection
-keep class * extends android.app.Application { *; }
-keep class * extends androidx.fragment.app.Fragment { *; }
-keep class * extends androidx.activity.ComponentActivity { *; }
-keep class * extends androidx.lifecycle.ViewModel { *; }
-dontwarn dagger.hilt.**

# Kotlin Serialization & Domain Models
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.greatpdf.app.**$$serializer { *; }
-keepclassmembers class com.greatpdf.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.greatpdf.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.greatpdf.app.presentation.navigation.** { *; }
-keep class com.greatpdf.app.domain.model.** { *; }

# Coil Image Loading
-keep class coil.** { *; }
-dontwarn coil.**

# Jetpack Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
