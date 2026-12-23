package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class AppRepository(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val selfPackage = appContext.packageName

    @Volatile
    private var cachedApps: List<LauncherApp> = emptyList()

    private val shortcutsCache = ConcurrentHashMap<String, AppShortcutsState>()
    private var launcherAppsCallback: LauncherApps.Callback? = null

    fun getCachedApps(): List<LauncherApp> = cachedApps

    fun getCachedShortcuts(packageName: String): AppShortcutsState? = shortcutsCache[packageName]

    fun clearShortcutsCache() {
        shortcutsCache.clear()
    }

    fun registerLauncherAppsCallback(onPackagesOrShortcutsChanged: () -> Unit) {
        if (launcherAppsCallback != null) return
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                shortcutsCache.remove(packageName)
                onPackagesOrShortcutsChanged()
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                shortcutsCache.remove(packageName)
                onPackagesOrShortcutsChanged()
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                shortcutsCache.remove(packageName)
                onPackagesOrShortcutsChanged()
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) {
                packageNames.forEach { shortcutsCache.remove(it) }
                onPackagesOrShortcutsChanged()
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) {
                packageNames.forEach { shortcutsCache.remove(it) }
                onPackagesOrShortcutsChanged()
            }

            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: MutableList<ShortcutInfo>,
                user: UserHandle,
            ) {
                shortcutsCache.remove(packageName)
            }
        }
        try {
            launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
            launcherAppsCallback = callback
        } catch (_: SecurityException) {
            launcherAppsCallback = null
        } catch (_: IllegalStateException) {
            launcherAppsCallback = null
        } catch (_: Exception) {
            launcherAppsCallback = null
        }
    }

    fun unregisterLauncherAppsCallback() {
        val cb = launcherAppsCallback ?: return
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return
        try {
            launcherApps.unregisterCallback(cb)
        } catch (_: SecurityException) {
            // Safe ignore
        } catch (_: IllegalStateException) {
            // Safe ignore
        } catch (_: Exception) {
            // Safe ignore
        }
        launcherAppsCallback = null
    }

    suspend fun loadLaunchableApps(forceRefresh: Boolean = false): List<LauncherApp> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh && cachedApps.isNotEmpty()) {
                return@withContext cachedApps
            }
            if (forceRefresh) {
                shortcutsCache.clear()
            }

            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(mainIntent, 0)
            }

            val intentHints = queryIntentHints()
            val seenPackages = mutableSetOf<String>()
            val apps = resolveInfos
                .mapNotNull { info ->
                    val activityInfo = info.activityInfo ?: return@mapNotNull null
                    val pkg = activityInfo.packageName ?: return@mapNotNull null
                    if (pkg == selfPackage || !seenPackages.add(pkg)) return@mapNotNull null

                    val label = info.loadLabel(packageManager)?.toString()?.trim()
                        ?.ifBlank { pkg } ?: pkg

                    val pkgInfo = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            packageManager.getPackageInfo(
                                pkg,
                                PackageManager.PackageInfoFlags.of(0L),
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            packageManager.getPackageInfo(pkg, 0)
                        }
                    }.getOrNull()

                    val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: "—"
                    val appInfo = activityInfo.applicationInfo
                    val flags = appInfo?.flags ?: 0
                    val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val androidCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
                    } else {
                        -1
                    }
                    val category = AppCategorizer.classify(
                        packageName = pkg,
                        label = label,
                        isSystemApp = isSystem,
                        androidCategory = androidCategory,
                        intentHints = intentHints,
                    )

                    LauncherApp(
                        label = label,
                        packageName = pkg,
                        className = activityInfo.name ?: "",
                        versionName = versionName,
                        isSystemApp = isSystem,
                        category = category,
                    )
                }
                .sortedWith(
                    compareBy<LauncherApp> { it.firstLetter == "#" }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                )

            cachedApps = apps
            apps
        }

    private fun queryIntentHints(): AppIntentHints {
        fun queryPackages(intent: Intent): Set<String> {
            val matches = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrDefault(emptyList())
            return matches.mapNotNull { it.activityInfo?.packageName?.lowercase() }.toSet()
        }

        val socialPackages = queryPackages(Intent(Intent.ACTION_DIAL)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS))

        val mediaPackages = queryPackages(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY))

        val productivityPackages = queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)) +
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR))

        val travelPackages = queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS)) +
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_WEATHER))
            } else {
                emptySet()
            }

        val browserPackages = queryPackages(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
        )
        val filesPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            queryPackages(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_FILES))
        } else {
            emptySet()
        }
        val utilityPackages = browserPackages + filesPackages

        return AppIntentHints(
            socialPackages = socialPackages,
            mediaPackages = mediaPackages,
            productivityPackages = productivityPackages,
            travelPackages = travelPackages,
            utilityPackages = utilityPackages,
        )
    }

    fun selectDefaultPinnedPackages(apps: List<LauncherApp>): List<String> {
        val preferredKeywords = listOf(
            listOf("dialer", "phone", "telecom"),
            listOf("messaging", "messages", "mms", "sms"),
            listOf("camera"),
            listOf("chrome", "browser", "webview", "firefox"),
            listOf("photos", "gallery"),
            listOf("settings"),
            listOf("deskclock", "clock", "alarm"),
            listOf("calendar"),
        )

        val selected = mutableListOf<String>()
        for (keywords in preferredKeywords) {
            if (selected.size >= MAX_PINNED_HOME_APPS) break
            val match = apps.firstOrNull { app ->
                app.packageName !in selected &&
                    keywords.any { kw ->
                        app.packageName.contains(kw, ignoreCase = true) ||
                            app.label.contains(kw, ignoreCase = true)
                    }
            }
            if (match != null) {
                selected.add(match.packageName)
            }
        }

        if (selected.size < MAX_PINNED_HOME_APPS) {
            apps.forEach { app ->
                if (selected.size >= MAX_PINNED_HOME_APPS) return@forEach
                if (app.packageName !in selected) {
                    selected.add(app.packageName)
                }
            }
        }
        return selected
    }

    fun launchApp(app: LauncherApp): Boolean {
        val directIntent = if (app.className.isNotBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.className)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
        } else {
            null
        }

        if (directIntent != null) {
            val started = runCatching {
                appContext.startActivity(directIntent)
                true
            }.getOrDefault(false)
            if (started) return true
        }

        val fallback = packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        } ?: return false

        return runCatching {
            appContext.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    fun hasShortcutHostPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return false
        return try {
            launcherApps.hasShortcutHostPermission()
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun getAppShortcuts(packageName: String): AppShortcutsState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return AppShortcutsState.Empty
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return AppShortcutsState.Empty

        val hasPermission = try {
            launcherApps.hasShortcutHostPermission()
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        } catch (_: Exception) {
            false
        }
        if (!hasPermission) {
            // Do not cache unauthorized state so granting Default Home takes effect immediately
            return AppShortcutsState.DefaultHomeRequired
        }

        shortcutsCache[packageName]?.let { return it }

        val fullFlags = LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED

        val infos: List<ShortcutInfo> = try {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(fullFlags)
            }
            launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
        } catch (_: SecurityException) {
            try {
                val manifestOnly = LauncherApps.ShortcutQuery().apply {
                    setPackage(packageName)
                    setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
                }
                launcherApps.getShortcuts(manifestOnly, Process.myUserHandle()).orEmpty()
            } catch (_: SecurityException) {
                return AppShortcutsState.DefaultHomeRequired
            } catch (_: IllegalStateException) {
                return AppShortcutsState.Empty
            } catch (_: Exception) {
                return AppShortcutsState.Empty
            }
        } catch (_: IllegalStateException) {
            return AppShortcutsState.Empty
        } catch (_: Exception) {
            return AppShortcutsState.Empty
        }

        val densityDpi = appContext.resources.displayMetrics.densityDpi
        val result = infos
            .filter { it.isEnabled }
            .sortedWith(
                compareByDescending<ShortcutInfo> { it.isDeclaredInManifest }
                    .thenBy { it.rank }
            )
            .mapNotNull { info ->
                val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val iconBitmap = try {
                    launcherApps.getShortcutIconDrawable(info, densityDpi)?.let { drawable ->
                        AppIconRepository.drawableToBitmap(drawable, sizePx = 96, fillBackground = false)
                            ?.asImageBitmap()
                    }
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalStateException) {
                    null
                } catch (_: Exception) {
                    null
                }
                AppShortcutItem(
                    id = info.id,
                    label = label,
                    isStatic = info.isDeclaredInManifest,
                    shortcutInfo = info,
                    icon = iconBitmap,
                )
            }
            .distinctBy { it.label.lowercase() }
            .take(5)

        val state = if (result.isEmpty()) AppShortcutsState.Empty else AppShortcutsState.Loaded(result)
        shortcutsCache[packageName] = state
        return state
    }

    fun launchShortcut(shortcut: ShortcutInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return false
        val hasPermission = try {
            launcherApps.hasShortcutHostPermission()
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        } catch (_: Exception) {
            false
        }
        if (!hasPermission) return false

        return try {
            launcherApps.startShortcut(shortcut, null, null)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun shareApp(app: LauncherApp) {
        val shareText = "${app.label}\nhttps://play.google.com/store/apps/details?id=${app.packageName}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, app.label)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, app.label).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(chooser) }
    }

    fun uninstallApp(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openDefaultHomeSettings() {
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            appContext.startActivity(homeSettings)
            true
        }.getOrDefault(false)

        if (!opened) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(fallback) }
        }
    }

    fun openClock(): Boolean {
        val preferredPackages = listOf(
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.miui.clock",
            "com.coloros.alarmclock",
            "com.asus.deskclock",
            "com.htc.android.worldclock",
        )
        val apps = cachedApps
        val clockApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("clock", ignoreCase = true) ||
                it.label.equals("Clock", ignoreCase = true))
        } ?: apps.firstOrNull {
            it.packageName.contains("deskclock", ignoreCase = true) ||
                it.label.equals("Clock", ignoreCase = true)
        }
        if (clockApp != null && launchApp(clockApp)) {
            return true
        }

        val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(showAlarms)
            true
        }.getOrDefault(false)
    }

    fun openCalendar(): Boolean {
        val preferredPackages = listOf(
            "com.google.android.calendar",
            "com.android.calendar",
            "com.samsung.android.calendar",
            "com.oneplus.calendar",
            "com.miui.calendar",
        )
        val apps = cachedApps
        val calendarApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("calendar", ignoreCase = true) ||
                it.label.equals("Calendar", ignoreCase = true))
        }

        val selectorIntent = runCatching {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
        if (selectorIntent != null) {
            val opened = runCatching {
                appContext.startActivity(selectorIntent)
                true
            }.getOrDefault(false)
            if (opened) return true
        }

        val calendarUri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(System.currentTimeMillis().toString())
            .build()
        val viewIntent = Intent(Intent.ACTION_VIEW, calendarUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedView = runCatching {
            appContext.startActivity(viewIntent)
            true
        }.getOrDefault(false)
        if (openedView) return true

        val fallbackApp = calendarApp ?: apps.firstOrNull {
            it.packageName.contains("calendar", ignoreCase = true) ||
                it.label.contains("calendar", ignoreCase = true)
        }
        return fallbackApp != null && launchApp(fallbackApp)
    }

    fun openWeather(city: String = ""): Boolean {
        val preferredPackages = listOf(
            "com.nothing.weather",
            "com.google.android.apps.weather",
            "com.sec.android.daemonapp",
            "com.miui.weather2",
            "net.oneplus.weather",
            "com.coloros.weather2",
            "com.weather.Weather",
        )
        val apps = cachedApps
        val weatherApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("weather", ignoreCase = true) ||
                it.label.contains("weather", ignoreCase = true))
        } ?: apps.firstOrNull {
            it.packageName.contains("weather", ignoreCase = true) ||
                it.label.contains("weather", ignoreCase = true)
        }
        if (weatherApp != null) {
            val opened = try {
                launchApp(weatherApp)
            } catch (_: Exception) {
                false
            }
            if (opened) return true
        }

        // Also probe preferred packages directly in case cachedApps hasn't loaded yet
        for (pkg in preferredPackages) {
            val opened = try {
                val launchIntent = appContext.packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    appContext.startActivity(launchIntent)
                    true
                } else {
                    false
                }
            } catch (_: Exception) {
                false
            }
            if (opened) return true
        }

        val selectorOpened = try {
            val selectorIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_WEATHER).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(selectorIntent)
            true
        } catch (_: Exception) {
            false
        }
        if (selectorOpened) return true

        val cleanCity = city.trim()
        val query = if (cleanCity.isNotEmpty()) "weather $cleanCity" else "weather"
        val webUrl = "https://www.google.com/search?q=${Uri.encode(query)}"
        return try {
            val webWeather = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(webWeather)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openPhone(): Boolean {
        val preferredPackages = listOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.oneplus.dialer",
        )
        val apps = cachedApps
        val phoneApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("dialer", ignoreCase = true) ||
                it.label.equals("Phone", ignoreCase = true))
        }
        if (phoneApp != null && launchApp(phoneApp)) return true

        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(dialIntent)
            true
        }.getOrDefault(false)
    }

    fun openMessages(): Boolean {
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(appContext) }.getOrNull()
        if (!defaultSmsPkg.isNullOrBlank()) {
            val launch = packageManager.getLaunchIntentForPackage(defaultSmsPkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            if (launch != null && runCatching { appContext.startActivity(launch) }.isSuccess) {
                return true
            }
        }

        val selectorIntent = runCatching {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
        if (selectorIntent != null && runCatching { appContext.startActivity(selectorIntent) }.isSuccess) {
            return true
        }

        val preferredPackages = listOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.oneplus.mms",
        )
        val apps = cachedApps
        val msgApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("messaging", ignoreCase = true) ||
                it.packageName.contains("mms", ignoreCase = true) ||
                it.label.equals("Messages", ignoreCase = true))
        }
        if (msgApp != null && launchApp(msgApp)) return true

        val smsIntent = Intent(Intent.ACTION_VIEW, Uri.parse("sms:")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(smsIntent)
            true
        }.getOrDefault(false)
    }

    fun openCamera(): Boolean {
        val preferredPackages = listOf(
            "com.google.android.GoogleCamera",
            "com.android.camera2",
            "com.android.camera",
            "com.sec.android.app.camera",
            "com.oneplus.camera",
            "com.oppo.camera",
            "com.motorola.camera3",
        )
        val apps = cachedApps
        val cameraApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.isSystemApp && (it.packageName.contains("camera", ignoreCase = true) ||
                it.label.equals("Camera", ignoreCase = true))
        }
        if (cameraApp != null && launchApp(cameraApp)) return true

        val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(cameraIntent)
            true
        }.getOrDefault(false)
    }

    fun openFiles(): Boolean {
        val preferredPackages = listOf(
            "com.google.android.apps.nbu.files",
            "com.google.android.documentsui",
            "com.android.documentsui",
            "com.sec.android.app.myfiles",
            "com.oneplus.filemanager",
            "com.coloros.filemanager",
            "com.mi.android.globalFileexplorer",
        )
        val apps = cachedApps
        val filesApp = preferredPackages.firstNotNullOfOrNull { pkg ->
            apps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        } ?: apps.firstOrNull {
            it.packageName.contains("filemanager", ignoreCase = true) ||
                it.packageName.contains("fileexplorer", ignoreCase = true) ||
                it.label.equals("Files", ignoreCase = true) ||
                it.label.equals("My Files", ignoreCase = true)
        }
        if (filesApp != null && launchApp(filesApp)) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val selectorIntent = runCatching {
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (selectorIntent != null && runCatching { appContext.startActivity(selectorIntent) }.isSuccess) {
                return true
            }
        }

        val browseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                Uri.parse("content://com.android.externalstorage.documents/root/primary"),
                "vnd.android.document/directory",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(browseIntent)
            true
        }.getOrDefault(false)
    }

    companion object {
        const val MAX_PINNED_HOME_APPS = 6
    }
}
