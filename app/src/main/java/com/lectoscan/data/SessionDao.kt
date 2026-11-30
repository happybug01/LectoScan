package com.lectoscan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE status != 'TRASHED' ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ScanSession>>

    @Query("SELECT * FROM sessions WHERE status = 'TRASHED' ORDER BY trashedAt DESC")
    fun observeTrash(): Flow<List<ScanSession>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getById(id: String): ScanSession?

    @Insert
    suspend fun insert(session: ScanSession)

    @Query("UPDATE sessions SET status = :status, trashedAt = :trashedAt, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: SessionStatus, trashedAt: Long?, now: Long)

    @Query("UPDATE sessions SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: String, now: Long)

    @Query("SELECT * FROM sessions WHERE status = 'TRASHED' AND COALESCE(trashedAt, 0) < :before")
    suspend fun getTrashedBefore(before: Long): List<ScanSession>

    @Query("DELETE FROM sessions WHERE status = 'TRASHED' AND COALESCE(trashedAt, 0) < :before")
    suspend fun deleteTrashedBefore(before: Long)
}
