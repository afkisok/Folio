package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "WeatherRepository"

/**
 * Maps Open-Meteo forecast and air-quality fields to a concise editorial condition label.
 * Evaluates precipitation/fog/clouds before haze so active weather takes precedence.
 */
fun mapOpenMeteoCondition(
    weatherCode: Int,
    cloudCover: Int,
    visibilityMeters: Double?,
    pm25: Double?,
): String {
    return when {
        weatherCode == 45 || weatherCode == 48 -> "Fog"
        weatherCode in 51..67 || weatherCode in 80..82 -> "Rain"
        weatherCode in 71..77 || weatherCode in 85..86 -> "Snow"
        weatherCode in 95..99 -> "Storm"
        weatherCode == 3 || cloudCover >= 75 -> "Cloudy"
        weatherCode == 2 || cloudCover >= 35 -> "Partly Cloudy"
        (pm25 != null && pm25 >= 55.0) || (visibilityMeters != null && visibilityMeters < 5000.0) -> "Hazy"
        else -> "Clear"
    }
}

class WeatherRepository(context: Context) {

    private val appContext = context.applicationContext

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchWeather(): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            val deviceLocation = resolveDeviceLocation()
            val lat = deviceLocation?.latitude ?: DEFAULT_LATITUDE
            val lon = deviceLocation?.longitude ?: DEFAULT_LONGITUDE
            val latParam = String.format(Locale.US, "%.4f", lat)
            val lonParam = String.format(Locale.US, "%.4f", lon)

            val forecastUrl =
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$latParam&longitude=$lonParam" +
                    "&current=temperature_2m,weather_code,cloud_cover,visibility,wind_speed_10m,is_day" +
                    "&hourly=temperature_2m,weather_code" +
                    "&forecast_days=2" +
                    "&timezone=auto"
            val airQualityUrl =
                "https://air-quality-api.open-meteo.com/v1/air-quality" +
                    "?latitude=$latParam&longitude=$lonParam" +
                    "&current=pm2_5"

            val (forecastBody, pm25Value) = coroutineScope {
                val forecastDeferred = async { executeGet(forecastUrl) }
                val airQualityDeferred = async {
                    try {
                        val aqJson = JSONObject(executeGet(airQualityUrl))
                        val aqCurrent = aqJson.optJSONObject("current")
                        if (aqCurrent != null && aqCurrent.has("pm2_5") && !aqCurrent.isNull("pm2_5")) {
                            aqCurrent.optDouble("pm2_5")
                        } else {
                            null
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Open-Meteo air quality fetch failed; falling back to visibility only", e)
                        null
                    }
                }
                forecastDeferred.await() to airQualityDeferred.await()
            }

            val forecastJson = JSONObject(forecastBody)
            val current = forecastJson.optJSONObject("current")
                ?: return@withContext Result.failure(IllegalStateException("Missing Open-Meteo current weather"))

            if (!current.has("temperature_2m") || current.isNull("temperature_2m")) {
                return@withContext Result.failure(IllegalStateException("Missing Open-Meteo temperature"))
            }

            val tempC = current.getDouble("temperature_2m")
            val weatherCode = current.optInt("weather_code", 0)
            val cloudCover = current.optInt("cloud_cover", 0)
            val visibilityMeters = if (current.has("visibility") && !current.isNull("visibility")) {
                current.optDouble("visibility")
            } else {
                null
            }
            val windKmh = if (current.has("wind_speed_10m") && !current.isNull("wind_speed_10m")) {
                current.optDouble("wind_speed_10m", 0.0)
            } else {
                0.0
            }
            val isDaytime = if (current.has("is_day") && !current.isNull("is_day")) {
                current.optInt("is_day") == 1
            } else {
                null
            }

            val conditionLabel = mapOpenMeteoCondition(
                weatherCode = weatherCode,
                cloudCover = cloudCover,
                visibilityMeters = visibilityMeters,
                pm25 = pm25Value,
            )

            val resolvedCity = if (deviceLocation != null) {
                resolveCityName(deviceLocation.latitude, deviceLocation.longitude)
                    .ifBlank { "Local" }
            } else {
                DEFAULT_CITY
            }

            val currentTimeIso = current.optString("time", "")
            val hourlyTicks = parseUpcomingHourlyTicks(
                hourlyJson = forecastJson.optJSONObject("hourly"),
                currentTimeIso = currentTimeIso,
                maxTicks = 4,
            )

            Result.success(
                WeatherSnapshot(
                    city = resolvedCity,
                    temperatureC = tempC,
                    condition = conditionLabel,
                    windKmh = windKmh,
                    updatedAtMillis = System.currentTimeMillis(),
                    isDaytime = isDaytime,
                    iconCode = null,
                    pm25 = pm25Value,
                    hourlyForecast = hourlyTicks,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Open-Meteo weather fetch failed", e)
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCityName(lat: Double, lon: Double): String {
        return try {
            if (!Geocoder.isPresent()) return ""
            val geocoder = Geocoder(appContext, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val address = addresses?.firstOrNull() ?: return ""
            address.locality
                ?.takeIf { it.isNotBlank() }
                ?: address.subAdminArea?.takeIf { it.isNotBlank() }
                ?: address.adminArea?.takeIf { it.isNotBlank() }
                ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveDeviceLocation(): Location? {
        val hasCoarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCoarse && !hasFine) return null

        val manager = appContext.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.distinct()

        return providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Open-Meteo HTTP ${response.code}")
            }
            return response.body?.string()
                ?: throw IllegalStateException("Empty Open-Meteo response")
        }
    }

    private fun parseUpcomingHourlyTicks(
        hourlyJson: JSONObject?,
        currentTimeIso: String,
        maxTicks: Int,
    ): List<HourlyWeatherTick> {
        if (hourlyJson == null) return emptyList()
        val times = hourlyJson.optJSONArray("time") ?: return emptyList()
        val temps = hourlyJson.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = hourlyJson.optJSONArray("weather_code") ?: return emptyList()
        val count = minOf(times.length(), temps.length(), codes.length())
        if (count == 0) return emptyList()

        // Match the hour prefix (yyyy-MM-dd'T'HH) of Open-Meteo's current.time so ticks are strictly in the future
        val currentHourPrefix = currentTimeIso.take(13)
        var startIndex = -1
        if (currentHourPrefix.length == 13) {
            for (i in 0 until count) {
                val t = times.optString(i)
                if (t.length >= 13 && t.substring(0, 13) > currentHourPrefix) {
                    startIndex = i
                    break
                }
            }
        }
        if (startIndex < 0) startIndex = 0

        val parseFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
        val labelFmt = SimpleDateFormat("ha", Locale.US)
        val ticks = mutableListOf<HourlyWeatherTick>()
        var idx = startIndex
        while (idx < count && ticks.size < maxTicks) {
            if (!temps.isNull(idx)) {
                val rawTime = times.optString(idx)
                val label = runCatching {
                    val d: Date = parseFmt.parse(rawTime) ?: error("bad date")
                    labelFmt.format(d).lowercase(Locale.US).replace("am", "a").replace("pm", "p")
                }.getOrElse {
                    rawTime.substringAfter('T', rawTime).take(2) + "h"
                }
                ticks.add(
                    HourlyWeatherTick(
                        hourLabel = label,
                        temperatureC = temps.optDouble(idx),
                        weatherCode = codes.optInt(idx, 0),
                    )
                )
            }
            idx++
        }
        return ticks
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 60L * 1000L
        const val DEFAULT_LATITUDE = 22.8456
        const val DEFAULT_LONGITUDE = 89.5403
        const val DEFAULT_CITY = "Khulna"
    }
}
