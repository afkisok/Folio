package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DarkTone
import com.example.data.LauncherSettings
import com.example.data.LightTone
import com.example.data.ThemeMode
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.SquircleShape

@Composable
fun QuickSettingsSheet(
    settings: LauncherSettings,
    onSaveSettings: (LauncherSettings) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    var expandedToneMenuMode by remember { mutableStateOf<ThemeMode?>(null) }

    val eyebrowText = buildAnnotatedString {
        append("PREFERENCES FOR ")
        withStyle(SpanStyle(color = palette.crimson, fontWeight = FontWeight.SemiBold)) {
            append("FOLIO")
        }
    }

    ExpandedModalScaffold(
        eyebrow = eyebrowText,
        onDismiss = onDismiss,
        testTag = "quick_settings_sheet",
        maxWidth = 512.dp,
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(top = 16.dp, bottom = 20.dp),
        ) {
            ModalTitleHeading(
                text = stringResource(R.string.settings_title),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )

            Spacer(modifier = Modifier.height(14.dp))

            ModalMicroLabel(
                text = stringResource(R.string.settings_appearance_label),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(10.dp))

            val systemLabel = stringResource(R.string.settings_theme_system)
            val lightLabel = stringResource(R.string.settings_theme_light)
            val darkLabel = stringResource(R.string.settings_theme_dark)
            val options = listOf(
                ThemeMode.SYSTEM to systemLabel,
                ThemeMode.LIGHT to if (settings.themeMode == ThemeMode.LIGHT) settings.lightTone.label else lightLabel,
                ThemeMode.DARK to if (settings.themeMode == ThemeMode.DARK) settings.darkTone.label else darkLabel,
            )
            val pillOptions = options.map { (mode, label) ->
                RecessedPillOption(
                    label = label,
                    testTag = "theme_option_${mode.name.lowercase()}",
                    showDropdownIndicator = (mode == ThemeMode.LIGHT && settings.themeMode == ThemeMode.LIGHT) ||
                        (mode == ThemeMode.DARK && settings.themeMode == ThemeMode.DARK),
                )
            }
            val selectedIndex = options.indexOfFirst { it.first == settings.themeMode }.coerceAtLeast(0)
            RecessedPillSelector(
                options = pillOptions,
                selectedIndex = selectedIndex,
                reducedMotion = reducedMotion,
                barTestTag = "settings_theme_pills",
                onSelectIndex = { index ->
                    val targetMode = options.getOrNull(index)?.first ?: return@RecessedPillSelector
                    onSaveSettings(settings.copy(themeMode = targetMode))
                    expandedToneMenuMode = when (targetMode) {
                        ThemeMode.LIGHT, ThemeMode.DARK -> targetMode
                        ThemeMode.SYSTEM -> null
                    }
                },
                onReselectIndex = { index ->
                    val targetMode = options.getOrNull(index)?.first
                    if (targetMode == ThemeMode.LIGHT || targetMode == ThemeMode.DARK) {
                        expandedToneMenuMode = targetMode
                    }
                },
                optionOverlay = { index ->
                    val pillMode = options.getOrNull(index)?.first
                    if (pillMode == ThemeMode.LIGHT) {
                        DropdownMenu(
                            expanded = expandedToneMenuMode == ThemeMode.LIGHT,
                            onDismissRequest = { expandedToneMenuMode = null },
                            containerColor = palette.floating,
                            shape = SquircleShape(18.dp),
                            modifier = Modifier.testTag("settings_light_tone_dropdown_menu"),
                        ) {
                            LightTone.entries.forEach { tone ->
                                val isChosen = settings.lightTone == tone
                                DropdownMenuItem(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("tone_option_${tone.name.lowercase()}"),
                                    text = {
                                        Text(
                                            text = tone.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = GeometricSans,
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = palette.inkPrimary,
                                        )
                                    },
                                    trailingIcon = if (isChosen) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.crimson,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        expandedToneMenuMode = null
                                        onSaveSettings(
                                            settings.copy(
                                                themeMode = ThemeMode.LIGHT,
                                                lightTone = tone,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    } else if (pillMode == ThemeMode.DARK) {
                        DropdownMenu(
                            expanded = expandedToneMenuMode == ThemeMode.DARK,
                            onDismissRequest = { expandedToneMenuMode = null },
                            containerColor = palette.floating,
                            shape = SquircleShape(18.dp),
                            modifier = Modifier.testTag("settings_dark_tone_dropdown_menu"),
                        ) {
                            DarkTone.entries.forEach { tone ->
                                val isChosen = settings.darkTone == tone
                                DropdownMenuItem(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("tone_option_${tone.name.lowercase()}"),
                                    text = {
                                        Text(
                                            text = tone.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = GeometricSans,
                                                fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = palette.inkPrimary,
                                        )
                                    },
                                    trailingIcon = if (isChosen) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = palette.crimson,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        expandedToneMenuMode = null
                                        onSaveSettings(
                                            settings.copy(
                                                themeMode = ThemeMode.DARK,
                                                darkTone = tone,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)
            Spacer(modifier = Modifier.height(14.dp))

            ModalMicroLabel(
                text = stringResource(R.string.settings_display_label),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
            Spacer(modifier = Modifier.height(6.dp))

            SettingsSwitchRow(
                title = stringResource(R.string.settings_24h_time),
                subtitle = stringResource(R.string.settings_24h_time_desc),
                checked = settings.use24Hour,
                horizontalPadding = horizontalPadding,
                onCheckedChange = { checked ->
                    onSaveSettings(settings.copy(use24Hour = checked))
                },
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_show_icons),
                subtitle = stringResource(R.string.settings_show_icons_desc),
                checked = settings.showAppIcons,
                horizontalPadding = horizontalPadding,
                onCheckedChange = { checked ->
                    onSaveSettings(settings.copy(showAppIcons = checked))
                },
                modifier = Modifier.testTag("settings_show_icons_row"),
            )

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)
            Spacer(modifier = Modifier.height(8.dp))

            TactileRow(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenDefaultHomeSettings()
                },
                minHeight = 60.dp,
                modifier = Modifier.testTag("settings_default_home_row"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_default_home),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.inkPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_default_home_desc),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 12.sp,
                            ),
                            color = palette.inkSecondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    horizontalPadding: Dp,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val washColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.035f)
    } else {
        palette.hover
    }
    val bg by animateColorAsState(
        targetValue = if (pressed) washColor else Color.Transparent,
        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
        label = "switch_row_bg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(horizontal = horizontalPadding, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = GeometricSans,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.inkPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = GeometricSans,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Normal,
                ),
                color = palette.inkSecondary,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.primaryButtonText,
                checkedTrackColor = palette.primaryButton,
                uncheckedThumbColor = palette.inkSecondary,
                uncheckedTrackColor = palette.nestedField,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
