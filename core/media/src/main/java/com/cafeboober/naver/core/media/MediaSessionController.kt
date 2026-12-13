package com.cafeboober.naver.core.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Control de música externa vía MediaSession (sin SDKs propietarios).
 * Elige automáticamente la sesión que está sonando; si ninguna suena, la más reciente.
 * Si no hay ninguna, [state] = null y el panel se oculta.
 */
class MediaSessionController(private val context: Context) {

    private val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val listener = ComponentName(context, MediaListenerService::class.java)
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<MediaState?>(null)
    val state: StateFlow<MediaState?> = _state.asStateFlow()

    private var active: MediaController? = null
    private var lastArtKey: String? = null
    private var lastArt: Bitmap? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> select(list.orEmpty()) }
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = refresh()
    }

    init { instance = this }

    val hasPermission: Boolean
        get() = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun permissionIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun start() {
        if (!hasPermission) return
        runCatching { msm.addOnActiveSessionsChangedListener(sessionsListener, listener, main) }
        refresh()
    }

    fun stop() {
        runCatching { msm.removeOnActiveSessionsChangedListener(sessionsListener) }
        active?.unregisterCallback(callback); active = null
    }

    fun refresh() {
        if (!hasPermission) return
        val sessions = runCatching { msm.getActiveSessions(listener) }.getOrDefault(emptyList())
        select(sessions)
    }

    private fun select(sessions: List<MediaController>) {
        val pick = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
        if (pick?.sessionToken != active?.sessionToken) {
            active?.unregisterCallback(callback)
            active = pick
            pick?.registerCallback(callback, main)
        }
        publish()
    }

    private fun publish() {
        val c = active ?: run { _state.value = null; return }
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val artKey = "${c.packageName}|$title|$artist"
        if (artKey != lastArtKey) {
            lastArtKey = artKey
            lastArt = (md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART))?.let(::downscale)
        }
        val pi = c.playbackInfo
        val remote = pi?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
        _state.value = MediaState(
            appPackage = c.packageName,
            appLabel = appLabel(c.packageName),
            title = title,
            artist = artist,
            art = lastArt,
            isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            volume = if (remote) pi!!.currentVolume else audio.getStreamVolume(AudioManager.STREAM_MUSIC),
            maxVolume = if (remote) pi!!.maxVolume else audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
        )
    }

    fun playPause() {
        val c = active ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }
    fun next() { active?.transportControls?.skipToNext() }
    fun previous() { active?.transportControls?.skipToPrevious() }

    fun setVolume(v: Int) {
        val c = active
        if (c?.playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) c.setVolumeTo(v, 0)
        else audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
        publish()
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun downscale(b: Bitmap): Bitmap {
        val max = 160
        if (b.width <= max && b.height <= max) return b
        val s = max.toFloat() / maxOf(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true)
    }

    companion object {
        @Volatile internal var instance: MediaSessionController? = null
    }
}
