package com.cafeboober.naver.feature.search

import android.database.sqlite.SQLiteDatabase
import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.text.Normalizer

data class SearchResult(val name: String, val pos: LatLon, val distanceM: Double, val kind: String?)

/** Categorías rápidas (botones grandes). `tag` se busca dentro del campo data del .poi. */
enum class QuickCategory(val label: String, val tag: String) {
    FUEL("Gasolinera", "amenity=fuel"),
    MOTO_SHOP("Taller moto", "shop=motorcycle"),
    REPAIR("Taller", "shop=car_repair"),
    HOTEL("Hotel", "tourism=hotel"),
    FOOD("Comida", "amenity=restaurant"),
    ATM("Cajero", "amenity=atm"),
}

/**
 * Búsqueda offline sobre el .poi de Mapsforge (SQLite):
 *   poi_index(id, lat, lon) con índices en lat/lon,  poi_data(id, data) con tags "k=v" por línea.
 * Se busca en ventanas crecientes alrededor del usuario → rápido incluso en equipos de 1 GB.
 */
class PoiSearch(private val poiFile: File) : Closeable {

    private var db: SQLiteDatabase? = null

    val isAvailable get() = poiFile.exists()

    private fun open(): SQLiteDatabase? {
        db?.let { return it }
        if (!poiFile.exists()) return null
        return runCatching {
            SQLiteDatabase.openDatabase(
                poiFile.absolutePath, null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            )
        }.getOrNull().also { db = it }
    }

    suspend fun search(text: String, near: LatLon, limit: Int = 30): List<SearchResult> = withContext(Dispatchers.IO) {
        parseCoordinates(text)?.let { return@withContext listOf(SearchResult("Coordenadas $it", it, near.distanceTo(it), "coord")) }
        val q = text.trim()
        if (q.length < 2) return@withContext emptyList()
        // LIKE de SQLite no ignora acentos: buscamos con la palabra más "segura" y filtramos en Kotlin.
        val key = q.split(' ').maxByOrNull { it.length }!!
        val needle = fold(q)
        query(near, limit, "%$key%") { name, _ -> fold(name).contains(needle) }
    }

    suspend fun nearby(cat: QuickCategory, near: LatLon, limit: Int = 20): List<SearchResult> = withContext(Dispatchers.IO) {
        query(near, limit, "%${cat.tag}%") { _, _ -> true }.map { it.copy(kind = cat.label) }
    }

    private fun query(near: LatLon, limit: Int, like: String, accept: (String, String) -> Boolean): List<SearchResult> {
        val db = open() ?: return emptyList()
        val found = LinkedHashMap<Long, SearchResult>()
        for (r in doubleArrayOf(0.15, 0.6, 2.5, 10.0)) {
            db.rawQuery(
                """SELECT i.id, i.lat, i.lon, d.data FROM poi_index i JOIN poi_data d ON d.id = i.id
                   WHERE i.lat BETWEEN ? AND ? AND i.lon BETWEEN ? AND ? AND d.data LIKE ? LIMIT 400""",
                arrayOf((near.lat - r).toString(), (near.lat + r).toString(), (near.lon - r).toString(), (near.lon + r).toString(), like),
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (id in found) continue
                    val tags = parseTags(c.getString(3))
                    val name = tags["name"] ?: tags["brand"] ?: continue
                    if (!accept(name, c.getString(3))) continue
                    val p = LatLon(c.getDouble(1), c.getDouble(2))
                    found[id] = SearchResult(name, p, near.distanceTo(p), kindOf(tags))
                }
            }
            if (found.size >= limit) break
        }
        return found.values.sortedBy { it.distanceM }.take(limit)
    }

    override fun close() { db?.close(); db = null }

    companion object {
        fun parseTags(data: String): Map<String, String> =
            data.split('\r', '\n').mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()

        private fun kindOf(t: Map<String, String>) = t["amenity"] ?: t["shop"] ?: t["tourism"] ?: t["place"]

        fun fold(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

        /** "19.4326, -99.1332" o "19.4326 -99.1332" */
        fun parseCoordinates(s: String): LatLon? {
            val m = Regex("""^\s*(-?\d{1,2}(?:\.\d+)?)\s*[, ]\s*(-?\d{1,3}(?:\.\d+)?)\s*$""").find(s) ?: return null
            val lat = m.groupValues[1].toDouble(); val lon = m.groupValues[2].toDouble()
            return if (lat in -90.0..90.0 && lon in -180.0..180.0) LatLon(lat, lon) else null
        }
    }
}
