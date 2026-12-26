Smart Scan
Smart Scan is a native offline-first Android document scanner built with Kotlin, Jetpack Compose, Material 3, and MVVM. Documents, originals, and processed scans stay privately on your device inside a local Room database and internal app storage.
Features
Scanning & Import
Google ML Kit Document Scanner (play-services-mlkit-document-scanner:16.0.0) running in SCANNER_MODE_FULL with edge detection, perspective correction, manual crop, shadow/stain/finger cleanup, and multi-page capture.
Zero-permission Imports: Import photos via the Android Photo Picker (PickMultipleVisualMedia) and multi-page PDFs via the Storage Access Framework (OpenDocument + native PdfRenderer).
Document Library & UX
Home Library with stacked-paper thumbnails, document name, date, page count, total document/page counter, and toggleable List / Grid views.
Live Search & Persistent Sorting (Newest first, Oldest first, Name A–Z, Most pages).
Light, Dark, and System Themes persisted offline via DataStore, with a quick one-tap sun/moon toggle in the Home header and a 3-way picker in Settings → Appearance.
Non-Destructive Page Editor
Full-screen swipeable HorizontalPager viewer with pinch-to-zoom, double-tap zoom, and a filmstrip thumbnail strip.
Filters with live preview thumbnails — untouched original images are always preserved so you can switch anytime:
Free: Automatic, Original, Grayscale
Pro: Black & White (integral-image adaptive thresholding for shadow-free text), Color (enhanced vibrancy & white-balance lift)
Interactive Crop with draggable corner handles, rule-of-thirds overlay, and reset.
Rotate Left / Right with haptic feedback, Reorder Pages grid, Add Pages (scan, images, or PDF), Retake Page in-place, and Delete Page / Document confirmations.
Export & Sharing
Export as multi-page PDF (Fit to image, A4, or Letter — centered with aspect-fit scaling and zero stretching) or JPEG image(s).
Share via Android FileProvider or Save to Device via SAF (CreateDocument) with zero storage permissions.
Monetization (Smart Scan Pro)
Real Google Play Billing Library (billing-ktx:8.0.0) one-time non-consumable purchase (no subscriptions, no ads).
Offline entitlement caching via DataStore, automatic onResume purchase sync, pending purchase handling, and Restore purchase.
Product ID to configure in Google Play Console: smart_scan_pro_lifetime
Feature	Free	Smart Scan Pro (One-time)
Unlimited scanning & image/PDF import	Included	Included
Search, sort, List/Grid view, Light/Dark mode	Included	Included
Page editor (crop, rotate, reorder, retake, delete)	Included	Included
Image quality: Low & Medium (~2000 px · JPEG 80)	Included	Included
Image quality: High (~3200 px · JPEG 92)	—	Included
Filters: Automatic, Original, Grayscale	Included	Included
Filters: Black & White & Color	—	Included
Batch "Apply to all pages" filter	—	Included
PDF export	Small footer line	Clean, unbranded
Known ML Kit 16.0.0 Limitations
No fake switches are included in Settings. Two requested controls are documented directly inside the app:
Auto capture pre-setting: GmsDocumentScannerOptions.Builder in ML Kit Document Scanner 16.0.0 does not expose setCaptureMode(...). Auto capture starts enabled by default in Google Play Services and can be toggled inside the scanner viewfinder. For strict app-level control, a custom CameraX capture pipeline would be required.
Curvature correction toggle: ML Kit does not expose a book-page dewarping toggle. SCANNER_MODE_FULL automatically applies flat perspective correction plus shadow, stain, and finger cleanup.
Privacy & Permissions
100% offline: no cloud uploads, no analytics SDKs, no remote storage.
Zero broad permissions: does not declare CAMERA, READ_MEDIA_IMAGES, READ_EXTERNAL_STORAGE, or WRITE_EXTERNAL_STORAGE. ML Kit handles camera access inside Google Play Services; imports and saves use Photo Picker and SAF.
Storage usage and Clear export cache are available under Settings → Privacy & storage.
Tech Stack
UI: Jetpack Compose, Material 3, Navigation Compose (type-safe @Serializable routes)
Architecture: MVVM with manual AppContainer dependency injection
Persistence: Room (smart_scan.db), Jetpack DataStore Preferences, internal filesDir/scans/
Imaging & PDF: Android Bitmap / ColorMatrix / integral-image adaptive thresholding, ExifInterface, PdfRenderer, PdfDocument, Coil
Scanning & Billing: Google ML Kit Document Scanner 16.0.0, Google Play Billing KTX 8.0.0
Fonts: Plus Jakarta Sans & JetBrains Mono (bundled locally in res/font/)
Building & Publishing
Open the project in Android Studio (or export the APK/AAB from the AI Studio Settings menu).
Requirements: minSdk 24, compileSdk 37, targetSdk 37, Java 11+.
Build from terminal:
Bash
./gradlew assembleDebug
For Google Play Billing testing/production, create a non-consumable one-time in-app product in Google Play Console with Product ID:
Text
smart_scan_pro_lifetime
Roadmap
Phase 2: On-device OCR (view, copy, share text, searchable PDF), folders, tags, multi-select, merge/split documents, file naming templates.
Phase 3: Biometric/PIN app lock, password-protected PDFs, backup/restore to a user-chosen file (including Google Drive), business card scan to contact.
