package com.cafeboober.naver.core.capability

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Punto geográfico compartido entre módulos (sin depender de VTM ni de BRouter). */
data class LatLon(val lat: Double, val lon: Double) {
    fun distanceTo(o: LatLon): Double = haversine(lat, lon, o.lat, o.lon)
    fun bearingTo(o: LatLon): Double {
        val p1 = Math.toRadians(lat); val p2 = Math.toRadians(o.lat)
        val dl = Math.toRadians(o.lon - lon)
        val y = sin(dl) * cos(p2)
        val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
    override fun toString() = "%.5f,%.5f".format(lat, lon)
}

fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1); val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}
