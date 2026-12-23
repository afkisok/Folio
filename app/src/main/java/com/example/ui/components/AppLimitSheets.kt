package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.formatUsageDuration
import com.example.ui.theme.EditorialSerif
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import com.example.ui.theme.TABULAR_NUMERALS

/**
 * Compact modal sheet for setting or clearing a per-app daily screen-time limit.
 * Reuses [ExpandedModalScaffold] so backdrop blur, zoom-out, and scrim stay coupled.
 */
@Composable
fun SetAppLimitSheet(
    appLabel: String,
    currentLimitMinutes: Int?,
    todayUsageMillis: Long,
    onSetLimit: (minutes: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()

    var customMinutesText by remember(currentLimitMinutes) {
        mutableStateOf(
            if (currentLimitMinutes != null && currentLimitMinutes !in listOf(15, 30, 60, 120)) {
                currentLimitMinutes.toString()
            } else {
                ""
            }
        )
    }

    val presets = listOf(
        null to stringResource(R.string.wellbeing_limit_off),
        15 to stringResource(R.string.wellbeing_limit_15m),
        30 to stringResource(R.string.wellbeing_limit_30m),
        60 to stringResource(R.string.wellbeing_limit_1h),
        120 to stringResource(R.string.wellbeing_limit_2h),
    )

    ExpandedModalScaffold(
        eyebrow = AnnotatedString(stringResource(R.string.wellbeing_limit_set_title).uppercase()),
        onDismiss = onDismiss,
        testTag = "app_limit_sheet",
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = EditorialSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                    ),
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${formatUsageDuration(todayUsageMillis)} today",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick preset pills: Off | 15m | 30m | 1h | 2h
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { (minutes, label) ->
                    val isSelected = currentLimitMinutes == minutes
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) palette.inkPrimary else Color.Transparent,
                        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                        label = "limit_preset_bg_$label",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (isSelected) palette.canvas else palette.inkSecondary,
                        animationSpec = if (reducedMotion) snap() else FolioMotion.colorSpec(),
                        label = "limit_preset_fg_$label",
                    )
                    val tag = if (minutes == null) "app_limit_preset_off" else "app_limit_preset_${minutes}m"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetLimit(minutes)
                                onDismiss()
                            }
                            .testTag(tag)
                            .semantics {
                                role = Role.RadioButton
                                contentDescription = if (minutes == null) {
                                    "Turn off daily limit for $appLabel"
                                } else {
                                    "Set $label daily limit for $appLabel"
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(percent = 50))
                                .background(bg)
                                .then(
                                    if (!isSelected) {
                                        Modifier.border(1.dp, palette.seam, RoundedCornerShape(percent = 50))
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                                ),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider()
            Spacer(modifier = Modifier.height(12.dp))

            // Custom minutes input
            val parsedCustom = customMinutesText.trim().toIntOrNull()?.takeIf { it in 1..1440 }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val inputShape = RoundedCornerShape(percent = 50)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(inputShape)
                        .background(palette.nestedField)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (customMinutesText.isEmpty()) {
                        Text(
                            text = "Custom minutes (e.g. 45)",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 13.sp,
                            ),
                            color = palette.inkTertiary,
                        )
                    }
                    BasicTextField(
                        value = customMinutesText,
                        onValueChange = { next ->
                            customMinutesText = next.filter { it.isDigit() }.take(4)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (parsedCustom != null) {
                                    onSetLimit(parsedCustom)
                                    onDismiss()
                                }
                            }
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TABULAR_NUMERALS,
                            color = palette.inkPrimary,
                        ),
                        cursorBrush = SolidColor(palette.crimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_limit_custom_input"),
                    )
                }

                EditorialPillButton(
                    text = "Set",
                    filled = true,
                    enabled = parsedCustom != null,
                    testTag = "app_limit_custom_save_button",
                    onClick = {
                        if (parsedCustom != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetLimit(parsedCustom)
                            onDismiss()
                        }
                    },
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

/**
 * Soft guard confirmation/override sheet shown when launching an app that has exceeded its daily limit.
 */
@Composable
fun AppLimitOverrideSheet(
    appLabel: String,
    usedMillis: Long,
    limitMinutes: Int,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current

    ExpandedModalScaffold(
        eyebrow = AnnotatedString(stringResource(R.string.wellbeing_limit_override_title).uppercase()),
        onDismiss = onDismiss,
        testTag = "app_limit_override_sheet",
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        ) {
            Text(
                text = appLabel,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = EditorialSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                ),
                color = palette.inkPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.wellbeing_limit_override_desc, appLabel),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = GeometricSans,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                ),
                color = palette.inkSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${formatUsageDuration(usedMillis)} used · ${formatUsageDuration(limitMinutes * 60_000L)} limit",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GeometricSans,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                ),
                color = palette.crimson,
            )

            Spacer(modifier = Modifier.height(20.dp))
            EditorialDivider()
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorialPillButton(
                    text = stringResource(R.string.wellbeing_limit_override_continue),
                    filled = false,
                    testTag = "app_limit_override_continue_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onContinue()
                    },
                )
                Spacer(modifier = Modifier.weight(1f))
                EditorialPillButton(
                    text = stringResource(R.string.wellbeing_limit_override_pause),
                    filled = true,
                    testTag = "app_limit_override_pause_button",
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                )
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}
