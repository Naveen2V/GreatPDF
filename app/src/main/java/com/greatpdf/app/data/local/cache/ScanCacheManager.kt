package com.greatpdf.app.data.local.cache

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * Manages temporary scan images in Context.cacheDir.
 * All scanned JPEGs are stored here between ML Kit output and final PDF generation.
 * Cache is cleaned after PDF is successfully saved.
 * Images are compressed on ingest to keep PDFs small.
 */
class ScanCacheManager @Inject constructor(
    private val context: Context
) {
    private val scanCacheDir: File
        get() = File(context.cacheDir, "scans").apply { mkdirs() }

    companion object {
        /** Max pixel dimension for cached images — keeps quality while cutting file size. */
        private const val MAX_CACHE_DIMENSION = 1600
        /** JPEG compression quality (0-100). 80 gives great quality at ~5x smaller files. */
        private const val JPEG_QUALITY = 80
    }

    /**
     * Creates a new scan session directory and returns its unique ID.
     */
    fun createScanSession(): String {
        val sessionId = UUID.randomUUID().toString()
        File(scanCacheDir, sessionId).mkdirs()
        return sessionId
    }

    /**
     * Returns the directory for a specific scan session.
     */
    fun getSessionDir(sessionId: String): File {
        return File(scanCacheDir, sessionId).apply { mkdirs() }
    }

    /**
     * Decodes a content URI from ML Kit, scales it down to MAX_CACHE_DIMENSION,
     * and saves it as a compressed JPEG into the scan session cache.
     * Returns the local file URI.
     */
    suspend fun cacheScannedImage(sessionId: String, sourceUri: Uri, pageIndex: Int): Uri =
        withContext(Dispatchers.IO) {
            val sessionDir = getSessionDir(sessionId)
            val destFile = File(sessionDir, "page_${pageIndex}.jpg")

            // 1. Decode bounds only
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }

            // 2. Calculate inSampleSize for fast downsampling
            opts.inSampleSize = calculateInSampleSize(opts, MAX_CACHE_DIMENSION, MAX_CACHE_DIMENSION)
            opts.inJustDecodeBounds = false

            // 3. Decode the bitmap with downsampling
            var bitmap = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }

            // 4. Precisely scale if still larger than MAX_CACHE_DIMENSION
            if (bitmap != null) {
                val maxDim = maxOf(bitmap.width, bitmap.height)
                if (maxDim > MAX_CACHE_DIMENSION) {
                    val scale = MAX_CACHE_DIMENSION.toFloat() / maxDim
                    val newW = (bitmap.width * scale).toInt()
                    val newH = (bitmap.height * scale).toInt()
                    val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
                    if (scaled != bitmap) bitmap.recycle()
                    bitmap = scaled
                }

                // 5. Write compressed JPEG
                destFile.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                bitmap.recycle()
            }

            Uri.fromFile(destFile)
        }

    /**
     * Saves a Bitmap directly into the scan session cache as a compressed JPEG.
     */
    suspend fun cacheBitmap(sessionId: String, bitmap: Bitmap, pageIndex: Int): Uri =
        withContext(Dispatchers.IO) {
            val sessionDir = getSessionDir(sessionId)
            val destFile = File(sessionDir, "page_${pageIndex}.jpg")
            destFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            Uri.fromFile(destFile)
        }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    /**
     * Copies a list of content URIs (from ML Kit result) into the scan session cache,
     * appending them to any existing pages.
     * Returns the list of cached local Files.
     */
    suspend fun saveScanResults(sessionId: String, uris: List<Uri>): List<File> =
        withContext(Dispatchers.IO) {
            val existingPages = getSessionPages(sessionId)
            val maxIndex = existingPages.maxOfOrNull { 
                it.nameWithoutExtension.removePrefix("page_").toIntOrNull() ?: 0 
            } ?: -1

            val cachedFiles = mutableListOf<File>()
            uris.forEachIndexed { i, sourceUri ->
                val pageIndex = maxIndex + 1 + i
                val localUri = cacheScannedImage(sessionId, sourceUri, pageIndex)
                localUri.path?.let { path ->
                    cachedFiles.add(File(path))
                }
            }
            cachedFiles
        }

    /**
     * Returns all cached page files for a session, sorted by page index.
     */
    fun getSessionPages(sessionId: String): List<File> {
        val sessionDir = getSessionDir(sessionId)
        return sessionDir.listFiles()
            ?.filter { it.extension == "jpg" }
            ?.sortedBy { it.nameWithoutExtension.removePrefix("page_").toIntOrNull() ?: 0 }
            ?: emptyList()
    }

    /**
     * Clears a specific scan session from cache.
     */
    suspend fun clearSession(sessionId: String) = withContext(Dispatchers.IO) {
        val sessionDir = File(scanCacheDir, sessionId)
        sessionDir.deleteRecursively()
    }

    /**
     * Clears all scan cache (for settings "Clear Cache" action).
     */
    suspend fun clearAllCache() = withContext(Dispatchers.IO) {
        scanCacheDir.deleteRecursively()
        scanCacheDir.mkdirs()
    }

    /**
     * Returns total cache size in bytes.
     */
    fun getCacheSizeBytes(): Long {
        return scanCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
