package com.dali951.instadmguard

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import com.dali951.instadmguard.core.GithubAssetCandidate
import com.dali951.instadmguard.core.ReleaseAssetSelector
import com.dali951.instadmguard.core.VersionComparator
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class ReleaseUpdateInfo(
    val currentVersion: String,
    val latestTag: String,
    val isNewerAvailable: Boolean,
    val apkDownloadUrl: String,
    val releaseNotes: String
)

object GitHubUpdater {

    const val GITHUB_REPO_SLUG = "DALI951/insta-dm-guard"
    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/$GITHUB_REPO_SLUG/releases/latest"
    private const val FALLBACK_APK_URL =
        "https://github.com/$GITHUB_REPO_SLUG/releases/latest/download/InstaDMGuard.apk"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun postToMain(action: () -> Unit) {
        mainHandler.post(action)
    }

    fun getInstalledVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.0.1"
        } catch (_: Exception) {
            "1.0.1"
        }
    }

    fun checkLatestRelease(
        context: Context,
        onResult: (Result<ReleaseUpdateInfo>) -> Unit
    ) {
        val currentVersion = getInstalledVersionName(context)
        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(GITHUB_LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "InstaDMGuard-Android-Updater")
                }

                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("GitHub Releases returned HTTP $code")
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "v$currentVersion")
                val notes = json.optString("body", "Latest InstaDM Guard release.")

                val candidates = mutableListOf<GithubAssetCandidate>()
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        candidates.add(
                            GithubAssetCandidate(
                                name = asset.optString("name", ""),
                                downloadUrl = asset.optString("browser_download_url", "")
                            )
                        )
                    }
                }

                val apkUrl = ReleaseAssetSelector.pickApkUrl(candidates, FALLBACK_APK_URL)
                val info = ReleaseUpdateInfo(
                    currentVersion = currentVersion,
                    latestTag = tagName,
                    isNewerAvailable = VersionComparator.isRemoteVersionNewer(currentVersion, tagName),
                    apkDownloadUrl = apkUrl,
                    releaseNotes = notes
                )
                postToMain { onResult(Result.success(info)) }
            } catch (e: Exception) {
                postToMain { onResult(Result.failure(e)) }
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!PermissionHelper.canInstallPackages(context)) {
            PermissionHelper.openInstallUnknownAppsSettings(context)
            onError("Enable 'Install unknown apps' for InstaDM Guard, then tap Install Update again.")
            return
        }

        val appCtx = context.applicationContext
        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                var currentUrl = apkUrl
                var redirects = 0
                while (true) {
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "InstaDMGuard-Android-Updater")
                    }
                    val status = conn.responseCode
                    if (status in 300..399 && redirects < 5) {
                        val nextUrl = conn.getHeaderField("Location") ?: break
                        conn.disconnect()
                        currentUrl = nextUrl
                        redirects++
                        continue
                    }
                    break
                }

                val activeConn = conn ?: throw IllegalStateException("Connection not established")
                if (activeConn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed with HTTP ${activeConn.responseCode}")
                }

                val totalBytes = activeConn.contentLengthLong.coerceAtLeast(1L)
                val updateDir = File(appCtx.cacheDir, "updates").apply { mkdirs() }
                val outFile = File(updateDir, "InstaDMGuard-update.apk")
                if (outFile.exists()) outFile.delete()

                activeConn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read: Int
                        var lastPct = -1
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                postToMain { onProgress(pct) }
                            }
                        }
                        output.flush()
                    }
                }

                postToMain {
                    onProgress(100)
                    launchPackageInstaller(appCtx, outFile, onError)
                }
            } catch (e: Exception) {
                postToMain {
                    onError("Update download failed: ${e.message}")
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun launchPackageInstaller(context: Context, apkFile: File, onError: (String) -> Unit) {
        try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        } catch (e: Exception) {
            onError("Could not launch Android installer: ${e.message}")
        }
    }
}
