package com.alexandrsukh.soundlab.ota

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * OTA-обновления через GitHub Releases.
 * Последний релиз репозитория содержит APK; приложение проверяет тег версии,
 * скачивает APK и устанавливает его через PackageInstaller.
 */
object Updater {
    const val OWNER = "alexandrsukh12352-cmyk"
    const val REPO = "soundlab"
    private const val API_LATEST = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val WEB_LATEST = "https://github.com/$OWNER/$REPO/releases/latest"
    private const val APK_NAME = "app-release.apk"

    data class ReleaseInfo(
        val tag: String,
        val versionName: String,
        val notes: String,
        val apkUrl: String,
        val htmlUrl: String
    )

    /**
     * Проверка последнего релиза.
     * Основной путь — web-редирект github.com/.../releases/latest -> /releases/tag/<tag>:
     * у api.github.com лимит 60 запросов/час на IP (на мобильных сетях с общим IP часто даёт 403),
     * у web-домена такого лимита нет. API — только запасной вариант.
     */
    fun fetchLatest(): ReleaseInfo? {
        fetchLatestViaRedirect()?.let { return it }
        return fetchLatestViaApi()
    }

    private fun fetchLatestViaRedirect(): ReleaseInfo? {
        val conn = (URL(WEB_LATEST).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) SoundLab-Updater")
            setRequestProperty("Accept", "text/html")
        }
        try {
            val code = conn.responseCode
            if (code !in 300..399) return null
            val loc = conn.getHeaderField("Location") ?: conn.getHeaderField("location") ?: return null
            val idx = loc.indexOf("/releases/tag/")
            if (idx < 0) return null
            val tag = loc.substring(idx + "/releases/tag/".length).substringBefore("?").trim('/')
            if (tag.isBlank()) return null
            return ReleaseInfo(
                tag = tag,
                versionName = tag.removePrefix("v").removePrefix("V"),
                notes = "",
                apkUrl = "https://github.com/$OWNER/$REPO/releases/download/$tag/$APK_NAME",
                htmlUrl = "https://github.com/$OWNER/$REPO/releases/tag/$tag"
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchLatestViaApi(): ReleaseInfo? {
        val conn = (URL(API_LATEST).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "SoundLab-Updater")
        }
        try {
            val code = conn.responseCode
            if (code == 403) throw IllegalStateException("GitHub ограничил частоту запросов (403) — попробуй позже")
            if (code !in 200..299) throw IllegalStateException("GitHub ответил $code")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val tag = json.optString("tag_name", "")
            val html = json.optString("html_url", "")
            val body = json.optString("body", "")
            var url: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        url = a.optString("browser_download_url")
                        break
                    }
                }
            }
            if (tag.isBlank() || url.isNullOrBlank()) return null
            return ReleaseInfo(
                tag = tag,
                versionName = tag.removePrefix("v").removePrefix("V"),
                notes = body,
                apkUrl = url,
                htmlUrl = html
            )
        } finally {
            conn.disconnect()
        }
    }

    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest)
        val b = parseVersion(current)
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parseVersion(v: String): List<Int> =
        Regex("\\d+").findAll(v).map { it.value.toIntOrNull() ?: 0 }.toList()

    fun download(url: String, dest: File, onProgress: (Int) -> Unit) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SoundLab-Updater")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("Ошибка загрузки: HTTP $code")
            val total = conn.contentLengthLong
            dest.parentFile?.mkdirs()
            conn.inputStream.use { input ->
                dest.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var sum = 0L
                    while (true) {
                        val r = input.read(buf)
                        if (r < 0) break
                        output.write(buf, 0, r)
                        sum += r
                        if (total > 0) onProgress(((sum * 100) / total).toInt())
                    }
                }
            }
            onProgress(100)
        } finally {
            conn.disconnect()
        }
    }

    fun installApk(context: Context, apkFile: File, onStatus: (String) -> Unit) {
        try {
            val pm = context.packageManager
            if (!pm.canRequestPackageInstalls()) {
                onStatus("NO_PERMISSION")
                return
            }
            val installer = pm.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setSize(apkFile.length())
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("soundlab-update.apk", 0, apkFile.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val intent = Intent(context, InstallResultReceiver::class.java)
                val mutableFlag = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                val pi = PendingIntent.getBroadcast(
                    context, sessionId, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
                )
                session.commit(pi.intentSender)
            }
        } catch (t: Throwable) {
            onStatus("ERROR: ${t.message ?: t.javaClass.simpleName}")
        }
    }
}
