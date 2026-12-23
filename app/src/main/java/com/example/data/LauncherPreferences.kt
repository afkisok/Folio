package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class LauncherPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPinnedBeenInitialized(): Boolean = prefs.getBoolean(KEY_PINNED_INITIALIZED, false)

    fun getPinnedPackages(): List<String> {
        val raw = prefs.getString(KEY_PINNED_PACKAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val pkg = array.optString(i)
                    if (pkg.isNotBlank()) add(pkg)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePinnedPackages(packages: List<String>) {
        val array = JSONArray()
        packages.distinct().forEach { array.put(it) }
        prefs.edit()
            .putString(KEY_PINNED_PACKAGES, array.toString())
            .putBoolean(KEY_PINNED_INITIALIZED, true)
            .apply()
    }

    fun getSettings(): LauncherSettings {
        val themeName = prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
        val themeMode = runCatching { ThemeMode.valueOf(themeName ?: ThemeMode.LIGHT.name) }
            .getOrDefault(ThemeMode.LIGHT)
        val lightToneName = prefs.getString(KEY_LIGHT_TONE, LightTone.WARM_BONE.name)
        val lightTone = runCatching { LightTone.valueOf(lightToneName ?: LightTone.WARM_BONE.name) }
            .getOrDefault(LightTone.WARM_BONE)
        val darkToneName = prefs.getString(KEY_DARK_TONE, DarkTone.CHARCOAL.name)
        val darkTone = runCatching { DarkTone.valueOf(darkToneName ?: DarkTone.CHARCOAL.name) }
            .getOrDefault(DarkTone.CHARCOAL)
        return LauncherSettings(
            themeMode = themeMode,
            lightTone = lightTone,
            darkTone = darkTone,
            use24Hour = prefs.getBoolean(KEY_USE_24H, false),
            showAppIcons = prefs.getBoolean(KEY_SHOW_APP_ICONS, false),
        )
    }

    fun saveSettings(settings: LauncherSettings) {
        prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putString(KEY_LIGHT_TONE, settings.lightTone.name)
            .putString(KEY_DARK_TONE, settings.darkTone.name)
            .putBoolean(KEY_USE_24H, settings.use24Hour)
            .putBoolean(KEY_SHOW_APP_ICONS, settings.showAppIcons)
            .apply()
    }

    fun hasRequestedLocationPermission(): Boolean =
        prefs.getBoolean(KEY_LOCATION_PROMPTED, false)

    fun markLocationPermissionRequested() {
        prefs.edit().putBoolean(KEY_LOCATION_PROMPTED, true).apply()
    }

    fun getCachedWeather(): WeatherSnapshot? {
        val raw = prefs.getString(KEY_WEATHER_CACHE, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val hourlyArray = json.optJSONArray("hourlyForecast")
            val hourlyList = if (hourlyArray != null) {
                buildList {
                    for (i in 0 until hourlyArray.length()) {
                        val obj = hourlyArray.optJSONObject(i) ?: continue
                        add(
                            HourlyWeatherTick(
                                hourLabel = obj.optString("hourLabel"),
                                temperatureC = obj.optDouble("temperatureC"),
                                weatherCode = obj.optInt("weatherCode", 0),
                            )
                        )
                    }
                }
            } else {
                emptyList()
            }
            WeatherSnapshot(
                city = json.getString("city"),
                temperatureC = json.getDouble("temperatureC"),
                condition = json.getString("condition"),
                windKmh = json.optDouble("windKmh", 0.0),
                updatedAtMillis = json.getLong("updatedAtMillis"),
                isDaytime = if (json.has("isDaytime")) json.getBoolean("isDaytime") else null,
                iconCode = if (json.has("iconCode")) json.getInt("iconCode") else null,
                pm25 = if (json.has("pm25") && !json.isNull("pm25")) json.getDouble("pm25") else null,
                hourlyForecast = hourlyList,
            )
        }.getOrNull()
    }

    fun saveCachedWeather(snapshot: WeatherSnapshot) {
        val json = JSONObject().apply {
            put("city", snapshot.city)
            put("temperatureC", snapshot.temperatureC)
            put("condition", snapshot.condition)
            put("windKmh", snapshot.windKmh)
            put("updatedAtMillis", snapshot.updatedAtMillis)
            snapshot.isDaytime?.let { put("isDaytime", it) }
            snapshot.iconCode?.let { put("iconCode", it) }
            snapshot.pm25?.let { put("pm25", it) }
            if (snapshot.hourlyForecast.isNotEmpty()) {
                val arr = JSONArray()
                snapshot.hourlyForecast.forEach { tick ->
                    arr.put(
                        JSONObject().apply {
                            put("hourLabel", tick.hourLabel)
                            put("temperatureC", tick.temperatureC)
                            put("weatherCode", tick.weatherCode)
                        }
                    )
                }
                put("hourlyForecast", arr)
            }
        }
        prefs.edit().putString(KEY_WEATHER_CACHE, json.toString()).apply()
    }

    fun clearCachedWeather() {
        prefs.edit().remove(KEY_WEATHER_CACHE).apply()
    }

    fun getCategoryOverrides(): Map<String, AppCategory> {
        val raw = prefs.getString(KEY_CATEGORY_OVERRIDES, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val catName = json.optString(pkg)
                    val category = runCatching { AppCategory.valueOf(catName) }.getOrNull()
                    if (category != null) {
                        put(pkg, category)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveCategoryOverride(packageName: String, category: AppCategory?) {
        val updated = getCategoryOverrides().toMutableMap()
        if (category == null) {
            updated.remove(packageName)
        } else {
            updated[packageName] = category
        }
        val json = JSONObject()
        updated.forEach { (pkg, cat) -> json.put(pkg, cat.name) }
        prefs.edit().putString(KEY_CATEGORY_OVERRIDES, json.toString()).apply()
    }

    fun getCachedGreeting(contextKey: String): String? {
        val raw = prefs.getString(KEY_GREETING_CACHE, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val savedKey = json.optString("contextKey")
            val greeting = json.optString("greeting").trim()
            val updatedAt = json.optLong("updatedAtMillis", 0L)
            val age = System.currentTimeMillis() - updatedAt
            if (savedKey == contextKey && greeting.isNotBlank() && age in 0L until GREETING_CACHE_TTL_MS) {
                greeting
            } else {
                null
            }
        }.getOrNull()
    }

    fun saveCachedGreeting(contextKey: String, greeting: String) {
        val json = JSONObject().apply {
            put("contextKey", contextKey)
            put("greeting", greeting)
            put("updatedAtMillis", System.currentTimeMillis())
        }
        prefs.edit().putString(KEY_GREETING_CACHE, json.toString()).apply()
    }

    fun getScratchpadNote(): String = prefs.getString(KEY_SCRATCHPAD_NOTE, "").orEmpty()

    fun saveScratchpadNote(note: String) {
        prefs.edit().putString(KEY_SCRATCHPAD_NOTE, note).apply()
    }

    fun getAppTimeLimits(): Map<String, Int> {
        val raw = prefs.getString(KEY_APP_TIME_LIMITS, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val minutes = json.optInt(pkg, 0)
                if (pkg.isNotBlank() && minutes > 0) {
                    result[pkg] = minutes
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun setAppTimeLimit(packageName: String, limitMinutes: Int?) {
        val current = getAppTimeLimits().toMutableMap()
        if (limitMinutes == null || limitMinutes <= 0) {
            current.remove(packageName)
        } else {
            current[packageName] = limitMinutes
        }
        val json = JSONObject()
        current.forEach { (pkg, mins) -> json.put(pkg, mins) }
        prefs.edit().putString(KEY_APP_TIME_LIMITS, json.toString()).apply()
    }

    fun getWidgetConfigs(): List<WidgetPlacementConfig> {
        val defaults = defaultWidgetConfigs()
        val raw = prefs.getString(KEY_WIDGET_CONFIGS, null) ?: return defaults
        return runCatching {
            val array = JSONArray(raw)
            val parsed = mutableListOf<WidgetPlacementConfig>()
            val seenTypes = mutableSetOf<FolioWidgetType>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val type = FolioWidgetType.fromId(obj.optString("id")) ?: continue
                if (!seenTypes.add(type)) continue
                val parsedSize = WidgetSize.fromLabel(obj.optString("size"))?.let { s ->
                    if ((type == FolioWidgetType.CLOCK || type == FolioWidgetType.COMPASS) && s == WidgetSize(2, 1)) {
                        WidgetSize(1, 2)
                    } else {
                        s
                    }
                }
                val size = type.coerceSize(parsedSize)
                val enabled = obj.optBoolean("enabled", true)
                parsed.add(WidgetPlacementConfig(type = type, size = size, enabled = enabled))
            }
            // Append any newly added default widgets (like Google Search) that weren't saved yet
            defaults.forEach { fallback ->
                if (fallback.type !in seenTypes) {
                    parsed.add(fallback)
                }
            }
            if (parsed.isEmpty()) defaults else parsed
        }.getOrDefault(defaults)
    }

    fun saveWidgetConfigs(configs: List<WidgetPlacementConfig>) {
        val array = JSONArray()
        configs.distinctBy { it.type }.forEach { config ->
            val validSize = config.type.coerceSize(config.size)
            array.put(
                JSONObject().apply {
                    put("id", config.type.id)
                    put("size", validSize.label)
                    put("enabled", config.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_WIDGET_CONFIGS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "folio_launcher_prefs"
        private const val KEY_PINNED_INITIALIZED = "pinned_initialized"
        private const val KEY_PINNED_PACKAGES = "pinned_packages"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LIGHT_TONE = "light_tone"
        private const val KEY_DARK_TONE = "dark_tone"
        private const val KEY_USE_24H = "use_24h"
        private const val KEY_SHOW_APP_ICONS = "show_app_icons"
        private const val KEY_LOCATION_PROMPTED = "location_permission_prompted"
        private const val KEY_WEATHER_CACHE = "weather_cache"
        private const val KEY_CATEGORY_OVERRIDES = "category_overrides"
        private const val KEY_GREETING_CACHE = "masthead_greeting_cache"
        private const val KEY_SCRATCHPAD_NOTE = "widgets_scratchpad_note"
        private const val KEY_APP_TIME_LIMITS = "wellbeing_app_time_limits"
        private const val KEY_WIDGET_CONFIGS = "widgets_layout_configs"
        private const val GREETING_CACHE_TTL_MS = 2 * 60 * 60 * 1000L
    }
}
