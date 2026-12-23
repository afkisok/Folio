package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GeminiUiState
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans

@Composable
fun GeminiQuerySheet(
    geminiState: GeminiUiState,
    initialPrompt: String,
    onSubmitQuery: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    var inputText by remember { mutableStateOf(initialPrompt) }

    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank()) {
            inputText = initialPrompt
        }
    }

    val eyebrowText = buildAnnotatedString {
        append("QUICK QUERY WITH ")
        withStyle(SpanStyle(color = palette.crimson, fontWeight = FontWeight.SemiBold)) {
            append("GEMINI")
        }
        when (geminiState) {
            GeminiUiState.Loading -> {
                withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) { append(" · ") }
                append("THINKING")
            }
            is GeminiUiState.Streaming -> {
                withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) { append(" · ") }
                append("STREAMING")
            }
            is GeminiUiState.Error -> {
                withStyle(SpanStyle(color = palette.inkSecondary.copy(alpha = 0.5f))) { append(" · ") }
                append("ERROR")
            }
            else -> Unit
        }
    }

    ExpandedModalScaffold(
        eyebrow = eyebrowText,
        onDismiss = onDismiss,
        testTag = "gemini_query_sheet",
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
            ModalTitleHeading(
                text = stringResource(R.string.gemini_title),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Nested recessed input well + recessed shadow & bottom highlight in dark mode
            val inputShape = RoundedCornerShape(percent = 50)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(inputShape)
                    .background(palette.nestedField)
                    .recessedTrayDepth(
                        shape = inputShape,
                        insetShadowColor = palette.insetShadow,
                        bottomCatchlight = palette.catchlightL0,
                    )
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.gemini_input_placeholder),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 14.sp,
                            ),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                        ),
                        cursorBrush = SolidColor(palette.crimson),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSubmitQuery(inputText)
                                }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_input_field"),
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                ModalCapsuleButton(
                    text = stringResource(R.string.gemini_send),
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSubmitQuery(inputText)
                        }
                    },
                    primary = true,
                    testTag = "gemini_send_button",
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = palette.primaryButtonText,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider(startPadding = horizontalPadding, endPadding = horizontalPadding)
            Spacer(modifier = Modifier.height(14.dp))

            when (geminiState) {
                GeminiUiState.Idle -> {
                    val suggestions = listOf(
                        "One calm focus tip for today",
                        "Quick 10-minute dinner idea",
                        "Explain compounding simply",
                    )
                    ModalMicroLabel(
                        text = "SUGGESTIONS",
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    suggestions.forEach { prompt ->
                        TactileRow(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                inputText = prompt
                                onSubmitQuery(prompt)
                            },
                            minHeight = 48.dp,
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = GeometricSans,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.inkPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPadding, vertical = 11.dp),
                            )
                        }
                    }
                }

                GeminiUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding, vertical = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            color = palette.inkPrimary,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.gemini_thinking),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.inkSecondary,
                        )
                    }
                }

                is GeminiUiState.Streaming -> {
                    GeminiResponseSection(
                        prompt = geminiState.prompt,
                        answer = geminiState.text,
                        isStreaming = true,
                        horizontalPadding = horizontalPadding,
                        onClear = null,
                    )
                }

                is GeminiUiState.Success -> {
                    GeminiResponseSection(
                        prompt = geminiState.prompt,
                        answer = geminiState.text,
                        isStreaming = false,
                        horizontalPadding = horizontalPadding,
                        onClear = {
                            inputText = ""
                            onClear()
                        },
                    )
                }

                is GeminiUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        ModalMicroLabel(text = "ERROR", color = palette.crimson)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = geminiState.message,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GeometricSans,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.inkPrimary,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ModalCapsuleButton(
                                text = stringResource(R.string.gemini_retry),
                                onClick = { onSubmitQuery(geminiState.prompt) },
                                primary = true,
                                testTag = "gemini_retry_button",
                            )
                            ModalCapsuleButton(
                                text = stringResource(R.string.gemini_clear),
                                onClick = {
                                    inputText = ""
                                    onClear()
                                },
                                primary = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiResponseSection(
    prompt: String,
    answer: String,
    isStreaming: Boolean,
    horizontalPadding: Dp,
    onClear: (() -> Unit)?,
) {
    val palette = FolioThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
    ) {
        ModalMicroLabel(text = if (isStreaming) "RESPONSE · STREAMING" else "RESPONSE")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = prompt,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = GeometricSans,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = palette.inkSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = answer,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = GeometricSans,
                fontSize = 14.sp,
                lineHeight = 22.75.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = palette.inkBody,
            modifier = Modifier
                .testTag("gemini_answer_text")
                .semantics {
                    if (!isStreaming) {
                        liveRegion = LiveRegionMode.Polite
                    }
                },
        )
        if (onClear != null) {
            Spacer(modifier = Modifier.height(16.dp))
            ModalCapsuleButton(
                text = stringResource(R.string.gemini_clear),
                onClick = onClear,
                primary = false,
                testTag = "gemini_clear_button",
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}
