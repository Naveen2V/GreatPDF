package com.greatpdf.app.domain.usecase.scan

import android.net.Uri
import com.greatpdf.app.data.local.cache.ScanCacheManager
import javax.inject.Inject

class ProcessScanResultUseCase @Inject constructor(
    private val scanCacheManager: ScanCacheManager
) {
    /**
     * Processes the image URIs returned by the ML Kit Document Scanner.
     * Copies the images to the app's internal cache and returns a unique session ID.
     */
    suspend operator fun invoke(imageUris: List<Uri>): String {
        val sessionId = scanCacheManager.createScanSession()
        imageUris.forEachIndexed { index, uri ->
            scanCacheManager.cacheScannedImage(sessionId, uri, index)
        }
        return sessionId
    }
}
