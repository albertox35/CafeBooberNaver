package com.cafeboober.naver.feature.navigation

import com.cafeboober.naver.core.capability.LatLon
import com.cafeboober.naver.core.routing.Maneuver
import com.cafeboober.naver.core.routing.ManeuverType
import com.cafeboober.naver.core.routing.RouteResult
import com.cafeboober.naver.core.tts.SpanishDistance
import com.cafeboober.naver.core.tts.VoiceGuide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos

data class NavState(
    val route: RouteResult? = null,
    val progressIndex: Int = 0,
    val traveledM: Double = 0.0,
    val nextManeuver: Maneuver? = null,
    val distanceToNextM: Double = 0.0,
    val remainingM: Double = 0.0,
    val remainingSec: Int = 0,
    val offRoute: Boolean = false,
    val arrived: Boolean = false,
    val rerouting: Boolean = false,
)

/**
 * Turn-by-turn: proyecta cada fix GPS sobre la ruta, calcula la próxima maniobra,
 * anuncia por voz (lejos / cerca / ahora) y detecta desvíos.
 * Toda la matemática es O(ventana) por fix — nada de recorrer la ruta completa.
 */
class NavigationSession(
    private val voice: VoiceGuide,
    private val onRerouteNeeded: (from: LatLon, bearing: Float?) -> Unit,
) {
    private val _state = MutableStateFlow(NavState())
    val state: StateFlow<NavState> = _state.asStateFlow()

    private val announced = HashMap<Int, Int>() // maneuverIdx → nivel anunciado (1 lejos, 2 cerca, 3 ahora)
    private var offRouteCount = 0
    private var lastRerouteAt = 0L

    fun start(route: RouteResult, announce: Boolean = true) {
        announced.clear(); offRouteCount = 0
        _state.value = NavState(route = route, remainingM = route.distanceM, remainingSec = route.durationSec,
            nextManeuver = route.maneuvers.firstOrNull())
        if (announce) {
            val km = SpanishDistance.spoken(route.distanceM)
            voice.speak("Ruta calculada, $km. ${route.maneuvers.firstOrNull()?.let { "Luego " + Instructions.action(it) } ?: ""}")
        }
    }

    fun stop() { _state.value = NavState() }

    fun markRerouting() { _state.value = _state.value.copy(rerouting = true) }

    fun onFix(fix: Fix) {
        val s = _state.value
        val route = s.route ?: return
        if (s.arrived) return
        val (idx, dist, along) = project(route, fix.pos, s.progressIndex)

        // ¿Fuera de ruta? umbral adaptado a precisión del GPS
        val threshold = 40.0 + fix.accuracyM.coerceAtMost(40f)
        offRouteCount = if (dist > threshold) offRouteCount + 1 else 0
        val offRoute = offRouteCount >= 3
        if (offRoute && !s.rerouting && System.currentTimeMillis() - lastRerouteAt > 10_000) {
            lastRerouteAt = System.currentTimeMillis()
            voice.speak("Recalculando")
            _state.value = s.copy(offRoute = true, rerouting = true)
            onRerouteNeeded(fix.pos, fix.bearing)
            return
        }

        val next = route.maneuvers.firstOrNull { it.distanceFromStart > along + 5 } ?: route.maneuvers.lastOrNull()
        val toNext = (next?.distanceFromStart ?: route.distanceM) - along
        val remaining = (route.distanceM - along).coerceAtLeast(0.0)
        val total = route.distanceM.coerceAtLeast(1.0)
        val arrived = remaining < 25 && next?.type == ManeuverType.ARRIVE

        _state.value = s.copy(
            progressIndex = idx, traveledM = along, nextManeuver = next, distanceToNextM = toNext,
            remainingM = remaining, remainingSec = (route.durationSec * remaining / total).toInt(),
            offRoute = offRoute, arrived = arrived,
        )
        if (next != null) announce(route, next, toNext, fix.speedKmh)
        if (arrived) voice.speak("Has llegado a tu destino")
    }

    private fun announce(route: RouteResult, m: Maneuver, dist: Double, speedKmh: Float) {
        val key = route.maneuvers.indexOf(m)
        val level = announced[key] ?: 0
        // Distancias según velocidad: en carretera se avisa antes.
        val far = if (speedKmh > 80) 1500.0 else if (speedKmh > 50) 800.0 else 400.0
        val near = if (speedKmh > 80) 500.0 else if (speedKmh > 50) 250.0 else 120.0
        val now = (speedKmh / 3.6 * 4).coerceIn(20.0, 60.0) // ~4 s antes
        val action = Instructions.action(m)
        when {
            m.type == ManeuverType.ARRIVE -> if (level < 2 && dist < near) {
                voice.speak("En ${SpanishDistance.spoken(dist)}, $action"); announced[key] = 3
            }
            dist <= now && level < 3 -> { voice.speak(action.replaceFirstChar { it.uppercase() }); announced[key] = 3 }
            dist <= near && level < 2 -> { voice.speak("En ${SpanishDistance.spoken(dist)}, $action"); announced[key] = 2 }
            dist <= far && dist > near && level < 1 -> { voice.speak("En ${SpanishDistance.spoken(dist)}, $action"); announced[key] = 1 }
        }
    }

    /** Proyección local alrededor del último índice: devuelve (índice, distancia a la ruta, metros recorridos). */
    private fun project(route: RouteResult, p: LatLon, from: Int): Triple<Int, Double, Double> {
        val pts = route.points
        if (pts.size < 2) return Triple(0, 0.0, 0.0)
        val start = (from - 5).coerceAtLeast(0)
        val end = (from + 300).coerceAtMost(pts.size - 1)
        var best = Triple(from, Double.MAX_VALUE, route.cumulativeDistance[from])
        val kx = 111_320.0 * cos(Math.toRadians(p.lat)); val ky = 110_540.0
        for (i in start until end) {
            val a = pts[i]; val b = pts[i + 1]
            val ax = (a.lon - p.lon) * kx; val ay = (a.lat - p.lat) * ky
            val bx = (b.lon - p.lon) * kx; val by = (b.lat - p.lat) * ky
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
            val cx = ax + t * dx; val cy = ay + t * dy
            val d = Math.sqrt(cx * cx + cy * cy)
            if (d < best.second) best = Triple(i, d, route.cumulativeDistance[i] + t * Math.sqrt(len2))
        }
        return best
    }
}
