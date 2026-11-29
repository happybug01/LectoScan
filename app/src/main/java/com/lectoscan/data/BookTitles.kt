package com.lectoscan.data

/**
 * Construit le titre d'une session de scan de façon déterministe (testable unitairement) :
 * - document : « Document du <date> » ;
 * - livre entier : « Livre complet du <date> » (couvertures avant/arrière incluses) ;
 * - partie de livre : « Livre — <nom de la partie> du <date> ».
 */
object BookTitles {

    fun sessionTitle(mode: ScanMode, scope: BookScope?, partName: String?, date: String): String = when {
        mode == ScanMode.DOCUMENT -> "Document du $date"
        scope == BookScope.WHOLE -> "Livre complet du $date"
        else -> {
            val part = partName?.trim()?.takeIf { it.isNotEmpty() } ?: "partie"
            "Livre — $part du $date"
        }
    }
}
