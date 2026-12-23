package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppCategory
import com.example.data.AppUsageEntry
import com.example.data.CalendarSearchItem
import com.example.data.ContactSearchItem
import com.example.data.FileSearchItem
import com.example.data.LauncherApp
import com.example.data.NotificationSearchItem
import com.example.data.SearchScope
import com.example.data.SmsSearchItem
import com.example.data.UniversalSearchPermissions
import com.example.data.UniversalSearchResults
import com.example.data.WebSearchEngine
import com.example.data.WidgetSearchItem
import com.example.data.filterAndSortAppsByDisplayLabel
import com.example.data.resolveTopPredictiveApps
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.SquircleShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private sealed interface DrawerRow {
    data class Header(val letter: String) : DrawerRow
    data class AppItem(val app: LauncherApp, val showDivider: Boolean) : DrawerRow
}

private enum class DrawerSelectorMode {
    NONE,
    CATEGORY,
    SEARCH,
}

@Composable
fun AppDrawerSheet(
    apps: List<LauncherApp>,
    allApps: List<LauncherApp>,
    totalAppCount: Int,
    pinnedPackages: Set<String>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    topApps: List<AppUsageEntry> = emptyList(),
    predictiveSuggestions: List<LauncherApp> = emptyList(),
    predictiveScores: Map<String, Float> = emptyMap(),
    availableCategories: List<AppCategory>,
    selectedCategory: AppCategory?,
    searchQuery: String,
    searchScope: SearchScope,
    searchPermissions: UniversalSearchPermissions,
    universalResults: UniversalSearchResults,
    isUniversalSearching: Boolean,
    isLoading: Boolean,
    onSelectCategory: (AppCategory?) -> Unit,
    onSelectSearchScope: (SearchScope) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onLaunchApp: (LauncherApp) -> Unit,
    onAppLongPress: (LauncherApp) -> Unit,
    onOpenContact: (ContactSearchItem) -> Unit,
    onOpenNotification: (NotificationSearchItem) -> Unit,
    onOpenSms: (SmsSearchItem) -> Unit,
    onPinWidget: (WidgetSearchItem) -> Unit,
    onOpenFile: (FileSearchItem) -> Unit,
    onOpenCalendarEvent: (CalendarSearchItem) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onAskGemini: (String) -> Unit,
    onLaunchWebSearch: (WebSearchEngine, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Defer IME request until the drawer open spring finishes so keyboard resizing never drops frames
    LaunchedEffect(Unit) {
        delay(if (reducedMotion) 40L else 340L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    val isSearchMode = searchQuery.isNotBlank()

    // Browse-mode category list & pager
    val filterCategories = remember(availableCategories) {
        listOf<AppCategory?>(null) + availableCategories
    }
    val selectedCategoryIndex = remember(filterCategories, selectedCategory) {
        filterCategories.indexOf(selectedCategory).coerceAtLeast(0)
    }
    val categoryPagerState = rememberPagerState(
        initialPage = selectedCategoryIndex,
        pageCount = { filterCategories.size },
    )

    LaunchedEffect(categoryPagerState, filterCategories, isSearchMode) {
        if (!isSearchMode) {
            snapshotFlow { categoryPagerState.settledPage }
                .distinctUntilChanged()
                .collect { page ->
                    val targetCategory = filterCategories.getOrNull(page)
                    if (targetCategory != selectedCategory) {
                        onSelectCategory(targetCategory)
                    }
                }
        }
    }

    LaunchedEffect(categoryPagerState, isSearchMode) {
        if (!isSearchMode) {
            snapshotFlow { categoryPagerState.currentPage }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (categoryPagerState.isScrollInProgress) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
        }
    }

    LaunchedEffect(selectedCategoryIndex, isSearchMode) {
        if (!isSearchMode && categoryPagerState.settledPage != selectedCategoryIndex && !categoryPagerState.isScrollInProgress) {
            if (reducedMotion) {
                categoryPagerState.scrollToPage(selectedCategoryIndex)
            } else {
                categoryPagerState.animateScrollToPage(
                    page = selectedCategoryIndex,
                    animationSpec = FolioMotion.calmSpring(),
                )
            }
        }
    }

    // Search-mode scope list & pager
    val searchScopes = SearchScope.entries
    val selectedScopeIndex = searchScopes.indexOf(searchScope).coerceAtLeast(0)
    val scopePagerState = rememberPagerState(
        initialPage = selectedScopeIndex,
        pageCount = { searchScopes.size },
    )

    LaunchedEffect(scopePagerState, isSearchMode) {
        if (isSearchMode) {
            snapshotFlow { scopePagerState.settledPage }
                .distinctUntilChanged()
                .collect { page ->
                    val targetScope = searchScopes.getOrNull(page) ?: SearchScope.ALL
                    if (targetScope != searchScope) {
                        onSelectSearchScope(targetScope)
                    }
                }
        }
    }

    LaunchedEffect(scopePagerState, isSearchMode) {
        if (isSearchMode) {
            snapshotFlow { scopePagerState.currentPage }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (scopePagerState.isScrollInProgress) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
        }
    }

    LaunchedEffect(selectedScopeIndex, isSearchMode) {
        if (isSearchMode && scopePagerState.settledPage != selectedScopeIndex && !scopePagerState.isScrollInProgress) {
            if (reducedMotion) {
                scopePagerState.scrollToPage(selectedScopeIndex)
            } else {
                scopePagerState.animateScrollToPage(
                    page = selectedScopeIndex,
                    animationSpec = FolioMotion.calmSpring(),
                )
            }
        }
    }

    // Strict app-name search predicate (displayLabel only; prefix matches first, then alphabetical)
    val searchAppMatches = remember(allApps, searchQuery) {
        filterAndSortAppsByDisplayLabel(allApps, searchQuery)
    }

    // Top 4 contextual predictive suggestions for browse mode and prioritized strict matches during search
    val activeSuggestions = remember(
        isSearchMode,
        searchQuery,
        searchAppMatches,
        predictiveSuggestions,
        predictiveScores,
        allApps,
        pinnedPackages,
        topApps,
    ) {
        if (!isSearchMode) {
            if (predictiveSuggestions.isNotEmpty()) {
                predictiveSuggestions.take(4)
            } else {
                resolveTopPredictiveApps(
                    installedApps = allApps,
                    scores = predictiveScores,
                    pinnedPackages = pinnedPackages.toList(),
                    mostUsedPackages = topApps.map { it.packageName },
                    limit = 4,
                )
            }
        } else {
            val trimmed = searchQuery.trim()
            searchAppMatches
                .sortedWith(
                    compareByDescending<LauncherApp> { predictiveScores[it.packageName] ?: 0f }
                        .thenBy { !it.displayLabel.startsWith(trimmed, ignoreCase = true) }
                        .thenBy { it.displayLabel.lowercase() }
                )
                .take(4)
        }
    }

    val launchFirstSuggestion: () -> Unit = {
        val target = if (isSearchMode) {
            activeSuggestions.firstOrNull() ?: searchAppMatches.firstOrNull()
        } else {
            activeSuggestions.firstOrNull()
        }
        if (target != null) {
            keyboardController?.hide()
            onLaunchApp(target)
        }
    }

    val activeCategory = if (!isSearchMode) {
        filterCategories.getOrNull(categoryPagerState.currentPage)
    } else {
        selectedCategory
    }
    val activeSearchScope = if (isSearchMode) {
        searchScopes.getOrNull(scopePagerState.currentPage) ?: searchScope
    } else {
        searchScope
    }

    val visibleAppsCountForScope = when {
        !isSearchMode -> {
            if (activeCategory == null) allApps.size
            else allApps.count { it.category == activeCategory }
        }
        activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.APPS -> searchAppMatches.size
        else -> 0
    }
    val totalSearchMatches = if (isSearchMode) {
        val cCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.CONTACTS) universalResults.contacts.size else 0
        val nCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.NOTIFICATIONS) universalResults.notifications.size else 0
        val sCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.SMS) universalResults.sms.size else 0
        val wCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.WIDGETS) universalResults.widgets.size else 0
        val fCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.FILES) universalResults.files.size else 0
        val calCount = if (activeSearchScope == SearchScope.ALL || activeSearchScope == SearchScope.CALENDAR) universalResults.calendar.size else 0
        visibleAppsCountForScope + cCount + nCount + sCount + wCount + fCount + calCount
    } else {
        0
    }

    val displayedCount = when {
        isSearchMode -> totalSearchMatches
        activeCategory != null -> visibleAppsCountForScope
        else -> totalAppCount
    }
    val kickerHighlight = when {
        isSearchMode -> activeSearchScope.label.uppercase()
        activeCategory != null -> activeCategory.label.uppercase()
        else -> "ALL APPS"
    }
    val eyebrowPrefix = if (isSearchMode) "SEARCH" else "LIBRARY"
    val eyebrowText = if (isSearchMode) {
        buildAnnotatedString {
            append("SEARCH")
            withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) {
                append(" · ")
            }
            withStyle(SpanStyle(color = palette.crimson, fontWeight = FontWeight.SemiBold)) {
                append(kickerHighlight)
            }
            withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) {
                append(" · ")
            }
            append("$displayedCount")
        }
    } else {
        buildAnnotatedString {
            append("LIBRARY")
        }
    }
    val eyebrowCd = if (isSearchMode) {
        "$displayedCount results in ${activeSearchScope.label} for $searchQuery"
    } else {
        "Library"
    }

    val allLabel = stringResource(R.string.category_all)
    val categoryPillOptions = remember(availableCategories, allLabel) {
        buildList {
            add(RecessedPillOption(label = allLabel, testTag = "category_pill_all"))
            availableCategories.forEach { category ->
                add(
                    RecessedPillOption(
                        label = category.label,
                        testTag = "category_pill_${category.name.lowercase()}",
                    )
                )
            }
        }
    }
    val searchScopeOptions = remember {
        SearchScope.entries.map { scopeItem ->
            RecessedPillOption(
                label = scopeItem.label,
                testTag = "search_scope_${scopeItem.name.lowercase()}",
            )
        }
    }

    ExpandedModalScaffold(
        eyebrow = eyebrowText,
        eyebrowContentDescription = eyebrowCd,
        onDismiss = onDismiss,
        testTag = "app_drawer_sheet",
        maxWidth = 512.dp,
        headerExtra = { horizontalPadding ->
            Spacer(modifier = Modifier.height(12.dp))

            // Nested recessed search well (#EAE8E1 light / #121210 dark + recessed inner depth & catchlight)
            val searchShape = RoundedCornerShape(percent = 50)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(searchShape)
                    .background(palette.nestedField)
                    .recessedTrayDepth(
                        shape = searchShape,
                        insetShadowColor = palette.insetShadow,
                        bottomCatchlight = palette.catchlightL0,
                    )
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.drawer_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                        ),
                        cursorBrush = SolidColor(palette.crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { launchFirstSuggestion() },
                            onDone = { launchFirstSuggestion() },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("drawer_search_input"),
                    )
                }
                if (isSearchMode && isUniversalSearching) {
                    CircularProgressIndicator(
                        color = palette.inkSecondary,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier
                            .padding(end = if (searchQuery.isNotEmpty()) 2.dp else 10.dp)
                            .size(15.dp),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("drawer_clear_search"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.drawer_clear_search),
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Single fixed-height AnimatedContent slot prevents double-height jump when switching
            // between browse category pills and universal search scope filter pills.
            val selectorMode = when {
                isSearchMode -> DrawerSelectorMode.SEARCH
                availableCategories.size > 1 -> DrawerSelectorMode.CATEGORY
                else -> DrawerSelectorMode.NONE
            }
            AnimatedContent(
                targetState = selectorMode,
                transitionSpec = {
                    val toSearch = targetState == DrawerSelectorMode.SEARCH && initialState == DrawerSelectorMode.CATEGORY
                    val toCategory = targetState == DrawerSelectorMode.CATEGORY && initialState == DrawerSelectorMode.SEARCH
                    val sizeTransform = SizeTransform(clip = true) { _, _ ->
                        if (reducedMotion || toSearch || toCategory) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 420f,
                            )
                        }
                    }
                    when {
                        reducedMotion -> {
                            (fadeIn(snap()) togetherWith fadeOut(snap())).using(sizeTransform)
                        }
                        toSearch -> {
                            val enter = slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
                                initialOffsetX = { width -> (width * 0.14f).toInt() },
                            ) + fadeIn(
                                animationSpec = FolioMotion.fadeSpring(),
                            ) + scaleIn(
                                initialScale = 0.965f,
                                animationSpec = FolioMotion.subtleSpring(),
                            )
                            val exit = slideOutHorizontally(
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                                targetOffsetX = { width -> -(width * 0.12f).toInt() },
                            ) + fadeOut(
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f),
                            ) + scaleOut(
                                targetScale = 0.965f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                            )
                            (enter togetherWith exit).using(sizeTransform)
                        }
                        toCategory -> {
                            val enter = slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 360f),
                                initialOffsetX = { width -> -(width * 0.14f).toInt() },
                            ) + fadeIn(
                                animationSpec = FolioMotion.fadeSpring(),
                            ) + scaleIn(
                                initialScale = 0.965f,
                                animationSpec = FolioMotion.subtleSpring(),
                            )
                            val exit = slideOutHorizontally(
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                                targetOffsetX = { width -> (width * 0.12f).toInt() },
                            ) + fadeOut(
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f),
                            ) + scaleOut(
                                targetScale = 0.965f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                            )
                            (enter togetherWith exit).using(sizeTransform)
                        }
                        else -> {
                            (fadeIn(FolioMotion.fadeSpring()) togetherWith
                                fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 440f))).using(sizeTransform)
                        }
                    }
                },
                label = "drawer_selector_morph",
            ) { mode ->
                when (mode) {
                    DrawerSelectorMode.SEARCH -> {
                        val scopeSelectionProgress = (
                            scopePagerState.currentPage + scopePagerState.currentPageOffsetFraction
                            ).coerceIn(0f, searchScopeOptions.lastIndex.coerceAtLeast(0).toFloat())
                        RecessedPillSelector(
                            options = searchScopeOptions,
                            selectedIndex = scopePagerState.currentPage.coerceIn(0, searchScopeOptions.lastIndex),
                            selectionProgress = scopeSelectionProgress,
                            isTrackingPager = scopePagerState.isScrollInProgress,
                            reducedMotion = reducedMotion,
                            barTestTag = "drawer_search_scope_pills",
                            onSelectIndex = { index ->
                                val targetScope = searchScopes.getOrNull(index) ?: return@RecessedPillSelector
                                onSelectSearchScope(targetScope)
                                scope.launch {
                                    if (reducedMotion) {
                                        scopePagerState.scrollToPage(index)
                                    } else {
                                        scopePagerState.animateScrollToPage(
                                            page = index,
                                            animationSpec = FolioMotion.calmSpring(),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(horizontal = horizontalPadding)
                                .padding(top = 10.dp),
                        )
                    }
                    DrawerSelectorMode.CATEGORY -> {
                        val categorySelectionProgress = (
                            categoryPagerState.currentPage + categoryPagerState.currentPageOffsetFraction
                            ).coerceIn(0f, categoryPillOptions.lastIndex.coerceAtLeast(0).toFloat())
                        RecessedPillSelector(
                            options = categoryPillOptions,
                            selectedIndex = categoryPagerState.currentPage.coerceIn(0, categoryPillOptions.lastIndex),
                            selectionProgress = categorySelectionProgress,
                            isTrackingPager = categoryPagerState.isScrollInProgress,
                            reducedMotion = reducedMotion,
                            barTestTag = "drawer_category_pills",
                            onSelectIndex = { index ->
                                val targetCategory = filterCategories.getOrNull(index)
                                onSelectCategory(targetCategory)
                                scope.launch {
                                    if (reducedMotion) {
                                        categoryPagerState.scrollToPage(index)
                                    } else {
                                        categoryPagerState.animateScrollToPage(
                                            page = index,
                                            animationSpec = FolioMotion.calmSpring(),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(horizontal = horizontalPadding)
                                .padding(top = 10.dp),
                        )
                    }
                    DrawerSelectorMode.NONE -> {
                        Spacer(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
    ) { horizontalPadding ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
        ) {
            when {
                isLoading && allApps.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = palette.inkPrimary,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.drawer_loading),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.inkSecondary,
                        )
                    }
                }

                allApps.isEmpty() && !isSearchMode -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding, vertical = 24.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        ModalTitleHeading(text = stringResource(R.string.drawer_empty_results))
                    }
                }

                else -> {
                    AnimatedContent(
                        targetState = isSearchMode,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                val enter = fadeIn(FolioMotion.fadeSpring()) +
                                    slideInVertically(
                                        animationSpec = spring(dampingRatio = 0.90f, stiffness = 360f),
                                        initialOffsetY = { h -> (h * 0.03f).toInt() },
                                    )
                                val exit = fadeOut(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 460f)) +
                                    slideOutVertically(
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
                                        targetOffsetY = { h -> -(h * 0.02f).toInt() },
                                    )
                                enter togetherWith exit
                            }
                        },
                        label = "drawer_content_mode_transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { searchActive ->
                        if (searchActive) {
                            HorizontalPager(
                                state = scopePagerState,
                                beyondViewportPageCount = 0,
                                flingBehavior = PagerDefaults.flingBehavior(
                                    state = scopePagerState,
                                    snapAnimationSpec = if (reducedMotion) {
                                        snap()
                                    } else {
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = 420f,
                                        )
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("drawer_search_pager"),
                            ) { pageIndex ->
                                val pageScope = searchScopes.getOrElse(pageIndex) { SearchScope.ALL }
                                UniversalSearchPage(
                                    pageScope = pageScope,
                                    searchQuery = searchQuery,
                                    appMatches = searchAppMatches,
                                    suggestedApps = activeSuggestions,
                                    pinnedPackages = pinnedPackages,
                                    showAppIcons = showAppIcons,
                                    dotMatrixIcons = dotMatrixIcons,
                                    searchPermissions = searchPermissions,
                                    universalResults = universalResults,
                                    isUniversalSearching = isUniversalSearching,
                                    horizontalPadding = horizontalPadding,
                                    onLaunchApp = onLaunchApp,
                                    onAppLongPress = onAppLongPress,
                                    onOpenContact = onOpenContact,
                                    onOpenNotification = onOpenNotification,
                                    onOpenSms = onOpenSms,
                                    onPinWidget = onPinWidget,
                                    onOpenFile = onOpenFile,
                                    onOpenCalendarEvent = onOpenCalendarEvent,
                                    onRequestContactsPermission = onRequestContactsPermission,
                                    onRequestNotificationAccess = onRequestNotificationAccess,
                                    onRequestSmsPermission = onRequestSmsPermission,
                                    onRequestCalendarPermission = onRequestCalendarPermission,
                                    onRequestAllFilesAccess = onRequestAllFilesAccess,
                                    onAskGemini = onAskGemini,
                                    onLaunchWebSearch = onLaunchWebSearch,
                                )
                            }
                        } else {
                            HorizontalPager(
                                state = categoryPagerState,
                                beyondViewportPageCount = 0,
                                flingBehavior = PagerDefaults.flingBehavior(
                                    state = categoryPagerState,
                                    snapAnimationSpec = if (reducedMotion) {
                                        snap()
                                    } else {
                                        spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = 420f,
                                        )
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("drawer_category_pager"),
                            ) { pageIndex ->
                                val pageCategory = filterCategories.getOrNull(pageIndex)
                                val pageApps = remember(allApps, pageCategory) {
                                    if (pageCategory == null) allApps else allApps.filter { it.category == pageCategory }
                                }
                                CategoryBrowsePage(
                                    pageCategory = pageCategory,
                                    apps = pageApps,
                                    suggestedApps = activeSuggestions,
                                    pinnedPackages = pinnedPackages,
                                    showAppIcons = showAppIcons,
                                    dotMatrixIcons = dotMatrixIcons,
                                    horizontalPadding = horizontalPadding,
                                    onLaunchApp = onLaunchApp,
                                    onAppLongPress = onAppLongPress,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBrowsePage(
    pageCategory: AppCategory?,
    apps: List<LauncherApp>,
    suggestedApps: List<LauncherApp>,
    pinnedPackages: Set<String>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onLaunchApp: (LauncherApp) -> Unit,
    onAppLongPress: (LauncherApp) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (apps.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = 24.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            ModalTitleHeading(text = stringResource(R.string.drawer_empty_results))
        }
        return
    }

    if (pageCategory != null) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("drawer_apps_list"),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 8.dp,
                bottom = 20.dp,
            ),
        ) {
            itemsIndexed(
                items = apps,
                key = { _, app -> "cat_${pageCategory.name}_${app.packageName}" },
            ) { idx, app ->
                val isPinned = app.packageName in pinnedPackages
                DrawerAppRow(
                    app = app,
                    isPinned = isPinned,
                    showAppIcons = showAppIcons,
                    iconBitmap = dotMatrixIcons[app.packageName],
                    onClick = { onLaunchApp(app) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAppLongPress(app)
                    },
                )
                if (idx < apps.lastIndex) {
                    EditorialDivider()
                }
            }
        }
    } else {
        val showAlphabetScrubber = apps.size > 10
        val groupedRows = remember(apps) {
            val rows = mutableListOf<DrawerRow>()
            val letterToIndex = mutableMapOf<String, Int>()
            val groups = apps.groupBy { it.firstLetter }
            groups.forEach { (letter, groupApps) ->
                letterToIndex[letter] = rows.size
                rows.add(DrawerRow.Header(letter))
                groupApps.forEachIndexed { idx, app ->
                    rows.add(DrawerRow.AppItem(app, showDivider = idx < groupApps.lastIndex))
                }
            }
            rows to letterToIndex
        }
        val rows = groupedRows.first
        val letterIndexMap = groupedRows.second
        val activeLetters = remember(letterIndexMap) { letterIndexMap.keys.toList() }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = if (showAlphabetScrubber && activeLetters.size > 4) 30.dp else 0.dp)
                    .testTag("drawer_apps_list"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 20.dp,
                ),
            ) {
                // Contextual predictive top-4 suggestions (horizontal row when dot-matrix icons are active)
                if (suggestedApps.isNotEmpty()) {
                    item(key = "hdr_suggested_apps") {
                        PredictiveSuggestionsSection(
                            suggestedApps = suggestedApps,
                            pinnedPackages = pinnedPackages,
                            showAppIcons = showAppIcons,
                            dotMatrixIcons = dotMatrixIcons,
                            highlightFirstInverted = false,
                            onLaunchApp = onLaunchApp,
                            onAppLongPress = onAppLongPress,
                            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                        )
                        EditorialDivider()
                    }
                }
                itemsIndexed(
                    items = rows,
                    key = { _, row ->
                        when (row) {
                            is DrawerRow.Header -> "hdr_${row.letter}"
                            is DrawerRow.AppItem -> "app_${row.app.packageName}"
                        }
                    },
                ) { _, row ->
                    when (row) {
                        is DrawerRow.Header -> {
                            ModalMicroLabel(
                                text = row.letter,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                            )
                        }

                        is DrawerRow.AppItem -> {
                            val isPinned = row.app.packageName in pinnedPackages
                            DrawerAppRow(
                                app = row.app,
                                isPinned = isPinned,
                                showAppIcons = showAppIcons,
                                iconBitmap = dotMatrixIcons[row.app.packageName],
                                onClick = { onLaunchApp(row.app) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAppLongPress(row.app)
                                },
                            )
                            if (row.showDivider) {
                                EditorialDivider()
                            }
                        }
                    }
                }
            }

            if (showAlphabetScrubber && activeLetters.size > 4) {
                AlphabetFastScroller(
                    letters = activeLetters,
                    onSelectLetter = { letter ->
                        val target = letterIndexMap[letter] ?: return@AlphabetFastScroller
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            listState.scrollToItem(target)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 6.dp, top = 12.dp, bottom = 22.dp),
                )
            }
        }
    }
}

@Composable
private fun UniversalSearchPage(
    pageScope: SearchScope,
    searchQuery: String,
    appMatches: List<LauncherApp>,
    suggestedApps: List<LauncherApp>,
    pinnedPackages: Set<String>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    searchPermissions: UniversalSearchPermissions,
    universalResults: UniversalSearchResults,
    isUniversalSearching: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onLaunchApp: (LauncherApp) -> Unit,
    onAppLongPress: (LauncherApp) -> Unit,
    onOpenContact: (ContactSearchItem) -> Unit,
    onOpenNotification: (NotificationSearchItem) -> Unit,
    onOpenSms: (SmsSearchItem) -> Unit,
    onPinWidget: (WidgetSearchItem) -> Unit,
    onOpenFile: (FileSearchItem) -> Unit,
    onOpenCalendarEvent: (CalendarSearchItem) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onAskGemini: (String) -> Unit,
    onLaunchWebSearch: (WebSearchEngine, String) -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    val showAppsInSearch = pageScope == SearchScope.ALL || pageScope == SearchScope.APPS
    val visibleApps = if (showAppsInSearch) appMatches else emptyList()
    val visibleContacts = if (pageScope == SearchScope.ALL || pageScope == SearchScope.CONTACTS) {
        universalResults.contacts
    } else emptyList()
    val visibleNotifications = if (pageScope == SearchScope.ALL || pageScope == SearchScope.NOTIFICATIONS) {
        universalResults.notifications
    } else emptyList()
    val visibleSms = if (pageScope == SearchScope.ALL || pageScope == SearchScope.SMS) {
        universalResults.sms
    } else emptyList()
    val visibleWidgets = if (pageScope == SearchScope.ALL || pageScope == SearchScope.WIDGETS) {
        universalResults.widgets
    } else emptyList()
    val visibleFiles = if (pageScope == SearchScope.ALL || pageScope == SearchScope.FILES) {
        universalResults.files
    } else emptyList()
    val visibleCalendar = if (pageScope == SearchScope.ALL || pageScope == SearchScope.CALENDAR) {
        universalResults.calendar
    } else emptyList()

    val totalSearchMatches = visibleApps.size +
        visibleContacts.size +
        visibleNotifications.size +
        visibleSms.size +
        visibleWidgets.size +
        visibleFiles.size +
        visibleCalendar.size

    val showContactsPrompt = !searchPermissions.hasContacts &&
        (pageScope == SearchScope.ALL || pageScope == SearchScope.CONTACTS)
    val showNotificationsPrompt = !searchPermissions.hasNotifications &&
        (pageScope == SearchScope.ALL || pageScope == SearchScope.NOTIFICATIONS)
    val showSmsPrompt = !searchPermissions.hasSms &&
        (pageScope == SearchScope.ALL || pageScope == SearchScope.SMS)
    val showCalendarPrompt = !searchPermissions.hasCalendar &&
        (pageScope == SearchScope.ALL || pageScope == SearchScope.CALENDAR)
    val showAllFilesPrompt = !searchPermissions.hasAllFilesAccess &&
        (pageScope == SearchScope.ALL || pageScope == SearchScope.FILES)
    val hasAnyAccessPrompt = showContactsPrompt || showNotificationsPrompt ||
        showSmsPrompt || showCalendarPrompt || showAllFilesPrompt

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("drawer_universal_results_list"),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = 8.dp,
            bottom = 20.dp,
        ),
    ) {
        if (showAppsInSearch && suggestedApps.isNotEmpty()) {
            item(key = "hdr_search_suggested") {
                PredictiveSuggestionsSection(
                    suggestedApps = suggestedApps,
                    pinnedPackages = pinnedPackages,
                    showAppIcons = showAppIcons,
                    dotMatrixIcons = dotMatrixIcons,
                    highlightFirstInverted = true,
                    onLaunchApp = onLaunchApp,
                    onAppLongPress = onAppLongPress,
                    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                )
                EditorialDivider()
            }
        }
        if (visibleApps.isNotEmpty()) {
            item(key = "hdr_search_apps") {
                ModalMicroLabel(
                    text = "APPS · ${visibleApps.size}",
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleApps,
                key = { _, app -> "srch_app_${app.packageName}" },
            ) { idx, app ->
                DrawerAppRow(
                    app = app,
                    isPinned = app.packageName in pinnedPackages,
                    showAppIcons = showAppIcons,
                    iconBitmap = dotMatrixIcons[app.packageName],
                    onClick = { onLaunchApp(app) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAppLongPress(app)
                    },
                )
                if (idx < visibleApps.lastIndex) EditorialDivider()
            }
        }

        if (visibleContacts.isNotEmpty()) {
            item(key = "hdr_search_contacts") {
                ModalMicroLabel(
                    text = "CONTACTS · ${visibleContacts.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleContacts,
                key = { _, item -> "srch_contact_${item.id}" },
            ) { idx, item ->
                ContactResultRow(
                    item = item,
                    onClick = { onOpenContact(item) },
                )
                if (idx < visibleContacts.lastIndex) EditorialDivider()
            }
        }

        if (visibleNotifications.isNotEmpty()) {
            item(key = "hdr_search_notifications") {
                ModalMicroLabel(
                    text = "NOTIFICATIONS · ${visibleNotifications.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleNotifications,
                key = { _, item -> "srch_notif_${item.key}" },
            ) { idx, item ->
                NotificationResultRow(
                    item = item,
                    onClick = { onOpenNotification(item) },
                )
                if (idx < visibleNotifications.lastIndex) EditorialDivider()
            }
        }

        if (visibleSms.isNotEmpty()) {
            item(key = "hdr_search_sms") {
                ModalMicroLabel(
                    text = "SMS · ${visibleSms.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleSms,
                key = { _, item -> "srch_sms_${item.id}" },
            ) { idx, item ->
                SmsResultRow(
                    item = item,
                    onClick = { onOpenSms(item) },
                )
                if (idx < visibleSms.lastIndex) EditorialDivider()
            }
        }

        if (visibleWidgets.isNotEmpty()) {
            item(key = "hdr_search_widgets") {
                ModalMicroLabel(
                    text = "WIDGETS · ${visibleWidgets.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleWidgets,
                key = { _, item -> "srch_widget_${item.provider.flattenToShortString()}" },
            ) { idx, item ->
                WidgetResultRow(
                    item = item,
                    onClick = { onPinWidget(item) },
                )
                if (idx < visibleWidgets.lastIndex) EditorialDivider()
            }
        }

        if (visibleFiles.isNotEmpty()) {
            item(key = "hdr_search_files") {
                ModalMicroLabel(
                    text = "FILES · ${visibleFiles.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleFiles,
                key = { _, item -> "srch_file_${item.uri}" },
            ) { idx, item ->
                FileResultRow(
                    item = item,
                    onClick = { onOpenFile(item) },
                )
                if (idx < visibleFiles.lastIndex) EditorialDivider()
            }
        }

        if (visibleCalendar.isNotEmpty()) {
            item(key = "hdr_search_calendar") {
                ModalMicroLabel(
                    text = "CALENDAR · ${visibleCalendar.size}",
                    modifier = Modifier.padding(top = 18.dp, bottom = 4.dp),
                )
            }
            itemsIndexed(
                items = visibleCalendar,
                key = { _, item -> "srch_cal_${item.eventId}_${item.beginMillis}" },
            ) { idx, item ->
                CalendarResultRow(
                    item = item,
                    onClick = { onOpenCalendarEvent(item) },
                )
                if (idx < visibleCalendar.lastIndex) EditorialDivider()
            }
        }

        if (visibleApps.isEmpty() && !isUniversalSearching && searchQuery.isNotBlank() && (showAppsInSearch || totalSearchMatches == 0)) {
            item(key = "srch_empty_web_fallback") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 6.dp),
                ) {
                    if (totalSearchMatches == 0) {
                        ModalTitleHeading(text = stringResource(R.string.drawer_empty_results))
                        Spacer(modifier = Modifier.height(12.dp))
                        ModalCapsuleButton(
                            text = stringResource(R.string.web_search_fallback, searchQuery.trim()),
                            onClick = {
                                onLaunchWebSearch(WebSearchEngine.GOOGLE, searchQuery.trim())
                            },
                            primary = true,
                            testTag = "drawer_web_fallback_google",
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = palette.primaryButtonText,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    } else {
                        EditorialDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    ModalMicroLabel(
                        text = stringResource(R.string.web_search_section),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_web_search_chips"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WebSearchEngine.entries.forEach { engine ->
                            EditorialPillButton(
                                text = engine.label,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLaunchWebSearch(engine, searchQuery.trim())
                                },
                                filled = false,
                                detached = true,
                                testTag = "web_chip_${engine.name.lowercase()}",
                                contentDesc = "Search ${engine.label} for ${searchQuery.trim()}",
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        if (hasAnyAccessPrompt) {
            item(key = "hdr_search_access") {
                ModalMicroLabel(
                    text = stringResource(R.string.search_sources_label),
                    modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
                )
            }
            data class AccessPrompt(
                val key: String,
                val title: String,
                val subtitleRes: Int,
                val actionRes: Int,
                val onClick: () -> Unit,
            )
            val promptItems = buildList {
                if (showContactsPrompt) {
                    add(
                        AccessPrompt(
                            key = "access_contacts",
                            title = "Contacts",
                            subtitleRes = R.string.search_contacts_hint,
                            actionRes = R.string.search_allow_action,
                            onClick = onRequestContactsPermission,
                        )
                    )
                }
                if (showNotificationsPrompt) {
                    add(
                        AccessPrompt(
                            key = "access_notifications",
                            title = "Notifications",
                            subtitleRes = R.string.search_notifications_hint,
                            actionRes = R.string.search_enable_action,
                            onClick = onRequestNotificationAccess,
                        )
                    )
                }
                if (showSmsPrompt) {
                    add(
                        AccessPrompt(
                            key = "access_sms",
                            title = "SMS",
                            subtitleRes = R.string.search_sms_hint,
                            actionRes = R.string.search_allow_action,
                            onClick = onRequestSmsPermission,
                        )
                    )
                }
                if (showCalendarPrompt) {
                    add(
                        AccessPrompt(
                            key = "access_calendar",
                            title = "Calendar",
                            subtitleRes = R.string.search_calendar_hint,
                            actionRes = R.string.search_allow_action,
                            onClick = onRequestCalendarPermission,
                        )
                    )
                }
                if (showAllFilesPrompt) {
                    add(
                        AccessPrompt(
                            key = "access_files",
                            title = "Files",
                            subtitleRes = R.string.search_files_hint,
                            actionRes = R.string.search_allow_action,
                            onClick = onRequestAllFilesAccess,
                        )
                    )
                }
            }
            itemsIndexed(
                items = promptItems,
                key = { _, entry -> entry.key },
            ) { idx, entry ->
                SearchAccessRow(
                    title = entry.title,
                    subtitle = stringResource(entry.subtitleRes),
                    actionLabel = stringResource(entry.actionRes),
                    testTag = entry.key,
                    onClick = entry.onClick,
                )
                if (idx < promptItems.lastIndex) EditorialDivider()
            }
        }

        item(key = "gemini_search_footer") {
            Spacer(modifier = Modifier.height(18.dp))
            ModalCapsuleButton(
                text = stringResource(R.string.drawer_ask_gemini_action, searchQuery.trim()),
                onClick = { onAskGemini(searchQuery.trim()) },
                primary = totalSearchMatches == 0,
                testTag = if (totalSearchMatches == 0) {
                    "drawer_ask_gemini_empty_button"
                } else {
                    "drawer_ask_gemini_footer_button"
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = if (totalSearchMatches == 0) palette.primaryButtonText else palette.inkPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun PredictiveSuggestionsSection(
    suggestedApps: List<LauncherApp>,
    pinnedPackages: Set<String>,
    showAppIcons: Boolean,
    dotMatrixIcons: Map<String, ImageBitmap>,
    highlightFirstInverted: Boolean,
    onLaunchApp: (LauncherApp) -> Unit,
    onAppLongPress: (LauncherApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val items = suggestedApps.take(4)

    Column(modifier = modifier.fillMaxWidth()) {
        ModalMicroLabel(
            text = stringResource(R.string.drawer_suggested_label),
            modifier = Modifier.padding(bottom = if (showAppIcons) 8.dp else 4.dp),
        )
        if (showAppIcons) {
            val tileShape = SquircleShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_suggested_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { idx, app ->
                    key(app.packageName) {
                        val isInverted = highlightFirstInverted && idx == 0
                        val iconBitmap = dotMatrixIcons[app.packageName]
                        val isPinned = app.packageName in pinnedPackages
                        val semanticsText = if (isPinned) {
                            "${app.displayLabel}, suggested, pinned to home. Long press for options."
                        } else {
                            "${app.displayLabel}, suggested. Long press for options."
                        }
                        val labelColor = if (isInverted) palette.primaryButtonText else palette.inkPrimary
                        val fallbackTint = if (isInverted) palette.primaryButtonText else palette.inkSecondary
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 68.dp)
                                .clip(tileShape)
                                .then(
                                    if (isInverted) {
                                        Modifier
                                            .background(palette.primaryButton)
                                            .testTag("drawer_suggested_first_inverted")
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            TactileRow(
                                onClick = { onLaunchApp(app) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAppLongPress(app)
                                },
                                minHeight = 68.dp,
                                modifier = Modifier
                                    .testTag("drawer_suggested_tile_${app.packageName}")
                                    .semantics { contentDescription = semanticsText },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val iconMod = Modifier.size(28.dp)
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            colorFilter = if (isInverted) {
                                                ColorFilter.tint(palette.primaryButtonText, BlendMode.SrcIn)
                                            } else {
                                                null
                                            },
                                            modifier = iconMod,
                                        )
                                    } else {
                                        Box(
                                            modifier = iconMod,
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = app.firstLetter,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = GeometricSans,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = fallbackTint,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = app.displayLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = GeometricSans,
                                            fontSize = 11.5.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = if (isInverted) FontWeight.SemiBold else FontWeight.Medium,
                                            letterSpacing = (-0.1).sp,
                                        ),
                                        color = labelColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
                repeat((4 - items.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_suggested_list"),
            ) {
                items.forEachIndexed { idx, app ->
                    key(app.packageName) {
                        val isInverted = highlightFirstInverted && idx == 0
                        DrawerAppRow(
                            app = app,
                            isPinned = app.packageName in pinnedPackages,
                            showAppIcons = false,
                            iconBitmap = null,
                            isInverted = isInverted,
                            onClick = { onLaunchApp(app) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAppLongPress(app)
                            },
                            testTagPrefix = "drawer_suggested_row_",
                        )
                        if (idx < items.lastIndex && !isInverted) {
                            EditorialDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerAppRow(
    app: LauncherApp,
    isPinned: Boolean,
    showAppIcons: Boolean,
    iconBitmap: ImageBitmap?,
    isInverted: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTagPrefix: String = "drawer_app_",
) {
    val palette = FolioThemeTokens.palette
    val rowShape = SquircleShape(14.dp)
    val textColor = if (isInverted) palette.primaryButtonText else palette.inkPrimary
    val secondaryColor = if (isInverted) palette.primaryButtonText.copy(alpha = 0.76f) else palette.inkSecondary
    val semanticsText = if (isPinned) {
        "${app.displayLabel}, pinned to home. Long press for options."
    } else {
        "${app.displayLabel}. Long press for options."
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isInverted) {
                    Modifier
                        .padding(vertical = 2.dp)
                        .clip(rowShape)
                        .background(palette.primaryButton)
                        .testTag("drawer_suggested_first_inverted")
                } else {
                    Modifier
                }
            ),
    ) {
        TactileRow(
            onClick = onClick,
            onLongClick = onLongClick,
            minHeight = 48.dp,
            modifier = Modifier
                .testTag("$testTagPrefix${app.packageName}")
                .semantics { contentDescription = semanticsText },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isInverted) 14.dp else 0.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (showAppIcons) {
                    val iconMod = Modifier.size(26.dp)
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            colorFilter = if (isInverted) {
                                ColorFilter.tint(palette.primaryButtonText, BlendMode.SrcIn)
                            } else {
                                null
                            },
                            modifier = iconMod,
                        )
                    } else {
                        Spacer(modifier = iconMod)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Text(
                    text = app.displayLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = if (isInverted) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = (-0.15).sp,
                    ),
                    color = textColor,
                    modifier = Modifier.weight(1f),
                )
                if (isPinned) {
                    Text(
                        text = stringResource(R.string.app_action_home_pinned),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = GeometricSans,
                            fontSize = 12.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = secondaryColor,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlphabetFastScroller(
    letters: List<String>,
    onSelectLetter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val reducedMotion = rememberReducedMotion()
    var lastLetter by remember { mutableStateOf<String?>(null) }
    var railHeightPx by remember { mutableIntStateOf(1) }

    fun pickLetter(y: Float) {
        if (letters.isEmpty() || railHeightPx <= 0) return
        val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.9999f)
        val idx = (fraction * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val letter = letters[idx]
        if (letter != lastLetter) {
            lastLetter = letter
            onSelectLetter(letter)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .width(28.dp)
            .testTag("drawer_alphabet_rail"),
        contentAlignment = Alignment.Center,
    ) {
        val letterRowHeight = 14.dp
        val verticalGap = if (letters.size > 1) {
            val avail = (maxHeight - 16.dp - letterRowHeight * letters.size) / (letters.size - 1)
            avail.coerceIn(2.5.dp, 10.dp)
        } else {
            0.dp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { offset -> pickLetter(offset.y) },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            pickLetter(change.position.y)
                        },
                        onDragEnd = { lastLetter = null },
                        onDragCancel = { lastLetter = null },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(verticalGap, Alignment.CenterVertically),
        ) {
            letters.forEach { letter ->
                val isActive = letter == lastLetter
                val letterScale by animateFloatAsState(
                    targetValue = if (isActive && !reducedMotion) 1.24f else 1f,
                    animationSpec = if (reducedMotion) snap() else FolioMotion.tactileSpring(),
                    label = "alpha_scale",
                )
                Box(
                    modifier = Modifier
                        .height(letterRowHeight)
                        .graphicsLayer {
                            scaleX = letterScale
                            scaleY = letterScale
                        }
                        .clickable(onClick = { onSelectLetter(letter) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GeometricSans,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.2.sp,
                        ),
                        color = if (isActive) palette.crimson else palette.inkSecondary.copy(alpha = 0.84f),
                    )
                }
            }
        }
    }
}
