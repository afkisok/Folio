package com.example.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.min

class UsageStatsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun hasUsageAccess(): Boolean {
        return runCatching {
            val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    appContext.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    appContext.packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun openUsageAccessSettings(): Boolean {
        val packageUri = android.net.Uri.parse("package:${appContext.packageName}")
        val pkgIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = packageUri
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedSpecific = runCatching {
            appContext.startActivity(pkgIntent)
            true
        }.getOrDefault(false)
        if (openedSpecific) return true

        val fallbackIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }

    suspend fun loadTodayWellbeing(installedApps: List<LauncherApp>): WellbeingUiState =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccess()) {
                return@withContext WellbeingUiState.PermissionRequired
            }

            val usageStatsManager =
                appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                    ?: return@withContext WellbeingUiState.Ready(
                        WellbeingSnapshot(
                            totalScreenTimeMillis = 0L,
                            hourlyUsageMillis = List(24) { 0L },
                            topApps = emptyList(),
                            updatedAtMillis = System.currentTimeMillis(),
                        )
                    )

            val now = System.currentTimeMillis()
            val startOfDayCal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfDay = startOfDayCal.timeInMillis

            val perAppMillis = mutableMapOf<String, Long>()
            val hourlyBuckets = LongArray(24)

            val eventsParsed = runCatching {
                val events = usageStatsManager.queryEvents(startOfDay, now)
                if (events != null) {
                    val event = UsageEvents.Event()
                    val activeStarts = mutableMapOf<String, Long>()

                    while (events.hasNextEvent()) {
                        events.getNextEvent(event)
                        val pkg = event.packageName ?: continue
                        if (isIgnoredPackage(pkg)) continue

                        val ts = event.timeStamp.coerceIn(startOfDay, now)
                        @Suppress("DEPRECATION")
                        when (event.eventType) {
                            UsageEvents.Event.ACTIVITY_RESUMED,
                            UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                                activeStarts.putIfAbsent(pkg, ts)
                            }
                            UsageEvents.Event.ACTIVITY_PAUSED,
                            UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                                val start = activeStarts.remove(pkg) ?: continue
                                if (ts > start) {
                                    accumulateInterval(start, ts, startOfDay, pkg, perAppMillis, hourlyBuckets)
                                }
                            }
                            UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                            UsageEvents.Event.KEYGUARD_SHOWN -> {
                                activeStarts.forEach { (activePkg, start) ->
                                    if (ts > start) {
                                        accumulateInterval(start, ts, startOfDay, activePkg, perAppMillis, hourlyBuckets)
                                    }
                                }
                                activeStarts.clear()
                            }
                        }
                    }

                    // Close any currently foreground session up to now (capped reasonably to avoid ghost sessions)
                    activeStarts.forEach { (activePkg, start) ->
                        val duration = (now - start).coerceAtMost(MAX_OPEN_SESSION_MS)
                        if (duration > 0L) {
                            accumulateInterval(start, start + duration, startOfDay, activePkg, perAppMillis, hourlyBuckets)
                        }
                    }
                    perAppMillis.isNotEmpty()
                } else {
                    false
                }
            }.getOrDefault(false)

            if (!eventsParsed) {
                // Fallback to daily stats if event stream was empty on this ROM
                runCatching {
                    val statsList = usageStatsManager.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY,
                        startOfDay,
                        now,
                    ).orEmpty()
                    statsList.forEach { stat ->
                        val pkg = stat.packageName ?: return@forEach
                        if (isIgnoredPackage(pkg)) return@forEach
                        val fg = stat.totalTimeInForeground
                        if (fg > 0L && stat.lastTimeUsed >= startOfDay) {
                            perAppMillis[pkg] = maxOf(perAppMillis[pkg] ?: 0L, fg)
                        }
                    }
                }
            }

            val totalMillis = perAppMillis.values.sum()
            val appsByPackage = installedApps.associateBy { it.packageName }
            val topEntries = perAppMillis.entries
                .filter { it.value >= 1_000L }
                .sortedByDescending { it.value }
                .take(8)
                .map { (pkg, duration) ->
                    val matchedApp = appsByPackage[pkg]
                    val resolvedLabel = matchedApp?.label ?: resolveAppLabel(pkg)
                    val fraction = if (totalMillis > 0L) {
                        (duration.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    AppUsageEntry(
                        packageName = pkg,
                        label = resolvedLabel,
                        durationMillis = duration,
                        shareFraction = fraction,
                        launchApp = matchedApp,
                    )
                }

            WellbeingUiState.Ready(
                WellbeingSnapshot(
                    totalScreenTimeMillis = totalMillis,
                    hourlyUsageMillis = hourlyBuckets.toList(),
                    topApps = topEntries,
                    updatedAtMillis = now,
                )
            )
        }

    /**
     * Scores installed apps locally using UsageStatsManager foreground events weighted by
     * current time-of-day bucket (hour ±1–2h), weekday vs. weekend, and recency over the last 14 days.
     */
    suspend fun computePredictiveAppScores(
        installedApps: List<LauncherApp>,
        nowMillis: Long = System.currentTimeMillis(),
    ): Map<String, Float> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess() || installedApps.isEmpty()) return@withContext emptyMap()
        val usageStatsManager =
            appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext emptyMap()

        val validPackages = installedApps.mapTo(mutableSetOf()) { it.packageName }
        val startWindow = nowMillis - PREDICTIVE_WINDOW_MS
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
        val currentIsWeekend = isWeekendDay(nowCal.get(Calendar.DAY_OF_WEEK))
        val eventCal = Calendar.getInstance()
        val scores = HashMap<String, Float>()

        runCatching {
            val events = usageStatsManager.queryEvents(startWindow, nowMillis)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg !in validPackages || isIgnoredPackage(pkg)) continue
                @Suppress("DEPRECATION")
                val isForegroundLaunch = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (!isForegroundLaunch) continue

                eventCal.timeInMillis = event.timeStamp
                val weight = scoreForegroundLaunchEvent(
                    eventHour = eventCal.get(Calendar.HOUR_OF_DAY),
                    eventIsWeekend = isWeekendDay(eventCal.get(Calendar.DAY_OF_WEEK)),
                    ageMillis = (nowMillis - event.timeStamp).coerceAtLeast(0L),
                    currentHour = currentHour,
                    currentIsWeekend = currentIsWeekend,
                )
                scores[pkg] = (scores[pkg] ?: 0f) + weight
            }
        }
        scores
    }

    private fun accumulateInterval(
        startMillis: Long,
        endMillis: Long,
        startOfDayMillis: Long,
        pkg: String,
        perAppMillis: MutableMap<String, Long>,
        hourlyBuckets: LongArray,
    ) {
        val total = endMillis - startMillis
        if (total <= 0L) return
        perAppMillis[pkg] = (perAppMillis[pkg] ?: 0L) + total

        var cursor = startMillis
        val oneHourMs = 3_600_000L
        while (cursor < endMillis) {
            val offsetFromMidnight = (cursor - startOfDayMillis).coerceAtLeast(0L)
            val hour = (offsetFromMidnight / oneHourMs).toInt().coerceIn(0, 23)
            val nextHourBoundary = startOfDayMillis + (hour + 1) * oneHourMs
            val sliceEnd = min(endMillis, nextHourBoundary)
            val slice = (sliceEnd - cursor).coerceAtLeast(0L)
            hourlyBuckets[hour] += slice
            if (sliceEnd <= cursor) break
            cursor = sliceEnd
        }
    }

    private fun isIgnoredPackage(pkg: String): Boolean {
        return pkg == appContext.packageName ||
            pkg == "com.android.systemui" ||
            pkg == "android"
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString().ifBlank { packageName }
        }.getOrElse {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    companion object {
        private const val MAX_OPEN_SESSION_MS = 2 * 60 * 60 * 1000L
        private const val PREDICTIVE_WINDOW_MS = 14L * 24L * 60L * 60L * 1000L
    }
}

internal fun isWeekendDay(dayOfWeek: Int): Boolean =
    dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

internal fun scoreForegroundLaunchEvent(
    eventHour: Int,
    eventIsWeekend: Boolean,
    ageMillis: Long,
    currentHour: Int,
    currentIsWeekend: Boolean,
): Float {
    val rawDiff = kotlin.math.abs(eventHour - currentHour)
    val circularHourDiff = min(rawDiff, 24 - rawDiff)
    val hourWeight = when {
        circularHourDiff <= 1 -> 3.0f
        circularHourDiff == 2 -> 1.8f
        else -> 0.55f
    }
    val dayTypeMultiplier = if (eventIsWeekend == currentIsWeekend) 1.35f else 0.85f
    val recencyBoost = when {
        ageMillis <= 24L * 60L * 60L * 1000L -> 1.5f
        ageMillis <= 7L * 24L * 60L * 60L * 1000L -> 0.7f
        else -> 0.25f
    }
    return hourWeight * dayTypeMultiplier + recencyBoost
}

fun formatUsageDuration(durationMillis: Long): String {
    val totalMinutes = (durationMillis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        durationMillis < 60_000L && durationMillis > 0L -> "<1m"
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "${minutes}m"
    }
}
