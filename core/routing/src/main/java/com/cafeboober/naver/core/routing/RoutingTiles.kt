package com.cafeboober.naver.core.routing

import kotlin.math.floor

/**
 * Tiles de BRouter: 5°×5°, nombrados por su esquina suroeste: W{lon}_N{lat}.rd5
 * Ej.: CDMX (19.43, -99.13) → W100_N15.rd5 (cubre lon −100…−95, lat 15…20).
 */
object RoutingTiles {
    const val BASE_URL = "https://brouter.de/brouter/segments4/"

    data class BBox(val minLat: Double, val minLon: Double, val maxLat: Double, val maxLon: Double) {
        fun expand(deg: Double) = BBox(minLat - deg, minLon - deg, maxLat + deg, maxLon + deg)
        fun contains(lat: Double, lon: Double) = lat in minLat..maxLat && lon in minLon..maxLon
    }

    fun tileName(lat: Double, lon: Double): String {
        val lon5 = (floor((lon + 180.0) / 5.0) * 5.0 - 180.0).toInt()
        val lat5 = (floor((lat + 90.0) / 5.0) * 5.0 - 90.0).toInt()
        val ew = if (lon5 < 0) "W${-lon5}" else "E$lon5"
        val ns = if (lat5 < 0) "S${-lat5}" else "N$lat5"
        return "${ew}_$ns.rd5"
    }

    fun tilesFor(b: BBox): List<String> {
        val out = LinkedHashSet<String>()
        var lat = floor(b.minLat / 5.0) * 5.0
        while (lat < b.maxLat) {
            var lon = floor(b.minLon / 5.0) * 5.0
            while (lon < b.maxLon) { out += tileName(lat + 0.01, lon + 0.01); lon += 5.0 }
            lat += 5.0
        }
        return out.toList()
    }

    /** México completo: lat 14.5…32.8, lon −117.2 (Tijuana) … −86.7 (Cancún). */
    val MEXICO = BBox(14.5, -117.2, 32.8, -86.7)

    /** Solo los tiles que tocan algún estado (evita bajar océano / EE.UU. de más). */
    fun mexicoTiles(): List<String> = STATES.values.flatMap { tilesFor(it) }.distinct().sorted()

    /** Bounding boxes aproximados por estado (para equipos de 2 GB: solo tu estado + 2°). */
    val STATES: Map<String, BBox> = mapOf(
        "Aguascalientes" to BBox(21.6, -102.9, 22.5, -101.8),
        "Baja California" to BBox(28.0, -117.2, 32.8, -112.6),
        "Baja California Sur" to BBox(22.8, -115.3, 28.0, -109.4),
        "Campeche" to BBox(17.8, -92.5, 20.9, -89.1),
        "Chiapas" to BBox(14.5, -94.2, 17.99, -90.3),
        "Chihuahua" to BBox(25.5, -109.1, 31.8, -103.3),
        "Ciudad de México" to BBox(19.0, -99.4, 19.6, -98.9),
        "Coahuila" to BBox(24.5, -103.97, 29.9, -99.8),
        "Colima" to BBox(18.6, -104.7, 19.6, -103.5),
        "Durango" to BBox(22.3, -107.2, 26.8, -102.5),
        "Estado de México" to BBox(18.3, -100.6, 20.3, -98.6),
        "Guanajuato" to BBox(19.9, -102.1, 21.9, -99.6),
        "Guerrero" to BBox(16.3, -102.2, 18.9, -98.0),
        "Hidalgo" to BBox(19.6, -99.9, 21.4, -97.98),
        "Jalisco" to BBox(18.9, -105.7, 22.8, -101.5),
        "Michoacán" to BBox(17.9, -103.8, 20.4, -100.1),
        "Morelos" to BBox(18.3, -99.5, 19.2, -98.6),
        "Nayarit" to BBox(20.6, -106.7, 23.1, -103.7),
        "Nuevo León" to BBox(23.1, -101.3, 27.8, -98.4),
        "Oaxaca" to BBox(15.6, -98.6, 18.7, -93.9),
        "Puebla" to BBox(17.8, -99.1, 20.9, -96.7),
        "Querétaro" to BBox(20.0, -100.6, 21.7, -99.0),
        "Quintana Roo" to BBox(17.8, -89.3, 21.6, -86.7),
        "San Luis Potosí" to BBox(21.1, -102.3, 24.5, -98.3),
        "Sinaloa" to BBox(22.5, -109.5, 27.1, -105.4),
        "Sonora" to BBox(26.3, -115.1, 32.5, -108.4),
        "Tabasco" to BBox(17.2, -94.2, 18.7, -90.9),
        "Tamaulipas" to BBox(22.2, -100.2, 27.7, -97.1),
        "Tlaxcala" to BBox(19.1, -98.8, 19.8, -97.6),
        "Veracruz" to BBox(17.1, -98.7, 22.5, -93.6),
        "Yucatán" to BBox(19.5, -90.5, 21.7, -87.5),
        "Zacatecas" to BBox(21.0, -104.4, 25.2, -100.7),
    )

    fun stateAt(lat: Double, lon: Double): String? =
        STATES.entries.filter { it.value.contains(lat, lon) }
            .minByOrNull { (it.value.maxLat - it.value.minLat) * (it.value.maxLon - it.value.minLon) }?.key
}
