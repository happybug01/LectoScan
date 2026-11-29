package com.lectoscan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ScanMode { BOOK, DOCUMENT }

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
)
