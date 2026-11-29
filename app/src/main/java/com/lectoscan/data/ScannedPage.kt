package com.lectoscan.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PageSide { SINGLE, LEFT, RIGHT }

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = ScanSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ScannedPage(
    @PrimaryKey val id: String,
    val sessionId: String,
    val pageIndex: Int,
    val side: PageSide,
    val imagePath: String,
    val text: String,
    val blocksJson: String,
    val charCount: Int,
    val blurScore: Double,
    val qualityOk: Boolean,
    val createdAt: Long,
)
