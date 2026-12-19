package dev.moonmark.launcher.data

import dev.moonmark.launcher.model.CityPreset
import dev.moonmark.launcher.model.SimpleJson
import dev.moonmark.launcher.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.Locale

/**
 * Dependency-free parser for Open-Meteo JSON payloads powered by [SimpleJson].
 */
object WeatherJsonParser {

    fun parseForecast(
        json: String,
        cityName: String,
        nowMs: Long
    ): WeatherSnapshot? {
        val root = runCatching { SimpleJson.parseObject(json) }.getOrNull() ?: return null
        val current = root["current"] as? Map<*, *> ?: return null
        val daily = root["daily"] as? Map<*, *>

        val temp = (current["temperature_2m"] as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: return null
        val humidity = (current["relative_humidity_2m"] as? Number)?.toInt() ?: 50
        val wmoCode = (current["weather_code"] as? Number)?.toInt() ?: 0

        val maxTemp = ((daily?.get("temperature_2m_max") as? List<*>)?.firstOrNull() as? Number)
            ?.toDouble()?.takeIf { it.isFinite() } ?: (temp + 3.0)
        val minTemp = ((daily?.get("temperature_2m_min") as? List<*>)?.firstOrNull() as? Number)
            ?.toDouble()?.takeIf { it.isFinite() } ?: (temp - 3.0)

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
        val root = runCatching { SimpleJson.parseObject(json) }.getOrNull() ?: return null
        val first = (root["results"] as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
        val name = (first["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lat = (first["latitude"] as? Number)?.toDouble()?.takeIf { it.isFinite() && it in -90.0..90.0 }
            ?: return null
        val lon = (first["longitude"] as? Number)?.toDouble()?.takeIf { it.isFinite() && it in -180.0..180.0 }
            ?: return null
        return CityPreset(name = name.uppercase(Locale.US), latitude = lat, longitude = lon)
    }
}

class WeatherRepository {

    suspend fun fetchForecast(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            require(latitude.isFinite() && latitude in -90.0..90.0) { "INVALID LATITUDE" }
            require(longitude.isFinite() && longitude in -180.0..180.0) { "INVALID LONGITUDE" }
            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code" +
                    "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto",
                latitude,
                longitude
            )
            val body = SafeHttp.getUtf8(urlStr, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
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
            val body = SafeHttp.getUtf8(urlStr, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            WeatherJsonParser.parseFirstCity(body) ?: error("CITY NOT FOUND")
        }
    }
}
