package com.example.ui.components

import android.text.format.DateUtils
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CalendarSearchItem
import com.example.data.ContactSearchItem
import com.example.data.FileSearchItem
import com.example.data.NotificationSearchItem
import com.example.data.SmsSearchItem
import com.example.data.WidgetSearchItem
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.theme.GeometricSans
import com.example.ui.theme.INTER_OPENTYPE_TABULAR
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun SearchIconWell(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val palette = FolioThemeTokens.palette
    val wellShape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(wellShape)
            .background(palette.nestedField)
            .bottomEdgeSpecularRim(wellShape, palette.catchlightL0),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.inkPrimary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun ContactResultRow(
    item: ContactSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val subtitle = item.phoneNumber?.takeIf { it.isNotBlank() } ?: "Contact"
    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_contact_${item.id}")
            .semantics { contentDescription = "${item.displayName}, $subtitle" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.Outlined.Person)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun NotificationResultRow(
    item: NotificationSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val timeLabel = remember(item.postTimeMillis) { formatRelativeShort(item.postTimeMillis) }
    val primary = item.title.ifBlank { item.appLabel }
    val secondary = listOfNotNull(
        item.appLabel.takeIf { it.isNotBlank() && it != primary },
        item.text.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_notification_${item.key.hashCode()}")
            .semantics { contentDescription = "$primary, $secondary" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.Outlined.Notifications)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = primary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (timeLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                            ),
                            color = palette.inkSecondary,
                            maxLines = 1,
                        )
                    }
                }
                if (secondary.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = GeometricSans,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SmsResultRow(
    item: SmsSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val timeLabel = remember(item.dateMillis) { formatRelativeShort(item.dateMillis) }
    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_sms_${item.id}")
            .semantics { contentDescription = "Message from ${item.displayName}: ${item.body}" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.Outlined.Sms)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = GeometricSans,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (timeLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = GeometricSans,
                                fontSize = 11.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                            ),
                            color = palette.inkSecondary,
                            maxLines = 1,
                        )
                    }
                }
                if (item.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.body.replace('\n', ' '),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = GeometricSans,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun WidgetResultRow(
    item: WidgetSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val pillShape = RoundedCornerShape(percent = 50)
    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_widget_${item.provider.flattenToShortString()}")
            .semantics { contentDescription = "${item.label} widget from ${item.appLabel}, size ${item.cellSpan}" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.Outlined.Widgets)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.appLabel} · ${item.cellSpan}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(palette.secondaryButton)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Pin widget",
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun FileResultRow(
    item: FileSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val sizeLabel = remember(item.sizeBytes) { formatBytes(item.sizeBytes) }
    val subtitle = if (sizeLabel.isNotEmpty()) "${item.locationLabel} · $sizeLabel" else item.locationLabel
    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_file_${item.uri.hashCode()}")
            .semantics { contentDescription = "${item.displayName}, $subtitle" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.AutoMirrored.Outlined.InsertDriveFile)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CalendarResultRow(
    item: CalendarSearchItem,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val dateLabel = remember(item.beginMillis, item.allDay) {
        formatCalendarWhen(item.beginMillis, item.allDay)
    }
    val subtitle = listOfNotNull(
        dateLabel,
        item.location?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    TactileRow(
        onClick = onClick,
        minHeight = 52.dp,
        modifier = Modifier
            .testTag("search_calendar_${item.eventId}_${item.beginMillis}")
            .semantics { contentDescription = "${item.title}, $subtitle" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconWell(icon = Icons.Outlined.CalendarToday)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GeometricSans,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = INTER_OPENTYPE_TABULAR,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SearchAccessRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val palette = FolioThemeTokens.palette
    val pillShape = RoundedCornerShape(percent = 50)
    TactileRow(
        onClick = onClick,
        minHeight = 50.dp,
        modifier = Modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeometricSans,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GeometricSans,
                    fontSize = 12.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = palette.crimson,
                modifier = Modifier
                    .clip(pillShape)
                    .background(palette.secondaryButton)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
            )
        }
    }
}

private fun formatRelativeShort(timeMillis: Long): String {
    if (timeMillis <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - timeMillis
    return when {
        diff < DateUtils.MINUTE_IN_MILLIS -> "now"
        diff < DateUtils.HOUR_IN_MILLIS -> "${(diff / DateUtils.MINUTE_IN_MILLIS).coerceAtLeast(1)}m"
        diff < DateUtils.DAY_IN_MILLIS -> "${diff / DateUtils.HOUR_IN_MILLIS}h"
        diff < 7 * DateUtils.DAY_IN_MILLIS -> "${diff / DateUtils.DAY_IN_MILLIS}d"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timeMillis))
    }
}

private fun formatCalendarWhen(beginMillis: Long, allDay: Boolean): String {
    if (beginMillis <= 0L) return ""
    val pattern = if (allDay) "EEE, MMM d · All day" else "EEE, MMM d · h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(beginMillis))
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.getDefault(), "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.getDefault(), "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.getDefault(), "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
