package com.example.ui

import android.app.AlarmManager
import android.app.Application
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AgendaItem
import com.example.data.AlarmSnapshot
import com.example.data.AmbientCardType
import com.example.data.AppCategory
import com.example.data.AppIconRepository
import com.example.data.AppRepository
import com.example.data.AppShortcutItem
import com.example.data.AppShortcutsState
import com.example.data.BatterySnapshot
import com.example.data.CalendarSearchItem
import com.example.data.ContactSearchItem
import com.example.data.FileSearchItem
import com.example.data.FolioNotificationListener
import com.example.data.FolioWidgetType
import com.example.data.GeminiRepository
import com.example.data.GeminiUiState
import com.example.data.LauncherApp
import com.example.data.LauncherPreferences
import com.example.data.LauncherSettings
import com.example.data.MediaPlaybackUiState
import com.example.data.NotificationSearchItem
import com.example.data.SearchScope
import com.example.data.SmsSearchItem
import com.example.data.ThemeMode
import com.example.data.UniversalSearchPermissions
import com.example.data.UniversalSearchRepository
import com.example.data.UniversalSearchResults
import com.example.data.UsageStatsRepository
import com.example.data.WeatherRepository
import com.example.data.WeatherUiState
import com.example.data.WidgetPlacementConfig
import com.example.data.WidgetSize
import com.example.data.defaultWidgetConfigs
import com.example.data.formatUsageDuration
import com.example.data.WebSearchEngine
import com.example.data.WellbeingUiState
import com.example.data.WidgetSearchItem
import com.example.data.filterAndSortAppsByDisplayLabel
import com.example.data.resolveTopPredictiveApps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val TAG = "LauncherViewModel"

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = LauncherPreferences(application)
    private val appRepository = AppRepository(application)
    private val appIconRepository = AppIconRepository(application)
    private val weatherRepository = WeatherRepository(application)
    private val geminiRepository = GeminiRepository()
    private val universalSearchRepository = UniversalSearchRepository(application)
    private val usageStatsRepository = UsageStatsRepository(application)

    private val _settings = MutableStateFlow(preferences.getSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private val _categoryOverrides = MutableStateFlow(preferences.getCategoryOverrides())

    private val _allApps = MutableStateFlow<List<LauncherApp>>(
        applyOverrides(appRepository.getCachedApps(), _categoryOverrides.value)
    )
    val allApps: StateFlow<List<LauncherApp>> = _allApps.asStateFlow()

    private val _pinnedPackages = MutableStateFlow(preferences.getPinnedPackages())
    val pinnedPackages: StateFlow<List<String>> = _pinnedPackages.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isAppsLoading = MutableStateFlow(_allApps.value.isEmpty())
    val isAppsLoading: StateFlow<Boolean> = _isAppsLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<AppCategory?>(null)
    val selectedCategory: StateFlow<AppCategory?> = _selectedCategory.asStateFlow()

    private val _currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
    val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(
        preferences.getCachedWeather()?.let { WeatherUiState.Ready(it) } ?: WeatherUiState.Idle
    )
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _activeAmbientCard = MutableStateFlow(AmbientCardType.WEATHER)
    val activeAmbientCard: StateFlow<AmbientCardType> = _activeAmbientCard.asStateFlow()

    private val _batterySnapshot = MutableStateFlow(fetchBatterySnapshot())
    val batterySnapshot: StateFlow<BatterySnapshot> = _batterySnapshot.asStateFlow()

    private val _alarmSnapshot = MutableStateFlow(fetchAlarmSnapshot())
    val alarmSnapshot: StateFlow<AlarmSnapshot> = _alarmSnapshot.asStateFlow()

    private val _todayAgenda = MutableStateFlow<List<AgendaItem>>(emptyList())
    val todayAgenda: StateFlow<List<AgendaItem>> = _todayAgenda.asStateFlow()

    private val _upcomingAgenda = MutableStateFlow<List<AgendaItem>>(emptyList())
    val upcomingAgenda: StateFlow<List<AgendaItem>> = _upcomingAgenda.asStateFlow()

    private val initialCal = Calendar.getInstance()
    private val _displayedYearMonth = MutableStateFlow(
        initialCal.get(Calendar.YEAR) to initialCal.get(Calendar.MONTH)
    )
    val displayedYearMonth: StateFlow<Pair<Int, Int>> = _displayedYearMonth.asStateFlow()

    private val _monthlyAgenda = MutableStateFlow<List<AgendaItem>>(emptyList())
    val monthlyAgenda: StateFlow<List<AgendaItem>> = _monthlyAgenda.asStateFlow()

    private val _scratchpadNote = MutableStateFlow(preferences.getScratchpadNote())
    val scratchpadNote: StateFlow<String> = _scratchpadNote.asStateFlow()

    private val _widgetConfigs = MutableStateFlow(preferences.getWidgetConfigs())
    val widgetConfigs: StateFlow<List<WidgetPlacementConfig>> = _widgetConfigs.asStateFlow()

    private val _wellbeingState = MutableStateFlow<WellbeingUiState>(
        if (usageStatsRepository.hasUsageAccess()) WellbeingUiState.Loading
        else WellbeingUiState.PermissionRequired
    )
    val wellbeingState: StateFlow<WellbeingUiState> = _wellbeingState.asStateFlow()

    private val _appTimeLimits = MutableStateFlow(preferences.getAppTimeLimits())
    val appTimeLimits: StateFlow<Map<String, Int>> = _appTimeLimits.asStateFlow()

    private val _predictiveScores = MutableStateFlow<Map<String, Float>>(emptyMap())
    val predictiveScores: StateFlow<Map<String, Float>> = _predictiveScores.asStateFlow()

    private val _pendingLimitOverride = MutableStateFlow<AppLimitOverrideRequest?>(null)
    val pendingLimitOverride: StateFlow<AppLimitOverrideRequest?> = _pendingLimitOverride.asStateFlow()

    private val _geminiState = MutableStateFlow<GeminiUiState>(GeminiUiState.Idle)
    val geminiState: StateFlow<GeminiUiState> = _geminiState.asStateFlow()

    private val _selectedAppShortcuts = MutableStateFlow<AppShortcutsState>(AppShortcutsState.Empty)
    val selectedAppShortcuts: StateFlow<AppShortcutsState> = _selectedAppShortcuts.asStateFlow()

    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _searchScope = MutableStateFlow(SearchScope.ALL)
    val searchScope: StateFlow<SearchScope> = _searchScope.asStateFlow()

    private val _searchPermissions = MutableStateFlow(
        universalSearchRepository.readPermissions()
    )
    val searchPermissions: StateFlow<UniversalSearchPermissions> = _searchPermissions.asStateFlow()

    val hasCalendarPermission: StateFlow<Boolean> = _searchPermissions.map { it.hasCalendar }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = universalSearchRepository.hasCalendarPermission(),
    )

    private val _universalResults = MutableStateFlow(UniversalSearchResults())
    val universalResults: StateFlow<UniversalSearchResults> = _universalResults.asStateFlow()

    private val _isUniversalSearching = MutableStateFlow(false)
    val isUniversalSearching: StateFlow<Boolean> = _isUniversalSearching.asStateFlow()

    private val _mastheadGreeting = MutableStateFlow<String?>(null)
    val mastheadGreeting: StateFlow<String?> = _mastheadGreeting.asStateFlow()

    private val _audioMusicActive = MutableStateFlow(audioManager?.isMusicActive == true)
    private val _notificationAccessEnabled = MutableStateFlow(FolioNotificationListener.isEnabled(application))

    val mediaState: StateFlow<MediaPlaybackUiState> = combine(
        FolioNotificationListener.nowPlaying,
        _audioMusicActive,
        _notificationAccessEnabled,
    ) { nowPlaying, audioActive, hasNotifAccess ->
        when {
            nowPlaying != null && (nowPlaying.title.isNotBlank() || nowPlaying.appLabel.isNotBlank()) -> {
                MediaPlaybackUiState.Active(
                    title = nowPlaying.title.ifBlank { nowPlaying.appLabel },
                    artist = nowPlaying.artist,
                    packageName = nowPlaying.packageName,
                    appLabel = nowPlaying.appLabel,
                    isPlaying = nowPlaying.isPlaying,
                )
            }
            audioActive -> MediaPlaybackUiState.AudioActiveUnknown
            else -> MediaPlaybackUiState.Idle(hasNotificationAccess = hasNotifAccess)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MediaPlaybackUiState.Idle(
            hasNotificationAccess = FolioNotificationListener.isEnabled(application)
        ),
    )

    val dotMatrixIcons: StateFlow<Map<String, ImageBitmap>> = appIconRepository.dotMatrixIcons

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var geminiJob: Job? = null
    private var greetingJob: Job? = null
    private var lastGreetingKey: String? = null
    private var weatherJob: Job? = null
    private var shortcutJob: Job? = null
    private var dotMatrixJob: Job? = null
    private var universalSearchJob: Job? = null
    private var fileIndexJob: Job? = null
    private var wellbeingJob: Job? = null
    private var activeIsDark: Boolean = false

    val pinnedApps: StateFlow<List<LauncherApp>> = combine(
        _allApps,
        _pinnedPackages,
    ) { apps, pinned ->
        val byPackage = apps.associateBy { it.packageName }
        pinned.mapNotNull { byPackage[it] }.take(AppRepository.MAX_PINNED_HOME_APPS)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
    )

    val availableCategories: StateFlow<List<AppCategory>> = _allApps
        .map { apps ->
            val present = apps.mapTo(mutableSetOf()) { it.category }
            AppCategory.entries.filter { it in present }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val predictiveSuggestions: StateFlow<List<LauncherApp>> = combine(
        _allApps,
        _predictiveScores,
        _pinnedPackages,
        _wellbeingState,
    ) { apps, scores, pinned, wellbeing ->
        val mostUsed = (wellbeing as? WellbeingUiState.Ready)?.snapshot?.topApps?.map { it.packageName }.orEmpty()
        resolveTopPredictiveApps(
            installedApps = apps,
            scores = scores,
            pinnedPackages = pinned,
            mostUsedPackages = mostUsed,
            limit = 4,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val filteredApps: StateFlow<List<LauncherApp>> = combine(
        _allApps,
        _searchQuery,
        _selectedCategory,
        _searchScope,
    ) { apps, query, category, scope ->
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            if (scope != SearchScope.ALL && scope != SearchScope.APPS) {
                emptyList()
            } else {
                // Strict displayLabel-only search predicate (never packageName, componentName, category, or URL)
                filterAndSortAppsByDisplayLabel(apps, trimmed)
            }
        } else if (category != null) {
            apps.filter { it.category == category }
        } else {
            apps
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    init {
        appRepository.registerLauncherAppsCallback {
            loadApps(forceRefresh = true)
        }
        viewModelScope.launch {
            appIconRepository.purgeLegacyDiskCache()
        }
        // Keep active notification search results fresh while the user is searching
        viewModelScope.launch {
            FolioNotificationListener.notifications.collect {
                val query = _searchQuery.value.trim()
                val scope = _searchScope.value
                if (query.isNotEmpty() && (scope == SearchScope.ALL || scope == SearchScope.NOTIFICATIONS)) {
                    scheduleUniversalSearch(query, scope, debounceMs = 120L)
                }
            }
        }
        refreshSearchPermissions()
        refreshFileIndexIfNeeded(force = false)
        refreshMediaStatus()
        refreshAmbientData()
        loadApps(forceRefresh = false)
        loadWeatherIfNeeded(forceRefresh = false)
        refreshMastheadGreeting(forceRefresh = false)
        loadWellbeingData()
    }

    override fun onCleared() {
        super.onCleared()
        appRepository.unregisterLauncherAppsCallback()
    }

    private fun applyOverrides(
        apps: List<LauncherApp>,
        overrides: Map<String, AppCategory>,
    ): List<LauncherApp> {
        if (overrides.isEmpty()) return apps
        return apps.map { app ->
            val override = overrides[app.packageName]
            if (override != null) {
                app.copy(category = override, isCustomCategory = true)
            } else {
                app
            }
        }
    }

    fun onTimeTick() {
        _currentTimeMillis.value = System.currentTimeMillis()
        refreshMediaStatus()
        refreshAmbientData()
        refreshMastheadGreeting(forceRefresh = false)
    }

    /**
     * Lightweight resume refresh that keeps cached UI rendered immediately
     * and dispatches system queries off the main thread to avoid return-to-home jank.
     */
    fun onResumeRefresh() {
        _currentTimeMillis.value = System.currentTimeMillis()
        refreshMastheadGreeting(forceRefresh = false)
        loadWeatherIfNeeded(forceRefresh = false)
        refreshFileIndexIfNeeded(force = false)
        viewModelScope.launch {
            val (musicActive, notifAccess) = withContext(Dispatchers.IO) {
                (audioManager?.isMusicActive == true) to FolioNotificationListener.isEnabled(getApplication())
            }
            _audioMusicActive.value = musicActive
            _notificationAccessEnabled.value = notifAccess

            val (battery, alarm) = withContext(Dispatchers.IO) {
                fetchBatterySnapshot() to fetchAlarmSnapshot()
            }
            _batterySnapshot.value = battery
            _alarmSnapshot.value = alarm

            val previousPerms = _searchPermissions.value
            val updatedPerms = withContext(Dispatchers.IO) {
                universalSearchRepository.readPermissions()
            }
            _searchPermissions.value = updatedPerms
            if (updatedPerms.hasAllFilesAccess && !previousPerms.hasAllFilesAccess) {
                refreshFileIndexIfNeeded(force = true)
            }
            if (updatedPerms.hasCalendar) {
                loadTodayAgenda()
            }
            loadWellbeingData()
            val trimmed = _searchQuery.value.trim()
            if (updatedPerms != previousPerms && trimmed.isNotEmpty()) {
                scheduleUniversalSearch(trimmed, _searchScope.value, debounceMs = 0L)
            }
        }
    }

    fun loadApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            if (_allApps.value.isEmpty()) {
                _isAppsLoading.value = true
            }
            val rawApps = appRepository.loadLaunchableApps(forceRefresh = forceRefresh)
            val previousPackages = _allApps.value.mapTo(mutableSetOf()) { it.packageName }
            val apps = applyOverrides(rawApps, _categoryOverrides.value)
            _allApps.value = apps
            _isAppsLoading.value = false

            val installedSet = apps.mapTo(mutableSetOf()) { it.packageName }
            if (forceRefresh) {
                previousPackages.forEach { pkg ->
                    if (pkg !in installedSet) appIconRepository.clearPackage(pkg)
                }
            }

            if (!preferences.hasPinnedBeenInitialized() && apps.isNotEmpty()) {
                val defaults = appRepository.selectDefaultPinnedPackages(apps)
                _pinnedPackages.value = defaults
                preferences.savePinnedPackages(defaults)
            } else {
                // Prune uninstalled packages cleanly without reordering user pins
                val pruned = _pinnedPackages.value.filter { it in installedSet }
                if (pruned.size != _pinnedPackages.value.size) {
                    _pinnedPackages.value = pruned
                    preferences.savePinnedPackages(pruned)
                }
            }
            refreshDotMatrixIconsIfEnabled(apps)
        }
    }

    fun refreshAll() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _currentTimeMillis.value = System.currentTimeMillis()
            refreshAmbientData()
            val rawApps = appRepository.loadLaunchableApps(forceRefresh = true)
            val previousPackages = _allApps.value.mapTo(mutableSetOf()) { it.packageName }
            val apps = applyOverrides(rawApps, _categoryOverrides.value)
            _allApps.value = apps
            _isAppsLoading.value = false
            val installedSet = apps.mapTo(mutableSetOf()) { it.packageName }
            previousPackages.forEach { pkg ->
                if (pkg !in installedSet) appIconRepository.clearPackage(pkg)
            }
            refreshDotMatrixIconsIfEnabled(apps)
            loadWeatherIfNeeded(forceRefresh = true)
            kotlinx.coroutines.delay(450L)
            _isRefreshing.value = false
        }
    }

    fun shouldRequestLocationPermission(): Boolean {
        val context = getApplication<Application>()
        val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return !hasCoarse && !preferences.hasRequestedLocationPermission()
    }

    fun markLocationPermissionRequested() {
        preferences.markLocationPermissionRequested()
    }

    fun onLocationPermissionResult(granted: Boolean) {
        preferences.markLocationPermissionRequested()
        if (granted) {
            loadWeatherIfNeeded(forceRefresh = true)
        }
    }

    fun loadWeatherIfNeeded(forceRefresh: Boolean = false) {
        val cached = preferences.getCachedWeather()
        val now = System.currentTimeMillis()
        val isFresh = cached != null && (now - cached.updatedAtMillis) < WeatherRepository.CACHE_TTL_MS

        if (!forceRefresh && isFresh) {
            _weatherState.value = WeatherUiState.Ready(cached)
            refreshMastheadGreeting(forceRefresh = false)
            return
        }

        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading(cached = cached)
            val result = weatherRepository.fetchWeather()
            result.onSuccess { snapshot ->
                preferences.saveCachedWeather(snapshot)
                _weatherState.value = WeatherUiState.Ready(snapshot)
                refreshMastheadGreeting(forceRefresh = forceRefresh)
            }.onFailure { err ->
                _weatherState.value = WeatherUiState.Error(
                    message = err.localizedMessage ?: "Unable to fetch weather",
                    cached = cached,
                )
            }
        }
    }

    fun refreshMastheadGreeting(forceRefresh: Boolean = false) {
        val millis = _currentTimeMillis.value
        val cal = currentCalendar(millis)
        val dayOfWeek = SimpleDateFormat("EEEE", Locale.US).format(Date(millis))
        val dateLabel = SimpleDateFormat("MMMM d", Locale.US).format(Date(millis))
        val timeBucket = when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
        val snapshot = when (val w = _weatherState.value) {
            is WeatherUiState.Ready -> w.snapshot
            is WeatherUiState.Loading -> w.cached
            is WeatherUiState.Error -> w.cached
            WeatherUiState.Idle -> null
        }

        val tempBand = when {
            snapshot == null -> "unknown"
            snapshot.temperatureC <= 13.0 -> "cool"
            snapshot.temperatureC >= 32.0 -> "hot"
            snapshot.temperatureC >= 24.0 -> "warm"
            else -> "mild"
        }
        val weatherSummary = if (snapshot != null) {
            "${snapshot.condition} (${snapshot.temperatureC.roundToInt()}°C, $tempBand)"
        } else {
            "unavailable"
        }
        val weatherKey = if (snapshot != null) {
            "${snapshot.condition.lowercase(Locale.US)}_$tempBand"
        } else {
            "none"
        }
        val nextEventTitle = _todayAgenda.value.firstOrNull()?.title?.trim()?.take(40)
        val eventKey = if (!nextEventTitle.isNullOrBlank()) "ev" else "noev"
        val contextKey = "v3|$dayOfWeek|$dateLabel|$timeBucket|$weatherKey|$eventKey"

        if (!forceRefresh) {
            val cached = preferences.getCachedGreeting(contextKey)
            if (!cached.isNullOrBlank()) {
                lastGreetingKey = contextKey
                _mastheadGreeting.value = cached
                return
            }
            if (lastGreetingKey == contextKey && (greetingJob?.isActive == true || !_mastheadGreeting.value.isNullOrBlank())) {
                return
            }
        }

        if (lastGreetingKey != contextKey) {
            _mastheadGreeting.value = null
        }
        lastGreetingKey = contextKey
        greetingJob?.cancel()
        greetingJob = viewModelScope.launch {
            try {
                val crafted = geminiRepository.craftMastheadGreeting(
                    dayOfWeek = dayOfWeek,
                    dateLabel = dateLabel,
                    timeOfDay = timeBucket,
                    weatherContext = weatherSummary,
                    nextEventTitle = nextEventTitle,
                )
                if (crafted.isNotBlank()) {
                    preferences.saveCachedGreeting(contextKey, crafted)
                    _mastheadGreeting.value = crafted
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unable to craft Gemini masthead greeting", e)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            universalSearchJob?.cancel()
            _universalResults.value = UniversalSearchResults()
            _isUniversalSearching.value = false
        } else {
            scheduleUniversalSearch(trimmed, _searchScope.value, debounceMs = 140L)
        }
    }

    fun clearSearch() {
        universalSearchJob?.cancel()
        _searchQuery.value = ""
        _searchScope.value = SearchScope.ALL
        _universalResults.value = UniversalSearchResults()
        _isUniversalSearching.value = false
    }

    fun selectSearchScope(scope: SearchScope) {
        _searchScope.value = scope
        val trimmed = _searchQuery.value.trim()
        if (trimmed.isNotEmpty()) {
            scheduleUniversalSearch(trimmed, scope, debounceMs = 0L)
        }
    }

    fun refreshSearchPermissions() {
        val previous = _searchPermissions.value
        val updated = universalSearchRepository.readPermissions()
        val changed = updated != previous
        _searchPermissions.value = updated
        if (updated.hasAllFilesAccess && (!previous.hasAllFilesAccess || changed)) {
            refreshFileIndexIfNeeded(force = !previous.hasAllFilesAccess)
        }
        if (updated.hasCalendar && (!previous.hasCalendar || _todayAgenda.value.isEmpty())) {
            loadTodayAgenda()
        }
        val trimmed = _searchQuery.value.trim()
        if (changed && trimmed.isNotEmpty()) {
            scheduleUniversalSearch(trimmed, _searchScope.value, debounceMs = 0L)
        }
    }

    fun refreshFileIndexIfNeeded(force: Boolean = false) {
        if (fileIndexJob?.isActive == true && !force) return
        if (force) fileIndexJob?.cancel()
        fileIndexJob = viewModelScope.launch {
            universalSearchRepository.refreshFileIndex(force = force)
            val trimmed = _searchQuery.value.trim()
            val scope = _searchScope.value
            if (trimmed.isNotEmpty() && (scope == SearchScope.ALL || scope == SearchScope.FILES)) {
                scheduleUniversalSearch(trimmed, scope, debounceMs = 0L)
            }
        }
    }

    fun openAllFilesAccessSettings() {
        universalSearchRepository.openAllFilesAccessSettings()
    }

    private fun scheduleUniversalSearch(
        query: String,
        scope: SearchScope,
        debounceMs: Long,
    ) {
        universalSearchJob?.cancel()
        if (scope == SearchScope.APPS) {
            _universalResults.value = UniversalSearchResults()
            _isUniversalSearching.value = false
            return
        }
        universalSearchJob = viewModelScope.launch {
            _isUniversalSearching.value = true
            if (debounceMs > 0L) delay(debounceMs)
            val results = universalSearchRepository.search(
                rawQuery = query,
                scope = scope,
            )
            _universalResults.value = results
            _isUniversalSearching.value = false
        }
    }

    fun openContact(item: ContactSearchItem) {
        if (!universalSearchRepository.openContact(item)) {
            _toastMessage.tryEmit("Unable to open ${item.displayName}")
        }
    }

    fun openNotification(item: NotificationSearchItem) {
        if (!universalSearchRepository.openNotification(item)) {
            _toastMessage.tryEmit("Unable to open notification")
        }
    }

    fun openSms(item: SmsSearchItem) {
        if (!universalSearchRepository.openSms(item)) {
            _toastMessage.tryEmit("Unable to open message")
        }
    }

    fun pinWidget(item: WidgetSearchItem) {
        if (!universalSearchRepository.pinWidget(item)) {
            _toastMessage.tryEmit(getApplication<Application>().getString(R.string.search_widget_pin_unavailable))
        }
    }

    fun openFile(item: FileSearchItem) {
        if (!universalSearchRepository.openFile(item)) {
            _toastMessage.tryEmit(getApplication<Application>().getString(R.string.search_file_no_viewer))
        }
    }

    fun openCalendarEvent(item: CalendarSearchItem) {
        if (!universalSearchRepository.openCalendarEvent(item)) {
            _toastMessage.tryEmit("Unable to open event")
        }
    }

    fun openNotificationListenerSettings() {
        universalSearchRepository.openNotificationListenerSettings()
    }

    fun selectCategory(category: AppCategory?) {
        _selectedCategory.value = category
    }

    fun setAppCategory(app: LauncherApp, newCategory: AppCategory) {
        if (app.category == newCategory && app.isCustomCategory) return
        preferences.saveCategoryOverride(app.packageName, newCategory)
        val updatedOverrides = _categoryOverrides.value.toMutableMap().apply {
            put(app.packageName, newCategory)
        }
        _categoryOverrides.value = updatedOverrides
        val updatedApps = _allApps.value.map { item ->
            if (item.packageName == app.packageName) {
                item.copy(category = newCategory, isCustomCategory = true)
            } else {
                item
            }
        }
        _allApps.value = updatedApps
        val activeCategory = _selectedCategory.value
        if (activeCategory != null && updatedApps.none { it.category == activeCategory }) {
            _selectedCategory.value = null
        }
        _toastMessage.tryEmit("Moved ${app.label} to ${newCategory.label}")
    }

    fun togglePin(app: LauncherApp) {
        val current = _pinnedPackages.value.toMutableList()
        if (app.packageName in current) {
            current.remove(app.packageName)
            _pinnedPackages.value = current
            preferences.savePinnedPackages(current)
            _toastMessage.tryEmit("Unpinned ${app.label}")
        } else {
            if (current.size >= AppRepository.MAX_PINNED_HOME_APPS) {
                _toastMessage.tryEmit("Home holds up to ${AppRepository.MAX_PINNED_HOME_APPS} pinned apps")
                return
            }
            current.add(app.packageName)
            _pinnedPackages.value = current
            preferences.savePinnedPackages(current)
            _toastMessage.tryEmit("Pinned ${app.label} to Home")
        }
    }

    fun isPinned(packageName: String): Boolean = packageName in _pinnedPackages.value

    fun launchApp(app: LauncherApp) {
        val overrideCheck = buildLimitOverrideIfExceeded(app.packageName, app.label, app)
        if (overrideCheck != null) {
            _pendingLimitOverride.value = overrideCheck
            return
        }
        launchAppDirectly(app)
    }

    fun launchAppDirectly(app: LauncherApp) {
        val launched = appRepository.launchApp(app)
        if (!launched) {
            _toastMessage.tryEmit("Unable to open ${app.label}")
        }
    }

    fun launchPackage(packageName: String) {
        val existing = _allApps.value.firstOrNull { it.packageName == packageName }
        if (existing != null) {
            launchApp(existing)
            return
        }
        val usageEntry = (_wellbeingState.value as? WellbeingUiState.Ready)
            ?.snapshot?.topApps?.firstOrNull { it.packageName == packageName }
        val overrideCheck = buildLimitOverrideIfExceeded(
            packageName = packageName,
            label = usageEntry?.label ?: packageName,
            launchApp = null,
        )
        if (overrideCheck != null) {
            _pendingLimitOverride.value = overrideCheck
            return
        }
        launchPackageDirectly(packageName)
    }

    private fun launchPackageDirectly(packageName: String) {
        val appContext = getApplication<Application>()
        val intent = appContext.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { appContext.startActivity(intent) }.isSuccess) {
                return
            }
        }
        _toastMessage.tryEmit("Unable to open app")
    }

    fun setAppTimeLimit(packageName: String, limitMinutes: Int?) {
        preferences.setAppTimeLimit(packageName, limitMinutes)
        _appTimeLimits.value = preferences.getAppTimeLimits()
        if (limitMinutes == null || limitMinutes <= 0) {
            _toastMessage.tryEmit("Daily limit removed")
        } else {
            _toastMessage.tryEmit("Daily limit set to ${formatUsageDuration(limitMinutes * 60_000L)}")
        }
    }

    fun confirmLimitOverrideAndLaunch() {
        val request = _pendingLimitOverride.value ?: return
        _pendingLimitOverride.value = null
        if (request.app != null) {
            launchAppDirectly(request.app)
        } else {
            launchPackageDirectly(request.packageName)
        }
    }

    fun dismissLimitOverride() {
        _pendingLimitOverride.value = null
    }

    private fun buildLimitOverrideIfExceeded(
        packageName: String,
        label: String,
        launchApp: LauncherApp?,
    ): AppLimitOverrideRequest? {
        val limitMinutes = _appTimeLimits.value[packageName] ?: return null
        if (limitMinutes <= 0) return null
        val snapshot = (_wellbeingState.value as? WellbeingUiState.Ready)?.snapshot ?: return null
        val usedMillis = snapshot.topApps.firstOrNull { it.packageName == packageName }?.durationMillis ?: return null
        val limitMillis = limitMinutes * 60_000L
        return if (usedMillis >= limitMillis) {
            AppLimitOverrideRequest(
                packageName = packageName,
                appLabel = label,
                usedMillis = usedMillis,
                limitMinutes = limitMinutes,
                app = launchApp,
            )
        } else {
            null
        }
    }

    fun updateScratchpadNote(note: String) {
        _scratchpadNote.value = note
        preferences.saveScratchpadNote(note)
    }

    fun openGoogleKeep() {
        val appContext = getApplication<Application>()
        val keepPkg = "com.google.android.keep"
        val launch = appContext.packageManager.getLaunchIntentForPackage(keepPkg)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { appContext.startActivity(launch) }.isSuccess) return
        }
        val noteText = _scratchpadNote.value.trim()
        if (noteText.isNotEmpty()) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, noteText)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { appContext.startActivity(Intent.createChooser(sendIntent, "Send note").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) {
                return
            }
        }
        _toastMessage.tryEmit("Google Keep is not installed")
    }

    fun loadWellbeingData() {
        if (!usageStatsRepository.hasUsageAccess()) {
            _wellbeingState.value = WellbeingUiState.PermissionRequired
            return
        }
        if (_wellbeingState.value !is WellbeingUiState.Ready) {
            _wellbeingState.value = WellbeingUiState.Loading
        }
        wellbeingJob?.cancel()
        wellbeingJob = viewModelScope.launch {
            val (nextState, nextScores) = withContext(Dispatchers.IO) {
                val appsSnapshot = _allApps.value
                val state = usageStatsRepository.loadTodayWellbeing(appsSnapshot)
                val scores = usageStatsRepository.computePredictiveAppScores(appsSnapshot)
                state to scores
            }
            _wellbeingState.value = nextState
            _predictiveScores.value = nextScores
        }
    }

    fun openUsageAccessSettings() {
        if (!usageStatsRepository.openUsageAccessSettings()) {
            _toastMessage.tryEmit("Unable to open Usage Access settings")
        }
    }

    fun loadShortcutsForApp(packageName: String) {
        shortcutJob?.cancel()
        val cached = appRepository.getCachedShortcuts(packageName)
        if (cached != null && appRepository.hasShortcutHostPermission()) {
            _selectedAppShortcuts.value = cached
            return
        }
        _selectedAppShortcuts.value = AppShortcutsState.Loading
        shortcutJob = viewModelScope.launch {
            val state = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                appRepository.getAppShortcuts(packageName)
            }
            _selectedAppShortcuts.value = state
        }
    }

    fun clearSelectedAppShortcuts() {
        shortcutJob?.cancel()
        _selectedAppShortcuts.value = AppShortcutsState.Empty
    }

    fun launchShortcut(item: AppShortcutItem) {
        val info = item.shortcutInfo
        if (info == null || !appRepository.launchShortcut(info)) {
            _toastMessage.tryEmit("Unable to open ${item.label}")
        }
    }

    fun shareApp(app: LauncherApp) {
        appRepository.shareApp(app)
    }

    fun uninstallApp(app: LauncherApp) {
        appRepository.uninstallApp(app.packageName)
    }

    fun openAppInfo(app: LauncherApp) {
        appRepository.openAppInfo(app.packageName)
    }

    fun openDefaultHomeSettings() {
        appRepository.openDefaultHomeSettings()
    }

    fun openClock() {
        if (!appRepository.openClock()) {
            _toastMessage.tryEmit("Unable to open clock")
        }
    }

    fun openCalendar() {
        if (!appRepository.openCalendar()) {
            _toastMessage.tryEmit("Unable to open calendar")
        }
    }

    fun openWeather() {
        val resolvedCity = when (val w = _weatherState.value) {
            is WeatherUiState.Ready -> w.snapshot.city
            is WeatherUiState.Loading -> w.cached?.city
            is WeatherUiState.Error -> w.cached?.city
            WeatherUiState.Idle -> null
        }.orEmpty()
        if (!appRepository.openWeather(resolvedCity)) {
            _toastMessage.tryEmit("Unable to open weather")
        }
    }

    fun refreshMediaStatus() {
        _audioMusicActive.value = audioManager?.isMusicActive == true
        _notificationAccessEnabled.value = FolioNotificationListener.isEnabled(getApplication())
    }

    fun openMediaPlayer() {
        val appContext = getApplication<Application>()
        val active = FolioNotificationListener.nowPlaying.value
        if (active != null) {
            val pi = active.sessionActivity
            if (pi != null && runCatching { pi.send() }.isSuccess) {
                return
            }
            if (active.packageName.isNotBlank()) {
                val launch = appContext.packageManager.getLaunchIntentForPackage(active.packageName)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { appContext.startActivity(launch) }.isSuccess) {
                        return
                    }
                }
            }
        }

        val musicIntent = runCatching {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()
        if (musicIntent != null && runCatching { appContext.startActivity(musicIntent) }.isSuccess) {
            return
        }

        if (!_notificationAccessEnabled.value) {
            universalSearchRepository.openNotificationListenerSettings()
            _toastMessage.tryEmit("Enable notification access to show live track info")
        } else {
            _toastMessage.tryEmit("Unable to open media player")
        }
    }

    fun toggleMediaPlayPause() {
        val handled = FolioNotificationListener.togglePlayPause(getApplication())
        if (!handled) {
            openMediaPlayer()
        } else {
            refreshMediaStatus()
        }
    }

    fun skipToNextMedia() {
        if (!FolioNotificationListener.skipToNext(getApplication())) {
            _toastMessage.tryEmit("Unable to skip to next track")
        }
    }

    fun skipToPreviousMedia() {
        if (!FolioNotificationListener.skipToPrevious(getApplication())) {
            _toastMessage.tryEmit("Unable to skip to previous track")
        }
    }

    fun openPhone() {
        if (!appRepository.openPhone()) {
            _toastMessage.tryEmit("Unable to open phone")
        }
    }

    fun openMessages() {
        if (!appRepository.openMessages()) {
            _toastMessage.tryEmit("Unable to open messages")
        }
    }

    fun openCamera() {
        if (!appRepository.openCamera()) {
            _toastMessage.tryEmit("Unable to open camera")
        }
    }

    fun openFiles() {
        if (!appRepository.openFiles()) {
            _toastMessage.tryEmit("Unable to open files")
        }
    }

    fun toggleLightDarkTheme(isCurrentlyDark: Boolean) {
        val nextMode = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        val updated = _settings.value.copy(themeMode = nextMode)
        _settings.value = updated
        preferences.saveSettings(updated)
    }

    fun setThemeDark(isDark: Boolean) {
        if (activeIsDark == isDark && dotMatrixIcons.value.isNotEmpty()) return
        activeIsDark = isDark
        refreshDotMatrixIconsIfEnabled(_allApps.value)
    }

    fun clearPackageIconCache(packageName: String) {
        appIconRepository.clearPackage(packageName)
    }

    private fun refreshDotMatrixIconsIfEnabled(apps: List<LauncherApp>) {
        if (!_settings.value.showAppIcons || apps.isEmpty()) return
        val pinnedOrder = _pinnedPackages.value
        val byPkg = apps.associateBy { it.packageName }
        val pinnedList = pinnedOrder.mapNotNull { byPkg[it]?.packageName }
        val pinnedSet = pinnedList.toSet()
        val others = apps.mapNotNull { app -> app.packageName.takeIf { it !in pinnedSet } }
        val orderedPackages = pinnedList + others
        val targetDark = activeIsDark

        dotMatrixJob?.cancel()
        dotMatrixJob = viewModelScope.launch {
            appIconRepository.ensureDotMatrixIcons(
                packages = orderedPackages,
                isDark = targetDark,
                prioritizeCount = pinnedList.size.coerceAtLeast(6),
            )
        }
    }

    fun updateSettings(newSettings: LauncherSettings) {
        val turnedIconsOn = !_settings.value.showAppIcons && newSettings.showAppIcons
        _settings.value = newSettings
        preferences.saveSettings(newSettings)
        if (turnedIconsOn) {
            refreshDotMatrixIconsIfEnabled(_allApps.value)
        }
    }

    fun askGemini(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return

        geminiJob?.cancel()
        geminiJob = viewModelScope.launch {
            _geminiState.value = GeminiUiState.Loading
            try {
                val fullText = geminiRepository.streamAnswer(
                    prompt = prompt,
                    onChunk = { accumulated ->
                        _geminiState.value = GeminiUiState.Streaming(prompt, accumulated)
                    },
                )
                if (fullText.isNotBlank()) {
                    _geminiState.value = GeminiUiState.Success(prompt, fullText)
                } else {
                    _geminiState.value = GeminiUiState.Error(
                        prompt = prompt,
                        message = "Received an empty response.",
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini query timed out", e)
                _geminiState.value = GeminiUiState.Error(
                    prompt = prompt,
                    message = "Request timed out. Please try again.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini query failed", e)
                _geminiState.value = GeminiUiState.Error(
                    prompt = prompt,
                    message = e.localizedMessage ?: "Unable to reach Gemini right now.",
                )
            }
        }
    }

    fun clearGemini() {
        geminiJob?.cancel()
        _geminiState.value = GeminiUiState.Idle
    }

    fun cycleAmbientCard() {
        val cycleOrder = listOf(AmbientCardType.WEATHER, AmbientCardType.ALARM, AmbientCardType.AGENDA)
        val currentIndex = cycleOrder.indexOf(_activeAmbientCard.value)
        val nextIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % cycleOrder.size
        _activeAmbientCard.value = cycleOrder[nextIndex]
    }

    fun setAmbientCard(type: AmbientCardType) {
        _activeAmbientCard.value = type
    }

    fun refreshAmbientData() {
        _batterySnapshot.value = fetchBatterySnapshot()
        _alarmSnapshot.value = fetchAlarmSnapshot()
        loadTodayAgenda()
    }

    fun loadTodayAgenda() {
        val (year, month) = _displayedYearMonth.value
        viewModelScope.launch {
            val (today, upcoming, monthEvents) = withContext(Dispatchers.IO) {
                Triple(
                    com.example.data.deduplicateAgendaItems(universalSearchRepository.getTodayAgenda()),
                    universalSearchRepository.getUpcomingAgenda(limit = 4),
                    universalSearchRepository.getMonthAgenda(year, month),
                )
            }
            _todayAgenda.value = today
            _upcomingAgenda.value = upcoming
            _monthlyAgenda.value = monthEvents
        }
    }

    fun selectCalendarMonth(year: Int, monthZeroIndexed: Int) {
        val normalized = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val nextPair = normalized.get(Calendar.YEAR) to normalized.get(Calendar.MONTH)
        if (_displayedYearMonth.value == nextPair && _monthlyAgenda.value.isNotEmpty()) return
        _displayedYearMonth.value = nextPair
        viewModelScope.launch {
            val events = withContext(Dispatchers.IO) {
                universalSearchRepository.getMonthAgenda(nextPair.first, nextPair.second)
            }
            _monthlyAgenda.value = events
        }
    }

    fun fetchBatterySnapshot(): BatterySnapshot {
        val appContext = getApplication<Application>()
        return try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus: Intent? = appContext.registerReceiver(null, filter)
            val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val percent = if (level >= 0 && scale > 0) {
                ((level.toFloat() / scale.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            } else {
                100
            }
            BatterySnapshot(levelPercent = percent, isCharging = isCharging)
        } catch (_: Exception) {
            BatterySnapshot(levelPercent = 100, isCharging = false)
        }
    }

    fun fetchAlarmSnapshot(): AlarmSnapshot {
        val appContext = getApplication<Application>()
        return try {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val nextAlarm = alarmManager?.nextAlarmClock
            if (nextAlarm == null || nextAlarm.triggerTime <= 0L) {
                AlarmSnapshot(nextAlarmMillis = null, formattedTime = null)
            } else {
                val triggerMillis = nextAlarm.triggerTime
                val deltaMillis = triggerMillis - System.currentTimeMillis()
                val withinTwentyHours = deltaMillis in 0L..(20 * 60 * 60 * 1000L)
                val formatPattern = when {
                    withinTwentyHours && _settings.value.use24Hour -> "HH:mm"
                    withinTwentyHours -> "h:mm a"
                    _settings.value.use24Hour -> "EEE HH:mm"
                    else -> "EEE h:mm a"
                }
                val formatted = SimpleDateFormat(formatPattern, Locale.getDefault()).format(Date(triggerMillis))
                AlarmSnapshot(nextAlarmMillis = triggerMillis, formattedTime = formatted)
            }
        } catch (_: Exception) {
            AlarmSnapshot(nextAlarmMillis = null, formattedTime = null)
        }
    }

    fun openAmbientTarget(type: AmbientCardType) {
        val appContext = getApplication<Application>()
        when (type) {
            AmbientCardType.WEATHER -> openWeather()
            AmbientCardType.BATTERY -> {
                val opened = runCatching {
                    val intent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (!opened) {
                    runCatching {
                        val fallback = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(fallback)
                    }
                }
            }
            AmbientCardType.ALARM -> {
                val opened = runCatching {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (!opened) {
                    openClock()
                }
            }
            AmbientCardType.AGENDA -> {
                if (!universalSearchRepository.openCalendarApp()) {
                    openCalendar()
                }
            }
        }
    }

    fun openAgendaItem(item: AgendaItem) {
        if (!universalSearchRepository.openAgendaEvent(item)) {
            _toastMessage.tryEmit("Unable to open event ${item.title}")
        }
    }

    fun launchWebSearch(engine: WebSearchEngine, query: String) {
        if (!universalSearchRepository.launchWebSearch(engine, query)) {
            _toastMessage.tryEmit("Unable to search via ${engine.label}")
        }
    }

    fun updateWidgetSize(type: FolioWidgetType, size: WidgetSize) {
        val validSize = type.coerceSize(size)
        val updated = _widgetConfigs.value.map { config ->
            if (config.type == type) config.copy(size = validSize, enabled = true) else config
        }
        _widgetConfigs.value = updated
        preferences.saveWidgetConfigs(updated)
    }

    fun toggleWidgetEnabled(type: FolioWidgetType) {
        val updated = _widgetConfigs.value.map { config ->
            if (config.type == type) config.copy(enabled = !config.enabled) else config
        }
        _widgetConfigs.value = updated
        preferences.saveWidgetConfigs(updated)
    }

    fun moveWidgetOrder(type: FolioWidgetType, delta: Int) {
        val current = _widgetConfigs.value
        val index = current.indexOfFirst { it.type == type }
        if (index == -1) return
        moveWidgetToIndex(type, (index + delta).coerceIn(0, current.lastIndex))
    }

    fun moveWidgetToIndex(type: FolioWidgetType, targetIndex: Int) {
        val updated = com.example.data.moveWidgetToIndex(_widgetConfigs.value, type, targetIndex)
        if (updated != _widgetConfigs.value) {
            _widgetConfigs.value = updated
            preferences.saveWidgetConfigs(updated)
        }
    }

    fun resetWidgetLayout() {
        val defaults = defaultWidgetConfigs()
        _widgetConfigs.value = defaults
        preferences.saveWidgetConfigs(defaults)
    }

    /**
     * Attempts to open the native Google App search overlay if installed; returns false so the UI
     * can display an instant inline Google Search modal fallback.
     */
    fun openGoogleSearch(): Boolean {
        val appContext = getApplication<Application>()
        val pm = appContext.packageManager
        val searchIntent = Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (searchIntent.resolveActivity(pm) != null && runCatching { appContext.startActivity(searchIntent) }.isSuccess) {
            return true
        }
        val quickSearchLaunch = pm.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (quickSearchLaunch != null && runCatching { appContext.startActivity(quickSearchLaunch) }.isSuccess) {
            return true
        }
        return false
    }

    fun greetingForHour(hourOfDay: Int): Int = when (hourOfDay) {
        in 5..11 -> com.example.R.string.greeting_morning
        in 12..16 -> com.example.R.string.greeting_afternoon
        in 17..21 -> com.example.R.string.greeting_evening
        else -> com.example.R.string.greeting_night
    }

    fun currentCalendar(millis: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = millis
    }
}

data class AppLimitOverrideRequest(
    val packageName: String,
    val appLabel: String,
    val usedMillis: Long,
    val limitMinutes: Int,
    val app: LauncherApp? = null,
)
