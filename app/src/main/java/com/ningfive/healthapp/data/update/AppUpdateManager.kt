package com.ningfive.healthapp.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val changelog: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class UpdateAvailable(val currentVersion: String, val release: AppReleaseInfo) : UpdateCheckResult
    data class NoReleasesYet(val currentVersion: String) : UpdateCheckResult
}

class AppUpdateManager(
    val repoOwner: String = DEFAULT_REPO_OWNER,
    val repoName: String = DEFAULT_REPO_NAME
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val releasesPageUrl: String
        get() = "https://github.com/$repoOwner/$repoName/releases"

    val repoHtmlUrl: String
        get() = "https://github.com/$repoOwner/$repoName"

    private val latestReleaseApiUrl: String
        get() = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"

    suspend fun checkForUpdate(currentVersionName: String): Result<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = openConnectionWithRedirects(
                    urlString = latestReleaseApiUrl,
                    accept = "application/vnd.github+json",
                    userAgent = "LightCalHealthApp/$currentVersionName",
                    connectTimeoutMs = 10_000,
                    readTimeoutMs = 15_000
                )
                try {
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    when (code) {
                        200 -> {
                            val release = parseLatestReleaseJson(body)
                            if (isNewerVersion(release.versionName, currentVersionName)) {
                                UpdateCheckResult.UpdateAvailable(currentVersionName, release)
                            } else {
                                UpdateCheckResult.UpToDate(currentVersionName, release.versionName)
                            }
                        }
                        404 -> UpdateCheckResult.NoReleasesYet(currentVersionName)
                        403 -> throw IllegalStateException("GitHub API 请求频率暂时受限，请稍后重试或点击前往 Releases 页面查看。")
                        else -> throw IllegalStateException("检测更新失败（HTTP $code），请稍后重试。")
                    }
                } finally {
                    conn.disconnect()
                }
            }.recoverCatching { err ->
                when (err) {
                    is SocketTimeoutException -> throw IllegalStateException("连接 GitHub 超时，请检查网络或代理设置后重试。")
                    is UnknownHostException -> throw IllegalStateException("无法连接 GitHub 服务器，请检查网络连接。")
                    else -> throw err
                }
            }
        }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("该版本 Release 未附带 APK 安装包"))

        runCatching {
            val dir = File(context.cacheDir, UPDATE_CACHE_DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val safeFileName = (release.apkAssetName ?: "LightCalHealth-${release.tagName}.apk")
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(dir, safeFileName)

            val conn = openConnectionWithRedirects(
                urlString = downloadUrl,
                accept = "application/octet-stream",
                userAgent = "LightCalHealthApp/${release.versionName}",
                connectTimeoutMs = 15_000,
                readTimeoutMs = 60_000
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("APK 下载失败（HTTP $code），可改用浏览器下载。")
                }
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        var read: Int
                        var lastReport = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 120L || (totalBytes > 0 && downloaded >= totalBytes)) {
                                onProgress(downloaded, totalBytes)
                                lastReport = now
                            }
                        }
                        output.flush()
                    }
                }
                if (!targetFile.exists() || targetFile.length() < 1024L) {
                    throw IllegalStateException("下载的安装包不完整，请重试或改用浏览器下载。")
                }
                onProgress(targetFile.length(), targetFile.length())
                targetFile
            } finally {
                conn.disconnect()
            }
        }.recoverCatching { err ->
            when (err) {
                is SocketTimeoutException -> throw IllegalStateException("下载超时，网络较慢时可点击「浏览器下载」。")
                is UnknownHostException -> throw IllegalStateException("网络连接中断，无法下载安装包。")
                else -> throw err
            }
        }
    }

    fun parseLatestReleaseJson(rawJson: String): AppReleaseInfo {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val tag = root.str("tag_name").ifBlank { "v0.0.0" }
        val versionName = normalizeVersion(tag)
        val releaseName = root.str("name").ifBlank { tag }
        val body = root.str("body").trim().ifBlank { "常规功能升级与体验优化。" }
        val published = root.str("published_at").take(10)
        val htmlUrl = root.str("html_url").ifBlank { releasesPageUrl }

        val assets = root["assets"] as? JsonArray
        val apkAsset = assets?.mapNotNull { it as? JsonObject }?.firstOrNull { asset ->
            asset.str("name").endsWith(".apk", ignoreCase = true)
        }

        return AppReleaseInfo(
            tagName = tag,
            versionName = versionName,
            releaseName = releaseName,
            changelog = body,
            publishedAt = published,
            htmlUrl = htmlUrl,
            apkAssetName = apkAsset?.str("name")?.takeIf { it.isNotBlank() },
            apkDownloadUrl = apkAsset?.str("browser_download_url")?.takeIf { it.isNotBlank() },
            apkSizeBytes = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L
        )
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildOpenUrlIntent(url: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun openConnectionWithRedirects(
        urlString: String,
        accept: String,
        userAgent: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        var currentUrl = urlString
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", userAgent)
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) {
                    throw IllegalStateException("服务器重定向地址无效")
                }
                currentUrl = URL(URL(currentUrl), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("下载重定向次数过多")
    }

    private fun JsonObject.str(key: String): String =
        this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()

    companion object {
        const val DEFAULT_REPO_OWNER = "Ning0713"
        const val DEFAULT_REPO_NAME = "HealthApp"
        private const val UPDATE_CACHE_DIR = "apk_updates"

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").trim()

        fun isNewerVersion(remoteRaw: String, currentRaw: String): Boolean {
            val remoteParts = normalizeVersion(remoteRaw).split(".").map { it.toIntOrNull() ?: 0 }
            val currentParts = normalizeVersion(currentRaw).split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }
    }
}
