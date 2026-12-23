package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppUsageEntry
import com.example.data.LauncherApp
import com.example.data.ThemeMode
import com.example.data.WebSearchEngine
import com.example.data.WellbeingUiState
import com.example.data.configureAppCheck
import com.example.ui.LauncherViewModel
import com.example.ui.components.AppActionsSheet
import com.example.ui.components.AppDrawerSheet
import com.example.ui.components.AppLimitOverrideSheet
import com.example.ui.components.GeminiQuerySheet
import com.example.ui.components.GoogleSearchSheet
import com.example.ui.components.HomeScreen
import com.example.ui.components.LocalModalBackdropState
import com.example.ui.components.ModalBackdropState
import com.example.ui.components.QuickSettingsSheet
import com.example.ui.components.ScratchpadEditSheet
import com.example.ui.components.SetAppLimitSheet
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.FolioThemeTokens
import kotlinx.coroutines.flow.MutableSharedFlow
import java.util.Calendar

private const val ACTION_OPEN_DRAWER = "com.example.action.OPEN_DRAWER"
private const val ACTION_OPEN_GEMINI = "com.example.action.OPEN_GEMINI"
private const val ACTION_OPEN_SETTINGS = "com.example.action.OPEN_SETTINGS"

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private val homeIntentEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val shortcutIntentEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout
        enableEdgeToEdge()

        val initialShortcutAction = intent?.action?.takeIf {
            it == ACTION_OPEN_DRAWER || it == ACTION_OPEN_GEMINI || it == ACTION_OPEN_SETTINGS
        }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(isDark) {
                viewModel.setThemeDark(isDark)
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            FolioTheme(
                darkTheme = isDark,
                lightTone = settings.lightTone,
                darkTone = settings.darkTone,
            ) {
                FolioLauncherRoot(
                    viewModel = viewModel,
                    isDark = isDark,
                    homeIntentEvents = homeIntentEvents,
                    shortcutIntentEvents = shortcutIntentEvents,
                    initialShortcutAction = initialShortcutAction,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        when (intent.action) {
            ACTION_OPEN_DRAWER, ACTION_OPEN_GEMINI, ACTION_OPEN_SETTINGS -> {
                shortcutIntentEvents.tryEmit(intent.action!!)
            }
            else -> {
                if (intent.hasCategory(Intent.CATEGORY_HOME)) {
                    homeIntentEvents.tryEmit(Unit)
                }
            }
        }
    }
}

@Composable
private fun FolioLauncherRoot(
    viewModel: LauncherViewModel,
    isDark: Boolean,
    homeIntentEvents: MutableSharedFlow<Unit>,
    shortcutIntentEvents: MutableSharedFlow<String>,
    initialShortcutAction: String?,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allApps by viewModel.allApps.collectAsStateWithLifecycle()
    val pinnedApps by viewModel.pinnedApps.collectAsStateWithLifecycle()
    val pinnedPackages by viewModel.pinnedPackages.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val availableCategories by viewModel.availableCategories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchScope by viewModel.searchScope.collectAsStateWithLifecycle()
    val searchPermissions by viewModel.searchPermissions.collectAsStateWithLifecycle()
    val universalResults by viewModel.universalResults.collectAsStateWithLifecycle()
    val isUniversalSearching by viewModel.isUniversalSearching.collectAsStateWithLifecycle()
    val isAppsLoading by viewModel.isAppsLoading.collectAsStateWithLifecycle()
    val currentTimeMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val geminiState by viewModel.geminiState.collectAsStateWithLifecycle()
    val selectedAppShortcuts by viewModel.selectedAppShortcuts.collectAsStateWithLifecycle()
    val dotMatrixIcons by viewModel.dotMatrixIcons.collectAsStateWithLifecycle()
    val mastheadGreeting by viewModel.mastheadGreeting.collectAsStateWithLifecycle()
    val activeAmbientCard by viewModel.activeAmbientCard.collectAsStateWithLifecycle()
    val batterySnapshot by viewModel.batterySnapshot.collectAsStateWithLifecycle()
    val alarmSnapshot by viewModel.alarmSnapshot.collectAsStateWithLifecycle()
    val todayAgenda by viewModel.todayAgenda.collectAsStateWithLifecycle()
    val upcomingAgenda by viewModel.upcomingAgenda.collectAsStateWithLifecycle()
    val displayedYearMonth by viewModel.displayedYearMonth.collectAsStateWithLifecycle()
    val monthlyAgenda by viewModel.monthlyAgenda.collectAsStateWithLifecycle()
    val hasCalendarPermission by viewModel.hasCalendarPermission.collectAsStateWithLifecycle()
    val scratchpadNote by viewModel.scratchpadNote.collectAsStateWithLifecycle()
    val wellbeingState by viewModel.wellbeingState.collectAsStateWithLifecycle()
    val appTimeLimits by viewModel.appTimeLimits.collectAsStateWithLifecycle()
    val pendingLimitOverride by viewModel.pendingLimitOverride.collectAsStateWithLifecycle()
    val predictiveSuggestions by viewModel.predictiveSuggestions.collectAsStateWithLifecycle()
    val predictiveScores by viewModel.predictiveScores.collectAsStateWithLifecycle()
    val widgetConfigs by viewModel.widgetConfigs.collectAsStateWithLifecycle()

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSearchPermissions() }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSearchPermissions() }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSearchPermissions() }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSearchPermissions() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onLocationPermissionResult(granted) }

    LaunchedEffect(Unit) {
        if (viewModel.shouldRequestLocationPermission()) {
            viewModel.markLocationPermissionRequested()
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    var showAppDrawer by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var showGeminiSheet by remember { mutableStateOf(false) }
    var showScratchpadSheet by remember { mutableStateOf(false) }
    var showGoogleSearchSheet by remember { mutableStateOf(false) }
    var selectedLimitEntry by remember { mutableStateOf<AppUsageEntry?>(null) }
    var pendingGeminiPrompt by remember { mutableStateOf("") }
    var selectedAppForActions by remember { mutableStateOf<LauncherApp?>(null) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    var homeResetTrigger by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    val pinnedPackageSet = remember(pinnedPackages) { pinnedPackages.toSet() }

    fun openShortcutAction(action: String) {
        selectedAppForActions = null
        showScratchpadSheet = false
        showGoogleSearchSheet = false
        selectedLimitEntry = null
        viewModel.dismissLimitOverride()
        when (action) {
            ACTION_OPEN_DRAWER -> {
                showQuickSettings = false
                showGeminiSheet = false
                showAppDrawer = true
            }
            ACTION_OPEN_GEMINI -> {
                showAppDrawer = false
                showQuickSettings = false
                pendingGeminiPrompt = ""
                showGeminiSheet = true
            }
            ACTION_OPEN_SETTINGS -> {
                showAppDrawer = false
                showGeminiSheet = false
                showQuickSettings = true
            }
        }
    }

    LaunchedEffect(initialShortcutAction) {
        if (initialShortcutAction != null) {
            openShortcutAction(initialShortcutAction)
        }
    }

    LaunchedEffect(Unit) {
        shortcutIntentEvents.collect { action ->
            openShortcutAction(action)
        }
    }

    // Load cached shortcuts immediately (or once via IPC) when opening an app's actions modal
    LaunchedEffect(selectedAppForActions?.packageName) {
        val pkg = selectedAppForActions?.packageName
        if (pkg != null) {
            viewModel.loadShortcutsForApp(pkg)
        } else {
            viewModel.clearSelectedAppShortcuts()
        }
    }

    // Close open sheets gracefully on Home button press and trigger smooth entrance
    LaunchedEffect(Unit) {
        homeIntentEvents.collect {
            showAppDrawer = false
            showQuickSettings = false
            showGeminiSheet = false
            showScratchpadSheet = false
            showGoogleSearchSheet = false
            selectedLimitEntry = null
            viewModel.dismissLimitOverride()
            selectedAppForActions = null
            viewModel.clearSearch()
            viewModel.selectCategory(null)
            homeResetTrigger += 1
            resumeTrigger += 1
            viewModel.onResumeRefresh()
        }
    }

    // Surface subtle editorial feedback messages
    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    // Refresh clock, stale weather & permissions asynchronously when returning home
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTrigger += 1
                viewModel.onResumeRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Listen to minute clock ticks & package installs/uninstalls
    DisposableEffect(context) {
        val timeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.onTimeTick()
            }
        }

        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val packageReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.loadApps(forceRefresh = true)
            }
        }

        ContextCompat.registerReceiver(
            context,
            timeReceiver,
            timeFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ContextCompat.registerReceiver(
            context,
            packageReceiver,
            packageFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        onDispose {
            runCatching { context.unregisterReceiver(timeReceiver) }
            runCatching { context.unregisterReceiver(packageReceiver) }
        }
    }

    val hourOfDay = remember(currentTimeMillis) {
        viewModel.currentCalendar(currentTimeMillis).get(Calendar.HOUR_OF_DAY)
    }
    val greetingResId = remember(hourOfDay) { viewModel.greetingForHour(hourOfDay) }

    val palette = FolioThemeTokens.palette
    val canvasColor = palette.canvas
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()
    val hasOpenOverlay = showAppDrawer || showQuickSettings || showGeminiSheet || showScratchpadSheet || showGoogleSearchSheet || selectedAppForActions != null || selectedLimitEntry != null || pendingLimitOverride != null
    val modalBackdropState = remember { ModalBackdropState() }

    CompositionLocalProvider(LocalModalBackdropState provides modalBackdropState) {
        val p = if (reducedMotion) {
            if (hasOpenOverlay) 1f else 0f
        } else {
            modalBackdropState.progress
        }
        val blurRadius = if (reducedMotion || p <= 0.005f) 0.dp else (16.dp * p)

        // 1. Bottom layer (full-bleed backdrop): static, never scales or blurs, matching current theme background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(canvasColor),
        ) {
            // 2. Middle layer (home screen content): opaque canvasColor background, scales + blurs, no inner darkening scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(canvasColor)
                    .graphicsLayer {
                        val scale = if (reducedMotion || p <= 0.005f) 1f else (1f - 0.048f * p)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin.Center
                    }
                    .then(
                        if (blurRadius > 0.dp) {
                            Modifier.blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        } else {
                            Modifier
                        }
                    ),
            ) {
                HomeScreen(
                    settings = settings,
                    pinnedApps = pinnedApps,
                    showAppIcons = settings.showAppIcons,
                    dotMatrixIcons = dotMatrixIcons,
                    isInert = hasOpenOverlay,
                    currentTimeMillis = currentTimeMillis,
                    greetingResId = greetingResId,
                    customGreeting = mastheadGreeting,
                    weatherState = weatherState,
                    mediaState = mediaState,
                    activeAmbientCard = activeAmbientCard,
                    batterySnapshot = batterySnapshot,
                    alarmSnapshot = alarmSnapshot,
                    todayAgenda = todayAgenda,
                    upcomingAgenda = upcomingAgenda,
                    displayedYearMonth = displayedYearMonth,
                    monthlyAgenda = monthlyAgenda,
                    hasCalendarPermission = hasCalendarPermission,
                    scratchpadNote = scratchpadNote,
                    wellbeingState = wellbeingState,
                    appTimeLimits = appTimeLimits,
                    widgetConfigs = widgetConfigs,
                    resumeTrigger = resumeTrigger,
                    homeResetTrigger = homeResetTrigger,
                    onOpenSettings = { showQuickSettings = true },
                    onLaunchApp = { app -> viewModel.launchApp(app) },
                    onAppLongPress = { app -> selectedAppForActions = app },
                    onOpenAllApps = { showAppDrawer = true },
                    onOpenClock = { viewModel.openClock() },
                    onOpenCalendar = { viewModel.openCalendar() },
                    onOpenWeather = { viewModel.openWeather() },
                    onRefreshWeather = { viewModel.loadWeatherIfNeeded(forceRefresh = true) },
                    onCycleAmbientCard = { viewModel.cycleAmbientCard() },
                    onOpenAmbientTarget = { type -> viewModel.openAmbientTarget(type) },
                    onSelectMonth = viewModel::selectCalendarMonth,
                    onOpenAgendaItem = { item -> viewModel.openAgendaItem(item) },
                    onRequestCalendarPermission = { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) },
                    onOpenGoogleSearch = {
                        if (!viewModel.openGoogleSearch()) {
                            showGoogleSearchSheet = true
                        }
                    },
                    onResizeWidget = viewModel::updateWidgetSize,
                    onToggleWidgetEnabled = viewModel::toggleWidgetEnabled,
                    onMoveWidgetToIndex = viewModel::moveWidgetToIndex,
                    onResetWidgetLayout = viewModel::resetWidgetLayout,
                    onEditScratchpad = { showScratchpadSheet = true },
                    onScratchpadChange = viewModel::updateScratchpadNote,
                    onOpenKeep = viewModel::openGoogleKeep,
                    onRequestUsageAccess = viewModel::openUsageAccessSettings,
                    onRefreshWellbeing = viewModel::loadWellbeingData,
                    onLaunchPackage = viewModel::launchPackage,
                    onOpenAppLimit = { entry -> selectedLimitEntry = entry },
                    onOpenMedia = { viewModel.openMediaPlayer() },
                    onToggleMediaPlayPause = { viewModel.toggleMediaPlayPause() },
                    onSkipNextMedia = { viewModel.skipToNextMedia() },
                    onSkipPreviousMedia = { viewModel.skipToPreviousMedia() },
                    onOpenPhone = { viewModel.openPhone() },
                    onOpenMessages = { viewModel.openMessages() },
                    onOpenCamera = { viewModel.openCamera() },
                    onOpenFiles = { viewModel.openFiles() },
                )
            }

        // 3. Top scrim layer (full-bleed): draws above static backdrop and scaled home screen, underneath modal sheets
        if (p > 0.001f) {
            val scrimAlpha = (if (isDark) 0.35f else 0.20f) * p
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ComposeColor.Black.copy(alpha = scrimAlpha)),
            )
        }

        if (showAppDrawer) {
            AppDrawerSheet(
                apps = filteredApps,
                allApps = allApps,
                totalAppCount = allApps.size,
                pinnedPackages = pinnedPackageSet,
                showAppIcons = settings.showAppIcons,
                dotMatrixIcons = dotMatrixIcons,
                topApps = (wellbeingState as? WellbeingUiState.Ready)?.snapshot?.topApps.orEmpty(),
                predictiveSuggestions = predictiveSuggestions,
                predictiveScores = predictiveScores,
                availableCategories = availableCategories,
                selectedCategory = selectedCategory,
                searchQuery = searchQuery,
                searchScope = searchScope,
                searchPermissions = searchPermissions,
                universalResults = universalResults,
                isUniversalSearching = isUniversalSearching,
                isLoading = isAppsLoading,
                onSelectCategory = viewModel::selectCategory,
                onSelectSearchScope = viewModel::selectSearchScope,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onClearSearch = viewModel::clearSearch,
                onLaunchApp = { app ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.launchApp(app)
                },
                onAppLongPress = { app -> selectedAppForActions = app },
                onOpenContact = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.openContact(item)
                },
                onOpenNotification = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.openNotification(item)
                },
                onOpenSms = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.openSms(item)
                },
                onPinWidget = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.pinWidget(item)
                },
                onOpenFile = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.openFile(item)
                },
                onOpenCalendarEvent = { item ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    viewModel.openCalendarEvent(item)
                },
                onRequestContactsPermission = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onRequestNotificationAccess = {
                    viewModel.openNotificationListenerSettings()
                },
                onRequestSmsPermission = {
                    smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                },
                onRequestCalendarPermission = {
                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onRequestAllFilesAccess = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        viewModel.openAllFilesAccessSettings()
                    } else {
                        storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                },
                onAskGemini = { query ->
                    showAppDrawer = false
                    viewModel.clearSearch()
                    pendingGeminiPrompt = query
                    showGeminiSheet = true
                    viewModel.askGemini(query)
                },
                onLaunchWebSearch = { engine, query ->
                    viewModel.launchWebSearch(engine, query)
                },
                onDismiss = {
                    showAppDrawer = false
                    viewModel.clearSearch()
                },
            )
        }

        val actionTarget = selectedAppForActions?.let { stale ->
            allApps.firstOrNull { it.packageName == stale.packageName } ?: stale
        }
        if (actionTarget != null) {
            AppActionsSheet(
                app = actionTarget,
                isPinned = actionTarget.packageName in pinnedPackageSet,
                pinnedCount = pinnedPackages.size,
                shortcutsState = selectedAppShortcuts,
                showAppIcons = settings.showAppIcons,
                appIcon = dotMatrixIcons[actionTarget.packageName],
                onOpenApp = {
                    selectedAppForActions = null
                    showAppDrawer = false
                    viewModel.launchApp(actionTarget)
                },
                onLaunchShortcut = { shortcut ->
                    selectedAppForActions = null
                    showAppDrawer = false
                    viewModel.launchShortcut(shortcut)
                },
                onOpenDefaultHomeSettings = {
                    selectedAppForActions = null
                    viewModel.openDefaultHomeSettings()
                },
                onTogglePin = {
                    viewModel.togglePin(actionTarget)
                    selectedAppForActions = null
                },
                onChangeCategory = { newCategory ->
                    viewModel.setAppCategory(actionTarget, newCategory)
                },
                onOpenAppInfo = {
                    selectedAppForActions = null
                    viewModel.openAppInfo(actionTarget)
                },
                onShareApp = {
                    selectedAppForActions = null
                    viewModel.shareApp(actionTarget)
                },
                onUninstallApp = {
                    selectedAppForActions = null
                    viewModel.uninstallApp(actionTarget)
                },
                onDismiss = { selectedAppForActions = null },
            )
        }

        if (showQuickSettings) {
            QuickSettingsSheet(
                settings = settings,
                onSaveSettings = { updated ->
                    viewModel.updateSettings(updated)
                },
                onOpenDefaultHomeSettings = {
                    showQuickSettings = false
                    viewModel.openDefaultHomeSettings()
                },
                onDismiss = { showQuickSettings = false },
            )
        }

        if (showGeminiSheet) {
            GeminiQuerySheet(
                geminiState = geminiState,
                initialPrompt = pendingGeminiPrompt,
                onSubmitQuery = { prompt ->
                    pendingGeminiPrompt = prompt
                    viewModel.askGemini(prompt)
                },
                onClear = {
                    pendingGeminiPrompt = ""
                    viewModel.clearGemini()
                },
                onDismiss = { showGeminiSheet = false },
            )
        }

        if (showScratchpadSheet) {
            ScratchpadEditSheet(
                note = scratchpadNote,
                onNoteChange = viewModel::updateScratchpadNote,
                onOpenKeep = viewModel::openGoogleKeep,
                onDismiss = { showScratchpadSheet = false },
            )
        }

        selectedLimitEntry?.let { entry ->
            SetAppLimitSheet(
                appLabel = entry.label,
                currentLimitMinutes = appTimeLimits[entry.packageName],
                todayUsageMillis = entry.durationMillis,
                onSetLimit = { minutes ->
                    viewModel.setAppTimeLimit(entry.packageName, minutes)
                },
                onDismiss = { selectedLimitEntry = null },
            )
        }

        pendingLimitOverride?.let { request ->
            AppLimitOverrideSheet(
                appLabel = request.appLabel,
                usedMillis = request.usedMillis,
                limitMinutes = request.limitMinutes,
                onContinue = { viewModel.confirmLimitOverrideAndLaunch() },
                onDismiss = { viewModel.dismissLimitOverride() },
            )
        }

        if (showGoogleSearchSheet) {
            GoogleSearchSheet(
                onSubmitQuery = { query ->
                    showGoogleSearchSheet = false
                    viewModel.launchWebSearch(WebSearchEngine.GOOGLE, query)
                },
                onDismiss = { showGoogleSearchSheet = false },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(percent = 50),
                containerColor = palette.inkPrimary,
                contentColor = palette.canvas,
            )
        }
        }
    }
}
