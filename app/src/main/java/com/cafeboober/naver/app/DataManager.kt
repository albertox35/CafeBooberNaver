package com.cafeboober.naver.app

import android.content.Context
import android.util.Log
import com.cafeboober.naver.core.capability.AppPaths
import com.cafeboober.naver.core.capability.LatLon
import com.cafeboober.naver.core.routing.RoutingTiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class DownloadItem(val url: String, val target: File, val approxMb: Int, val required: Boolean)

data class DownloadProgress(
    val running: Boolean = false,
    val message: String = "",
    val currentFile: String = "",
    val fileFraction: Float = 0f,
    val doneFiles: Int = 0,
    val totalFiles: Int = 0,
    val error: String? = null,
)

/**
 * Descarga de datos al primer arranque (nada va embebido en el APK).
 * Reglas:
 *  - Equipos < 4 GB RAM: solo los tiles .rd5 de tu estado + 2° de margen.
 *  - ≥ 4 GB: todo México (22 tiles) si hay espacio.
 *  - Si no cabe, se cae a "tu zona" (bbox actual + 2°).
 * Descargas reanudables (HTTP Range) → sobrevive a cortes de señal.
 */
class DataManager(private val context: Context, private val c: AppContainer) {

    private val _progress = MutableStateFlow(DownloadProgress())
    val progress: StateFlow<DownloadProgress> = _progress.asStateFlow()

    fun mapReady() = AppPaths.mapFile(context).length() > 1_000_000
    fun profilesReady() = listOf("lookups.dat", "motonav.brf").all { File(AppPaths.profiles(context), it).exists() }
    fun tilesPresent(): List<String> = AppPaths.segments(context).list()?.filter { it.endsWith(".rd5") }.orEmpty()
    fun routingReady() = profilesReady() && tilesPresent().isNotEmpty()
    fun hasTileFor(p: LatLon) = File(AppPaths.segments(context), RoutingTiles.tileName(p.lat, p.lon)).exists()

    /** Copia los perfiles propios (motonav.brf) desde assets. Siempre, por si hubo update. */
    fun installBundledProfiles() {
        val dir = AppPaths.profiles(context)
        context.assets.list("profiles")?.forEach { name ->
            context.assets.open("profiles/$name").use { i -> File(dir, name).outputStream().use { i.copyTo(it) } }
        }
    }

    fun plan(near: LatLon?, wholeCountry: Boolean): List<DownloadItem> {
        val maps = AppPaths.maps(context); val seg = AppPaths.segments(context); val prof = AppPaths.profiles(context)
        val items = mutableListOf(
            DownloadItem(URL_PROFILES + "lookups.dat", File(prof, "lookups.dat"), 1, true),
            DownloadItem(URL_PROFILES + "car-fast.brf", File(prof, "car-fast.brf"), 1, false),
            DownloadItem(URL_PROFILES + "trekking.brf", File(prof, "trekking.brf"), 1, false),
        )
        val tiles = when {
            wholeCountry -> RoutingTiles.mexicoTiles()
            near != null -> zoneTiles(near)
            else -> RoutingTiles.mexicoTiles()
        }
        tiles.forEach { items += DownloadItem(RoutingTiles.BASE_URL + it, File(seg, it), 60, true) }
        items += DownloadItem(URL_MAP, File(maps, "mexico.map"), 690, true)
        items += DownloadItem(URL_POI, File(maps, "mexico.poi"), 125, false)
        return items
    }

    /** Estado detectado + 2° de margen (si no se detecta estado: bbox de 4°×4° alrededor). */
    fun zoneTiles(p: LatLon): List<String> {
        val state = RoutingTiles.stateAt(p.lat, p.lon)
        val box = (state?.let { RoutingTiles.STATES[it] } ?: RoutingTiles.BBox(p.lat, p.lon, p.lat, p.lon)).expand(2.0)
        return RoutingTiles.tilesFor(box)
    }

    suspend fun downloadAll(items: List<DownloadItem>) = withContext(Dispatchers.IO) {
        val todo = items.filter { !it.target.exists() || it.target.length() == 0L }
        val freeMb = c.detector.detect().storageFreeMb
        val needMb = todo.sumOf { it.approxMb }
        val list = if (needMb > freeMb) {
            // No cabe: se queda con lo indispensable (perfiles + tiles de la zona + mapa).
            todo.filter { it.required }
        } else todo
        _progress.value = DownloadProgress(true, if (needMb > freeMb) "Descargando mapa de tu zona…" else "Descargando datos…", totalFiles = list.size)
        list.forEachIndexed { i, item ->
            coroutineContext.ensureActive()
            _progress.value = _progress.value.copy(currentFile = item.target.name, fileFraction = 0f, doneFiles = i)
            try {
                fetch(item) { f -> _progress.value = _progress.value.copy(fileFraction = f) }
            } catch (e: Exception) {
                Log.e("DataManager", "Fallo ${item.url}", e)
                if (item.required) {
                    _progress.value = _progress.value.copy(running = false, error = "Error en ${item.target.name}: ${e.message}")
                    return@withContext
                }
            }
        }
        installBundledProfiles()
        // Radares OSM (Overpass) – opcional, pequeño.
        runCatching { c.cameras.downloadFromOverpass() }.onFailure { Log.w("DataManager", "Overpass falló", it) }
        _progress.value = DownloadProgress(false, "Listo", doneFiles = list.size, totalFiles = list.size)
    }

    private suspend fun fetch(item: DownloadItem, onProgress: (Float) -> Unit) {
        val part = File(item.target.path + ".part")
        item.target.parentFile?.mkdirs()
        var start = if (part.exists()) part.length() else 0L
        val conn = (URL(item.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 60_000
            setRequestProperty("User-Agent", "CafeBooberNaver/1.0")
            if (start > 0) setRequestProperty("Range", "bytes=$start-")
        }
        val code = conn.responseCode
        if (code == 416) { part.renameTo(item.target); return } // ya completo
        if (code != 200 && code != 206) throw IllegalStateException("HTTP $code")
        if (code == 200) start = 0 // el servidor ignoró Range
        val total = start + conn.contentLengthLong.coerceAtLeast(0)
        FileOutputStream(part, code == 206).use { out ->
            conn.inputStream.use { inp ->
                val buf = ByteArray(64 * 1024); var done = start; var n: Int; var lastEmit = 0L
                while (inp.read(buf).also { n = it } > 0) {
                    coroutineContext.ensureActive()
                    out.write(buf, 0, n); done += n
                    if (total > 0 && done - lastEmit > 512 * 1024) { onProgress(done.toFloat() / total); lastEmit = done }
                }
            }
        }
        if (!part.renameTo(item.target)) throw IllegalStateException("No se pudo mover ${part.name}")
        onProgress(1f)
    }

    companion object {
        const val URL_MAP = "https://download.mapsforge.org/maps/v5/north-america/mexico.map"
        const val URL_POI = "https://download.mapsforge.org/pois/north-america/mexico.poi"
        const val URL_PROFILES = "https://brouter.de/brouter/profiles2/"
    }
}
