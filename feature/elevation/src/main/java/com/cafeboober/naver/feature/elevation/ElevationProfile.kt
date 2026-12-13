package com.cafeboober.naver.feature.elevation

import com.cafeboober.naver.core.routing.RouteResult

/**
 * Perfil de elevación de la ruta. La elevación ya viene en los segmentos .rd5 de BRouter
 * (SRTM integrado), así que no hace falta otro archivo DEM para esto.
 */
data class ElevationProfile(val distances: FloatArray, val elevations: FloatArray, val minM: Float, val maxM: Float, val ascentM: Int, val descentM: Int) {
    companion object {
        fun from(route: RouteResult, samples: Int = 160): ElevationProfile? {
            val pts = route.points
            if (pts.size < 2 || route.distanceM <= 0) return null
            val total = route.distanceM
            val d = FloatArray(samples); val e = FloatArray(samples)
            var j = 0
            for (s in 0 until samples) {
                val target = total * s / (samples - 1)
                while (j < pts.size - 2 && route.cumulativeDistance[j + 1] < target) j++
                val d0 = route.cumulativeDistance[j]; val d1 = route.cumulativeDistance[j + 1]
                val t = if (d1 > d0) ((target - d0) / (d1 - d0)).coerceIn(0.0, 1.0) else 0.0
                d[s] = target.toFloat()
                e[s] = (pts[j].elevation + t * (pts[j + 1].elevation - pts[j].elevation)).toFloat()
            }
            var up = 0.0; var down = 0.0
            for (i in 1 until pts.size) { val dz = pts[i].elevation - pts[i - 1].elevation; if (dz > 0) up += dz else down -= dz }
            return ElevationProfile(d, e, e.min(), e.max(), up.toInt(), down.toInt())
        }
    }
}
