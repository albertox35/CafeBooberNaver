package com.cafeboober.naver.core.media

import android.service.notification.NotificationListenerService

/**
 * Servicio vacío: Android exige un NotificationListener habilitado por el usuario para
 * poder leer las MediaSessions activas de OTRAS apps (Spotify, YT Music, Deezer, Podcasts…).
 * No leemos ni guardamos notificaciones.
 */
class MediaListenerService : NotificationListenerService() {
    override fun onListenerConnected() { MediaSessionController.instance?.refresh() }
}
