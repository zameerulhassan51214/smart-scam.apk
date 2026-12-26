package com.example.data.model

enum class ImageQuality(
    val displayName: String,
    val maxLongestSidePx: Int,
    val jpegQuality: Int,
    val specLabel: String,
    val requiresPro: Boolean = false
) {
    LOW(
        displayName = "Low",
        maxLongestSidePx = 1280,
        jpegQuality = 65,
        specLabel = "~1280 px · JPEG 65",
        requiresPro = false
    ),
    MEDIUM(
        displayName = "Medium",
        maxLongestSidePx = 2000,
        jpegQuality = 80,
        specLabel = "~2000 px · JPEG 80",
        requiresPro = false
    ),
    HIGH(
        displayName = "High",
        maxLongestSidePx = 3200,
        jpegQuality = 92,
        specLabel = "~3200 px · JPEG 92",
        requiresPro = true
    );

    companion object {
        fun fromName(value: String?): ImageQuality =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

enum class ScanFilter(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val requiresPro: Boolean = false
) {
    AUTOMATIC(
        displayName = "Automatic",
        shortLabel = "Auto",
        description = "Balanced contrast and bright paper background",
        requiresPro = false
    ),
    ORIGINAL(
        displayName = "Original",
        shortLabel = "Original",
        description = "Unfiltered image as captured or imported",
        requiresPro = false
    ),
    GRAYSCALE(
        displayName = "Grayscale",
        shortLabel = "Gray",
        description = "Clean monochrome with crisp text contrast",
        requiresPro = false
    ),
    BLACK_AND_WHITE(
        displayName = "Black & White",
        shortLabel = "B&W",
        description = "High-contrast adaptive scan for printed text",
        requiresPro = true
    ),
    COLOR(
        displayName = "Color",
        shortLabel = "Color",
        description = "Enhanced vivid color and white-balance lift",
        requiresPro = true
    );

    companion object {
        fun fromName(value: String?): ScanFilter =
            entries.firstOrNull { it.name == value } ?: AUTOMATIC
    }
}

enum class PdfPageSize(
    val displayName: String,
    val specLabel: String,
    val widthPt: Int?,
    val heightPt: Int?
) {
    FIT_TO_IMAGE(
        displayName = "Fit to image",
        specLabel = "Native ratio · no margins",
        widthPt = null,
        heightPt = null
    ),
    A4(
        displayName = "A4",
        specLabel = "210 × 297 mm (595 × 842 pt)",
        widthPt = 595,
        heightPt = 842
    ),
    LETTER(
        displayName = "Letter",
        specLabel = "8.5 × 11 in (612 × 792 pt)",
        widthPt = 612,
        heightPt = 792
    );

    companion object {
        fun fromName(value: String?): PdfPageSize =
            entries.firstOrNull { it.name == value } ?: FIT_TO_IMAGE
    }
}

enum class ExportFormat(val displayName: String, val extension: String, val mimeType: String) {
    PDF("PDF Document", "pdf", "application/pdf"),
    JPEG("JPEG Images", "jpg", "image/jpeg")
}

enum class DocumentSortOrder(val displayName: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME_ASC("Name (A–Z)"),
    MOST_PAGES("Most pages");

    companion object {
        fun fromName(value: String?): DocumentSortOrder =
            entries.firstOrNull { it.name == value } ?: NEWEST
    }
}

enum class AppThemeMode(val displayName: String, val subtitle: String) {
    SYSTEM("System", "Match device display setting"),
    LIGHT("Light", "Crisp alabaster paper theme"),
    DARK("Dark", "Deep slate low-glare theme");

    companion object {
        fun fromName(value: String?): AppThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

data class ScannerSettings(
    val imageQuality: ImageQuality = ImageQuality.MEDIUM,
    val defaultFilter: ScanFilter = ScanFilter.AUTOMATIC,
    val pdfPageSize: PdfPageSize = PdfPageSize.FIT_TO_IMAGE,
    val gridViewEnabled: Boolean = false,
    val sortOrder: DocumentSortOrder = DocumentSortOrder.NEWEST,
    val isProUnlocked: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)

data class CropRectNormalized(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFull: Boolean
        get() = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f

    fun coerceValid(): CropRectNormalized {
        val minSpan = 0.08f
        val l = left.coerceIn(0f, 1f - minSpan)
        val t = top.coerceIn(0f, 1f - minSpan)
        val r = right.coerceIn(l + minSpan, 1f)
        val b = bottom.coerceIn(t + minSpan, 1f)
        return CropRectNormalized(l, t, r, b)
    }
}
