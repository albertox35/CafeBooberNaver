package com.cafeboober.naver.feature.traffic

import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class TrafficLevel(val label: String) { FREE("Fluido"), MODERATE("Moderado"), HEAVY("Lento"), JAM("Detenido"), UNKNOWN("—") }

data class TrafficInfo(val level: TrafficLevel, val currentKmh: Int?, val freeFlowKmh: Int?)

/** Proveedor intercambiable. El tráfico es lo ÚNICO que usa internet; todo lo demás es offline. */
interface TrafficProvider {
    val name: String
    suspend fun flowAt(p: LatLon): TrafficInfo?
}

/**
 * TomTom Traffic Flow (requiere API key gratuita de developer.tomtom.com; se guarda en Ajustes).
 * No hay fuente abierta de tráfico en tiempo real para México, por eso es opcional.
 */
class TomTomTrafficProvider(private val apiKey: String) : TrafficProvider {
    override val name = "TomTom"

    override suspend fun flowAt(p: LatLon): TrafficInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://api.tomtom.com/traffic/services/4/flowSegmentData/absolute/10/json?point=${p.lat},${p.lon}&unit=KMPH&key=$apiKey")
            val c = url.openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            if (c.responseCode != 200) return@runCatching null
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONObject("flowSegmentData")
            val cur = o.getInt("currentSpeed"); val free = o.getInt("freeFlowSpeed")
            TrafficInfo(levelOf(cur, free), cur, free)
        }.getOrNull()
    }
}

fun levelOf(current: Int, freeFlow: Int): TrafficLevel {
    if (freeFlow <= 0) return TrafficLevel.UNKNOWN
    val r = current.toDouble() / freeFlow
    return when {
        r > 0.8 -> TrafficLevel.FREE
        r > 0.55 -> TrafficLevel.MODERATE
        r > 0.25 -> TrafficLevel.HEAVY
        else -> TrafficLevel.JAM
    }
}
