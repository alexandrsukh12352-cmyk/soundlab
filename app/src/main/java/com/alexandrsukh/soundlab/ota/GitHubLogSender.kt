package com.alexandrsukh.soundlab.ota

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Отправка лога в GitHub Issues репозитория soundlab.
 * Токен — fine-grained PAT: Repository access: only soundlab; Permissions: Issues: Read and write.
 * Токен пользователь вводит в приложении (хранится в SharedPreferences, в APK не зашит).
 */
object GitHubLogSender {
    private const val OWNER = "alexandrsukh12352-cmyk"
    private const val REPO = "soundlab"
    private const val API = "https://api.github.com/repos/$OWNER/$REPO/issues"

    fun sendIssue(token: String, title: String, body: String): String {
        val t = token.trim()
        if (t.isEmpty()) throw IllegalStateException("Пустой токен")
        val conn = (URL(API).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $t")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("User-Agent", "SoundLab-App")
        }
        try {
            val json = JSONObject().apply {
                put("title", title.take(250))
                put("body", body)
            }.toString()
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }
                } catch (_: Throwable) {
                    null
                }
                throw IllegalStateException(
                    "GitHub ответил $code" + (err?.take(200)?.let { ": $it" } ?: "")
                )
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text).optString("html_url", "")
        } finally {
            conn.disconnect()
        }
    }
}
