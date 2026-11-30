package com.lectoscan.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.delay

class Updater(private val context: Context) {

    val checker: UpdateChecker = UpdateChecker()

    private val downloadManager: DownloadManager
        get() = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    fun currentVersion(): String {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        return info.versionName ?: "1.0"
    }

    fun targetFile(tag: String): File {
        val name = "LectoScan-${tag.removePrefix("v")}.apk"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            File(context.getExternalFilesDir("updates"), name)
        } else {
            File(context.filesDir, "updates/$name")
        }
    }

    fun startDownload(release: ReleaseInfo): Long {
        val file = targetFile(release.tag)
        file.parentFile?.mkdirs()
        if (file.exists()) file.delete()
        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle("LectoScan ${release.tag}")
            .setDescription("Téléchargement de la mise à jour…")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            request.setDestinationInExternalFilesDir(context, "updates", file.name)
        } else {
            @Suppress("DEPRECATION")
            request.setDestinationUri(Uri.fromFile(file))
        }
        return downloadManager.enqueue(request)
    }

    suspend fun awaitDownload(
        downloadId: Long,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): File? {
        while (true) {
            val query = DownloadManager.Query().setFilterById(downloadId)
            var status = -1
            var total = 0L
            var done = 0L
            downloadManager.query(query).use { cursor ->
                if (cursor.moveToFirst()) {
                    status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                }
            }
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    onProgress(1f)
                    val file = targetFile(release.tag)
                    return if (file.exists()) file else null
                }
                DownloadManager.STATUS_FAILED -> return null
                else -> {
                    if (total > 0) onProgress(done.toFloat() / total.toFloat())
                    delay(300)
                }
            }
        }
    }

    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
