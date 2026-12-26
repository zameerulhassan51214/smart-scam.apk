# Privacy Policy for Smart Scan

**Effective Date:** December 25, 2026  
**Developer:** Smart Scan  
**Contact:** zameerulhassan1996@gmail.com

Smart Scan is built as an offline-first document scanner. Your privacy matters, and the app is designed so your scanned documents stay strictly on your device.

## 1. Information We Collect and Store

- **Scanned documents & images:** All scans, imported images, imported PDFs, processed copies, thumbnails, and metadata (document names, dates, page order, filters, rotation, crop bounds) are stored locally inside the app's private storage and Room SQLite database on your device.
- **App preferences:** Your chosen settings (image quality, default filter, PDF page size, grid/list layout, sort order, Light/Dark/System theme mode, and cached Pro entitlement status) are stored locally using Android Jetpack DataStore.
- **No cloud uploads or tracking:** Smart Scan does not upload your documents to external servers, does not require an account, does not display ads, and does not include third-party analytics or crash-tracking SDKs.

## 2. Permissions

Smart Scan minimizes device permissions:
- Does **not** request `CAMERA` directly (scanning runs through Google Play Services' ML Kit Document Scanner UI).
- Does **not** request `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` (image and PDF imports use the zero-permission Android Photo Picker and Storage Access Framework).
- File sharing uses Android's secure `FileProvider` with temporary read-only URI grants.
- Google Play Billing merges `com.android.vending.BILLING` solely to process the optional one-time **Smart Scan Pro** purchase.

## 3. Third-Party Services

Smart Scan integrates only the following official Google Play Services components:

- **Google ML Kit Document Scanner:** Used to capture and crop documents on-device through Google Play Services. Google may collect limited diagnostic telemetry as described in the [Google Privacy Policy](https://policies.google.com/privacy) and [ML Kit Terms](https://developers.google.com/ml-kit/terms).
- **Google Play Billing:** Used to process and restore the optional one-time **Smart Scan Pro** (`smart_scan_pro_lifetime`) purchase. Payment information is handled exclusively by Google Play; Smart Scan never sees or stores your card or billing details.

## 4. Exported & Shared Files

When you choose **Share** or **Save to device**, Smart Scan exports a PDF or JPEG copy only to the app or folder you explicitly select. Once shared outside Smart Scan, those copies are governed by the receiving app or storage provider's privacy policy.

## 5. Data Retention & Deletion

Your documents stay on your device until you delete them:
- Delete individual pages or documents inside the app to permanently remove both database entries and image files.
- Use **Settings → Privacy & storage → Clear export cache** to clear temporary export files.
- Uninstalling Smart Scan removes all locally stored documents, originals, and settings (Android automatic cloud backup is disabled for this app via `allowBackup="false"`).

## 6. Children's Privacy

Smart Scan is a general utility app and does not knowingly collect personal information from children under 13.

## 7. Changes to This Policy

We may update this Privacy Policy as new features (such as optional backup or OCR in future versions) are introduced. Updates will be reflected inside the app and in this document with an updated effective date.

## 8. Contact Us

If you have questions or privacy requests regarding Smart Scan, contact us at:  
**Email:** [zameerulhassan1996@gmail.com](mailto:zameerulhassan1996@gmail.com)
