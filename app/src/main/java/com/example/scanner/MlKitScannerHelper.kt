package com.example.scanner

import android.app.Activity
import android.content.IntentSender
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning

object MlKitScannerHelper {

    /**
     * Builds ML Kit Document Scanner options using only methods exposed in
     * play-services-mlkit-document-scanner:16.0.0.
     *
     * Verified SDK limitations in 16.0.0:
     * - No setCaptureMode(...) builder method (users toggle Auto/Manual inside the ML Kit viewfinder).
     * - No curvature correction / book dewarping toggle (SCANNER_MODE_FULL enables flat perspective
     *   correction plus ML shadow, stain, and finger cleanup automatically).
     */
    fun buildOptions(
        pageLimit: Int = 50,
        allowGalleryImport: Boolean = true
    ): GmsDocumentScannerOptions {
        return GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(allowGalleryImport)
            .setPageLimit(pageLimit.coerceAtLeast(1))
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
    }

    fun getStartScanIntentSender(
        activity: Activity,
        pageLimit: Int = 50,
        allowGalleryImport: Boolean = true,
        onSuccess: (IntentSender) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val options = buildOptions(
            pageLimit = pageLimit,
            allowGalleryImport = allowGalleryImport
        )
        val scanner = GmsDocumentScanning.getClient(options)
        scanner.getStartScanIntent(activity)
            .addOnSuccessListener(onSuccess)
            .addOnFailureListener(onFailure)
    }
}
