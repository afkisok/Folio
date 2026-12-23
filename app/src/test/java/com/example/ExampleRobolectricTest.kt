package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgendaItem
import com.example.data.AlarmSnapshot
import com.example.data.AmbientCardType
import com.example.data.AppCategory
import com.example.data.AppIconRepository
import com.example.data.AppShortcutsState
import com.example.data.AppUsageEntry
import com.example.data.BatterySnapshot
import com.example.data.FolioWidgetType
import com.example.data.HourlyWeatherTick
import com.example.data.LauncherApp
import com.example.data.LauncherSettings
import com.example.data.MediaPlaybackUiState
import com.example.data.SearchScope
import com.example.data.UniversalSearchPermissions
import com.example.data.UniversalSearchResults
import com.example.data.WeatherSnapshot
import com.example.data.WeatherUiState
import com.example.data.WebSearchEngine
import com.example.data.WellbeingSnapshot
import com.example.data.WellbeingUiState
import com.example.data.WidgetPlacementConfig
import com.example.data.WidgetSize
import com.example.data.deduplicateAgendaItems
import com.example.data.defaultWidgetConfigs
import com.example.data.filterAndSortAppsByDisplayLabel
import com.example.data.formatUsageDuration
import com.example.data.mapOpenMeteoCondition
import com.example.data.moveWidgetToIndex
import com.example.data.packWidgetsIntoGrid
import com.example.data.resolveTopPredictiveApps
import com.example.data.scoreForegroundLaunchEvent
import com.example.ui.components.AppActionsSheet
import com.example.ui.components.AppDrawerSheet
import com.example.ui.components.AppLimitOverrideSheet
import com.example.ui.components.FocusTimerWidgetCard
import com.example.ui.components.GoogleSearchSheet
import com.example.ui.components.HomeScreen
import com.example.ui.components.ModalBackdropState
import com.example.ui.components.QuickSettingsSheet
import com.example.ui.components.RecessedPillOption
import com.example.ui.components.RecessedPillSelector
import com.example.ui.components.ScratchpadEditSheet
import com.example.ui.components.SetAppLimitSheet
import com.example.ui.components.WeatherDotIcon
import com.example.ui.components.WeatherGlyph
import com.example.ui.components.WeatherVisualStyle
import com.example.ui.components.WellbeingPane
import com.example.ui.components.WidgetsPane
import com.example.ui.components.buildContextualFallbackGreeting
import com.example.ui.components.computeBreathCadence
import com.example.ui.components.computeEscapementSecondAngle
import com.example.ui.components.computeFocusLockFactor
import com.example.ui.components.formatTwoLineGreetingLines
import com.example.ui.components.resolveWeatherGlyph
import com.example.ui.theme.FolioRadii
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.SquircleShape
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h1200dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `recessed pill selector renders visible labels for equal segments`() {
        val options = listOf(
            RecessedPillOption(label = "System", testTag = "opt_sys"),
            RecessedPillOption(label = "Warm Bone", testTag = "opt_light", showDropdownIndicator = true),
            RecessedPillOption(label = "Charcoal", testTag = "opt_dark"),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                RecessedPillSelector(
                    options = options,
                    selectedIndex = 1,
                    reducedMotion = true,
                    barTestTag = "test_equal_pills",
                    onSelectIndex = {},
                )
            }
        }

        options.forEach { option ->
            composeRule.onNodeWithTag(option.testTag, useUnmergedTree = true)
                .assertExists()
                .assertWidthIsAtLeast(48.dp)
            composeRule.onNodeWithText(option.label, useUnmergedTree = true)
                .assertExists()
                .assertWidthIsAtLeast(1.dp)
                .assertHeightIsAtLeast(1.dp)
        }
    }

    @Test
    fun `recessed pill selector renders non-zero text labels in horizontal scroll mode`() {
        val options = listOf(RecessedPillOption(label = "All", testTag = "cat_all")) +
            AppCategory.entries.map { cat ->
                RecessedPillOption(label = cat.label, testTag = "cat_${cat.name.lowercase()}")
            }
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                RecessedPillSelector(
                    options = options,
                    selectedIndex = 0,
                    reducedMotion = true,
                    barTestTag = "test_scroll_pills",
                    onSelectIndex = {},
                )
            }
        }

        options.forEach { option ->
            composeRule.onNodeWithText(option.label, useUnmergedTree = true)
                .assertExists()
                .assertWidthIsAtLeast(1.dp)
                .assertHeightIsAtLeast(1.dp)
        }
        composeRule.onNodeWithText("All", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `quick settings omits monogram weather city and live dot toggle`() {
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                QuickSettingsSheet(
                    settings = LauncherSettings(),
                    onSaveSettings = {},
                    onOpenDefaultHomeSettings = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_theme_pills", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("settings_default_home_row", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("settings_monogram_input", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_city_input", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_save_button", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Live crimson indicator", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `home screen renders Open-Meteo summary, syncs greeting, and omits redundant chrome`() {
        val now = 1_766_400_000_000L
        var weatherLongPressed = false
        var cycledToAlarm = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                HomeScreen(
                    settings = LauncherSettings(),
                    pinnedApps = emptyList(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isInert = false,
                    currentTimeMillis = now,
                    greetingResId = R.string.greeting_evening,
                    customGreeting = "Clear Evening Calm",
                    weatherState = WeatherUiState.Ready(
                        WeatherSnapshot(
                            city = "Khulna",
                            temperatureC = 28.0,
                            condition = "Hazy",
                            windKmh = 9.0,
                            updatedAtMillis = now,
                            isDaytime = true,
                            iconCode = null,
                        )
                    ),
                    mediaState = MediaPlaybackUiState.Idle(hasNotificationAccess = false),
                    resumeTrigger = 1,
                    onOpenSettings = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenAllApps = {},
                    onOpenClock = {},
                    onOpenCalendar = {},
                    onOpenWeather = { weatherLongPressed = true },
                    onRefreshWeather = {},
                    onCycleAmbientCard = { cycledToAlarm = true },
                    onOpenMedia = {},
                    onToggleMediaPlayPause = {},
                    onSkipNextMedia = {},
                    onSkipPreviousMedia = {},
                    onOpenPhone = {},
                    onOpenMessages = {},
                    onOpenCamera = {},
                    onOpenFiles = {},
                )
            }
        }

        composeRule.onNodeWithTag("weather_context_row", useUnmergedTree = true)
            .assertExists()
            .performTouchInput { longClick() }
        assertTrue("Expected long pressing weather row to open weather app", weatherLongPressed)
        composeRule.onNodeWithTag("weather_context_row", useUnmergedTree = true)
            .performClick()
        assertTrue("Expected single tap on weather row to switch to alarm", cycledToAlarm)
        composeRule.onNodeWithTag("masthead_greeting_text", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_quick_pills_row", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("all_apps_button", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("swipe_up_trigger", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("PINNED APPS", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `mapOpenMeteoCondition maps WMO codes cloud cover pm25 and visibility accurately`() {
        assertEquals("Fog", mapOpenMeteoCondition(45, 20, 8000.0, 10.0))
        assertEquals("Fog", mapOpenMeteoCondition(48, 90, 500.0, 80.0))
        assertEquals("Rain", mapOpenMeteoCondition(61, 80, 4000.0, 90.0))
        assertEquals("Rain", mapOpenMeteoCondition(80, 50, 9000.0, 20.0))
        assertEquals("Storm", mapOpenMeteoCondition(95, 95, 3000.0, 100.0))
        assertEquals("Cloudy", mapOpenMeteoCondition(3, 40, 4000.0, 90.0))
        assertEquals("Cloudy", mapOpenMeteoCondition(0, 75, 4000.0, 90.0))
        assertEquals("Partly Cloudy", mapOpenMeteoCondition(2, 20, 4000.0, 90.0))
        assertEquals("Partly Cloudy", mapOpenMeteoCondition(0, 35, 10000.0, 15.0))
        assertEquals("Hazy", mapOpenMeteoCondition(0, 10, 10000.0, 55.0))
        assertEquals("Hazy", mapOpenMeteoCondition(1, 20, 4999.0, 20.0))
        assertEquals("Clear", mapOpenMeteoCondition(0, 10, 10000.0, 25.0))
    }

    @Test
    fun `resolveWeatherGlyph differentiates daytime nighttime and hazy conditions`() {
        assertEquals(
            WeatherGlyph.CLEAR_DAY,
            resolveWeatherGlyph(condition = "Sunny", iconCode = 1, isDaytime = true),
        )
        assertEquals(
            WeatherGlyph.CLEAR_NIGHT,
            resolveWeatherGlyph(condition = "Clear", iconCode = 33, isDaytime = false),
        )
        assertEquals(
            WeatherGlyph.PARTLY_CLOUDY_DAY,
            resolveWeatherGlyph(condition = "Partly Sunny", iconCode = 3, isDaytime = true),
        )
        assertEquals(
            WeatherGlyph.PARTLY_CLOUDY_NIGHT,
            resolveWeatherGlyph(condition = "Partly Cloudy", iconCode = 35, isDaytime = false),
        )
        assertEquals(
            WeatherGlyph.FOG,
            resolveWeatherGlyph(condition = "Hazy", iconCode = 0, isDaytime = true),
        )
    }

    @Test
    fun `formatUsageDuration formats hours and minutes cleanly`() {
        assertEquals("0m", formatUsageDuration(0L))
        assertEquals("<1m", formatUsageDuration(15_000L))
        assertEquals("42m", formatUsageDuration(42 * 60_000L))
        assertEquals("2h", formatUsageDuration(120 * 60_000L))
        assertEquals("2h 41m", formatUsageDuration(161 * 60_000L))
    }

    @Test
    fun `ModalBackdropState tracks max open fraction across active modals`() {
        val state = ModalBackdropState()
        assertEquals(0f, state.progress, 0.001f)
        state.update("drawer", 0.42f)
        assertEquals(0.42f, state.progress, 0.001f)
        state.update("actions", 0.85f)
        assertEquals(0.85f, state.progress, 0.001f)
        state.remove("actions")
        assertEquals(0.42f, state.progress, 0.001f)
        state.update("drawer", 0f)
        assertEquals(0f, state.progress, 0.001f)
    }

    @Test
    fun `web search engine templates format queries properly`() {
        val query = "kotlin android"
        val encoded = android.net.Uri.encode(query)
        assertEquals(
            "https://www.google.com/search?q=kotlin%20android",
            WebSearchEngine.GOOGLE.urlTemplate.replace("%s", encoded),
        )
        assertEquals(
            "https://duckduckgo.com/?q=kotlin%20android",
            WebSearchEngine.DUCKDUCKGO.urlTemplate.replace("%s", encoded),
        )
        assertEquals(
            "https://en.wikipedia.org/wiki/Special:Search?search=kotlin%20android",
            WebSearchEngine.WIKIPEDIA.urlTemplate.replace("%s", encoded),
        )
        assertEquals(
            "https://www.youtube.com/results?search_query=kotlin%20android",
            WebSearchEngine.YOUTUBE.urlTemplate.replace("%s", encoded),
        )
    }

    @Test
    fun `ambient card type entries cycle in expected order`() {
        val entries = AmbientCardType.entries
        assertEquals(4, entries.size)
        assertEquals(AmbientCardType.WEATHER, entries[0])
        assertEquals(AmbientCardType.BATTERY, entries[1])
        assertEquals(AmbientCardType.ALARM, entries[2])
        assertEquals(AmbientCardType.AGENDA, entries[3])
    }

    @Test
    fun `quick settings omits removed compact grid switch`() {
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                QuickSettingsSheet(
                    settings = LauncherSettings(),
                    onSaveSettings = {},
                    onOpenDefaultHomeSettings = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("settings_compact_grid_row", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `home screen renders pinned rows page indicator and agenda glance widget`() {
        val now = 1_766_400_000_000L
        val testApps = listOf(
            LauncherApp("Phone", "com.example.phone", "com.example.phone.Main", "1.0", true),
            LauncherApp("Messages", "com.example.sms", "com.example.sms.Main", "1.0", true),
        )
        val testAgenda = listOf(
            AgendaItem(1L, "Design Review", now + 3600_000L, now + 7200_000L, "Studio A"),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                HomeScreen(
                    settings = LauncherSettings(),
                    pinnedApps = testApps,
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isInert = false,
                    currentTimeMillis = now,
                    greetingResId = R.string.greeting_morning,
                    customGreeting = "Morning Clarity.",
                    weatherState = WeatherUiState.Idle,
                    mediaState = MediaPlaybackUiState.Idle(false),
                    activeAmbientCard = AmbientCardType.BATTERY,
                    batterySnapshot = BatterySnapshot(88, true),
                    alarmSnapshot = AlarmSnapshot(now + 10_000_000L, "07:30 AM"),
                    todayAgenda = testAgenda,
                    hasCalendarPermission = true,
                    onOpenSettings = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenAllApps = {},
                    onOpenClock = {},
                    onOpenCalendar = {},
                    onOpenWeather = {},
                    onRefreshWeather = {},
                    onOpenMedia = {},
                    onToggleMediaPlayPause = {},
                    onSkipNextMedia = {},
                    onSkipPreviousMedia = {},
                    onOpenPhone = {},
                    onOpenMessages = {},
                    onOpenCamera = {},
                    onOpenFiles = {},
                )
            }
        }

        composeRule.onNodeWithTag("home_dock_backdrop", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_page_indicator", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_page_dot_0", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_page_dot_1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("home_page_dot_2", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("pinned_apps_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("pinned_app_row_0", useUnmergedTree = true).assertExists()
        // Agenda is integrated cleanly into the masthead without standalone home canvas card clutter
        composeRule.onNodeWithTag("home_agenda_glance_card", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("home_agenda_permission_prompt", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("masthead_upcoming_schedule", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("agenda_event_row_0", useUnmergedTree = true).assertExists()
        // Battery indicator is removed from the masthead even when batterySnapshot is passed
        composeRule.onNodeWithText("88%", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Battery", substring = true, useUnmergedTree = true).assertDoesNotExist()
        // Alarm and calendar alerts moved back to the eyebrow row, not inline beside time/date
        composeRule.onNodeWithTag("masthead_alarm_indicator", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("masthead_calendar_reminder", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `widgets pane renders monthly calendar clock compass weather focus and compact scratchpad`() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        var keepClicked = false
        var editOpened = false
        var weatherOpened = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                WidgetsPane(
                    settings = LauncherSettings(),
                    currentTimeMillis = now,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    displayedYearMonth = 2026 to Calendar.DECEMBER,
                    monthlyAgenda = listOf(
                        AgendaItem(1L, "Team Sync", now + 3600_000L, now + 7200_000L, "Room B"),
                        AgendaItem(2L, "team sync", now + 3600_000L, now + 7200_000L, "Synced Copy"),
                    ),
                    hasCalendarPermission = true,
                    weatherState = WeatherUiState.Ready(
                        WeatherSnapshot(
                            city = "Khulna",
                            temperatureC = 24.0,
                            condition = "Hazy",
                            windKmh = 6.0,
                            updatedAtMillis = now,
                            isDaytime = true,
                            iconCode = null,
                            pm25 = 68.0,
                            hourlyForecast = listOf(
                                HourlyWeatherTick("11a", 25.0, 0),
                                HourlyWeatherTick("12p", 26.0, 1),
                            ),
                        )
                    ),
                    scratchpadNote = "Buy coffee beans",
                    isPageActive = false,
                    onSelectMonth = { _, _ -> },
                    onOpenCalendar = {},
                    onOpenAgendaItem = {},
                    onRequestCalendarPermission = {},
                    onOpenClock = {},
                    onOpenWeather = { weatherOpened = true },
                    onEditScratchpad = { editOpened = true },
                    onOpenKeep = { keepClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("widgets_pane", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_calendar_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_calendar_grid", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Team Sync", useUnmergedTree = true).assertExists()
        // Clock hides alarm readout when no alarm is set
        composeRule.onNodeWithTag("widget_clock_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_clock_alarm_label", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("widget_compass_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_weather_strip", useUnmergedTree = true)
            .assertExists()
            .performScrollTo()
            .performClick()
        assertTrue("Expected weather strip click callback", weatherOpened)
        composeRule.onNodeWithTag("widget_focus_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_scratchpad_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_scratchpad_input", useUnmergedTree = true)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue("Expected compact scratchpad click to open edit sheet", editOpened)
        composeRule.onNodeWithTag("widget_scratchpad_keep_button", useUnmergedTree = true)
            .performScrollTo()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue("Expected Keep button click callback", keepClicked)
    }

    @Test
    fun `deduplicateAgendaItems collapses synced duplicate events and preserves UTC all-day keys`() {
        val localDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val utcAllDay = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 24, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val deduped = deduplicateAgendaItems(
            listOf(
                AgendaItem(1L, "Standup", localDay, localDay + 1800_000L, ""),
                AgendaItem(2L, "  standup  ", localDay + 7200_000L, localDay + 9000_000L, "Duplicate"),
                AgendaItem(3L, "Solstice Holiday", utcAllDay, utcAllDay + 86_400_000L, "", isAllDay = true),
                AgendaItem(4L, "solstice holiday", utcAllDay, utcAllDay + 86_400_000L, "", isAllDay = true),
                AgendaItem(5L, "Standup", localDay + 86_400_000L, localDay + 88_200_000L, ""),
            )
        )
        assertEquals(3, deduped.size)
        assertEquals(1L, deduped[0].id)
        assertEquals(3L, deduped[1].id)
        assertEquals(5L, deduped[2].id)
    }

    @Test
    fun `focus timer widget switches between Pomo 15m and Breath modes`() {
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                FocusTimerWidgetCard(cardShape = SquircleShape(FolioRadii.HeroCard))
            }
        }

        composeRule.onNodeWithText("25:00", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("focus_pomo_auto_toggle", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Manual", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("focus_mode_15m", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("15:00", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("focus_mode_breath", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("02:00", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_focus_toggle_button", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `app drawer eyebrow displays LIBRARY without category or count in browse mode`() {
        val sampleApps = listOf(
            LauncherApp("Reader", "com.example.reader", "Main", "1.0", false, AppCategory.READING),
            LauncherApp("Notes", "com.example.notes", "Main", "1.0", false, AppCategory.PRODUCTIVITY),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                AppDrawerSheet(
                    apps = sampleApps,
                    allApps = sampleApps,
                    totalAppCount = 2,
                    pinnedPackages = emptySet(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    availableCategories = listOf(AppCategory.READING, AppCategory.PRODUCTIVITY),
                    selectedCategory = null,
                    searchQuery = "",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(false, false, false, false, false),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("LIBRARY", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("LIBRARY · ALL APPS", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `wellbeing top apps shows top 3 before expanding and displays limit badge when reached`() {
        var tappedLimitPkg: String? = null
        val snapshot = WellbeingSnapshot(
            totalScreenTimeMillis = 180 * 60_000L,
            hourlyUsageMillis = List(24) { 0L },
            topApps = listOf(
                AppUsageEntry("com.example.one", "AppOne", 60 * 60_000L, 0.35f, null),
                AppUsageEntry("com.example.two", "AppTwo", 45 * 60_000L, 0.25f, null),
                AppUsageEntry("com.example.three", "AppThree", 35 * 60_000L, 0.20f, null),
                AppUsageEntry("com.example.four", "AppFour", 25 * 60_000L, 0.14f, null),
            ),
            updatedAtMillis = 1_766_400_000_000L,
        )
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                WellbeingPane(
                    wellbeingState = WellbeingUiState.Ready(snapshot),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isPageActive = true,
                    appTimeLimits = mapOf("com.example.one" to 30),
                    onRequestUsageAccess = {},
                    onLaunchApp = {},
                    onLaunchPackage = {},
                    onOpenAppLimit = { tappedLimitPkg = it.packageName },
                )
            }
        }

        composeRule.onNodeWithTag("wellbeing_limit_badge_0", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("AppOne", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("AppThree", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("AppFour", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("wellbeing_top_apps_expand_button", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("AppFour", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("wellbeing_app_row_0", useUnmergedTree = true).performClick()
        assertEquals("com.example.one", tappedLimitPkg)
    }

    @Test
    fun `app limit picker sheet invokes preset callback`() {
        var selectedMinutes: Int? = -1
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                SetAppLimitSheet(
                    appLabel = "Reader",
                    currentLimitMinutes = 30,
                    todayUsageMillis = 35 * 60_000L,
                    onSetLimit = { selectedMinutes = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("app_limit_preset_15m", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(15, selectedMinutes)
    }

    @Test
    fun `app limit override sheet invokes continue and pause callbacks`() {
        var continued = false
        var paused = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                AppLimitOverrideSheet(
                    appLabel = "Reader",
                    usedMillis = 35 * 60_000L,
                    limitMinutes = 30,
                    onContinue = { continued = true },
                    onDismiss = { paused = true },
                )
            }
        }
        composeRule.onNodeWithTag("app_limit_override_continue_button", useUnmergedTree = true).performClick()
        assertTrue("Expected continue callback", continued)
        composeRule.onNodeWithTag("app_limit_override_pause_button", useUnmergedTree = true).performClick()
        assertTrue("Expected pause callback", paused)
    }

    @Test
    fun `scratchpad edit sheet supports clear keep and done actions`() {
        var note = "Check milk and oat beans"
        var dismissed = false
        var keepOpened = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                ScratchpadEditSheet(
                    note = note,
                    onNoteChange = { note = it },
                    onOpenKeep = { keepOpened = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithTag("scratchpad_edit_sheet", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("scratchpad_modal_clear_button", useUnmergedTree = true).performClick()
        assertEquals("", note)
        composeRule.onNodeWithTag("scratchpad_modal_keep_button", useUnmergedTree = true).performClick()
        assertTrue("Expected keep action", keepOpened)
        assertTrue("Expected dismiss after keep action", dismissed)
    }

    @Test
    fun `wellbeing pane renders hero screen time hourly chart and top apps`() {
        val snapshot = WellbeingSnapshot(
            totalScreenTimeMillis = 161 * 60_000L,
            hourlyUsageMillis = List(24) { if (it in 9..14) 20 * 60_000L else 0L },
            topApps = listOf(
                AppUsageEntry("com.example.reader", "Reader", 65 * 60_000L, 1.0f, null),
                AppUsageEntry("com.example.mail", "Mail", 32 * 60_000L, 0.49f, null),
            ),
            updatedAtMillis = 1_766_400_000_000L,
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                WellbeingPane(
                    wellbeingState = WellbeingUiState.Ready(snapshot),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isPageActive = true,
                    onRequestUsageAccess = {},
                    onLaunchApp = {},
                    onLaunchPackage = {},
                )
            }
        }

        composeRule.onNodeWithTag("wellbeing_pane", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("2h 41m", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("wellbeing_hourly_chart_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("wellbeing_top_apps_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Reader", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("1h 5m", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `wellbeing pane renders permission prompt when usage access missing`() {
        var requested = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                WellbeingPane(
                    wellbeingState = WellbeingUiState.PermissionRequired,
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isPageActive = true,
                    onRequestUsageAccess = { requested = true },
                    onLaunchApp = {},
                    onLaunchPackage = {},
                )
            }
        }

        composeRule.onNodeWithTag("wellbeing_permission_card", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("wellbeing_grant_button", useUnmergedTree = true).performClick()
        assertTrue("Expected usage access settings callback", requested)
    }

    @Test
    fun `masthead eyebrow displays alarm alert when active`() {
        val now = 1_766_400_000_000L
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                HomeScreen(
                    settings = LauncherSettings(),
                    pinnedApps = emptyList(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isInert = false,
                    currentTimeMillis = now,
                    greetingResId = R.string.greeting_evening,
                    customGreeting = null,
                    weatherState = WeatherUiState.Idle,
                    mediaState = MediaPlaybackUiState.Idle(false),
                    activeAmbientCard = AmbientCardType.ALARM,
                    alarmSnapshot = AlarmSnapshot(now + 10_000_000L, "07:30 AM"),
                    todayAgenda = emptyList(),
                    hasCalendarPermission = true,
                    onOpenSettings = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenAllApps = {},
                    onOpenClock = {},
                    onOpenCalendar = {},
                    onOpenWeather = {},
                    onRefreshWeather = {},
                    onOpenMedia = {},
                    onToggleMediaPlayPause = {},
                    onSkipNextMedia = {},
                    onSkipPreviousMedia = {},
                    onOpenPhone = {},
                    onOpenMessages = {},
                    onOpenCamera = {},
                    onOpenFiles = {},
                )
            }
        }

        composeRule.onNode(
            hasText("07:30 AM", substring = true) and hasAnyAncestor(hasTestTag("weather_context_row")),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `masthead eyebrow displays calendar alert when active`() {
        val now = 1_766_400_000_000L
        val testAgenda = listOf(
            AgendaItem(1L, "Design Review", now + 3600_000L, now + 7200_000L, "Studio A"),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                HomeScreen(
                    settings = LauncherSettings(),
                    pinnedApps = emptyList(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isInert = false,
                    currentTimeMillis = now,
                    greetingResId = R.string.greeting_morning,
                    customGreeting = null,
                    weatherState = WeatherUiState.Idle,
                    mediaState = MediaPlaybackUiState.Idle(false),
                    activeAmbientCard = AmbientCardType.AGENDA,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    todayAgenda = testAgenda,
                    hasCalendarPermission = true,
                    onOpenSettings = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenAllApps = {},
                    onOpenClock = {},
                    onOpenCalendar = {},
                    onOpenWeather = {},
                    onRefreshWeather = {},
                    onOpenMedia = {},
                    onToggleMediaPlayPause = {},
                    onSkipNextMedia = {},
                    onSkipPreviousMedia = {},
                    onOpenPhone = {},
                    onOpenMessages = {},
                    onOpenCamera = {},
                    onOpenFiles = {},
                )
            }
        }

        composeRule.onNode(
            hasText("Design Review", substring = true) and hasAnyAncestor(hasTestTag("weather_context_row")),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `contextual fallback greeting produces balanced playful quip`() {
        val quip = buildContextualFallbackGreeting(
            timeMillis = 1_766_400_000_000L,
            hourOfDay = 9,
            weatherCondition = "Hazy",
            temperatureC = 26.0,
            hasUpcomingEvent = false,
        )
        assertTrue("Expected non-blank greeting quip", quip.isNotBlank())
        assertTrue("Expected not to be literal 'Hazy Wednesday Morning'", !quip.equals("Hazy Wednesday Morning", ignoreCase = true))
        val (line1, line2) = formatTwoLineGreetingLines(quip)
        assertTrue("Expected non-blank first line", line1.isNotBlank())
        assertTrue("Expected balanced two lines for multi-word quip", line2.isNotBlank())

        val (commaL1, commaL2) = formatTwoLineGreetingLines("Soft light, steady focus")
        assertEquals("Soft light,", commaL1)
        assertEquals("steady focus", commaL2)
    }

    @Test
    fun `masthead top section maintains ordered vertical hierarchy and 48dp touch targets`() {
        val now = 1_766_400_000_000L
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                HomeScreen(
                    settings = LauncherSettings(),
                    pinnedApps = emptyList(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    isInert = false,
                    currentTimeMillis = now,
                    greetingResId = R.string.greeting_morning,
                    customGreeting = "Soft light, steady focus",
                    weatherState = WeatherUiState.Ready(
                        WeatherSnapshot(
                            city = "Khulna",
                            temperatureC = 27.0,
                            condition = "Clear",
                            windKmh = 6.0,
                            updatedAtMillis = now,
                            isDaytime = true,
                            iconCode = null,
                        )
                    ),
                    mediaState = MediaPlaybackUiState.Idle(false),
                    onOpenSettings = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenAllApps = {},
                    onOpenClock = {},
                    onOpenCalendar = {},
                    onOpenWeather = {},
                    onRefreshWeather = {},
                    onOpenMedia = {},
                    onToggleMediaPlayPause = {},
                    onSkipNextMedia = {},
                    onSkipPreviousMedia = {},
                    onOpenPhone = {},
                    onOpenMessages = {},
                    onOpenCamera = {},
                    onOpenFiles = {},
                )
            }
        }

        val eyebrow = composeRule.onNodeWithTag("weather_context_row", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val greeting = composeRule.onNodeWithTag("masthead_greeting_text", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val time = composeRule.onNodeWithTag("masthead_time_row", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val date = composeRule.onNodeWithTag("masthead_date_row", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val dateText = composeRule.onNodeWithTag("masthead_date_text", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val media = composeRule.onNodeWithTag("masthead_media_row", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val mediaText = composeRule.onNodeWithTag("masthead_media_text", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("masthead_media_waveform_button", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)

        assertTrue("Expected greeting below eyebrow", greeting.top > eyebrow.top)
        assertTrue("Expected time touch bounds >= greeting bottom", time.top >= greeting.bottom - 1f)
        assertTrue("Expected non-overlapping time and date touch bounds", date.top >= time.bottom - 1f)
        assertTrue("Expected media touch bounds below date visual text", media.top > dateText.bottom)
        assertTrue("Expected media text below date text with clean gap", mediaText.top > dateText.bottom)
    }

    @Test
    fun `strict displayLabel filter rejects package category and class name and ranks prefix first`() {
        val apps = listOf(
            LauncherApp("My Maps", "com.google.android.apps.maps", "MapsMain", "1.0", false, AppCategory.TRAVEL),
            LauncherApp("Maps", "com.google.android.apps.mapslite", "LiteMain", "1.0", false, AppCategory.TRAVEL),
            LauncherApp("Gmail", "com.google.android.gm", "MailActivity", "1.0", false, AppCategory.PRODUCTIVITY),
            LauncherApp("Browser", "com.example.web", "WebMain", "1.0", false, AppCategory.UTILITIES, customLabel = "Arc Maps"),
        )

        // Package name must never match
        assertTrue(filterAndSortAppsByDisplayLabel(apps, "com.google").isEmpty())
        // Category label must never match
        assertTrue(filterAndSortAppsByDisplayLabel(apps, "Productivity").isEmpty())
        // Class name must never match
        assertTrue(filterAndSortAppsByDisplayLabel(apps, "MailActivity").isEmpty())

        // Prefix match sorts first, then alphabetical including custom rename displayLabel
        val matches = filterAndSortAppsByDisplayLabel(apps, "maps")
        assertEquals(listOf("Maps", "Arc Maps", "My Maps"), matches.map { it.displayLabel })
    }

    @Test
    fun `predictive launch scoring weights circular hour window day type and recency`() {
        val hour = 60L * 60L * 1000L
        val exactMatch = scoreForegroundLaunchEvent(
            eventHour = 0,
            eventIsWeekend = false,
            ageMillis = 2 * hour,
            currentHour = 23, // midnight wrap diff = 1
            currentIsWeekend = false,
        )
        val distantHour = scoreForegroundLaunchEvent(
            eventHour = 12,
            eventIsWeekend = false,
            ageMillis = 2 * hour,
            currentHour = 23,
            currentIsWeekend = false,
        )
        val wrongDayType = scoreForegroundLaunchEvent(
            eventHour = 0,
            eventIsWeekend = true,
            ageMillis = 2 * hour,
            currentHour = 23,
            currentIsWeekend = false,
        )
        val oldEvent = scoreForegroundLaunchEvent(
            eventHour = 0,
            eventIsWeekend = false,
            ageMillis = 10 * 24 * hour,
            currentHour = 23,
            currentIsWeekend = false,
        )

        assertTrue("Expected wrap-around +/-1h to outscore distant hour", exactMatch > distantHour)
        assertTrue("Expected matching weekday/weekend to outscore opposite day type", exactMatch > wrongDayType)
        assertTrue("Expected recent launch to outscore 10-day-old launch", exactMatch > oldEvent)
    }

    @Test
    fun `resolveTopPredictiveApps prioritizes scores then pinned then most used up to 4`() {
        val a = LauncherApp("Alpha", "pkg.a", "Main", "1.0", false)
        val b = LauncherApp("Beta", "pkg.b", "Main", "1.0", false)
        val c = LauncherApp("Gamma", "pkg.c", "Main", "1.0", false)
        val d = LauncherApp("Delta", "pkg.d", "Main", "1.0", false)
        val e = LauncherApp("Epsilon", "pkg.e", "Main", "1.0", false)

        val result = resolveTopPredictiveApps(
            installedApps = listOf(a, b, c, d, e),
            scores = mapOf("pkg.e" to 9.5f, "pkg.c" to 4.2f),
            pinnedPackages = listOf("pkg.b", "pkg.e"),
            mostUsedPackages = listOf("pkg.d", "pkg.a"),
            limit = 4,
        )
        assertEquals(listOf("pkg.e", "pkg.c", "pkg.b", "pkg.d"), result.map { it.packageName })
    }

    @Test
    fun `app drawer renders horizontal suggested row when icons are enabled without boxes and launches first on IME search`() {
        val apps = listOf(
            LauncherApp("Alpha", "pkg.a", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Beta", "pkg.b", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Gamma", "pkg.c", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Delta", "pkg.d", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Echo", "pkg.e", "Main", "1.0", false, AppCategory.UTILITIES),
        )
        val topUsage = listOf(
            AppUsageEntry("pkg.e", "Echo", 60 * 60_000L, 0.5f, apps.last()),
        )
        var launchedPkg: String? = null
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                AppDrawerSheet(
                    apps = apps,
                    allApps = apps,
                    totalAppCount = apps.size,
                    pinnedPackages = emptySet(),
                    showAppIcons = true,
                    dotMatrixIcons = emptyMap(),
                    topApps = topUsage,
                    predictiveSuggestions = apps.take(4),
                    availableCategories = listOf(AppCategory.UTILITIES),
                    selectedCategory = null,
                    searchQuery = "",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(false, false, false, false, false),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = { launchedPkg = it.packageName },
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("MOST USED TODAY", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_suggested_row", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suggested_first_inverted", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_suggested_list", useUnmergedTree = true).assertDoesNotExist()
        val firstBounds = composeRule.onNodeWithTag("drawer_suggested_tile_pkg.a", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .fetchSemanticsNode().boundsInRoot
        val secondBounds = composeRule.onNodeWithTag("drawer_suggested_tile_pkg.b", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Expected horizontal equal-row layout", secondBounds.left > firstBounds.left && kotlin.math.abs(secondBounds.top - firstBounds.top) < 4f)

        composeRule.onNodeWithTag("drawer_search_input").performImeAction()
        assertEquals("pkg.a", launchedPkg)
    }

    @Test
    fun `app drawer highlights first suggestion with inverted box when searching and hides web chips when apps match`() {
        val apps = listOf(
            LauncherApp("Alpha", "com.google.alpha", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Beta", "com.google.beta", "Main", "1.0", false, AppCategory.UTILITIES),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                AppDrawerSheet(
                    apps = apps,
                    allApps = apps,
                    totalAppCount = apps.size,
                    pinnedPackages = emptySet(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    predictiveSuggestions = apps,
                    availableCategories = listOf(AppCategory.UTILITIES),
                    selectedCategory = null,
                    searchQuery = "Al",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(false, false, false, false, false),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("drawer_suggested_list", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suggested_first_inverted", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suggested_row", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_web_search_chips", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `app drawer highlights first suggestion tile with inverted box when searching with icons enabled`() {
        val apps = listOf(
            LauncherApp("Alpha", "pkg.a", "Main", "1.0", false, AppCategory.UTILITIES),
            LauncherApp("Alto", "pkg.b", "Main", "1.0", false, AppCategory.UTILITIES),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                AppDrawerSheet(
                    apps = apps,
                    allApps = apps,
                    totalAppCount = apps.size,
                    pinnedPackages = emptySet(),
                    showAppIcons = true,
                    dotMatrixIcons = emptyMap(),
                    predictiveSuggestions = apps,
                    availableCategories = listOf(AppCategory.UTILITIES),
                    selectedCategory = null,
                    searchQuery = "Al",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(false, false, false, false, false),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("drawer_suggested_row", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suggested_first_inverted", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_suggested_tile_pkg.a", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `app drawer empty package query shows web fallback and Enter is a no-op`() {
        val apps = listOf(
            LauncherApp("Gmail", "com.google.android.gm", "Main", "1.0", false, AppCategory.PRODUCTIVITY),
            LauncherApp("Maps", "com.google.android.apps.maps", "Main", "1.0", false, AppCategory.TRAVEL),
        )
        var launched = false
        var askedGemini = false
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                AppDrawerSheet(
                    apps = emptyList(),
                    allApps = apps,
                    totalAppCount = apps.size,
                    pinnedPackages = emptySet(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    availableCategories = listOf(AppCategory.PRODUCTIVITY, AppCategory.TRAVEL),
                    selectedCategory = null,
                    searchQuery = "com.google",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(false, false, false, false, false),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = { launched = true },
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = { askedGemini = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("drawer_app_com.google.android.gm", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("drawer_web_fallback_google", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("drawer_web_search_chips", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("drawer_search_input").performImeAction()
        assertTrue("Expected no app launch on empty match", !launched)
        assertTrue("Expected Enter not to launch Gemini on empty match", !askedGemini)
    }

    @Test
    fun `breath cadence computes continuous inhale hold and exhale curves over 12s cycle`() {
        val inhaleStart = computeBreathCadence(0L, isRunning = true, idlePulse = 0f, reducedMotion = false)
        val inhaleMid = computeBreathCadence(2_000L, isRunning = true, idlePulse = 0f, reducedMotion = false)
        val holdMid = computeBreathCadence(6_000L, isRunning = true, idlePulse = 0f, reducedMotion = false)
        val exhaleMid = computeBreathCadence(10_000L, isRunning = true, idlePulse = 0f, reducedMotion = false)

        assertEquals(0, inhaleStart.phaseIndex)
        assertTrue("Expected smooth expansion rising during inhale", inhaleMid.expansion > inhaleStart.expansion)
        assertEquals(1, holdMid.phaseIndex)
        assertTrue("Expected buoyant plateau and hold shimmer during hold", holdMid.expansion >= 1f && holdMid.holdShimmer > 0.4f)
        assertEquals(2, exhaleMid.phaseIndex)
        assertTrue("Expected exhale ripple and mid contraction", exhaleMid.exhaleRipple > 0.4f && exhaleMid.expansion in 0.4f..0.6f)
    }

    @Test
    fun `pomodoro escapement angle and focus lock factor reflect mechanical snap and flow convergence`() {
        val secStart = computeEscapementSecondAngle(1_000L)
        val secMidTick = computeEscapementSecondAngle(1_240L)
        val secHeld = computeEscapementSecondAngle(1_800L)
        assertEquals(6f, secStart, 0.01f)
        assertEquals(12f, secMidTick, 0.01f)
        assertEquals(12f, secHeld, 0.01f)

        val idleLock = computeFocusLockFactor(progress = 0f, isRunning = false)
        val activeStartLock = computeFocusLockFactor(progress = 0f, isRunning = true)
        val deepFlowLock = computeFocusLockFactor(progress = 0.9f, isRunning = true)
        assertTrue("Expected active Focus mode to lock tighter than idle", activeStartLock > idleLock)
        assertTrue("Expected deeper Focus progress to tighten alignment further", deepFlowLock > activeStartLock)
    }

    @Test
    fun `focus timer card renders dedicated animation canvas and steps through breath phases when started`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                FocusTimerWidgetCard(cardShape = SquircleShape(FolioRadii.HeroCard))
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("focus_ambient_backdrop", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("focus_animation_canvas", useUnmergedTree = true).assertExists()

        // Switch to Breath and start the somatic 4-4-4 cycle
        composeRule.onNodeWithTag("focus_mode_breath", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.onNodeWithText("02:00", useUnmergedTree = true).assertExists()

        composeRule.onNodeWithTag("widget_focus_toggle_button", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithText("INHALE", useUnmergedTree = true).assertExists()

        // Advance into Hold (4s..8s) and then Exhale (8s..12s)
        composeRule.mainClock.advanceTimeBy(4_500)
        composeRule.onNodeWithText("HOLD", useUnmergedTree = true).assertExists()
        composeRule.mainClock.advanceTimeBy(4_000)
        composeRule.onNodeWithText("EXHALE", useUnmergedTree = true).assertExists()

        // Pause and verify Reset button appears with >= 48dp touch target
        composeRule.onNodeWithTag("widget_focus_toggle_button", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("widget_focus_reset_button", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("02:00", useUnmergedTree = true).assertExists()
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `dot matrix icon extractor preserves white foreground on colored sky blue background`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcBitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(srcBitmap)
        // Full sky-blue carrier background with a bold white cross subject in the center
        canvas.drawColor(0xFF2896F0.toInt())
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(22f, 44f, 90f, 68f, whitePaint)
        canvas.drawRect(44f, 22f, 68f, 90f, whitePaint)

        val lightOut = AppIconRepository.renderDotMatrixBitmap(
            drawable = BitmapDrawable(context.resources, srcBitmap),
            isDark = false,
        )
        val darkOut = AppIconRepository.renderDotMatrixBitmap(
            drawable = BitmapDrawable(context.resources, srcBitmap),
            isDark = true,
        )

        var centerDarkInkPixels = 0
        var centerLightInkPixels = 0
        for (y in 40 until 88) {
            for (x in 40 until 88) {
                val lp = lightOut.getPixel(x, y)
                if ((lp ushr 24) > 120 && (lp and 0x00FFFFFF) == 0x1A1A18) centerDarkInkPixels++
                val dp = darkOut.getPixel(x, y)
                if ((dp ushr 24) > 120 && (dp and 0x00FFFFFF) == 0xF2EFE9) centerLightInkPixels++
            }
        }
        assertTrue("Expected white cross on blue badge to render center dots on light theme", centerDarkInkPixels > 120)
        assertTrue("Expected white cross on blue badge to render center dots on dark theme", centerLightInkPixels > 120)

        // Also verify rounded-badge white subject over transparent corners
        val badgeBitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val badgeCanvas = Canvas(badgeBitmap)
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2896F0.toInt()
            style = Paint.Style.FILL
        }
        badgeCanvas.drawRoundRect(RectF(8f, 8f, 104f, 104f), 26f, 26f, bluePaint)
        badgeCanvas.drawRect(30f, 46f, 82f, 66f, whitePaint)
        badgeCanvas.drawRect(46f, 30f, 66f, 82f, whitePaint)
        val badgeOut = AppIconRepository.renderDotMatrixBitmap(
            drawable = BitmapDrawable(context.resources, badgeBitmap),
            isDark = false,
        )
        var badgeDots = 0
        for (y in 38 until 90) {
            for (x in 38 until 90) {
                val bp = badgeOut.getPixel(x, y)
                if ((bp ushr 24) > 120 && (bp and 0x00FFFFFF) == 0x1A1A18) badgeDots++
            }
        }
        assertTrue("Expected white cross inside rounded blue badge to retain center dots", badgeDots > 80)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `dot matrix icon renders wide geometric logo sharply without monogram replacement or empty background`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Wide horizontal geometric bar on transparent background: must keep exact bar geometry, zero monogram
        val wideLogo = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(wideLogo)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(6f, 48f, 106f, 62f, paint) // width 100, height 14

        val wideOut = AppIconRepository.renderDotMatrixBitmap(
            drawable = BitmapDrawable(context.resources, wideLogo),
            isDark = true,
        )
        var upperRegionPixels = 0
        var centerBandPixels = 0
        for (y in 0 until wideOut.height) {
            for (x in 0 until wideOut.width) {
                if ((wideOut.getPixel(x, y) ushr 24) > 100) {
                    if (y < 48) upperRegionPixels++
                    if (y in 64 until 100) centerBandPixels++
                }
            }
        }
        assertEquals("Empty upper background must stay completely clean (no monogram or gray wash)", 0, upperRegionPixels)
        assertTrue("Wide horizontal bar must render crisp dots across center band", centerBandPixels > 120)

        // Distinct non-matching corner full-bleed illustration keeps full silhouette intact
        val fullBleed = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val fullCanvas = Canvas(fullBleed)
        fullCanvas.drawRect(0f, 0f, 56f, 56f, Paint().apply { color = 0xFF222222.toInt() })
        fullCanvas.drawRect(56f, 0f, 112f, 56f, Paint().apply { color = 0xFFDDDDDD.toInt() })
        fullCanvas.drawRect(0f, 56f, 56f, 112f, Paint().apply { color = 0xFF992222.toInt() })
        fullCanvas.drawRect(56f, 56f, 112f, 112f, Paint().apply { color = 0xFF2266AA.toInt() })
        val fullOut = AppIconRepository.renderDotMatrixBitmap(
            drawable = BitmapDrawable(context.resources, fullBleed),
            isDark = false,
        )
        var filledDots = 0
        for (y in 0 until fullOut.height) {
            for (x in 0 until fullOut.width) {
                if ((fullOut.getPixel(x, y) ushr 24) > 120) filledDots++
            }
        }
        assertTrue("Full-bleed illustration with mismatched corners should render grayscale dots", filledDots > 500)
    }

    @Test
    fun `weather dot icon composes across clear rain storm and snow states`() {
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                val ink = FolioThemeTokens.palette.inkPrimary
                Row {
                    WeatherDotIcon(style = WeatherVisualStyle(WeatherGlyph.CLEAR_DAY, ink))
                    WeatherDotIcon(style = WeatherVisualStyle(WeatherGlyph.RAIN, ink))
                    WeatherDotIcon(style = WeatherVisualStyle(WeatherGlyph.STORM, ink))
                    WeatherDotIcon(style = WeatherVisualStyle(WeatherGlyph.SNOW, ink))
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `drawer renders alphabet rail and scrollable pill strip safely`() {
        val letterApps = listOf(
            "Alpha", "Beta", "Calendar", "Docs", "Files", "Gallery",
            "Notes", "Phone", "Reader", "Settings", "Terminal", "Weather",
        ).mapIndexed { index, label ->
            LauncherApp(
                label = label,
                packageName = "com.example.app$index",
                className = "com.example.Main",
                versionName = "1.0",
                isSystemApp = false,
                category = AppCategory.UTILITIES,
            )
        }
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                AppDrawerSheet(
                    apps = letterApps,
                    allApps = letterApps,
                    totalAppCount = letterApps.size,
                    pinnedPackages = emptySet(),
                    showAppIcons = false,
                    dotMatrixIcons = emptyMap(),
                    availableCategories = listOf(
                        AppCategory.SOCIAL,
                        AppCategory.PRODUCTIVITY,
                        AppCategory.MEDIA,
                        AppCategory.READING,
                        AppCategory.UTILITIES,
                    ),
                    selectedCategory = null,
                    searchQuery = "",
                    searchScope = SearchScope.ALL,
                    searchPermissions = UniversalSearchPermissions(
                        hasContacts = false,
                        hasNotifications = false,
                        hasSms = false,
                        hasCalendar = false,
                        hasAllFilesAccess = false,
                    ),
                    universalResults = UniversalSearchResults(),
                    isUniversalSearching = false,
                    isLoading = false,
                    onSelectCategory = {},
                    onSelectSearchScope = {},
                    onSearchQueryChange = {},
                    onClearSearch = {},
                    onLaunchApp = {},
                    onAppLongPress = {},
                    onOpenContact = {},
                    onOpenNotification = {},
                    onOpenSms = {},
                    onPinWidget = {},
                    onOpenFile = {},
                    onOpenCalendarEvent = {},
                    onRequestContactsPermission = {},
                    onRequestNotificationAccess = {},
                    onRequestSmsPermission = {},
                    onRequestCalendarPermission = {},
                    onRequestAllFilesAccess = {},
                    onAskGemini = {},
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("drawer_alphabet_rail", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("drawer_category_pills", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `app actions sheet composes cleanly over home screen without shared element transition`() {
        val sampleApp = LauncherApp("Mail", "com.example.mail", "com.example.mail.Main", "1.0", false)
        val backdrop = ModalBackdropState()
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                CompositionLocalProvider(
                    com.example.ui.components.LocalModalBackdropState provides backdrop,
                ) {
                    HomeScreen(
                        settings = LauncherSettings(),
                        pinnedApps = listOf(sampleApp),
                        showAppIcons = false,
                        dotMatrixIcons = emptyMap(),
                        isInert = true,
                        currentTimeMillis = 1_766_400_000_000L,
                        greetingResId = R.string.greeting_morning,
                        customGreeting = "Quiet dusk, clear mind",
                        weatherState = WeatherUiState.Idle,
                        mediaState = MediaPlaybackUiState.Idle(false),
                        activeAmbientCard = AmbientCardType.BATTERY,
                        batterySnapshot = BatterySnapshot(90, false),
                        alarmSnapshot = AlarmSnapshot(null, null),
                        onOpenSettings = {},
                        onLaunchApp = {},
                        onAppLongPress = {},
                        onOpenAllApps = {},
                        onOpenClock = {},
                        onOpenCalendar = {},
                        onOpenWeather = {},
                        onRefreshWeather = {},
                        onOpenMedia = {},
                        onToggleMediaPlayPause = {},
                        onSkipNextMedia = {},
                        onSkipPreviousMedia = {},
                        onOpenPhone = {},
                        onOpenMessages = {},
                        onOpenCamera = {},
                        onOpenFiles = {},
                    )
                    AppActionsSheet(
                        app = sampleApp,
                        isPinned = true,
                        pinnedCount = 1,
                        shortcutsState = AppShortcutsState.Empty,
                        showAppIcons = false,
                        appIcon = null,
                        onOpenApp = {},
                        onLaunchShortcut = {},
                        onOpenDefaultHomeSettings = {},
                        onTogglePin = {},
                        onChangeCategory = {},
                        onOpenAppInfo = {},
                        onShareApp = {},
                        onUninstallApp = {},
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("pinned_app_row_0", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("app_actions_sheet_title", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `widget supported sizes match exact specification and 4-column grid packs cleanly`() {
        assertEquals(
            listOf(WidgetSize(4, 4), WidgetSize(4, 3), WidgetSize(4, 2), WidgetSize(2, 2)),
            FolioWidgetType.CALENDAR.supportedSizes,
        )
        assertEquals(
            listOf(WidgetSize(2, 2), WidgetSize(1, 2), WidgetSize(2, 3), WidgetSize(2, 4)),
            FolioWidgetType.CLOCK.supportedSizes,
        )
        assertEquals(
            listOf(WidgetSize(1, 1), WidgetSize(1, 2), WidgetSize(2, 2), WidgetSize(2, 3), WidgetSize(2, 4)),
            FolioWidgetType.COMPASS.supportedSizes,
        )
        assertEquals(
            listOf(WidgetSize(2, 2), WidgetSize(2, 4)),
            FolioWidgetType.TIMER.supportedSizes,
        )
        assertEquals(
            listOf(WidgetSize(2, 4), WidgetSize(1, 4), WidgetSize(1, 3), WidgetSize(1, 2), WidgetSize(1, 1)),
            FolioWidgetType.NOTE.supportedSizes,
        )
        assertEquals(
            listOf(
                WidgetSize(4, 4),
                WidgetSize(3, 4),
                WidgetSize(2, 4),
                WidgetSize(1, 4),
                WidgetSize(2, 3),
                WidgetSize(2, 2),
                WidgetSize(1, 2),
            ),
            FolioWidgetType.WEATHER.supportedSizes,
        )
        assertEquals(
            listOf(WidgetSize(1, 1), WidgetSize(1, 2), WidgetSize(1, 3), WidgetSize(1, 4)),
            FolioWidgetType.GOOGLE_SEARCH.supportedSizes,
        )

        val custom = listOf(
            WidgetPlacementConfig(FolioWidgetType.CALENDAR, WidgetSize(4, 3), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.CLOCK, WidgetSize(1, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.COMPASS, WidgetSize(1, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.NOTE, WidgetSize(1, 4), enabled = false),
        )
        val grid = packWidgetsIntoGrid(custom, columns = 4)
        assertEquals(3, grid.placements.size)
        val cal = grid.placements.first { it.config.type == FolioWidgetType.CALENDAR }
        val clock = grid.placements.first { it.config.type == FolioWidgetType.CLOCK }
        val compass = grid.placements.first { it.config.type == FolioWidgetType.COMPASS }
        assertEquals(0, cal.row)
        assertEquals(0, cal.col)
        assertEquals(4, clock.row)
        assertEquals(0, clock.col)
        assertEquals(4, compass.row)
        assertEquals(2, compass.col)
        assertEquals(5, grid.totalRows)

        val reordered = moveWidgetToIndex(custom, FolioWidgetType.COMPASS, 0)
        assertEquals(FolioWidgetType.COMPASS, reordered.first().type)
    }

    @Test
    fun `holding any widget enters inline edit mode with grab handles and resizing works`() {
        var openedSearch = false
        var resizedType: FolioWidgetType? = null
        var resizedSize: WidgetSize? = null
        val configs = listOf(
            WidgetPlacementConfig(FolioWidgetType.GOOGLE_SEARCH, WidgetSize(1, 1), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.CLOCK, WidgetSize(1, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.COMPASS, WidgetSize(1, 1), enabled = true),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                WidgetsPane(
                    settings = LauncherSettings(),
                    currentTimeMillis = 1_766_400_000_000L,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    displayedYearMonth = 2026 to Calendar.DECEMBER,
                    monthlyAgenda = emptyList(),
                    hasCalendarPermission = false,
                    weatherState = WeatherUiState.Idle,
                    scratchpadNote = "",
                    isPageActive = true,
                    widgetConfigs = configs,
                    onSelectMonth = { _, _ -> },
                    onOpenCalendar = {},
                    onOpenAgendaItem = {},
                    onRequestCalendarPermission = {},
                    onOpenClock = {},
                    onOpenWeather = {},
                    onOpenGoogleSearch = { openedSearch = true },
                    onResizeWidget = { type, newSize ->
                        resizedType = type
                        resizedSize = newSize
                    },
                    onEditScratchpad = {},
                    onOpenKeep = {},
                )
            }
        }

        // Verify 1x1 widget has strict 1:1 square bounds (height == width) for perfect circle
        val searchBounds = composeRule.onNodeWithTag("widget_google_search_card", useUnmergedTree = true)
            .assertExists()
            .getBoundsInRoot()
        assertEquals(searchBounds.width.value, searchBounds.height.value, 0.5f)

        // Normal tap launches search
        composeRule.onNodeWithTag("widget_google_search_card", useUnmergedTree = true).performClick()
        assertTrue("Expected tapping Google Search widget to invoke search callback", openedSearch)

        // Holding (long-clicking) any widget activates inline Edit Mode directly with grab handles
        composeRule.onNodeWithTag("widget_google_search_card", useUnmergedTree = true)
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("widgets_edit_done_button", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("widget_resize_handle_google_search", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("widget_resize_width_handle_google_search", useUnmergedTree = true)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performTouchInput {
                swipe(
                    start = center,
                    end = center + Offset(360f, 0f),
                    durationMillis = 300L,
                )
            }
        composeRule.waitForIdle()

        assertEquals(FolioWidgetType.GOOGLE_SEARCH, resizedType)
        assertTrue("Expected dragging width grab handle to expand 1x1 Google Search widget", (resizedSize?.cols ?: 0) > 1)
    }

    @Test
    fun `inline widget edit mode supports hiding restoring resetting and exiting cleanly`() {
        var toggledType: FolioWidgetType? = null
        var resetCalled = false
        val configs = listOf(
            WidgetPlacementConfig(FolioWidgetType.CLOCK, WidgetSize(1, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.COMPASS, WidgetSize(1, 1), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.NOTE, WidgetSize(1, 2), enabled = false),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                WidgetsPane(
                    settings = LauncherSettings(),
                    currentTimeMillis = 1_766_400_000_000L,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    displayedYearMonth = 2026 to Calendar.DECEMBER,
                    monthlyAgenda = emptyList(),
                    hasCalendarPermission = false,
                    weatherState = WeatherUiState.Idle,
                    scratchpadNote = "",
                    isPageActive = true,
                    widgetConfigs = configs,
                    onSelectMonth = { _, _ -> },
                    onOpenCalendar = {},
                    onOpenAgendaItem = {},
                    onRequestCalendarPermission = {},
                    onOpenClock = {},
                    onOpenWeather = {},
                    onToggleWidgetEnabled = { toggledType = it },
                    onResetWidgetLayout = { resetCalled = true },
                    onEditScratchpad = {},
                    onOpenKeep = {},
                )
            }
        }

        // Hold Clock widget to enter edit mode
        composeRule.onNodeWithTag("widget_clock_card", useUnmergedTree = true)
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        // Hidden widgets tray renders disabled Note widget and allows restoring it
        composeRule.onNodeWithTag("widgets_hidden_tray", useUnmergedTree = true).performScrollTo().assertExists()
        composeRule.onNodeWithTag("widget_edit_show_note", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(FolioWidgetType.NOTE, toggledType)

        // Reset button triggers layout reset
        composeRule.onNodeWithTag("widgets_edit_reset_button", useUnmergedTree = true)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue("Expected Reset pill to invoke onResetWidgetLayout", resetCalled)

        // Done exits inline edit mode
        composeRule.onNodeWithTag("widgets_edit_done_button", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("widgets_edit_done_button", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `google search modal submits query`() {
        var submittedQuery: String? = null
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                GoogleSearchSheet(
                    onSubmitQuery = { submittedQuery = it },
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithTag("google_search_sheet", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("google_search_modal_input", useUnmergedTree = true)
            .performTextInput("pixel minimal launcher")
        composeRule.onNodeWithTag("google_search_modal_submit", useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals("pixel minimal launcher", submittedQuery)
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `adaptive icon foreground layer is extracted directly by hierarchical dot matrix engine`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fgBitmap = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        val fgCanvas = Canvas(fgBitmap)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        fgCanvas.drawRect(28f, 48f, 84f, 64f, whitePaint)
        fgCanvas.drawRect(48f, 28f, 64f, 84f, whitePaint)

        val adaptive = AdaptiveIconDrawable(
            ColorDrawable(0xFF1E88E5.toInt()),
            BitmapDrawable(context.resources, fgBitmap),
        )
        val out = AppIconRepository.renderDotMatrixBitmap(drawable = adaptive, isDark = false)
        var centerDots = 0
        var cornerDots = 0
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                if ((out.getPixel(x, y) ushr 24) > 120) {
                    if (x in 56 until 104 && y in 56 until 104) centerDots++
                    if (x < 24 && y < 24) cornerDots++
                }
            }
        }
        assertTrue("Expected adaptive foreground cross to render bold center dots", centerDots > 120)
        assertEquals("Expected adaptive background carrier to stay completely clean", 0, cornerDots)
    }

    @Test
    fun `clock widget omits header with enlarged dial and google search renders vector logo`() {
        val configs = listOf(
            WidgetPlacementConfig(FolioWidgetType.CLOCK, WidgetSize(2, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.GOOGLE_SEARCH, WidgetSize(1, 4), enabled = true),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = true) {
                WidgetsPane(
                    settings = LauncherSettings(),
                    currentTimeMillis = 1_766_400_000_000L,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    displayedYearMonth = 2026 to Calendar.DECEMBER,
                    monthlyAgenda = emptyList(),
                    hasCalendarPermission = false,
                    weatherState = WeatherUiState.Idle,
                    scratchpadNote = "",
                    isPageActive = true,
                    widgetConfigs = configs,
                    onSelectMonth = { _, _ -> },
                    onOpenCalendar = {},
                    onOpenAgendaItem = {},
                    onRequestCalendarPermission = {},
                    onOpenClock = {},
                    onOpenWeather = {},
                    onOpenGoogleSearch = {},
                    onEditScratchpad = {},
                    onOpenKeep = {},
                )
            }
        }

        // Clock header removed and dial enlarged to fill 2x2 square card
        composeRule.onNodeWithText("CLOCK", useUnmergedTree = true).assertDoesNotExist()
        val dialBounds = composeRule.onNodeWithTag("widget_clock_dial_canvas", useUnmergedTree = true)
            .assertExists()
            .getBoundsInRoot()
        assertTrue(
            "Expected enlarged 2x2 analog clock dial >= 120.dp (was ${dialBounds.width})",
            dialBounds.width >= 120.dp,
        )

        // Google Search bar shows proper vector Google logo mark without "G." text
        composeRule.onNodeWithTag("widget_google_logo", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("G", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `widget edit mode allows scrolling via regular swipe and moves only after press and hold`() {
        var movedWidget: FolioWidgetType? = null
        val configs = listOf(
            WidgetPlacementConfig(FolioWidgetType.CALENDAR, WidgetSize(4, 4), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.CLOCK, WidgetSize(2, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.COMPASS, WidgetSize(2, 2), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.WEATHER, WidgetSize(2, 4), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.TIMER, WidgetSize(2, 4), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.NOTE, WidgetSize(2, 4), enabled = true),
            WidgetPlacementConfig(FolioWidgetType.GOOGLE_SEARCH, WidgetSize(1, 4), enabled = true),
        )
        composeRule.setContent {
            FolioTheme(darkTheme = false) {
                WidgetsPane(
                    settings = LauncherSettings(),
                    currentTimeMillis = 1_766_400_000_000L,
                    alarmSnapshot = AlarmSnapshot(null, null),
                    displayedYearMonth = 2026 to Calendar.DECEMBER,
                    monthlyAgenda = emptyList(),
                    hasCalendarPermission = false,
                    weatherState = WeatherUiState.Idle,
                    scratchpadNote = "",
                    isPageActive = true,
                    widgetConfigs = configs,
                    onSelectMonth = { _, _ -> },
                    onOpenCalendar = {},
                    onOpenAgendaItem = {},
                    onRequestCalendarPermission = {},
                    onOpenClock = {},
                    onOpenWeather = {},
                    onMoveWidgetToIndex = { type, _ -> movedWidget = type },
                    onEditScratchpad = {},
                    onOpenKeep = {},
                )
            }
        }

        // Enter edit mode by holding calendar widget
        composeRule.onNodeWithTag("widget_calendar_card", useUnmergedTree = true)
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("widgets_edit_done_button", useUnmergedTree = true).assertExists()

        // Regular vertical swipe over a widget must scroll the pane, NOT drag-move the widget
        composeRule.onNodeWithTag("widget_edit_overlay_calendar", useUnmergedTree = true)
            .performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(
            "Expected immediate vertical swipe in edit mode to scroll instead of dragging widget",
            null,
            movedWidget,
        )

        // Pressing and holding past long-press timeout, then dragging onto another widget moves it
        composeRule.onNodeWithTag("widget_edit_overlay_clock", useUnmergedTree = true)
            .performScrollTo()
            .performTouchInput {
                down(center)
                advanceEventTime(650L)
                moveBy(Offset(250f, 0f))
                up()
            }
        composeRule.waitForIdle()
        assertEquals(FolioWidgetType.CLOCK, movedWidget)
    }
}
