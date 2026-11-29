package com.lectoscan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE sessionId = :sessionId ORDER BY pageIndex ASC")
    suspend fun getPages(sessionId: String): List<ScannedPage>

    @Query("SELECT * FROM pages WHERE sessionId = :sessionId ORDER BY pageIndex ASC")
    fun observePages(sessionId: String): Flow<List<ScannedPage>>

    @Query("SELECT COUNT(*) FROM pages WHERE sessionId = :sessionId")
    suspend fun count(sessionId: String): Int

    @Query("SELECT MAX(pageIndex) FROM pages WHERE sessionId = :sessionId")
    suspend fun maxIndex(sessionId: String): Int?

    @Insert
    suspend fun insert(page: ScannedPage)

    @Query("SELECT * FROM pages WHERE sessionId IN (:sessionIds)")
    suspend fun getPagesForSessions(sessionIds: List<String>): List<ScannedPage>
}
