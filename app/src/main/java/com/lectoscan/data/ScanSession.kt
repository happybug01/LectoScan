package com.lectoscan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ScanMode { BOOK, DOCUMENT }

/** Portée d'un scan de livre : une partie choisie, ou le livre entier (couvertures incluses). */
enum class BookScope { PART, WHOLE }

enum class SessionStatus { ACTIVE, DONE, TRASHED }

@Entity(tableName = "sessions")
data class ScanSession(
    @PrimaryKey val id: String,
    val title: String,
    val mode: ScanMode,
    val status: SessionStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val trashedAt: Long? = null,
    val bookScope: BookScope = BookScope.PART,
)
