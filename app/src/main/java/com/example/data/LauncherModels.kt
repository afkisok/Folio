package com.example.data

import android.content.pm.ShortcutInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

enum class AppCategory(val label: String) {
    PRODUCTIVITY("Productivity"),
    SOCIAL("Social"),
    MEDIA("Media"),
    READING("Reading"),
    FINANCE("Finance"),
    TRAVEL("Travel"),
    GAMES("Games"),
    UTILITIES("Utilities"),
    SYSTEM("System"),
}

@Immutable
data class LauncherApp(
    val label: String,
    val packageName: String,
    val className: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val category: AppCategory = AppCategory.UTILITIES,
    val isCustomCategory: Boolean = false,
    val customLabel: String? = null,
) {
    /**
     * Single canonical display name used for rendering, alphabetical sorting, and strict app search.
     */
    val displayLabel: String = customLabel?.trim()?.takeIf { it.isNotEmpty() } ?: label

    val firstLetter: String = displayLabel
        .trim()
        .firstOrNull()
        ?.uppercaseChar()
        ?.let { if (it in 'A'..'Z') it.toString() else "#" }
        ?: "#"
}

/**
 * Strict app-name search predicate: matches ONLY [LauncherApp.displayLabel] (never packageName,
 * className/componentName, category, URIs/URLs, or shortcuts). Prefix matches sort first, then alphabetical.
 */
fun filterAndSortAppsByDisplayLabel(
    apps: List<LauncherApp>,
    query: String,
): List<LauncherApp> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return apps
    return apps
        .filter { app -> app.displayLabel.contains(trimmed, ignoreCase = true) }
        .sortedWith(
            compareBy<LauncherApp>(
                { !it.displayLabel.startsWith(trimmed, ignoreCase = true) },
                { it.displayLabel.lowercase() },
            )
        )
}

/**
 * Ranks up to [limit] predictive suggestions using UsageStats contextual scores, falling back to
 * pinned apps and most-used apps when history is empty.
 */
fun resolveTopPredictiveApps(
    installedApps: List<LauncherApp>,
    scores: Map<String, Float>,
    pinnedPackages: List<String>,
    mostUsedPackages: List<String>,
    limit: Int = 4,
): List<LauncherApp> {
    if (installedApps.isEmpty() || limit <= 0) return emptyList()
    val byPackage = installedApps.associateBy { it.packageName }
    val ordered = LinkedHashMap<String, LauncherApp>(limit)

    // 1. Contextual UsageStats scores (highest score first, alphabetical tie-break)
    scores.entries
        .filter { it.value > 0f && it.key in byPackage }
        .sortedWith(
            compareByDescending<Map.Entry<String, Float>> { it.value }
                .thenBy { byPackage[it.key]!!.displayLabel.lowercase() }
        )
        .forEach { (pkg, _) ->
            if (ordered.size < limit) ordered[pkg] = byPackage[pkg]!!
        }

    // 2. Fallback to pinned apps when history is sparse
    if (ordered.size < limit) {
        pinnedPackages.forEach { pkg ->
            val app = byPackage[pkg]
            if (app != null && ordered.size < limit) ordered.putIfAbsent(pkg, app)
        }
    }

    // 3. Fallback to most-used today apps
    if (ordered.size < limit) {
        mostUsedPackages.forEach { pkg ->
            val app = byPackage[pkg]
            if (app != null && ordered.size < limit) ordered.putIfAbsent(pkg, app)
        }
    }

    // 4. Final fallback to alphabetical installed apps so the row is consistently populated
    if (ordered.size < limit) {
        installedApps
            .sortedBy { it.displayLabel.lowercase() }
            .forEach { app ->
                if (ordered.size < limit) ordered.putIfAbsent(app.packageName, app)
            }
    }

    return ordered.values.toList()
}

@Immutable
data class AppShortcutItem(
    val id: String,
    val label: String,
    val isStatic: Boolean,
    val shortcutInfo: ShortcutInfo? = null,
    val icon: ImageBitmap? = null,
)

sealed interface AppShortcutsState {
    data object Loading : AppShortcutsState
    data object DefaultHomeRequired : AppShortcutsState
    data object Empty : AppShortcutsState
    data class Loaded(val items: List<AppShortcutItem>) : AppShortcutsState
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class LightTone(val label: String) {
    WARM_BONE("Warm Bone"),
    SEPIA("Sepia"),
    OLIVE("Olive"),
    TERRACOTTA("Terracotta"),
}

enum class DarkTone(val label: String) {
    CHARCOAL("Charcoal"),
    JET_BLACK("Jet Black"),
}

@Immutable
data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val lightTone: LightTone = LightTone.WARM_BONE,
    val darkTone: DarkTone = DarkTone.CHARCOAL,
    val use24Hour: Boolean = false,
    val showAppIcons: Boolean = false,
)

enum class AmbientCardType(val label: String) {
    WEATHER("Weather"),
    BATTERY("Battery"),
    ALARM("Alarm"),
    AGENDA("Agenda"),
}

@Immutable
data class BatterySnapshot(
    val levelPercent: Int,
    val isCharging: Boolean,
)

@Immutable
data class AlarmSnapshot(
    val nextAlarmMillis: Long?,
    val formattedTime: String?,
)

@Immutable
data class AgendaItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String = "",
    val isAllDay: Boolean = false,
)

enum class WebSearchEngine(val label: String, val urlTemplate: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search=%s"),
    YOUTUBE("YouTube", "https://www.youtube.com/results?search_query=%s"),
}

@Immutable
data class HourlyWeatherTick(
    val hourLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
)

@Immutable
data class WeatherSnapshot(
    val city: String,
    val temperatureC: Double,
    val condition: String,
    val windKmh: Double,
    val updatedAtMillis: Long,
    val isDaytime: Boolean? = null,
    val iconCode: Int? = null,
    val pm25: Double? = null,
    val hourlyForecast: List<HourlyWeatherTick> = emptyList(),
)

sealed interface WeatherUiState {
    data object Idle : WeatherUiState
    data class Loading(val cached: WeatherSnapshot? = null) : WeatherUiState
    data class Ready(val snapshot: WeatherSnapshot) : WeatherUiState
    data class Error(val message: String, val cached: WeatherSnapshot? = null) : WeatherUiState
}

sealed interface GeminiUiState {
    data object Idle : GeminiUiState
    data object Loading : GeminiUiState
    data class Streaming(val prompt: String, val text: String) : GeminiUiState
    data class Success(val prompt: String, val text: String) : GeminiUiState
    data class Error(val prompt: String, val message: String) : GeminiUiState
}

sealed interface MediaPlaybackUiState {
    data class Active(
        val title: String,
        val artist: String,
        val packageName: String,
        val appLabel: String,
        val isPlaying: Boolean,
    ) : MediaPlaybackUiState

    data object AudioActiveUnknown : MediaPlaybackUiState

    data class Idle(val hasNotificationAccess: Boolean) : MediaPlaybackUiState
}

@Immutable
data class AppUsageEntry(
    val packageName: String,
    val label: String,
    val durationMillis: Long,
    val shareFraction: Float,
    val launchApp: LauncherApp? = null,
)

@Immutable
data class WellbeingSnapshot(
    val totalScreenTimeMillis: Long,
    val hourlyUsageMillis: List<Long>,
    val topApps: List<AppUsageEntry>,
    val updatedAtMillis: Long,
)

sealed interface WellbeingUiState {
    data object PermissionRequired : WellbeingUiState
    data object Loading : WellbeingUiState
    data class Ready(val snapshot: WellbeingSnapshot) : WellbeingUiState
}

/**
 * Widget footprint on Folio's 4-column Widgets grid in `rows x cols` notation.
 */
@Immutable
data class WidgetSize(
    val rows: Int,
    val cols: Int,
) {
    val label: String get() = "${rows}x${cols}"

    companion object {
        fun fromLabel(raw: String?): WidgetSize? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().lowercase().split('x')
            if (parts.size != 2) return null
            val r = parts[0].toIntOrNull() ?: return null
            val c = parts[1].toIntOrNull() ?: return null
            return if (r in 1..4 && c in 1..4) WidgetSize(r, c) else null
        }
    }
}

enum class FolioWidgetType(
    val id: String,
    val defaultSize: WidgetSize,
    val supportedSizes: List<WidgetSize>,
) {
    CALENDAR(
        id = "calendar",
        defaultSize = WidgetSize(4, 4),
        supportedSizes = listOf(
            WidgetSize(4, 4),
            WidgetSize(4, 3),
            WidgetSize(4, 2),
            WidgetSize(2, 2),
        ),
    ),
    CLOCK(
        id = "clock",
        defaultSize = WidgetSize(2, 2),
        supportedSizes = listOf(
            WidgetSize(2, 2),
            WidgetSize(1, 2),
            WidgetSize(2, 3),
            WidgetSize(2, 4),
        ),
    ),
    COMPASS(
        id = "compass",
        defaultSize = WidgetSize(2, 2),
        supportedSizes = listOf(
            WidgetSize(1, 1),
            WidgetSize(1, 2),
            WidgetSize(2, 2),
            WidgetSize(2, 3),
            WidgetSize(2, 4),
        ),
    ),
    GOOGLE_SEARCH(
        id = "google_search",
        defaultSize = WidgetSize(1, 4),
        supportedSizes = listOf(
            WidgetSize(1, 1),
            WidgetSize(1, 2),
            WidgetSize(1, 3),
            WidgetSize(1, 4),
        ),
    ),
    WEATHER(
        id = "weather",
        defaultSize = WidgetSize(1, 4),
        supportedSizes = listOf(
            WidgetSize(4, 4),
            WidgetSize(3, 4),
            WidgetSize(2, 4),
            WidgetSize(1, 4),
            WidgetSize(2, 3),
            WidgetSize(2, 2),
            WidgetSize(1, 2),
        ),
    ),
    TIMER(
        id = "timer",
        defaultSize = WidgetSize(2, 4),
        supportedSizes = listOf(
            WidgetSize(2, 2),
            WidgetSize(2, 4),
        ),
    ),
    NOTE(
        id = "note",
        defaultSize = WidgetSize(1, 4),
        supportedSizes = listOf(
            WidgetSize(2, 4),
            WidgetSize(1, 4),
            WidgetSize(1, 3),
            WidgetSize(1, 2),
            WidgetSize(1, 1),
        ),
    );

    fun coerceSize(candidate: WidgetSize?): WidgetSize =
        if (candidate != null && candidate in supportedSizes) candidate else defaultSize

    companion object {
        fun fromId(id: String?): FolioWidgetType? = entries.firstOrNull { it.id == id }
    }
}

@Immutable
data class WidgetPlacementConfig(
    val type: FolioWidgetType,
    val size: WidgetSize = type.defaultSize,
    val enabled: Boolean = true,
)

@Immutable
data class PackedWidgetPlacement(
    val config: WidgetPlacementConfig,
    val row: Int,
    val col: Int,
)

@Immutable
data class PackedWidgetGrid(
    val placements: List<PackedWidgetPlacement>,
    val totalRows: Int,
)

fun defaultWidgetConfigs(): List<WidgetPlacementConfig> = listOf(
    WidgetPlacementConfig(FolioWidgetType.CALENDAR, FolioWidgetType.CALENDAR.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.CLOCK, FolioWidgetType.CLOCK.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.COMPASS, FolioWidgetType.COMPASS.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.GOOGLE_SEARCH, FolioWidgetType.GOOGLE_SEARCH.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.WEATHER, FolioWidgetType.WEATHER.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.TIMER, FolioWidgetType.TIMER.defaultSize, enabled = true),
    WidgetPlacementConfig(FolioWidgetType.NOTE, FolioWidgetType.NOTE.defaultSize, enabled = true),
)

/**
 * Reorders [type] cleanly to [targetIndex] within [configs], keeping enabled/disabled relative consistency.
 */
fun moveWidgetToIndex(
    configs: List<WidgetPlacementConfig>,
    type: FolioWidgetType,
    targetIndex: Int,
): List<WidgetPlacementConfig> {
    val currentIndex = configs.indexOfFirst { it.type == type }
    if (currentIndex == -1 || configs.isEmpty()) return configs
    val clampedTarget = targetIndex.coerceIn(0, configs.lastIndex)
    if (currentIndex == clampedTarget) return configs
    val mutable = configs.toMutableList()
    val item = mutable.removeAt(currentIndex)
    mutable.add(clampedTarget, item)
    return mutable
}

/**
 * First-fit top-left 2D packer on a 4-column grid so mixed widget sizes (e.g. 4x3 + 1x2)
 * pack tightly without overlap or wasted gaps.
 */
fun packWidgetsIntoGrid(
    configs: List<WidgetPlacementConfig>,
    columns: Int = 4,
): PackedWidgetGrid {
    val enabled = configs.filter { it.enabled }
    if (enabled.isEmpty()) return PackedWidgetGrid(emptyList(), 0)

    val occupied = mutableListOf<BooleanArray>()
    fun ensureRow(r: Int) {
        while (occupied.size <= r) {
            occupied.add(BooleanArray(columns))
        }
    }

    fun fits(startRow: Int, startCol: Int, rows: Int, cols: Int): Boolean {
        if (startCol + cols > columns) return false
        for (r in startRow until startRow + rows) {
            ensureRow(r)
            for (c in startCol until startCol + cols) {
                if (occupied[r][c]) return false
            }
        }
        return true
    }

    fun mark(startRow: Int, startCol: Int, rows: Int, cols: Int) {
        for (r in startRow until startRow + rows) {
            ensureRow(r)
            for (c in startCol until startCol + cols) {
                occupied[r][c] = true
            }
        }
    }

    val placements = mutableListOf<PackedWidgetPlacement>()
    var maxUsedRow = 0
    for (config in enabled) {
        val validSize = config.type.coerceSize(config.size)
        val rows = validSize.rows.coerceAtLeast(1)
        val cols = validSize.cols.coerceIn(1, columns)
        var placed = false
        var r = 0
        while (!placed) {
            for (c in 0..(columns - cols)) {
                if (fits(r, c, rows, cols)) {
                    mark(r, c, rows, cols)
                    placements.add(
                        PackedWidgetPlacement(
                            config = config.copy(size = validSize),
                            row = r,
                            col = c,
                        )
                    )
                    maxUsedRow = maxOf(maxUsedRow, r + rows)
                    placed = true
                    break
                }
            }
            r++
        }
    }
    return PackedWidgetGrid(placements = placements, totalRows = maxUsedRow)
}

