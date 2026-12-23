package com.example.data

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class NowPlayingInfo(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val sessionActivity: PendingIntent?,
)

/**
 * Bound by the Android system once the user enables Notification Access for Folio.
 * Publishes an in-memory snapshot of active notifications and active media playback sessions.
 */
class FolioNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeControllers: List<MediaController> = emptyList()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updateNowPlaying(activeControllers)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            updateNowPlaying(activeControllers)
        }

        override fun onSessionDestroyed() {
            refreshMediaSessions()
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindControllers(controllers.orEmpty())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshSnapshot()
        attachMediaSessionObserver()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _activeNotifications.value = emptyList()
        detachMediaSessionObserver()
    }

    override fun onDestroy() {
        detachMediaSessionObserver()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSnapshot()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshSnapshot()
    }

    private fun attachMediaSessionObserver() {
        detachMediaSessionObserver()
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        mediaSessionManager = manager
        val component = ComponentName(this, FolioNotificationListener::class.java)
        try {
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component, mainHandler)
            bindControllers(manager.getActiveSessions(component).orEmpty())
        } catch (_: SecurityException) {
            _nowPlaying.value = null
        } catch (_: Exception) {
            _nowPlaying.value = null
        }
    }

    private fun refreshMediaSessions() {
        val manager = mediaSessionManager ?: return
        val component = ComponentName(this, FolioNotificationListener::class.java)
        try {
            bindControllers(manager.getActiveSessions(component).orEmpty())
        } catch (_: SecurityException) {
            bindControllers(emptyList())
        } catch (_: Exception) {
            bindControllers(emptyList())
        }
    }

    private fun detachMediaSessionObserver() {
        activeControllers.forEach { controller ->
            runCatching { controller.unregisterCallback(controllerCallback) }
        }
        activeControllers = emptyList()
        mediaSessionManager?.let { manager ->
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        }
        mediaSessionManager = null
        activeMediaController = null
        _nowPlaying.value = null
    }

    private fun bindControllers(controllers: List<MediaController>) {
        activeControllers.forEach { old ->
            runCatching { old.unregisterCallback(controllerCallback) }
        }
        activeControllers = controllers
        controllers.forEach { controller ->
            runCatching { controller.registerCallback(controllerCallback, mainHandler) }
        }
        updateNowPlaying(controllers)
    }

    private fun updateNowPlaying(controllers: List<MediaController>) {
        if (controllers.isEmpty()) {
            _nowPlaying.value = null
            return
        }

        val playingController = controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
        }
        val selected = playingController ?: controllers.firstOrNull { controller ->
            val state = controller.playbackState?.state
            val meta = controller.metadata
            val hasTitle = !(
                meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ).isNullOrBlank()
            hasTitle && (state == PlaybackState.STATE_PAUSED || state == PlaybackState.STATE_CONNECTING)
        }

        if (selected == null) {
            activeMediaController = null
            _nowPlaying.value = null
            return
        }

        activeMediaController = selected

        val metadata = selected.metadata
        val title = (
            metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            )?.trim().orEmpty()
        val artist = (
            metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            )?.trim().orEmpty()
        val playbackState = selected.playbackState?.state
        val isPlaying = playbackState == PlaybackState.STATE_PLAYING ||
            playbackState == PlaybackState.STATE_BUFFERING

        val pkg = selected.packageName.orEmpty()
        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        _nowPlaying.value = NowPlayingInfo(
            packageName = pkg,
            appLabel = appLabel,
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            sessionActivity = selected.sessionActivity,
        )
    }

    private fun refreshSnapshot() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        val pm = packageManager
        val appLabelCache = HashMap<String, String>()

        val mapped = current
            .asSequence()
            .filter { !it.isOngoing }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras ?: return@mapNotNull null
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = (
                    extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                        ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                        ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
                    )?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null

                val pkg = sbn.packageName
                val appLabel = appLabelCache.getOrPut(pkg) {
                    runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(ai).toString()
                    }.getOrDefault(pkg)
                }

                NotificationSearchItem(
                    key = sbn.key,
                    packageName = pkg,
                    appLabel = appLabel,
                    title = title.ifEmpty { appLabel },
                    text = text,
                    postTimeMillis = sbn.postTime,
                    contentIntent = sbn.notification.contentIntent,
                )
            }
            .sortedByDescending { it.postTimeMillis }
            .take(MAX_NOTIFICATIONS)
            .toList()

        _activeNotifications.value = mapped
    }

    companion object {
        private const val MAX_NOTIFICATIONS = 120
        private val _activeNotifications = MutableStateFlow<List<NotificationSearchItem>>(emptyList())
        val notifications: StateFlow<List<NotificationSearchItem>> = _activeNotifications.asStateFlow()

        private val _nowPlaying = MutableStateFlow<NowPlayingInfo?>(null)
        val nowPlaying: StateFlow<NowPlayingInfo?> = _nowPlaying.asStateFlow()

        @Volatile
        private var activeMediaController: MediaController? = null

        fun isEnabled(context: Context): Boolean {
            val enabledListeners = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            if (enabledListeners.isBlank()) return false
            val target = ComponentName(context, FolioNotificationListener::class.java)
            val targetFlat = target.flattenToString()
            return enabledListeners.split(':').any { entry ->
                entry == targetFlat || ComponentName.unflattenFromString(entry) == target
            }
        }

        fun togglePlayPause(context: Context): Boolean {
            val controller = activeMediaController
            if (controller != null) {
                val handled = runCatching {
                    val state = controller.playbackState?.state
                    val isPlaying = state == PlaybackState.STATE_PLAYING ||
                        state == PlaybackState.STATE_BUFFERING
                    if (isPlaying) {
                        controller.transportControls.pause()
                    } else {
                        controller.transportControls.play()
                    }
                    true
                }.getOrDefault(false)
                if (handled) return true
            }
            return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }

        fun skipToNext(context: Context): Boolean {
            val controller = activeMediaController
            if (controller != null) {
                val handled = runCatching {
                    controller.transportControls.skipToNext()
                    true
                }.getOrDefault(false)
                if (handled) return true
            }
            return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }

        fun skipToPrevious(context: Context): Boolean {
            val controller = activeMediaController
            if (controller != null) {
                val handled = runCatching {
                    controller.transportControls.skipToPrevious()
                    true
                }.getOrDefault(false)
                if (handled) return true
            }
            return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }

        private fun dispatchMediaKey(context: Context, keyCode: Int): Boolean {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return false
            val eventTime = SystemClock.uptimeMillis()
            return runCatching {
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
                )
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
                )
                true
            }.getOrDefault(false)
        }
    }
}
