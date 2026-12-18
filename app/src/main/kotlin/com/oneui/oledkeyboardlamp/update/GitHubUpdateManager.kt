package com.oneui.oledkeyboardlamp.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.oneui.oledkeyboardlamp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val assetName: String,
    val apkDownloadUrl: String,
    val assetSizeBytes: Long,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateUiState
    data class Downloading(val release: GitHubReleaseInfo, val progressPercent: Int) : UpdateUiState
    data class ReadyToInstall(val release: GitHubReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Checks GitHub Releases for `Nessuno6/OledKeyboardLamp`, downloads the latest APK asset
 * with live progress, and hands it off to the Android package installer via [FileProvider].
 */
object GitHubUpdateManager {

    const val REPO_OWNER = "Nessuno6"
    const val REPO_NAME = "OledKeyboardLamp"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    suspend fun checkForUpdates(silent: Boolean = false) {
        if (_state.value is UpdateUiState.Downloading) return
        if (!silent) {
            _state.value = UpdateUiState.Checking
        }

        val result = withContext(Dispatchers.IO) {
            runCatching { fetchLatestRelease() }
        }

        result.onSuccess { release ->
            if (release == null) {
                if (!silent) _state.value = UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
                return
            }
            if (isNewerVersion(release.versionName, BuildConfig.VERSION_NAME)) {
                _state.value = UpdateUiState.UpdateAvailable(release)
            } else {
                _state.value = UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
            }
        }.onFailure { err ->
            if (!silent) {
                _state.value = UpdateUiState.Error(err.message ?: "Unable to reach GitHub")
            }
        }
    }

    suspend fun downloadAndInstall(context: Context, release: GitHubReleaseInfo) {
        if (_state.value is UpdateUiState.Downloading) return
        _state.value = UpdateUiState.Downloading(release, 0)

        val downloadResult = withContext(Dispatchers.IO) {
            runCatching { downloadApk(context, release) }
        }

        downloadResult.onSuccess { file ->
            _state.value = UpdateUiState.ReadyToInstall(release, file)
            triggerInstall(context, file)
        }.onFailure { err ->
            _state.value = UpdateUiState.Error(err.message ?: "Download failed")
        }
    }

    fun triggerInstall(context: Context, apkFile: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(installIntent) }
    }

    private fun fetchLatestRelease(): GitHubReleaseInfo? {
        val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "$REPO_NAME/${BuildConfig.VERSION_NAME}")
        }

        return try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return null
            }
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API returned HTTP $code")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isEmpty()) return null

            val assets = json.optJSONArray("assets") ?: return null
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkName = name
                    apkUrl = asset.optString("browser_download_url")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isEmpty()) return null

            GitHubReleaseInfo(
                tagName = tagName,
                versionName = tagName.removePrefix("v").removePrefix("V"),
                releaseNotes = json.optString("body").trim(),
                htmlUrl = json.optString("html_url"),
                assetName = apkName,
                apkDownloadUrl = apkUrl,
                assetSizeBytes = apkSize,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadApk(context: Context, release: GitHubReleaseInfo): File {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous APKs so cache stays small.
        updatesDir.listFiles()?.forEach { it.delete() }
        val targetFile = File(updatesDir, release.assetName.ifEmpty { "update.apk" })

        val conn = (URL(release.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "$REPO_NAME/${BuildConfig.VERSION_NAME}")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("APK download failed (HTTP $code)")
            }
            val totalBytes = conn.contentLengthLong.takeIf { it > 0 } ?: release.assetSizeBytes
            var downloaded = 0L
            var lastReportedPct = -1

            conn.inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                _state.value = UpdateUiState.Downloading(release, pct)
                            }
                        }
                    }
                }
            }
            return targetFile
        } finally {
            conn.disconnect()
        }
    }

    internal fun isNewerVersion(candidate: String, current: String): Boolean {
        val cParts = candidate.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val curParts = current.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val cur = curParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }
}
