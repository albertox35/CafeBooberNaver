package com.cafeboober.naver.feature.speedalerts

import com.cafeboober.naver.core.capability.LatLon
import com.cafeboober.naver.core.routing.RouteResult
import com.cafeboober.naver.core.routing.RoutingTiles
import kotlin.math.abs

data class SpeedAlertState(
    val speedKmh: Int = 0,
    val limitKmh: Int? = null,
    val overspeed: Boolean = false,
    val cameraAheadM: Int? = null,
    val cameraLimit: Int? = null,
)

sealed interface SpeedAlertEvent {
    data class Camera(val distanceM: Int, val limit: Int?) : SpeedAlertEvent
    data class Overspeed(val limit: Int) : SpeedAlertEvent
}

/**
 * Límite actual: maxspeed de OSM (vía tags de BRouter) o, si no hay, el default mexicano
 * según tipo de vía. Radar: el más cercano ADELANTE (±35° del rumbo) a < 600 m.
 */
class SpeedAlertEngine(private val cameras: SpeedCameraRepo, private val tolerance: Int = 8) {
    private var lastCameraWarned: SpeedCamera? = null
    private var lastOverspeedAt = 0L

    fun update(pos: LatLon, speedKmh: Float, bearing: Float?, route: RouteResult?, routeIndex: Int, onEvent: (SpeedAlertEvent) -> Unit): SpeedAlertState {
        val limit = route?.let { limitAt(it, routeIndex) }
        val speed = speedKmh.toInt()
        val over = limit != null && speed > limit + tolerance
        if (over && System.currentTimeMillis() - lastOverspeedAt > 30_000) {
            lastOverspeedAt = System.currentTimeMillis(); onEvent(SpeedAlertEvent.Overspeed(limit!!))
        }

        var cam: SpeedCamera? = null; var camDist = Double.MAX_VALUE
        if (bearing != null && speedKmh > 15) {
            for (c in cameras.near(pos)) {
                val d = pos.distanceTo(c.pos)
                if (d > 600 || d >= camDist) continue
                val diff = abs(((pos.bearingTo(c.pos) - bearing + 540) % 360) - 180)
                if (diff < 35) { cam = c; camDist = d }
            }
        }
        if (cam != null && cam != lastCameraWarned && camDist < 400) {
            lastCameraWarned = cam; onEvent(SpeedAlertEvent.Camera(camDist.toInt(), cam.maxKmh ?: limit))
        }
        return SpeedAlertState(speed, cam?.maxKmh ?: limit, over, cam?.let { camDist.toInt() }, cam?.maxKmh)
    }

    companion object {
        fun limitAt(route: RouteResult, idx: Int): Int? {
            val mark = route.speedLimits.lastOrNull { it.pointIndex <= idx } ?: return null
            if (mark.kmh != null) return mark.kmh
            val p = route.points.getOrNull(idx)
            val inCdmx = p != null && RoutingTiles.stateAt(p.lat, p.lon) == "Ciudad de México"
            return if (inCdmx) defaultLimitCdmx(mark.highway) else defaultLimitMx(mark.highway)
        }

        /**
         * Reglamento de Tránsito de la Ciudad de México, art. 9 (a falta de señalamiento):
         * carriles centrales de acceso controlado 80, vías primarias 50, secundarias y laterales 40,
         * tránsito calmado 30, zonas escolares/hospitales 20. Mapeo a tipos de vía de OSM:
         * motorway/trunk = carriles centrales; *_link = laterales/accesos; primary/secondary = primarias.
         */
        fun defaultLimitCdmx(highway: String?): Int? = when (highway) {
            "motorway", "trunk" -> 80
            "motorway_link", "trunk_link" -> 40
            "primary", "secondary" -> 50
            "tertiary", "primary_link", "secondary_link", "tertiary_link", "unclassified", "residential" -> 40
            "living_street", "service" -> 20
            else -> null
        }

        /** Límites genéricos (Reglamento de Tránsito en Carreteras Federales / reglamentos urbanos). */
        fun defaultLimitMx(highway: String?): Int? = when (highway) {
            "motorway" -> 110
            "trunk" -> 100
            "motorway_link", "trunk_link" -> 60
            "primary" -> 80
            "secondary" -> 70
            "tertiary", "primary_link", "secondary_link" -> 60
            "unclassified" -> 50
            "residential" -> 40
            "living_street", "service" -> 20
            else -> null
        }
    }
}
