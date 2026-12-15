package dev.moonmark.launcher.data

import dev.moonmark.launcher.model.CityPreset
import dev.moonmark.launcher.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Dependency-free parser for Open-Meteo JSON payloads (100% JVM unit-testable without org.json stubs).
 */
object WeatherJsonParser {

    private val NUMBER_PATTERN = Regex("""-?\d+(?:\.\d+)?""")

    fun parseForecast(
        json: String,
        cityName: String,
        nowMs: Long
    ): WeatherSnapshot? {
        val currentBlock = extractObjectBlock(json, "\"current\"") ?: return null
        val dailyBlock = extractObjectBlock(json, "\"daily\"")

        val temp = extractDouble(currentBlock, "temperature_2m") ?: return null
        val humidity = extractDouble(currentBlock, "relative_humidity_2m")?.toInt() ?: 50
        val wmoCode = extractDouble(currentBlock, "weather_code")?.toInt() ?: 0

        val maxTemp = dailyBlock?.let { extractFirstArrayDouble(it, "temperature_2m_max") } ?: (temp + 3.0)
        val minTemp = dailyBlock?.let { extractFirstArrayDouble(it, "temperature_2m_min") } ?: (temp - 3.0)

        return WeatherSnapshot(
            cityName = cityName.uppercase(Locale.US),
            tempCelsius = temp,
            tempMaxCelsius = maxTemp,
            tempMinCelsius = minTemp,
            humidityPercent = humidity.coerceIn(0, 100),
            weatherCode = wmoCode,
            updatedAtMs = nowMs,
            isLoaded = true,
            isLoading = false,
            error = null
        )
    }

    fun parseFirstCity(json: String): CityPreset? {
        val resultsIdx = json.indexOf("\"results\"")
        if (resultsIdx < 0) return null
        val arrayStart = json.indexOf('[', resultsIdx)
        if (arrayStart < 0) return null
        val objStart = json.indexOf('{', arrayStart)
        if (objStart < 0) return null
        val objEnd = findMatchingBrace(json, objStart) ?: return null
        val block = json.substring(objStart, objEnd + 1)

        val name = extractString(block, "name") ?: return null
        val lat = extractDouble(block, "latitude") ?: return null
        val lon = extractDouble(block, "longitude") ?: return null
        return CityPreset(name = name.uppercase(Locale.US), latitude = lat, longitude = lon)
    }

    private fun extractObjectBlock(json: String, keyLiteral: String): String? {
        val idx = json.indexOf(keyLiteral)
        if (idx < 0) return null
        val braceStart = json.indexOf('{', idx + keyLiteral.length)
        if (braceStart < 0) return null
        val braceEnd = findMatchingBrace(json, braceStart) ?: return null
        return json.substring(braceStart, braceEnd + 1)
    }

    private fun findMatchingBrace(text: String, openIndex: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIndex until text.length) {
            val c = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun extractDouble(block: String, key: String): Double? {
        val regex = Regex(""""$key"\s*:\s*(-?\d+(?:\.\d+)?)""")
        return regex.find(block)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    }

    private fun extractFirstArrayDouble(block: String, key: String): Double? {
        val regex = Regex(""""$key"\s*:\s*\[([^\]]*)]""")
        val inner = regex.find(block)?.groupValues?.getOrNull(1) ?: return null
        return NUMBER_PATTERN.find(inner)?.value?.toDoubleOrNull()
    }

    private fun extractString(block: String, key: String): String? {
        val regex = Regex(""""$key"\s*:\s*"([^"]+)"""")
        return regex.find(block)?.groupValues?.getOrNull(1)
    }
}

class WeatherRepository {

    suspend fun fetchForecast(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto",
                latitude,
                longitude
            )
            val body = httpGet(urlStr)
            WeatherJsonParser.parseForecast(
                json = body,
                cityName = cityName,
                nowMs = System.currentTimeMillis()
            ) ?: error("PARSE ERROR")
        }
    }

    suspend fun searchCity(query: String): Result<CityPreset> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val body = httpGet(urlStr)
            WeatherJsonParser.parseFirstCity(body) ?: error("CITY NOT FOUND")
        }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "MoonmarkLauncher/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
