package com.cafeboober.naver.core.routing

import btools.router.BRouterBridge
import btools.router.OsmNodeNamed
import btools.router.OsmTrack
import btools.router.RoutingContext
import btools.router.RoutingEngine
import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Envoltura de BRouter como librería (sin la app BRouter instalada).
 * @param memoryClassMb heap de la app; BRouter lo usa para dimensionar su caché de segmentos.
 *                      En equipos de 1–2 GB conviene pasar un valor chico (≤ 64).
 */
class BRouterEngine(
    private val segmentsDir: File,
    private val profilesDir: File,
    private val memoryClassMb: Int,
) {
    @Volatile private var running: RoutingEngine? = null

    fun profileAvailable(p: RoutingProfile) =
        File(profilesDir, "${p.brf}.brf").exists() && File(profilesDir, "lookups.dat").exists()

    suspend fun route(
        from: LatLon,
        to: LatLon,
        profile: RoutingProfile,
        via: List<LatLon> = emptyList(),
        startBearing: Int? = null,
        timeoutMs: Long = 60_000,
    ): RouteResult = withContext(Dispatchers.Default) {
        val brf = File(profilesDir, "${profile.brf}.brf")
        if (!brf.exists()) throw RoutingException("Falta el perfil ${brf.name}")
        if (!File(profilesDir, "lookups.dat").exists()) throw RoutingException("Falta lookups.dat")

        val wps = ArrayList<OsmNodeNamed>()
        wps += node("from", from)
        via.forEachIndexed { i, v -> wps += node("via$i", v) }
        wps += node("to", to)

        val rc = RoutingContext().apply {
            localFunction = brf.absolutePath
            memoryclass = memoryClassMb
            // Sin esto BRouter deja turnInstructionMode en 0 (el "1 = auto" del perfil lo resuelve
            // la capa de servidor, que aquí no existe) y la ruta sale sin vueltas. 9 = formato interno.
            keyValues = hashMapOf("turnInstructionMode" to "9")
            if (startBearing != null) {
                startDirection = startBearing
                forceUseStartDirection = false
            }
        }
        val engine = RoutingEngine(null, null, segmentsDir, wps, rc)
        engine.quite = true
        running = engine
        try {
            engine.doRun(timeoutMs)
        } finally {
            running = null
        }
        engine.errorMessage?.let { throw RoutingException(translateError(it)) }
        val track = engine.foundTrack ?: throw RoutingException("No se encontró ruta")
        toResult(track, profile)
    }

    fun cancel() { running?.terminate() }

    private fun node(name: String, p: LatLon) = OsmNodeNamed().apply {
        this.name = name
        ilon = ((p.lon + 180.0) * 1e6 + 0.5).toInt()
        ilat = ((p.lat + 90.0) * 1e6 + 0.5).toInt()
    }

    private fun toResult(track: OsmTrack, profile: RoutingProfile): RouteResult {
        val nodes = track.nodes
        val pts = ArrayList<RoutePoint>(nodes.size)
        val cum = DoubleArray(nodes.size)
        val limits = ArrayList<SpeedLimitMark>()
        var lastLimit: Pair<Int?, String?>? = null
        nodes.forEachIndexed { i, n ->
            val p = RoutePoint(n.iLat / 1e6 - 90.0, n.iLon / 1e6 - 180.0, n.elev, n.time)
            if (i > 0) cum[i] = cum[i - 1] + pts[i - 1].latLon.distanceTo(p.latLon)
            pts += p
            BRouterBridge.wayTagsAt(n)?.let { tags ->
                val cur = parseMaxSpeed(tags) to tagValue(tags, "highway")
                if (cur != lastLimit) { limits += SpeedLimitMark(i, cur.first, cur.second); lastLimit = cur }
            }
        }
        val hints = BRouterBridge.voiceHints(track)
        val maneuvers = if (hints.any { it.command != BRouterBridge.CMD_END }) {
            ManeuverBuilder.fromBRouterHints(hints, cum)
        } else {
            ManeuverBuilder.fromGeometry(pts, cum) // respaldo si BRouter no generó indicaciones
        }
        return RouteResult(profile, pts, cum, maneuvers, limits, track.ascend)
    }

    private fun translateError(msg: String): String = when {
        "datafile" in msg && "not found" in msg -> "Faltan tiles de ruteo para esta zona ($msg)"
        "not mapped" in msg || "position not mapped" in msg -> "El punto no está cerca de una vía"
        "timeout" in msg.lowercase() -> "Tiempo agotado calculando la ruta"
        else -> msg
    }

    companion object {
        internal fun tagValue(tags: String, key: String): String? =
            tags.split(' ').firstOrNull { it.startsWith("$key=") }?.substringAfter('=')

        /** maxspeed=60 | 60 mph | MX:urban ... → km/h */
        internal fun parseMaxSpeed(tags: String): Int? {
            val v = tagValue(tags, "maxspeed") ?: return null
            v.toIntOrNull()?.let { return it }
            if (v.endsWith("mph")) return v.removeSuffix("mph").trim().toIntOrNull()?.let { (it * 1.609).toInt() }
            return when {
                v.endsWith("urban") -> 50
                v.endsWith("rural") -> 80
                v.endsWith("motorway") -> 110
                else -> null
            }
        }
    }
}
