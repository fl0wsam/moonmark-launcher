package dev.moonmark.launcher.data

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * Safe HTTPS GET helper: enforces HTTPS, rejects redirects, bounds response bytes, and decodes UTF-8.
 */
object SafeHttp {
    const val DEFAULT_MAX_BYTES = 512 * 1024

    fun isValidHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val uri = URI(trimmed)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun getUtf8(
        urlStr: String,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 6_000,
        accept: String = "application/json",
        userAgent: String = "MoonmarkLauncher/1.0",
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String {
        val trimmed = urlStr.trim()
        require(isValidHttpsUrl(trimmed)) { "HTTPS URL REQUIRED" }
        val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val declaredLen = conn.contentLengthLong
            if (declaredLen > maxBytes) error("RESPONSE TOO LARGE")
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) error("RESPONSE TOO LARGE")
                    out.write(buf, 0, read)
                }
                return out.toString(Charsets.UTF_8.name())
            }
        } finally {
            conn.disconnect()
        }
    }
}
