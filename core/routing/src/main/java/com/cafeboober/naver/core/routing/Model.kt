package com.cafeboober.naver.core.routing

import com.cafeboober.naver.core.capability.LatLon

/** Perfiles de ruteo (multi-perfil). `brf` = nombre de archivo en brouter/profiles2. */
enum class RoutingProfile(val brf: String, val label: String) {
    MOTO("motonav", "Moto"),
    AUTO("car-fast", "Auto"),
    BICI("trekking", "Bici"),
}

enum class ManeuverType {
    STRAIGHT, LEFT, SLIGHT_LEFT, SHARP_LEFT, RIGHT, SLIGHT_RIGHT, SHARP_RIGHT,
    KEEP_LEFT, KEEP_RIGHT, UTURN, ROUNDABOUT, EXIT_LEFT, EXIT_RIGHT, ARRIVE,
}

data class RoutePoint(val lat: Double, val lon: Double, val elevation: Double, val timeSec: Float) {
    val latLon get() = LatLon(lat, lon)
}

data class Maneuver(
    val type: ManeuverType,
    val pointIndex: Int,          // índice en RouteResult.points
    val distanceFromStart: Double,
    val roundaboutExit: Int = 0,
)

/** Límite de velocidad que empieza en [pointIndex] (km/h, null = desconocido). */
data class SpeedLimitMark(val pointIndex: Int, val kmh: Int?, val highway: String?)

data class RouteResult(
    val profile: RoutingProfile,
    val points: List<RoutePoint>,
    val cumulativeDistance: DoubleArray,  // metros desde el inicio, por punto
    val maneuvers: List<Maneuver>,
    val speedLimits: List<SpeedLimitMark>,
    val ascendM: Int,
) {
    val distanceM: Double get() = cumulativeDistance.lastOrNull() ?: 0.0
    val durationSec: Int get() = points.lastOrNull()?.timeSec?.toInt() ?: 0
}

class RoutingException(msg: String) : Exception(msg)
