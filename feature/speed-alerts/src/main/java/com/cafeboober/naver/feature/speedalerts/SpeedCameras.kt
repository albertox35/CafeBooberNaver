package com.cafeboober.naver.feature.speedalerts

import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SpeedCamera(val pos: LatLon, val maxKmh: Int?)

/**
 * Radares de OSM (highway=speed_camera). Se descargan UNA vez vía Overpass (con internet)
 * a un CSV pequeño (lat,lon,maxspeed) y luego funcionan 100% offline.
 * Índice en rejilla de 0.05° (~5 km) → búsqueda O(1) por fix.
 */
class SpeedCameraRepo(private val csv: File) {
    private val grid = HashMap<Long, MutableList<SpeedCamera>>()
    var count = 0
        private set

    fun load() {
        grid.clear(); count = 0
        if (!csv.exists()) return
        csv.forEachLine { line ->
            val p = line.split(',')
            if (p.size >= 2) {
                val lat = p[0].toDoubleOrNull() ?: return@forEachLine
                val lon = p[1].toDoubleOrNull() ?: return@forEachLine
                add(SpeedCamera(LatLon(lat, lon), p.getOrNull(2)?.toIntOrNull()))
            }
        }
    }

    private fun key(lat: Double, lon: Double) = (Math.floor(lat / CELL).toLong() shl 32) or (Math.floor(lon / CELL).toLong() and 0xffffffffL)
    private fun add(c: SpeedCamera) { grid.getOrPut(key(c.pos.lat, c.pos.lon)) { mutableListOf() } += c; count++ }

    fun near(p: LatLon): List<SpeedCamera> {
        val out = ArrayList<SpeedCamera>()
        for (dy in -1..1) for (dx in -1..1) grid[key(p.lat + dy * CELL, p.lon + dx * CELL)]?.let(out::addAll)
        return out
    }

    /** Descarga radares de México desde Overpass API. Devuelve cuántos guardó. */
    suspend fun downloadFromOverpass(minLat: Double = 14.0, minLon: Double = -118.5, maxLat: Double = 33.0, maxLon: Double = -86.5): Int =
        withContext(Dispatchers.IO) {
            val q = """[out:json][timeout:120];node["highway"="speed_camera"]($minLat,$minLon,$maxLat,$maxLon);out;"""
            val conn = URL("https://overpass-api.de/api/interpreter").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"; conn.doOutput = true
            conn.connectTimeout = 20_000; conn.readTimeout = 180_000
            conn.setRequestProperty("User-Agent", "CafeBooberNaver/1.0")
            conn.outputStream.use { it.write(("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()) }
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val els = JSONObject(json).getJSONArray("elements")
            val sb = StringBuilder()
            for (i in 0 until els.length()) {
                val e = els.getJSONObject(i)
                val ms = e.optJSONObject("tags")?.optString("maxspeed")?.toIntOrNull()
                sb.append(e.getDouble("lat")).append(',').append(e.getDouble("lon")).append(',').append(ms ?: "").append('\n')
            }
            csv.parentFile?.mkdirs()
            csv.writeText(sb.toString())
            load()
            els.length()
        }

    private companion object { const val CELL = 0.05 }
}
