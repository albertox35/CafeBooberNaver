package com.cafeboober.naver.core.routing

import btools.router.BRouterBridge

object ManeuverBuilder {

    internal fun fromBRouterHints(hints: List<BRouterBridge.Hint>, cumulative: DoubleArray): List<Maneuver> {
        val last = cumulative.size - 1
        val out = hints.mapNotNull { h ->
            val type = when (h.command) {
                BRouterBridge.CMD_LEFT -> ManeuverType.LEFT
                BRouterBridge.CMD_SLIGHT_LEFT -> ManeuverType.SLIGHT_LEFT
                BRouterBridge.CMD_SHARP_LEFT -> ManeuverType.SHARP_LEFT
                BRouterBridge.CMD_RIGHT -> ManeuverType.RIGHT
                BRouterBridge.CMD_SLIGHT_RIGHT -> ManeuverType.SLIGHT_RIGHT
                BRouterBridge.CMD_SHARP_RIGHT -> ManeuverType.SHARP_RIGHT
                BRouterBridge.CMD_KEEP_LEFT -> ManeuverType.KEEP_LEFT
                BRouterBridge.CMD_KEEP_RIGHT -> ManeuverType.KEEP_RIGHT
                BRouterBridge.CMD_UTURN -> ManeuverType.UTURN
                BRouterBridge.CMD_ROUNDABOUT -> ManeuverType.ROUNDABOUT
                BRouterBridge.CMD_EXIT_LEFT -> ManeuverType.EXIT_LEFT
                BRouterBridge.CMD_EXIT_RIGHT -> ManeuverType.EXIT_RIGHT
                BRouterBridge.CMD_STRAIGHT -> ManeuverType.STRAIGHT
                else -> null
            } ?: return@mapNotNull null
            val idx = h.indexInTrack.coerceIn(0, last)
            Maneuver(type, idx, cumulative[idx], h.roundaboutExit)
        }.sortedBy { it.pointIndex }.toMutableList()
        if (last >= 0) out += Maneuver(ManeuverType.ARRIVE, last, cumulative[last])
        return out
    }

    /**
     * Respaldo geométrico (si el perfil no genera voice hints): detecta giros por cambio
     * de rumbo suavizado en ±25 m. Puede dar falsos positivos en carreteras con muchas curvas.
     */
    fun fromGeometry(points: List<RoutePoint>, cumulative: DoubleArray): List<Maneuver> {
        val out = ArrayList<Maneuver>()
        var lastIdx = -1
        for (i in 1 until points.size - 1) {
            val a = backIndex(cumulative, i, 25.0); val b = fwdIndex(cumulative, i, 25.0)
            if (a == i || b == i) continue
            val inB = points[a].latLon.bearingTo(points[i].latLon)
            val outB = points[i].latLon.bearingTo(points[b].latLon)
            val turn = ((outB - inB + 540) % 360) - 180
            val abs = kotlin.math.abs(turn)
            if (abs < 35 || (lastIdx >= 0 && cumulative[i] - cumulative[lastIdx] < 40)) continue
            val type = when {
                abs > 160 -> ManeuverType.UTURN
                turn > 0 -> if (abs > 120) ManeuverType.SHARP_RIGHT else if (abs > 60) ManeuverType.RIGHT else ManeuverType.SLIGHT_RIGHT
                else -> if (abs > 120) ManeuverType.SHARP_LEFT else if (abs > 60) ManeuverType.LEFT else ManeuverType.SLIGHT_LEFT
            }
            out += Maneuver(type, i, cumulative[i]); lastIdx = i
        }
        if (points.isNotEmpty()) out += Maneuver(ManeuverType.ARRIVE, points.size - 1, cumulative.last())
        return out
    }

    private fun backIndex(c: DoubleArray, i: Int, d: Double): Int { var j = i; while (j > 0 && c[i] - c[j] < d) j--; return j }
    private fun fwdIndex(c: DoubleArray, i: Int, d: Double): Int { var j = i; while (j < c.size - 1 && c[j] - c[i] < d) j++; return j }
}
