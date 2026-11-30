package com.example.model

enum class ScanMode(
    val code: String,
    val title: String,
    val statusKey: String,
    val description: String
) {
    SCAN_GAMBAR(
        code = "01",
        title = "Scan Gambar",
        statusKey = "scangambar",
        description = "Tangkap area gambar & cari info di Google"
    ),
    SCAN_TEKS(
        code = "02",
        title = "Scan Teks",
        statusKey = "scanteks",
        description = "Ekstrak teks OCR lalu tampilkan di panel Google"
    ),
    TRANSLATE(
        code = "03",
        title = "Translate",
        statusKey = "translate",
        description = "Scan teks lalu terjemahkan otomatis di Google"
    ),
    AUTO_FULL(
        code = "04",
        title = "Auto Full",
        statusKey = "autofull",
        description = "Sekali klik langsung scan layar penuh tanpa crop"
    ),
    COPY_BYPASS(
        code = "05",
        title = "Copy Bypass",
        statusKey = "copytext",
        description = "Pindai teks & buka panel Google (salin manual di panel)"
    ),
    NO_EFFECT(
        code = "06",
        title = "No Effect",
        statusKey = "noeffect",
        description = "Overlay transparan minimal tanpa efek redup"
    );

    companion object {
        fun fromCode(code: String?): ScanMode {
            return entries.firstOrNull { it.code == code } ?: SCAN_TEKS
        }
    }
}

enum class BubbleSize(val label: String, val sizeDp: Int) {
    SMALL("Kecil", 44),
    MEDIUM("Sedang", 54),
    LARGE("Besar", 64);

    companion object {
        fun fromName(name: String?): BubbleSize {
            return entries.firstOrNull { it.name == name } ?: MEDIUM
        }
    }
}

data class OverlaySettings(
    val activeMode: ScanMode = ScanMode.SCAN_TEKS,
    val bubbleOpacity: Float = 0.69f,
    val bubbleSize: BubbleSize = BubbleSize.MEDIUM,
    val autoCopy: Boolean = false,
    val autoOpenGooglePanel: Boolean = true,
    val translateTargetLang: String = "id",
    val saveHistory: Boolean = true
)

data class ScanHistoryItem(
    val id: Long,
    val text: String,
    val modeCode: String,
    val timestampMillis: Long
)
