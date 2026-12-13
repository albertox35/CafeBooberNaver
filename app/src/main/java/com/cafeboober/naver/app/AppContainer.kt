package com.cafeboober.naver.app

import android.content.Context
import android.util.Log
import com.cafeboober.naver.core.capability.AppPaths
import com.cafeboober.naver.core.capability.CapabilityDetector
import com.cafeboober.naver.core.capability.DeviceCapability
import com.cafeboober.naver.core.capability.FeatureFlag
import com.cafeboober.naver.core.capability.detectFeatures
import com.cafeboober.naver.core.media.MediaSessionController
import com.cafeboober.naver.core.routing.BRouterEngine
import com.cafeboober.naver.core.tts.VoiceGuide
import com.cafeboober.naver.feature.navigation.LocationSource
import com.cafeboober.naver.feature.search.PoiSearch
import com.cafeboober.naver.feature.speedalerts.SpeedCameraRepo
import com.cafeboober.naver.feature.waypoints.FavoritesStore
import java.io.File

/**
 * DI manual (sin Hilt/Dagger → menos APK, arranque más rápido en armv7).
 * Los módulos "pesados" son lazy: si el FeatureFlag no está, nunca se instancian
 * y no consumen RAM.
 */
class AppContainer(private val context: Context) {
    val detector = CapabilityDetector(context)
    var capability: DeviceCapability = detector.detect()
        private set
    var flags: Set<FeatureFlag> = detectFeatures(capability)
        private set

    init { Log.i("Capability", "$capability → $flags") }

    /** Re-evalúa conectividad (tráfico) y espacio libre (GPX) sin reiniciar la app. */
    fun refreshCapabilities() {
        capability = detector.detect(); flags = detectFeatures(capability)
    }

    val prefs = context.getSharedPreferences("cafe", Context.MODE_PRIVATE)

    fun root(): File = AppPaths.root(context)

    val routing by lazy {
        // En equipos chicos se limita la caché de BRouter para no pasar de ~100 MB de RAM.
        val mem = if (capability.isLowRam) capability.memoryClassMb.coerceAtMost(48) else capability.memoryClassMb.coerceAtMost(128)
        BRouterEngine(AppPaths.segments(context), AppPaths.profiles(context), mem)
    }
    val voice by lazy { VoiceGuide(context) }
    val media by lazy { MediaSessionController(context) }
    val location by lazy { LocationSource(context) }
    val favorites by lazy { FavoritesStore(File(AppPaths.userData(context), "favorites.json")) }
    val cameras by lazy { SpeedCameraRepo(File(AppPaths.osm(context), "speed_cameras.csv")).also { it.load() } }
    val poi by lazy { PoiSearch(AppPaths.poiFile(context)) }
    val data by lazy { DataManager(context, this) }
}
