package com.lectoscan.data

import android.graphics.Bitmap
import androidx.room.withTransaction
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class SessionRepository(
    private val db: AppDatabase,
    filesDir: File,
) {
    private val scansDir = File(filesDir, "scans")

    val sessions: Flow<List<ScanSession>> = db.sessionDao().observeAll()
    val trash: Flow<List<ScanSession>> = db.sessionDao().observeTrash()

    suspend fun createSession(title: String, mode: ScanMode, bookScope: BookScope = BookScope.PART): ScanSession {
        val now = System.currentTimeMillis()
        val session = ScanSession(
            id = UUID.randomUUID().toString(),
            title = title,
            mode = mode,
            status = SessionStatus.ACTIVE,
            createdAt = now,
            updatedAt = now,
            bookScope = bookScope,
        )
        db.sessionDao().insert(session)
        sessionDir(session.id).mkdirs()
        return session
    }

    suspend fun getSession(id: String): ScanSession? = db.sessionDao().getById(id)

    suspend fun getPages(sessionId: String): List<ScannedPage> =
        db.pageDao().getPages(sessionId)

    fun observePages(sessionId: String): Flow<List<ScannedPage>> =
        db.pageDao().observePages(sessionId)

    suspend fun pageCount(sessionId: String): Int = db.pageDao().count(sessionId)

    /**
     * Sauvegarde immédiate d'une page : le fichier image est écrit sur le disque puis la
     * ligne est insérée en base dans la même transaction. À chaque appel, la session est
     * « touchée » : un crash, une batterie vide ou une reprise plus tard retrouve tout intact.
     */
    suspend fun savePage(
        sessionId: String,
        side: PageSide,
        bitmap: Bitmap,
        text: String,
        blocksJson: String,
        charCount: Int,
        blurScore: Double,
        qualityOk: Boolean,
    ): ScannedPage {
        return db.withTransaction {
            val index = (db.pageDao().maxIndex(sessionId) ?: -1) + 1
            val dir = sessionDir(sessionId)
            dir.mkdirs()
            val file = File(dir, "page_%04d_%s.jpg".format(index, side.name))
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            val now = System.currentTimeMillis()
            val page = ScannedPage(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                pageIndex = index,
                side = side,
                imagePath = file.absolutePath,
                text = text,
                blocksJson = blocksJson,
                charCount = charCount,
                blurScore = blurScore,
                qualityOk = qualityOk,
                createdAt = now,
            )
            db.pageDao().insert(page)
            db.sessionDao().touch(sessionId, now)
            page
        }
    }

    suspend fun completeSession(id: String) {
        db.sessionDao().setStatus(id, SessionStatus.DONE, null, System.currentTimeMillis())
    }

    suspend fun moveToTrash(id: String) {
        db.sessionDao().setStatus(id, SessionStatus.TRASHED, System.currentTimeMillis(), System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(id: String) {
        db.sessionDao().setStatus(id, SessionStatus.ACTIVE, null, System.currentTimeMillis())
    }

    suspend fun purgeTrashOlderThan(ttlMillis: Long) {
        val before = System.currentTimeMillis() - ttlMillis
        val doomed = db.sessionDao().getTrashedBefore(before)
        doomed.forEach { sessionDir(it.id).deleteRecursively() }
        db.sessionDao().deleteTrashedBefore(before)
    }

    suspend fun emptyTrash() {
        val trashed = db.sessionDao().getTrashedBefore(Long.MAX_VALUE)
        trashed.forEach { sessionDir(it.id).deleteRecursively() }
        db.sessionDao().deleteTrashedBefore(Long.MAX_VALUE)
    }

    fun sessionDir(sessionId: String): File = File(scansDir, sessionId)

    companion object {
        const val TRASH_TTL_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}
