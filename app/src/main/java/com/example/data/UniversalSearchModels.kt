package com.example.data

import android.app.PendingIntent
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.Immutable

enum class SearchScope(val label: String) {
    ALL("All"),
    APPS("Apps"),
    CONTACTS("Contacts"),
    NOTIFICATIONS("Notifications"),
    SMS("SMS"),
    WIDGETS("Widgets"),
    FILES("Files"),
    CALENDAR("Calendar"),
}

@Immutable
data class ContactSearchItem(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val phoneNumber: String?,
)

@Immutable
data class NotificationSearchItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
    val contentIntent: PendingIntent?,
)

@Immutable
data class SmsSearchItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val dateMillis: Long,
)

@Immutable
data class WidgetSearchItem(
    val provider: ComponentName,
    val label: String,
    val appLabel: String,
    val packageName: String,
    val cellSpan: String,
)

@Immutable
data class FileSearchItem(
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val locationLabel: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long = 0L,
)

@Immutable
data class CalendarSearchItem(
    val eventId: Long,
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val location: String?,
)

@Immutable
data class UniversalSearchPermissions(
    val hasContacts: Boolean = false,
    val hasNotifications: Boolean = false,
    val hasSms: Boolean = false,
    val hasCalendar: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
)

@Immutable
data class UniversalSearchResults(
    val contacts: List<ContactSearchItem> = emptyList(),
    val notifications: List<NotificationSearchItem> = emptyList(),
    val sms: List<SmsSearchItem> = emptyList(),
    val widgets: List<WidgetSearchItem> = emptyList(),
    val files: List<FileSearchItem> = emptyList(),
    val calendar: List<CalendarSearchItem> = emptyList(),
) {
    val totalNonAppCount: Int
        get() = contacts.size + notifications.size + sms.size + widgets.size + files.size + calendar.size

    fun countFor(scope: SearchScope): Int = when (scope) {
        SearchScope.ALL -> totalNonAppCount
        SearchScope.APPS -> 0
        SearchScope.CONTACTS -> contacts.size
        SearchScope.NOTIFICATIONS -> notifications.size
        SearchScope.SMS -> sms.size
        SearchScope.WIDGETS -> widgets.size
        SearchScope.FILES -> files.size
        SearchScope.CALENDAR -> calendar.size
    }

    val isEmpty: Boolean
        get() = totalNonAppCount == 0
}
