package com.lectoscan.update

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReleaseInfo(
    val tag: String,
    val apkUrl: String,
    val sizeBytes: Long,
)

class UpdateChecker(
    private val apiUrl: String = "https://api.github.com/repos/happybug01/LectoScan/releases/latest",
) {
    val apkAssetName: String = "LectoScan.apk"

    suspend fun fetchLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(apiUrl).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "LectoScan-Android")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body)
        }.getOrNull()
    }

    fun parse(json: String): ReleaseInfo? {
        val root = JSONObject(json)
        val tag = root.optString("tag_name")
        if (tag.isBlank()) return null
        val assets = root.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") == apkAssetName) {
                val url = asset.optString("browser_download_url")
                if (url.isNotBlank()) {
                    return ReleaseInfo(tag = tag, apkUrl = url, sizeBytes = asset.optLong("size"))
                }
            }
        }
        return null
    }
}
