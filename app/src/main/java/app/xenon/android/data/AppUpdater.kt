package app.xenon.android.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import app.xenon.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data class UpToDate(val checkedAtLabel: String) : UpdateState()
    data class Available(val info: UpdateInfo) : UpdateState()
    data class Downloading(
        val info: UpdateInfo,
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateState()
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateState()
    data class NeedsInstallPermission(val info: UpdateInfo, val file: File) : UpdateState()
    data class Error(val message: String, val retryInfo: UpdateInfo? = null) : UpdateState()

    val hasActionableUpdate: Boolean
        get() = this is Available || this is ReadyToInstall || this is NeedsInstallPermission
}

sealed class UpdateCheckResult {
    data class UpdateFound(val info: UpdateInfo) : UpdateCheckResult()
    data class AlreadyLatest(val checkedAtLabel: String) : UpdateCheckResult()
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

class AppUpdater(baseHttp: OkHttpClient) {
    private val http: OkHttpClient = baseHttp.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val editionKey: String = BuildConfig.EDITION_KEY.lowercase(Locale.US)
    private val apkUrlRegex = Regex("""https://[^\s)\]>"]+\.apk(?:\?[^\s)\]>"]*)?""", RegexOption.IGNORE_CASE)
    private val markdownLinkRegex = Regex("""\[([^\]]+)]\((https?://[^)]+)\)""")

    suspend fun checkForUpdate(context: Context): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases?per_page=20")
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", "Xenon-Android/${BuildConfig.VERSION_NAME}")
                .build()

            val bodyText = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val code = resp.code
                    if (code == 403 || code == 429) {
                        error("Update check rate-limited. Please try again in a minute.")
                    }
                    error("Could not reach update server (HTTP $code).")
                }
                resp.body?.string().orEmpty()
            }

            val releases = JSONArray(bodyText)
            val suffix = "-$editionKey"
            var bestRelease: JSONObject? = null
            var bestSemVer: Triple<Int, Int, Int>? = null
            var bestVersionStr = ""

            for (i in 0 until releases.length()) {
                val rel = releases.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue
                if (rel.optBoolean("prerelease", false)) continue
                val tag = rel.optString("tag_name", "").trim()
                if (!tag.lowercase(Locale.US).endsWith(suffix)) continue
                val cleanVer = tag.removePrefix("v").removePrefix("V").removeSuffix(suffix)
                val semVer = parseSemVer(cleanVer) ?: continue
                if (bestSemVer == null || compareSemVer(semVer, bestSemVer) > 0) {
                    bestSemVer = semVer
                    bestRelease = rel
                    bestVersionStr = cleanVer
                }
            }

            val currentSemVer = parseSemVer(BuildConfig.VERSION_NAME) ?: Triple(0, 0, 0)
            if (bestRelease == null || bestSemVer == null || compareSemVer(bestSemVer, currentSemVer) <= 0) {
                cleanupStaleUpdates(context)
                val label = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                return@runCatching UpdateCheckResult.AlreadyLatest(label)
            }

            val tagName = bestRelease.optString("tag_name", "")
            val title = bestRelease.optString("name", "Xenon v$bestVersionStr")
                .ifBlank { "Xenon v$bestVersionStr" }
            val body = bestRelease.optString("body", "")
            val publishedRaw = bestRelease.optString("published_at", "")
            val publishedShort = publishedRaw.take(10)

            var downloadUrl = ""
            var sizeBytes = 0L
            val assets = bestRelease.optJSONArray("assets")
            if (assets != null) {
                var fallbackAssetUrl = ""
                var fallbackAssetSize = 0L
                for (j in 0 until assets.length()) {
                    val asset = assets.optJSONObject(j) ?: continue
                    val name = asset.optString("name", "").lowercase(Locale.US)
                    val url = asset.optString("browser_download_url", "")
                    if (!name.endsWith(".apk") || url.isBlank()) continue
                    if (name.contains(editionKey)) {
                        downloadUrl = url
                        sizeBytes = asset.optLong("size", 0L)
                        break
                    } else if (fallbackAssetUrl.isBlank()) {
                        fallbackAssetUrl = url
                        fallbackAssetSize = asset.optLong("size", 0L)
                    }
                }
                if (downloadUrl.isBlank() && fallbackAssetUrl.isNotBlank()) {
                    downloadUrl = fallbackAssetUrl
                    sizeBytes = fallbackAssetSize
                }
            }

            if (downloadUrl.isBlank()) {
                val matches = apkUrlRegex.findAll(body).map { it.value }.toList()
                downloadUrl = matches.firstOrNull { it.lowercase(Locale.US).contains(editionKey) }
                    ?: matches.firstOrNull().orEmpty()
            }

            if (downloadUrl.isBlank()) {
                val fileSuffix = if (editionKey == "legacy") "Legacy-OldDevices" else "Modern-NewDevices"
                downloadUrl = "https://raw.githubusercontent.com/${BuildConfig.GITHUB_REPO}/main/releases/Xenon-v$bestVersionStr-$fileSuffix.apk"
            }

            UpdateCheckResult.UpdateFound(
                UpdateInfo(
                    tagName = tagName,
                    versionName = bestVersionStr,
                    title = title,
                    notes = extractNotesSummary(body),
                    publishedAt = publishedShort,
                    downloadUrl = downloadUrl,
                    sizeBytes = sizeBytes
                )
            )
        }
    }

    suspend fun downloadUpdate(
        context: Context,
        info: UpdateInfo,
        onProgress: (progress: Float?, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val partFile = File(dir, "xenon-update.apk.part")
            val finalFile = File(dir, "xenon-update.apk")
            if (partFile.exists()) partFile.delete()

            val req = Request.Builder()
                .url(info.downloadUrl)
                .addHeader("User-Agent", "Xenon-Android/${BuildConfig.VERSION_NAME}")
                .build()

            try {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Download failed (HTTP ${resp.code}).")
                    }
                    val respBody = resp.body ?: error("Empty download response.")
                    val contentLength = respBody.contentLength().let {
                        if (it > 0L) it else info.sizeBytes
                    }

                    respBody.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var lastEmitMs = 0L

                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 150L) {
                                    lastEmitMs = now
                                    val frac = if (contentLength > 0L) {
                                        (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    onProgress(frac, downloaded, contentLength)
                                }
                            }
                            output.flush()
                            val finalFrac = if (contentLength > 0L) 1f else null
                            onProgress(finalFrac, downloaded, maxOf(contentLength, downloaded))
                        }
                    }
                }

                if (!isValidApkFile(partFile)) {
                    partFile.delete()
                    error("Downloaded file appears corrupted or incomplete.")
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                finalFile
            } catch (e: Exception) {
                if (partFile.exists()) partFile.delete()
                throw e
            }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || !isValidApkFile(apkFile)) {
            return InstallLaunchResult.FAILED
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return InstallLaunchResult.NEEDS_PERMISSION
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse {
            InstallLaunchResult.FAILED
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    private fun cleanupStaleUpdates(context: Context) {
        val dir = File(context.cacheDir, "updates")
        if (!dir.exists()) return
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".apk") || file.name.endsWith(".part")) {
                runCatching { file.delete() }
            }
        }
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 100_000L) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val magic = ByteArray(4)
                val read = input.read(magic)
                read == 4 &&
                    magic[0] == 0x50.toByte() &&
                    magic[1] == 0x4B.toByte() &&
                    magic[2] == 0x03.toByte() &&
                    magic[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private fun extractNotesSummary(rawBody: String): String {
        if (rawBody.isBlank()) return "Bug fixes, reliability improvements, and refinements."
        val lines = rawBody.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith(">") && !it.startsWith("---") }
            .toList()

        val whatsNewIdx = lines.indexOfFirst { line ->
            val lower = line.lowercase(Locale.US)
            lower.startsWith("#") && (lower.contains("what's new") || lower.contains("changelog") || lower.contains("highlights"))
        }

        val collected = if (whatsNewIdx >= 0) {
            lines.drop(whatsNewIdx + 1)
                .takeWhile { !it.startsWith("## ") && !it.startsWith("# ") }
                .take(10)
        } else {
            lines.filter { it.startsWith("- ") || it.startsWith("* ") || !it.startsWith("#") }
                .filterNot { it.lowercase(Locale.US).contains("download") && it.contains("http") }
                .take(8)
        }

        val cleaned = collected
            .map { line ->
                line.removePrefix("- ")
                    .removePrefix("* ")
                    .replace(markdownLinkRegex) { it.groupValues[1] }
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .joinToString("\n") { "• $it" }

        return if (cleaned.isNotBlank()) cleaned.take(700)
        else "Bug fixes, reliability improvements, and refinements."
    }

    companion object {
        fun parseSemVer(raw: String): Triple<Int, Int, Int>? {
            val core = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            val parts = core.split('.')
            if (parts.isEmpty()) return null
            val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return Triple(major, minor, patch)
        }

        fun compareSemVer(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Int {
            return when {
                a.first != b.first -> a.first.compareTo(b.first)
                a.second != b.second -> a.second.compareTo(b.second)
                else -> a.third.compareTo(b.third)
            }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return ""
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return if (mb >= 1.0) {
                String.format(Locale.US, "%.1f MB", mb)
            } else {
                String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
            }
        }
    }
}
