package com.lectoscan.util

/** Nettoie le texte brut de l'OCR : espaces insécables, espaces multiples, césures, lignes vides. */
object TextCleaner {

    private val multiSpace = Regex("[ \\t]+")
    private val hyphenBreak = Regex("-\\s*\\n")
    private val blankLines = Regex("\\n{3,}")

    fun clean(raw: String): String {
        var t = raw.replace('\u00A0', ' ')
        t = hyphenBreak.replace(t, "")
        t = multiSpace.replace(t, " ")
        t = blankLines.replace(t, "\n\n")
        return t.lines().map { it.trimEnd() }.joinToString("\n").trim()
    }
}
