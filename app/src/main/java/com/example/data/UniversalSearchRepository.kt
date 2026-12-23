package com.example.data

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

private const val MAX_RESULTS_PER_SOURCE = 8
private const val MAX_FILE_RESULTS = 18
private const val MAX_INDEXED_FILES = 30_000
private const val MAX_STORAGE_DEPTH = 12
private const val FILE_INDEX_TTL_MS = 45_000L

/**
 * Returns a stable (year, dayOfYear) key for an agenda item. All-day events are stored in UTC by
 * Android CalendarProvider, so reading them in UTC avoids shifting them to the previous local day.
 */
fun dayKeyForAgendaItem(item: AgendaItem): Pair<Int, Int> {
    val cal = if (item.isAllDay) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    } else {
        Calendar.getInstance()
    }
    cal.timeInMillis = item.startMillis
    return cal.get(Calendar.YEAR) to cal.get(Calendar.DAY_OF_YEAR)
}

/**
 * Removes duplicate calendar events synced across multiple accounts/calendars by matching
 * normalized title and calendar start day (or exact begin timestamp for recurring same-day entries).
 */
fun deduplicateAgendaItems(items: List<AgendaItem>): List<AgendaItem> {
    if (items.size <= 1) return items
    val seen = LinkedHashSet<String>()
    return buildList {
        items.forEach { item ->
            val normalizedTitle = item.title.trim().lowercase(Locale.ROOT)
            val (year, dayOfYear) = dayKeyForAgendaItem(item)
            val dedupeKey = "$normalizedTitle|$year|$dayOfYear"
            if (seen.add(dedupeKey)) {
                add(item)
            }
        }
    }
}

class UniversalSearchRepository(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val packageManager = appContext.packageManager
    private val fileProviderAuthority = "${appContext.packageName}.fileprovider"

    private data class IndexedStorageFile(
        val file: File,
        val name: String,
        val extension: String,
        val relativePath: String,
        val locationLabel: String,
        val sizeBytes: Long,
        val lastModifiedMillis: Long,
    )

    private val indexMutex = Mutex()

    @Volatile
    private var cachedFileIndex: List<IndexedStorageFile> = emptyList()

    @Volatile
    private var lastIndexBuiltMillis: Long = 0L

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun readPermissions(): UniversalSearchPermissions = UniversalSearchPermissions(
        hasContacts = hasPermission(Manifest.permission.READ_CONTACTS),
        hasNotifications = FolioNotificationListener.isEnabled(appContext),
        hasSms = hasPermission(Manifest.permission.READ_SMS),
        hasCalendar = hasPermission(Manifest.permission.READ_CALENDAR),
        hasAllFilesAccess = hasAllFilesAccess(),
    )

    fun hasCalendarPermission(): Boolean = hasPermission(Manifest.permission.READ_CALENDAR)

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    suspend fun refreshFileIndex(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) {
            cachedFileIndex = emptyList()
            lastIndexBuiltMillis = 0L
            return@withContext
        }
        val now = System.currentTimeMillis()
        if (!force && cachedFileIndex.isNotEmpty() && (now - lastIndexBuiltMillis) < FILE_INDEX_TTL_MS) {
            return@withContext
        }

        indexMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (!force && cachedFileIndex.isNotEmpty() && (lockedNow - lastIndexBuiltMillis) < FILE_INDEX_TTL_MS) {
                return@withLock
            }
            val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull()
            if (root == null || !root.exists() || !root.isDirectory) {
                cachedFileIndex = emptyList()
                lastIndexBuiltMillis = lockedNow
                return@withLock
            }

            val rootPath = root.absolutePath.trimEnd(File.separatorChar)
            val entries = ArrayList<IndexedStorageFile>(512)
            val visitedCanonicalDirs = HashSet<String>(256)
            val queue = ArrayDeque<Pair<File, Int>>()
            runCatching { root.canonicalPath }.getOrNull()?.let { visitedCanonicalDirs.add(it) }
            queue.addLast(root to 0)

            while (queue.isNotEmpty() && entries.size < MAX_INDEXED_FILES) {
                currentCoroutineContext().ensureActive()
                val (dir, depth) = queue.removeFirst()
                val children = try {
                    dir.listFiles()
                } catch (_: SecurityException) {
                    null
                } catch (_: Exception) {
                    null
                } ?: continue

                for (child in children) {
                    if (entries.size >= MAX_INDEXED_FILES) break
                    val childName = child.name
                    if (childName.isEmpty() || childName.startsWith(".")) continue

                    val isDir = try {
                        child.isDirectory
                    } catch (_: SecurityException) {
                        false
                    } catch (_: Exception) {
                        false
                    }

                    if (isDir) {
                        if (depth >= MAX_STORAGE_DEPTH) continue
                        val relDir = child.absolutePath
                            .removePrefix(rootPath)
                            .trimStart(File.separatorChar)
                        if (shouldSkipRelativeDirectory(relDir, childName)) continue

                        val canonical = runCatching { child.canonicalPath }.getOrNull()
                        if (canonical != null && !visitedCanonicalDirs.add(canonical)) continue
                        queue.addLast(child to (depth + 1))
                    } else {
                        val isRegularFile = try {
                            child.isFile
                        } catch (_: SecurityException) {
                            false
                        } catch (_: Exception) {
                            false
                        }
                        if (!isRegularFile) continue

                        val relPath = child.absolutePath
                            .removePrefix(rootPath)
                            .trimStart(File.separatorChar)
                        val parentRel = relPath.substringBeforeLast(File.separatorChar, "")
                        val locationLabel = formatLocationLabel(parentRel)
                        val ext = childName.substringAfterLast('.', "").lowercase(Locale.US)
                        val size = runCatching { child.length() }.getOrDefault(0L)
                        val modified = runCatching { child.lastModified() }.getOrDefault(0L)

                        entries.add(
                            IndexedStorageFile(
                                file = child,
                                name = childName,
                                extension = ext,
                                relativePath = relPath,
                                locationLabel = locationLabel,
                                sizeBytes = size,
                                lastModifiedMillis = modified,
                            )
                        )
                    }
                }
            }

            entries.sortByDescending { it.lastModifiedMillis }
            cachedFileIndex = entries
            lastIndexBuiltMillis = System.currentTimeMillis()
        }
    }

    private fun shouldSkipRelativeDirectory(relativePath: String, dirName: String): Boolean {
        if (dirName.equals(".thumbnails", ignoreCase = true)) return true
        val normalized = relativePath.replace('\\', '/')
        return normalized.equals("Android/data", ignoreCase = true) ||
            normalized.equals("Android/obb", ignoreCase = true) ||
            normalized.equals("Android/sandbox", ignoreCase = true) ||
            normalized.startsWith("Android/data/", ignoreCase = true) ||
            normalized.startsWith("Android/obb/", ignoreCase = true) ||
            normalized.startsWith("Android/sandbox/", ignoreCase = true)
    }

    private fun formatLocationLabel(parentRelative: String): String {
        if (parentRelative.isBlank()) return "Internal storage"
        val normalized = parentRelative.replace('\\', '/')
        val segments = normalized.split('/').filter { it.isNotBlank() }
        return if (segments.size <= 2) {
            segments.joinToString("/")
        } else {
            "${segments.first()}/…/${segments.last()}"
        }
    }

    suspend fun search(
        rawQuery: String,
        scope: SearchScope,
    ): UniversalSearchResults = coroutineScope {
        val query = rawQuery.trim()
        if (query.isEmpty() || scope == SearchScope.APPS) {
            return@coroutineScope UniversalSearchResults()
        }

        val wantAll = scope == SearchScope.ALL
        val contactsDeferred = if (wantAll || scope == SearchScope.CONTACTS) {
            async(Dispatchers.IO) { queryContacts(query) }
        } else null
        val notifDeferred = if (wantAll || scope == SearchScope.NOTIFICATIONS) {
            async(Dispatchers.Default) { queryNotifications(query) }
        } else null
        val smsDeferred = if (wantAll || scope == SearchScope.SMS) {
            async(Dispatchers.IO) { querySms(query) }
        } else null
        val widgetsDeferred = if (wantAll || scope == SearchScope.WIDGETS) {
            async(Dispatchers.IO) { queryWidgets(query) }
        } else null
        val filesDeferred = if (wantAll || scope == SearchScope.FILES) {
            async(Dispatchers.IO) { queryFiles(query) }
        } else null
        val calendarDeferred = if (wantAll || scope == SearchScope.CALENDAR) {
            async(Dispatchers.IO) { queryCalendar(query) }
        } else null

        UniversalSearchResults(
            contacts = contactsDeferred?.await().orEmpty(),
            notifications = notifDeferred?.await().orEmpty(),
            sms = smsDeferred?.await().orEmpty(),
            widgets = widgetsDeferred?.await().orEmpty(),
            files = filesDeferred?.await().orEmpty(),
            calendar = calendarDeferred?.await().orEmpty(),
        )
    }

    private fun queryContacts(query: String): List<ContactSearchItem> {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return emptyList()
        val results = mutableListOf<ContactSearchItem>()
        val seenIds = mutableSetOf<Long>()
        val pattern = "%$query%"

        runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} LIKE ? OR " +
                "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
            val args = arrayOf(pattern, pattern)
            val sort = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"

            contentResolver.query(uri, projection, selection, args, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < MAX_RESULTS_PER_SOURCE) {
                    val id = cursor.getLong(idIdx)
                    if (!seenIds.add(id)) continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    results.add(
                        ContactSearchItem(
                            id = id,
                            lookupKey = cursor.getString(lookupIdx).orEmpty(),
                            displayName = name,
                            phoneNumber = cursor.getString(numberIdx)?.trim(),
                        )
                    )
                }
            }
        }
        return results
    }

    private fun queryNotifications(query: String): List<NotificationSearchItem> {
        if (!FolioNotificationListener.isEnabled(appContext)) return emptyList()
        return FolioNotificationListener.notifications.value
            .asSequence()
            .filter { item ->
                item.title.contains(query, ignoreCase = true) ||
                    item.text.contains(query, ignoreCase = true) ||
                    item.appLabel.contains(query, ignoreCase = true)
            }
            .take(MAX_RESULTS_PER_SOURCE)
            .toList()
    }

    private fun querySms(query: String): List<SmsSearchItem> {
        if (!hasPermission(Manifest.permission.READ_SMS)) return emptyList()
        val results = mutableListOf<SmsSearchItem>()
        val hasContacts = hasPermission(Manifest.permission.READ_CONTACTS)
        val contactNameCache = HashMap<String, String>()
        val pattern = "%$query%"

        runCatching {
            val uri = Telephony.Sms.CONTENT_URI
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
            )
            val selection = "${Telephony.Sms.BODY} LIKE ? OR ${Telephony.Sms.ADDRESS} LIKE ?"
            val args = arrayOf(pattern, pattern)
            val sort = "${Telephony.Sms.DATE} DESC"

            contentResolver.query(uri, projection, selection, args, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

                while (cursor.moveToNext() && results.size < MAX_RESULTS_PER_SOURCE) {
                    val address = cursor.getString(addrIdx)?.trim().orEmpty()
                    val body = cursor.getString(bodyIdx)?.trim().orEmpty()
                    if (address.isEmpty() && body.isEmpty()) continue
                    val displayName = if (hasContacts && address.isNotEmpty()) {
                        contactNameCache.getOrPut(address) {
                            lookupContactName(address) ?: address
                        }
                    } else {
                        address.ifEmpty { "Message" }
                    }
                    results.add(
                        SmsSearchItem(
                            id = cursor.getLong(idIdx),
                            threadId = cursor.getLong(threadIdx),
                            address = address,
                            displayName = displayName,
                            body = body,
                            dateMillis = cursor.getLong(dateIdx),
                        )
                    )
                }
            }
        }
        return results
    }

    private fun lookupContactName(phoneNumber: String): String? = runCatching {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber),
        )
        contentResolver.query(
            lookupUri,
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() } else null
        }
    }.getOrNull()

    private fun queryWidgets(query: String): List<WidgetSearchItem> {
        val manager = AppWidgetManager.getInstance(appContext) ?: return emptyList()
        val providers = runCatching { manager.installedProviders }.getOrNull().orEmpty()
        val appLabelCache = HashMap<String, String>()
        val results = mutableListOf<WidgetSearchItem>()

        for (info in providers) {
            val provider = info.provider ?: continue
            val pkg = provider.packageName
            val appLabel = appLabelCache.getOrPut(pkg) {
                runCatching {
                    val ai = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg)
            }
            val widgetLabel = runCatching { info.loadLabel(packageManager) }
                .getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: appLabel

            if (widgetLabel.contains(query, ignoreCase = true) ||
                appLabel.contains(query, ignoreCase = true)
            ) {
                val cols = estimateGridCells(info.minWidth)
                val rows = estimateGridCells(info.minHeight)
                results.add(
                    WidgetSearchItem(
                        provider = provider,
                        label = widgetLabel,
                        appLabel = appLabel,
                        packageName = pkg,
                        cellSpan = "${cols}×${rows}",
                    )
                )
                if (results.size >= MAX_RESULTS_PER_SOURCE) break
            }
        }
        return results
    }

    private fun estimateGridCells(minDimenPx: Int): Int {
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val dp = minDimenPx / density
        return ceil((dp + 30f) / 70f).toInt().coerceIn(1, 5)
    }

    private suspend fun queryFiles(query: String): List<FileSearchItem> {
        if (hasAllFilesAccess()) {
            if (cachedFileIndex.isEmpty()) {
                refreshFileIndex(force = true)
            }
            val snapshot = cachedFileIndex
            if (snapshot.isNotEmpty()) {
                val trimmed = query.trim()
                val normalizedExtQuery = trimmed.removePrefix(".").lowercase(Locale.US)
                val isExtSearch = trimmed.startsWith(".") && normalizedExtQuery.isNotEmpty()

                val scored = ArrayList<Pair<Int, IndexedStorageFile>>(MAX_FILE_RESULTS * 2)
                for (entry in snapshot) {
                    val score = when {
                        entry.name.startsWith(trimmed, ignoreCase = true) -> 0
                        entry.name.contains(trimmed, ignoreCase = true) -> 1
                        isExtSearch && entry.extension == normalizedExtQuery -> 2
                        entry.relativePath.contains(trimmed, ignoreCase = true) -> 3
                        else -> continue
                    }
                    scored.add(score to entry)
                }

                return scored
                    .sortedWith(
                        compareBy<Pair<Int, IndexedStorageFile>> { it.first }
                            .thenByDescending { it.second.lastModifiedMillis }
                    )
                    .asSequence()
                    .mapNotNull { (_, entry) ->
                        if (!entry.file.exists()) return@mapNotNull null
                        val contentUri = runCatching {
                            FileProvider.getUriForFile(appContext, fileProviderAuthority, entry.file)
                        }.getOrNull() ?: return@mapNotNull null
                        FileSearchItem(
                            uri = contentUri,
                            displayName = entry.name,
                            mimeType = resolveMimeType(entry.extension),
                            locationLabel = entry.locationLabel,
                            sizeBytes = entry.sizeBytes,
                            lastModifiedMillis = entry.lastModifiedMillis,
                        )
                    }
                    .take(MAX_FILE_RESULTS)
                    .toList()
            }
        }

        // Zero-permission fallback for MediaStore Downloads on Android 10+ when All Files Access is not yet granted
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        val results = mutableListOf<FileSearchItem>()
        val seenNames = mutableSetOf<String>()
        runCatching {
            val uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.MIME_TYPE,
                MediaStore.Downloads.SIZE,
                MediaStore.Downloads.DATE_MODIFIED,
            )
            val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%$query%")
            val sort = "${MediaStore.Downloads.DATE_MODIFIED} DESC"

            contentResolver.query(uri, projection, selection, args, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Downloads.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                val modIdx = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)

                while (cursor.moveToNext() && results.size < MAX_FILE_RESULTS) {
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    val fileUri = ContentUris.withAppendedId(uri, cursor.getLong(idIdx))
                    val size = cursor.getLong(sizeIdx)
                    if (!seenNames.add("$name|$size")) continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                    val mime = cursor.getString(mimeIdx)?.takeIf { it.isNotBlank() } ?: resolveMimeType(ext)
                    results.add(
                        FileSearchItem(
                            uri = fileUri,
                            displayName = name,
                            mimeType = mime,
                            locationLabel = "Downloads",
                            sizeBytes = size,
                            lastModifiedMillis = cursor.getLong(modIdx) * 1000L,
                        )
                    )
                }
            }
        }
        return results
    }

    private fun resolveMimeType(extension: String): String {
        if (extension.isBlank()) return "*/*"
        val systemMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        if (!systemMime.isNullOrBlank()) return systemMime
        return when (extension) {
            "md" -> "text/markdown"
            "json" -> "application/json"
            "csv" -> "text/csv"
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain"
            else -> "*/*"
        }
    }

    private fun queryCalendar(query: String): List<CalendarSearchItem> {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) return emptyList()
        val results = mutableListOf<CalendarSearchItem>()
        val now = System.currentTimeMillis()
        val start = now - TimeUnit.DAYS.toMillis(14)
        val end = now + TimeUnit.DAYS.toMillis(90)

        runCatching {
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, start)
            ContentUris.appendId(builder, end)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val selection = "${CalendarContract.Instances.TITLE} LIKE ? OR " +
                "${CalendarContract.Instances.EVENT_LOCATION} LIKE ?"
            val pattern = "%$query%"
            val args = arrayOf(pattern, pattern)
            val sort = "${CalendarContract.Instances.BEGIN} ASC"

            contentResolver.query(builder.build(), projection, selection, args, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext() && results.size < MAX_RESULTS_PER_SOURCE) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    results.add(
                        CalendarSearchItem(
                            eventId = cursor.getLong(idIdx),
                            title = title,
                            beginMillis = cursor.getLong(beginIdx),
                            endMillis = cursor.getLong(endIdx),
                            allDay = cursor.getInt(allDayIdx) != 0,
                            location = cursor.getString(locIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    )
                }
            }
        }
        return results
    }

    fun openContact(item: ContactSearchItem): Boolean = runCatching {
        val lookupUri = ContactsContract.Contacts.getLookupUri(item.id, item.lookupKey)
        val intent = Intent(Intent.ACTION_VIEW, lookupUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openNotification(item: NotificationSearchItem): Boolean {
        val pi = item.contentIntent
        if (pi != null) {
            val sent = runCatching {
                pi.send()
                true
            }.getOrDefault(false)
            if (sent) return true
        }
        return runCatching {
            val launch = packageManager.getLaunchIntentForPackage(item.packageName) ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    fun openSms(item: SmsSearchItem): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("smsto:${Uri.encode(item.address)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun pinWidget(item: WidgetSearchItem): Boolean {
        val manager = AppWidgetManager.getInstance(appContext) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            runCatching { manager.requestPinAppWidget(item.provider, null, null) }.getOrDefault(false)
        } else {
            false
        }
    }

    fun openFile(item: FileSearchItem): Boolean = runCatching {
        val resolvedMime = item.mimeType.ifBlank { "*/*" }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, resolvedMime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openCalendarEvent(item: CalendarSearchItem): Boolean = runCatching {
        val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, item.eventId)
        val intent = Intent(Intent.ACTION_VIEW, eventUri).apply {
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    suspend fun getTodayAgenda(): List<AgendaItem> = withContext(Dispatchers.IO) {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) return@withContext emptyList()
        val results = mutableListOf<AgendaItem>()
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis

        runCatching {
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startOfDay)
            ContentUris.appendId(builder, endOfDay)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val sort = "${CalendarContract.Instances.BEGIN} ASC"

            contentResolver.query(builder.build(), projection, null, null, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext() && results.size < 8) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    results.add(
                        AgendaItem(
                            id = cursor.getLong(idIdx),
                            title = title,
                            startMillis = cursor.getLong(beginIdx),
                            endMillis = cursor.getLong(endIdx),
                            location = cursor.getString(locIdx)?.trim().orEmpty(),
                            isAllDay = cursor.getInt(allDayIdx) != 0,
                        )
                    )
                }
            }
        }
        results
    }

    suspend fun getUpcomingAgenda(limit: Int = 4): List<AgendaItem> = withContext(Dispatchers.IO) {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val endWindow = now + TimeUnit.DAYS.toMillis(7)
        val raw = queryAgendaWindow(startMillis = now, endMillis = endWindow)
        deduplicateAgendaItems(raw).take(limit)
    }

    suspend fun getMonthAgenda(year: Int, monthZeroIndexed: Int): List<AgendaItem> = withContext(Dispatchers.IO) {
        if (!hasPermission(Manifest.permission.READ_CALENDAR)) return@withContext emptyList()
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMillis = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val endMillis = cal.timeInMillis - 1L
        deduplicateAgendaItems(queryAgendaWindow(startMillis = startMillis, endMillis = endMillis))
    }

    private fun queryAgendaWindow(startMillis: Long, endMillis: Long): List<AgendaItem> {
        val results = mutableListOf<AgendaItem>()
        runCatching {
            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val sort = "${CalendarContract.Instances.BEGIN} ASC"

            contentResolver.query(builder.build(), projection, null, null, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)

                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    results.add(
                        AgendaItem(
                            id = cursor.getLong(idIdx),
                            title = title,
                            startMillis = cursor.getLong(beginIdx),
                            endMillis = cursor.getLong(endIdx),
                            location = cursor.getString(locIdx)?.trim().orEmpty(),
                            isAllDay = cursor.getInt(allDayIdx) != 0,
                        )
                    )
                }
            }
        }
        return results
    }

    fun openAgendaEvent(item: AgendaItem): Boolean = runCatching {
        val eventUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, item.id)
        val intent = Intent(Intent.ACTION_VIEW, eventUri).apply {
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, item.startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, item.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun launchWebSearch(engine: WebSearchEngine, query: String): Boolean = runCatching {
        val encoded = Uri.encode(query.trim())
        val url = engine.urlTemplate.replace("%s", encoded)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openCalendarApp(): Boolean = runCatching {
        val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(builder, System.currentTimeMillis())
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = builder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openNotificationListenerSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }
    }

    fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${appContext.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching {
                appContext.startActivity(appIntent)
                true
            }.getOrDefault(false)
            if (!opened) {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { appContext.startActivity(fallback) }
            }
        }
    }
}
