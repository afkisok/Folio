package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppCategory
import com.example.data.AppShortcutItem
import com.example.data.AppShortcutsState
import com.example.data.LauncherApp
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR

@Composable
fun AppActionsSheet(
    app: LauncherApp,
    isPinned: Boolean,
    pinnedCount: Int,
    shortcutsState: AppShortcutsState,
    showAppIcons: Boolean,
    appIcon: ImageBitmap?,
    onOpenApp: () -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onTogglePin: () -> Unit,
    onChangeCategory: (AppCategory) -> Unit,
    onOpenAppInfo: () -> Unit,
    onShareApp: () -> Unit,
    onUninstallApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    val categoryOptions = remember {
        AppCategory.entries.map { cat ->
            RecessedPillOption(
                label = cat.label,
                testTag = "override_cat_${cat.name.lowercase()}",
            )
        }
    }
    val selectedCategoryIndex = remember(app.category) {
        AppCategory.entries.indexOf(app.category).coerceAtLeast(0)
    }

    val eyebrowText = buildAnnotatedString {
        append("APP IN ")
        withStyle(SpanStyle(color = palette.crimson, fontWeight = FontWeight.SemiBold)) {
            append(app.category.label.uppercase())
        }
    }

    ExpandedModalScaffold(
        eyebrow = eyebrowText,
        onDismiss = onDismiss,
        testTag = "app_actions_sheet",
        maxWidth = 512.dp,
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(top = 16.dp, bottom = 20.dp)
                .animateContentSize(
                    animationSpec = if (reducedMotion) snap() else FolioMotion.calmSizeSpring()
                ),
        ) {
            // Untruncated bold modal heading with crisp FilterQuality.None dot-matrix app icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showAppIcons && appIcon != null) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(34.dp),
                    )
                }
                ModalTitleHeading(
                    text = app.displayLabel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_actions_sheet_title"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Recessed pill category selector matching the app drawer filter
            ModalMicroLabel(
                text = stringResource(R.string.app_action_drawer_category_label),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(8.dp))
            RecessedPillSelector(
                options = categoryOptions,
                selectedIndex = selectedCategoryIndex,
                reducedMotion = reducedMotion,
                barTestTag = "action_category_selector",
                onSelectIndex = { index ->
                    val target = AppCategory.entries.getOrNull(index) ?: return@RecessedPillSelector
                    onChangeCategory(target)
                },
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )

            // Explicit SHORTCUTS section showing loaded items or explicit status tag
            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)
            Spacer(modifier = Modifier.height(14.dp))
            ModalMicroLabel(
                text = stringResource(R.string.app_action_app_shortcuts_label),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(6.dp))

            when (shortcutsState) {
                AppShortcutsState.Loading -> {
                    ModalMicroLabel(
                        text = stringResource(R.string.app_shortcuts_loading),
                        color = palette.inkTertiary,
                        modifier = Modifier
                            .padding(horizontal = horizontalPadding, vertical = 8.dp)
                            .testTag("shortcuts_status_loading"),
                    )
                }

                AppShortcutsState.DefaultHomeRequired -> {
                    TactileRow(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenDefaultHomeSettings()
                        },
                        minHeight = 48.dp,
                        modifier = Modifier.testTag("shortcuts_status_default_home_required"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ModalMicroLabel(
                                text = stringResource(R.string.app_shortcuts_default_home_required),
                                color = palette.inkSecondary,
                            )
                            Text(
                                text = "Set default",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 12.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = palette.crimson,
                            )
                        }
                    }
                }

                AppShortcutsState.Empty -> {
                    ModalMicroLabel(
                        text = stringResource(R.string.app_shortcuts_empty),
                        color = palette.inkTertiary,
                        modifier = Modifier
                            .padding(horizontal = horizontalPadding, vertical = 8.dp)
                            .testTag("shortcuts_status_empty"),
                    )
                }

                is AppShortcutsState.Loaded -> {
                    shortcutsState.items.forEach { shortcut ->
                        ModalShortcutRow(
                            shortcut = shortcut,
                            horizontalPadding = horizontalPadding,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLaunchShortcut(shortcut)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)
            Spacer(modifier = Modifier.height(14.dp))

            ModalMicroLabel(
                text = stringResource(R.string.app_action_actions_label),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionIconPillButton(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.app_action_open),
                    containerColor = palette.primaryButton,
                    iconColor = palette.primaryButtonText,
                    applyTopRim = false,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenApp()
                    },
                    testTag = "action_open_app",
                    modifier = Modifier.weight(1f),
                )

                val pinLabel = when {
                    isPinned -> stringResource(R.string.app_action_unpin)
                    pinnedCount >= 6 -> "${stringResource(R.string.app_action_pin)} (Max 6)"
                    else -> stringResource(R.string.app_action_pin)
                }
                ActionIconPillButton(
                    icon = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = pinLabel,
                    containerColor = if (isPinned) palette.crimsonSoft else palette.secondaryButton,
                    iconColor = if (isPinned) palette.crimson else palette.inkPrimary,
                    applyTopRim = palette.isDark && !isPinned,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePin()
                    },
                    testTag = "action_toggle_pin",
                    modifier = Modifier.weight(1f),
                )

                ActionIconPillButton(
                    icon = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.app_action_info),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.inkPrimary,
                    applyTopRim = palette.isDark,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAppInfo()
                    },
                    testTag = "action_app_info",
                    modifier = Modifier.weight(1f),
                )

                ActionIconPillButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.app_action_share),
                    containerColor = palette.secondaryButton,
                    iconColor = palette.inkPrimary,
                    applyTopRim = palette.isDark,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShareApp()
                    },
                    testTag = "action_share_app",
                    modifier = Modifier.weight(1f),
                )

                if (!app.isSystemApp) {
                    ActionIconPillButton(
                        icon = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.app_action_uninstall),
                        containerColor = palette.crimsonSoft,
                        iconColor = palette.crimson,
                        applyTopRim = false,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUninstallApp()
                        },
                        testTag = "action_uninstall_app",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModalShortcutRow(
    shortcut: AppShortcutItem,
    horizontalPadding: Dp,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    TactileRow(
        onClick = onClick,
        minHeight = 48.dp,
        modifier = Modifier.testTag("action_shortcut_${shortcut.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (shortcut.icon != null) {
                Image(
                    bitmap = shortcut.icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(percent = 50)),
                )
            } else {
                val iconBoxShape = RoundedCornerShape(percent = 50)
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(iconBoxShape)
                        .background(palette.nestedField)
                        .bottomEdgeSpecularRim(iconBoxShape, palette.catchlightL0),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shortcut,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = shortcut.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = GeometricSans,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.15).sp,
                    fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                ),
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            if (shortcut.isStatic) {
                Text(
                    text = stringResource(R.string.app_shortcuts_static_tag),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}
