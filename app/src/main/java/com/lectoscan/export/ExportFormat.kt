package com.lectoscan.export

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "Texte brut (.txt) — texte propre uniquement"),
    PDF("pdf", "application/pdf", "PDF (.pdf) — mise en page identique à la feuille"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word (.docx) — images conservées + texte éditable"),
}
