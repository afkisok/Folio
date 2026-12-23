package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans

/**
 * Lightweight expanded modal sheet for editing the persistent Scratchpad note without reserving
 * tall vertical space on Page 0. Couples automatically with [LocalModalBackdropState].
 */
@Composable
fun ScratchpadEditSheet(
    note: String,
    onNoteChange: (String) -> Unit,
    onOpenKeep: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    ExpandedModalScaffold(
        eyebrow = AnnotatedString(stringResource(R.string.widgets_scratchpad_label)),
        onDismiss = onDismiss,
        testTag = "scratchpad_edit_sheet",
    ) { horizontalPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 160.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                if (note.isEmpty()) {
                    Text(
                        text = stringResource(R.string.widgets_scratchpad_placeholder),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = GeometricSans,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                        ),
                        color = palette.inkTertiary,
                    )
                }
                BasicTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = GeometricSans,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = palette.inkPrimary,
                    ),
                    cursorBrush = SolidColor(palette.crimson),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 160.dp)
                        .focusRequester(focusRequester)
                        .testTag("scratchpad_modal_input"),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            EditorialDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditorialPillButton(
                    text = stringResource(R.string.widgets_scratchpad_clear),
                    filled = false,
                    enabled = note.isNotEmpty(),
                    testTag = "scratchpad_modal_clear_button",
                    onClick = { onNoteChange("") },
                )
                EditorialPillButton(
                    text = stringResource(R.string.widgets_open_keep),
                    filled = false,
                    testTag = "scratchpad_modal_keep_button",
                    onClick = {
                        onDismiss()
                        onOpenKeep()
                    },
                )
                Spacer(modifier = Modifier.weight(1f))
                EditorialPillButton(
                    text = stringResource(R.string.widgets_scratchpad_done),
                    filled = true,
                    testTag = "scratchpad_modal_done_button",
                    onClick = onDismiss,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
