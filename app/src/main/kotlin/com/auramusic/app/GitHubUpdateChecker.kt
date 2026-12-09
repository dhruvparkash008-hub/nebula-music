package com.auramusic.app

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val releaseUrl: String
)

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
private data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

object GitHubUpdateChecker {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/dhruvparkash008-hub/nebula-music/releases/latest"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(currentVersionName: String): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "AuraMusic")
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                val payload = try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val release = json.decodeFromString<GitHubRelease>(payload)
                val remoteVersion = release.tagName.trim().trimStart('v', 'V')
                if (remoteVersion.isEmpty() || !isNewerVersion(remoteVersion, currentVersionName)) {
                    return@runCatching null
                }
                val apkUrl = release.assets
                    .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?.browserDownloadUrl.orEmpty()
                AppUpdateInfo(remoteVersion, release.body, apkUrl, release.htmlUrl)
            }.getOrNull()
        }

    fun startInAppUpdateDownload(context: Context, info: AppUpdateInfo) {
        if (info.apkUrl.isNotBlank()) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            val enqueued = dm != null && runCatching {
                val req = DownloadManager.Request(Uri.parse(info.apkUrl))
                    .setTitle("Nebula Music ${info.versionName}")
                    .setDescription("Downloading update...")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        "NebulaMusic-${info.versionName}.apk"
                    )
                dm.enqueue(req)
            }.isSuccess
            if (enqueued) return
        }
        val fallbackUrl = info.apkUrl.ifBlank { info.releaseUrl }
        if (fallbackUrl.isNotBlank()) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val r = parseSegments(remote)
        val c = parseSegments(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    private fun parseSegments(v: String): List<Int> =
        v.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')
            .split('.').map { it.toIntOrNull() ?: 0 }
}
